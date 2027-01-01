package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.AscensionNetwork;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts Ad Astra {@link Rocket} launch ignition (manual and launchpad redstone),
 * per-tick flight plane-crossing / airburst handling, and native planet-selection GUI opening.
 */
@Mixin(value = Rocket.class, remap = false)
public abstract class AdAstraRocketMixin {
    @Unique
    private static final double DEFAULT_ATMOSPHERE_LEAVE_Y = 600.0;

    @Unique
    private static final ThreadLocal<Boolean> CMNH_IN_REDSTONE_LAUNCH =
        ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Unique
    @Nullable
    private AscensionFlightService.RocketTickFuelSnapshot curvymagic$tickFuelSnapshot;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void curvymagic$captureRocketTickFuelHead(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel)) {
            curvymagic$tickFuelSnapshot = null;
            return;
        }
        curvymagic$tickFuelSnapshot = AscensionFlightService.captureRocketTickFuelHead(self);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private void curvymagic$checkRocketTickFuelReturn(CallbackInfo ci) {
        AscensionFlightService.RocketTickFuelSnapshot snap = curvymagic$tickFuelSnapshot;
        curvymagic$tickFuelSnapshot = null;
        if (snap == null) return;
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel)) return;
        AscensionFlightService.onRocketTickFuelReturn(self, snap);
    }

    @Inject(method = "initiateLaunchSequence", at = @At("HEAD"), cancellable = true, require = 0)
    private void curvymagic$preflightUnifiedIgnition(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide()) {
            // Never start an unapproved local client countdown; server approval syncs IS_LAUNCHING via EntityData.
            if (!curvymagic$isLaunchingOrFlying(self)) {
                ci.cancel();
            }
            return;
        }
        if (!(self.level() instanceof ServerLevel)) {
            return;
        }

        boolean isRedstone = Boolean.TRUE.equals(CMNH_IN_REDSTONE_LAUNCH.get());
        ServerPlayer pilot = curvymagic$resolvePilot(self);
        AscensionFlightService.IgnitionDecision decision =
            AscensionFlightService.preflightRocketIgnition(self, pilot, isRedstone);
        if (!decision.allowLaunch()) {
            AscensionNetwork.clearRocketLaunchStateReflective(self);
            if (pilot != null) {
                AscensionNetwork.sendRocketLaunchDenied(pilot, self.getId());
            }
            ci.cancel();
        }
    }

    @Inject(method = "launchPadTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void curvymagic$guardRedstoneLaunchPadHead(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (curvymagic$isLaunchingOrFlying(self)) {
            return;
        }
        if (self.tickCount % 5 != 0) {
            return;
        }
        if (!curvymagic$hasRedstoneSignalNearPad(serverLevel, self.blockPosition())) {
            return;
        }

        ServerPlayer pilot = curvymagic$resolvePilot(self);
        if (pilot == null) {
            // Block unmanned redstone launch cleanly without touching any station state or ledger.
            ci.cancel();
            return;
        }

        // Only mark redstone context; actual preflight runs inside initiateLaunchSequence
        // after Ad Astra natively confirms pad POWERED + hasEnoughFuel().
        CMNH_IN_REDSTONE_LAUNCH.set(Boolean.TRUE);
    }

    @Inject(method = "launchPadTick", at = @At("RETURN"), require = 0)
    private void curvymagic$guardRedstoneLaunchPadReturn(CallbackInfo ci) {
        CMNH_IN_REDSTONE_LAUNCH.remove();
    }

    @Inject(method = "flightTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void curvymagic$handleAscensionFlightTick(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel)) {
            return;
        }
        if (AscensionFlightService.onRocketFlightTick(self)) {
            ci.cancel();
            return;
        }

        // Defense-in-depth: even if AdAstraConfig.atmosphereLeave is lowered below 500,
        // never allow native flightTick to open PlanetsMenu or trigger native explosion.
        double atmosphereLeave = curvymagic$readAtmosphereLeaveY();
        if (self.getY() >= atmosphereLeave - 1.0) {
            Vec3 currentMotion = self.getDeltaMovement();
            double climbY = Math.max(currentMotion.y, 1.5);
            self.setDeltaMovement(0.0, climbY, 0.0);
            self.move(MoverType.SELF, self.getDeltaMovement());
            AscensionFlightService.onRocketFlightTick(self);
            ci.cancel();
        }
    }

    @Inject(method = "consumeFuel", at = @At("RETURN"), require = 0)
    private void curvymagic$syncPersistedFuelAfterConsume(boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (simulate || !Boolean.TRUE.equals(cir.getReturnValue())) return;
        Entity self = (Entity) (Object) this;
        if (!(self.level() instanceof ServerLevel sl)) return;
        AscensionFlightService.onRocketNativeFuelConsumed(self);
        if (curvymagic$tickFuelSnapshot != null) {
            ServerLevel ow = sl.getServer() != null ? sl.getServer().overworld() : null;
            long nowTick = ow != null ? ow.getGameTime() : sl.getGameTime();
            curvymagic$tickFuelSnapshot = curvymagic$tickFuelSnapshot.withPostConsumeMarkerTick(nowTick);
        }
    }

    @Inject(method = "openPlanetsScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private void curvymagic$blockNativePlanetsScreen(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level() instanceof ServerLevel) {
            ci.cancel();
        }
    }

    @Unique
    @Nullable
    private static ServerPlayer curvymagic$resolvePilot(Entity rocket) {
        Entity controlling = rocket.getControllingPassenger();
        if (controlling instanceof ServerPlayer sp) {
            return sp;
        }
        Entity first = rocket.getFirstPassenger();
        if (first instanceof ServerPlayer sp) {
            return sp;
        }
        for (Entity passenger : rocket.getPassengers()) {
            if (passenger instanceof ServerPlayer sp) {
                return sp;
            }
        }
        return null;
    }

    @Unique
    private static boolean curvymagic$isLaunchingOrFlying(Entity rocket) {
        for (String methodName : new String[] { "isLaunching", "isFlying", "hasLaunched" }) {
            try {
                Method m = rocket.getClass().getMethod(methodName);
                Object res = m.invoke(rocket);
                if (res instanceof Boolean b && b) {
                    return true;
                }
            } catch (Throwable ignored) {
                // Method absent in this build; try next candidate.
            }
        }
        try {
            Method m = rocket.getClass().getMethod("launchTicks");
            Object res = m.invoke(rocket);
            if (res instanceof Number n && n.intValue() > 0) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Unique
    private static boolean curvymagic$hasRedstoneSignalNearPad(ServerLevel level, BlockPos rocketPos) {
        BlockPos base = rocketPos.below();
        if (level.hasNeighborSignal(rocketPos) || level.hasNeighborSignal(base)) {
            return true;
        }
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos checkPos = base.offset(dx, dy, dz);
                    if (level.hasNeighborSignal(checkPos)) {
                        return true;
                    }
                    BlockState state = level.getBlockState(checkPos);
                    if (state.hasProperty(BlockStateProperties.POWERED)
                        && state.getValue(BlockStateProperties.POWERED)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Unique
    private static double curvymagic$readAtmosphereLeaveY() {
        try {
            Class<?> cfg = Class.forName("earth.terrarium.adastra.common.config.AdAstraConfig");
            Field f = cfg.getField("atmosphereLeave");
            Object val = f.get(null);
            if (val instanceof Number n) {
                return n.doubleValue();
            }
        } catch (Throwable ignored) {
        }
        return DEFAULT_ATMOSPHERE_LEAVE_Y;
    }
}
