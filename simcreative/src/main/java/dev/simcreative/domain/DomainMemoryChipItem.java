package dev.simcreative.domain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * Astral Domain Memory Chip (simcreative:domain_memory_chip):
 * - Kept in inventory when clearing any Artifact Domain (I-V) or Boss Domain (III-V) to imprint the run.
 * - Endless Abyss cannot be imprinted.
 * - Prefers imprinting the first blank chip; otherwise upgrades an existing chip of the same domain
 *   if the new clear achieved a higher tier or higher star rating.
 */
public class DomainMemoryChipItem extends Item {
    private static final String KEY_DOMAIN_ID = "domain_id";
    private static final String KEY_DOMAIN_NAME = "domain_name";
    private static final String KEY_TIER = "tier";
    private static final String KEY_STARS = "stars";
    private static final String KEY_BOSS = "boss";

    private static final ChatFormatting[] TIER_COLORS = {
            ChatFormatting.AQUA,
            ChatFormatting.GREEN,
            ChatFormatting.YELLOW,
            ChatFormatting.LIGHT_PURPLE,
            ChatFormatting.GOLD
    };

    public DomainMemoryChipItem(Properties properties) {
        super(properties);
    }

    private static CompoundTag readTag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return new CompoundTag();
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd == null ? new CompoundTag() : cd.copyTag();
    }

    private static void writeTag(ItemStack stack, CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isImprinted(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof DomainMemoryChipItem)) return false;
        CompoundTag tag = readTag(stack);
        String id = tag.getString(KEY_DOMAIN_ID);
        int tier = tag.getInt(KEY_TIER);
        return id != null && !id.isBlank() && tier >= 1 && tier <= 5;
    }

    public static String domainId(ItemStack stack) {
        return readTag(stack).getString(KEY_DOMAIN_ID);
    }

    public static String domainName(ItemStack stack) {
        CompoundTag tag = readTag(stack);
        String stored = tag.getString(KEY_DOMAIN_NAME);
        String id = tag.getString(KEY_DOMAIN_ID);
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(id);
        if (def != null && def.name != null && !def.name.isBlank()) return def.name;
        return (stored != null && !stored.isBlank()) ? stored : id;
    }

    public static int tier(ItemStack stack) {
        return Math.max(1, Math.min(5, readTag(stack).getInt(KEY_TIER)));
    }

    public static int stars(ItemStack stack) {
        return Math.max(1, Math.min(3, readTag(stack).getInt(KEY_STARS)));
    }

    public static boolean isBoss(ItemStack stack) {
        CompoundTag tag = readTag(stack);
        if (tag.contains(KEY_BOSS)) return tag.getBoolean(KEY_BOSS);
        DomainConfig.DomainDefinition def = DomainConfig.getDomain(tag.getString(KEY_DOMAIN_ID));
        return def != null && def.category == DomainConfig.DomainCategory.BOSS;
    }

    public static void imprint(ItemStack stack, DomainConfig.DomainDefinition def, int tier, int stars) {
        if (stack == null || stack.isEmpty() || def == null) return;
        boolean boss = def.category == DomainConfig.DomainCategory.BOSS;
        int clampedTier = DomainConfig.clampTier(def, tier);
        int clampedStars = Math.max(1, Math.min(3, stars));

        CompoundTag tag = readTag(stack);
        tag.putString(KEY_DOMAIN_ID, def.id);
        tag.putString(KEY_DOMAIN_NAME, def.name == null ? def.id : def.name);
        tag.putInt(KEY_TIER, clampedTier);
        tag.putInt(KEY_STARS, clampedStars);
        tag.putBoolean(KEY_BOSS, boss);
        writeTag(stack, tag);
    }

    /**
     * Imprints or upgrades a single Memory Chip in the player's inventory upon clearing a non-Endless domain.
     * Priority: first blank chip in inventory; if none, upgrades the first matching-domain chip with lower tier/stars.
     */
    public static void imprintInventoryOnVictory(ServerPlayer player, DomainInstance inst) {
        if (player == null || inst == null || inst.isEndless()) return;
        DomainConfig.DomainDefinition def = inst.definition();
        if (def == null || def.category == DomainConfig.DomainCategory.ENDLESS) return;

        int clearTier = DomainConfig.clampTier(def, inst.tier());
        int clearStars = Math.max(1, Math.min(3, inst.achievedStars()));
        Inventory inv = player.getInventory();

        // Pass 1: prefer the first blank chip (main inventory + offhand)
        ItemStack blankTarget = findFirstChip(inv, stack -> !isImprinted(stack));
        if (!blankTarget.isEmpty()) {
            imprint(blankTarget, def, clearTier, clearStars);
            inv.setChanged();
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85F, 1.25F);
            player.sendSystemMessage(Component.translatable(
                            "message.simcreative.domain.chip_imprinted",
                            def.name, DomainInstance.romanTier(clearTier), formatStars(clearStars))
                    .withStyle(ChatFormatting.AQUA));
            return;
        }

        // Pass 2: upgrade an existing chip of the same domain if higher tier or higher stars
        ItemStack upgradeTarget = findFirstChip(inv, stack -> {
            if (!isImprinted(stack) || !def.id.equals(domainId(stack))) return false;
            int oldTier = tier(stack);
            int oldStars = stars(stack);
            return clearTier > oldTier || (clearTier == oldTier && clearStars > oldStars);
        });
        if (!upgradeTarget.isEmpty()) {
            int oldTier = tier(upgradeTarget);
            int oldStars = stars(upgradeTarget);
            int newTier = Math.max(oldTier, clearTier);
            int newStars = (clearTier > oldTier) ? clearStars : Math.max(oldStars, clearStars);
            imprint(upgradeTarget, def, newTier, newStars);
            inv.setChanged();
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.85F, 1.35F);
            player.sendSystemMessage(Component.translatable(
                            "message.simcreative.domain.chip_upgraded",
                            def.name, DomainInstance.romanTier(newTier), formatStars(newStars))
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    private static ItemStack findFirstChip(Inventory inv, java.util.function.Predicate<ItemStack> predicate) {
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (!s.isEmpty() && s.getItem() instanceof DomainMemoryChipItem && predicate.test(s)) {
                return s;
            }
        }
        for (int i = 0; i < inv.offhand.size(); i++) {
            ItemStack s = inv.offhand.get(i);
            if (!s.isEmpty() && s.getItem() instanceof DomainMemoryChipItem && predicate.test(s)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    public static String formatStars(int stars) {
        return switch (Math.max(1, Math.min(3, stars))) {
            case 3 -> "★★★";
            case 2 -> "★★☆";
            default -> "★☆☆";
        };
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isImprinted(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (!isImprinted(stack)) return super.getName(stack);
        int t = tier(stack);
        return super.getName(stack).copy().withStyle(TIER_COLORS[t - 1]);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!isImprinted(stack)) {
            tooltip.add(Component.translatable("tooltip.simcreative.memory_chip.blank").withStyle(ChatFormatting.GRAY));
            return;
        }
        int t = tier(stack);
        int s = stars(stack);
        boolean boss = isBoss(stack);
        tooltip.add(Component.translatable("tooltip.simcreative.memory_chip.record",
                        domainName(stack), DomainInstance.romanTier(t))
                .withStyle(TIER_COLORS[t - 1]));
        tooltip.add(Component.translatable("tooltip.simcreative.memory_chip.stars", formatStars(s))
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.simcreative.memory_chip.power",
                        String.format("%,d", DomainSimulatorBlockEntity.fePerTickFor(t, boss)))
                .withStyle(ChatFormatting.GRAY));
    }
}
