package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionConstants.RouteSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.Stage;
import com.cmnh.curvymagic.ascension.AscensionGeometry;
import com.cmnh.curvymagic.ascension.AscensionItems;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationPhase;
import com.cmnh.curvymagic.ascension.AscensionNetwork;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RiftSyncPayload;
import com.cmnh.curvymagic.client.DimensionalRiftSpec.RouteVisualSpec;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Client renderer for the 36x12 seven-color Dimensional Ascension Station spatial rift.
 *
 * <p>Uses two dedicated fixed-buffer {@link RenderType}s ({@link #RIFT_CORE_TYPE} and
 * {@link #RIFT_GLOW_TYPE}) registered through {@link RegisterRenderBuffersEvent}, strict
 * per-{@link RenderType} batching (never interleaving two {@link VertexConsumer}s), guarded
 * {@code try/finally popPose()} blocks, 48/96/160 LOD scaling and frustum culling, minimal-particle
 * degradation, and an offline headless {@link #dryRunBuildVertices} verification entrypoint.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class DimensionalRiftRenderer {
    private static final String[] SPACE_OVERLAY_KEYS = {
        "nether", "end", "moon", "mars", "venus", "mercury", "glacio"
    };
    private static final String[] PLANET_KEYS = {
        "moon", "mars", "venus", "mercury", "glacio"
    };
    /** Axial tilt degrees (around Z) for Moon, Mars, Venus, Mercury, Glacio 3D block planets. */
    private static final float[] PLANET_TILT_DEG = {
        16.0f, 22.0f, 18.0f, 14.0f, 24.0f
    };
    private static final double RIFT_MAX_HALF_WIDTH = 6.0;
    private static final double PLANET_PORTAL_DEPTH = 12.0;
    private static final double PLANET_PORTAL_HALF_RADIUS = 2.6;
    private static final double PLANET_CAM_PLANE_EPS = 0.45;
    private static final double PLANET_GRAZING_FADE_END = 2.25;
    private static final double RIFT_PLANE_NORM_LEN = Math.sqrt(
        1.0 + AscensionGeometry.RIFT_PLANE_SLOPE_X * AscensionGeometry.RIFT_PLANE_SLOPE_X
            + AscensionGeometry.RIFT_PLANE_SLOPE_Z * AscensionGeometry.RIFT_PLANE_SLOPE_Z
    );
    private static final double RIFT_PLANE_NX = -AscensionGeometry.RIFT_PLANE_SLOPE_X / RIFT_PLANE_NORM_LEN;
    private static final double RIFT_PLANE_NY = 1.0 / RIFT_PLANE_NORM_LEN;
    private static final double RIFT_PLANE_NZ = -AscensionGeometry.RIFT_PLANE_SLOPE_Z / RIFT_PLANE_NORM_LEN;
    private static final Vec3 DEFAULT_DRY_RUN_CAM_LOCAL = new Vec3(0.0, 4.0, 0.0);

    /** Pass 1A: Vanilla End Portal void shader base (double-sided, no depth write). */
    public static final RenderType RIFT_VOID_PORTAL_TYPE = RiftRenderTypes.createVoidPortalType();

    /** Pass 1B: 7 dimension-specific seamless space parallax overlays (routeIndex 0..6, no depth write). */
    public static final RenderType[] RIFT_SPACE_OVERLAY_TYPES = RiftRenderTypes.createSpaceOverlayTypes();

    /** Pass 1C: 5 deep-space portal-projected 3D pixel-art block planets (routeIndex 2..6, double-sided clipped, no depth write). */
    public static final RenderType[] RIFT_PLANET_TYPES = RiftRenderTypes.createPlanetTypes();

    /** Pass 1D: Two-sided depth-tested translucent pass (no depth write) for star specks, eye body, and shards. */
    public static final RenderType RIFT_CORE_TYPE = RiftRenderTypes.createCoreType();

    /** Pass 2: Additive luminous pass (no depth write) for rim highlights, inner/outer arcs, filaments, dust, and glow. */
    public static final RenderType RIFT_GLOW_TYPE = RiftRenderTypes.createGlowType();

    private static final int DARK_CORE_RGB = 0x06030D;
    private static final int DARK_SHARD_RGB = 0x161422;
    private static final double AMBIENT_PARTICLE_RANGE_SQ = 48.0 * 48.0;
    private static final long RIFT_CACHE_MAX_AGE_TICKS = 100L;

    private static volatile boolean initialized = false;
    private static boolean wasJumpKeyDownOnRocket = false;
    private static int lastRocketEntityId = -1;
    private static String lastClientDimId = null;

    /** Summary returned by {@link #dryRunBuildVertices} and headless test entrypoints. */
    public record DryRunReport(
        int lodLevel,
        int routeIndex,
        int coreVertices,
        int glowVertices,
        int totalVertices,
        int coreQuads,
        int glowQuads,
        boolean poseStackBalanced
    ) {}

    /** Detailed per-layer vertex breakdown for 0.19.4 offline regression verification. */
    public record LayerBreakdown(
        int voidPortalVertices,
        int spaceOverlayVertices,
        int planetVertices,
        int coreVertices,
        int glowVertices,
        boolean poseStackBalanced
    ) {}

    private record VisibleRift(
        RiftSyncPayload payload,
        Direction facing,
        RouteVisualSpec route,
        Stage stage,
        StationPhase phase,
        int lodLevel,
        double timeSec,
        double elapsedTicks,
        double animTimeSec,
        double phaseScale,
        boolean showEye,
        boolean riftOpen,
        boolean minimalParticles,
        Vec3 camLocalPos
    ) {}

    private DimensionalRiftRenderer() {}

    /**
     * Hooks fixed render buffer registration onto {@code modBus}, and level stage rendering plus
     * client logout cache cleanup onto {@link NeoForge#EVENT_BUS}.
     */
    public static void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        if (modBus != null) {
            modBus.addListener(DimensionalRiftRenderer::onRegisterRenderBuffers);
        }
        NeoForge.EVENT_BUS.addListener(DimensionalRiftRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(DimensionalRiftRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(DimensionalRiftRenderer::onLoggingOut);
        DimensionalRiftSpec spec = DimensionalRiftSpec.getInstance();
        CurvyMagicMod.LOGGER.info(
            "Registered DimensionalRiftRenderer ({} routes, schema={}).",
            spec.routes().size(),
            spec.schema()
        );
    }

    /** Registers dedicated fixed buffers for all rift RenderTypes to prevent shared-buffer flushes. */
    public static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        registerFixedBufferSafely(event, RIFT_VOID_PORTAL_TYPE);
        for (RenderType overlayType : RIFT_SPACE_OVERLAY_TYPES) {
            registerFixedBufferSafely(event, overlayType);
        }
        for (RenderType planetType : RIFT_PLANET_TYPES) {
            registerFixedBufferSafely(event, planetType);
        }
        registerFixedBufferSafely(event, RIFT_CORE_TYPE);
        registerFixedBufferSafely(event, RIFT_GLOW_TYPE);
    }

    private static void registerFixedBufferSafely(RegisterRenderBuffersEvent event, RenderType type) {
        try {
            event.registerRenderBuffer(type);
        } catch (IllegalStateException | IllegalArgumentException ignored) {
            // Already registered by another listener
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AscensionNetwork.clearClientCache();
        AscensionNetwork.clearClientRocketShields();
        wasJumpKeyDownOnRocket = false;
        lastRocketEntityId = -1;
        lastClientDimId = null;
    }

    // -------------------------------------------------------------------------
    // Client Tick: Cache Hygiene, Under-Tier Jump Release C2S & Particles
    // -------------------------------------------------------------------------

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            wasJumpKeyDownOnRocket = false;
            lastRocketEntityId = -1;
            lastClientDimId = null;
            return;
        }

        String currentDimId = level.dimension().location().toString();
        long gameTime = level.getGameTime();
        if (lastClientDimId != null && !lastClientDimId.equals(currentDimId)) {
            AscensionNetwork.clearClientCache();
        }
        lastClientDimId = currentDimId;

        if (!AscensionConstants.OVERWORLD_DIMENSION.equals(currentDimId)) {
            AscensionNetwork.pruneExpiredOrOtherDimRifts(currentDimId, gameTime, RIFT_CACHE_MAX_AGE_TICKS);
            AscensionNetwork.pruneExpiredOrOtherDimRocketShields(currentDimId, gameTime, 120L);
        } else if ((gameTime % 20L) == 0L) {
            AscensionNetwork.pruneExpiredOrOtherDimRifts(currentDimId, gameTime, RIFT_CACHE_MAX_AGE_TICKS);
            AscensionNetwork.pruneExpiredOrOtherDimRocketShields(currentDimId, gameTime, 120L);
        }

        // P1-4: Detect jump-key falling edge while riding an unlaunched Ad Astra rocket -> send C2S release
        tickUnderTierJumpKeyRelease(mc, player);

        if (mc.isPaused() || isMinimalParticles(mc)) {
            return;
        }

        if (AscensionConstants.OVERWORLD_DIMENSION.equals(currentDimId)) {
            tickEyeSocketAmbientParticles(level, player, gameTime);
        }
        tickHeldEyeParticles(level, player, gameTime);
    }

    private static void tickUnderTierJumpKeyRelease(Minecraft mc, LocalPlayer player) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null || !isAdAstraRocketClient(vehicle) || isRocketLaunchingOrFlyingClient(vehicle)) {
            wasJumpKeyDownOnRocket = false;
            lastRocketEntityId = -1;
            return;
        }

        int vehicleId = vehicle.getId();
        boolean isDown = mc.options != null && mc.options.keyJump.isDown();
        if (wasJumpKeyDownOnRocket && !isDown && lastRocketEntityId == vehicleId) {
            AscensionNetwork.sendUnderTierRelease(vehicleId);
        }
        wasJumpKeyDownOnRocket = isDown;
        lastRocketEntityId = vehicleId;
    }

    private static void tickEyeSocketAmbientParticles(Level level, LocalPlayer player, long gameTime) {
        if (AscensionNetwork.CLIENT_RIFTS.isEmpty()) {
            return;
        }
        DimensionalRiftSpec spec = DimensionalRiftSpec.getInstance();
        Vec3 playerPos = player.position();
        RandomSource rand = level.getRandom();

        for (RiftSyncPayload payload : AscensionNetwork.CLIENT_RIFTS.values()) {
            // Strictly skip when eye is absent/consumed or routeIndex < 0 (never fall back to route 0 Nether embers).
            if (payload == null || !payload.active() || !payload.hasEye() || payload.routeIndex() < 0) {
                continue;
            }
            if (((gameTime + Math.abs(payload.seed() % 5L)) % 5L) != 0L) {
                continue;
            }
            Direction facing = decodeFacing(payload.facingOrdinal());
            Vec3 eyeWorld = DimensionalRiftSpec.localToWorld(
                payload.originPos(), facing, spec.eyeX(), spec.eyeY(), spec.eyeZ()
            );
            if (playerPos.distanceToSqr(eyeWorld) > AMBIENT_PARTICLE_RANGE_SQ) {
                continue;
            }

            RouteVisualSpec route = spec.routeAt(payload.routeIndex());
            int routeIdx = Math.floorMod(route.index(), 7);
            DustParticleOptions primaryDust = new DustParticleOptions(rgbToVector3f(route.primaryColor()), 0.95f);
            DustParticleOptions edgeDust = new DustParticleOptions(rgbToVector3f(route.edgeColor()), 0.85f);

            double ang = rand.nextDouble() * DimensionalRiftSpec.TAU;
            double rad = 0.55 + rand.nextDouble() * 0.55;
            double ox = Math.cos(ang) * rad;
            double oz = Math.sin(ang) * rad;
            double oy = (rand.nextDouble() - 0.5) * 0.55;

            switch (routeIdx) {
                case 0 -> { // Nether: rising flame embers + fiery orange dust
                    level.addParticle(ParticleTypes.FLAME, eyeWorld.x + ox * 0.7, eyeWorld.y - 0.2 + oy * 0.4, eyeWorld.z + oz * 0.7, 0.0, 0.045, 0.0);
                    level.addParticle(primaryDust, eyeWorld.x + ox, eyeWorld.y + oy, eyeWorld.z + oz, 0.0, 0.03, 0.0);
                }
                case 1 -> { // End: inward purple starlight portal motes + violet dust
                    level.addParticle(ParticleTypes.PORTAL, eyeWorld.x + ox * 1.25, eyeWorld.y + oy, eyeWorld.z + oz * 1.25, -ox * 0.14, -oy * 0.10, -oz * 0.14);
                    level.addParticle(primaryDust, eyeWorld.x + ox * 0.8, eyeWorld.y + oy * 0.7, eyeWorld.z + oz * 0.8, 0.0, 0.01, 0.0);
                }
                case 2 -> { // Moon: serene silver-blue lunar dust drift
                    level.addParticle(primaryDust, eyeWorld.x + ox, eyeWorld.y + oy, eyeWorld.z + oz, 0.0, 0.015, 0.0);
                    level.addParticle(edgeDust, eyeWorld.x - ox * 0.65, eyeWorld.y + 0.15, eyeWorld.z - oz * 0.65, 0.0, 0.01, 0.0);
                }
                case 3 -> { // Mars: swirling crimson sand motes
                    double vx = -Math.sin(ang) * 0.05;
                    double vz = Math.cos(ang) * 0.05;
                    level.addParticle(primaryDust, eyeWorld.x + ox, eyeWorld.y + oy * 0.4, eyeWorld.z + oz, vx, 0.005, vz);
                    level.addParticle(edgeDust, eyeWorld.x - ox * 0.8, eyeWorld.y - oy * 0.3, eyeWorld.z - oz * 0.8, -vx, 0.005, -vz);
                }
                case 4 -> { // Venus: golden solar prominence flames + amber dust
                    level.addParticle(ParticleTypes.FLAME, eyeWorld.x + ox, eyeWorld.y + oy * 0.5, eyeWorld.z + oz, ox * 0.02, 0.025, oz * 0.02);
                    level.addParticle(edgeDust, eyeWorld.x + ox * 1.1, eyeWorld.y + oy * 0.6, eyeWorld.z + oz * 1.1, 0.0, 0.02, 0.0);
                }
                case 5 -> { // Mercury: cyan-teal rune glyphs + prism dust
                    level.addParticle(ParticleTypes.ENCHANT, eyeWorld.x + ox * 1.1, eyeWorld.y + 0.35 + oy * 0.4, eyeWorld.z + oz * 1.1, -ox * 0.08, -0.04, -oz * 0.08);
                    level.addParticle(primaryDust, eyeWorld.x + ox * 0.75, eyeWorld.y + oy * 0.5, eyeWorld.z + oz * 0.75, 0.0, 0.01, 0.0);
                }
                default -> { // Glacio: drifting snowflakes + ice-blue frost dust
                    level.addParticle(ParticleTypes.SNOWFLAKE, eyeWorld.x + ox, eyeWorld.y + 0.35 + oy * 0.5, eyeWorld.z + oz, 0.0, -0.02, 0.0);
                    level.addParticle(edgeDust, eyeWorld.x + ox * 0.85, eyeWorld.y + oy * 0.5, eyeWorld.z + oz * 0.85, 0.0, -0.01, 0.0);
                }
            }
        }
    }

    private static void tickHeldEyeParticles(Level level, LocalPlayer player, long gameTime) {
        if ((gameTime % 7L) != 0L) {
            return;
        }
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        ItemStack heldEye = AscensionItems.isDimensionalEye(mainHand)
            ? mainHand
            : (AscensionItems.isDimensionalEye(offHand) ? offHand : ItemStack.EMPTY);
        if (heldEye.isEmpty()) {
            return;
        }

        ResourceLocation key = BuiltInRegistries.ITEM.getKey(heldEye.getItem());
        if (key == null) {
            return;
        }
        RouteSpec routeSpec = AscensionConstants.findRouteByEye(key.toString());
        if (routeSpec == null) {
            return;
        }

        RouteVisualSpec visual = DimensionalRiftSpec.getInstance().routeAt(routeSpec.index());
        DustParticleOptions dust = new DustParticleOptions(rgbToVector3f(visual.primaryColor()), 0.72f);
        RandomSource rand = level.getRandom();
        double yawRad = Math.toRadians(player.getYRot());
        double sideSign = (heldEye == mainHand) ? -1.0 : 1.0;
        double sideX = Math.cos(yawRad) * 0.42 * sideSign - Math.sin(yawRad) * 0.35;
        double sideZ = Math.sin(yawRad) * 0.42 * sideSign + Math.cos(yawRad) * 0.35;

        int count = 1 + rand.nextInt(2);
        for (int i = 0; i < count; i++) {
            double px = player.getX() + sideX + (rand.nextDouble() - 0.5) * 0.28;
            double py = player.getY() + 1.05 + (rand.nextDouble() - 0.5) * 0.30;
            double pz = player.getZ() + sideZ + (rand.nextDouble() - 0.5) * 0.28;
            level.addParticle(dust, px, py, pz, 0.0, 0.015, 0.0);
        }
    }

    private static boolean isAdAstraRocketClient(Entity entity) {
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return key != null && "ad_astra".equals(key.getNamespace()) && key.getPath().contains("rocket");
    }

    private static boolean isRocketLaunchingOrFlyingClient(Entity rocket) {
        for (String name : new String[]{"isLaunching", "isFlying", "hasLaunched"}) {
            try {
                Method m = rocket.getClass().getMethod(name);
                Object res = m.invoke(rocket);
                if (res instanceof Boolean b && b) {
                    return true;
                }
            } catch (Throwable ignored) {
                // optional method
            }
        }
        try {
            Method m = rocket.getClass().getMethod("launchTicks");
            Object res = m.invoke(rocket);
            if (res instanceof Number n && n.intValue() > 0) {
                return true;
            }
        } catch (Throwable ignored) {
            // optional method
        }
        return false;
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return;
        }
        if (!AscensionConstants.OVERWORLD_DIMENSION.equals(level.dimension().location().toString())) {
            return;
        }
        if (AscensionNetwork.CLIENT_RIFTS.isEmpty()) {
            return;
        }

        DimensionalRiftSpec spec = DimensionalRiftSpec.getInstance();
        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long gameTime = level.getGameTime();
        boolean minimalParticles = isMinimalParticles(mc);

        List<VisibleRift> visible = new ArrayList<>();
        for (RiftSyncPayload payload : AscensionNetwork.CLIENT_RIFTS.values()) {
            if (payload == null || !payload.active() || payload.routeIndex() < 0) {
                continue;
            }
            StationPhase phase = decodePhase(payload.phaseOrdinal());
            if (phase == StationPhase.IDLE) {
                continue;
            }

            double elapsedTicks = Math.max(0.0, ((double) gameTime + (double) partialTick) - payload.serverStartTick());
            double animTimeSec = ((double) gameTime + (double) partialTick) / 20.0;
            double phaseScale = spec.computePhaseScale(phase, elapsedTicks, payload.chargeRatio());
            boolean showEye = payload.hasEye() && !payload.eyeMissing() && payload.routeIndex() >= 0;
            boolean riftOpen = isRiftOpenPhase(phase) && payload.routeIndex() >= 0 && phaseScale > 1e-4;
            if (!showEye && !riftOpen) {
                continue;
            }

            Direction facing = decodeFacing(payload.facingOrdinal());
            AABB worldBounds = spec.computeWorldBounds(payload.originPos(), facing);
            if (!event.getFrustum().isVisible(worldBounds)) {
                continue;
            }

            Vec3 riftWorldCenter = DimensionalRiftSpec.localToWorld(
                payload.originPos(), facing, spec.centerX(), spec.centerY(), spec.centerZ()
            );
            Vec3 eyeWorldCenter = DimensionalRiftSpec.localToWorld(
                payload.originPos(), facing, spec.eyeX(), spec.eyeY(), spec.eyeZ()
            );
            double dist = (showEye && riftOpen)
                ? Math.min(camPos.distanceTo(riftWorldCenter), camPos.distanceTo(eyeWorldCenter))
                : (showEye ? camPos.distanceTo(eyeWorldCenter) : camPos.distanceTo(riftWorldCenter));
            int lodLevel = spec.selectLodLevel(dist);
            if (lodLevel < 0) {
                continue;
            }

            visible.add(new VisibleRift(
                payload,
                facing,
                spec.routeAt(payload.routeIndex()),
                decodeStage(payload.stageOrdinal()),
                phase,
                lodLevel,
                elapsedTicks / 20.0,
                elapsedTicks,
                animTimeSec,
                phaseScale,
                showEye,
                riftOpen,
                minimalParticles,
                worldToRiftLocal(payload.originPos(), facing, camPos)
            ));
        }

        if (visible.isEmpty()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        try {
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            renderAllPasses(poseStack, bufferSource, spec, visible);
        } finally {
            poseStack.popPose();
        }
    }

    private static boolean isRiftOpenPhase(StationPhase phase) {
        return phase == StationPhase.OPENING
            || phase == StationPhase.READY
            || phase == StationPhase.IGNITED_LOCKED
            || phase == StationPhase.CLOSING
            || phase == StationPhase.COLLAPSING;
    }

    // -------------------------------------------------------------------------
    // Offline Headless Dry-Run & Test Entrypoints (M11RegressionTest)
    // -------------------------------------------------------------------------

    /**
     * Pure offline vertex-counting dry run verifying zero exceptions, balanced {@link PoseStack},
     * and exact LOD vertex scaling for any route/LOD/time combination without an OpenGL context.
     */
    public static DryRunReport dryRunBuildVertices(
        DimensionalRiftSpec spec,
        int routeIndex,
        int lodLevel,
        double t
    ) {
        return dryRunBuildVertices(
            spec,
            routeIndex,
            lodLevel,
            t,
            Stage.OUTER,
            StationPhase.READY,
            0x51A7E11L + routeIndex * 997L,
            1.0f,
            false
        );
    }

    /** Full-parameter offline vertex-counting dry run. */
    public static DryRunReport dryRunBuildVertices(
        DimensionalRiftSpec spec,
        int routeIndex,
        int lodLevel,
        double t,
        Stage stage,
        StationPhase phase,
        long seed,
        float chargeRatio,
        boolean minimalParticles
    ) {
        return dryRunBuildVertices(spec, routeIndex, lodLevel, t, stage, phase, seed, chargeRatio, minimalParticles, true);
    }

    /** Full-parameter offline vertex-counting dry run with explicit {@code hasEye} control. */
    public static DryRunReport dryRunBuildVertices(
        DimensionalRiftSpec spec,
        int routeIndex,
        int lodLevel,
        double t,
        Stage stage,
        StationPhase phase,
        long seed,
        float chargeRatio,
        boolean minimalParticles,
        boolean hasEye
    ) {
        if (spec == null || lodLevel < 0 || lodLevel >= spec.segments().length || routeIndex < 0) {
            return new DryRunReport(lodLevel, routeIndex, 0, 0, 0, 0, 0, true);
        }

        StationPhase effPhase = phase != null ? phase : StationPhase.READY;
        if (effPhase == StationPhase.IDLE) {
            return new DryRunReport(lodLevel, routeIndex, 0, 0, 0, 0, 0, true);
        }

        double elapsedTicks = Math.max(0.0, t * 20.0);
        double phaseScale = spec.computePhaseScale(effPhase, elapsedTicks, chargeRatio);
        boolean showEye = hasEye && routeIndex >= 0;
        boolean riftOpen = isRiftOpenPhase(effPhase) && routeIndex >= 0 && phaseScale > 1e-4;
        if (!showEye && !riftOpen) {
            return new DryRunReport(lodLevel, routeIndex, 0, 0, 0, 0, 0, true);
        }

        RiftSyncPayload payload = new RiftSyncPayload(
            new BlockPos(0, 67, 18),
            new BlockPos(0, 64, 0),
            (byte) Direction.SOUTH.ordinal(),
            true,
            hasEye,
            routeIndex,
            (byte) (stage != null ? stage.ordinal() : Stage.OUTER.ordinal()),
            (byte) effPhase.ordinal(),
            0L,
            seed,
            chargeRatio
        );
        VisibleRift vr = new VisibleRift(
            payload,
            Direction.SOUTH,
            spec.routeAt(routeIndex),
            stage != null ? stage : Stage.OUTER,
            effPhase,
            lodLevel,
            t,
            elapsedTicks,
            t,
            phaseScale,
            showEye,
            riftOpen,
            minimalParticles,
            DEFAULT_DRY_RUN_CAM_LOCAL
        );

        LayerBreakdown breakdown = executeDryRunBreakdown(spec, vr);
        int coreVerts = breakdown.voidPortalVertices()
            + breakdown.spaceOverlayVertices()
            + breakdown.planetVertices()
            + breakdown.coreVertices();
        int glowVerts = breakdown.glowVertices();
        return new DryRunReport(
            lodLevel,
            routeIndex,
            coreVerts,
            glowVerts,
            coreVerts + glowVerts,
            coreVerts / 4,
            glowVerts / 4,
            breakdown.poseStackBalanced()
        );
    }

    /**
     * Offline headless per-layer vertex breakdown verifying Pass 1A (End Portal void), Pass 1B
     * (dimension space parallax), Pass 1C (5-planet 3D block cube), Pass 1D (core/atmosphere/eye/shards),
     * and Pass 2 (glow beams/rim/halo) with zero OpenGL context.
     */
    public static LayerBreakdown dryRunLayerBreakdown(
        DimensionalRiftSpec spec,
        int routeIndex,
        int lodLevel,
        double t,
        Stage stage,
        StationPhase phase,
        boolean minimalParticles
    ) {
        if (spec == null || lodLevel < 0 || lodLevel >= spec.segments().length || routeIndex < 0) {
            return new LayerBreakdown(0, 0, 0, 0, 0, true);
        }
        StationPhase effPhase = phase != null ? phase : StationPhase.READY;
        if (effPhase == StationPhase.IDLE) {
            return new LayerBreakdown(0, 0, 0, 0, 0, true);
        }
        double elapsedTicks = Math.max(0.0, t * 20.0);
        double phaseScale = spec.computePhaseScale(effPhase, elapsedTicks, 1.0f);
        boolean showEye = routeIndex >= 0;
        boolean riftOpen = isRiftOpenPhase(effPhase) && routeIndex >= 0 && phaseScale > 1e-4;
        if (!showEye && !riftOpen) {
            return new LayerBreakdown(0, 0, 0, 0, 0, true);
        }
        RiftSyncPayload payload = new RiftSyncPayload(
            new BlockPos(0, 67, 18),
            new BlockPos(0, 64, 0),
            (byte) Direction.SOUTH.ordinal(),
            true,
            true,
            routeIndex,
            (byte) (stage != null ? stage.ordinal() : Stage.OUTER.ordinal()),
            (byte) effPhase.ordinal(),
            0L,
            0x51A7E11L + routeIndex * 997L,
            1.0f
        );
        VisibleRift vr = new VisibleRift(
            payload,
            Direction.SOUTH,
            spec.routeAt(routeIndex),
            stage != null ? stage : Stage.OUTER,
            effPhase,
            lodLevel,
            t,
            elapsedTicks,
            t,
            phaseScale,
            showEye,
            riftOpen,
            minimalParticles,
            DEFAULT_DRY_RUN_CAM_LOCAL
        );
        return executeDryRunBreakdown(spec, vr);
    }

    private static LayerBreakdown executeDryRunBreakdown(DimensionalRiftSpec spec, VisibleRift vr) {
        List<AscensionGeometry.RiftColumnQuad> cols = resolveActiveColumns(spec, vr);
        PoseStack poseStack = new PoseStack();
        CountingVertexConsumer voidCounter = new CountingVertexConsumer();
        CountingVertexConsumer overlayCounter = new CountingVertexConsumer();
        CountingVertexConsumer planetCounter = new CountingVertexConsumer();
        CountingVertexConsumer coreCounter = new CountingVertexConsumer();
        CountingVertexConsumer glowCounter = new CountingVertexConsumer();

        poseStack.pushPose();
        try {
            emitVoidPortalPassForRift(poseStack, voidCounter, spec, vr, cols);
            emitSpaceOverlayPassForRift(poseStack, overlayCounter, spec, vr, cols);
            emitPlanetPassForRift(poseStack, planetCounter, spec, vr, cols);
            emitCorePassForRift(poseStack, coreCounter, spec, vr, cols);
            emitGlowPassForRift(poseStack, glowCounter, spec, vr);
        } finally {
            poseStack.popPose();
        }
        return new LayerBreakdown(
            voidCounter.vertexCount,
            overlayCounter.vertexCount,
            planetCounter.vertexCount,
            coreCounter.vertexCount,
            glowCounter.vertexCount,
            poseStack.clear()
        );
    }

    /**
     * Pure offline vertex-counting dry run for each of the 7 Dimensional Eye socket 3D halos.
     * Verifies balanced {@link PoseStack}, finite quad-aligned vertices, and strict LOD scaling
     * without requiring an OpenGL context.
     */
    public static int dryRunEyeHaloVertices(int routeIndex, int lodLevel, double t) {
        if (lodLevel < 0 || lodLevel > 2) {
            return 0;
        }
        DimensionalRiftSpec spec = DimensionalRiftSpec.getInstance();
        RouteVisualSpec route = spec.routeAt(routeIndex);
        PoseStack poseStack = new PoseStack();
        CountingVertexConsumer counter = new CountingVertexConsumer();

        poseStack.pushPose();
        try {
            emitEyeHalo(poseStack, counter, route, StationPhase.READY, lodLevel, t, 1.0, 1.0f);
        } finally {
            poseStack.popPose();
        }
        if (!poseStack.clear()) {
            throw new IllegalStateException("Unbalanced PoseStack in dryRunEyeHaloVertices for route=" + routeIndex);
        }
        return counter.vertexCount;
    }

    /**
     * Headless test entrypoint exercising real {@link MultiBufferSource.BufferSource} batching
     * and {@link MultiBufferSource.BufferSource#endBatch(RenderType)} lifecycle with zero GL calls.
     */
    public static DryRunReport renderSingleRiftForTest(
        PoseStack poseStack,
        MultiBufferSource.BufferSource bufferSource,
        DimensionalRiftSpec spec,
        RiftSyncPayload payload,
        double gameTime,
        float partialTick,
        int lodLevel,
        boolean minimalParticles
    ) {
        return renderSingleRiftForTest(
            poseStack, bufferSource, spec, payload, gameTime, partialTick, lodLevel, minimalParticles, DEFAULT_DRY_RUN_CAM_LOCAL
        );
    }

    /**
     * Headless test entrypoint with explicit station-local camera position for multi-viewpoint
     * portal-window parallax and strict 72-column clipping verification.
     */
    public static DryRunReport renderSingleRiftForTest(
        PoseStack poseStack,
        MultiBufferSource.BufferSource bufferSource,
        DimensionalRiftSpec spec,
        RiftSyncPayload payload,
        double gameTime,
        float partialTick,
        int lodLevel,
        boolean minimalParticles,
        Vec3 camLocalPos
    ) {
        if (payload == null || !payload.active() || payload.routeIndex() < 0 || lodLevel < 0 || lodLevel >= spec.segments().length) {
            return new DryRunReport(lodLevel, payload != null ? payload.routeIndex() : -1, 0, 0, 0, 0, 0, poseStack.clear());
        }
        Direction facing = decodeFacing(payload.facingOrdinal());
        StationPhase phase = decodePhase(payload.phaseOrdinal());
        if (phase == StationPhase.IDLE) {
            return new DryRunReport(lodLevel, payload.routeIndex(), 0, 0, 0, 0, 0, poseStack.clear());
        }
        double elapsedTicks = Math.max(0.0, (gameTime + (double) partialTick) - payload.serverStartTick());
        double animTimeSec = (gameTime + (double) partialTick) / 20.0;
        double phaseScale = spec.computePhaseScale(phase, elapsedTicks, payload.chargeRatio());
        boolean showEye = payload.hasEye() && !payload.eyeMissing() && payload.routeIndex() >= 0;
        boolean riftOpen = isRiftOpenPhase(phase) && payload.routeIndex() >= 0 && phaseScale > 1e-4;
        if (!showEye && !riftOpen) {
            return new DryRunReport(lodLevel, payload.routeIndex(), 0, 0, 0, 0, 0, poseStack.clear());
        }

        VisibleRift vr = new VisibleRift(
            payload,
            facing,
            spec.routeAt(payload.routeIndex()),
            decodeStage(payload.stageOrdinal()),
            phase,
            lodLevel,
            elapsedTicks / 20.0,
            elapsedTicks,
            animTimeSec,
            phaseScale,
            showEye,
            riftOpen,
            minimalParticles,
            camLocalPos != null ? camLocalPos : DEFAULT_DRY_RUN_CAM_LOCAL
        );
        int[] counts = renderAllPasses(poseStack, bufferSource, spec, List.of(vr));
        return new DryRunReport(
            lodLevel,
            payload.routeIndex(),
            counts[0],
            counts[1],
            counts[0] + counts[1],
            counts[0] / 4,
            counts[1] / 4,
            poseStack.clear()
        );
    }

    // -------------------------------------------------------------------------
    // Strict Per-RenderType Batched Pipeline (1A Void -> 1B Space -> 1C Planet -> 1D Core -> 2 Glow)
    // -------------------------------------------------------------------------

    private static List<AscensionGeometry.RiftColumnQuad> resolveActiveColumns(
        DimensionalRiftSpec spec,
        VisibleRift vr
    ) {
        if (!vr.riftOpen) {
            return List.of();
        }
        return spec.buildActiveRiftSurfaceColumns(
            vr.phase,
            vr.elapsedTicks,
            vr.payload.closeStartLengthFrac(),
            vr.payload.closeStartOpenFrac()
        );
    }

    private static double computeOpenFracFromColumns(List<AscensionGeometry.RiftColumnQuad> cols) {
        if (cols == null || cols.isEmpty()) {
            return 0.0;
        }
        double maxHalf = 0.0;
        for (AscensionGeometry.RiftColumnQuad q : cols) {
            double half = 0.5 * (q.zMax() - q.zMin());
            if (half > maxHalf) {
                maxHalf = half;
            }
        }
        return Mth.clamp(maxHalf / RIFT_MAX_HALF_WIDTH, 0.0, 1.0);
    }

    private static double computePlanetScale(
        int routeIndex,
        boolean riftOpen,
        List<AscensionGeometry.RiftColumnQuad> cols
    ) {
        if (!riftOpen || routeIndex < 2 || routeIndex > 6 || cols == null || cols.isEmpty()) {
            return 0.0;
        }
        double openFrac = computeOpenFracFromColumns(cols);
        if (openFrac <= 0.08) {
            return 0.0;
        }
        double s = Mth.clamp((openFrac - 0.08) / 0.92, 0.0, 1.0);
        return s * s * (3.0 - 2.0 * s);
    }

    private static double computeCameraPlaneSignedDist(Vec3 camLocalPos) {
        return camLocalPos.x * RIFT_PLANE_NX
            + (camLocalPos.y - AscensionGeometry.RIFT_PLANE_INTERCEPT_Y) * RIFT_PLANE_NY
            + camLocalPos.z * RIFT_PLANE_NZ;
    }

    /**
     * 0.19.7 P2: Smooth double-sided grazing alpha fade in {@code [0.45, 2.25]} blocks from the rift plane.
     * Returns {@code 0} when {@code |hCam| < 0.45}, {@code 255} when {@code |hCam| >= 2.25}, and
     * smoothstep-interpolated alpha in between to eliminate hard plane-crossing pops.
     */
    public static int computePlanetGrazingAlpha(double hCam) {
        double absH = Math.abs(hCam);
        if (absH < PLANET_CAM_PLANE_EPS) {
            return 0;
        }
        if (absH >= PLANET_GRAZING_FADE_END) {
            return 255;
        }
        double s = (absH - PLANET_CAM_PLANE_EPS) / (PLANET_GRAZING_FADE_END - PLANET_CAM_PLANE_EPS);
        double smooth = s * s * (3.0 - 2.0 * s);
        return Mth.clamp((int) Math.round(255.0 * smooth), 0, 255);
    }

    private static int[] renderAllPasses(
        PoseStack poseStack,
        MultiBufferSource.BufferSource bufferSource,
        DimensionalRiftSpec spec,
        List<VisibleRift> rifts
    ) {
        List<List<AscensionGeometry.RiftColumnQuad>> colsPerRift = new ArrayList<>(rifts.size());
        for (VisibleRift vr : rifts) {
            colsPerRift.add(resolveActiveColumns(spec, vr));
        }

        // Pass 1A: Vanilla End Portal void base across all open rifts
        int voidVerts = 0;
        VertexConsumer voidVc = null;
        for (int i = 0; i < rifts.size(); i++) {
            VisibleRift vr = rifts.get(i);
            List<AscensionGeometry.RiftColumnQuad> cols = colsPerRift.get(i);
            if (!vr.riftOpen || cols.isEmpty() || spec.segmentsForLod(vr.lodLevel) <= 0) {
                continue;
            }
            if (voidVc == null) {
                voidVc = bufferSource.getBuffer(RIFT_VOID_PORTAL_TYPE);
            }
            voidVerts += emitVoidPortalPassForRift(poseStack, voidVc, spec, vr, cols);
        }
        if (voidVerts > 0) {
            bufferSource.endBatch(RIFT_VOID_PORTAL_TYPE);
        }

        // Pass 1B: 7 dimension-specific seamless space parallax overlays (strictly batched per routeIndex)
        int overlayVertsTotal = 0;
        for (int rIdx = 0; rIdx < RIFT_SPACE_OVERLAY_TYPES.length; rIdx++) {
            int routeVerts = 0;
            VertexConsumer overlayVc = null;
            for (int i = 0; i < rifts.size(); i++) {
                VisibleRift vr = rifts.get(i);
                if (Math.floorMod(vr.route.index(), RIFT_SPACE_OVERLAY_TYPES.length) != rIdx) {
                    continue;
                }
                List<AscensionGeometry.RiftColumnQuad> cols = colsPerRift.get(i);
                if (!vr.riftOpen || cols.isEmpty() || spec.segmentsForLod(vr.lodLevel) <= 0) {
                    continue;
                }
                if (overlayVc == null) {
                    overlayVc = bufferSource.getBuffer(RIFT_SPACE_OVERLAY_TYPES[rIdx]);
                }
                routeVerts += emitSpaceOverlayPassForRift(poseStack, overlayVc, spec, vr, cols);
            }
            if (routeVerts > 0) {
                bufferSource.endBatch(RIFT_SPACE_OVERLAY_TYPES[rIdx]);
                overlayVertsTotal += routeVerts;
            }
        }

        // Pass 1C: 5 deep-space portal-projected 3D pixel-art block planets (routeIndex 2..6, strictly clipped to 72 cols)
        int planetVertsTotal = 0;
        for (int pIdx = 0; pIdx < RIFT_PLANET_TYPES.length; pIdx++) {
            int targetRouteIdx = pIdx + 2;
            int routePlanetVerts = 0;
            VertexConsumer planetVc = null;
            for (int i = 0; i < rifts.size(); i++) {
                VisibleRift vr = rifts.get(i);
                int rIdx = Math.floorMod(vr.route.index(), RIFT_SPACE_OVERLAY_TYPES.length);
                if (rIdx != targetRouteIdx || spec.segmentsForLod(vr.lodLevel) <= 0) {
                    continue;
                }
                List<AscensionGeometry.RiftColumnQuad> cols = colsPerRift.get(i);
                if (computePlanetScale(rIdx, vr.riftOpen, cols) <= 1e-4
                    || computePlanetGrazingAlpha(computeCameraPlaneSignedDist(vr.camLocalPos)) <= 0) {
                    continue;
                }
                if (planetVc == null) {
                    planetVc = bufferSource.getBuffer(RIFT_PLANET_TYPES[pIdx]);
                }
                routePlanetVerts += emitPlanetPassForRift(poseStack, planetVc, spec, vr, cols);
            }
            if (planetVc != null) {
                bufferSource.endBatch(RIFT_PLANET_TYPES[pIdx]);
                planetVertsTotal += routePlanetVerts;
            }
        }

        // Pass 1D: Translucent core pass (planet atmosphere halo, floating eye core, star specks, peeling shards)
        int coreVerts = 0;
        VertexConsumer coreVc = null;
        for (int i = 0; i < rifts.size(); i++) {
            VisibleRift vr = rifts.get(i);
            if (coreVc == null) {
                coreVc = bufferSource.getBuffer(RIFT_CORE_TYPE);
            }
            coreVerts += emitCorePassForRift(poseStack, coreVc, spec, vr, colsPerRift.get(i));
        }
        if (coreVerts > 0) {
            bufferSource.endBatch(RIFT_CORE_TYPE);
        }

        // Pass 2: Additive luminous glow pass
        int glowVerts = 0;
        VertexConsumer glowVc = null;
        for (VisibleRift vr : rifts) {
            if (glowVc == null) {
                glowVc = bufferSource.getBuffer(RIFT_GLOW_TYPE);
            }
            glowVerts += emitGlowPassForRift(poseStack, glowVc, spec, vr);
        }
        if (glowVerts > 0) {
            bufferSource.endBatch(RIFT_GLOW_TYPE);
        }

        return new int[] {voidVerts + overlayVertsTotal + planetVertsTotal + coreVerts, glowVerts};
    }

    // -------------------------------------------------------------------------
    // Pass 1A: Vanilla End Portal Void Base (72 Stepped Columns, Pure POSITION)
    // -------------------------------------------------------------------------

    private static int emitVoidPortalPassForRift(
        PoseStack poseStack,
        VertexConsumer vc,
        DimensionalRiftSpec spec,
        VisibleRift vr,
        List<AscensionGeometry.RiftColumnQuad> cols
    ) {
        if (!vr.riftOpen || cols == null || cols.isEmpty() || spec.segmentsForLod(vr.lodLevel) <= 0) {
            return 0;
        }
        int verts = 0;
        BlockPos origin = vr.payload.originPos();

        poseStack.pushPose();
        try {
            poseStack.translate(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(DimensionalRiftSpec.facingYawDegrees(vr.facing)));
            Matrix4f mat = poseStack.last().pose();

            for (int ci = 0; ci < cols.size(); ci++) {
                AscensionGeometry.RiftColumnQuad q = cols.get(ci);
                if (vr.lodLevel <= 1) {
                    vc.addVertex(mat, (float) q.x0(), (float) q.y00(), (float) q.zMin());
                    vc.addVertex(mat, (float) q.x1(), (float) q.y10(), (float) q.zMin());
                    vc.addVertex(mat, (float) q.x1(), (float) q.y11(), (float) q.zMax());
                    vc.addVertex(mat, (float) q.x0(), (float) q.y01(), (float) q.zMax());
                    verts += 4;
                } else if ((ci & 1) == 0) {
                    AscensionGeometry.RiftColumnQuad qNext = (ci + 1 < cols.size()) ? cols.get(ci + 1) : q;
                    double zMinM = Math.min(q.zMin(), qNext.zMin());
                    double zMaxM = Math.max(q.zMax(), qNext.zMax());
                    vc.addVertex(mat, (float) q.x0(), (float) AscensionGeometry.riftPlaneY(q.x0(), zMinM), (float) zMinM);
                    vc.addVertex(mat, (float) qNext.x1(), (float) AscensionGeometry.riftPlaneY(qNext.x1(), zMinM), (float) zMinM);
                    vc.addVertex(mat, (float) qNext.x1(), (float) AscensionGeometry.riftPlaneY(qNext.x1(), zMaxM), (float) zMaxM);
                    vc.addVertex(mat, (float) q.x0(), (float) AscensionGeometry.riftPlaneY(q.x0(), zMaxM), (float) zMaxM);
                    verts += 4;
                }
            }
        } finally {
            poseStack.popPose();
        }
        return verts;
    }

    // -------------------------------------------------------------------------
    // Continuous Phase-Independent Animation Math (0.19.5 Double-Precision Wrap)
    // -------------------------------------------------------------------------

    public static float computePlanetSpinRadians(double animTimeSec) {
        double tau = Math.PI * 2.0;
        double w = (animTimeSec * 0.35) % tau;
        if (w < 0.0) {
            w += tau;
        }
        return (float) w;
    }

    public static double computePlanetBobOffsetY(double animTimeSec) {
        double tau = Math.PI * 2.0;
        double w = (animTimeSec * 1.15) % tau;
        if (w < 0.0) {
            w += tau;
        }
        return Math.sin(w) * 0.18;
    }

    public static double wrapUnitDrift(double animTimeSec, double speed) {
        double w = (animTimeSec * speed) % 1.0;
        return w < 0.0 ? w + 1.0 : w;
    }

    // -------------------------------------------------------------------------
    // Pass 1B: Seamless Dimension Space Parallax Overlay (Continuous UV, Zero Seams)
    // -------------------------------------------------------------------------

    private static int emitSpaceOverlayPassForRift(
        PoseStack poseStack,
        VertexConsumer vc,
        DimensionalRiftSpec spec,
        VisibleRift vr,
        List<AscensionGeometry.RiftColumnQuad> cols
    ) {
        if (!vr.riftOpen || cols == null || cols.isEmpty() || spec.segmentsForLod(vr.lodLevel) <= 0) {
            return 0;
        }
        int routeIdx = Math.floorMod(vr.route.index(), RIFT_SPACE_OVERLAY_TYPES.length);
        double animT = vr.animTimeSec;

        double dx = vr.camLocalPos.x;
        double dy = vr.camLocalPos.y - AscensionGeometry.RIFT_PLANE_INTERCEPT_Y;
        double dz = vr.camLocalPos.z;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double vx = len > 1e-4 ? (dx / len) : 0.0;
        double vz = len > 1e-4 ? (dz / len) : 0.0;

        int verts = 0;
        BlockPos origin = vr.payload.originPos();

        poseStack.pushPose();
        try {
            poseStack.translate(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(DimensionalRiftSpec.facingYawDegrees(vr.facing)));
            Matrix4f mat = poseStack.last().pose();

            boolean isNetherOrEnd = (routeIdx == 0 || routeIdx == 1);
            if (isNetherOrEnd) {
                double shallowU = wrapUnitDrift(animT, 0.016);
                double shallowV = wrapUnitDrift(animT, 0.010);
                if (vr.lodLevel == 0) {
                    // Deep parallax layer first, then shallow parallax layer
                    double deepU = wrapUnitDrift(animT, -0.011);
                    double deepV = wrapUnitDrift(animT, -0.007);
                    verts += emitSpaceParallaxLayer(
                        vc, mat, cols, false,
                        vx * 0.38, vz * 0.38, deepU, deepV, -0.02, 155
                    );
                    verts += emitSpaceParallaxLayer(
                        vc, mat, cols, false,
                        vx * 0.16, vz * 0.16, shallowU, shallowV, 0.0, 185
                    );
                } else {
                    verts += emitSpaceParallaxLayer(
                        vc, mat, cols, vr.lodLevel >= 2,
                        vx * 0.16, vz * 0.16, shallowU, shallowV, 0.0, 185
                    );
                }
            } else {
                double nebU = wrapUnitDrift(animT, 0.010);
                double nebV = wrapUnitDrift(animT, 0.006);
                verts += emitSpaceParallaxLayer(
                    vc, mat, cols, vr.lodLevel >= 2,
                    vx * 0.24, vz * 0.24, nebU, nebV, 0.0, 145
                );
            }
        } finally {
            poseStack.popPose();
        }
        return verts;
    }

    private static int emitSpaceParallaxLayer(
        VertexConsumer vc,
        Matrix4f mat,
        List<AscensionGeometry.RiftColumnQuad> cols,
        boolean mergePairs,
        double parallaxU,
        double parallaxV,
        double driftU,
        double driftV,
        double yOff,
        int alpha
    ) {
        int verts = 0;
        int a = Mth.clamp(alpha, 0, 255);
        for (int ci = 0; ci < cols.size(); ci++) {
            AscensionGeometry.RiftColumnQuad q = cols.get(ci);
            if (!mergePairs) {
                emitSpaceOverlayVertex(vc, mat, q.x0(), q.y00() + yOff, q.zMin(), parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, q.x1(), q.y10() + yOff, q.zMin(), parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, q.x1(), q.y11() + yOff, q.zMax(), parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, q.x0(), q.y01() + yOff, q.zMax(), parallaxU, parallaxV, driftU, driftV, a);
                verts += 4;
            } else if ((ci & 1) == 0) {
                AscensionGeometry.RiftColumnQuad qNext = (ci + 1 < cols.size()) ? cols.get(ci + 1) : q;
                double zMinM = Math.min(q.zMin(), qNext.zMin());
                double zMaxM = Math.max(q.zMax(), qNext.zMax());
                emitSpaceOverlayVertex(vc, mat, q.x0(), AscensionGeometry.riftPlaneY(q.x0(), zMinM) + yOff, zMinM, parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, qNext.x1(), AscensionGeometry.riftPlaneY(qNext.x1(), zMinM) + yOff, zMinM, parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, qNext.x1(), AscensionGeometry.riftPlaneY(qNext.x1(), zMaxM) + yOff, zMaxM, parallaxU, parallaxV, driftU, driftV, a);
                emitSpaceOverlayVertex(vc, mat, q.x0(), AscensionGeometry.riftPlaneY(q.x0(), zMaxM) + yOff, zMaxM, parallaxU, parallaxV, driftU, driftV, a);
                verts += 4;
            }
        }
        return verts;
    }

    private static void emitSpaceOverlayVertex(
        VertexConsumer vc,
        Matrix4f mat,
        double x,
        double y,
        double z,
        double parallaxU,
        double parallaxV,
        double driftU,
        double driftV,
        int alpha
    ) {
        float u = (float) (x / 12.0 + parallaxU + driftU);
        float v = (float) (z / 12.0 + parallaxV + driftV);
        vc.addVertex(mat, (float) x, (float) y, (float) z)
            .setColor(255, 255, 255, alpha)
            .setUv(u, v)
            .setLight(LightTexture.FULL_BRIGHT);
    }

    // -------------------------------------------------------------------------
    // Pass 1C: Deep-Space Portal-Window Projected 3D Block Planets + 72-Col Sutherland-Hodgman Clip
    // -------------------------------------------------------------------------

    private record PlanetClipVert(double x, double z, double uw, double vw, double w) {}

    /** Unit-cube face definitions matching the 64x48 pixel-art planet net (6 outward-facing quads). */
    private static final double[][][] PLANET_UNIT_FACE_CORNERS = {
        {{-1,  1, -1}, {-1,  1,  1}, { 1,  1,  1}, { 1,  1, -1}}, // Top (+Y)
        {{-1, -1,  1}, {-1, -1, -1}, { 1, -1, -1}, { 1, -1,  1}}, // Bottom (-Y)
        {{ 1,  1, -1}, { 1, -1, -1}, {-1, -1, -1}, {-1,  1, -1}}, // North (-Z)
        {{ 1,  1,  1}, { 1, -1,  1}, { 1, -1, -1}, { 1,  1, -1}}, // East (+X)
        {{-1,  1,  1}, {-1, -1,  1}, { 1, -1,  1}, { 1,  1,  1}}, // South (+Z)
        {{-1,  1, -1}, {-1, -1, -1}, {-1, -1,  1}, {-1,  1,  1}}  // West (-X)
    };
    private static final double[][] PLANET_UNIT_FACE_NORMALS = {
        { 0,  1,  0},
        { 0, -1,  0},
        { 0,  0, -1},
        { 1,  0,  0},
        { 0,  0,  1},
        {-1,  0,  0}
    };
    private static final double[][] PLANET_FACE_UV_BOUNDS = {
        {16.0 / 64.0,  0.0 / 48.0, 32.0 / 64.0, 16.0 / 48.0}, // Top
        {32.0 / 64.0,  0.0 / 48.0, 48.0 / 64.0, 16.0 / 48.0}, // Bottom
        { 0.0 / 64.0, 16.0 / 48.0, 16.0 / 64.0, 32.0 / 48.0}, // North
        {16.0 / 64.0, 16.0 / 48.0, 32.0 / 64.0, 32.0 / 48.0}, // East
        {32.0 / 64.0, 16.0 / 48.0, 48.0 / 64.0, 32.0 / 48.0}, // South
        {48.0 / 64.0, 16.0 / 48.0, 64.0 / 64.0, 32.0 / 48.0}  // West
    };
    private static final float[] PLANET_FACE_SHADES = {
        1.00f, 0.68f, 0.80f, 0.88f, 0.90f, 0.76f
    };

    private static int emitPlanetPassForRift(
        PoseStack poseStack,
        VertexConsumer vc,
        DimensionalRiftSpec spec,
        VisibleRift vr,
        List<AscensionGeometry.RiftColumnQuad> cols
    ) {
        if (spec.segmentsForLod(vr.lodLevel) <= 0) {
            return 0;
        }
        int routeIdx = Math.floorMod(vr.route.index(), RIFT_SPACE_OVERLAY_TYPES.length);
        double planetScale = computePlanetScale(routeIdx, vr.riftOpen, cols);
        if (planetScale <= 1e-4) {
            return 0;
        }
        Vec3 cam = vr.camLocalPos;
        double hCam = computeCameraPlaneSignedDist(cam);
        int planetAlpha = computePlanetGrazingAlpha(hCam);
        if (planetAlpha <= 0) {
            return 0;
        }

        int pIdx = routeIdx - 2;
        double farSide = hCam >= 0.0 ? -1.0 : 1.0;
        double cx = farSide * PLANET_PORTAL_DEPTH * RIFT_PLANE_NX;
        double cy = AscensionGeometry.RIFT_PLANE_INTERCEPT_Y
            + farSide * PLANET_PORTAL_DEPTH * RIFT_PLANE_NY
            + computePlanetBobOffsetY(vr.animTimeSec);
        double cz = farSide * PLANET_PORTAL_DEPTH * RIFT_PLANE_NZ;
        double halfR = PLANET_PORTAL_HALF_RADIUS * planetScale;

        double spin = computePlanetSpinRadians(vr.animTimeSec);
        double cosY = Math.cos(spin);
        double sinY = Math.sin(spin);
        double tiltRad = Math.toRadians(PLANET_TILT_DEG[pIdx]);
        double cosZ = Math.cos(tiltRad);
        double sinZ = Math.sin(tiltRad);

        int verts = 0;
        BlockPos origin = vr.payload.originPos();

        poseStack.pushPose();
        try {
            poseStack.translate(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(DimensionalRiftSpec.facingYawDegrees(vr.facing)));
            Matrix4f mat = poseStack.last().pose();

            List<PlanetClipVert> projQuad = new ArrayList<>(4);
            List<PlanetClipVert> bufA = new ArrayList<>(8);
            List<PlanetClipVert> bufB = new ArrayList<>(8);

            for (int f = 0; f < 6; f++) {
                // Rotate outward face normal: R_z(tilt) * R_y(spin) * n
                double[] fn = PLANET_UNIT_FACE_NORMALS[f];
                double fnx1 = fn[0] * cosY + fn[2] * sinY;
                double fny1 = fn[1];
                double fnz1 = -fn[0] * sinY + fn[2] * cosY;
                double fnx = fnx1 * cosZ - fny1 * sinZ;
                double fny = fnx1 * sinZ + fny1 * cosZ;
                double fnz = fnz1;

                double fcx = cx + fnx * halfR;
                double fcy = cy + fny * halfR;
                double fcz = cz + fnz * halfR;

                // Convex cube backface culling: keep only the 1-3 faces oriented toward camLocal
                double facingDot = (fcx - cam.x) * fnx + (fcy - cam.y) * fny + (fcz - cam.z) * fnz;
                if (facingDot >= -1e-6) {
                    continue;
                }

                double[] uv = PLANET_FACE_UV_BOUNDS[f];
                double[][] corners = PLANET_UNIT_FACE_CORNERS[f];
                double[] cu = {uv[0], uv[0], uv[2], uv[2]};
                double[] cv = {uv[1], uv[3], uv[3], uv[1]};

                projQuad.clear();
                double minX = Double.POSITIVE_INFINITY;
                double maxX = Double.NEGATIVE_INFINITY;
                double minZ = Double.POSITIVE_INFINITY;
                double maxZ = Double.NEGATIVE_INFINITY;
                boolean validFace = true;

                for (int vi = 0; vi < 4; vi++) {
                    double lx = corners[vi][0] * halfR;
                    double ly = corners[vi][1] * halfR;
                    double lz = corners[vi][2] * halfR;

                    double rx1 = lx * cosY + lz * sinY;
                    double ry1 = ly;
                    double rz1 = -lx * sinY + lz * cosY;
                    double vx = cx + (rx1 * cosZ - ry1 * sinZ);
                    double vy = cy + (rx1 * sinZ + ry1 * cosZ);
                    double vz = cz + rz1;

                    double dx = vx - cam.x;
                    double dy = vy - cam.y;
                    double dz = vz - cam.z;
                    double di = dx * RIFT_PLANE_NX + dy * RIFT_PLANE_NY + dz * RIFT_PLANE_NZ;
                    if (di * hCam >= -1e-6) {
                        validFace = false;
                        break;
                    }
                    double ti = -hCam / di;
                    double px = cam.x + ti * dx;
                    double pz = cam.z + ti * dz;
                    double wi = 1.0 / Math.abs(di);

                    projQuad.add(new PlanetClipVert(px, pz, cu[vi] * wi, cv[vi] * wi, wi));
                    if (px < minX) minX = px;
                    if (px > maxX) maxX = px;
                    if (pz < minZ) minZ = pz;
                    if (pz > maxZ) maxZ = pz;
                }
                if (!validFace) {
                    continue;
                }

                int shadeByte = Mth.clamp(Math.round(255.0f * PLANET_FACE_SHADES[f]), 0, 255);
                for (int ci = 0; ci < cols.size(); ci++) {
                    AscensionGeometry.RiftColumnQuad col = cols.get(ci);
                    double xMin = col.x0();
                    double xMax = col.x1();
                    double zMin = col.zMin();
                    double zMax = col.zMax();
                    if (xMax <= minX || xMin >= maxX || zMax <= minZ || zMin >= maxZ) {
                        continue;
                    }

                    // 4-edge Sutherland-Hodgman 2D clipping with perspective-correct (uw, vw, w) interpolation
                    clipPolygonHalfPlane(projQuad, bufA, 0, xMin);
                    if (bufA.size() < 3) continue;
                    clipPolygonHalfPlane(bufA, bufB, 1, xMax);
                    if (bufB.size() < 3) continue;
                    clipPolygonHalfPlane(bufB, bufA, 2, zMin);
                    if (bufA.size() < 3) continue;
                    clipPolygonHalfPlane(bufA, bufB, 3, zMax);
                    if (bufB.size() < 3) continue;

                    PlanetClipVert v0 = bufB.get(0);
                    for (int k = 1; k <= bufB.size() - 2; k++) {
                        PlanetClipVert vk = bufB.get(k);
                        PlanetClipVert vk1 = bufB.get(k + 1);
                        emitClippedPlanetVertex(vc, mat, v0, xMin, xMax, zMin, zMax, shadeByte, planetAlpha);
                        emitClippedPlanetVertex(vc, mat, vk, xMin, xMax, zMin, zMax, shadeByte, planetAlpha);
                        emitClippedPlanetVertex(vc, mat, vk1, xMin, xMax, zMin, zMax, shadeByte, planetAlpha);
                        emitClippedPlanetVertex(vc, mat, vk1, xMin, xMax, zMin, zMax, shadeByte, planetAlpha);
                        verts += 4;
                    }
                }
            }
        } finally {
            poseStack.popPose();
        }
        return verts;
    }

    /**
     * Clips convex 2D polygon {@code in} against one axis-aligned half-plane into {@code out}:
     * {@code edgeType 0: x >= bound}, {@code 1: x <= bound}, {@code 2: z >= bound}, {@code 3: z <= bound}.
     */
    private static void clipPolygonHalfPlane(
        List<PlanetClipVert> in,
        List<PlanetClipVert> out,
        int edgeType,
        double bound
    ) {
        out.clear();
        int n = in.size();
        if (n < 3) return;
        PlanetClipVert prev = in.get(n - 1);
        double prevDist = clipSignedDist(prev, edgeType, bound);
        boolean prevIn = prevDist >= 0.0;
        for (int i = 0; i < n; i++) {
            PlanetClipVert curr = in.get(i);
            double currDist = clipSignedDist(curr, edgeType, bound);
            boolean currIn = currDist >= 0.0;
            if (currIn) {
                if (!prevIn) {
                    out.add(intersectClipVert(prev, curr, prevDist, currDist));
                }
                out.add(curr);
            } else if (prevIn) {
                out.add(intersectClipVert(prev, curr, prevDist, currDist));
            }
            prev = curr;
            prevDist = currDist;
            prevIn = currIn;
        }
    }

    private static double clipSignedDist(PlanetClipVert v, int edgeType, double bound) {
        return switch (edgeType) {
            case 0 -> v.x() - bound;
            case 1 -> bound - v.x();
            case 2 -> v.z() - bound;
            default -> bound - v.z();
        };
    }

    private static PlanetClipVert intersectClipVert(
        PlanetClipVert a,
        PlanetClipVert b,
        double da,
        double db
    ) {
        double denom = da - db;
        double t = Math.abs(denom) < 1e-12 ? 0.0 : Mth.clamp(da / denom, 0.0, 1.0);
        return new PlanetClipVert(
            a.x() + t * (b.x() - a.x()),
            a.z() + t * (b.z() - a.z()),
            a.uw() + t * (b.uw() - a.uw()),
            a.vw() + t * (b.vw() - a.vw()),
            a.w() + t * (b.w() - a.w())
        );
    }

    private static void emitClippedPlanetVertex(
        VertexConsumer vc,
        Matrix4f mat,
        PlanetClipVert v,
        double xMin,
        double xMax,
        double zMin,
        double zMax,
        int shadeByte,
        int planetAlpha
    ) {
        double xOut = Mth.clamp(v.x(), xMin, xMax);
        double zOut = Mth.clamp(v.z(), zMin, zMax);
        double yOut = AscensionGeometry.riftPlaneY(xOut, zOut);
        double invW = v.w() > 1e-12 ? (1.0 / v.w()) : 0.0;
        float u = (float) (v.uw() * invW);
        float vt = (float) (v.vw() * invW);
        vc.addVertex(mat, (float) xOut, (float) yOut, (float) zOut)
            .setColor(shadeByte, shadeByte, shadeByte, planetAlpha)
            .setUv(u, vt)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(0.0f, 1.0f, 0.0f);
    }

    // -------------------------------------------------------------------------
    // Pass 1D: Translucent Star Specks, Eye Core & Peeling Shards
    // -------------------------------------------------------------------------

    private static int emitCorePassForRift(
        PoseStack poseStack,
        VertexConsumer vc,
        DimensionalRiftSpec spec,
        VisibleRift vr,
        List<AscensionGeometry.RiftColumnQuad> cols
    ) {
        int verts = 0;
        BlockPos origin = vr.payload.originPos();

        poseStack.pushPose();
        try {
            poseStack.translate(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(DimensionalRiftSpec.facingYawDegrees(vr.facing)));
            Matrix4f mat = poseStack.last().pose();

            int segs = spec.segmentsForLod(vr.lodLevel);
            if (segs <= 0) {
                return 0;
            }

            double t = vr.timeSec;
            double ticks = vr.elapsedTicks;
            double f = vr.phaseScale;
            double eyeScale = vr.riftOpen ? Math.max(0.55, Math.min(1.0, f)) : Math.max(0.55, 0.55 + 0.45 * vr.payload.chargeRatio());
            long seed = vr.payload.seed();
            int primaryRgb = vr.route.primaryColor();
            int edgeRgb = vr.route.edgeColor();

            // 1. Coherent star-sea specks inside active stepped columns (LOD0: 36, LOD1: 14, LOD2: 0)
            if (!cols.isEmpty() && !vr.minimalParticles && vr.lodLevel <= 1) {
                int starCount = vr.lodLevel == 0 ? 36 : 14;
                for (int si = 0; si < starCount; si++) {
                    AscensionGeometry.RiftColumnQuad col = cols.get(Math.floorMod(si * 7 + (int) (seed & 31L), cols.size()));
                    double u = DimensionalRiftSpec.deterministicNoise(seed ^ 0x51A9L, si);
                    double v = DimensionalRiftSpec.deterministicNoise(seed ^ 0x91B3L, si);
                    double sx = col.x0() + (col.x1() - col.x0()) * u;
                    double sz = col.zMin() + (col.zMax() - col.zMin()) * (0.15 + 0.70 * v);
                    double sy = AscensionGeometry.riftPlaneY(sx, sz) + 0.03;
                    float twinkle = (float) (0.55 + 0.45 * Math.sin(t * (2.6 + 1.4 * u) + si * 1.9));
                    int starRgb = (si % 3 == 0) ? edgeRgb : mixRgb(primaryRgb, 0xFFFFFF, 0.55f);
                    verts += emitSparkQuadPair(vc, mat, (float) sx, (float) sy, (float) sz, 0.085f * twinkle, starRgb, Mth.clamp((int) (185 * twinkle), 45, 220));
                }
            }

            // 3. Floating Eye of Dimension core body — ONLY while hasEye && !eyeMissing && routeIndex >= 0
            if (vr.showEye) {
                Vec3 eyeCenter = computeEyeCenter(spec, vr.phase, ticks, t);
                float eyeRadius = (float) (0.46 * (0.45 + 0.55 * eyeScale));
                float eyeSpinRad = (float) (t * eyeSpinSpeed(vr.phase));
                poseStack.pushPose();
                try {
                    poseStack.translate(eyeCenter.x, eyeCenter.y, eyeCenter.z);
                    poseStack.mulPose(Axis.YP.rotation(eyeSpinRad));
                    poseStack.mulPose(Axis.XP.rotation((float) (Math.sin(t * 1.4) * 0.14)));
                    Matrix4f eyeMat = poseStack.last().pose();
                    verts += emitOctahedron(
                        vc, eyeMat,
                        0.0f, 0.0f, 0.0f,
                        eyeRadius,
                        mixRgb(DARK_CORE_RGB, primaryRgb, 0.35f),
                        225
                    );
                } finally {
                    poseStack.popPose();
                }
            }

            // 4. Peeling & dissipating square fracture fragments (non-MINIMAL particles; accelerated when instabilityLevel >= 2)
            if (!cols.isEmpty() && !vr.minimalParticles) {
                int baseFrags = spec.fragmentsForLod(vr.lodLevel);
                int extraFrags = (vr.payload.instabilityLevel() >= AscensionNetwork.INSTABILITY_CRITICAL && vr.lodLevel <= 1)
                    ? (vr.lodLevel == 0 ? 8 : 4)
                    : 0;
                int fragCount = baseFrags + extraFrags;
                double peelSpeed = vr.payload.instabilityLevel() >= AscensionNetwork.INSTABILITY_CRITICAL ? 0.82 : 0.36;
                double jitterAmp = vr.payload.instabilityLevel() >= AscensionNetwork.INSTABILITY_CRITICAL ? 0.24
                    : (vr.payload.instabilityLevel() == AscensionNetwork.INSTABILITY_WARNING ? 0.10 : 0.0);

                for (int i = 0; i < fragCount; i++) {
                    AscensionGeometry.RiftColumnQuad col = cols.get(Math.floorMod(i * 5 + 3, cols.size()));
                    double n0 = DimensionalRiftSpec.deterministicNoise(seed ^ 0x1357L, i);
                    double n1 = DimensionalRiftSpec.deterministicNoise(seed ^ 0x2468L, i);
                    double life = frac(t * (peelSpeed + 0.22 * n0) + n1);
                    double side = (i & 1) == 0 ? 1.0 : -1.0;
                    double baseX = 0.5 * (col.x0() + col.x1());
                    double baseZ = side > 0.0 ? col.zMax() : col.zMin();
                    double fx = baseX + (n0 - 0.5) * 0.4 + jitterAmp * Math.sin(t * 26.0 + i * 3.1);
                    double fz = baseZ + side * (0.25 + life * 2.1) + jitterAmp * Math.cos(t * 23.0 + i * 2.7);
                    double fy = AscensionGeometry.riftPlaneY(fx, fz) + (n1 - 0.5) * 0.9 + life * 0.85;
                    float sz = (float) ((0.18 + 0.14 * n0) * (1.0 - 0.65 * life));
                    int fragAlpha = Mth.clamp((int) (215.0 * (1.0 - life)), 24, 220);
                    verts += emitBox(
                        vc, mat,
                        (float) fx, (float) fy, (float) fz,
                        sz, sz * 0.72f, sz * 0.85f,
                        DARK_SHARD_RGB,
                        fragAlpha
                    );
                }

                int debrisCount = vr.lodLevel <= 1 ? spec.ambientDebris() : 0;
                double spin = spec.spinRadPerSec() * t;
                for (int i = 0; i < debrisCount; i++) {
                    double ang = (DimensionalRiftSpec.TAU * i) / Math.max(1, debrisCount) + spin * 0.65;
                    double rad = 6.5 + 4.0 * DimensionalRiftSpec.deterministicNoise(seed ^ 0x7777L, i);
                    double dx = Math.cos(ang) * rad;
                    double dz = Math.sin(ang) * rad;
                    double dy = 7.0 + 8.5 * DimensionalRiftSpec.deterministicNoise(seed ^ 0x8888L, i)
                        + 0.35 * Math.sin(t * 1.1 + i * 0.9);
                    verts += emitBox(
                        vc, mat,
                        (float) dx, (float) dy, (float) dz,
                        0.28f, 0.22f, 0.26f,
                        DARK_SHARD_RGB,
                        205
                    );
                }
            }
        } finally {
            poseStack.popPose();
        }
        return verts;
    }

    // -------------------------------------------------------------------------
    // Pass 2: 11.3 R7 Luminous Slit, Stepped Fracture Veins, Braided Beams + Pulses, Stitch & Eye Halo
    // -------------------------------------------------------------------------

    private static int emitGlowPassForRift(
        PoseStack poseStack,
        VertexConsumer vc,
        DimensionalRiftSpec spec,
        VisibleRift vr
    ) {
        int verts = 0;
        BlockPos origin = vr.payload.originPos();

        poseStack.pushPose();
        try {
            poseStack.translate(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(DimensionalRiftSpec.facingYawDegrees(vr.facing)));
            Matrix4f mat = poseStack.last().pose();

            int segs = spec.segmentsForLod(vr.lodLevel);
            if (segs <= 0) {
                return 0;
            }

            double t = vr.timeSec;
            double ticks = vr.elapsedTicks;
            double f = vr.phaseScale;
            double eyeScale = vr.riftOpen ? Math.max(0.55, Math.min(1.0, f)) : Math.max(0.55, 0.55 + 0.45 * vr.payload.chargeRatio());
            long seed = vr.payload.seed();
            int primaryRgb = vr.route.primaryColor();
            int edgeRgb = vr.route.edgeColor();
            byte instab = vr.payload.instabilityLevel();

            float supplyDim = (vr.phase == StationPhase.READY
                || vr.phase == StationPhase.OPENING
                || vr.phase == StationPhase.IGNITED_LOCKED)
                ? Mth.clamp(0.42f + 0.58f * (vr.payload.bufferSeconds() / 20.0f), 0.38f, 1.0f)
                : 1.0f;
            float igniteBoost = vr.phase == StationPhase.IGNITED_LOCKED ? 1.25f : 1.0f;
            if (vr.phase == StationPhase.OPENING && ticks >= 262.0 && ticks < 270.0) {
                igniteBoost = 1.65f; // Synchronized pre-snap surge pulse (262..269t)
            }

            // 1. Floating Eye rotating aura & route-exclusive 3D halo (extinguished when eyeMissing == true)
            Vec3 eyeCenter = computeEyeCenter(spec, vr.phase, ticks, t);
            if (vr.showEye) {
                float eyeHaloR = (float) (0.72 * (0.45 + 0.55 * eyeScale) * (0.92 + 0.08 * Math.sin(t * 4.0)));
                float eyeSpinRad = (float) (t * eyeSpinSpeed(vr.phase));
                poseStack.pushPose();
                try {
                    poseStack.translate(eyeCenter.x, eyeCenter.y, eyeCenter.z);
                    poseStack.pushPose();
                    try {
                        poseStack.mulPose(Axis.YP.rotation(eyeSpinRad));
                        poseStack.mulPose(Axis.XP.rotation((float) (Math.sin(t * 1.4) * 0.14)));
                        Matrix4f eyeGlowMat = poseStack.last().pose();
                        verts += emitOctahedron(
                            vc, eyeGlowMat,
                            0.0f, 0.0f, 0.0f,
                            eyeHaloR,
                            edgeRgb,
                            Mth.clamp((int) (155.0 * igniteBoost), 40, 220)
                        );
                    } finally {
                        poseStack.popPose();
                    }
                    verts += emitEyeHalo(poseStack, vc, vr.route, vr.phase, vr.lodLevel, t, eyeScale, igniteBoost);
                } finally {
                    poseStack.popPose();
                }
                verts += emitBeam(
                    vc, mat,
                    eyeCenter.add(0.0, -eyeHaloR * 0.9, 0.0),
                    eyeCenter.add(0.0, eyeHaloR * 0.9, 0.0),
                    0.14f,
                    primaryRgb,
                    185
                );
            }

            if (!vr.riftOpen) {
                return verts;
            }

            List<AscensionGeometry.RiftColumnQuad> cols = spec.buildActiveRiftSurfaceColumns(
                vr.phase, ticks, vr.payload.closeStartLengthFrac(), vr.payload.closeStartOpenFrac()
            );

            // Determine current visible slit half-length and closing/collapsing phase factors
            double visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH;
            double beamRetract = 1.0;
            double afterglowAlpha = 0.0;
            double stitchProgress = 0.0;
            if (vr.phase == StationPhase.OPENING) {
                visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH * spec.computeOpeningGrowthFraction(ticks);
            } else if (vr.phase == StationPhase.CLOSING) {
                AscensionGeometry.RiftCloseProgress cp = spec.computeClosingProgress(
                    ticks, vr.payload.closeStartLengthFrac(), vr.payload.closeStartOpenFrac(), false
                );
                double nt = ticks * (100.0 / Math.max(1.0, spec.closeTicks()));
                beamRetract = nt < 20.0 ? Math.max(0.0, 1.0 - nt / 20.0) : 0.0;
                stitchProgress = cp.stitchFrac();
                visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH * (cp.lengthFrac() > 1e-4 ? cp.lengthFrac() : 0.0);
                if (nt >= 80.0 && nt < 100.0) {
                    afterglowAlpha = Math.max(0.0, 1.0 - (nt - 80.0) / 20.0);
                    visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH * vr.payload.closeStartLengthFrac() * (0.25 + 0.75 * afterglowAlpha);
                }
            } else if (vr.phase == StationPhase.COLLAPSING) {
                AscensionGeometry.RiftCloseProgress cp = spec.computeClosingProgress(
                    ticks, vr.payload.closeStartLengthFrac(), vr.payload.closeStartOpenFrac(), true
                );
                beamRetract = 0.0;
                visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH * cp.lengthFrac();
                if (ticks >= AscensionConstants.COLLAPSE_DANGER_TICKS && ticks < spec.collapseTicks()) {
                    afterglowAlpha = Math.max(0.0, 1.0 - (ticks - AscensionConstants.COLLAPSE_DANGER_TICKS) / 4.0);
                    visibleHalfLen = AscensionGeometry.RIFT_HALF_LENGTH * vr.payload.closeStartLengthFrac() * 0.45;
                }
            }

            // 2. Pre-open slit trace (0..269t) OR post-stitch/collapse zero-width afterglow
            if (cols.isEmpty() && visibleHalfLen > 1e-3) {
                double slitGlow = vr.phase == StationPhase.OPENING
                    ? (ticks < 40.0 ? (0.45 + 0.55 * (ticks / 40.0)) : (ticks >= 230.0 ? 1.0 + 0.45 * ((ticks - 230.0) / 40.0) : 0.92))
                    : afterglowAlpha;
                if (slitGlow > 1e-3) {
                    int slitSegs = vr.lodLevel == 0 ? 16 : (vr.lodLevel == 1 ? 8 : 4);
                    float slitWidth = (float) ((0.16 + 0.14 * Math.min(1.5, slitGlow)) * igniteBoost);
                    int slitAlpha = Mth.clamp((int) (210.0 * Math.min(1.2, slitGlow) * supplyDim), 24, 245);
                    Vec3 leftTip = new Vec3(-visibleHalfLen, AscensionGeometry.riftPlaneY(-visibleHalfLen, 0.0), 0.0);
                    Vec3 rightTip = new Vec3(visibleHalfLen, AscensionGeometry.riftPlaneY(visibleHalfLen, 0.0), 0.0);
                    verts += emitArcStrand(vc, mat, leftTip, rightTip, slitSegs, slitWidth, 0.04, t * 4.5, edgeRgb, slitAlpha);
                    verts += emitBeam(vc, mat, leftTip, rightTip, slitWidth * 0.55f, primaryRgb, slitAlpha);

                    // Forked endpoint arcs during slit growth (40..229t) and charge (230..269t)
                    if (vr.phase == StationPhase.OPENING && ticks >= 40.0 && !vr.minimalParticles && vr.lodLevel <= 1) {
                        for (int side : new int[] {-1, 1}) {
                            double ex = side * visibleHalfLen;
                            Vec3 tip = new Vec3(ex, AscensionGeometry.riftPlaneY(ex, 0.0), 0.0);
                            for (int b = -1; b <= 1; b += 2) {
                                double bx = ex + side * (1.2 + 0.6 * Math.sin(t * 7.0 + b));
                                double bz = b * (0.9 + 0.45 * Math.cos(t * 8.0 + side));
                                Vec3 branchEnd = new Vec3(bx, AscensionGeometry.riftPlaneY(bx, bz), bz);
                                verts += emitArcStrand(vc, mat, tip, branchEnd, 3, 0.07f, 0.18, t * 9.0 + b, edgeRgb, Mth.clamp((int) (185 * slitGlow), 30, 235));
                            }
                        }
                    }
                }
            }

            // 3. Stepped fracture luminous rim & outward-branching crack veins strictly following active 72 columns
            if (!cols.isEmpty()) {
                int rimAlpha = Mth.clamp((int) (195.0 * supplyDim * igniteBoost), 42, 248);
                float rimW = vr.lodLevel == 0 ? 0.11f : (vr.lodLevel == 1 ? 0.10f : 0.09f);
                for (int ci = 0; ci < cols.size(); ci++) {
                    if (vr.lodLevel == 2 && (ci & 1) == 1) continue;
                    AscensionGeometry.RiftColumnQuad q = cols.get(ci);
                    Vec3 p00 = new Vec3(q.x0(), q.y00() + 0.04, q.zMin());
                    Vec3 p10 = new Vec3(q.x1(), q.y10() + 0.04, q.zMin());
                    Vec3 p11 = new Vec3(q.x1(), q.y11() + 0.04, q.zMax());
                    Vec3 p01 = new Vec3(q.x0(), q.y01() + 0.04, q.zMax());
                    verts += emitBeam(vc, mat, p00, p10, rimW, edgeRgb, rimAlpha);
                    verts += emitBeam(vc, mat, p01, p11, rimW, edgeRgb, rimAlpha);
                    // Right-angle step risers between adjacent columns
                    if (ci == 0 || ci == cols.size() - 1) {
                        verts += emitBeam(vc, mat, p00, p01, rimW * 0.9f, primaryRgb, rimAlpha);
                        verts += emitBeam(vc, mat, p10, p11, rimW * 0.9f, primaryRgb, rimAlpha);
                    }
                }

                // Outward-branching fine crack veins along fracture border (LOD0: every 4th col, LOD1: every 9th col, LOD2/MINIMAL: 0)
                if (!vr.minimalParticles && vr.lodLevel <= 1) {
                    int step = vr.lodLevel == 0 ? 4 : 9;
                    for (int ci = 1; ci < cols.size() - 1; ci += step) {
                        AscensionGeometry.RiftColumnQuad q = cols.get(ci);
                        double n0 = DimensionalRiftSpec.deterministicNoise(seed ^ 0xA1B2L, ci);
                        double side = ((ci / step) & 1) == 0 ? 1.0 : -1.0;
                        double sx = 0.5 * (q.x0() + q.x1());
                        double sz = side > 0.0 ? q.zMax() : q.zMin();
                        double veinLen = 1.05 + 1.35 * n0;
                        double ex = sx + (n0 - 0.5) * 1.4;
                        double ez = sz + side * veinLen;
                        Vec3 vStart = new Vec3(sx, AscensionGeometry.riftPlaneY(sx, sz) + 0.03, sz);
                        Vec3 vEnd = new Vec3(ex, AscensionGeometry.riftPlaneY(ex, ez) + 0.02, ez);
                        int veinAlpha = Mth.clamp((int) (145.0 * supplyDim), 24, 210);
                        verts += emitArcStrand(vc, mat, vStart, vEnd, vr.lodLevel == 0 ? 3 : 2, 0.055f, 0.18, t * 2.8 + ci, primaryRgb, veinAlpha);
                    }
                }

                // Cross-stitch needles advancing from both ends during CLOSING 20..80t
                if (vr.phase == StationPhase.CLOSING && stitchProgress > 1e-3 && stitchProgress < 0.999) {
                    AscensionGeometry.RiftColumnQuad firstCol = cols.get(0);
                    AscensionGeometry.RiftColumnQuad lastCol = cols.get(cols.size() - 1);
                    for (AscensionGeometry.RiftColumnQuad seamCol : new AscensionGeometry.RiftColumnQuad[] {firstCol, lastCol}) {
                        double mx = 0.5 * (seamCol.x0() + seamCol.x1());
                        Vec3 a = new Vec3(mx - 0.35, AscensionGeometry.riftPlaneY(mx - 0.35, seamCol.zMin()), seamCol.zMin());
                        Vec3 b = new Vec3(mx + 0.35, AscensionGeometry.riftPlaneY(mx + 0.35, seamCol.zMax()), seamCol.zMax());
                        Vec3 c = new Vec3(mx - 0.35, AscensionGeometry.riftPlaneY(mx - 0.35, seamCol.zMax()), seamCol.zMax());
                        Vec3 d = new Vec3(mx + 0.35, AscensionGeometry.riftPlaneY(mx + 0.35, seamCol.zMin()), seamCol.zMin());
                        verts += emitBeam(vc, mat, a, b, 0.12f, edgeRgb, 235);
                        verts += emitBeam(vc, mat, c, d, 0.12f, edgeRgb, 235);
                    }
                }
            }

            // 4. Socket eye -> inner tips energy feeds (only when eye present and beams active)
            if (vr.showEye && beamRetract > 1e-3) {
                List<double[]> innerTips = spec.innerTips();
                int innerBeamSegs = vr.lodLevel == 0 ? 6 : (vr.lodLevel == 1 ? 4 : 2);
                for (int i = 0; i < innerTips.size(); i++) {
                    double[] tip = innerTips.get(i);
                    Vec3 start = new Vec3(tip[0], tip[1] + 0.5, tip[2]);
                    verts += emitArcStrand(
                        vc, mat, start, eyeCenter, innerBeamSegs,
                        (float) (0.11 * igniteBoost * beamRetract), 0.14, t * 2.2 + i * 1.57,
                        edgeRgb, Mth.clamp((int) (165 * supplyDim * beamRetract * igniteBoost), 28, 235)
                    );
                }
            }

            // 5. Primary 4 beams + OUTER dual wing tethers (braided 3-strand core + forked rim claws + 24t square pulse cubes)
            if (beamRetract > 1e-3) {
                boolean isOuter = vr.stage == Stage.OUTER;
                List<double[]> primaryTips = isOuter ? spec.outerTips() : spec.innerTips();
                double[] anchorUs = isOuter ? spec.outerTetherU() : spec.innerTetherU();
                int arcSegs = vr.lodLevel == 0 ? 12 : (vr.lodLevel == 1 ? 8 : 4);
                int strandCount = vr.minimalParticles ? 1 : (vr.lodLevel == 0 ? 3 : (vr.lodLevel == 1 ? 2 : 1));
                double beamJitter = instab >= AscensionNetwork.INSTABILITY_CRITICAL ? 0.34
                    : (instab == AscensionNetwork.INSTABILITY_WARNING ? 0.16 : 0.0);

                for (int i = 0; i < primaryTips.size(); i++) {
                    if (vr.phase == StationPhase.OPENING && ticks < i * 8.0) {
                        continue; // Sequential pillar ignition during 0..39t
                    }
                    double[] tip = primaryTips.get(i);
                    Vec3 start = new Vec3(tip[0], tip[1] + 0.5, tip[2]);
                    double uVal = i < anchorUs.length ? anchorUs[i] : 0.0;
                    double targetX = uVal * visibleHalfLen;
                    double targetZ = resolveRimAnchorZ(cols, targetX, tip[2] >= 0.0);
                    Vec3 endFull = new Vec3(targetX, AscensionGeometry.riftPlaneY(targetX, targetZ), targetZ);
                    Vec3 end = start.add(endFull.subtract(start).scale(beamRetract));
                    verts += emitBraidedTetherBeam(
                        vc, mat, start, end, arcSegs, strandCount,
                        primaryRgb, edgeRgb, supplyDim * igniteBoost, beamJitter,
                        vr.phase, ticks, t, i, false, spec, vr.minimalParticles
                    );
                }

                if (isOuter && (vr.phase != StationPhase.OPENING || ticks >= 28.0)) {
                    List<double[]> wings = spec.wingTips();
                    for (int wi = 0; wi < wings.size(); wi++) {
                        double[] tip = wings.get(wi);
                        Vec3 start = new Vec3(tip[0], tip[1] + 0.5, tip[2]);
                        int uIdx = 4 + wi;
                        double uVal = uIdx < anchorUs.length ? anchorUs[uIdx] : (wi == 0 ? -1.0 : 1.0);
                        double targetX = uVal * visibleHalfLen;
                        double targetZ = 0.0;
                        Vec3 endFull = new Vec3(targetX, AscensionGeometry.riftPlaneY(targetX, targetZ), targetZ);
                        Vec3 end = start.add(endFull.subtract(start).scale(beamRetract));
                        verts += emitBraidedTetherBeam(
                            vc, mat, start, end, arcSegs, strandCount,
                            primaryRgb, edgeRgb, supplyDim * igniteBoost, beamJitter,
                            vr.phase, ticks, t, wi, true, spec, vr.minimalParticles
                        );
                    }
                }
            }

            // 6. Instability random crackling arcs (instabilityLevel >= 1, skipped in MINIMAL particles)
            if (instab >= AscensionNetwork.INSTABILITY_WARNING && !cols.isEmpty() && !vr.minimalParticles && vr.lodLevel <= 1) {
                int arcCount = (instab >= AscensionNetwork.INSTABILITY_CRITICAL ? 10 : 5) / (vr.lodLevel + 1);
                long tickBucket = (long) Math.floor(ticks * 0.5);
                for (int ai = 0; ai < arcCount; ai++) {
                    int idxA = Math.floorMod((int) (DimensionalRiftSpec.deterministicNoise(seed ^ tickBucket, ai * 3) * cols.size()), cols.size());
                    AscensionGeometry.RiftColumnQuad q = cols.get(idxA);
                    double sx = 0.5 * (q.x0() + q.x1());
                    double sz = (ai & 1) == 0 ? q.zMax() : q.zMin();
                    double ex = sx + (DimensionalRiftSpec.deterministicNoise(seed ^ tickBucket, ai * 3 + 1) - 0.5) * 4.5;
                    double ez = sz + (DimensionalRiftSpec.deterministicNoise(seed ^ tickBucket, ai * 3 + 2) - 0.5) * 3.5;
                    Vec3 a = new Vec3(sx, AscensionGeometry.riftPlaneY(sx, sz), sz);
                    Vec3 b = new Vec3(ex, AscensionGeometry.riftPlaneY(ex, ez) + 0.8, ez);
                    verts += emitArcStrand(vc, mat, a, b, 4, 0.08f, 0.35, t * 14.0 + ai, edgeRgb, 225);
                }
            }

            // 7. Ambient dust motes & debris glow (strictly LOD0 > LOD1 > LOD2=0, skipped in MINIMAL)
            if (!cols.isEmpty() && !vr.minimalParticles) {
                int dustCount = spec.dustForLod(vr.lodLevel);
                for (int i = 0; i < dustCount; i++) {
                    AscensionGeometry.RiftColumnQuad col = cols.get(Math.floorMod(i * 3, cols.size()));
                    double nA = DimensionalRiftSpec.deterministicNoise(seed ^ 0xC3D4L, i);
                    double nB = DimensionalRiftSpec.deterministicNoise(seed ^ 0xE5F6L, i);
                    double life = frac(t * (0.22 + 0.18 * nB) + nA);
                    double side = (i & 1) == 0 ? 1.0 : -1.0;
                    double px = col.x0() + (col.x1() - col.x0()) * nA;
                    double pz = (side > 0 ? col.zMax() : col.zMin()) + side * (1.8 * (1.0 - life));
                    double py = AscensionGeometry.riftPlaneY(px, pz) + (nB - 0.5) * 2.0 * (1.0 - life * 0.6);
                    float r = (float) (0.085 + 0.065 * Math.sin(Math.PI * life));
                    int dustRgb = (i % 3 == 0) ? edgeRgb : primaryRgb;
                    int dustA = Mth.clamp((int) (185.0 * supplyDim * Math.sin(Math.PI * life)), 12, 230);
                    verts += emitSparkQuadPair(vc, mat, (float) px, (float) py, (float) pz, r, dustRgb, dustA);
                }
            }
        } finally {
            poseStack.popPose();
        }
        return verts;
    }

    private static double resolveRimAnchorZ(List<AscensionGeometry.RiftColumnQuad> cols, double targetX, boolean positiveSide) {
        if (cols == null || cols.isEmpty()) {
            return 0.0;
        }
        AscensionGeometry.RiftColumnQuad best = cols.get(0);
        double bestDist = Double.POSITIVE_INFINITY;
        for (AscensionGeometry.RiftColumnQuad q : cols) {
            double mid = 0.5 * (q.x0() + q.x1());
            double d = Math.abs(mid - targetX);
            if (d < bestDist) {
                bestDist = d;
                best = q;
            }
        }
        return positiveSide ? best.zMax() : best.zMin();
    }

    private static int emitBraidedTetherBeam(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 start,
        Vec3 end,
        int arcSegs,
        int strandCount,
        int primaryRgb,
        int edgeRgb,
        float boost,
        double jitter,
        StationPhase phase,
        double elapsedTicks,
        double timeSec,
        int beamIdx,
        boolean isWing,
        DimensionalRiftSpec spec,
        boolean minimalParticles
    ) {
        int verts = 0;
        int coreAlpha = Mth.clamp((int) (185.0 * boost), 36, 245);
        int strandAlpha = Mth.clamp((int) (165.0 * boost), 28, 235);
        float coreW = (isWing ? 0.14f : 0.17f) * Math.min(1.45f, boost);

        // Bright central beam core
        verts += emitBeam(vc, mat, start, end, coreW, edgeRgb, coreAlpha);

        // Up to 3 braided helical light strands wrapping the core
        for (int s = 0; s < strandCount; s++) {
            double phaseOff = timeSec * (3.2 + 0.5 * s) + beamIdx * 1.6 + (DimensionalRiftSpec.TAU * s) / Math.max(1, strandCount);
            double amp = (isWing ? 0.28 : 0.36) + jitter * Math.sin(timeSec * 19.0 + s * 2.1);
            int rgb = (s & 1) == 0 ? primaryRgb : edgeRgb;
            verts += emitArcStrand(vc, mat, start, end, arcSegs, 0.085f, amp, phaseOff, rgb, strandAlpha);
        }

        // Forked terminal claws gripping the fracture rim
        if (!minimalParticles && arcSegs >= 8) {
            Vec3 back = start.subtract(end).normalize();
            Vec3 sideA = back.cross(new Vec3(0.0, 1.0, 0.0));
            if (sideA.lengthSqr() < 1e-4) sideA = new Vec3(1.0, 0.0, 0.0);
            sideA = sideA.normalize();
            Vec3 forkBase = end.add(back.scale(1.4));
            Vec3 clawL = end.add(sideA.scale(0.65));
            Vec3 clawR = end.add(sideA.scale(-0.65));
            verts += emitBeam(vc, mat, forkBase, clawL, 0.08f, edgeRgb, strandAlpha);
            verts += emitBeam(vc, mat, forkBase, clawR, 0.08f, edgeRgb, strandAlpha);
        }

        // 24-tick cyclic square energy pulse cube (steady READY/IGNITED_LOCKED + 262..269t synchronized surge)
        boolean sendPulse = phase == StationPhase.READY
            || phase == StationPhase.IGNITED_LOCKED
            || (phase == StationPhase.OPENING && elapsedTicks >= 262.0 && elapsedTicks < 270.0);
        if (sendPulse) {
            double pulseU = (phase == StationPhase.OPENING)
                ? Mth.clamp((elapsedTicks - 262.0) / 8.0, 0.0, 1.0)
                : spec.computeBeamPulseProgress(elapsedTicks, beamIdx, isWing);
            Vec3 pPos = start.add(end.subtract(start).scale(pulseU));
            float cubeHalf = (phase == StationPhase.OPENING ? 0.34f : 0.24f) * Math.min(1.35f, boost);
            verts += emitBox(vc, mat, (float) pPos.x, (float) pPos.y, (float) pPos.z, cubeHalf, cubeHalf, cubeHalf, edgeRgb, 235);
        }

        return verts;
    }

    // -------------------------------------------------------------------------
    // Geometry Primitive Builders (All Emit Exact Quads = 4 Vertices)
    // -------------------------------------------------------------------------

    private static Vec3 computeEyeCenter(DimensionalRiftSpec spec, @javax.annotation.Nullable StationPhase phase, double elapsedTicks, double t) {
        double lift = 0.0;
        if (phase == StationPhase.OPENING) {
            double p = Mth.clamp(elapsedTicks / 39.0, 0.0, 1.0);
            lift = 0.55 * (p * p * (3.0 - 2.0 * p));
        } else if (phase == StationPhase.READY || phase == StationPhase.IGNITED_LOCKED) {
            lift = 0.55;
        }
        return new Vec3(
            spec.eyeX(),
            spec.eyeY() + lift + spec.eyeBob() * Math.sin(t * 2.4),
            spec.eyeZ()
        );
    }

    private static double eyeSpinSpeed(@javax.annotation.Nullable StationPhase phase) {
        if (phase == null) {
            return 0.85;
        }
        return switch (phase) {
            case IGNITED_LOCKED -> 4.2;
            case COLLAPSING -> 3.6;
            case READY -> 2.8;
            case OPENING -> 2.4;
            case CHARGING -> 1.8;
            case CLOSING -> 1.2;
            case IDLE, EYE_LOADED -> 0.85;
        };
    }

    /**
     * Emits each of the 7 Dimensional Eyes' exclusive 3D socket halos into the already-bound
     * {@link #RIFT_GLOW_TYPE} {@link VertexConsumer} around the local origin (0, 0, 0).
     */
    private static int emitEyeHalo(
        PoseStack poseStack,
        VertexConsumer vc,
        RouteVisualSpec route,
        StationPhase phase,
        int lodLevel,
        double t,
        double phaseScale,
        float igniteBoost
    ) {
        if (route == null || lodLevel < 0 || lodLevel > 2) {
            return 0;
        }
        int routeIdx = Math.floorMod(route.index(), 7);
        int primaryRgb = route.primaryColor();
        int edgeRgb = route.edgeColor();
        double spin = t * eyeSpinSpeed(phase);
        float scale = (float) (0.70 + 0.30 * Math.min(1.0, phaseScale));
        int alphaMain = Mth.clamp((int) (185.0 * Math.min(1.0, phaseScale) * igniteBoost), 48, 240);
        int alphaEdge = Mth.clamp((int) (210.0 * Math.min(1.0, phaseScale) * igniteBoost), 56, 245);

        int ringSegs = lodLevel == 0 ? 24 : (lodLevel == 1 ? 14 : 8);
        int hexSub = lodLevel == 0 ? 3 : (lodLevel == 1 ? 2 : 1);
        int verts = 0;

        switch (routeIdx) {
            case 0 -> { // Nether: dual orthogonal tilted fiery rings + ember sparks
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.95)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(45.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.06f * scale, 0.095f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        edgeRgb, alphaEdge, primaryRgb, alphaMain / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (-spin * 1.15 + Math.PI * 0.5)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-45.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.14f * scale, 0.085f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        primaryRgb, alphaMain, edgeRgb, alphaEdge / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                int embers = lodLevel == 0 ? 6 : (lodLevel == 1 ? 3 : 0);
                Matrix4f baseMat = poseStack.last().pose();
                for (int i = 0; i < embers; i++) {
                    double a = spin * 1.4 + (DimensionalRiftSpec.TAU * i) / Math.max(1, embers);
                    float r = 1.18f * scale;
                    float ey = (float) (Math.sin(a * 2.0 + t * 3.0) * 0.35 * scale);
                    verts += emitSparkQuadPair(vc, baseMat, (float) (Math.cos(a) * r), ey, (float) (Math.sin(a) * r), 0.11f * scale, edgeRgb, alphaEdge);
                }
            }
            case 1 -> { // End: crossed purple star-orbit rings + starlight nodes
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.85)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(38.0f));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(22.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.12f * scale, 0.085f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        edgeRgb, alphaEdge, primaryRgb, alphaMain / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (-spin * 1.05)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(-38.0f));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-22.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.12f * scale, 0.085f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        primaryRgb, alphaMain, edgeRgb, alphaEdge / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                int nodes = lodLevel == 0 ? 8 : (lodLevel == 1 ? 4 : 0);
                Matrix4f baseMat = poseStack.last().pose();
                for (int i = 0; i < nodes; i++) {
                    double a = -spin * 0.75 + (DimensionalRiftSpec.TAU * i) / Math.max(1, nodes);
                    float r = 1.24f * scale;
                    verts += emitSparkQuadPair(vc, baseMat, (float) (Math.cos(a) * r), (float) (Math.sin(t * 2.5 + i) * 0.14 * scale), (float) (Math.sin(a) * r), 0.12f * scale, edgeRgb, alphaEdge);
                }
            }
            case 2 -> { // Moon: tilted silver-blue lunar halo ring + waxing crescent arc
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.70)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(26.0f));
                    Matrix4f moonMat = poseStack.last().pose();
                    verts += emitRingArc(
                        vc, moonMat,
                        1.16f * scale, 0.095f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        primaryRgb, alphaMain, edgeRgb, alphaEdge / 3
                    );
                    int crescentSegs = lodLevel == 0 ? 14 : (lodLevel == 1 ? 8 : 4);
                    verts += emitRingArc(
                        vc, moonMat,
                        0.86f * scale, 0.105f * scale, 0.04f * scale,
                        -spin * 0.45, Math.PI * 1.15, crescentSegs,
                        edgeRgb, alphaEdge, primaryRgb, alphaMain / 2
                    );
                } finally {
                    poseStack.popPose();
                }
            }
            case 3 -> { // Mars: dual equatorial crimson-sand bands + sweeping dust sparks
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 1.10)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(8.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.14f * scale, 0.095f * scale, 0.20f * scale,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        edgeRgb, alphaEdge, primaryRgb, alphaMain / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (-spin * 0.95)));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-8.0f));
                    verts += emitRingArc(
                        vc, poseStack.last().pose(),
                        1.06f * scale, 0.085f * scale, -0.20f * scale,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        primaryRgb, alphaMain, edgeRgb, alphaEdge / 3
                    );
                } finally {
                    poseStack.popPose();
                }
                int sparks = lodLevel == 0 ? 8 : (lodLevel == 1 ? 4 : 0);
                Matrix4f baseMat = poseStack.last().pose();
                for (int i = 0; i < sparks; i++) {
                    double a = spin * 1.5 + (DimensionalRiftSpec.TAU * i) / Math.max(1, sparks);
                    float r = 1.10f * scale;
                    verts += emitSparkQuadPair(vc, baseMat, (float) (Math.cos(a) * r), ((i & 1) == 0 ? 0.10f : -0.10f) * scale, (float) (Math.sin(a) * r), 0.10f * scale, edgeRgb, alphaEdge);
                }
            }
            case 4 -> { // Venus: rotating golden solar corona outer ring + 4 pulsing flare arcs
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.85)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(14.0f));
                    Matrix4f coronaMat = poseStack.last().pose();
                    verts += emitRingArc(
                        vc, coronaMat,
                        1.20f * scale, 0.11f * scale, 0.0f,
                        0.0, DimensionalRiftSpec.TAU, ringSegs,
                        edgeRgb, alphaEdge, primaryRgb, alphaMain / 3
                    );
                    int flareSegs = lodLevel == 0 ? 6 : (lodLevel == 1 ? 4 : 2);
                    for (int k = 0; k < 4; k++) {
                        double a0 = k * (Math.PI * 0.5) + spin * 0.35;
                        float flareR = (float) ((1.30 + 0.14 * Math.sin(t * 3.4 + k * 1.57)) * scale);
                        verts += emitRingArc(
                            vc, coronaMat,
                            flareR, 0.085f * scale, 0.0f,
                            a0, Math.PI * 0.28, flareSegs,
                            edgeRgb, alphaEdge, primaryRgb, 36
                        );
                    }
                } finally {
                    poseStack.popPose();
                }
            }
            case 5 -> { // Mercury: cyan-teal hexagonal prism ring + counter-rotating inner hex + prism sparks
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.90)));
                    Matrix4f outerMat = poseStack.last().pose();
                    verts += emitHexagonRibbon(
                        vc, outerMat,
                        1.18f * scale, 0.10f * scale, 0.0f,
                        hexSub, edgeRgb, alphaEdge, primaryRgb, alphaMain / 3
                    );
                    int prismSparks = lodLevel == 0 ? 6 : (lodLevel == 1 ? 3 : 0);
                    for (int i = 0; i < prismSparks; i++) {
                        double a = (DimensionalRiftSpec.TAU * i) / Math.max(1, prismSparks);
                        verts += emitSparkQuadPair(vc, outerMat, (float) (Math.cos(a) * 1.24 * scale), 0.0f, (float) (Math.sin(a) * 1.24 * scale), 0.11f * scale, edgeRgb, alphaEdge);
                    }
                } finally {
                    poseStack.popPose();
                }
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (-spin * 1.25)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(18.0f));
                    verts += emitHexagonRibbon(
                        vc, poseStack.last().pose(),
                        0.90f * scale, 0.075f * scale, 0.0f,
                        hexSub, primaryRgb, alphaMain, edgeRgb, alphaEdge / 2
                    );
                } finally {
                    poseStack.popPose();
                }
            }
            default -> { // Glacio (6): ice-blue hexagonal frost ring + 6 radial snowflake crystal spikes
                poseStack.pushPose();
                try {
                    poseStack.mulPose(Axis.YP.rotation((float) (spin * 0.65)));
                    poseStack.mulPose(Axis.XP.rotationDegrees(12.0f));
                    Matrix4f frostMat = poseStack.last().pose();
                    verts += emitHexagonRibbon(
                        vc, frostMat,
                        1.08f * scale, 0.09f * scale, 0.0f,
                        hexSub, primaryRgb, alphaMain, edgeRgb, alphaEdge / 3
                    );
                    float pulse = (float) (0.94 + 0.06 * Math.sin(t * 2.6));
                    for (int k = 0; k < 6; k++) {
                        double a = (DimensionalRiftSpec.TAU * k) / 6.0;
                        double ca = Math.cos(a);
                        double sa = Math.sin(a);
                        Vec3 innerPt = new Vec3(ca * 0.78 * scale, 0.0, sa * 0.78 * scale);
                        Vec3 outerPt = new Vec3(ca * 1.42 * scale * pulse, 0.0, sa * 1.42 * scale * pulse);
                        verts += emitBeam(vc, frostMat, innerPt, outerPt, 0.048f * scale, edgeRgb, alphaEdge);
                        if (lodLevel <= 1) {
                            Vec3 branchBase = new Vec3(ca * 1.12 * scale * pulse, 0.0, sa * 1.12 * scale * pulse);
                            double leftA = a + 0.52;
                            Vec3 leftTip = new Vec3(branchBase.x + Math.cos(leftA) * 0.24 * scale, 0.0, branchBase.z + Math.sin(leftA) * 0.24 * scale);
                            verts += emitBeam(vc, frostMat, branchBase, leftTip, 0.036f * scale, primaryRgb, alphaMain);
                            if (lodLevel == 0) {
                                double rightA = a - 0.52;
                                Vec3 rightTip = new Vec3(branchBase.x + Math.cos(rightA) * 0.24 * scale, 0.0, branchBase.z + Math.sin(rightA) * 0.24 * scale);
                                verts += emitBeam(vc, frostMat, branchBase, rightTip, 0.036f * scale, primaryRgb, alphaMain);
                            }
                        }
                    }
                } finally {
                    poseStack.popPose();
                }
            }
        }
        return verts;
    }

    private static int emitRingArc(
        VertexConsumer vc,
        Matrix4f mat,
        float radius,
        float halfWidth,
        float yOffset,
        double startAngle,
        double sweepAngle,
        int segments,
        int innerRgb,
        int alphaInner,
        int outerRgb,
        int alphaOuter
    ) {
        int segs = Math.max(1, segments);
        float rIn = Math.max(0.05f, radius - halfWidth);
        float rOut = radius + halfWidth;
        int verts = 0;
        for (int i = 0; i < segs; i++) {
            double a0 = startAngle + (sweepAngle * i) / segs;
            double a1 = startAngle + (sweepAngle * (i + 1)) / segs;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);
            Vec3 v0 = new Vec3(c0 * rIn, yOffset, s0 * rIn);
            Vec3 v1 = new Vec3(c0 * rOut, yOffset, s0 * rOut);
            Vec3 v2 = new Vec3(c1 * rOut, yOffset, s1 * rOut);
            Vec3 v3 = new Vec3(c1 * rIn, yOffset, s1 * rIn);
            verts += emitQuad(vc, mat, v0, v1, v2, v3, innerRgb, alphaInner, outerRgb, alphaOuter);
        }
        return verts;
    }

    private static int emitHexagonRibbon(
        VertexConsumer vc,
        Matrix4f mat,
        float radius,
        float halfWidth,
        float yOffset,
        int subPerEdge,
        int innerRgb,
        int alphaInner,
        int outerRgb,
        int alphaOuter
    ) {
        int subs = Math.max(1, subPerEdge);
        float rIn = Math.max(0.05f, radius - halfWidth);
        float rOut = radius + halfWidth;
        int verts = 0;
        for (int k = 0; k < 6; k++) {
            double a0 = (DimensionalRiftSpec.TAU * k) / 6.0;
            double a1 = (DimensionalRiftSpec.TAU * ((k + 1) % 6)) / 6.0;
            Vec3 inStart = new Vec3(Math.cos(a0) * rIn, yOffset, Math.sin(a0) * rIn);
            Vec3 inEnd = new Vec3(Math.cos(a1) * rIn, yOffset, Math.sin(a1) * rIn);
            Vec3 outStart = new Vec3(Math.cos(a0) * rOut, yOffset, Math.sin(a0) * rOut);
            Vec3 outEnd = new Vec3(Math.cos(a1) * rOut, yOffset, Math.sin(a1) * rOut);
            for (int s = 0; s < subs; s++) {
                double u0 = (double) s / subs;
                double u1 = (double) (s + 1) / subs;
                Vec3 v0 = inStart.lerp(inEnd, u0);
                Vec3 v1 = outStart.lerp(outEnd, u0);
                Vec3 v2 = outStart.lerp(outEnd, u1);
                Vec3 v3 = inStart.lerp(inEnd, u1);
                verts += emitQuad(vc, mat, v0, v1, v2, v3, innerRgb, alphaInner, outerRgb, alphaOuter);
            }
        }
        return verts;
    }

    private static Vector3f rgbToVector3f(int rgb) {
        return new Vector3f(
            ((rgb >>> 16) & 0xFF) / 255.0f,
            ((rgb >>> 8) & 0xFF) / 255.0f,
            (rgb & 0xFF) / 255.0f
        );
    }

    private static int emitArcStrand(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 start,
        Vec3 end,
        int segments,
        float halfWidth,
        double waveAmp,
        double phase,
        int rgb,
        int alpha
    ) {
        int segs = Math.max(1, segments);
        Vec3 dir = end.subtract(start);
        Vec3 upRef = Math.abs(dir.normalize().y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 perpA = dir.cross(upRef).normalize();
        Vec3 perpB = dir.cross(perpA).normalize();

        int verts = 0;
        Vec3 prev = start;
        for (int s = 1; s <= segs; s++) {
            double u = (double) s / segs;
            double env = Math.sin(Math.PI * u);
            double wave1 = Math.sin(u * Math.PI * 3.0 + phase) * waveAmp * env;
            double wave2 = Math.cos(u * Math.PI * 2.0 - phase * 0.7) * waveAmp * 0.65 * env;
            Vec3 curr = start.add(dir.scale(u))
                .add(perpA.scale(wave1))
                .add(perpB.scale(wave2));
            verts += emitBeam(vc, mat, prev, curr, halfWidth, rgb, alpha);
            prev = curr;
        }
        return verts;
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

        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp(alpha, 0, 255);

        float x0 = (float) p0.x, y0 = (float) p0.y, z0 = (float) p0.z;
        float x1 = (float) p1.x, y1 = (float) p1.y, z1 = (float) p1.z;

        emitColorQuad(vc, mat,
            x0 - sideA.x, y0 - sideA.y, z0 - sideA.z,
            x0 + sideA.x, y0 + sideA.y, z0 + sideA.z,
            x1 + sideA.x, y1 + sideA.y, z1 + sideA.z,
            x1 - sideA.x, y1 - sideA.y, z1 - sideA.z,
            r, g, b, a);
        emitColorQuad(vc, mat,
            x0 - sideB.x, y0 - sideB.y, z0 - sideB.z,
            x0 + sideB.x, y0 + sideB.y, z0 + sideB.z,
            x1 + sideB.x, y1 + sideB.y, z1 + sideB.z,
            x1 - sideB.x, y1 - sideB.y, z1 - sideB.z,
            r, g, b, a);
        return 8;
    }

    private static int emitSparkQuadPair(
        VertexConsumer vc,
        Matrix4f mat,
        float cx, float cy, float cz,
        float r,
        int rgb,
        int alpha
    ) {
        int red = (rgb >>> 16) & 0xFF;
        int grn = (rgb >>> 8) & 0xFF;
        int blu = rgb & 0xFF;
        int a = Mth.clamp(alpha, 0, 255);

        emitColorQuad(vc, mat,
            cx - r, cy, cz,
            cx, cy + r, cz,
            cx + r, cy, cz,
            cx, cy - r, cz,
            red, grn, blu, a);
        emitColorQuad(vc, mat,
            cx, cy, cz - r,
            cx, cy + r, cz,
            cx, cy, cz + r,
            cx, cy - r, cz,
            red, grn, blu, a);
        return 8;
    }

    private static int emitOctahedron(
        VertexConsumer vc,
        Matrix4f mat,
        float cx, float cy, float cz,
        float r,
        int rgb,
        int alpha
    ) {
        float h = r * 0.68f;
        return emitBox(vc, mat, cx, cy, cz, h, r, h, rgb, alpha);
    }

    private static int emitBox(
        VertexConsumer vc,
        Matrix4f mat,
        float cx, float cy, float cz,
        float hx, float hy, float hz,
        int rgb,
        int alpha
    ) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp(alpha, 0, 255);

        float x0 = cx - hx, x1 = cx + hx;
        float y0 = cy - hy, y1 = cy + hy;
        float z0 = cz - hz, z1 = cz + hz;

        emitColorQuad(vc, mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
        emitColorQuad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
        emitColorQuad(vc, mat, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
        emitColorQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
        emitColorQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
        emitColorQuad(vc, mat, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a);
        return 24;
    }

    private static int emitQuad(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 v0, Vec3 v1, Vec3 v2, Vec3 v3,
        int rgbInner, int alphaInner,
        int rgbOuter, int alphaOuter
    ) {
        int r0 = (rgbInner >>> 16) & 0xFF;
        int g0 = (rgbInner >>> 8) & 0xFF;
        int b0 = rgbInner & 0xFF;
        int a0 = Mth.clamp(alphaInner, 0, 255);

        int r1 = (rgbOuter >>> 16) & 0xFF;
        int g1 = (rgbOuter >>> 8) & 0xFF;
        int b1 = rgbOuter & 0xFF;
        int a1 = Mth.clamp(alphaOuter, 0, 255);

        vc.addVertex(mat, (float) v0.x, (float) v0.y, (float) v0.z).setColor(r0, g0, b0, a0);
        vc.addVertex(mat, (float) v1.x, (float) v1.y, (float) v1.z).setColor(r1, g1, b1, a1);
        vc.addVertex(mat, (float) v2.x, (float) v2.y, (float) v2.z).setColor(r1, g1, b1, a1);
        vc.addVertex(mat, (float) v3.x, (float) v3.y, (float) v3.z).setColor(r0, g0, b0, a0);
        return 4;
    }

    private static void emitColorQuad(
        VertexConsumer vc,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        int r, int g, int b, int a
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
    }

    // -------------------------------------------------------------------------
    // Utility Helpers
    // -------------------------------------------------------------------------

    private static Vec3 worldToRiftLocal(BlockPos origin, Direction facing, Vec3 worldPos) {
        double dx = worldPos.x - (origin.getX() + 0.5);
        double dy = worldPos.y - origin.getY();
        double dz = worldPos.z - (origin.getZ() + 0.5);
        double rad = Math.toRadians(-DimensionalRiftSpec.facingYawDegrees(facing));
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        return new Vec3(dx * cos + dz * sin, dy, -dx * sin + dz * cos);
    }

    private static Vec3 lerpVec(double cx, double cy, double cz, Vec3 target, double s) {
        return new Vec3(
            cx + (target.x - cx) * s,
            cy + (target.y - cy) * s,
            cz + (target.z - cz) * s
        );
    }

    private static Vec3 scaleAroundCenter(double cx, double cy, double cz, Vec3 p, double s, double yOff) {
        return new Vec3(
            cx + (p.x - cx) * s,
            cy + (p.y - cy) * s + yOff,
            cz + (p.z - cz) * s
        );
    }

    private static int mixRgb(int rgbA, int rgbB, float t) {
        float u = Mth.clamp(t, 0.0f, 1.0f);
        int ra = (rgbA >>> 16) & 0xFF, ga = (rgbA >>> 8) & 0xFF, ba = rgbA & 0xFF;
        int rb = (rgbB >>> 16) & 0xFF, gb = (rgbB >>> 8) & 0xFF, bb = rgbB & 0xFF;
        int r = Mth.clamp(Math.round(ra + (rb - ra) * u), 0, 255);
        int g = Mth.clamp(Math.round(ga + (gb - ga) * u), 0, 255);
        int b = Mth.clamp(Math.round(ba + (bb - ba) * u), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }

    private static boolean isMinimalParticles(Minecraft mc) {
        if (mc == null || mc.options == null) {
            return false;
        }
        Enum<?> status = mc.options.particles().get();
        return status != null && "MINIMAL".equals(status.name());
    }

    private static Direction decodeFacing(byte ordinal) {
        Direction[] values = Direction.values();
        if (ordinal < 0 || ordinal >= values.length) {
            return Direction.SOUTH;
        }
        return AscensionGeometry.normalizeHorizontal(values[ordinal]);
    }

    private static Stage decodeStage(byte ordinal) {
        Stage[] values = Stage.values();
        if (ordinal < 0 || ordinal >= values.length) {
            return Stage.NONE;
        }
        return values[ordinal];
    }

    private static StationPhase decodePhase(byte ordinal) {
        StationPhase[] values = StationPhase.values();
        if (ordinal < 0 || ordinal >= values.length) {
            return StationPhase.IDLE;
        }
        return values[ordinal];
    }

    // -------------------------------------------------------------------------
    // Dedicated RenderTypes & Headless Counting VertexConsumer
    // -------------------------------------------------------------------------

    private static final class RiftRenderTypes extends RenderStateShard {
        private RiftRenderTypes() {
            super("cmnh_dimensional_rift_state", () -> {}, () -> {});
        }

        private static RenderType createVoidPortalType() {
            return RenderType.create(
                "cmnh_dimensional_rift_void_portal",
                DefaultVertexFormat.POSITION,
                VertexFormat.Mode.QUADS,
                4096,
                false,
                false,
                RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_END_PORTAL_SHADER)
                    .setTextureState(
                        MultiTextureStateShard.builder()
                            .add(TheEndPortalRenderer.END_SKY_LOCATION, false, false)
                            .add(TheEndPortalRenderer.END_PORTAL_LOCATION, false, false)
                            .build()
                    )
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false)
            );
        }

        private static RenderType[] createSpaceOverlayTypes() {
            RenderType[] out = new RenderType[SPACE_OVERLAY_KEYS.length];
            for (int i = 0; i < SPACE_OVERLAY_KEYS.length; i++) {
                String key = SPACE_OVERLAY_KEYS[i];
                ResourceLocation texLoc = ResourceLocation.fromNamespaceAndPath(
                    AscensionConstants.NAMESPACE,
                    "textures/effect/rift_void_" + key + ".png"
                );
                out[i] = RenderType.create(
                    "cmnh_dimensional_rift_space_" + key,
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                    VertexFormat.Mode.QUADS,
                    4096,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                        .setShaderState(POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                        .setTextureState(new TextureStateShard(texLoc, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
                );
            }
            return out;
        }

        private static RenderType[] createPlanetTypes() {
            RenderType[] out = new RenderType[PLANET_KEYS.length];
            for (int i = 0; i < PLANET_KEYS.length; i++) {
                String key = PLANET_KEYS[i];
                ResourceLocation texLoc = ResourceLocation.fromNamespaceAndPath(
                    AscensionConstants.NAMESPACE,
                    "textures/effect/rift_planet_" + key + ".png"
                );
                out[i] = RenderType.create(
                    "cmnh_dimensional_rift_planet_" + key,
                    DefaultVertexFormat.BLOCK,
                    VertexFormat.Mode.QUADS,
                    8192,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                        .setTextureState(new TextureStateShard(texLoc, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)
                );
            }
            return out;
        }

        private static RenderType createCoreType() {
            return RenderType.create(
                "cmnh_dimensional_rift_core",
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
                "cmnh_dimensional_rift_glow",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                16384,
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
                throw new IllegalStateException("Non-finite rift vertex coordinates: (" + x + ", " + y + ", " + z + ")");
            }
            vertexCount++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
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
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            return this;
        }
    }
}
