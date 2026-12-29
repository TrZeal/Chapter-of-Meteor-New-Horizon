package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;

/**
 * Isolated optional-mod bridge for Sophisticated Backpacks / Sophisticated Core.
 * Safely resizes the backing {@link InventoryHandler} & {@link UpgradeHandler} of an already-opened
 * backpack when Backpack Plus is applied or inherited into a higher tier without losing any contents.
 */
final class BackpackPlusStorageBridge {
    private BackpackPlusStorageBridge() {}

    static boolean needsStorageSync(ItemStack stack, int targetInv, int targetUpg) {
        try {
            IBackpackWrapper wrapper = BackpackWrapper.fromStack(stack);
            if (wrapper == null || wrapper.getContentsUuid().isEmpty()) {
                return false;
            }
            InventoryHandler inv = wrapper.getInventoryHandler();
            UpgradeHandler upg = wrapper.getUpgradeHandler();
            return (inv != null && inv.getSlots() < targetInv)
                || (upg != null && upg.getSlots() < targetUpg);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean syncWrapperSlots(ItemStack stack, int targetInv, int targetUpg) {
        try {
            IBackpackWrapper wrapper = BackpackWrapper.fromStack(stack);
            if (wrapper == null) {
                return false;
            }
            boolean changed = false;
            if (wrapper.getContentsUuid().isPresent()) {
                InventoryHandler inv = wrapper.getInventoryHandler();
                UpgradeHandler upg = wrapper.getUpgradeHandler();
                int curInv = inv != null ? inv.getSlots() : 0;
                int curUpg = upg != null ? upg.getSlots() : 0;
                if (curInv < targetInv || curUpg < targetUpg) {
                    wrapper.setSlotNumbers(Math.max(curInv, targetInv), Math.max(curUpg, targetUpg));
                    InventoryHandler afterInv = wrapper.getInventoryHandler();
                    UpgradeHandler afterUpg = wrapper.getUpgradeHandler();
                    if ((afterInv != null && afterInv.getSlots() < targetInv)
                            || (afterUpg != null && afterUpg.getSlots() < targetUpg)) {
                        wrapper.onContentsNbtUpdated();
                    }
                    changed = true;
                }
            }
            return changed;
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.warn("BackpackPlusStorageBridge failed to sync slots for {}", stack, t);
            return false;
        }
    }
}
