package dev.simcreative.mixin;

import dev.simcreative.client.DisplaySpoofHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Intercepts Font width/split/drawInBatch calls strictly when inside the F3 debug overlay
 * or main menu (TitleScreen) render scope, ensuring both Vanilla F3, BetterF3, and FancyMenu
 * measure and draw the spoofed display strings with accurate box widths and alignment.
 */
@Mixin(value = Font.class, priority = 100, remap = false)
public class FontMixin {

    @ModifyVariable(
            method = "drawInBatch(Ljava/lang/String;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private String cmnh$spoofDrawBatchString10(String text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofString(text) : text;
    }

    @ModifyVariable(
            method = "drawInBatch(Ljava/lang/String;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;IIZ)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private String cmnh$spoofDrawBatchString(String text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofString(text) : text;
    }

    @ModifyVariable(
            method = "drawInBatch(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private FormattedCharSequence cmnh$spoofDrawBatchSequence(FormattedCharSequence text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofSequence(text) : text;
    }

    @ModifyVariable(
            method = "drawInBatch8xOutline(Lnet/minecraft/util/FormattedCharSequence;FFIILorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private FormattedCharSequence cmnh$spoofOutlineSequence(FormattedCharSequence text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofSequence(text) : text;
    }

    @ModifyVariable(
            method = "width(Ljava/lang/String;)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private String cmnh$spoofWidthString(String text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofString(text) : text;
    }

    @ModifyVariable(
            method = "width(Lnet/minecraft/network/chat/FormattedText;)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private FormattedText cmnh$spoofWidthFormattedText(FormattedText text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofFormattedText(text) : text;
    }

    @ModifyVariable(
            method = "width(Lnet/minecraft/util/FormattedCharSequence;)I",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private FormattedCharSequence cmnh$spoofWidthSequence(FormattedCharSequence text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofSequence(text) : text;
    }

    @ModifyVariable(
            method = "split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private FormattedText cmnh$spoofSplitFormattedText(FormattedText text) {
        return DisplaySpoofHelper.isActive() ? DisplaySpoofHelper.spoofFormattedText(text) : text;
    }
}
