package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.DimensionGateGuard;
import earth.terrarium.adastra.common.utils.ModUtils;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks unauthorized direct calls into Ad Astra's {@link ModUtils#land} helper so native landing
 * packets and screens cannot bypass the Dimensional Ascension Station ticket authority.
 */
@Mixin(value = ModUtils.class, remap = false)
public abstract class AdAstraModUtilsMixin {

    @Inject(
        method = "land(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private static void curvymagic$guardLandServerLevel(
        ServerPlayer player,
        ServerLevel targetLevel,
        Vec3 pos,
        CallbackInfo ci
    ) {
        String targetDim = targetLevel != null ? targetLevel.dimension().location().toString() : null;
        if (curvymagic$shouldDenyLand(player, targetDim)) {
            ci.cancel();
        }
    }

    @Inject(
        method = "land(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/phys/Vec3;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private static void curvymagic$guardLandResourceKey(
        ServerPlayer player,
        ResourceKey<Level> targetKey,
        Vec3 pos,
        CallbackInfo ci
    ) {
        String targetDim = targetKey != null ? targetKey.location().toString() : null;
        if (curvymagic$shouldDenyLand(player, targetDim)) {
            ci.cancel();
        }
    }

    @Inject(
        method = "land(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private static void curvymagic$guardLandEntity(
        Entity entity,
        ServerLevel targetLevel,
        Vec3 pos,
        CallbackInfo ci
    ) {
        if (entity instanceof ServerPlayer player) {
            String targetDim = targetLevel != null ? targetLevel.dimension().location().toString() : null;
            if (curvymagic$shouldDenyLand(player, targetDim)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "openPlanetsScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private static void curvymagic$blockOpenPlanetsScreen(CallbackInfo ci) {
        ci.cancel();
    }

    @Unique
    private static boolean curvymagic$shouldDenyLand(@Nullable ServerPlayer player, @Nullable String targetDim) {
        if (player == null) {
            return false;
        }
        if (targetDim != null && AscensionFlightService.hasAuthorizedTransferTicket(player.getUUID(), targetDim)) {
            return false;
        }
        player.displayClientMessage(
            Component.literal(DimensionGateGuard.MSG_USE_STATION).withStyle(ChatFormatting.RED),
            true
        );
        return true;
    }
}
