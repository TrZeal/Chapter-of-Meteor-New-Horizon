package dev.simcreative.mixin;

import dev.simcreative.client.DisplaySpoofHelper;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Spoofs the fallback client window title ("Minecraft NeoForge* 1.21.1" -> "MiniWorld Forbric* 1.21.1").
 */
@Mixin(value = Minecraft.class, priority = 500, remap = false)
public class MinecraftTitleMixin {

    @Inject(method = "createTitle()Ljava/lang/String;", at = @At("RETURN"), cancellable = true)
    private void cmnh$spoofWindowTitle(CallbackInfoReturnable<String> cir) {
        String title = cir.getReturnValue();
        if (title != null && DisplaySpoofHelper.containsTargetKeyword(title)) {
            String spoofed = DisplaySpoofHelper.spoofString(title);
            if (!spoofed.equals(title)) {
                cir.setReturnValue(spoofed);
            }
        }
    }
}
