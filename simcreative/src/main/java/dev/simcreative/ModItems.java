package dev.simcreative;

import committee.nova.mods.avaritia.api.utils.lang.TextUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Item types. Tier is part of the item identity, capacity comes from DiskData. */
public final class ModItems {
    private static final int TOOLTIP_LIMIT = 12;
    private static final int ICON_TOOLTIP_MAX = 16;

    private ModItems() { }

    /** Portable wireless Authority Terminal: right-click to open the creative catalog from any active Chubby Nailong Core. */
    public static class AuthorityTerminalItem extends Item {
        public AuthorityTerminalItem(Item.Properties props) { super(props); }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("tooltip.simcreative.authority_terminal.desc").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                AuthorityService.openCreativeTerminal(sp, true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }

    public static class GeneralDiskItem extends Item {
        private final int tier;
        public GeneralDiskItem(Item.Properties props, int tier) { super(props); this.tier = tier; }
        public int tier() { return tier; }
        public int capacity() { return DiskData.GENERAL_CAPACITY[tier - 1]; }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            addDiskTooltip(stack, tooltip, false, capacity());
            int restricted = 0;
            boolean policyInvalid = false;
            for (String id : DiskData.entries(stack)) {
                ItemStack bare = AuthorityService.stackForId(id);
                if (bare.isEmpty()) continue;
                Optional<UnitTierConfig.Eligibility> opt = UnitTierConfig.checkForClientTooltip(bare, tier);
                if (opt.isEmpty()) break;
                UnitTierConfig.Eligibility elig = opt.get();
                if (elig == UnitTierConfig.Eligibility.CONFIG_INVALID) {
                    policyInvalid = true;
                    break;
                }
                if (elig != UnitTierConfig.Eligibility.ALLOWED) {
                    restricted++;
                }
            }
            if (policyInvalid) {
                tooltip.add(Component.translatable("tooltip.simcreative.disk.policy_invalid")
                        .withStyle(ChatFormatting.RED));
            } else if (restricted > 0) {
                tooltip.add(Component.translatable("tooltip.simcreative.disk.restricted",
                        Component.literal(String.valueOf(restricted)).withStyle(ChatFormatting.RED))
                        .withStyle(ChatFormatting.GRAY));
            }
        }

        @Override
        public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
            List<ItemStack> icons = new ArrayList<>();
            int overflow = 0;
            for (String id : DiskData.entries(stack)) {
                ResourceLocation key = ResourceLocation.tryParse(id);
                if (key == null) continue;
                Item item = BuiltInRegistries.ITEM.get(key);
                if (item == null || item == Items.AIR) continue;
                if (icons.size() < ICON_TOOLTIP_MAX) {
                    icons.add(new ItemStack(item));
                } else {
                    overflow++;
                }
            }
            if (icons.isEmpty()) return Optional.empty();
            return Optional.of(new DiskTooltipComponent(icons, overflow));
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
        if (!ability) return;
        int shown = Math.min(entries.size(), TOOLTIP_LIMIT);
        for (int i = 0; i < shown; i++) {
            String id = entries.get(i);
            Component name = abilityName(id);
            tooltip.add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY).append(name));
            tooltip.add(Component.literal("   ")
                    .append(Component.translatable("tooltip.simcreative.authority_card.desc." + id)
                            .withStyle(ChatFormatting.GRAY)));
        }
        if (entries.size() > shown) {
            tooltip.add(Component.translatable("tooltip.simcreative.disk.more", entries.size() - shown).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component abilityName(String id) {
        return Component.translatable("ability.simcreative." + id).withStyle(ChatFormatting.AQUA);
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

    /** User-special endgame keepsake: Re-Avaritia flowing rainbow text and right-click Survival/Creative toggle. */
    public static class PostdocCertificateItem extends Item {
        public PostdocCertificateItem(Item.Properties props) { super(props); }

        @Override
        public Component getName(ItemStack stack) {
            String raw = Component.translatable(this.getDescriptionId(stack)).getString();
            return Component.literal(TextUtils.makeFabulous(raw));
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            String quote = Component.translatable("tooltip.simcreative.postdoc_certificate.quote").getString();
            tooltip.add(Component.literal(TextUtils.makeFabulous(quote)));
            tooltip.add(Component.translatable("tooltip.simcreative.postdoc_certificate.usage").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                boolean isCreative = sp.gameMode.getGameModeForPlayer() == GameType.CREATIVE;
                if (isCreative) {
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.displayClientMessage(Component.translatable("message.simcreative.postdoc_certificate.to_survival"), true);
                    level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 0.95f);
                } else {
                    sp.setGameMode(GameType.CREATIVE);
                    sp.displayClientMessage(Component.translatable("message.simcreative.postdoc_certificate.to_creative"), true);
                    level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.35f);
                }
                player.getCooldowns().addCooldown(this, 5);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }
}
