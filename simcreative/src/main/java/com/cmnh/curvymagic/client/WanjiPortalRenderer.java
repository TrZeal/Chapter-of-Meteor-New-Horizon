package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.block.WanjiCorner;
import com.cmnh.curvymagic.block.WanjiPortalAnchorBlock;
import com.cmnh.curvymagic.block.WanjiPortalAnchorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Seamless high-resolution renderer for the {@code 9x4} {@code 万机星穹传送门} light curtain.
 *
 * <ul>
 *   <li>Renders {@code curvy_magic:textures/misc/wanji_portal_banner.png} across
 *       {@code [0.5 .. 8.5] x [0.5 .. 3.5]}, embedding exact {@code 0.5} block ({@code 8px x 8px})
 *       into the open L-clamp notch of each of the 4 corner anchor blocks.</li>
 *   <li>Plays a taut "pulled-open" curtain unfurl animation from the center out to the 4 corner
 *       anchors when newly ignited, with golden tension beams anchoring all 4 corners.</li>
 *   <li>Upright and left-to-right readable from both front and back sides without mirroring.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class WanjiPortalRenderer {
    public static final ResourceLocation BANNER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
        CurvyMagicMod.MODID, "textures/misc/wanji_portal_banner.png"
    );

    private static final double MAX_RENDER_DIST_SQ = 80.0 * 80.0;
    private static final int CHUNK_SCAN_RADIUS = 5;
    private static final int CHUNK_SCAN_INTERVAL = 8;
    private static final float UNFURL_TICKS = 12.0f;

    private static final Set<BlockPos> TRACKED_ORIGINS = new HashSet<>();
    private static boolean initialized = false;
    private static int tickCounter = 0;

    private WanjiPortalRenderer() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(WanjiPortalRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(WanjiPortalRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            TRACKED_ORIGINS.clear();
            tickCounter = 0;
        });
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) return;
        if ((tickCounter++ % CHUNK_SCAN_INTERVAL) != 0) return;

        ChunkPos center = mc.player.chunkPosition();
        var chunkSource = level.getChunkSource();
        for (int dz = -CHUNK_SCAN_RADIUS; dz <= CHUNK_SCAN_RADIUS; dz++) {
            for (int dx = -CHUNK_SCAN_RADIUS; dx <= CHUNK_SCAN_RADIUS; dx++) {
                LevelChunk chunk = chunkSource.getChunkNow(center.x + dx, center.z + dz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof WanjiPortalAnchorBlockEntity anchorBe)) continue;
                    BlockState st = anchorBe.getBlockState();
                    if (st.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())
                        && st.getValue(WanjiPortalAnchorBlock.ACTIVE)
                        && st.getValue(WanjiPortalAnchorBlock.CORNER) == WanjiCorner.BOTTOM_LEFT) {
                        TRACKED_ORIGINS.add(anchorBe.getBlockPos().immutable());
                    }
                }
            }
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (TRACKED_ORIGINS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double pulse = 0.5 + 0.5 * Math.sin(Util.getMillis() * 0.0045);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderType bannerType = RenderType.entityCutout(BANNER_TEXTURE);
        VertexConsumer bannerVc = null;
        VertexConsumer glowVc = null;
        boolean drewAny = false;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        Iterator<BlockPos> it = TRACKED_ORIGINS.iterator();
        while (it.hasNext()) {
            BlockPos origin = it.next();
            if (!level.isLoaded(origin)) {
                it.remove();
                continue;
            }
            BlockState st = level.getBlockState(origin);
            if (!st.is(CurvyMagicMod.WANJI_PORTAL_ANCHOR_BLOCK.get())
                || !st.getValue(WanjiPortalAnchorBlock.ACTIVE)
                || st.getValue(WanjiPortalAnchorBlock.CORNER) != WanjiCorner.BOTTOM_LEFT) {
                it.remove();
                continue;
            }

            Direction.Axis axis = st.getValue(WanjiPortalAnchorBlock.PORTAL_AXIS);
            double cx = origin.getX() + (axis == Direction.Axis.X ? 4.5 : 0.5);
            double cy = origin.getY() + 2.0;
            double cz = origin.getZ() + (axis == Direction.Axis.Z ? 4.5 : 0.5);
            if (camPos.distanceToSqr(cx, cy, cz) > MAX_RENDER_DIST_SQ) continue;

            float wFrac = 1.0f;
            float hFrac = 1.0f;
            BlockEntity be = level.getBlockEntity(origin);
            if (be instanceof WanjiPortalAnchorBlockEntity anchorBe && anchorBe.getOpenGameTime() > 0L) {
                float age = (level.getGameTime() - anchorBe.getOpenGameTime()) + partialTick;
                if (age >= 0.0f && age < UNFURL_TICKS) {
                    float t = Mth.clamp(age / UNFURL_TICKS, 0.0f, 1.0f);
                    float inv = 1.0f - t;
                    wFrac = 0.06f + 0.94f * (1.0f - inv * inv * inv);
                    hFrac = Mth.clamp(0.12f + t * 1.65f, 0.12f, 1.0f);
                }
            }

            if (bannerVc == null) {
                bannerVc = bufferSource.getBuffer(bannerType);
                glowVc = bufferSource.getBuffer(RenderType.lightning());
            }

            renderPortalCurtain(bannerVc, glowVc, pose, mat, origin, axis, wFrac, hFrac, (float) pulse);
            drewAny = true;
        }

        poseStack.popPose();
        if (drewAny) {
            bufferSource.endBatch(bannerType);
            bufferSource.endBatch(RenderType.lightning());
        }
    }

    private static void renderPortalCurtain(
        VertexConsumer bannerVc,
        VertexConsumer glowVc,
        PoseStack.Pose pose,
        Matrix4f mat,
        BlockPos origin,
        Direction.Axis axis,
        float wFrac,
        float hFrac,
        float pulse
    ) {
        // Full target curtain bounds along horizontal span [0.5 .. 8.5] (center = 4.5, halfWidth = 4.0)
        // and vertical span [0.5 .. 3.5] (center = 2.0, halfHeight = 1.5)
        float halfW = 4.0f * wFrac;
        float halfH = 1.5f * hFrac;

        float h0 = 4.5f - halfW;
        float h1 = 4.5f + halfW;
        float y0 = origin.getY() + 2.0f - halfH;
        float y1 = origin.getY() + 2.0f + halfH;
        float eps = 0.015f;

        float edgeAlpha = 0.34f + 0.18f * pulse;

        if (axis == Direction.Axis.X) {
            float x0 = origin.getX() + h0;
            float x1 = origin.getX() + h1;
            float zMid = origin.getZ() + 0.5f;

            // +Z face (observer on South looking North: left = x0, right = x1)
            emitTexturedQuad(
                bannerVc, pose, mat,
                x0, y0, zMid + eps,
                x1, y0, zMid + eps,
                x1, y1, zMid + eps,
                x0, y1, zMid + eps,
                0.0f, 0.0f, 1.0f
            );
            // -Z face (observer on North looking South: left = x1, right = x0)
            emitTexturedQuad(
                bannerVc, pose, mat,
                x1, y0, zMid - eps,
                x0, y0, zMid - eps,
                x0, y1, zMid - eps,
                x1, y1, zMid - eps,
                0.0f, 0.0f, -1.0f
            );

            // Subtle golden-starlight taut rim & 4 corner anchor pull-tethers
            emitFrameAndTethersX(
                glowVc, mat,
                origin.getX(), origin.getY(), zMid,
                x0, x1, y0, y1, edgeAlpha
            );
        } else {
            float z0 = origin.getZ() + h0;
            float z1 = origin.getZ() + h1;
            float xMid = origin.getX() + 0.5f;

            // +X face (observer on East looking West: left = z1, right = z0)
            emitTexturedQuad(
                bannerVc, pose, mat,
                xMid + eps, y0, z1,
                xMid + eps, y0, z0,
                xMid + eps, y1, z0,
                xMid + eps, y1, z1,
                1.0f, 0.0f, 0.0f
            );
            // -X face (observer on West looking East: left = z0, right = z1)
            emitTexturedQuad(
                bannerVc, pose, mat,
                xMid - eps, y0, z0,
                xMid - eps, y0, z1,
                xMid - eps, y1, z1,
                xMid - eps, y1, z0,
                -1.0f, 0.0f, 0.0f
            );

            emitFrameAndTethersZ(
                glowVc, mat,
                xMid, origin.getY(), origin.getZ(),
                z0, z1, y0, y1, edgeAlpha
            );
        }
    }

    private static void emitTexturedQuad(
        VertexConsumer vc,
        PoseStack.Pose pose,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float nx, float ny, float nz
    ) {
        vc.addVertex(mat, x0, y0, z0)
            .setColor(255, 255, 255, 255)
            .setUv(0.0f, 1.0f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1)
            .setColor(255, 255, 255, 255)
            .setUv(1.0f, 1.0f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2)
            .setColor(255, 255, 255, 255)
            .setUv(1.0f, 0.0f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3)
            .setColor(255, 255, 255, 255)
            .setUv(0.0f, 0.0f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }

    private static void emitFrameAndTethersX(
        VertexConsumer glowVc,
        Matrix4f mat,
        int ox, int oy, float zMid,
        float x0, float x1, float y0, float y1,
        float alpha
    ) {
        float t = 0.028f;
        // Top & bottom taut golden-white energy edge
        emitGlowBox(glowVc, mat, x0, y1 - t, zMid - t, x1, y1 + t, zMid + t, 1.0f, 0.88f, 0.42f, alpha);
        emitGlowBox(glowVc, mat, x0, y0 - t, zMid - t, x1, y0 + t, zMid + t, 1.0f, 0.88f, 0.42f, alpha);
        // Left & right taut golden-white energy edge
        emitGlowBox(glowVc, mat, x0 - t, y0, zMid - t, x0 + t, y1, zMid + t, 1.0f, 0.88f, 0.42f, alpha);
        emitGlowBox(glowVc, mat, x1 - t, y0, zMid - t, x1 + t, y1, zMid + t, 1.0f, 0.88f, 0.42f, alpha);
    }

    private static void emitFrameAndTethersZ(
        VertexConsumer glowVc,
        Matrix4f mat,
        float xMid, int oy, int oz,
        float z0, float z1, float y0, float y1,
        float alpha
    ) {
        float t = 0.028f;
        emitGlowBox(glowVc, mat, xMid - t, y1 - t, z0, xMid + t, y1 + t, z1, 1.0f, 0.88f, 0.42f, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0 - t, z0, xMid + t, y0 + t, z1, 1.0f, 0.88f, 0.42f, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0, z0 - t, xMid + t, y1, z0 + t, 1.0f, 0.88f, 0.42f, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0, z1 - t, xMid + t, y1, z1 + t, 1.0f, 0.88f, 0.42f, alpha);
    }

    private static void emitGlowBox(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0, float x1, float y1, float z1,
        float r, float g, float b, float a
    ) {
        float ca = Mth.clamp(a, 0.0f, 1.0f);
        // Front & Back
        addDoubleQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, ca);
        addDoubleQuad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, ca);
        // Top & Bottom
        addDoubleQuad(vc, mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, ca);
        // Left & Right
        addDoubleQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, ca);
    }

    private static void emitTetherBeam(
        VertexConsumer vc, Matrix4f mat,
        float ax, float ay, float az,
        float bx, float by, float bz,
        float radius, float r, float g, float b, float a
    ) {
        float ca = Mth.clamp(a, 0.0f, 1.0f);
        addDoubleQuad(vc, mat, ax - radius, ay, az, bx - radius, by, bz, bx + radius, by, bz, ax + radius, ay, az, r, g, b, ca);
        addDoubleQuad(vc, mat, ax, ay - radius, az - radius, bx, by - radius, bz - radius, bx, by + radius, bz + radius, ax, ay + radius, az + radius, r, g, b, ca);
    }

    private static void addDoubleQuad(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float r, float g, float b, float a
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);

        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
    }
}
