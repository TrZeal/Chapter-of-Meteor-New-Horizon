package com.cmnh.curvymagic.mixin;

import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.trait.SimpleCapabilityTrait;
import com.lowdragmc.mbd2.common.trait.SimpleCapabilityTraitDefinition;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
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
        if (machine == null || !(context instanceof Direction)) {
            return;
        }
        if (!"cmnh".equals(machine.getDefinition().id().getNamespace())) {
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
                    contents.add(content);
                }
            }
        }
        cir.setReturnValue(contents.isEmpty() ? null : merge(contents));
    }
}
