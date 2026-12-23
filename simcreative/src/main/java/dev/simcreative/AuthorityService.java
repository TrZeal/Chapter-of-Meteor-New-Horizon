package dev.simcreative;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGrid;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEItemKey;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.math.BigDecimal;

/** Server-authoritative state: what the loaded authority drives grant to each bound player. */
public final class AuthorityService {
    private AuthorityService() { }

    /** Last catalog permission set sent to each online player, so polling only sends changes. */
    private static final Map<UUID, String> LAST_CATALOG = new ConcurrentHashMap<>();

    public record Permissions(Set<String> items, Set<String> lockedItems, Set<String> abilities, boolean allItems) {
        public static final Permissions EMPTY = new Permissions(Set.of(), Set.of(), Set.of(), false);
    }

    public static Permissions permissions(ServerPlayer player) {
        Set<String> items = new LinkedHashSet<>();
        Set<String> lockedItems = new LinkedHashSet<>();
        Set<String> abilities = new LinkedHashSet<>();
        boolean allItems = false;
        UUID uuid = player.getUUID();
        Map<IGrid, Set<UUID>> bindings = networkBindings();
        for (AuthorityDriveBlockEntity drive : AuthorityDriveBlockEntity.loaded()) {
            if (!drive.isOperational()) continue;
            IGrid grid = drive.gridOrNull();
            Set<UUID> bound = grid == null ? null : bindings.get(grid);
            if (bound == null || !bound.contains(uuid)) continue;
            for (int slot = 0; slot < AuthorityDriveBlockEntity.UNIT_SLOTS; slot++) {
                ItemStack unit = drive.getItem(slot);
                if (unit.getItem() instanceof ModItems.CreativeUnitItem) {
                    allItems = true;
                } else if (unit.getItem() instanceof ModItems.GeneralDiskItem type) {
                    int capacity = type.capacity();
                    int processed = 0;
                    for (String sample : DiskData.entries(unit)) {
                        if (processed++ >= capacity) break;
                        if (!stackForId(sample).isEmpty()) items.add(sample);
                    }
                    for (String learned : DiskData.learned(unit)) {
                        if (!stackForId(learned).isEmpty()) lockedItems.add(learned);
                    }
                } else if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                    for (String ability : DiskData.entries(unit)) {
                        if (DiskData.ABILITY_IDS.contains(ability)) {
                            abilities.add(ability);
                            break;
                        }
                    }
                }
            }
        }
        if (allItems) return new Permissions(Set.of(), Set.of(), Set.copyOf(abilities), true);
        lockedItems.removeAll(items);
        return new Permissions(Set.copyOf(items), Set.copyOf(lockedItems), Set.copyOf(abilities), false);
    }

    /**
     * Binding cards are shared by the whole ME network: one bound card in any operational
     * authority drive authorizes the bound players for every drive on the same grid.
     */
    private static Map<IGrid, Set<UUID>> networkBindings() {
        Map<IGrid, Set<UUID>> out = new IdentityHashMap<>();
        for (AuthorityDriveBlockEntity drive : AuthorityDriveBlockEntity.loaded()) {
            if (!drive.isOperational()) continue;
            ItemStack card = drive.getItem(AuthorityDriveBlockEntity.CARD_SLOT);
            if (!(card.getItem() instanceof ModItems.BindingCardItem)) continue;
            List<UUID> uuids = DiskData.boundUuids(card);
            if (uuids.isEmpty()) continue;
            IGrid grid = drive.gridOrNull();
            if (grid == null) continue;
            out.computeIfAbsent(grid, ignored -> new HashSet<>()).addAll(uuids);
        }
        return out;
    }

    /** Distinct ME grids that currently authorize this player. */
    public static List<IGrid> authorizedGrids(ServerPlayer player) {
        List<IGrid> out = new ArrayList<>();
        Set<UUID> want = Set.of(player.getUUID());
        for (Map.Entry<IGrid, Set<UUID>> entry : networkBindings().entrySet()) {
            if (entry.getValue().containsAll(want)) out.add(entry.getKey());
        }
        return out;
    }

    public static boolean hasAbility(ServerPlayer player, String ability) {
        return permissions(player).abilities().contains(ability);
    }

    public static void openCreative(ServerPlayer player) {
        sendCatalog(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SimCreativeMenu(id, inventory),
                Component.translatable("menu.simcreative.creative")));
    }

    public static void sendCatalog(ServerPlayer player) {
        Permissions permissions = permissions(player);
        String fingerprint = catalogFingerprint(permissions);
        List<ModNetwork.CatalogPayload.CategoryView> views = new ArrayList<>();
        List<String> unlocked = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        List<String> categories = new ArrayList<>();

        Set<String> ownedItems = permissions.items();
        Set<String> lockedItems = permissions.lockedItems();
        boolean allItems = permissions.allItems();
        for (CreativeModeTab tab : CreativeModeTabRegistry.getSortedCreativeModeTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY || !tab.shouldDisplay()) continue;
            ResourceLocation tabKey = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
            if (tabKey == null) continue;

            Set<String> seenItems = new HashSet<>();
            List<String> tabItems = new ArrayList<>();
            for (ItemStack shown : tab.getDisplayItems()) {
                if (shown.isEmpty()) continue;
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(shown.getItem());
                String itemId = itemKey.toString();
                if (!allItems && !ownedItems.contains(itemId) && !lockedItems.contains(itemId)) continue;
                if (!seenItems.add(itemId)) continue;
                tabItems.add(itemId);
            }
            if (tabItems.isEmpty()) continue;

            String tabId = tabKey.toString();
            String displayJson;
            try {
                displayJson = Component.Serializer.toJson(tab.getDisplayName(), player.registryAccess());
            } catch (RuntimeException ex) {
                JsonObject fallback = new JsonObject();
                fallback.addProperty("text", tab.getDisplayName().getString());
                displayJson = fallback.toString();
            }
            ItemStack iconStack = tab.getIconItem();
            String icon = iconStack.isEmpty() ? "minecraft:book"
                    : BuiltInRegistries.ITEM.getKey(iconStack.getItem()).toString();
            views.add(new ModNetwork.CatalogPayload.CategoryView(tabId, null, displayJson, icon));
            unlocked.add(tabId);
            for (String itemId : tabItems) {
                indices.add(indices.size());
                ids.add(itemId);
                categories.add(tabId);
            }
        }

        List<String> abilities = new ArrayList<>();
        for (String ability : DiskData.ABILITY_IDS) if (permissions.abilities().contains(ability)) abilities.add(ability);
        List<String> locked = new ArrayList<>(lockedItems);
        Collections.sort(locked);
        LAST_CATALOG.put(player.getUUID(), fingerprint);
        PacketDistributor.sendToPlayer(player, new ModNetwork.CatalogPayload(
                List.copyOf(views), List.copyOf(unlocked), List.copyOf(indices),
                List.copyOf(ids), List.copyOf(categories), List.copyOf(abilities), List.copyOf(locked)));
    }

    public static void refreshOnline(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Permissions permissions = permissions(player);
            if (!catalogFingerprint(permissions).equals(LAST_CATALOG.get(player.getUUID()))) {
                sendCatalog(player);
            }
        }
    }

    public static void forgetPlayer(ServerPlayer player) {
        LAST_CATALOG.remove(player.getUUID());
    }

    public static void forgetAllPlayers() {
        LAST_CATALOG.clear();
    }

    private static String catalogFingerprint(Permissions permissions) {
        List<String> items = new ArrayList<>(permissions.items());
        Collections.sort(items);
        List<String> abilities = new ArrayList<>(permissions.abilities());
        Collections.sort(abilities);
        StringBuilder out = new StringBuilder();
        for (String id : items) out.append(id.length()).append(':').append(id).append(';');
        out.append('|');
        for (String id : abilities) out.append(id.length()).append(':').append(id).append(';');
        if (permissions.allItems()) {
            out.append("|ALL;");
        } else {
            List<String> locked = new ArrayList<>(permissions.lockedItems());
            Collections.sort(locked);
            out.append("|LOCKED;");
            for (String id : locked) out.append(id.length()).append(':').append(id).append(';');
        }
        return out.toString();
    }

    public static ItemStack stackForId(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR && !"minecraft:air".equals(itemId)) return ItemStack.EMPTY;
        return new ItemStack(item);
    }

    /** Server-side validation for every creative-tab take. */
    public static void takeCreativeItem(ServerPlayer player, String itemId, int mode, boolean shift) {
        if (!(player.containerMenu instanceof SimCreativeMenu menu)) return;
        Permissions permissions = permissions(player);
        if (itemId == null || (!permissions.items().contains(itemId)
                && !(permissions.allItems() && isCreativeCatalogItem(itemId)))) {
            message(player, "message.simcreative.not_unlocked");
            return;
        }
        ItemStack sample = stackForId(itemId);
        if (sample.isEmpty()) return;
        int amount = (shift || mode != 1) ? sample.getMaxStackSize() : 1;
        if (!chargeWithdrawal(player, amount)) return;
        ItemStack give = sample.copyWithCount(amount);
        player.getInventory().add(give);
        if (!give.isEmpty()) player.drop(give, false);
        player.getInventory().setChanged();
        menu.broadcastChanges();
        ModStats.award(player, ModStats.ITEMS_TAKEN, amount);
        QuestProgress.terminalItemTaken(player);
    }

    /** The creative unit unlocks only items that actually appear in a vanilla-visible creative category tab. */
    private static boolean isCreativeCatalogItem(String itemId) {
        for (CreativeModeTab tab : CreativeModeTabRegistry.getSortedCreativeModeTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY || !tab.shouldDisplay()) continue;
            for (ItemStack shown : tab.getDisplayItems()) {
                if (!shown.isEmpty() && itemId.equals(BuiltInRegistries.ITEM.getKey(shown.getItem()).toString())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean chargeWithdrawal(ServerPlayer player, int units) {
        List<GameplayConfig.WithdrawCost> costs = GameplayConfig.withdrawCosts();
        if (costs.isEmpty() || units <= 0) return true;
        IActionSource source = IActionSource.ofPlayer(player);
        IGrid funded = null;
        for (IGrid grid : authorizedGrids(player)) {
            if (canPayFromGrid(player, grid, costs, units, source)) { funded = grid; break; }
        }
        if (funded == null) {
            player.displayClientMessage(Component.translatable("message.simcreative.cost_not_enough",
                    costDescription(costs, units)), false);
            return false;
        }
        IEnergyService energy = funded.getEnergyService();
        for (GameplayConfig.WithdrawCost cost : costs) {
            switch (cost.type) {
                case "ae" -> {
                    double need = cost.amount * units;
                    if (need > 0 && energy != null) energy.extractAEPower(need, Actionable.MODULATE, PowerMultiplier.ONE);
                }
                case "xp_levels" -> {
                    int levels = (int) Math.ceil(cost.amount * units);
                    if (levels > 0) player.giveExperienceLevels(-levels);
                }
                case "me_item" -> {
                    Item item = costItem(cost);
                    if (item != Items.AIR) {
                        funded.getStorageService().getInventory().extract(AEItemKey.of(item),
                                (long) cost.count * units, Actionable.MODULATE, source);
                    }
                }
                default -> { }
            }
        }
        return true;
    }

    private static boolean canPayFromGrid(Player player, IGrid grid, List<GameplayConfig.WithdrawCost> costs,
                                          int units, IActionSource source) {
        for (GameplayConfig.WithdrawCost cost : costs) {
            switch (cost.type) {
                case "ae" -> {
                    double need = cost.amount * units;
                    if (need <= 0) continue;
                    IEnergyService energy = grid.getEnergyService();
                    if (energy == null) return false;
                    double got = energy.extractAEPower(need, Actionable.SIMULATE, PowerMultiplier.ONE);
                    if (got + 1.0e-4 < need) return false;
                }
                case "xp_levels" -> {
                    int levels = (int) Math.ceil(cost.amount * units);
                    if (player.experienceLevel < levels) return false;
                }
                case "me_item" -> {
                    Item item = costItem(cost);
                    if (item == Items.AIR) return false;
                    IStorageService storage = grid.getStorageService();
                    if (storage == null) return false;
                    long need = (long) cost.count * units;
                    long got = storage.getInventory().extract(AEItemKey.of(item), need, Actionable.SIMULATE, source);
                    if (got < need) return false;
                }
                default -> { }
            }
        }
        return true;
    }

    private static Item costItem(GameplayConfig.WithdrawCost cost) {
        ResourceLocation id = cost.item == null ? null : ResourceLocation.tryParse(cost.item.trim());
        if (id == null) return Items.AIR;
        return BuiltInRegistries.ITEM.get(id);
    }

    private static Component costDescription(List<GameplayConfig.WithdrawCost> costs, int units) {
        MutableComponent out = Component.empty();
        int added = 0;
        for (GameplayConfig.WithdrawCost cost : costs) {
            if (added++ > 0) out.append(" + ");
            switch (cost.type) {
                case "ae" -> out.append(Component.literal(plainNumber(cost.amount * units) + " AE"));
                case "xp_levels" -> out.append(Component.literal(
                        ((int) Math.ceil(cost.amount * units)) + " ").append(Component.translatable("cost.simcreative.xp_levels")));
                case "me_item" -> {
                    Item item = costItem(cost);
                    ItemStack stack = item == Items.AIR ? new ItemStack(Items.BARRIER) : new ItemStack(item);
                    out.append(Component.literal(((long) cost.count * units) + " × ")).append(stack.getHoverName());
                }
                default -> { }
            }
        }
        return out;
    }

    private static String plainNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0e-9) return String.valueOf((long) Math.rint(value));
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    /** Right-clicking a binding card adds the user to its bound-player list (costs configured XP levels). */
    public static void bindCard(ServerPlayer player, ItemStack card) {
        if (!(card.getItem() instanceof ModItems.BindingCardItem)) return;
        String name = player.getGameProfile().getName();
        if (DiskData.isBound(card, player.getUUID())) {
            message(player, "message.simcreative.already_bound", name);
            return;
        }
        int cost = GameplayConfig.bindingCostLevels();
        if (player.experienceLevel < cost) {
            message(player, "message.simcreative.bind_need_levels", cost);
            return;
        }
        if (!DiskData.addBinding(card, name, player.getUUID())) return;
        if (cost > 0) player.giveExperienceLevels(-cost);
        ModStats.award(player, ModStats.BINDINGS);
        int count = DiskData.boundPlayers(card).size();
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
        message(player, "message.simcreative.bound", name, count, cost);
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), false);
    }
}
