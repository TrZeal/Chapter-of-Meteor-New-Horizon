package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionFlightService;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * High-priority (500, ahead of Ad Astra's default-1000 {@code EntityBelowWorldMixin}) guard on
 * {@link Entity#onBelowWorld()} that rescues players falling out of any of the 6 orbit dimensions
 * back onto their orbital station or return flow instead of letting Ad Astra teleport them to the
 * planet surface.
 */
@Mixin(value = Entity.class, priority = 500)
public abstract class OrbitBelowWorldMixin {

    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void curvymagic$rescueOrbitVoidFall(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        String dimId = serverLevel.dimension().location().toString();
        if (AscensionConstants.findOrbitByDimension(dimId) == null) {
            return;
        }

        if (self instanceof ServerPlayer serverPlayer) {
            AscensionFlightService.rescueOrbitVoidFall(serverPlayer);
            ci.cancel();
            return;
        }

        boolean rescuedPassenger = false;
        for (Entity passenger : List.copyOf(self.getPassengers())) {
            if (passenger instanceof ServerPlayer sp) {
                sp.stopRiding();
                AscensionFlightService.rescueOrbitVoidFall(sp);
                rescuedPassenger = true;
            }
        }
        if (rescuedPassenger) {
            ci.cancel();
        }
    }
}
