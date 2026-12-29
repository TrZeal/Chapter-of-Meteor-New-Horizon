package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.block.AstralRiftCurtainBlock;
import com.cmnh.curvymagic.block.AstralRiftManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Seamless planar light-curtain renderer for {@code curvy_magic:astral_rift_curtain} inside
 * {@code cmnh:astral_frame} rings ({@code 2x2} up to {@code 5x5}).
 *
 * <ul>
 *   <li>Reads {@link AstralRiftCurtainBlock#AXIS} directly from the blockstate so orientation is
 *       100% deterministic and never spawns perpendicular ghost panes.</li>
 *   <li>Embeds {@code 0.125} blocks ({@code 2px}) into the connected gilded {@code cmnh:astral_frame}
 *       border with four corner anchor tension-tethers, matching {@code WanjiPortalRenderer}.</li>
 *   <li>Plays a smooth center-outward unfurl animation on ignition and a unified inward collapse
 *       animation when closed or broken.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class AstralRiftPortalRenderer {
    public static final ResourceLocation CURTAIN_TEXTURE = ResourceLocation.fromNamespaceAndPath(
        CurvyMagicMod.MODID, "textures/misc/astral_rift_curtain.png"
    );

    private static final double MAX_RENDER_DIST_SQ = 76.0 * 76.0;
    private static final int CHUNK_SCAN_RADIUS = 4;
    private static final int IDLE_SCAN_INTERVAL = 6;
    private static final float UNFURL_MS = 480.0f;
    private static final float COLLAPSE_MS = 220.0f;
    private static final float FRAME_EMBED = 0.125f;

    private static final class RiftEntry {
        final BlockPos origin;
        final Direction.Axis axis;
        final int width;
        final int height;
        final long openMillis;
        long collapseMillis;

        RiftEntry(BlockPos origin, Direction.Axis axis, int width, int height, long openMillis) {
            this.origin = origin;
            this.axis = axis;
            this.width = width;
            this.height = height;
            this.openMillis = openMillis;
            this.collapseMillis = 0L;
        }

        boolean contains(BlockPos p) {
            int dy = p.getY() - origin.getY();
            if (dy < 0 || dy >= height) return false;
            if (axis == Direction.Axis.X) {
                int dx = p.getX() - origin.getX();
                return p.getZ() == origin.getZ() && dx >= 0 && dx < width;
            } else {
                int dz = p.getZ() - origin.getZ();
                return p.getX() == origin.getX() && dz >= 0 && dz < width;
            }
        }

        boolean isEntireSheetAlive(Level level, Block curtainBlock) {
            Direction horiz = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
            for (int ix = 0; ix < width; ix++) {
                for (int iy = 0; iy < height; iy++) {
                    BlockState st = level.getBlockState(origin.relative(horiz, ix).above(iy));
                    if (!st.is(curtainBlock) || st.getValue(AstralRiftCurtainBlock.AXIS) != axis) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    private static final Map<BlockPos, RiftEntry> TRACKED_RIFTS = new HashMap<>();
    private static boolean initialized = false;
    private static int tickCounter = 0;

    private AstralRiftPortalRenderer() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(AstralRiftPortalRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(AstralRiftPortalRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            TRACKED_RIFTS.clear();
            tickCounter = 0;
        });
    }

    private static boolean isCoveredByTrackedRift(BlockPos pos) {
        for (RiftEntry entry : TRACKED_RIFTS.values()) {
            if (entry.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) return;

        Block curtainBlock = CurvyMagicMod.ASTRAL_RIFT_CURTAIN_BLOCK.get();
        Item igniter = BuiltInRegistries.ITEM.get(AstralRiftManager.ASTRAL_IGNITER_ID);
        boolean holdingIgniter = igniter != null
            && (mc.player.getMainHandItem().is(igniter) || mc.player.getOffhandItem().is(igniter));

        tickCounter++;
        if (!holdingIgniter && (tickCounter % IDLE_SCAN_INTERVAL) != 0) return;

        ChunkPos center = mc.player.chunkPosition();
        var chunkSource = level.getChunkSource();
        long now = Util.getMillis();

        for (int dz = -CHUNK_SCAN_RADIUS; dz <= CHUNK_SCAN_RADIUS; dz++) {
            for (int dx = -CHUNK_SCAN_RADIUS; dx <= CHUNK_SCAN_RADIUS; dx++) {
                LevelChunk chunk = chunkSource.getChunkNow(center.x + dx, center.z + dz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                int minSecY = chunk.getMinSection();
                int baseX = chunk.getPos().getMinBlockX();
                int baseZ = chunk.getPos().getMinBlockZ();

                for (int si = 0; si < sections.length; si++) {
                    LevelChunkSection sec = sections[si];
                    if (sec == null || sec.hasOnlyAir()) continue;
                    if (!sec.maybeHas(st -> st.is(curtainBlock))) continue;

                    int baseY = (minSecY + si) << 4;
                    for (int ly = 0; ly < 16; ly++) {
                        for (int lz = 0; lz < 16; lz++) {
                            for (int lx = 0; lx < 16; lx++) {
                                BlockState st = sec.getBlockState(lx, ly, lz);
                                if (!st.is(curtainBlock)) continue;

                                Direction.Axis axis = st.getValue(AstralRiftCurtainBlock.AXIS);
                                Direction horiz = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
                                Direction oppHoriz = horiz.getOpposite();

                                BlockPos pos = new BlockPos(baseX + lx, baseY + ly, baseZ + lz);
                                BlockState belowSt = level.getBlockState(pos.below());
                                if (belowSt.is(curtainBlock) && belowSt.getValue(AstralRiftCurtainBlock.AXIS) == axis) {
                                    continue;
                                }
                                BlockState prevSt = level.getBlockState(pos.relative(oppHoriz));
                                if (prevSt.is(curtainBlock) && prevSt.getValue(AstralRiftCurtainBlock.AXIS) == axis) {
                                    continue;
                                }
                                if (isCoveredByTrackedRift(pos)) {
                                    continue;
                                }

                                int w = 1;
                                while (w < 6) {
                                    BlockState ns = level.getBlockState(pos.relative(horiz, w));
                                    if (!ns.is(curtainBlock) || ns.getValue(AstralRiftCurtainBlock.AXIS) != axis) break;
                                    w++;
                                }
                                int h = 1;
                                while (h < 6) {
                                    BlockState ns = level.getBlockState(pos.above(h));
                                    if (!ns.is(curtainBlock) || ns.getValue(AstralRiftCurtainBlock.AXIS) != axis) break;
                                    h++;
                                }

                                double cx = pos.getX() + (axis == Direction.Axis.X ? w * 0.5 : 0.5);
                                double cy = pos.getY() + h * 0.5;
                                double cz = pos.getZ() + (axis == Direction.Axis.Z ? w * 0.5 : 0.5);
                                long openAt = mc.player.distanceToSqr(cx, cy, cz) <= (24.0 * 24.0) ? now : 0L;

                                TRACKED_RIFTS.put(pos.immutable(), new RiftEntry(pos.immutable(), axis, w, h, openAt));
                            }
                        }
                    }
                }
            }
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (TRACKED_RIFTS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Block curtainBlock = CurvyMagicMod.ASTRAL_RIFT_CURTAIN_BLOCK.get();
        long now = Util.getMillis();
        float timeSec = (now % 3600000L) * 0.001f;
        float pulse = 0.5f + 0.5f * Mth.sin(timeSec * 2.8f);

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderType curtainType = RenderType.entityTranslucent(CURTAIN_TEXTURE);
        VertexConsumer curtainVc = null;
        VertexConsumer glowVc = null;
        boolean drewAny = false;

        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        Iterator<Map.Entry<BlockPos, RiftEntry>> it = TRACKED_RIFTS.entrySet().iterator();
        while (it.hasNext()) {
            RiftEntry entry = it.next().getValue();
            if (!level.isLoaded(entry.origin)) {
                it.remove();
                continue;
            }

            boolean alive = entry.isEntireSheetAlive(level, curtainBlock);
            if (!alive) {
                if (entry.collapseMillis == 0L) {
                    entry.collapseMillis = now;
                }
                if ((now - entry.collapseMillis) >= COLLAPSE_MS) {
                    it.remove();
                    continue;
                }
            } else {
                entry.collapseMillis = 0L;
            }

            double cx = entry.origin.getX() + (entry.axis == Direction.Axis.X ? entry.width * 0.5 : 0.5);
            double cy = entry.origin.getY() + entry.height * 0.5;
            double cz = entry.origin.getZ() + (entry.axis == Direction.Axis.Z ? entry.width * 0.5 : 0.5);
            if (camPos.distanceToSqr(cx, cy, cz) > MAX_RENDER_DIST_SQ) continue;

            float wFrac = 1.0f;
            float hFrac = 1.0f;
            float transitionGlow = 0.0f;

            if (entry.collapseMillis > 0L) {
                float ct = Mth.clamp((now - entry.collapseMillis) / COLLAPSE_MS, 0.0f, 1.0f);
                wFrac = Math.max(0.03f, 1.0f - ct * ct);
                hFrac = ct < 0.7f ? 1.0f : Math.max(0.08f, 1.0f - (ct - 0.7f) / 0.3f);
                transitionGlow = 1.0f - ct;
            } else if (entry.openMillis > 0L && (now - entry.openMillis) < UNFURL_MS) {
                float t = Mth.clamp((now - entry.openMillis) / UNFURL_MS, 0.0f, 1.0f);
                float inv = 1.0f - t;
                hFrac = Mth.clamp(0.12f + t * 1.85f, 0.12f, 1.0f);
                wFrac = 0.04f + 0.96f * (1.0f - inv * inv * inv);
                transitionGlow = inv;
            }

            if (curtainVc == null) {
                curtainVc = bufferSource.getBuffer(curtainType);
                glowVc = bufferSource.getBuffer(RenderType.lightning());
            }

            renderAstralCurtain(curtainVc, glowVc, pose, mat, entry, wFrac, hFrac, timeSec, pulse, transitionGlow);
            drewAny = true;
        }

        poseStack.popPose();
        if (drewAny) {
            bufferSource.endBatch(curtainType);
            bufferSource.endBatch(RenderType.lightning());
        }
    }

    private static void renderAstralCurtain(
        VertexConsumer curtainVc,
        VertexConsumer glowVc,
        PoseStack.Pose pose,
        Matrix4f mat,
        RiftEntry entry,
        float wFrac,
        float hFrac,
        float timeSec,
        float pulse,
        float transitionGlow
    ) {
        float halfSpanW = (entry.width * 0.5f + FRAME_EMBED) * wFrac;
        float halfSpanH = (entry.height * 0.5f + FRAME_EMBED) * hFrac;

        float hCenter = entry.width * 0.5f;
        float yCenter = entry.origin.getY() + entry.height * 0.5f;

        float h0 = hCenter - halfSpanW;
        float h1 = hCenter + halfSpanW;
        float y0 = yCenter - halfSpanH;
        float y1 = yCenter + halfSpanH;

        float rimH0 = Math.max(0.0f, hCenter - (entry.width * 0.5f) * wFrac);
        float rimH1 = Math.min((float) entry.width, hCenter + (entry.width * 0.5f) * wFrac);
        float rimY0 = Math.max((float) entry.origin.getY(), yCenter - (entry.height * 0.5f) * hFrac);
        float rimY1 = Math.min((float) (entry.origin.getY() + entry.height), yCenter + (entry.height * 0.5f) * hFrac);

        float uSpan = Math.max(0.15f, (halfSpanW * 2.0f) * 0.42f);
        float vSpan = Math.max(0.15f, (halfSpanH * 2.0f) * 0.42f);

        float du1 = (timeSec * 0.022f) % 1.0f;
        float dv1 = (timeSec * 0.014f) % 1.0f;
        float du2 = 0.37f - ((timeSec * 0.031f) % 1.0f);
        float dv2 = 0.61f + ((timeSec * 0.019f) % 1.0f);

        int veilAlpha = Mth.clamp((int) (106 + 34 * pulse), 64, 164);
        float rimAlpha = Mth.clamp(0.36f + 0.16f * pulse + 0.38f * transitionGlow, 0.22f, 0.90f);

        float epsMain = 0.012f;
        float epsVeil = 0.020f;

        if (entry.axis == Direction.Axis.X) {
            float x0 = entry.origin.getX() + h0;
            float x1 = entry.origin.getX() + h1;
            float zMid = entry.origin.getZ() + 0.5f;

            emitUvQuad(curtainVc, pose, mat,
                x0, y0, zMid + epsMain, x1, y0, zMid + epsMain, x1, y1, zMid + epsMain, x0, y1, zMid + epsMain,
                du1, dv1 + vSpan, du1 + uSpan, dv1,
                255, 255, 255, 240, 0.0f, 0.0f, 1.0f);
            emitUvQuad(curtainVc, pose, mat,
                x1, y0, zMid - epsMain, x0, y0, zMid - epsMain, x0, y1, zMid - epsMain, x1, y1, zMid - epsMain,
                du1, dv1 + vSpan, du1 + uSpan, dv1,
                255, 255, 255, 240, 0.0f, 0.0f, -1.0f);

            emitUvQuad(curtainVc, pose, mat,
                x0, y0, zMid + epsVeil, x1, y0, zMid + epsVeil, x1, y1, zMid + epsVeil, x0, y1, zMid + epsVeil,
                du2, dv2 + vSpan * 0.85f, du2 + uSpan * 0.85f, dv2,
                220, 195, 255, veilAlpha, 0.0f, 0.0f, 1.0f);
            emitUvQuad(curtainVc, pose, mat,
                x1, y0, zMid - epsVeil, x0, y0, zMid - epsVeil, x0, y1, zMid - epsVeil, x1, y1, zMid - epsVeil,
                du2, dv2 + vSpan * 0.85f, du2 + uSpan * 0.85f, dv2,
                220, 195, 255, veilAlpha, 0.0f, 0.0f, -1.0f);

            float rx0 = entry.origin.getX() + rimH0;
            float rx1 = entry.origin.getX() + rimH1;
            emitRimAndTethersX(
                glowVc, mat,
                entry.origin.getX() - 0.15f, entry.origin.getX() + entry.width + 0.15f,
                entry.origin.getY() - 0.15f, entry.origin.getY() + entry.height + 0.15f,
                rx0, rx1, rimY0, rimY1, zMid, rimAlpha, transitionGlow
            );
        } else {
            float z0 = entry.origin.getZ() + h0;
            float z1 = entry.origin.getZ() + h1;
            float xMid = entry.origin.getX() + 0.5f;

            emitUvQuad(curtainVc, pose, mat,
                xMid + epsMain, y0, z1, xMid + epsMain, y0, z0, xMid + epsMain, y1, z0, xMid + epsMain, y1, z1,
                du1, dv1 + vSpan, du1 + uSpan, dv1,
                255, 255, 255, 240, 1.0f, 0.0f, 0.0f);
            emitUvQuad(curtainVc, pose, mat,
                xMid - epsMain, y0, z0, xMid - epsMain, y0, z1, xMid - epsMain, y1, z1, xMid - epsMain, y1, z0,
                du1, dv1 + vSpan, du1 + uSpan, dv1,
                255, 255, 255, 240, -1.0f, 0.0f, 0.0f);

            emitUvQuad(curtainVc, pose, mat,
                xMid + epsVeil, y0, z1, xMid + epsVeil, y0, z0, xMid + epsVeil, y1, z0, xMid + epsVeil, y1, z1,
                du2, dv2 + vSpan * 0.85f, du2 + uSpan * 0.85f, dv2,
                220, 195, 255, veilAlpha, 1.0f, 0.0f, 0.0f);
            emitUvQuad(curtainVc, pose, mat,
                xMid - epsVeil, y0, z0, xMid - epsVeil, y0, z1, xMid - epsVeil, y1, z1, xMid - epsVeil, y1, z0,
                du2, dv2 + vSpan * 0.85f, du2 + uSpan * 0.85f, dv2,
                220, 195, 255, veilAlpha, -1.0f, 0.0f, 0.0f);

            float rz0 = entry.origin.getZ() + rimH0;
            float rz1 = entry.origin.getZ() + rimH1;
            emitRimAndTethersZ(
                glowVc, mat,
                xMid,
                entry.origin.getY() - 0.15f, entry.origin.getY() + entry.height + 0.15f,
                entry.origin.getZ() - 0.15f, entry.origin.getZ() + entry.width + 0.15f,
                rimY0, rimY1, rz0, rz1, rimAlpha, transitionGlow
            );
        }
    }

    private static void emitUvQuad(
        VertexConsumer vc,
        PoseStack.Pose pose,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float u0, float v1,
        float u1, float v0,
        int r, int g, int b, int a,
        float nx, float ny, float nz
    ) {
        vc.addVertex(mat, x0, y0, z0)
            .setColor(r, g, b, a)
            .setUv(u0, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1)
            .setColor(r, g, b, a)
            .setUv(u1, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2)
            .setColor(r, g, b, a)
            .setUv(u1, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3)
            .setColor(r, g, b, a)
            .setUv(u0, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }

    private static void emitRimAndTethersX(
        VertexConsumer glowVc, Matrix4f mat,
        float ax0, float ax1, float ay0, float ay1,
        float x0, float x1, float y0, float y1, float zMid,
        float alpha, float transitionGlow
    ) {
        float t = 0.022f + 0.014f * transitionGlow;
        float r = 0.88f + 0.12f * transitionGlow;
        float g = 0.72f + 0.22f * transitionGlow;
        float b = 1.0f;
        emitGlowBox(glowVc, mat, x0, y1 - t, zMid - t, x1, y1 + t, zMid + t, r, g, b, alpha);
        emitGlowBox(glowVc, mat, x0, y0 - t, zMid - t, x1, y0 + t, zMid + t, r, g, b, alpha);
        emitGlowBox(glowVc, mat, x0 - t, y0, zMid - t, x0 + t, y1, zMid + t, r, g, b, alpha);
        emitGlowBox(glowVc, mat, x1 - t, y0, zMid - t, x1 + t, y1, zMid + t, r, g, b, alpha);

        // Four subtle golden-violet tension tethers anchoring the curtain into the 4 inner frame corners
        float ta = alpha * 0.75f;
        emitBeam(glowVc, mat, ax0, ay0, zMid, x0, y0, zMid, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, ax1, ay0, zMid, x1, y0, zMid, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, ax0, ay1, zMid, x0, y1, zMid, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, ax1, ay1, zMid, x1, y1, zMid, 0.018f, 0.98f, 0.82f, 0.44f, ta);
    }

    private static void emitRimAndTethersZ(
        VertexConsumer glowVc, Matrix4f mat,
        float xMid,
        float ay0, float ay1, float az0, float az1,
        float y0, float y1, float z0, float z1,
        float alpha, float transitionGlow
    ) {
        float t = 0.022f + 0.014f * transitionGlow;
        float r = 0.88f + 0.12f * transitionGlow;
        float g = 0.72f + 0.22f * transitionGlow;
        float b = 1.0f;
        emitGlowBox(glowVc, mat, xMid - t, y1 - t, z0, xMid + t, y1 + t, z1, r, g, b, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0 - t, z0, xMid + t, y0 + t, z1, r, g, b, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0, z0 - t, xMid + t, y1, z0 + t, r, g, b, alpha);
        emitGlowBox(glowVc, mat, xMid - t, y0, z1 - t, xMid + t, y1, z1 + t, r, g, b, alpha);

        float ta = alpha * 0.75f;
        emitBeam(glowVc, mat, xMid, ay0, az0, xMid, y0, z0, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, xMid, ay0, az1, xMid, y0, z1, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, xMid, ay1, az0, xMid, y1, z0, 0.018f, 0.98f, 0.82f, 0.44f, ta);
        emitBeam(glowVc, mat, xMid, ay1, az1, xMid, y1, z1, 0.018f, 0.98f, 0.82f, 0.44f, ta);
    }

    private static void emitBeam(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float radius,
        float r, float g, float b, float a
    ) {
        float ca = Mth.clamp(a, 0.0f, 1.0f);
        addDoubleQuad(vc, mat, x0, y0 - radius, z0, x1, y1 - radius, z1, x1, y1 + radius, z1, x0, y0 + radius, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x0 - radius, y0, z0 - radius, x1 - radius, y1, z1 - radius, x1 + radius, y1, z1 + radius, x0 + radius, y0, z0 + radius, r, g, b, ca);
    }

    private static void emitGlowBox(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0, float x1, float y1, float z1,
        float r, float g, float b, float a
    ) {
        float ca = Mth.clamp(a, 0.0f, 1.0f);
        addDoubleQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, ca);
        addDoubleQuad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, ca);
        addDoubleQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, ca);
        addDoubleQuad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, ca);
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
