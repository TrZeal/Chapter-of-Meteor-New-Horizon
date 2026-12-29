package com.cmnh.curvymagic.bridge;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/**
 * Per-backpack "Backpack Plus" expansion data & tier scaling for Sophisticated Backpacks.
 * Normal crafted backpacks use standard capacities; forging any tier with the
 * {@code curvy_magic:backpack_plus_smithing_template} + a wooden chest activates expanded
 * slots & upgrade slots that permanently inherit across all higher tier upgrades.
 */
public final class BackpackPlusHelper {
    public static final String NBT_FLAG = "cmnh_backpack_plus";
    private static final ResourceLocation COMP_INV_SLOTS =
        ResourceLocation.fromNamespaceAndPath("sophisticatedcore", "number_of_inventory_slots");
    private static final ResourceLocation COMP_UPG_SLOTS =
        ResourceLocation.fromNamespaceAndPath("sophisticatedcore", "number_of_upgrade_slots");

    public record TierSpec(
        String itemId,
        int normalInvSlots,
        int normalUpgSlots,
        int plusInvSlots,
        int plusUpgSlots
    ) {}

    private static final Map<ResourceLocation, TierSpec> TIERS = new LinkedHashMap<>();

    static {
        registerTier("sophisticatedbackpacks:backpack", 27, 1, 54, 3);
        registerTier("sophisticatedbackpacks:copper_backpack", 45, 1, 96, 5);
        registerTier("sophisticatedbackpacks:iron_backpack", 54, 2, 144, 7);
        registerTier("sophisticatedbackpacks:gold_backpack", 81, 3, 216, 9);
        registerTier("sophisticatedbackpacks:diamond_backpack", 108, 5, 288, 11);
        registerTier("sophisticatedbackpacks:netherite_backpack", 120, 7, 432, 14);
    }

    private static void registerTier(String id, int normalInv, int normalUpg, int plusInv, int plusUpg) {
        TIERS.put(ResourceLocation.parse(id), new TierSpec(id, normalInv, normalUpg, plusInv, plusUpg));
    }

    private BackpackPlusHelper() {}

    @Nullable
    public static TierSpec getTier(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? null : TIERS.get(key);
    }

    public static boolean isBackpack(@Nullable ItemStack stack) {
        return getTier(stack) != null;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static DataComponentType<Integer> invSlotsComponent() {
        DataComponentType<?> raw = BuiltInRegistries.DATA_COMPONENT_TYPE.get(COMP_INV_SLOTS);
        return (DataComponentType<Integer>) raw;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static DataComponentType<Integer> upgSlotsComponent() {
        DataComponentType<?> raw = BuiltInRegistries.DATA_COMPONENT_TYPE.get(COMP_UPG_SLOTS);
        return (DataComponentType<Integer>) raw;
    }

    public static int getRecordedInvSlots(ItemStack stack, int fallback) {
        DataComponentType<Integer> comp = invSlotsComponent();
        if (comp == null) return fallback;
        Integer val = stack.get(comp);
        return val != null ? val : fallback;
    }

    public static int getRecordedUpgSlots(ItemStack stack, int fallback) {
        DataComponentType<Integer> comp = upgSlotsComponent();
        if (comp == null) return fallback;
        Integer val = stack.get(comp);
        return val != null ? val : fallback;
    }

    public static boolean hasExplicitFlag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null || cd.isEmpty()) return false;
        return cd.copyTag().getBoolean(NBT_FLAG);
    }

    /**
     * True if this backpack has the Backpack Plus expansion attribute — checked via BOTH
     * our persistent custom_data flag AND slot thresholds so even placed-and-broken backpacks
     * never lose their expanded status.
     */
    public static boolean hasBackpackPlus(@Nullable ItemStack stack) {
        TierSpec tier = getTier(stack);
        if (tier == null) return false;
        if (hasExplicitFlag(stack)) return true;
        int inv = getRecordedInvSlots(stack, 0);
        int upg = getRecordedUpgSlots(stack, 0);
        return inv >= tier.plusInvSlots() && upg >= tier.plusUpgSlots();
    }

    /**
     * Marks this backpack stack with the Backpack Plus attribute and updates its SophisticatedCore
     * slot components to at least its current tier's expanded capacity.
     *
     * @param syncLiveStorage true ONLY on real owned/crafted server stacks (never during recipe preview!)
     * @return true if the stack or live storage was updated
     */
    public static boolean applyBackpackPlus(ItemStack stack, boolean syncLiveStorage) {
        TierSpec tier = getTier(stack);
        if (tier == null) return false;

        boolean changed = false;
        if (!hasExplicitFlag(stack)) {
            CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
            CompoundTag tag = existing != null ? existing.copyTag() : new CompoundTag();
            tag.putBoolean(NBT_FLAG, true);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            changed = true;
        }

        int targetInv = Math.max(getRecordedInvSlots(stack, 0), tier.plusInvSlots());
        int targetUpg = Math.max(getRecordedUpgSlots(stack, 0), tier.plusUpgSlots());

        DataComponentType<Integer> invComp = invSlotsComponent();
        if (invComp != null) {
            Integer cur = stack.get(invComp);
            if (cur == null || cur < targetInv) {
                stack.set(invComp, targetInv);
                changed = true;
            }
        }

        DataComponentType<Integer> upgComp = upgSlotsComponent();
        if (upgComp != null) {
            Integer cur = stack.get(upgComp);
            if (cur == null || cur < targetUpg) {
                stack.set(upgComp, targetUpg);
                changed = true;
            }
        }

        if (syncLiveStorage && ModList.get().isLoaded("sophisticatedbackpacks")) {
            if (BackpackPlusStorageBridge.syncWrapperSlots(stack, targetInv, targetUpg)) {
                changed = true;
            }
        }
        return changed;
    }

    /**
     * If a backpack already carries the Backpack Plus attribute (e.g., right after upgrading from
     * Diamond -> Netherite in a Smithing Table or breaking a placed backpack), ensures its explicit
     * flag, slot components, and live BackpackStorage match its current tier's expanded capacity.
     */
    public static boolean ensureInherited(ItemStack stack) {
        if (!hasBackpackPlus(stack)) return false;
        TierSpec tier = getTier(stack);
        if (tier == null) return false;
        boolean needsFlag = !hasExplicitFlag(stack);
        boolean needsInv = getRecordedInvSlots(stack, 0) < tier.plusInvSlots();
        boolean needsUpg = getRecordedUpgSlots(stack, 0) < tier.plusUpgSlots();
        boolean needsStorage = ModList.get().isLoaded("sophisticatedbackpacks")
            && BackpackPlusStorageBridge.needsStorageSync(stack, tier.plusInvSlots(), tier.plusUpgSlots());
        if (!needsFlag && !needsInv && !needsUpg && !needsStorage) {
            return false;
        }
        return applyBackpackPlus(stack, true);
    }
}
