package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.bridge.MagicBridgeResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "cyb0124.curvy_pipes.inv.FluidInv", remap = false)
public abstract class FluidInvMixin {
    @Redirect(
        method = "resolve(Lnet/minecraft/server/level/ServerLevel;IIIB)Lcyb0124/curvy_pipes/inv/FluidInv;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getCapability(Lnet/neoforged/neoforge/capabilities/BlockCapability;Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Ljava/lang/Object;"
        )
    )
    private static Object curvymagic$resolveFluidOrMagic(
        ServerLevel level,
        BlockCapability<?, ?> capability,
        BlockPos pos,
        Object context
    ) {
        return MagicBridgeResolver.resolve(level, capability, pos, context);
    }
}
