package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.bridge.GreenhousePlantingManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts MBD2's native {@link ItemSlotCapabilityTrait#handleAutoIO} strictly for
 * {@code cmnh:planting_hatch} so side-config Auto-Pull / Auto-Eject always routes through
 * {@link GreenhousePlantingManager#handlePlantingHatchAutoIO} (enforcing formed tier slot bounds
 * 25/49/81, unformed pull refusal, and {@code FAILED_CLOSED} lock on both pull and eject).
 * All other hatches and machines are completely untouched.
 */
@Mixin(value = ItemSlotCapabilityTrait.class, remap = false)
public abstract class ItemSlotCapabilityTraitMixin {
    @Inject(method = "handleAutoIO", at = @At("HEAD"), cancellable = true)
    private void curvyMagic$guardPlantingHatchAutoIO(
        BlockPos port,
        Direction side,
        IO io,
        CallbackInfo ci
    ) {
        ItemSlotCapabilityTrait self = (ItemSlotCapabilityTrait) (Object) this;
        MBDMachine machine = self.getMachine();
        if (machine == null || !HatchSideConfigManager.ID_PLANTING.equals(machine.getDefinition().id())) {
            return;
        }
        ci.cancel();
        GreenhousePlantingManager.handlePlantingHatchAutoIO(self, machine, port, side, io);
    }
}
