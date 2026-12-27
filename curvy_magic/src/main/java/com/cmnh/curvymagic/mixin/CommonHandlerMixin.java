package com.cmnh.curvymagic.mixin;

import com.cmnh.curvymagic.MagicPipeConfig;
import cyb0124.curvy_pipes.common.CommonHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = CommonHandler.class, remap = false)
public abstract class CommonHandlerMixin {
    @ModifyArg(
        method = "loadConfig()V",
        at = @At(
            value = "INVOKE",
            target = "Lcyb0124/curvy_pipes/common/CommonHandler;loadConfig(Ljava/lang/String;)V"
        ),
        index = 0
    )
    private static String curvymagic$ensureMagicPipesInConfig(String yaml) {
        return MagicPipeConfig.ensureMagicPipesPresent(yaml);
    }
}
