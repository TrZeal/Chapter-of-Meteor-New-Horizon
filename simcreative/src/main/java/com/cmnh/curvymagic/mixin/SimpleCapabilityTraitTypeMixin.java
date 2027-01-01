package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.bridge.GreenhousePlantingManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.trait.SimpleCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.SimpleCapabilityTraitDefinition;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mirrors Mekanism's {@code TileComponentConfig#isCapabilityDisabled} behavior
 * for CMNH MBD2 hatches: when a side's {@code capabilityIO} is {@link IO#NONE},
 * returns {@code null} instead of a wrapped no-op handler so external pipes,
 * cables, and hoppers physically disconnect from disabled faces.
 *
 * <p>For {@code cmnh:planting_hatch}, also wraps the exposed {@link IItemHandler}
 * via {@link GreenhousePlantingManager#wrapExternalPlantingHandler} so external
 * pipes/hoppers immediately reject insertions into slots outside the currently
 * formed greenhouse tier ({@code 25 / 49 / 81}) or while locked in {@code FAILED_CLOSED}.</p>
 */
@Mixin(value = SimpleCapabilityTraitDefinition.Type.class, remap = false)
public abstract class SimpleCapabilityTraitTypeMixin<T, C> {
    @Shadow
    @Nullable
    protected abstract T merge(List<T> contents);

    @SuppressWarnings("unchecked")
    @Inject(method = "getCapContent", at = @At("HEAD"), cancellable = true)
    private void curvyMagic$hideDisabledCmnhSides(
        MBDMachine machine,
        C context,
        CallbackInfoReturnable<T> cir
    ) {
        if (machine == null) {
            return;
        }
        if (!"cmnh".equals(machine.getDefinition().id().getNamespace())) {
            return;
        }

        boolean isPlantingHatch = HatchSideConfigManager.ID_PLANTING.equals(machine.getDefinition().id());
        if (!(context instanceof Direction) && !isPlantingHatch) {
            return;
        }

        List<T> contents = new ArrayList<>();
        for (var trait : machine.getAdditionalTraits()) {
            if (trait instanceof SimpleCapabilityTrait<?, ?> capabilityTrait
                && capabilityTrait.getDefinition().type() == (Object) this) {
                var typedTrait = (SimpleCapabilityTrait<T, C>) capabilityTrait;
                IO io = typedTrait.getCapabilityIO(context);
                if (io == IO.NONE) {
                    continue;
                }
                T content = typedTrait.getCapContent(io);
                if (content != null) {
                    if (isPlantingHatch && content instanceof IItemHandler ih) {
                        content = (T) GreenhousePlantingManager.wrapExternalPlantingHandler(machine, ih);
                    }
                    contents.add(content);
                }
            }
        }
        if (contents.isEmpty()) {
            cir.setReturnValue(null);
            return;
        }
        T merged = merge(contents);
        if (isPlantingHatch && merged instanceof IItemHandler mergedIh
            && !GreenhousePlantingManager.isWrappedPlantingHandler(mergedIh)) {
            merged = (T) GreenhousePlantingManager.wrapExternalPlantingHandler(machine, mergedIh);
        }
        cir.setReturnValue(merged);
    }
}
