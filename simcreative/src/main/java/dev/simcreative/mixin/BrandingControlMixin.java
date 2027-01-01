package dev.simcreative.mixin;

import dev.simcreative.client.DisplaySpoofHelper;
import net.neoforged.neoforge.internal.BrandingControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.BiConsumer;

/**
 * Spoofs display-only TitleScreen branding callbacks ("Minecraft 1.21.1" -> "MiniWorld 1.21.1",
 * "ModernFix ..." -> "ClassicFix ...", "NeoForge 21.1.x" -> "Forbric 21.1.x") while leaving
 * getClientBranding()/getServerBranding() completely untouched for protocol and network compatibility.
 */
@Mixin(value = BrandingControl.class, priority = 500, remap = false)
public class BrandingControlMixin {

    @ModifyVariable(
            method = "forEachLine(ZZLjava/util/function/BiConsumer;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static BiConsumer<Integer, String> cmnh$spoofBrandingLine(BiConsumer<Integer, String> consumer) {
        if (consumer == null || !DisplaySpoofHelper.isTitleScreenActive()) return consumer;
        return (line, text) -> consumer.accept(line, DisplaySpoofHelper.spoofString(text));
    }

    @ModifyVariable(
            method = "forEachAboveCopyrightLine(Ljava/util/function/BiConsumer;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static BiConsumer<Integer, String> cmnh$spoofAboveCopyrightLine(BiConsumer<Integer, String> consumer) {
        if (consumer == null || !DisplaySpoofHelper.isTitleScreenActive()) return consumer;
        return (line, text) -> consumer.accept(line, DisplaySpoofHelper.spoofString(text));
    }
}
