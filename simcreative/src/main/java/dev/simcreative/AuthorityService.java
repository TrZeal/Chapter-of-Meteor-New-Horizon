package dev.simcreative;

import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.CreativeModeTabRegistry;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-authoritative permission engine backed by registered external authority
 * node sources (Chubby Nailong for resource units; Muscular Nailong for ability units).
 */
public final class AuthorityService {
    private AuthorityService() { }

    /** Snapshot of one external multiblock authority node (resource or ability). */
    public record ExternalNodeSnapshot(
            boolean online,
            boolean resourceNode,
            Set<UUID> boundPlayers,
            List<ItemStack> units
    ) {
        public ExternalNodeSnapshot {
            boundPlayers = boundPlayers == null ? Set.of() : Set.copyOf(boundPlayers);
            units = units == null ? List.of() : List.copyOf(units);
        }
    }

    @FunctionalInterface
    public interface ExternalAuthoritySource {
        List<ExternalNodeSnapshot> collect(MinecraftServer server);
    }

    private static final List<ExternalAuthoritySource> EXTERNAL_SOURCES = new CopyOnWriteArrayList<>();

    /** Last catalog permission set sent to each online player, so polling only sends changes. */
    private static final Map<UUID, String> LAST_CATALOG = new ConcurrentHashMap<>();

    public record LockInfo(int reason, int requiredTier) { }

    public record Permissions(Set<String> items, Map<String, LockInfo> lockedItems, Set<String> abilities, boolean allItems) {
        public static final Permissions EMPTY = new Permissions(Set.of(), Map.of(), Set.of(), false);
    }

    public static void registerExternalSource(ExternalAuthoritySource source) {
        if (source != null && !EXTERNAL_SOURCES.contains(source)) {
            EXTERNAL_SOURCES.add(source);
        }
    }

    public static List<ExternalNodeSnapshot> collectExternalNodes(MinecraftServer server) {
        if (server == null || EXTERNAL_SOURCES.isEmpty()) return List.of();
        List<ExternalNodeSnapshot> all = new ArrayList<>();
        for (ExternalAuthoritySource source : EXTERNAL_SOURCES) {
            try {
                List<ExternalNodeSnapshot> batch = source.collect(server);
                if (batch != null && !batch.isEmpty()) all.addAll(batch);
            } catch (Throwable t) {
                SimCreativeMod.LOGGER.error("External authority source failed during collect", t);
            }
        }
        return all;
    }

    public static boolean hasOnlineBoundResourceNode(ServerPlayer player) {
        if (player == null || player.getServer() == null) return false;
        UUID uuid = player.getUUID();
        for (ExternalNodeSnapshot snap : collectExternalNodes(player.getServer())) {
            if (snap.online() && snap.resourceNode() && snap.boundPlayers().contains(uuid)) {
                return true;
            }
        }
        return false;
    }

    public static Permissions computePermissions(ServerPlayer player) {
        if (player == null || player.getServer() == null) return Permissions.EMPTY;
        Set<String> items = new LinkedHashSet<>();
        Map<String, LockInfo> lockedItems = new LinkedHashMap<>();
        Set<String> abilities = new LinkedHashSet<>();
        boolean allItems = false;
        UUID uuid = player.getUUID();

        for (ExternalNodeSnapshot snap : collectExternalNodes(player.getServer())) {
            if (!snap.online() || !snap.boundPlayers().contains(uuid)) continue;
            if (snap.resourceNode()) {
                for (ItemStack unit : snap.units()) {
                    if (unit == null || unit.isEmpty()) continue;
                    if (unit.getItem() instanceof ModItems.CreativeUnitItem) {
                        // General Creative Unit is completely exempt from ordinary-disk tier & ban rules
                        allItems = true;
                    } else if (unit.getItem() instanceof ModItems.GeneralDiskItem type) {
                        int capacity = type.capacity();
                        int processed = 0;
                        for (String sample : DiskData.entries(unit)) {
                            if (processed++ >= capacity) break;
                            ItemStack bare = stackForId(sample);
                            if (bare.isEmpty()) continue;
                            // Reuse unified ordinary-disk eligibility; keep legacy entries read-only without deleting NBT
                            UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinaryEntry(bare, type.tier());
                            if (elig == UnitTierConfig.Eligibility.ALLOWED) {
                                items.add(sample);
                            } else {
                                mergeLockInfo(lockedItems, sample, toLockInfo(elig, bare));
                            }
                        }
                        for (String learned : DiskData.learned(unit)) {
                            ItemStack bare = stackForId(learned);
                            if (bare.isEmpty()) continue;
                            UnitTierConfig.Eligibility elig = UnitTierConfig.checkOrdinaryEntry(bare, type.tier());
                            if (elig == UnitTierConfig.Eligibility.ALLOWED) {
                                mergeLockInfo(lockedItems, learned, new LockInfo(ModNetwork.CatalogPayload.LOCK_NEEDS_ACTIVATION, 0));
                            } else {
                                mergeLockInfo(lockedItems, learned, toLockInfo(elig, bare));
                            }
                        }
                    }
                }
            } else {
                for (ItemStack unit : snap.units()) {
                    if (unit == null || unit.isEmpty()) continue;
                    if (unit.getItem() instanceof ModItems.AbilityUnitItem) {
                        for (String ability : DiskData.entries(unit)) {
                            if (DiskData.ABILITY_IDS.contains(ability)) {
                                abilities.add(ability);
                                break;
                            }
                        }
                    }
                }
            }
        }

        if (allItems) return new Permissions(Set.of(), Map.of(), Set.copyOf(abilities), true);
        for (String unlocked : items) lockedItems.remove(unlocked);
        return new Permissions(Set.copyOf(items), Collections.unmodifiableMap(lockedItems), Set.copyOf(abilities), false);
    }

    private static LockInfo toLockInfo(UnitTierConfig.Eligibility elig, ItemStack bare) {
        return switch (elig) {
            case CONFIG_INVALID -> new LockInfo(ModNetwork.CatalogPayload.LOCK_POLICY_UNAVAILABLE, 0);
            case BANNED -> new LockInfo(ModNetwork.CatalogPayload.LOCK_BANNED, 0);
            case TIER_TOO_LOW -> new LockInfo(ModNetwork.CatalogPayload.LOCK_TIER_TOO_LOW, UnitTierConfig.minTier(bare));
            default -> new LockInfo(ModNetwork.CatalogPayload.LOCK_NEEDS_ACTIVATION, 0);
        };
    }

    private static void mergeLockInfo(Map<String, LockInfo> map, String itemId, LockInfo incoming) {
        LockInfo existing = map.get(itemId);
        if (existing == null || lockPriority(incoming.reason()) < lockPriority(existing.reason())) {
            map.put(itemId, incoming);
        }
    }

    private static int lockPriority(int reason) {
        return switch (reason) {
            case ModNetwork.CatalogPayload.LOCK_NEEDS_ACTIVATION -> 0;
            case ModNetwork.CatalogPayload.LOCK_TIER_TOO_LOW -> 1;
            case ModNetwork.CatalogPayload.LOCK_BANNED -> 2;
            default -> 3;
        };
    }

    public static Permissions permissions(ServerPlayer player) {
        return computePermissions(player);
    }

    public static boolean hasAbility(ServerPlayer player, String ability) {
        return computePermissions(player).abilities().contains(ability);
    }

    public static boolean openCreativeTerminal(ServerPlayer player, boolean requireBoundResourceNode) {
        if (player == null) return false;
        if (requireBoundResourceNode && !hasOnlineBoundResourceNode(player)) {
            player.displayClientMessage(Component.translatable("message.simcreative.terminal_offline"), true);
            return false;
        }
        openCreative(player);
        return true;
    }

    public static void openCreative(ServerPlayer player) {
        sendCatalog(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SimCreativeMenu(id, inventory),
                Component.translatable("menu.simcreative.creative")));
    }

    public static void sendCatalog(ServerPlayer player) {
        Permissions permissions = computePermissions(player);
        String fingerprint = catalogFingerprint(permissions);
        List<ModNetwork.CatalogPayload.CategoryView> views = new ArrayList<>();
        List<String> unlocked = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        List<String> categories = new ArrayList<>();

        Set<String> ownedItems = permissions.items();
        Map<String, LockInfo> lockedItems = permissions.lockedItems();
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
                if (!allItems && !ownedItems.contains(itemId) && !lockedItems.containsKey(itemId)) continue;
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
        List<ModNetwork.CatalogPayload.LockedEntry> locked = new ArrayList<>(lockedItems.size());
        for (Map.Entry<String, LockInfo> e : lockedItems.entrySet()) {
            locked.add(new ModNetwork.CatalogPayload.LockedEntry(e.getKey(), e.getValue().reason(), e.getValue().requiredTier()));
        }
        locked.sort(Comparator.comparing(ModNetwork.CatalogPayload.LockedEntry::itemId));
        LAST_CATALOG.put(player.getUUID(), fingerprint);
        PacketDistributor.sendToPlayer(player, new ModNetwork.CatalogPayload(
                List.copyOf(views), List.copyOf(unlocked), List.copyOf(indices),
                List.copyOf(ids), List.copyOf(categories), List.copyOf(abilities), List.copyOf(locked)));
    }

    public static void refreshOnline(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Permissions permissions = computePermissions(player);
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
            List<String> lockedKeys = new ArrayList<>(permissions.lockedItems().keySet());
            Collections.sort(lockedKeys);
            out.append("|LOCKED;");
            for (String id : lockedKeys) {
                LockInfo info = permissions.lockedItems().get(id);
                out.append(id.length()).append(':').append(id)
                        .append('#').append(info.reason())
                        .append(':').append(info.requiredTier()).append(';');
            }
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
        if (!hasOnlineBoundResourceNode(player)) {
            sendCatalog(player);
            player.displayClientMessage(Component.translatable("message.simcreative.terminal_offline"), true);
            return;
        }
        Permissions permissions = computePermissions(player);
        if (itemId == null) {
            message(player, "message.simcreative.not_unlocked");
            return;
        }
        ItemStack sample = stackForId(itemId);
        if (sample.isEmpty()) return;
        boolean allowedViaCreativeUnit = permissions.allItems() && isCreativeCatalogItem(itemId);
        boolean allowedViaOrdinaryDisk = permissions.items().contains(itemId);
        if (!allowedViaCreativeUnit && !allowedViaOrdinaryDisk) {
            LockInfo lockInfo = permissions.lockedItems().get(itemId);
            if (lockInfo != null) {
                switch (lockInfo.reason()) {
                    case ModNetwork.CatalogPayload.LOCK_POLICY_UNAVAILABLE ->
                            message(player, "message.simcreative.policy_invalid");
                    case ModNetwork.CatalogPayload.LOCK_BANNED ->
                            message(player, "message.simcreative.item_banned", sample.getHoverName());
                    case ModNetwork.CatalogPayload.LOCK_TIER_TOO_LOW ->
                            message(player, "message.simcreative.tier_too_low",
                                    sample.getHoverName(), UnitTierConfig.tierRoman(Math.max(1, lockInfo.requiredTier())));
                    default -> message(player, "message.simcreative.not_unlocked");
                }
            } else {
                message(player, "message.simcreative.not_unlocked");
            }
            return;
        }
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

    /**
     * Standalone withdrawal charging: legacy "ae" / "me_item" and "none" costs pass freely;
     * only explicit positive "xp_levels" entries deduct experience levels.
     */
    private static boolean chargeWithdrawal(ServerPlayer player, int units) {
        List<GameplayConfig.WithdrawCost> costs = GameplayConfig.withdrawCosts();
        if (costs.isEmpty() || units <= 0) return true;
        int totalXpLevels = 0;
        for (GameplayConfig.WithdrawCost cost : costs) {
            if (cost == null || cost.type == null) continue;
            if ("xp_levels".equals(cost.type)) {
                int levels = (int) Math.ceil(cost.amount * units);
                if (levels > 0) totalXpLevels += levels;
            }
        }
        if (totalXpLevels <= 0) return true;
        if (player.experienceLevel < totalXpLevels) {
            MutableComponent desc = Component.literal(totalXpLevels + " ")
                    .append(Component.translatable("cost.simcreative.xp_levels"));
            player.displayClientMessage(Component.translatable("message.simcreative.cost_not_enough", desc), false);
            return false;
        }
        player.giveExperienceLevels(-totalXpLevels);
        return true;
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
