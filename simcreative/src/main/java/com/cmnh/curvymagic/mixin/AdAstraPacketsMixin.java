package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.DimensionGateGuard;
import earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket;
import earth.terrarium.adastra.common.network.packets.ServerboundLandOnSpaceStationPacket;
import earth.terrarium.adastra.common.network.packets.ServerboundLandPacket;
import java.lang.reflect.Method;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts Ad Astra's three native client-to-server planet landing and orbital station packets
 * before material deduction or teleportation can execute.
 */
@Mixin(
    targets = {
        "earth.terrarium.adastra.common.network.packets.ServerboundLandPacket$Type",
        "earth.terrarium.adastra.common.network.packets.ServerboundLandOnSpaceStationPacket$Type",
        "earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket$Type"
    },
    remap = false
)
public abstract class AdAstraPacketsMixin {

    @Inject(
        method = "handle(Learth/terrarium/adastra/common/network/packets/ServerboundLandPacket;)Ljava/util/function/Consumer;",
        at = @At("RETURN"),
        cancellable = true,
        require = 0
    )
    private void curvymagic$guardLandPacket(
        ServerboundLandPacket message,
        CallbackInfoReturnable<Consumer<Player>> cir
    ) {
        cir.setReturnValue(curvymagic$wrapAuthorizedConsumer(message, cir.getReturnValue()));
    }

    @Inject(
        method = "handle(Learth/terrarium/adastra/common/network/packets/ServerboundLandOnSpaceStationPacket;)Ljava/util/function/Consumer;",
        at = @At("RETURN"),
        cancellable = true,
        require = 0
    )
    private void curvymagic$guardLandOnStationPacket(
        ServerboundLandOnSpaceStationPacket message,
        CallbackInfoReturnable<Consumer<Player>> cir
    ) {
        cir.setReturnValue(curvymagic$wrapAuthorizedConsumer(message, cir.getReturnValue()));
    }

    @Inject(
        method = "handle(Learth/terrarium/adastra/common/network/packets/ServerboundConstructSpaceStationPacket;)Ljava/util/function/Consumer;",
        at = @At("RETURN"),
        cancellable = true,
        require = 0
    )
    private void curvymagic$guardConstructStationPacket(
        ServerboundConstructSpaceStationPacket message,
        CallbackInfoReturnable<Consumer<Player>> cir
    ) {
        cir.setReturnValue(curvymagic$wrapAuthorizedConsumer(message, cir.getReturnValue()));
    }

    @Unique
    private static Consumer<Player> curvymagic$wrapAuthorizedConsumer(
        @Nullable Object packet,
        @Nullable Consumer<Player> original
    ) {
        String targetDim = curvymagic$extractTargetDimension(packet);
        return player -> {
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return;
            }
            boolean hasTicket = targetDim != null
                && AscensionFlightService.hasAuthorizedTransferTicket(serverPlayer.getUUID(), targetDim);
            boolean adminMaintenance = serverPlayer.hasPermissions(2) && serverPlayer.getVehicle() == null;
            if (!hasTicket && !adminMaintenance) {
                serverPlayer.displayClientMessage(
                    Component.literal(DimensionGateGuard.MSG_USE_STATION).withStyle(ChatFormatting.RED),
                    true
                );
                return;
            }
            if (original != null) {
                original.accept(player);
            }
        };
    }

    @Unique
    @Nullable
    private static String curvymagic$extractTargetDimension(@Nullable Object packet) {
        if (packet == null) {
            return null;
        }
        for (String accessor : new String[] { "dimension", "planet", "orbit", "target" }) {
            try {
                Method m = packet.getClass().getMethod(accessor);
                Object val = m.invoke(packet);
                if (val instanceof ResourceKey<?> key) {
                    return key.location().toString();
                }
                if (val instanceof ResourceLocation rl) {
                    return rl.toString();
                }
            } catch (Throwable ignored) {
                // Accessor not present on this packet record; try next.
            }
        }
        return null;
    }
}
