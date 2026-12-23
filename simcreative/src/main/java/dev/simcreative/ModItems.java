package dev.simcreative;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.AEConfig;
import appeng.items.storage.StorageCellTooltipComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Item types. Tier is part of the item identity, capacity comes from DiskData. */
public final class ModItems {
    private static final int TOOLTIP_LIMIT = 12;

    private ModItems() { }

    public static class GeneralDiskItem extends Item {
        private final int tier;
        public GeneralDiskItem(Item.Properties props, int tier) { super(props); this.tier = tier; }
        public int tier() { return tier; }
        public int capacity() { return DiskData.GENERAL_CAPACITY[tier - 1]; }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            addDiskTooltip(stack, tooltip, false, capacity());
        }

        @Override
        public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
            if (!AEConfig.instance().isTooltipShowCellContent()) return Optional.empty();
            List<GenericStack> content = new ArrayList<>();
            for (String id : DiskData.entries(stack)) {
                ResourceLocation key = ResourceLocation.tryParse(id);
                if (key == null) continue;
                Item item = BuiltInRegistries.ITEM.get(key);
                if (item == null || item == Items.AIR) continue;
                content.add(new GenericStack(AEItemKey.of(item), 1));
            }
            if (content.isEmpty()) return Optional.empty();
            int limit = Math.max(0, AEConfig.instance().getTooltipMaxCellContentShown());
            boolean hasMore = content.size() > limit;
            if (hasMore) content = new ArrayList<>(content.subList(0, limit));
            if (content.isEmpty()) return Optional.empty();
            return Optional.of(new StorageCellTooltipComponent(List.of(), content, hasMore, false));
        }
    }

    /** A single creation-authority unit holds exactly one authority entry. */
    public static class AbilityUnitItem extends Item {
        public AbilityUnitItem(Item.Properties props) { super(props); }
        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            addDiskTooltip(stack, tooltip, true, 1);
        }
    }

    /** A complete general unit that unlocks every item shown in the vanilla creative tabs. */
    public static class CreativeUnitItem extends Item {
        public CreativeUnitItem(Item.Properties props) { super(props); }
        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.simcreative.creative_unit.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    private static void addDiskTooltip(ItemStack stack, List<Component> tooltip, boolean ability, int capacity) {
        List<String> entries = DiskData.entries(stack);
        String usageKey = ability ? "tooltip.simcreative.disk.ability_usage" : "tooltip.simcreative.disk.general_usage";
        tooltip.add(Component.translatable(usageKey,
                Component.literal(String.valueOf(entries.size())).withStyle(ChatFormatting.GREEN),
                Component.literal(String.valueOf(capacity)).withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY));
        if (!ability) {
            int pending = DiskData.learned(stack).size();
            if (pending > 0) {
                tooltip.add(Component.translatable("tooltip.simcreative.disk.pending",
                        Component.literal(String.valueOf(pending)).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GRAY));
            }
        }
        if (entries.isEmpty()) {
            if (!ability) {
                int pending = DiskData.learned(stack).size();
                if (pending > 0) return;
            }
            tooltip.add(Component.translatable("tooltip.simcreative.disk.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        // 通用单元的样本由 AE2 原版存储元件图标行展示（see GeneralDiskItem#getTooltipImage）。
        if (!ability) return;
        int shown = Math.min(entries.size(), TOOLTIP_LIMIT);
        for (int i = 0; i < shown; i++) {
            String id = entries.get(i);
            Component name = ability ? abilityName(id) : sampleName(id);
            tooltip.add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY).append(name));
            if (ability) {
                tooltip.add(Component.literal("   ")
                        .append(Component.translatable("tooltip.simcreative.authority_card.desc." + id)
                                .withStyle(ChatFormatting.GRAY)));
            }
        }
        if (entries.size() > shown) {
            tooltip.add(Component.translatable("tooltip.simcreative.disk.more", entries.size() - shown).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component abilityName(String id) {
        return Component.translatable("ability.simcreative." + id).withStyle(ChatFormatting.AQUA);
    }

    private static Component sampleName(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key != null) {
            Item item = BuiltInRegistries.ITEM.get(key);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item).getHoverName().copy().withStyle(ChatFormatting.AQUA);
            }
        }
        return Component.literal(id).withStyle(ChatFormatting.AQUA);
    }

    public static class ModuleItem extends Item {
        private final String ability;
        public ModuleItem(Item.Properties props, String ability) { super(props); this.ability = ability; }
        public String ability() { return ability; }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.simcreative.authority_card.desc." + ability)
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.simcreative.authority_card.usage")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static class BindingCardItem extends Item {
        public BindingCardItem(Item.Properties props) { super(props); }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            int cost = GameplayConfig.bindingCostLevels();
            List<DiskData.BoundPlayer> players = DiskData.boundPlayers(stack);
            if (players.isEmpty()) {
                tooltip.add(Component.translatable("tooltip.simcreative.binding_card.unbound", cost).withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.translatable("tooltip.simcreative.binding_card.bound_header", players.size())
                        .withStyle(ChatFormatting.GRAY));
                int shown = Math.min(players.size(), TOOLTIP_LIMIT);
                for (int i = 0; i < shown; i++) {
                    String name = players.get(i).name();
                    if (name == null || name.isBlank()) name = players.get(i).uuid().toString();
                    tooltip.add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)
                            .append(Component.literal(name).withStyle(ChatFormatting.AQUA)));
                }
                if (players.size() > shown) {
                    tooltip.add(Component.translatable("tooltip.simcreative.binding_card.more", players.size() - shown)
                            .withStyle(ChatFormatting.DARK_GRAY));
                }
                tooltip.add(Component.translatable("tooltip.simcreative.binding_card.cost", cost)
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack card = player.getItemInHand(hand);
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                AuthorityService.bindCard(sp, card);
            }
            return InteractionResultHolder.sidedSuccess(card, level.isClientSide());
        }
    }
}
