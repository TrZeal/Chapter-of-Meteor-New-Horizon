package dev.simcreative.domain;

import com.mojang.blaze3d.systems.RenderSystem;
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
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 3D BlockEntityRenderer for the Automated Astral Domain Gate (simcreative:auto_domain_gate):
 * - White alabaster-quartz temple archway with brushed champagne-gold & soft cyan-teal arcane-tech trims.
 * - While running: opens a shimmering tier-colored curtain, projects the target Boss 3D hologram
 *   or Artifact emblem, and orbits 1..4 luminous miniature automation drones around the doorway.
 * - Shows a crisp overhead status banner with domain name, progress %, and active robot count.
 */
public final class AutoDomainGateRenderer implements BlockEntityRenderer<AutoDomainGateBlockEntity> {
    private static final ResourceLocation MARBLE_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_marble.png");
    private static final ResourceLocation GOLD_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_gold.png");
    private static final ResourceLocation DOOR_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/block/domain_gate_door.png");
    private static final ResourceLocation CURTAIN_TEX =
            ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, "textures/misc/domain_curtain.png");

    private static final int[][] TIER_RGB = {
            {110, 205, 255},
            {94, 238, 194},
            {148, 245, 128},
            {202, 140, 255},
            {255, 184, 96}
    };

    private static final Map<String, Entity> HOLOGRAM_CACHE = new HashMap<>();
    private static Level cachedLevel = null;

    public AutoDomainGateRenderer(BlockEntityRendererProvider.Context ctx) { }

    @Override
    public AABB getRenderBoundingBox(AutoDomainGateBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.8, 7.5, 2.8);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(AutoDomainGateBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) return;

        Direction facing = Direction.NORTH;
        if (be.getBlockState().hasProperty(AutoDomainGateBlock.FACING)) {
            facing = be.getBlockState().getValue(AutoDomainGateBlock.FACING);
        }

        double timeSec = Util.getMillis() * 0.001;
        int tierIdx = Math.max(0, Math.min(4, be.tier() - 1));
        int[] rgb = TIER_RGB[tierIdx];
        int status = be.status();
        boolean running = (status == AutoDomainGateBlockEntity.STATUS_RUNNING);

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(facingToYaw(facing)));

        // 1. Soft slate-tinted alabaster archway (slightly cooler tech tone vs manual gate)
        VertexConsumer marbleVc = buffers.getBuffer(RenderType.entityCutoutNoCull(MARBLE_TEX));
        renderArchwayFrame(pose, marbleVc, packedLight);

        // 2. Brushed gold & luminous cyan-teal arcane-tech column accents
        VertexConsumer goldVc = buffers.getBuffer(RenderType.entityCutoutNoCull(GOLD_TEX));
        renderTechAccents(pose, goldVc, buffers, packedLight, running, be.syncedOverdrive());

        // 3. Rotating dual-ring tech-celestial crest above arch apex
        renderTechCrest(pose, goldVc, buffers, packedLight, timeSec, running, be.syncedOverdrive(), rgb);

        // 4. Doorway: running portal curtain + hologram + orbiting drones, or closed doors with status ring
        float doorCenterY = 1.66F;
        if (running) {
            renderEnergyCurtain(pose, buffers, rgb, timeSec);
            if (be.isBossDomain() && !be.bossEntityId().isEmpty()) {
                renderBossHologram(be, level, pose, buffers, partialTick, timeSec, rgb);
            } else {
                renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
            }
            int visualBots = Math.max(1, Math.min(4, be.syncedBots()));
            renderOrbitingDrones(pose, goldVc, buffers, timeSec, visualBots, be.syncedOverdrive(), rgb);
        } else {
            VertexConsumer doorVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DOOR_TEX));
            renderDoorLeaf(pose, doorVc, true, -0.96F, 0.22F, -0.07F, 0.0F, 3.10F, 0.07F, packedLight);
            renderDoorLeaf(pose, doorVc, false, 0.0F, 0.22F, -0.07F, 0.96F, 3.10F, 0.07F, packedLight);

            if (!be.domainId().isEmpty()) {
                int[] ringRgb = (status == AutoDomainGateBlockEntity.STATUS_IDLE)
                        ? new int[]{115, 195, 220}
                        : new int[]{255, 166, 92};
                float pulse = 0.78F + 0.22F * (float) Math.sin(timeSec * 3.8);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, 0.11F, 0.42F * pulse, 0.03F,
                        ringRgb[0], ringRgb[1], ringRgb[2], 195, timeSec);
                renderSoftRing(pose, buffers, 0.0F, doorCenterY, -0.11F, 0.42F * pulse, 0.03F,
                        ringRgb[0], ringRgb[1], ringRgb[2], 195, -timeSec);
            }
        }

        if (!be.domainId().isEmpty()) {
            renderOverheadStatus(be, pose, buffers);
        }

        pose.popPose();
    }

    private void renderArchwayFrame(PoseStack pose, VertexConsumer vc, int light) {
        drawTiledBox(pose, vc, -1.68F, 0.00F, -0.52F, 1.68F, 0.12F, 0.52F, 224, 232, 238, 255, light);
        drawTiledBox(pose, vc, -1.46F, 0.12F, -0.40F, 1.46F, 0.22F, 0.40F, 236, 242, 248, 255, light);

        for (int side : new int[]{-1, 1}) {
            float cx = side * 1.14F;
            drawTiledBox(pose, vc, cx - 0.27F, 0.22F, -0.28F, cx + 0.27F, 0.52F, 0.28F, 230, 238, 244, 255, light);
            drawTiledBox(pose, vc, cx - 0.23F, 0.52F, -0.24F, cx + 0.23F, 0.62F, 0.24F, 222, 230, 238, 255, light);
            drawTiledBox(pose, vc, cx - 0.18F, 0.62F, -0.19F, cx + 0.18F, 2.94F, 0.19F, 240, 246, 252, 255, light);

            for (int rx : new int[]{-1, 1}) {
                for (int rz : new int[]{-1, 1}) {
                    float fx = cx + rx * 0.165F;
                    float fz = rz * 0.175F;
                    drawTiledBox(pose, vc, fx - 0.035F, 0.66F, fz - 0.035F, fx + 0.035F, 2.90F, fz + 0.035F,
                            226, 236, 244, 255, light);
                }
            }

            drawTiledBox(pose, vc, cx - 0.23F, 2.94F, -0.24F, cx + 0.23F, 3.04F, 0.24F, 228, 236, 244, 255, light);
            drawTiledBox(pose, vc, cx - 0.28F, 3.04F, -0.29F, cx + 0.28F, 3.16F, 0.29F, 240, 246, 252, 255, light);

            float outerBase = side * 1.44F;
            float outerMid = side * 1.38F;
            float outerTop = side * 1.32F;
            drawTiledBox(pose, vc, Math.min(cx, outerBase), 0.22F, -0.20F, Math.max(cx, outerBase), 0.94F, 0.20F,
                    224, 232, 240, 255, light);
            drawTiledBox(pose, vc, Math.min(cx, outerMid), 0.94F, -0.16F, Math.max(cx, outerMid), 1.92F, 0.16F,
                    230, 238, 246, 255, light);
            drawTiledBox(pose, vc, Math.min(cx, outerTop), 1.92F, -0.13F, Math.max(cx, outerTop), 2.94F, 0.13F,
                    236, 244, 250, 255, light);

            float jx = side * 0.98F;
            drawTiledBox(pose, vc, jx - 0.03F, 0.22F, -0.14F, jx + 0.03F, 3.12F, 0.14F, 210, 222, 232, 255, light);
        }

        drawTiledBox(pose, vc, -1.46F, 3.12F, -0.26F, 1.46F, 3.28F, 0.26F, 236, 244, 250, 255, light);

        float archBaseY = 3.24F;
        float ryScale = 0.66F;
        drawMiteredArch(pose, vc, archBaseY, 0.88F, 1.18F, ryScale, -0.22F, 0.22F, 16, 236, 244, 250, 255, light);
        drawMiteredArch(pose, vc, archBaseY, 0.0F, 0.83F, ryScale, -0.11F, 0.11F, 16, 214, 226, 236, 255, light);

        float apexY = archBaseY + 1.18F * ryScale;
        drawTiledBox(pose, vc, -0.15F, apexY - 0.22F, -0.25F, 0.15F, apexY + 0.06F, 0.25F, 240, 246, 252, 255, light);
        drawTiledBox(pose, vc, -0.20F, apexY + 0.02F, -0.22F, 0.20F, apexY + 0.10F, 0.22F, 234, 242, 248, 255, light);
    }

    private void renderTechAccents(PoseStack pose, VertexConsumer goldVc, MultiBufferSource buffers,
                                   int light, boolean running, boolean overdrive) {
        drawTiledBox(pose, goldVc, -1.00F, 0.205F, -0.15F, 1.00F, 0.23F, 0.15F, 248, 242, 226, 255, light);

        for (int side : new int[]{-1, 1}) {
            float cx = side * 1.14F;
            drawTiledBox(pose, goldVc, cx - 0.245F, 0.56F, -0.255F, cx + 0.245F, 0.62F, 0.255F, 255, 250, 236, 255, light);
            drawTiledBox(pose, goldVc, cx - 0.245F, 2.91F, -0.255F, cx + 0.245F, 2.97F, 0.255F, 255, 250, 236, 255, light);
        }

        drawTiledBox(pose, goldVc, -1.48F, 3.09F, -0.275F, 1.48F, 3.14F, 0.275F, 255, 250, 236, 255, light);
        drawMiteredArch(pose, goldVc, 3.24F, 0.80F, 0.89F, 0.66F, -0.17F, 0.17F, 16, 255, 250, 236, 255, light);

        // Luminous cyan-teal vertical conduit strips down both pillars (distinct visual signature of Auto Gate)
        VertexConsumer glowVc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        int tr = overdrive ? 140 : (running ? 84 : 76);
        int tg = overdrive ? 245 : (running ? 236 : 168);
        int tb = overdrive ? 255 : (running ? 235 : 190);
        int ta = running ? 230 : 145;
        int stripLight = running ? LightTexture.FULL_BRIGHT : light;
        for (int side : new int[]{-1, 1}) {
            float cx = side * 1.14F;
            drawTiledBox(pose, glowVc, cx - 0.04F, 0.72F, -0.205F, cx + 0.04F, 2.84F, 0.205F, tr, tg, tb, ta, stripLight);
        }

        // Cyan emblem diamond mounted on the recessed arch tympanum
        float emblemY = 3.52F;
        for (float zSide : new float[]{-0.125F, 0.125F}) {
            pose.pushPose();
            pose.translate(0.0F, emblemY, zSide);
            pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
            drawTiledBox(pose, glowVc, -0.12F, -0.12F, -0.02F, 0.12F, 0.12F, 0.02F, tr, tg, tb, ta, stripLight);
            pose.popPose();
        }
    }

    private void renderTechCrest(PoseStack pose, VertexConsumer goldVc, MultiBufferSource buffers,
                                 int light, double timeSec, boolean running, boolean overdrive, int[] rgb) {
        float bob = (float) Math.sin(timeSec * 2.4) * 0.03F;
        float cy = 4.40F + bob;

        pose.pushPose();
        pose.translate(0.0F, cy, 0.0F);
        drawMiteredCircleRing(pose, goldVc, 0.21F, 0.255F, -0.022F, 0.022F, 16,
                255, 250, 236, 255, running ? LightTexture.FULL_BRIGHT : light);

        // Counter-rotating inner cyan gyro ring
        VertexConsumer glowVc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * (overdrive ? 115.0 : (running ? 68.0 : 20.0)))));
        pose.mulPose(Axis.XP.rotationDegrees(25.0F));
        drawMiteredCircleRing(pose, glowVc, 0.13F, 0.165F, -0.015F, 0.015F, 12,
                94, 238, 240, running ? 235 : 155, LightTexture.FULL_BRIGHT);
        pose.popPose();

        // Central core diamond
        int sr = running ? (150 + rgb[0]) / 2 : 120;
        int sg = running ? (230 + rgb[1]) / 2 : 215;
        int sb = running ? (235 + rgb[2]) / 2 : 225;
        pose.mulPose(Axis.YP.rotationDegrees((float) (-timeSec * (running ? 75.0 : 22.0))));
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        drawTiledBox(pose, glowVc, -0.075F, -0.075F, -0.075F, 0.075F, 0.075F, 0.075F,
                sr, sg, sb, 240, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** Renders 1..4 sleek miniature 3D automation drones orbiting around the active portal curtain. */
    private void renderOrbitingDrones(PoseStack pose, VertexConsumer goldVc, MultiBufferSource buffers,
                                      double timeSec, int count, boolean overdrive, int[] rgb) {
        VertexConsumer glowVc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        float speed = overdrive ? 2.4F : 1.35F;
        for (int i = 0; i < count; i++) {
            double ang = timeSec * speed + (2.0 * Math.PI * i / count);
            float ox = (float) Math.cos(ang) * 0.78F;
            float oz = (float) Math.sin(ang) * 0.42F;
            float oy = 1.68F + (float) Math.sin(timeSec * 2.8 + i * 1.7) * 0.36F;

            pose.pushPose();
            pose.translate(ox, oy, oz);
            pose.mulPose(Axis.YP.rotationDegrees((float) (-Math.toDegrees(ang) + 90.0)));
            // Slate-gold mini chassis
            drawTiledBox(pose, goldVc, -0.09F, -0.07F, -0.09F, 0.09F, 0.07F, 0.09F,
                    220, 232, 242, 255, LightTexture.FULL_BRIGHT);
            // Glowing cyan optic visor
            drawTiledBox(pose, glowVc, -0.07F, -0.025F, 0.085F, 0.07F, 0.03F, 0.105F,
                    90, 245, 255, 245, LightTexture.FULL_BRIGHT);
            // Tier-colored thruster glow underneath
            drawTiledBox(pose, glowVc, -0.04F, -0.11F, -0.04F, 0.04F, -0.07F, 0.04F,
                    rgb[0], rgb[1], rgb[2], 210, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private void renderEnergyCurtain(PoseStack pose, MultiBufferSource buffers, int[] rgb, double timeSec) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        float cx = 0.0F;
        float cy = 1.66F;
        float hw = 0.95F;
        float hh = 1.44F;
        float scroll = (float) ((timeSec * 0.18) % 1.0);
        float pulse = 0.86F + 0.14F * (float) Math.sin(timeSec * 3.5);
        int alpha = (int) (170 * pulse);

        drawCurtainQuad(pose, vc, cx - hw, cy - hh, cx + hw, cy + hh, 0.035F, scroll, rgb[0], rgb[1], rgb[2], alpha);
        drawCurtainQuad(pose, vc, cx - hw, cy - hh, cx + hw, cy + hh, -0.035F, -scroll, rgb[0], rgb[1], rgb[2], alpha);

        int coreR = Math.min(255, rgb[0] + 55);
        int coreG = Math.min(255, rgb[1] + 55);
        int coreB = Math.min(255, rgb[2] + 55);
        drawCurtainQuad(pose, vc, cx - hw * 0.90F, cy - hh * 0.92F, cx + hw * 0.90F, cy + hh * 0.92F,
                0.0F, scroll * 1.35F, coreR, coreG, coreB, 100);
    }

    private void renderBossHologram(AutoDomainGateBlockEntity be, Level level, PoseStack pose,
                                    MultiBufferSource buffers, float partialTick, double timeSec, int[] rgb) {
        Entity hologram = getOrCreateHologram(level, be.bossEntityId());
        if (hologram == null) {
            renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
            return;
        }
        float w = Math.max(0.6F, hologram.getBbWidth());
        float h = Math.max(0.8F, hologram.getBbHeight());
        float fit = Mth.clamp(Math.min(1.45F / w, 1.72F / h), 0.16F, 1.0F);
        float bob = (float) Math.sin(timeSec * 2.2) * 0.06F;

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        pose.pushPose();
        pose.translate(0.0, 4.82 + bob, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * 32.0)));
        pose.scale(fit, fit, fit);

        float tr = (rgb[0] / 255.0F) * 0.72F + 0.28F;
        float tg = (rgb[1] / 255.0F) * 0.72F + 0.28F;
        float tb = (rgb[2] / 255.0F) * 0.72F + 0.28F;
        RenderSystem.setShaderColor(tr, tg, tb, 0.68F);
        try {
            hologram.tickCount = (int) (timeSec * 20.0);
            dispatcher.setRenderShadow(false);
            dispatcher.render(hologram, 0.0, 0.0, 0.0, 0.0F, partialTick, pose, buffers, LightTexture.FULL_BRIGHT);
        } catch (Throwable ignored) {
            renderArtifactEmblem(be, pose, buffers, timeSec, rgb);
        } finally {
            dispatcher.setRenderShadow(true);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        pose.popPose();
    }

    private void renderArtifactEmblem(AutoDomainGateBlockEntity be, PoseStack pose,
                                      MultiBufferSource buffers, double timeSec, int[] rgb) {
        ItemStack stack = resolvePreviewItem(be.previewItemId());
        float bob = (float) Math.sin(timeSec * 2.4) * 0.07F;
        pose.pushPose();
        pose.translate(0.0, 5.20 + bob, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees((float) (timeSec * 44.0)));
        pose.scale(1.22F, 1.22F, 1.22F);
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffers, be.getLevel(), 0);
        pose.popPose();

        renderSoftRing(pose, buffers, 0.0F, 5.20F + bob, 0.0F, 0.54F, 0.03F, rgb[0], rgb[1], rgb[2], 175, timeSec);
    }

    private void renderOverheadStatus(AutoDomainGateBlockEntity be, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Component line;
        int color;
        double labelY;
        if (be.status() == AutoDomainGateBlockEntity.STATUS_RUNNING) {
            line = Component.translatable("gui.simcreative.auto_gate.banner_running",
                    be.domainName(), DomainInstance.romanTier(be.tier()), be.progressPct(), be.syncedBots());
            color = 0xFF7AE8FF;
            labelY = (be.isBossDomain() && !be.bossEntityId().isEmpty()) ? 6.82 : 6.08;
        } else {
            line = Component.translatable("gui.simcreative.auto_gate.banner_waiting",
                    be.domainName(), AutoDomainGateScreen.statusComponent(be.status()));
            color = 0xFFF5D57A;
            labelY = 4.92;
        }

        pose.pushPose();
        pose.translate(0.0, labelY, 0.0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-0.023F, -0.023F, 0.023F);
        Matrix4f mat = pose.last().pose();
        float x = -font.width(line) / 2.0F;
        font.drawInBatch(line, x, 0.0F, color, false, mat, buffers,
                Font.DisplayMode.NORMAL, 0x99111521, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private void renderDoorLeaf(PoseStack pose, VertexConsumer vc, boolean leftLeaf,
                                float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float u0 = leftLeaf ? 0.0F : 1.0F;
        float u1 = leftLeaf ? 1.0F : 0.0F;
        vtx(vc, m, p, x0, y0, z1, u0, 1.0F, 0, 0, 1, 232, 242, 250, 255, light);
        vtx(vc, m, p, x1, y0, z1, u1, 1.0F, 0, 0, 1, 232, 242, 250, 255, light);
        vtx(vc, m, p, x1, y1, z1, u1, 0.0F, 0, 0, 1, 232, 242, 250, 255, light);
        vtx(vc, m, p, x0, y1, z1, u0, 0.0F, 0, 0, 1, 232, 242, 250, 255, light);

        vtx(vc, m, p, x1, y0, z0, u1, 1.0F, 0, 0, -1, 224, 234, 244, 255, light);
        vtx(vc, m, p, x0, y0, z0, u0, 1.0F, 0, 0, -1, 224, 234, 244, 255, light);
        vtx(vc, m, p, x0, y1, z0, u0, 0.0F, 0, 0, -1, 224, 234, 244, 255, light);
        vtx(vc, m, p, x1, y1, z0, u1, 0.0F, 0, 0, -1, 224, 234, 244, 255, light);
    }

    private void renderSoftRing(PoseStack pose, MultiBufferSource buffers,
                                float cx, float cy, float cz, float radius, float halfThick,
                                int r, int g, int b, int a, double rotSec) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(CURTAIN_TEX));
        pose.pushPose();
        pose.translate(cx, cy, cz);
        pose.mulPose(Axis.ZP.rotationDegrees((float) (rotSec * 55.0)));
        int segs = 16;
        float segHalfLen = (float) (Math.PI * radius / segs) * 1.05F;
        for (int i = 0; i < segs; i++) {
            float ang = (float) (2.0 * Math.PI * i / segs);
            float sx = (float) Math.cos(ang) * radius;
            float sy = (float) Math.sin(ang) * radius;
            pose.pushPose();
            pose.translate(sx, sy, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.toDegrees(ang) + 90.0F));
            drawCurtainQuad(pose, vc, -segHalfLen, -halfThick, segHalfLen, halfThick, 0.0F, 0.0F, r, g, b, a);
            pose.popPose();
        }
        pose.popPose();
    }

    private static Entity getOrCreateHologram(Level level, String entityId) {
        if (cachedLevel != level) {
            HOLOGRAM_CACHE.clear();
            cachedLevel = level;
        }
        if (HOLOGRAM_CACHE.containsKey(entityId)) return HOLOGRAM_CACHE.get(entityId);
        ResourceLocation loc = ResourceLocation.tryParse(entityId);
        if (loc == null) return null;
        Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(loc);
        if (opt.isEmpty()) return null;
        try {
            Entity created = opt.get().create(level);
            HOLOGRAM_CACHE.put(entityId, created);
            return created;
        } catch (Throwable ignored) {
            HOLOGRAM_CACHE.put(entityId, null);
            return null;
        }
    }

    private static ItemStack resolvePreviewItem(String id) {
        if (id != null && !id.isBlank()) {
            ResourceLocation loc = ResourceLocation.tryParse(id);
            if (loc != null) {
                Item item = BuiltInRegistries.ITEM.get(loc);
                if (item != Items.AIR) return new ItemStack(item);
            }
        }
        return new ItemStack(Items.NETHER_STAR);
    }

    private static void drawCurtainQuad(PoseStack pose, VertexConsumer vc,
                                        float x0, float y0, float x1, float y1, float z,
                                        float vOffset, int r, int g, int b, int a) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float v0 = vOffset;
        float v1 = vOffset + 1.0F;
        vtx(vc, m, p, x0, y0, z, 0, v1, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y0, z, 1, v1, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y1, z, 1, v0, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y1, z, 0, v0, 0, 0, 1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y1, z, 0, v0, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y1, z, 1, v0, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x1, y0, z, 1, v1, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
        vtx(vc, m, p, x0, y0, z, 0, v1, 0, 0, -1, r, g, b, a, LightTexture.FULL_BRIGHT);
    }

    private static void drawMiteredArch(PoseStack pose, VertexConsumer vc,
                                        float baseY, float rIn, float rOut, float ryScale,
                                        float z0, float z1, int segments,
                                        int r, int g, int b, int a, int light) {
        drawMiteredArcSpan(pose, vc, baseY, rIn, rOut, ryScale, z0, z1, 0.0, Math.PI, segments, r, g, b, a, light);
    }

    private static void drawMiteredCircleRing(PoseStack pose, VertexConsumer vc,
                                              float rIn, float rOut, float z0, float z1, int segments,
                                              int r, int g, int b, int a, int light) {
        drawMiteredArcSpan(pose, vc, 0.0F, rIn, rOut, 1.0F, z0, z1, 0.0, Math.PI * 2.0, segments, r, g, b, a, light);
    }

    private static void drawMiteredArcSpan(PoseStack pose, VertexConsumer vc,
                                           float baseY, float rIn, float rOut, float ryScale,
                                           float z0, float z1, double startRad, double endRad, int segments,
                                           int r, int g, int b, int a, int light) {
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float depth = Math.max(0.01F, z1 - z0);
        for (int i = 0; i < segments; i++) {
            double a0 = startRad + (endRad - startRad) * i / segments;
            double a1 = startRad + (endRad - startRad) * (i + 1) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float ix0 = c0 * rIn, iy0 = baseY + s0 * rIn * ryScale;
            float ox0 = c0 * rOut, oy0 = baseY + s0 * rOut * ryScale;
            float ix1 = c1 * rIn, iy1 = baseY + s1 * rIn * ryScale;
            float ox1 = c1 * rOut, oy1 = baseY + s1 * rOut * ryScale;

            vtx(vc, m, p, ix0, iy0, z1, ix0, -iy0, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z1, ox0, -oy0, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z1, ox1, -oy1, 0, 0, 1, r, g, b, a, light);
            vtx(vc, m, p, ix1, iy1, z1, ix1, -iy1, 0, 0, 1, r, g, b, a, light);

            vtx(vc, m, p, ix1, iy1, z0, ix1, -iy1, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z0, ox1, -oy1, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z0, ox0, -oy0, 0, 0, -1, r, g, b, a, light);
            vtx(vc, m, p, ix0, iy0, z0, ix0, -iy0, 0, 0, -1, r, g, b, a, light);

            float nxOut = (c0 + c1) * 0.5F;
            float nyOut = (s0 + s1) * 0.5F;
            float nLen = (float) Math.hypot(nxOut, nyOut);
            if (nLen > 1e-4F) { nxOut /= nLen; nyOut /= nLen; }
            float arcLen = (float) Math.hypot(ox1 - ox0, oy1 - oy0);
            vtx(vc, m, p, ox0, oy0, z1, 0, depth, nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox0, oy0, z0, 0, 0, nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z0, arcLen, 0, nxOut, nyOut, 0, r, g, b, a, light);
            vtx(vc, m, p, ox1, oy1, z1, arcLen, depth, nxOut, nyOut, 0, r, g, b, a, light);

            if (rIn > 0.01F) {
                float inLen = (float) Math.hypot(ix1 - ix0, iy1 - iy0);
                vtx(vc, m, p, ix1, iy1, z1, inLen, depth, -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix1, iy1, z0, inLen, 0, -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix0, iy0, z0, 0, 0, -nxOut, -nyOut, 0, r, g, b, a, light);
                vtx(vc, m, p, ix0, iy0, z1, 0, depth, -nxOut, -nyOut, 0, r, g, b, a, light);
            }
        }
    }

    private static void drawTiledBox(PoseStack pose, VertexConsumer vc,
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

    private static float facingToYaw(Direction facing) {
        return switch (facing) {
            case SOUTH -> 0.0F;
            case WEST -> -90.0F;
            case NORTH -> 180.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
    }
}
