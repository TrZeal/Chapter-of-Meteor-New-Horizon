package dev.simcreative.domain;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.simcreative.SimCreativeMod;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * 3D BlockEntityRenderer for the Genshin-inspired Floating Celestial Activation Sword
 * (simcreative:domain_pylon) suspended at the center of an Astral Domain arena (~2.85 blocks tall):
 * - Pointed alabaster-silver double-edged blade with glowing cyan-gold fuller core spine.
 * - Sculpted winged champagne-gold celestial crossguard with central amethyst-gold diamond gem.
 * - Wrapped royal-indigo grip and floating golden pommel crystal.
 * - Twin softly glowing rotating astral halo rings and overhead start-challenge prompt.
 */
public final class DomainPylonRenderer implements BlockEntityRenderer<DomainPylonBlockEntity> {
    private static final ResourceLocation MARBLE_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_marble.png");
    private static final ResourceLocation GOLD_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_gold.png");
    private static final ResourceLocation CURTAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/misc/domain_curtain.png");

    public DomainPylonRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public AABB getRenderBoundingBox(DomainPylonBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.5, 3.6, 1.5);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(DomainPylonBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        double timeSec = Util.getMillis() * 0.001;
        float bob = (float) Math.sin(timeSec * 2.3) * 0.085F;
        float spinDeg = (float) ((timeSec * 34.0) % 360.0);

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);

        VertexConsumer bladeVc = buffers.getBuffer(RenderType.entityCutoutNoCull(MARBLE_TEX));
        VertexConsumer goldVc = buffers.getBuffer(RenderType.entityCutoutNoCull(GOLD_TEX));
        VertexConsumer glowVc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));

        // 1. Horizontal luminous astral floor rune ring beneath the floating blade tip
        pose.pushPose();
        pose.translate(0.0, 0.16, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-timeSec * 26.0)));
        drawFlatRing(pose, glowVc, 0.44F, 0.54F, 0.0F, 16, 245, 214, 128, 185);
        drawFlatRing(pose, glowVc, 0.24F, 0.29F, 0.02F, 12, 130, 232, 255, 165);
        pose.popPose();

        // 2. Floating & gently spinning Celestial Sword body (tip pointing downward toward dais)
        pose.pushPose();
        pose.translate(0.0, bob, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(spinDeg));

        // Tapered pointed blade tip (y = 0.34 .. 0.72)
        drawBox(pose, bladeVc, -0.028F, 0.34F, -0.022F, 0.028F, 0.44F, 0.022F, 248, 252, 255, 255, LightTexture.FULL_BRIGHT);
        drawBox(pose, bladeVc, -0.056F, 0.44F, -0.026F, 0.056F, 0.56F, 0.026F, 244, 249, 255, 255, LightTexture.FULL_BRIGHT);
        drawBox(pose, bladeVc, -0.088F, 0.56F, -0.030F, 0.088F, 0.72F, 0.030F, 238, 244, 252, 255, LightTexture.FULL_BRIGHT);

        // Main double-edged broad blade body (y = 0.72 .. 1.92)
        drawBox(pose, bladeVc, -0.118F, 0.72F, -0.024F, 0.118F, 1.92F, 0.024F, 236, 243, 252, 255, LightTexture.FULL_BRIGHT);
        // Raised thicker central blade ridge (gives crisp diamond-cross-section sword silhouette)
        drawBox(pose, bladeVc, -0.062F, 0.66F, -0.044F, 0.062F, 1.92F, 0.044F, 252, 254, 255, 255, LightTexture.FULL_BRIGHT);
        // Luminous cyan-gold fuller energy channel running down the center of the blade
        drawBox(pose, glowVc, -0.024F, 0.52F, -0.048F, 0.024F, 1.88F, 0.048F, 132, 238, 255, 235, LightTexture.FULL_BRIGHT);

        // Gold ricasso collar right below crossguard (y = 1.76 .. 1.92)
        drawBox(pose, goldVc, -0.145F, 1.82F, -0.052F, 0.145F, 1.93F, 0.052F, 255, 246, 215, 255, LightTexture.FULL_BRIGHT);

        // Winged celestial champagne-gold crossguard (y = 1.92 .. 2.12, spanning ~0.92 wide)
        drawBox(pose, goldVc, -0.24F, 1.93F, -0.072F, 0.24F, 2.09F, 0.072F, 255, 248, 224, 255, LightTexture.FULL_BRIGHT);
        // Swept wing arms left & right
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(side * 0.22F, 2.01F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(side * 16.0F));
            drawBox(pose, goldVc, side < 0 ? -0.24F : 0.0F, -0.055F, -0.052F, side < 0 ? 0.0F : 0.24F, 0.055F, 0.052F,
                    255, 246, 218, 255, LightTexture.FULL_BRIGHT);
            drawBox(pose, goldVc, side < 0 ? -0.34F : 0.20F, -0.032F, -0.036F, side < 0 ? -0.20F : 0.34F, 0.042F, 0.036F,
                    252, 236, 192, 255, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        // Central glowing amethyst-gold star diamond gem mounted on both sides of the crossguard
        pose.pushPose();
        pose.translate(0.0F, 2.01F, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        drawBox(pose, glowVc, -0.082F, -0.082F, -0.086F, 0.082F, 0.082F, 0.086F, 214, 168, 255, 245, LightTexture.FULL_BRIGHT);
        drawBox(pose, glowVc, -0.048F, -0.048F, -0.092F, 0.048F, 0.048F, 0.092F, 255, 244, 200, 250, LightTexture.FULL_BRIGHT);
        pose.popPose();

        // Wrapped royal-indigo & gold grip (y = 2.09 .. 2.52)
        drawBox(pose, bladeVc, -0.052F, 2.09F, -0.052F, 0.052F, 2.52F, 0.052F, 72, 68, 108, 255, LightTexture.FULL_BRIGHT);
        // Subtle gold grip rings
        drawBox(pose, goldVc, -0.062F, 2.20F, -0.062F, 0.062F, 2.24F, 0.062F, 255, 244, 212, 255, LightTexture.FULL_BRIGHT);
        drawBox(pose, goldVc, -0.062F, 2.36F, -0.062F, 0.062F, 2.40F, 0.062F, 255, 244, 212, 255, LightTexture.FULL_BRIGHT);

        // Pommel cap & floating diamond pommel crystal (y = 2.52 .. 2.84)
        drawBox(pose, goldVc, -0.088F, 2.52F, -0.088F, 0.088F, 2.60F, 0.088F, 255, 248, 224, 255, LightTexture.FULL_BRIGHT);
        pose.pushPose();
        pose.translate(0.0F, 2.74F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(45.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        drawBox(pose, glowVc, -0.072F, -0.072F, -0.072F, 0.072F, 0.072F, 0.072F, 255, 226, 138, 245, LightTexture.FULL_BRIGHT);
        pose.popPose();

        // Slender tilted celestial halo ring orbiting the crossguard
        pose.pushPose();
        pose.translate(0.0F, 2.01F, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(68.0F));
        pose.mulPose(Axis.ZP.rotationDegrees((float) (timeSec * 52.0)));
        drawFlatRing(pose, glowVc, 0.56F, 0.61F, 0.0F, 16, 255, 224, 140, 190);
        pose.popPose();

        pose.popPose();

        // 3. Clean floating overhead start prompt right above the sword pommel
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Component label = Component.translatable("gui.simcreative.domain.sword_prompt");
        pose.pushPose();
        pose.translate(0.0, 3.16 + bob * 0.5F, 0.0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-0.022F, -0.022F, 0.022F);
        Matrix4f mat = pose.last().pose();
        float x = -font.width(label) / 2.0F;
        font.drawInBatch(label, x, 0.0F, 0xFFF5D57A, false, mat, buffers,
                Font.DisplayMode.NORMAL, 0x9912101E, LightTexture.FULL_BRIGHT);
        pose.popPose();

        pose.popPose();
    }

    private static void drawFlatRing(PoseStack pose, VertexConsumer vc,
                                     float rIn, float rOut, float y, int segs,
                                     int r, int g, int b, int a) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        for (int i = 0; i < segs; i++) {
            double a0 = 2.0 * Math.PI * i / segs;
            double a1 = 2.0 * Math.PI * (i + 1) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            // Top face (+Y)
            vtx(vc, m, p, c0 * rIn, y, s0 * rIn, 0, 0, 0, 1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c0 * rOut, y, s0 * rOut, 1, 0, 0, 1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c1 * rOut, y, s1 * rOut, 1, 1, 0, 1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c1 * rIn, y, s1 * rIn, 0, 1, 0, 1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            // Bottom face (-Y)
            vtx(vc, m, p, c1 * rIn, y, s1 * rIn, 0, 1, 0, -1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c1 * rOut, y, s1 * rOut, 1, 1, 0, -1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c0 * rOut, y, s0 * rOut, 1, 0, 0, -1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
            vtx(vc, m, p, c0 * rIn, y, s0 * rIn, 0, 0, 0, -1, 0, r, g, b, a, LightTexture.FULL_BRIGHT);
        }
    }

    private static void drawBox(PoseStack pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int r, int g, int b, int a, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float w = Math.max(0.01F, x1 - x0);
        float h = Math.max(0.01F, y1 - y0);
        float d = Math.max(0.01F, z1 - z0);

        vtx(vc, m, p, x0, y0, z1, 0, h, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z1, w, h, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, w, 0, 0, 0, 1, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z1, 0, 0, 0, 0, 1, r, g, b, a, light);

        vtx(vc, m, p, x1, y0, z0, 0, h, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z0, w, h, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, w, 0, 0, 0, -1, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, 0, 0, 0, 0, -1, r, g, b, a, light);

        vtx(vc, m, p, x0, y0, z0, 0, h, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z1, d, h, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z1, d, 0, -1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, 0, 0, -1, 0, 0, r, g, b, a, light);

        vtx(vc, m, p, x1, y0, z1, 0, h, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z0, d, h, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, d, 0, 1, 0, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, 0, 0, 1, 0, 0, r, g, b, a, light);

        vtx(vc, m, p, x0, y1, z1, 0, d, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z1, w, d, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y1, z0, w, 0, 0, 1, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y1, z0, 0, 0, 0, 1, 0, r, g, b, a, light);

        vtx(vc, m, p, x0, y0, z0, 0, d, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z0, w, d, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x1, y0, z1, w, 0, 0, -1, 0, r, g, b, a, light);
        vtx(vc, m, p, x0, y0, z1, 0, 0, 0, -1, 0, r, g, b, a, light);
    }

    private static void vtx(VertexConsumer vc, Matrix4f mat, PoseStack.Pose pose,
                            float x, float y, float z, float u, float v,
                            float nx, float ny, float nz,
                            int r, int g, int b, int a, int light) {
        vc.addVertex(mat, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
