package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionNetwork;
import com.cmnh.curvymagic.ascension.AscensionNetwork.ClientRocketShieldState;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RocketShieldSyncPayload;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Pure client-side renderer for the 4-tier rocket Magic Field Shields (spec 11.3 R7).
 *
 * <p>Hooks {@link RenderLevelStageEvent} ({@code AFTER_TRANSLUCENT_BLOCKS}) so it renders cleanly
 * on Ad Astra rockets (which extend {@code Vehicle}, not {@code LivingEntity}). Registers two
 * dedicated fixed buffers ({@link #SHIELD_SHELL_TYPE} and {@link #SHIELD_GLOW_TYPE}) and batches
 * strictly per-RenderType.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class RocketShieldRenderer {
    public static final RenderType SHIELD_SHELL_TYPE = ShieldRenderTypes.createShellType();
    public static final RenderType SHIELD_GLOW_TYPE = ShieldRenderTypes.createGlowType();

    private static final double SHATTER_DURATION_TICKS = 12.0;
    private static final double PASSING_FADE_TICKS = 10.0;
    private static final double RIFT_ARC_TRIGGER_DIST = 14.0;
    private static final int SHELL_SIDES = 8;
    private static final int SHELL_RINGS = 6;
    private static final float SHELL_RADIUS = 1.48f;
    private static final float SHELL_HEIGHT = 4.65f;

    private static volatile boolean initialized = false;

    private record VisibleShield(
        int entityId,
        int tier,
        byte state,
        Vec3 worldPos,
        double elapsedTicks,
        double distanceToPlane
    ) {}

    private RocketShieldRenderer() {}

    public static void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        if (modBus != null) {
            modBus.addListener(RocketShieldRenderer::onRegisterRenderBuffers);
        }
        NeoForge.EVENT_BUS.addListener(RocketShieldRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(RocketShieldRenderer::onLoggingOut);
        CurvyMagicMod.LOGGER.info("Registered RocketShieldRenderer (4-tier magic field shields).");
    }

    public static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        registerSafely(event, SHIELD_SHELL_TYPE);
        registerSafely(event, SHIELD_GLOW_TYPE);
    }

    private static void registerSafely(RegisterRenderBuffersEvent event, RenderType rt) {
        try {
            event.registerRenderBuffer(rt);
        } catch (IllegalStateException | IllegalArgumentException ignored) {
            // Already registered
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AscensionNetwork.clearClientRocketShields();
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (AscensionNetwork.CLIENT_ROCKET_SHIELDS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return;
        }

        String currentDim = level.dimension().location().toString();
        long gameTime = level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camPos = event.getCamera().getPosition();

        List<VisibleShield> visible = new ArrayList<>();
        List<Integer> expiredIds = new ArrayList<>();

        for (ClientRocketShieldState entry : AscensionNetwork.CLIENT_ROCKET_SHIELDS.values()) {
            if (entry == null || !currentDim.equals(entry.dimensionId())) {
                continue;
            }
            RocketShieldSyncPayload p = entry.payload();
            byte state = p.shieldState();
            if (state == AscensionNetwork.SHIELD_STATE_OFF) {
                expiredIds.add(p.rocketEntityId());
                continue;
            }

            double elapsed = Math.max(0.0, (gameTime + partialTick) - p.serverStartTick());
            if (state == AscensionNetwork.SHIELD_STATE_SHATTERED && elapsed > SHATTER_DURATION_TICKS) {
                expiredIds.add(p.rocketEntityId());
                continue;
            }
            if (state == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL && elapsed > PASSING_FADE_TICKS) {
                expiredIds.add(p.rocketEntityId());
                continue;
            }

            BlockPos origin = p.originPos();
            double planeY = origin.getY() + AscensionConstants.FLIGHT_PLANE_OFFSET_Y;
            Entity entity = level.getEntity(p.rocketEntityId());
            Vec3 worldPos;
            if (entity != null && !entity.isRemoved()) {
                worldPos = entity.getPosition(partialTick);
            } else if (state == AscensionNetwork.SHIELD_STATE_SHATTERED
                || state == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL) {
                worldPos = new Vec3(origin.getX() + 0.5, planeY, origin.getZ() + 0.5);
            } else {
                continue;
            }

            if (worldPos.distanceToSqr(camPos) > 160.0 * 160.0) {
                continue;
            }
            double distToPlane = Math.abs(planeY - worldPos.y);
            visible.add(new VisibleShield(
                p.rocketEntityId(),
                Mth.clamp(p.rocketTier(), 1, AscensionConstants.MAX_ROCKET_TIER),
                state,
                worldPos,
                elapsed,
                distToPlane
            ));
        }

        for (Integer expId : expiredIds) {
            AscensionNetwork.CLIENT_ROCKET_SHIELDS.remove(expId);
        }
        if (visible.isEmpty()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        try {
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            int shellVerts = 0;
            VertexConsumer shellVc = bufferSource.getBuffer(SHIELD_SHELL_TYPE);
            for (VisibleShield vs : visible) {
                poseStack.pushPose();
                try {
                    poseStack.translate(vs.worldPos.x, vs.worldPos.y, vs.worldPos.z);
                    shellVerts += emitShellPass(poseStack.last().pose(), shellVc, vs.tier, vs.state, vs.elapsedTicks);
                } finally {
                    poseStack.popPose();
                }
            }
            if (shellVerts > 0) {
                bufferSource.endBatch(SHIELD_SHELL_TYPE);
            }

            int glowVerts = 0;
            VertexConsumer glowVc = bufferSource.getBuffer(SHIELD_GLOW_TYPE);
            for (VisibleShield vs : visible) {
                poseStack.pushPose();
                try {
                    poseStack.translate(vs.worldPos.x, vs.worldPos.y, vs.worldPos.z);
                    glowVerts += emitGlowPass(poseStack.last().pose(), glowVc, vs.tier, vs.state, vs.elapsedTicks, vs.distanceToPlane);
                } finally {
                    poseStack.popPose();
                }
            }
            if (glowVerts > 0) {
                bufferSource.endBatch(SHIELD_GLOW_TYPE);
            }
        } finally {
            poseStack.popPose();
        }
    }

    /**
     * Pure offline headless dry-run entry point for M11 regression testing across all 4 rocket tiers
     * and all active shield states (zero OpenGL calls).
     */
    public static int dryRunBuildShieldVertices(
        int rocketTier,
        byte shieldState,
        double elapsedTicks,
        double distanceToPlane
    ) {
        if (shieldState == AscensionNetwork.SHIELD_STATE_OFF) {
            return 0;
        }
        int safeTier = Mth.clamp(rocketTier, 1, AscensionConstants.MAX_ROCKET_TIER);
        PoseStack poseStack = new PoseStack();
        CountingVertexConsumer shellCounter = new CountingVertexConsumer();
        CountingVertexConsumer glowCounter = new CountingVertexConsumer();

        poseStack.pushPose();
        try {
            Matrix4f mat = poseStack.last().pose();
            emitShellPass(mat, shellCounter, safeTier, shieldState, Math.max(0.0, elapsedTicks));
            emitGlowPass(mat, glowCounter, safeTier, shieldState, Math.max(0.0, elapsedTicks), Math.max(0.0, distanceToPlane));
        } finally {
            poseStack.popPose();
        }
        if (!poseStack.clear()) {
            throw new IllegalStateException("Unbalanced PoseStack in RocketShieldRenderer.dryRunBuildShieldVertices");
        }
        return shellCounter.vertexCount + glowCounter.vertexCount;
    }

    private static int emitShellPass(
        Matrix4f mat,
        VertexConsumer vc,
        int tier,
        byte state,
        double elapsedTicks
    ) {
        int rgb = AscensionConstants.getShieldColorRgb(tier);
        int verts = 0;

        if (state == AscensionNetwork.SHIELD_STATE_SHATTERED) {
            double p = Mth.clamp(elapsedTicks / SHATTER_DURATION_TICKS, 0.0, 1.0);
            if (p >= 1.0) {
                return 0;
            }
            int alpha = Mth.clamp((int) (205.0 * (1.0 - p)), 16, 210);
            int tileCount = 24;
            for (int i = 0; i < tileCount; i++) {
                double ang = (Math.PI * 2.0 * i) / tileCount + p * 0.8;
                double ring = (i % 4) * 1.1;
                double rad = SHELL_RADIUS + p * (2.6 + (i % 3) * 0.75);
                double cx = Math.cos(ang) * rad;
                double cy = 0.6 + ring + p * ((i % 5) - 2.0) * 0.65;
                double cz = Math.sin(ang) * rad;
                float s = (float) (0.32 * (1.0 - 0.55 * p));
                int col = (i % 3 == 0) ? 0xFF6A3D : rgb;
                verts += emitFlatTile(vc, mat, (float) cx, (float) cy, (float) cz, s, (float) ang, col, alpha);
            }
            return verts;
        }

        double minYFrac = 0.0;
        double maxYFrac = 1.0;
        if (state == AscensionNetwork.SHIELD_STATE_IGNITED
            || state == AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD) {
            // Tail-to-nose progressive tile closure over first 18 ticks
            maxYFrac = Mth.clamp(elapsedTicks / 18.0, 0.12, 1.0);
        } else if (state == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL) {
            // Top-down peeling fade while passing cleanly through the rift
            double fade = Mth.clamp(elapsedTicks / PASSING_FADE_TICKS, 0.0, 1.0);
            maxYFrac = Math.max(0.0, 1.0 - fade);
            if (maxYFrac <= 1e-3) {
                return 0;
            }
        }

        boolean overload = state == AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD;
        for (int r = 0; r < SHELL_RINGS; r++) {
            double rf0 = (double) r / SHELL_RINGS;
            double rf1 = (double) (r + 1) / SHELL_RINGS;
            if (rf0 >= maxYFrac || rf1 <= minYFrac) {
                continue;
            }
            double y0 = rf0 * SHELL_HEIGHT;
            double y1 = Math.min(rf1, maxYFrac) * SHELL_HEIGHT;
            double rad0 = shellProfileRadius(rf0);
            double rad1 = shellProfileRadius(Math.min(rf1, maxYFrac));

            for (int s = 0; s < SHELL_SIDES; s++) {
                double a0 = (Math.PI * 2.0 * s) / SHELL_SIDES;
                double a1 = (Math.PI * 2.0 * (s + 1)) / SHELL_SIDES;

                // Overload flicker & peeling square tiles
                double peelOffset = 0.0;
                int tileRgb = rgb;
                int tileAlpha = 104;
                if (overload) {
                    double flick = Math.sin(elapsedTicks * 1.9 + r * 2.3 + s * 1.7);
                    if (flick > 0.65) {
                        tileRgb = 0xFF7744;
                        tileAlpha = 168;
                        peelOffset = 0.22 * (flick - 0.65);
                    } else if (flick < -0.55) {
                        tileAlpha = 42;
                    }
                }

                double rr0 = rad0 + peelOffset;
                double rr1 = rad1 + peelOffset;
                float x00 = (float) (Math.cos(a0) * rr0);
                float z00 = (float) (Math.sin(a0) * rr0);
                float x10 = (float) (Math.cos(a1) * rr0);
                float z10 = (float) (Math.sin(a1) * rr0);
                float x11 = (float) (Math.cos(a1) * rr1);
                float z11 = (float) (Math.sin(a1) * rr1);
                float x01 = (float) (Math.cos(a0) * rr1);
                float z01 = (float) (Math.sin(a0) * rr1);

                emitColorQuad(vc, mat,
                    x00, (float) y0, z00,
                    x10, (float) y0, z10,
                    x11, (float) y1, z11,
                    x01, (float) y1, z01,
                    tileRgb, tileAlpha);
                verts += 4;
            }
        }
        return verts;
    }

    private static int emitGlowPass(
        Matrix4f mat,
        VertexConsumer vc,
        int tier,
        byte state,
        double elapsedTicks,
        double distanceToPlane
    ) {
        int rgb = AscensionConstants.getShieldColorRgb(tier);
        int brightRgb = mixWhite(rgb, 0.52f);
        int verts = 0;

        if (state == AscensionNetwork.SHIELD_STATE_SHATTERED) {
            double p = Mth.clamp(elapsedTicks / SHATTER_DURATION_TICKS, 0.0, 1.0);
            if (p >= 1.0) {
                return 0;
            }
            int alpha = Mth.clamp((int) (235.0 * (1.0 - p)), 20, 240);
            for (int i = 0; i < 12; i++) {
                double ang = (Math.PI * 2.0 * i) / 12.0;
                Vec3 a = new Vec3(Math.cos(ang) * 0.4, 2.0, Math.sin(ang) * 0.4);
                Vec3 b = new Vec3(Math.cos(ang) * (1.2 + p * 3.8), 2.0 + ((i % 3) - 1.0) * 1.4, Math.sin(ang) * (1.2 + p * 3.8));
                verts += emitBeam(vc, mat, a, b, 0.09f, (i & 1) == 0 ? 0xFF8844 : brightRgb, alpha);
            }
            return verts;
        }

        double fadeAlpha = state == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL
            ? Math.max(0.0, 1.0 - elapsedTicks / PASSING_FADE_TICKS)
            : 1.0;
        if (fadeAlpha <= 1e-3) {
            return 0;
        }

        // 1 / 2 / 3 / 4 bottom diamond/prism luminous bands distinguishing Tier I..IV
        int bandCount = Mth.clamp(tier, 1, 4);
        int bandAlpha = Mth.clamp((int) (215.0 * fadeAlpha), 24, 235);
        for (int b = 0; b < bandCount; b++) {
            float by = 0.24f + b * 0.26f;
            float br = SHELL_RADIUS + 0.09f + b * 0.03f;
            float halfH = 0.065f;
            for (int s = 0; s < SHELL_SIDES; s++) {
                double a0 = (Math.PI * 2.0 * s) / SHELL_SIDES + elapsedTicks * 0.04 * ((b & 1) == 0 ? 1.0 : -1.0);
                double a1 = a0 + (Math.PI * 2.0) / SHELL_SIDES;
                double aMid = 0.5 * (a0 + a1);
                float x0 = (float) (Math.cos(a0) * br);
                float z0 = (float) (Math.sin(a0) * br);
                float x1 = (float) (Math.cos(a1) * br);
                float z1 = (float) (Math.sin(a1) * br);
                float xm = (float) (Math.cos(aMid) * (br + 0.10f));
                float zm = (float) (Math.sin(aMid) * (br + 0.10f));
                emitColorQuad(vc, mat,
                    x0, by, z0,
                    xm, by + halfH, zm,
                    x1, by, z1,
                    xm, by - halfH, zm,
                    (b == bandCount - 1) ? brightRgb : rgb,
                    bandAlpha);
                verts += 4;
            }
        }

        // Forked lightning arcs drawn from nearby rift rim to shield surface when within 14 blocks
        if (distanceToPlane <= RIFT_ARC_TRIGGER_DIST) {
            double proximity = 1.0 - (distanceToPlane / RIFT_ARC_TRIGGER_DIST);
            int arcCount = state == AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD ? 8 : 4;
            int arcAlpha = Mth.clamp((int) ((110.0 + 130.0 * proximity) * fadeAlpha), 28, 245);
            int arcRgb = state == AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD ? 0xFF8855 : brightRgb;
            for (int i = 0; i < arcCount; i++) {
                double ang = (Math.PI * 2.0 * i) / arcCount + elapsedTicks * 0.12;
                Vec3 shieldPt = new Vec3(
                    Math.cos(ang) * SHELL_RADIUS,
                    SHELL_HEIGHT * (0.45 + 0.35 * Math.sin(elapsedTicks * 0.25 + i)),
                    Math.sin(ang) * SHELL_RADIUS
                );
                Vec3 rimPt = new Vec3(
                    Math.cos(ang + 0.25) * (SHELL_RADIUS + 2.4),
                    Math.min(SHELL_HEIGHT + 3.2, SHELL_HEIGHT + distanceToPlane * 0.4),
                    Math.sin(ang + 0.25) * (SHELL_RADIUS + 2.4)
                );
                Vec3 midPt = shieldPt.add(rimPt).scale(0.5)
                    .add(Math.sin(elapsedTicks * 0.9 + i * 2.0) * 0.45, 0.25, Math.cos(elapsedTicks * 0.8 + i * 1.7) * 0.45);
                verts += emitBeam(vc, mat, rimPt, midPt, 0.065f, arcRgb, arcAlpha);
                verts += emitBeam(vc, mat, midPt, shieldPt, 0.065f, rgb, arcAlpha);
            }
        }

        return verts;
    }

    private static double shellProfileRadius(double yFrac) {
        if (yFrac <= 0.72) {
            return SHELL_RADIUS;
        }
        double taper = (yFrac - 0.72) / 0.28;
        return SHELL_RADIUS * Math.max(0.18, 1.0 - 0.82 * taper * taper);
    }

    private static int emitFlatTile(
        VertexConsumer vc,
        Matrix4f mat,
        float cx, float cy, float cz,
        float s,
        float yaw,
        int rgb,
        int alpha
    ) {
        float cos = (float) Math.cos(yaw);
        float sin = (float) Math.sin(yaw);
        float rx = -sin * s;
        float rz = cos * s;
        emitColorQuad(vc, mat,
            cx - rx, cy - s, cz - rz,
            cx + rx, cy - s, cz + rz,
            cx + rx, cy + s, cz + rz,
            cx - rx, cy + s, cz - rz,
            rgb, alpha);
        return 4;
    }

    private static int emitBeam(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 p0,
        Vec3 p1,
        float halfWidth,
        int rgb,
        int alpha
    ) {
        Vector3f d = new Vector3f((float) (p1.x - p0.x), (float) (p1.y - p0.y), (float) (p1.z - p0.z));
        if (d.lengthSquared() < 1e-8f) {
            return 0;
        }
        d.normalize();
        Vector3f ref = Math.abs(d.y) > 0.92f ? new Vector3f(1f, 0f, 0f) : new Vector3f(0f, 1f, 0f);
        Vector3f sideA = new Vector3f(d).cross(ref).normalize().mul(halfWidth);
        Vector3f sideB = new Vector3f(d).cross(sideA).normalize().mul(halfWidth);

        float x0 = (float) p0.x, y0 = (float) p0.y, z0 = (float) p0.z;
        float x1 = (float) p1.x, y1 = (float) p1.y, z1 = (float) p1.z;

        emitColorQuad(vc, mat,
            x0 - sideA.x, y0 - sideA.y, z0 - sideA.z,
            x0 + sideA.x, y0 + sideA.y, z0 + sideA.z,
            x1 + sideA.x, y1 + sideA.y, z1 + sideA.z,
            x1 - sideA.x, y1 - sideA.y, z1 - sideA.z,
            rgb, alpha);
        emitColorQuad(vc, mat,
            x0 - sideB.x, y0 - sideB.y, z0 - sideB.z,
            x0 + sideB.x, y0 + sideB.y, z0 + sideB.z,
            x1 + sideB.x, y1 + sideB.y, z1 + sideB.z,
            x1 - sideB.x, y1 - sideB.y, z1 - sideB.z,
            rgb, alpha);
        return 8;
    }

    private static void emitColorQuad(
        VertexConsumer vc,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        int rgb,
        int alpha
    ) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp(alpha, 0, 255);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
    }

    private static int mixWhite(int rgb, float t) {
        float u = Mth.clamp(t, 0.0f, 1.0f);
        int r = Math.round(((rgb >>> 16) & 0xFF) + (255 - ((rgb >>> 16) & 0xFF)) * u);
        int g = Math.round(((rgb >>> 8) & 0xFF) + (255 - ((rgb >>> 8) & 0xFF)) * u);
        int b = Math.round((rgb & 0xFF) + (255 - (rgb & 0xFF)) * u);
        return (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255);
    }

    private static final class ShieldRenderTypes extends RenderStateShard {
        private ShieldRenderTypes() {
            super("cmnh_rocket_shield_state", () -> {}, () -> {});
        }

        private static RenderType createShellType() {
            return RenderType.create(
                "cmnh_rocket_shield_shell",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)
            );
        }

        private static RenderType createGlowType() {
            return RenderType.create(
                "cmnh_rocket_shield_glow",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)
            );
        }
    }

    private static final class CountingVertexConsumer implements VertexConsumer {
        int vertexCount = 0;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)) {
                throw new IllegalStateException("Non-finite shield vertex: (" + x + "," + y + "," + z + ")");
            }
            vertexCount++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float nx, float ny, float nz) {
            return this;
        }
    }
}
