package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.ui.ProgressStyle;

/**
 * Client-only wrapper around Jade's native {@link ProgressStyle} that renders
 * CMNH resource/progress bars with the exact same scrolling pixel textures and
 * slow peristaltic feathered sheen wave as {@link CmnhModernUITheme} inside
 * Jade's native {@code BoxStyle.getNestedBox()}, while keeping bar text
 * vertically centered.
 */
@OnlyIn(Dist.CLIENT)
public final class JadeCenteredProgressStyle extends ProgressStyle {
    private static final ResourceLocation SHEEN_TEX =
        ResourceLocation.fromNamespaceAndPath(CurvyMagicMod.MODID, "textures/gui/bar_sheen_wave.png");

    private static final float TILE_PERIOD = 64.0f;
    private static final float BAR_V0 = 1.0f / 7.0f;
    private static final float BAR_V1 = 6.0f / 7.0f;
    private static final float SHEEN_SPAN = 104.0f;
    private static final float SHEEN_MIN_W = 38.0f;
    private static final float SHEEN_BREATH_W = 10.0f;

    private record BarVisualSpec(
        ResourceLocation texture,
        long scrollPeriodMs,
        long sheenPeriodMs,
        int sheenTint
    ) {}

    private static final BarVisualSpec SPEC_SOURCE = new BarVisualSpec(
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/gui/source_bar_xp.png"),
        11500L, 8500L, 0x2AF3E8FF
    );
    private static final BarVisualSpec SPEC_MANA = new BarVisualSpec(
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/gui/mana_bar_xp.png"),
        9800L, 7500L, 0x3AE0F8FF
    );
    private static final BarVisualSpec SPEC_ENERGY = new BarVisualSpec(
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/gui/energy_bar_xp.png"),
        7800L, 6200L, 0x3EDCFFE4
    );
    private static final BarVisualSpec SPEC_WATER = new BarVisualSpec(
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/gui/water_bar_xp.png"),
        13200L, 9600L, 0x34DBEAFE
    );
    private static final BarVisualSpec SPEC_PROGRESS = new BarVisualSpec(
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/gui/energy_bar_xp.png"),
        8800L, 7000L, 0x38D1FAE5
    );

    private final ProgressStyle delegate;
    @Nullable
    private BarVisualSpec barSpec;
    private int textColor = 0xFFFFFFFF;

    private JadeCenteredProgressStyle(int argbColor) {
        this.delegate = IElementHelper.get().progressStyle().color(argbColor);
        this.barSpec = matchSpec(argbColor);
    }

    public static JadeCenteredProgressStyle solid(int argbColor) {
        return new JadeCenteredProgressStyle(argbColor);
    }

    @Nullable
    private static BarVisualSpec matchSpec(int argbColor) {
        return switch (argbColor) {
            case 0xFF8B32D9 -> SPEC_SOURCE;
            case 0xFF0099DB -> SPEC_MANA;
            case 0xFF28A745 -> SPEC_ENERGY;
            case 0xFF2B6CB0 -> SPEC_WATER;
            case 0xFF10B981 -> SPEC_PROGRESS;
            default -> null;
        };
    }

    private static double peristalticPhase(double u) {
        double p = u + (0.15 / Math.PI) * Math.sin(4.0 * Math.PI * u);
        return ((p % 1.0) + 1.0) % 1.0;
    }

    @Override
    public ProgressStyle color(int color, int color2) {
        this.delegate.color(color, color2);
        this.barSpec = matchSpec(color);
        return this;
    }

    @Override
    public ProgressStyle textColor(int color) {
        this.textColor = color;
        this.delegate.textColor(color);
        return this;
    }

    @Override
    public void render(
        GuiGraphics graphics,
        float x,
        float y,
        float w,
        float h,
        float progress,
        @Nullable Component text
    ) {
        float clamped = Math.max(0.0f, Math.min(1.0f, progress));
        float fillW = clamped * w;
        BarVisualSpec spec = this.barSpec;

        if (spec != null && fillW > 0.25f && h > 0.25f) {
            renderAnimatedTextureBar(graphics, x, y, fillW, h, spec);
        } else {
            this.delegate.render(graphics, x, y, w, h, progress, null);
        }

        if (text != null) {
            Font font = Minecraft.getInstance().font;
            graphics.pose().pushPose();
            // Minecraft glyph + drop-shadow visual height is 8px (lineHeight=9 includes 1px bottom gap)
            graphics.pose().translate(x + 3.0f, y + (h - 8.0f) * 0.5f, 0.0f);
            graphics.drawString(font, text, 0, 0, this.textColor, true);
            graphics.pose().popPose();
        }
    }

    private static void renderAnimatedTextureBar(
        GuiGraphics graphics,
        float x,
        float y,
        float fillW,
        float h,
        BarVisualSpec spec
    ) {
        graphics.flush();
        Matrix4f mat = graphics.pose().last().pose();
        long now = Util.getMillis();

        double u = (double) (now % spec.scrollPeriodMs) / (double) spec.scrollPeriodMs;
        double su = (double) (now % spec.sheenPeriodMs) / (double) spec.sheenPeriodMs;
        float shift = Math.max(0.0f, Math.min(TILE_PERIOD, (float) (peristalticPhase(u) * TILE_PERIOD)));
        float sheenOffset = (float) (peristalticPhase(su) * SHEEN_SPAN);
        float pulse = (float) (0.5 + 0.5 * Math.sin(4.0 * Math.PI * su));
        float bandW = SHEEN_MIN_W + SHEEN_BREATH_W * pulse;

        float endX = x + fillW;
        float y1 = y + h;

        try {
            // Pass 1: Analytic UV-clipped tiled scrolling 64x7 pixel texture (zero scissor scaling drift)
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, spec.texture);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            BufferBuilder baseBuf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            boolean emittedBase = false;
            float curX = x;
            if (shift > 0.01f && curX < endX - 0.001f) {
                float tx = TILE_PERIOD - shift;
                float segW = Math.min(endX - curX, shift);
                float u0 = tx / TILE_PERIOD;
                float u1 = (tx + segW) / TILE_PERIOD;
                baseBuf.addVertex(mat, curX, y1, 0.0f).setUv(u0, BAR_V1);
                baseBuf.addVertex(mat, curX + segW, y1, 0.0f).setUv(u1, BAR_V1);
                baseBuf.addVertex(mat, curX + segW, y, 0.0f).setUv(u1, BAR_V0);
                baseBuf.addVertex(mat, curX, y, 0.0f).setUv(u0, BAR_V0);
                emittedBase = true;
                curX += segW;
            }
            while (curX < endX - 0.001f) {
                float segW = Math.min(endX - curX, TILE_PERIOD);
                float u1 = segW / TILE_PERIOD;
                baseBuf.addVertex(mat, curX, y1, 0.0f).setUv(0.0f, BAR_V1);
                baseBuf.addVertex(mat, curX + segW, y1, 0.0f).setUv(u1, BAR_V1);
                baseBuf.addVertex(mat, curX + segW, y, 0.0f).setUv(u1, BAR_V0);
                baseBuf.addVertex(mat, curX, y, 0.0f).setUv(0.0f, BAR_V0);
                emittedBase = true;
                curX += segW;
            }
            if (emittedBase) {
                BufferUploader.drawWithShader(baseBuf.buildOrThrow());
            }

            // Pass 2: Feathered bell-curve sheen wave analytically clipped to [x, x + fillW]
            float sa = ((spec.sheenTint >>> 24) & 0xFF) / 255.0f;
            float sr = ((spec.sheenTint >>> 16) & 0xFF) / 255.0f;
            float sg = ((spec.sheenTint >>> 8) & 0xFF) / 255.0f;
            float sb = (spec.sheenTint & 0xFF) / 255.0f;

            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, SHEEN_TEX);
            RenderSystem.setShaderColor(sr, sg, sb, sa);

            BufferBuilder sheenBuf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            boolean emittedSheen = false;
            for (float bx = x - SHEEN_SPAN + sheenOffset; bx < endX; bx += SHEEN_SPAN) {
                float clipL = Math.max(x, bx);
                float clipR = Math.min(endX, bx + bandW);
                if (clipR - clipL <= 0.01f) continue;
                float u0 = (clipL - bx) / bandW;
                float u1 = (clipR - bx) / bandW;
                sheenBuf.addVertex(mat, clipL, y1, 0.0f).setUv(u0, 1.0f);
                sheenBuf.addVertex(mat, clipR, y1, 0.0f).setUv(u1, 1.0f);
                sheenBuf.addVertex(mat, clipR, y, 0.0f).setUv(u1, 0.0f);
                sheenBuf.addVertex(mat, clipL, y, 0.0f).setUv(u0, 0.0f);
                emittedSheen = true;
            }
            if (emittedSheen) {
                BufferUploader.drawWithShader(sheenBuf.buildOrThrow());
            }
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }
}
