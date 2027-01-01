package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.BeamSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.CubeMotion;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.LodTier;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.MachineEffectSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.MovingPartSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.RingSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.RotatingCubeSpec;
import com.cmnh.curvymagic.client.MultiblockEffectsSpec.VisualState;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Unified client-side dynamic effects renderer for the 11 enabled CMNH multiblocks
 * ({@code L1, D1, G1, W2, W4} rotating cubes/rings/beams and
 * {@code L2, M3, L3, T1, L5, D2} mechanical moving parts/beams), strictly driven by
 * the frozen {@link MultiblockEffectsSpec} resource.
 *
 * <p>Uses strict per-{@link RenderType} batching (never interleaving two
 * {@link VertexConsumer}s from a shared buffer source), guards every
 * {@link PoseStack#pushPose()} with {@code try/finally popPose()}, aligns Euler
 * rotation order to {@code X -> Y -> Z}, renders real block textures on block-bound
 * moving parts and {@code voxel_grid_8x8.png} on rotating cube cores, and strictly
 * ignores {@code K1, N1, H1, H2, H3} (preserving {@link GreenhouseCropRenderer}),
 * Nailong, Naidou, and all other MBD2 machines.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class MultiblockEffectsRenderer {
    public static final ResourceLocation VOXEL_GRID_TEXTURE =
        ResourceLocation.fromNamespaceAndPath("cmnh", "textures/misc/voxel_grid_8x8.png");

    public static final RenderType BLOCK_PART_RENDER_TYPE =
        RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
    public static final RenderType VOXEL_CUBE_RENDER_TYPE =
        RenderType.entityTranslucent(VOXEL_GRID_TEXTURE);

    private static final int CHUNK_SCAN_RADIUS = 8;
    private static final int CHUNK_SCAN_INTERVAL = 10;

    private static boolean initialized = false;
    private static int clientTickCounter = 0;

    private record UvBox(float u0, float v0, float u1, float v1) {
        static final UvBox FULL = new UvBox(0f, 0f, 1f, 1f);
    }

    private record VisibleInstance(
        BlockPos pos,
        Direction front,
        TrackedController tc,
        boolean working,
        double animTicks,
        float partialTick,
        int segments,
        int packedLight
    ) {}

    private static final class TrackedController {
        MBDMultiblockMachine machine;
        final MachineEffectSpec spec;
        double prevAnimTicks;
        double currAnimTicks;
        final double[] prevCubeRx;
        final double[] prevCubeRy;
        final double[] prevCubeRz;
        final double[] currCubeRx;
        final double[] currCubeRy;
        final double[] currCubeRz;
        final double[] prevRingPhase;
        final double[] currRingPhase;

        TrackedController(@Nullable MBDMultiblockMachine machine, MachineEffectSpec spec) {
            this.machine = machine;
            this.spec = spec;
            int nCubes = spec.rotatingCubes().size();
            this.prevCubeRx = new double[nCubes];
            this.prevCubeRy = new double[nCubes];
            this.prevCubeRz = new double[nCubes];
            this.currCubeRx = new double[nCubes];
            this.currCubeRy = new double[nCubes];
            this.currCubeRz = new double[nCubes];
            int nRings = spec.rings().size();
            this.prevRingPhase = new double[nRings];
            this.currRingPhase = new double[nRings];
        }
    }

    private static final Map<BlockPos, TrackedController> TRACKED = new HashMap<>();

    private MultiblockEffectsRenderer() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        MultiblockEffectsSpec spec = MultiblockEffectsSpec.getEmbedded();
        NeoForge.EVENT_BUS.addListener(MultiblockEffectsRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(MultiblockEffectsRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(MultiblockEffectsRenderer::onLoggingOut);
        CurvyMagicMod.LOGGER.info(
            "Registered unified CMNH multiblock dynamic effects renderer ({} animated controllers, schema={}).",
            spec.animatedByController().size(),
            spec.schema()
        );
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TRACKED.clear();
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) {
            if (!TRACKED.isEmpty()) TRACKED.clear();
            return;
        }
        if (mc.isPaused()) return;

        MultiblockEffectsSpec rootSpec = MultiblockEffectsSpec.getEmbedded();
        clientTickCounter++;

        if ((clientTickCounter % CHUNK_SCAN_INTERVAL) == 0) {
            ChunkPos center = new ChunkPos(mc.player.blockPosition());
            var chunkSource = level.getChunkSource();
            for (int dz = -CHUNK_SCAN_RADIUS; dz <= CHUNK_SCAN_RADIUS; dz++) {
                for (int dx = -CHUNK_SCAN_RADIUS; dx <= CHUNK_SCAN_RADIUS; dx++) {
                    LevelChunk chunk = chunkSource.getChunkNow(center.x + dx, center.z + dz);
                    if (chunk == null) continue;
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (be instanceof IMachineBlockEntity mbe
                            && mbe.getMetaMachine() instanceof MBDMultiblockMachine mb) {
                            ResourceLocation defId = mb.getDefinition().id();
                            MachineEffectSpec mSpec = rootSpec.forController(defId);
                            if (mSpec == null) continue;
                            BlockPos pos = mb.getPos().immutable();
                            TrackedController existing = TRACKED.get(pos);
                            if (existing == null || existing.spec != mSpec) {
                                TRACKED.put(pos, new TrackedController(mb, mSpec));
                            } else {
                                existing.machine = mb;
                            }
                        }
                    }
                }
            }
        }

        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        Iterator<Map.Entry<BlockPos, TrackedController>> it = TRACKED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, TrackedController> entry = it.next();
            BlockPos pos = entry.getKey();
            TrackedController tc = entry.getValue();
            MBDMultiblockMachine mb = tc.machine;
            if (mb == null || mb.getLevel() != level || mb.isInValid() || !level.isLoaded(pos)) {
                it.remove();
                continue;
            }
            String stateName = mb.getMachineState() != null ? mb.getMachineState().name() : null;
            VisualState vs = rootSpec.resolveVisualState(true, mb.isFormed(), stateName);
            if (vs == VisualState.OFF) {
                continue;
            }
            boolean working = (vs == VisualState.WORKING);

            tc.prevAnimTicks = tc.currAnimTicks;
            if (working) {
                tc.currAnimTicks += 1.0;
            }

            var cubes = tc.spec.rotatingCubes();
            for (int i = 0; i < cubes.size(); i++) {
                CubeMotion m = working ? cubes.get(i).working() : cubes.get(i).idle();
                tc.prevCubeRx[i] = tc.currCubeRx[i];
                tc.prevCubeRy[i] = tc.currCubeRy[i];
                tc.prevCubeRz[i] = tc.currCubeRz[i];
                tc.currCubeRx[i] = wrapDeg(tc.currCubeRx[i] + m.degPerTickX());
                tc.currCubeRy[i] = wrapDeg(tc.currCubeRy[i] + m.degPerTickY());
                tc.currCubeRz[i] = wrapDeg(tc.currCubeRz[i] + m.degPerTickZ());
            }

            var rings = tc.spec.rings();
            double ringSpeed = working ? tc.spec.workingParams().speed() : tc.spec.idleParams().speed();
            for (int i = 0; i < rings.size(); i++) {
                double period = rings.get(i).periodTicks();
                tc.prevRingPhase[i] = tc.currRingPhase[i];
                if (Math.abs(period) > 1e-6) {
                    tc.currRingPhase[i] = tc.currRingPhase[i] + (ringSpeed / period);
                }
            }

            if (working && tc.spec.workingParams().particles() > 0 && (clientTickCounter & 1) == 0) {
                Direction front = MultiblockEffectsSpec.normalizeFacing(mb.getFrontFacing().orElse(Direction.NORTH));
                Vec3 effectCenter = MultiblockEffectsSpec.localToWorld(
                    pos, front, tc.spec.offsetX(), tc.spec.offsetY(), tc.spec.offsetZ()
                );
                LodTier lod = rootSpec.selectLod(camPos.distanceTo(effectCenter));
                if (lod != null && lod.particles() > 0.0) {
                    int cap = (int) Math.floor(tc.spec.workingParams().particles() * lod.particles());
                    int spawn = Math.min(2, Math.max(0, cap));
                    if (spawn > 0) {
                        spawnAmbientParticles(level, effectCenter, tc.spec, spawn);
                    }
                }
            }
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (TRACKED.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        MultiblockEffectsSpec rootSpec = MultiblockEffectsSpec.getEmbedded();
        Vec3 camPos = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        List<VisibleInstance> visible = new ArrayList<>();
        for (Map.Entry<BlockPos, TrackedController> entry : TRACKED.entrySet()) {
            BlockPos pos = entry.getKey();
            TrackedController tc = entry.getValue();
            MBDMultiblockMachine mb = tc.machine;
            if (mb == null || mb.getLevel() != level || mb.isInValid() || !level.isLoaded(pos)) {
                continue;
            }
            String stateName = mb.getMachineState() != null ? mb.getMachineState().name() : null;
            VisualState vs = rootSpec.resolveVisualState(true, mb.isFormed(), stateName);
            if (vs == VisualState.OFF) continue;

            Direction front = MultiblockEffectsSpec.normalizeFacing(mb.getFrontFacing().orElse(Direction.NORTH));
            AABB worldBounds = MultiblockEffectsSpec.computeWorldRenderBounds(pos, front, tc.spec);
            if (!event.getFrustum().isVisible(worldBounds)) {
                continue;
            }

            Vec3 effectCenter = MultiblockEffectsSpec.localToWorld(
                pos, front, tc.spec.offsetX(), tc.spec.offsetY(), tc.spec.offsetZ()
            );
            LodTier lod = rootSpec.selectLod(camPos.distanceTo(effectCenter));
            if (lod == null) continue;

            boolean working = (vs == VisualState.WORKING);
            double animTicks = working ? Mth.lerp(partialTick, tc.prevAnimTicks, tc.currAnimTicks) : 0.0;
            BlockPos lightPos = BlockPos.containing(effectCenter);
            int packedLight = level.isLoaded(lightPos)
                ? LevelRenderer.getLightColor(level, lightPos)
                : LightTexture.FULL_BRIGHT;
            visible.add(new VisibleInstance(pos, front, tc, working, animTicks, partialTick, lod.segments(), packedLight));
        }

        if (visible.isEmpty()) return;

        poseStack.pushPose();
        try {
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            renderAllPasses(poseStack, bufferSource, visible, true);
        } finally {
            poseStack.popPose();
        }
    }

    /**
     * Headless-safe test entrypoint exercising the exact multi-pass vertex submission pipeline
     * against a real {@link MultiBufferSource.BufferSource} for any of the 11 animated machines.
     */
    public static void renderSingleMachineForTest(
        PoseStack poseStack,
        MultiBufferSource.BufferSource bufferSource,
        BlockPos ctrlPos,
        Direction front,
        MachineEffectSpec spec,
        boolean working,
        double animTicks,
        float partialTick,
        int segments
    ) {
        TrackedController tc = new TrackedController(null, spec);
        tc.currAnimTicks = animTicks;
        tc.prevAnimTicks = Math.max(0.0, animTicks - 1.0);
        for (int i = 0; i < spec.rotatingCubes().size(); i++) {
            CubeMotion m = working ? spec.rotatingCubes().get(i).working() : spec.rotatingCubes().get(i).idle();
            tc.currCubeRx[i] = wrapDeg(m.degPerTickX() * animTicks);
            tc.currCubeRy[i] = wrapDeg(m.degPerTickY() * animTicks);
            tc.currCubeRz[i] = wrapDeg(m.degPerTickZ() * animTicks);
            tc.prevCubeRx[i] = wrapDeg(tc.currCubeRx[i] - m.degPerTickX());
            tc.prevCubeRy[i] = wrapDeg(tc.currCubeRy[i] - m.degPerTickY());
            tc.prevCubeRz[i] = wrapDeg(tc.currCubeRz[i] - m.degPerTickZ());
        }
        double ringSpeed = working ? spec.workingParams().speed() : spec.idleParams().speed();
        for (int i = 0; i < spec.rings().size(); i++) {
            double period = spec.rings().get(i).periodTicks();
            double p = Math.abs(period) > 1e-6 ? (animTicks * ringSpeed / period) : 0.0;
            tc.currRingPhase[i] = p;
            tc.prevRingPhase[i] = p;
        }
        VisibleInstance inst = new VisibleInstance(
            ctrlPos,
            MultiblockEffectsSpec.normalizeFacing(front),
            tc,
            working,
            animTicks,
            partialTick,
            segments,
            LightTexture.FULL_BRIGHT
        );
        renderAllPasses(poseStack, bufferSource, List.of(inst), false);
    }

    /**
     * Strictly draws one {@link RenderType} pass at a time, flushing each pass via
     * {@link MultiBufferSource.BufferSource#endBatch(RenderType)} before requesting the next,
     * so shared/non-fixed {@link BufferBuilder}s can never collide or throw {@code Not building!}.
     */
    private static void renderAllPasses(
        PoseStack poseStack,
        MultiBufferSource.BufferSource bufferSource,
        List<VisibleInstance> instances,
        boolean allowClientAtlasLookup
    ) {
        // Pass 1: Real block-textured solid mechanical moving parts (entityCutoutNoCull on BLOCK_ATLAS)
        boolean drewBlockParts = false;
        VertexConsumer blockVc = null;
        for (VisibleInstance vi : instances) {
            if (!"machine".equals(vi.tc.spec.style())) continue;
            if (!hasVisibleBlockMovingParts(vi.tc.spec, vi.working)) continue;
            if (blockVc == null) {
                blockVc = bufferSource.getBuffer(BLOCK_PART_RENDER_TYPE);
            }
            drewBlockParts |= drawMachineBlockPartsPass(poseStack, blockVc, vi, allowClientAtlasLookup);
        }
        if (drewBlockParts) {
            bufferSource.endBatch(BLOCK_PART_RENDER_TYPE);
        }

        // Pass 2: Rotating cube cores with voxel-grid-8x8 texture (entityTranslucent)
        boolean drewVoxelCubes = false;
        VertexConsumer voxelVc = null;
        for (VisibleInstance vi : instances) {
            if (!"cube".equals(vi.tc.spec.style())) continue;
            if (!hasTexturedCubeFaces(vi.tc.spec)) continue;
            if (voxelVc == null) {
                voxelVc = bufferSource.getBuffer(VOXEL_CUBE_RENDER_TYPE);
            }
            drewVoxelCubes |= drawCubeFacesPass(poseStack, voxelVc, vi);
        }
        if (drewVoxelCubes) {
            bufferSource.endBatch(VOXEL_CUBE_RENDER_TYPE);
        }

        // Pass 3: Untextured opaque fallback moving parts (debugQuads)
        boolean drewSolidFallback = false;
        VertexConsumer solidVc = null;
        for (VisibleInstance vi : instances) {
            if (!"machine".equals(vi.tc.spec.style())) continue;
            if (!hasVisibleSolidHexMovingParts(vi.tc.spec, vi.working)) continue;
            if (solidVc == null) {
                solidVc = bufferSource.getBuffer(RenderType.debugQuads());
            }
            drewSolidFallback |= drawMachineSolidHexPartsPass(poseStack, solidVc, vi);
        }
        if (drewSolidFallback) {
            bufferSource.endBatch(RenderType.debugQuads());
        }

        // Pass 4: Additive emissive layer (beams, rings, cube wireframes/nodes, arcs, coils, pulses, curtains)
        boolean drewGlow = false;
        VertexConsumer glowVc = null;
        for (VisibleInstance vi : instances) {
            if (glowVc == null) {
                glowVc = bufferSource.getBuffer(RenderType.lightning());
            }
            if ("cube".equals(vi.tc.spec.style())) {
                drewGlow |= drawCubeGlowPass(poseStack, glowVc, vi);
            } else if ("machine".equals(vi.tc.spec.style())) {
                drewGlow |= drawMachineGlowPass(poseStack, glowVc, vi);
            }
        }
        if (drewGlow) {
            bufferSource.endBatch(RenderType.lightning());
        }
    }

    private static boolean hasVisibleBlockMovingParts(MachineEffectSpec spec, boolean working) {
        for (MovingPartSpec p : spec.movingParts()) {
            if (!working && !p.visibleAtIdle()) continue;
            if (!p.surfaceIsHex() && !isEnergyOnlyCurve(p.curve())) return true;
        }
        return false;
    }

    private static boolean hasVisibleSolidHexMovingParts(MachineEffectSpec spec, boolean working) {
        for (MovingPartSpec p : spec.movingParts()) {
            if (!working && !p.visibleAtIdle()) continue;
            if (p.surfaceIsHex() && !isEnergyOnlyCurve(p.curve()) && p.emission() < 0.7f) return true;
        }
        return false;
    }

    private static boolean hasTexturedCubeFaces(MachineEffectSpec spec) {
        for (RotatingCubeSpec c : spec.rotatingCubes()) {
            if ("solid".equals(c.kind()) || "glass".equals(c.kind())) return true;
        }
        return false;
    }

    private static boolean isEnergyOnlyCurve(String curve) {
        return "arc".equals(curve) || "coil".equals(curve) || "pulse".equals(curve) || "curtain".equals(curve);
    }

    private static void pushLocalFrame(PoseStack poseStack, VisibleInstance vi) {
        poseStack.pushPose();
        poseStack.translate(vi.pos.getX() + 0.5, vi.pos.getY() + 0.5, vi.pos.getZ() + 0.5);
        poseStack.mulPose(Axis.YP.rotation(MultiblockEffectsSpec.facingYawRadians(vi.front)));
    }

    /**
     * Applies right-handed X -&gt; Y -&gt; Z Euler rotation via PoseStack right-multiplication
     * ({@code M_new = M * Rz * Ry * Rx}, so vertices experience {@code Rz(Ry(Rx(p)))}).
     */
    private static void applyEulerXYZ(PoseStack poseStack, float degX, float degY, float degZ) {
        if (Math.abs(degZ) > 1e-6f) poseStack.mulPose(Axis.ZP.rotationDegrees(degZ));
        if (Math.abs(degY) > 1e-6f) poseStack.mulPose(Axis.YP.rotationDegrees(degY));
        if (Math.abs(degX) > 1e-6f) poseStack.mulPose(Axis.XP.rotationDegrees(degX));
    }

    // ── Pass 1: Block-Textured Mechanical Moving Parts ──

    private static boolean drawMachineBlockPartsPass(
        PoseStack poseStack,
        VertexConsumer blockVc,
        VisibleInstance vi,
        boolean allowClientAtlasLookup
    ) {
        boolean drew = false;
        pushLocalFrame(poseStack, vi);
        try {
            for (MovingPartSpec part : vi.tc.spec.movingParts()) {
                if (!vi.working && !part.visibleAtIdle()) continue;
                if (part.surfaceIsHex() || isEnergyOnlyCurve(part.curve())) continue;

                double period = Math.abs(part.periodTicks()) > 1e-6 ? part.periodTicks() : 40.0;
                double u = vi.working ? MultiblockEffectsSpec.frac(vi.animTicks / period + part.phase()) : part.idlePhase();
                double s = MultiblockEffectsSpec.evalCurveS(part.curve(), u);

                double cx = part.startX() + part.travelX() * s;
                double cy = part.startY() + part.travelY() * s;
                double cz = part.startZ() + part.travelZ() * s;
                double sx = part.sizeX();
                double sy = part.sizeY();
                double sz = part.sizeZ();
                if (part.extendToTop()) {
                    double stretch = Math.max(0.0, -part.travelY() * s);
                    double topY = part.startY() + part.sizeY() * 0.5;
                    sy = part.sizeY() + stretch;
                    cy = topY - sy * 0.5;
                }

                UvBox uv = resolveBlockUv(part.surface(), allowClientAtlasLookup);
                int light = (vi.working && part.emission() > 0.3f) ? LightTexture.FULL_BRIGHT : vi.packedLight;

                poseStack.pushPose();
                try {
                    poseStack.translate(cx, cy, cz);
                    applyEulerXYZ(
                        poseStack,
                        (float) (part.rotX() * u),
                        (float) (part.rotY() * u),
                        (float) (part.rotZ() * u)
                    );
                    PoseStack.Pose pose = poseStack.last();
                    drawTexturedBox(
                        blockVc, pose,
                        (float) (-sx * 0.5), (float) (-sy * 0.5), (float) (-sz * 0.5),
                        (float) (sx * 0.5), (float) (sy * 0.5), (float) (sz * 0.5),
                        uv, 0xFFFFFF, 1.0f, light
                    );
                    drew = true;
                } finally {
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
        return drew;
    }

    // ── Pass 2: Rotating Cube Cores (voxel_grid_8x8.png) ──

    private static boolean drawCubeFacesPass(PoseStack poseStack, VertexConsumer voxelVc, VisibleInstance vi) {
        MachineEffectSpec spec = vi.tc.spec;
        float stateOpacity = vi.working ? spec.workingParams().opacity() : spec.idleParams().opacity();
        boolean drew = false;
        pushLocalFrame(poseStack, vi);
        try {
            poseStack.pushPose();
            try {
                poseStack.translate(spec.offsetX(), spec.offsetY(), spec.offsetZ());
                var cubes = spec.rotatingCubes();
                for (int i = 0; i < cubes.size(); i++) {
                    RotatingCubeSpec cube = cubes.get(i);
                    String kind = cube.kind();
                    if (!"solid".equals(kind) && !"glass".equals(kind)) continue;

                    CubeMotion mot = vi.working ? cube.working() : cube.idle();
                    float baseAlpha = Mth.clamp(mot.alpha() * stateOpacity, 0.05f, 1.0f);
                    float alpha = "glass".equals(kind) ? baseAlpha * 0.34f : baseAlpha;
                    float rx = (float) (cube.tiltX() + lerpAngleDeg(vi.tc.prevCubeRx[i], vi.tc.currCubeRx[i], vi.partialTick));
                    float ry = (float) (cube.tiltY() + lerpAngleDeg(vi.tc.prevCubeRy[i], vi.tc.currCubeRy[i], vi.partialTick));
                    float rz = (float) (cube.tiltZ() + lerpAngleDeg(vi.tc.prevCubeRz[i], vi.tc.currCubeRz[i], vi.partialTick));
                    float half = (float) (cube.edge() * 0.5);

                    poseStack.pushPose();
                    try {
                        applyEulerXYZ(poseStack, rx, ry, rz);
                        drawTexturedBox(
                            voxelVc, poseStack.last(),
                            -half, -half, -half, half, half, half,
                            UvBox.FULL, cube.tintRgb(), alpha, LightTexture.FULL_BRIGHT
                        );
                        drew = true;
                    } finally {
                        poseStack.popPose();
                    }
                }
            } finally {
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
        return drew;
    }

    // ── Pass 3: Untextured Opaque Hex Moving Parts (debugQuads) ──

    private static boolean drawMachineSolidHexPartsPass(PoseStack poseStack, VertexConsumer solidVc, VisibleInstance vi) {
        boolean drew = false;
        pushLocalFrame(poseStack, vi);
        try {
            for (MovingPartSpec part : vi.tc.spec.movingParts()) {
                if (!vi.working && !part.visibleAtIdle()) continue;
                if (!part.surfaceIsHex() || isEnergyOnlyCurve(part.curve()) || part.emission() >= 0.7f) continue;

                double period = Math.abs(part.periodTicks()) > 1e-6 ? part.periodTicks() : 40.0;
                double u = vi.working ? MultiblockEffectsSpec.frac(vi.animTicks / period + part.phase()) : part.idlePhase();
                double s = MultiblockEffectsSpec.evalCurveS(part.curve(), u);

                double cx = part.startX() + part.travelX() * s;
                double cy = part.startY() + part.travelY() * s;
                double cz = part.startZ() + part.travelZ() * s;
                double sx = part.sizeX();
                double sy = part.sizeY();
                double sz = part.sizeZ();
                if (part.extendToTop()) {
                    double stretch = Math.max(0.0, -part.travelY() * s);
                    double topY = part.startY() + part.sizeY() * 0.5;
                    sy = part.sizeY() + stretch;
                    cy = topY - sy * 0.5;
                }

                poseStack.pushPose();
                try {
                    poseStack.translate(cx, cy, cz);
                    applyEulerXYZ(
                        poseStack,
                        (float) (part.rotX() * u),
                        (float) (part.rotY() * u),
                        (float) (part.rotZ() * u)
                    );
                    drawColorBox(
                        solidVc, poseStack.last().pose(),
                        (float) (-sx * 0.5), (float) (-sy * 0.5), (float) (-sz * 0.5),
                        (float) (sx * 0.5), (float) (sy * 0.5), (float) (sz * 0.5),
                        part.surfaceRgb(), 0.96f
                    );
                    drew = true;
                } finally {
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
        return drew;
    }

    // ── Pass 4a: Cube-Style Additive Glow (beams, cube wireframes/nodes, rings) ──

    private static boolean drawCubeGlowPass(PoseStack poseStack, VertexConsumer glowVc, VisibleInstance vi) {
        MachineEffectSpec spec = vi.tc.spec;
        float stateOpacity = vi.working ? spec.workingParams().opacity() : spec.idleParams().opacity();
        boolean drew = false;
        pushLocalFrame(poseStack, vi);
        try {
            if ((vi.working ? spec.workingParams().beams() : spec.idleParams().beams()) && !spec.beams().isEmpty()) {
                Matrix4f mat = poseStack.last().pose();
                for (BeamSpec b : spec.beams()) {
                    drawBeam(glowVc, mat, b, spec.colorAt(b.colorIndex()), 0.72f * stateOpacity);
                    drew = true;
                }
            }

            poseStack.pushPose();
            try {
                poseStack.translate(spec.offsetX(), spec.offsetY(), spec.offsetZ());

                var cubes = spec.rotatingCubes();
                for (int i = 0; i < cubes.size(); i++) {
                    RotatingCubeSpec cube = cubes.get(i);
                    CubeMotion mot = vi.working ? cube.working() : cube.idle();
                    float alpha = Mth.clamp(mot.alpha() * stateOpacity, 0.05f, 1.0f);
                    float rx = (float) (cube.tiltX() + lerpAngleDeg(vi.tc.prevCubeRx[i], vi.tc.currCubeRx[i], vi.partialTick));
                    float ry = (float) (cube.tiltY() + lerpAngleDeg(vi.tc.prevCubeRy[i], vi.tc.currCubeRy[i], vi.partialTick));
                    float rz = (float) (cube.tiltZ() + lerpAngleDeg(vi.tc.prevCubeRz[i], vi.tc.currCubeRz[i], vi.partialTick));
                    float half = (float) (cube.edge() * 0.5);
                    float lw = (float) Math.max(0.012, cube.lineWidth());

                    poseStack.pushPose();
                    try {
                        applyEulerXYZ(poseStack, rx, ry, rz);
                        Matrix4f mat = poseStack.last().pose();
                        String kind = cube.kind();
                        if ("solid".equals(kind)) {
                            drawCubeWireframeEdges(glowVc, mat, half * 1.005f, lw, spec.colorAt(0), alpha * 0.85f);
                        } else if ("glass".equals(kind)) {
                            drawCubeWireframeEdges(glowVc, mat, half, lw, cube.tintRgb(), alpha * 0.92f);
                        } else if ("orbit".equals(kind)) {
                            drawCubeWireframeEdges(glowVc, mat, half, lw, cube.tintRgb(), alpha * 0.85f);
                            drawCornerNodes(glowVc, mat, half, lw * 1.6f, spec.colorAt(0), alpha);
                        } else {
                            drawCubeWireframeEdges(glowVc, mat, half, lw, cube.tintRgb(), alpha);
                        }
                        drew = true;
                    } finally {
                        poseStack.popPose();
                    }
                }

                var rings = spec.rings();
                for (int i = 0; i < rings.size(); i++) {
                    RingSpec ring = rings.get(i);
                    double phase = Mth.lerp(vi.partialTick, vi.tc.prevRingPhase[i], vi.tc.currRingPhase[i]);
                    float spinDeg = (float) (phase * 360.0);
                    int rgb = spec.colorAt(i + 1);
                    poseStack.pushPose();
                    try {
                        poseStack.mulPose(Axis.ZP.rotationDegrees((float) ring.tiltZ()));
                        poseStack.mulPose(Axis.XP.rotationDegrees((float) ring.tiltX()));
                        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));
                        drawRing(glowVc, poseStack.last().pose(), (float) ring.radius(), (float) ring.width(), vi.segments, rgb, 0.78f * stateOpacity);
                        drew = true;
                    } finally {
                        poseStack.popPose();
                    }
                }
            } finally {
                poseStack.popPose();
            }
        } finally {
            poseStack.popPose();
        }
        return drew;
    }

    // ── Pass 4b: Machine-Style Additive Glow (beams, arcs, coils, pulses, curtains, working emissions) ──

    private static boolean drawMachineGlowPass(PoseStack poseStack, VertexConsumer glowVc, VisibleInstance vi) {
        MachineEffectSpec spec = vi.tc.spec;
        float stateOpacity = vi.working ? spec.workingParams().opacity() : spec.idleParams().opacity();
        boolean drew = false;
        pushLocalFrame(poseStack, vi);
        try {
            if ((vi.working ? spec.workingParams().beams() : spec.idleParams().beams()) && !spec.beams().isEmpty()) {
                Matrix4f mat = poseStack.last().pose();
                for (BeamSpec b : spec.beams()) {
                    drawBeam(glowVc, mat, b, spec.colorAt(b.colorIndex()), 0.65f * stateOpacity);
                    drew = true;
                }
            }

            for (MovingPartSpec part : spec.movingParts()) {
                if (!vi.working && !part.visibleAtIdle()) continue;
                String curve = part.curve();
                double period = Math.abs(part.periodTicks()) > 1e-6 ? part.periodTicks() : 40.0;
                double u = vi.working ? MultiblockEffectsSpec.frac(vi.animTicks / period + part.phase()) : part.idlePhase();
                double s = MultiblockEffectsSpec.evalCurveS(curve, u);

                if ("arc".equals(curve)) {
                    if (!vi.working) continue;
                    renderArcPart(poseStack, glowVc, part, s, vi.animTicks, vi.segments, stateOpacity);
                    drew = true;
                    continue;
                }
                if ("coil".equals(curve)) {
                    if (!vi.working) continue;
                    renderCoilPart(poseStack, glowVc, part, u, vi.segments, stateOpacity);
                    drew = true;
                    continue;
                }

                boolean drawCurtain = "curtain".equals(curve) && vi.working;
                boolean drawPulse = ("pulse".equals(curve) || (part.surfaceIsHex() && part.emission() >= 0.7f)) && vi.working;
                boolean drawEmitShell = !isEnergyOnlyCurve(curve) && vi.working && part.emission() > 0.05f;
                if (!drawCurtain && !drawPulse && !drawEmitShell) continue;

                double cx = part.startX() + part.travelX() * s;
                double cy = part.startY() + part.travelY() * s;
                double cz = part.startZ() + part.travelZ() * s;
                double sx = part.sizeX();
                double sy = part.sizeY();
                double sz = part.sizeZ();
                if (part.extendToTop()) {
                    double stretch = Math.max(0.0, -part.travelY() * s);
                    double topY = part.startY() + part.sizeY() * 0.5;
                    sy = part.sizeY() + stretch;
                    cy = topY - sy * 0.5;
                }

                poseStack.pushPose();
                try {
                    poseStack.translate(cx, cy, cz);
                    applyEulerXYZ(
                        poseStack,
                        (float) (part.rotX() * u),
                        (float) (part.rotY() * u),
                        (float) (part.rotZ() * u)
                    );
                    Matrix4f mat = poseStack.last().pose();
                    float hx = (float) (sx * 0.5);
                    float hy = (float) (sy * 0.5);
                    float hz = (float) (sz * 0.5);
                    if (drawCurtain) {
                        drawColorBox(glowVc, mat, -hx, -hy, -hz, hx, hy, hz, part.surfaceRgb(), 0.16f * stateOpacity);
                    } else if (drawPulse) {
                        drawColorBox(glowVc, mat, -hx, -hy, -hz, hx, hy, hz, part.surfaceRgb(), Mth.clamp(0.75f * stateOpacity, 0.1f, 0.95f));
                    } else {
                        drawColorBox(glowVc, mat, -hx * 1.02f, -hy * 1.02f, -hz * 1.02f, hx * 1.02f, hy * 1.02f, hz * 1.02f,
                            part.surfaceRgb(), Mth.clamp(part.emission() * 0.45f, 0.05f, 0.45f));
                    }
                    drew = true;
                } finally {
                    poseStack.popPose();
                }
            }
        } finally {
            poseStack.popPose();
        }
        return drew;
    }

    private static void renderArcPart(
        PoseStack poseStack,
        VertexConsumer glowVc,
        MovingPartSpec part,
        double s,
        double animTicks,
        int segments,
        float stateOpacity
    ) {
        double cx = part.startX() + part.travelX() * s;
        double cy = part.startY() + part.travelY() * s;
        double cz = part.startZ() + part.travelZ() * s;
        int samples = Math.min(80, Math.max(16, segments * 2));
        double spanX = part.sizeX();
        double halfSpan = spanX * 0.5;
        double thickness = Math.max(0.04, Math.min(0.12, part.sizeZ() * 0.14));
        Matrix4f mat = poseStack.last().pose();
        float alpha = Mth.clamp(0.85f * stateOpacity, 0.15f, 0.95f);

        double prevX = cx - halfSpan;
        double prevY = cy + MultiblockEffectsSpec.evalArcOffsetY(0.0, animTicks);
        for (int i = 1; i <= samples; i++) {
            double q = (double) i / samples;
            double nx = cx - halfSpan + spanX * q;
            double ny = cy + MultiblockEffectsSpec.evalArcOffsetY(q, animTicks);
            drawSegmentRibbon(glowVc, mat,
                (float) prevX, (float) prevY, (float) cz,
                (float) nx, (float) ny, (float) cz,
                (float) thickness, part.surfaceRgb(), alpha);
            prevX = nx;
            prevY = ny;
        }
    }

    private static void renderCoilPart(
        PoseStack poseStack,
        VertexConsumer glowVc,
        MovingPartSpec part,
        double u,
        int segments,
        float stateOpacity
    ) {
        double brightness = MultiblockEffectsSpec.evalCoilBrightness(u);
        float alpha = Mth.clamp((float) (brightness * stateOpacity), 0.08f, 0.98f);
        float rx = 2.2f;
        float ry = 1.31f;
        float w = (float) Math.max(0.04, Math.min(0.10, part.sizeZ() * 0.18));
        poseStack.pushPose();
        try {
            poseStack.translate(part.startX(), part.startY(), part.startZ());
            Matrix4f mat = poseStack.last().pose();
            int segs = Math.max(12, segments);
            for (int i = 0; i < segs; i++) {
                double a0 = (2.0 * Math.PI * i) / segs;
                double a1 = (2.0 * Math.PI * (i + 1)) / segs;
                float x0 = (float) (Math.cos(a0) * rx);
                float y0 = (float) (Math.sin(a0) * ry);
                float x1 = (float) (Math.cos(a1) * rx);
                float y1 = (float) (Math.sin(a1) * ry);
                drawSegmentRibbon(glowVc, mat, x0, y0, 0f, x1, y1, 0f, w, part.surfaceRgb(), alpha);
            }
        } finally {
            poseStack.popPose();
        }
    }

    // ── Block Atlas UV Lookup ──

    private static UvBox resolveBlockUv(String blockId, boolean allowClientAtlasLookup) {
        if (!allowClientAtlasLookup) {
            return UvBox.FULL;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getBlockRenderer() == null) return UvBox.FULL;
            ResourceLocation rl = ResourceLocation.tryParse(blockId);
            if (rl == null) return UvBox.FULL;
            Block block = BuiltInRegistries.BLOCK.getOptional(rl).orElse(Blocks.AIR);
            if (block == Blocks.AIR) return UvBox.FULL;
            TextureAtlasSprite sprite = mc.getBlockRenderer()
                .getBlockModel(block.defaultBlockState())
                .getParticleIcon(ModelData.EMPTY);
            if (sprite != null) {
                return new UvBox(sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1());
            }
        } catch (Throwable ignored) {
            // Headless or missing sprite fallback
        }
        return UvBox.FULL;
    }

    // ── Low-Level Depth-Tested Geometry Primitives ──

    private static void drawBeam(VertexConsumer vc, Matrix4f mat, BeamSpec b, int rgb, float alpha) {
        drawSegmentRibbon(
            vc, mat,
            (float) b.startX(), (float) b.startY(), (float) b.startZ(),
            (float) b.endX(), (float) b.endY(), (float) b.endZ(),
            (float) Math.max(0.015, b.width()),
            rgb, alpha
        );
    }

    private static void drawRing(
        VertexConsumer vc, Matrix4f mat, float radius, float width, int segments, int rgb, float alpha
    ) {
        int segs = Math.max(12, segments);
        float rIn = Math.max(0.01f, radius - width);
        float rOut = radius + width;
        float halfH = width * 0.7f;
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp((int) (alpha * 255f), 8, 255);

        for (int i = 0; i < segs; i++) {
            double a0 = (2.0 * Math.PI * i) / segs;
            double a1 = (2.0 * Math.PI * (i + 1)) / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            colorQuad(vc, mat, rIn * c0, halfH, rIn * s0, rOut * c0, halfH, rOut * s0,
                rOut * c1, halfH, rOut * s1, rIn * c1, halfH, rIn * s1, r, g, b, a);
            colorQuad(vc, mat, rIn * c1, -halfH, rIn * s1, rOut * c1, -halfH, rOut * s1,
                rOut * c0, -halfH, rOut * s0, rIn * c0, -halfH, rIn * s0, r, g, b, a);
            colorQuad(vc, mat, rOut * c0, -halfH, rOut * s0, rOut * c0, halfH, rOut * s0,
                rOut * c1, halfH, rOut * s1, rOut * c1, -halfH, rOut * s1, r, g, b, a);
        }
    }

    private static void drawCubeWireframeEdges(
        VertexConsumer vc, Matrix4f mat, float h, float w, int rgb, float alpha
    ) {
        float[][] corners = {
            {-h, -h, -h}, {h, -h, -h}, {h, h, -h}, {-h, h, -h},
            {-h, -h,  h}, {h, -h,  h}, {h, h,  h}, {-h, h,  h}
        };
        int[][] edges = {
            {0, 1}, {1, 2}, {2, 3}, {3, 0},
            {4, 5}, {5, 6}, {6, 7}, {7, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] e : edges) {
            float[] a = corners[e[0]];
            float[] b = corners[e[1]];
            drawSegmentRibbon(vc, mat, a[0], a[1], a[2], b[0], b[1], b[2], w, rgb, alpha);
        }
    }

    private static void drawCornerNodes(
        VertexConsumer vc, Matrix4f mat, float h, float rNode, int rgb, float alpha
    ) {
        float[] signs = {-1f, 1f};
        for (float sx : signs) {
            for (float sy : signs) {
                for (float sz : signs) {
                    float cx = sx * h, cy = sy * h, cz = sz * h;
                    drawColorBox(vc, mat, cx - rNode, cy - rNode, cz - rNode, cx + rNode, cy + rNode, cz + rNode, rgb, alpha);
                }
            }
        }
    }

    private static void drawSegmentRibbon(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float halfW, int rgb, float alpha
    ) {
        Vector3f dir = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
        if (dir.lengthSquared() < 1e-8f) return;
        dir.normalize();
        Vector3f ref = Math.abs(dir.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        Vector3f sideA = new Vector3f(dir).cross(ref).normalize().mul(halfW);
        Vector3f sideB = new Vector3f(dir).cross(sideA).normalize().mul(halfW);

        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp((int) (alpha * 255f), 8, 255);

        colorQuad(vc, mat,
            x0 - sideA.x, y0 - sideA.y, z0 - sideA.z,
            x0 + sideA.x, y0 + sideA.y, z0 + sideA.z,
            x1 + sideA.x, y1 + sideA.y, z1 + sideA.z,
            x1 - sideA.x, y1 - sideA.y, z1 - sideA.z, r, g, b, a);
        colorQuad(vc, mat,
            x0 - sideB.x, y0 - sideB.y, z0 - sideB.z,
            x0 + sideB.x, y0 + sideB.y, z0 + sideB.z,
            x1 + sideB.x, y1 + sideB.y, z1 + sideB.z,
            x1 - sideB.x, y1 - sideB.y, z1 - sideB.z, r, g, b, a);
    }

    private static void drawTexturedBox(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        UvBox uv, int rgb, float alpha, int packedLight
    ) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp((int) (alpha * 255f), 8, 255);

        int rt = Math.min(255, (int) (r * 1.0f)), gt = Math.min(255, (int) (g * 1.0f)), bt = Math.min(255, (int) (b * 1.0f));
        int rb = (int) (r * 0.72f), gb = (int) (g * 0.72f), bb = (int) (b * 0.72f);
        int rx = (int) (r * 0.86f), gx = (int) (g * 0.86f), bx = (int) (b * 0.86f);
        int rz = (int) (r * 0.93f), gz = (int) (g * 0.93f), bz = (int) (b * 0.93f);

        // +Y top
        texQuad(vc, pose, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, uv, rt, gt, bt, a, packedLight, 0f, 1f, 0f);
        // -Y bottom
        texQuad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, uv, rb, gb, bb, a, packedLight, 0f, -1f, 0f);
        // -Z north
        texQuad(vc, pose, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, uv, rz, gz, bz, a, packedLight, 0f, 0f, -1f);
        // +Z south
        texQuad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, uv, rz, gz, bz, a, packedLight, 0f, 0f, 1f);
        // -X west
        texQuad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uv, rx, gx, bx, a, packedLight, -1f, 0f, 0f);
        // +X east
        texQuad(vc, pose, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, uv, rx, gx, bx, a, packedLight, 1f, 0f, 0f);
    }

    private static void texQuad(
        VertexConsumer vc, PoseStack.Pose pose,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        UvBox uv, int r, int g, int b, int a, int light,
        float nx, float ny, float nz
    ) {
        Matrix4f mat = pose.pose();
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(uv.u0, uv.v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(uv.u0, uv.v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(uv.u1, uv.v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(uv.u1, uv.v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void drawColorBox(
        VertexConsumer vc, Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        int rgb, float alpha
    ) {
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Mth.clamp((int) (alpha * 255f), 8, 255);

        int rt = Math.min(255, (int) (r * 1.05f)), gt = Math.min(255, (int) (g * 1.05f)), bt = Math.min(255, (int) (b * 1.05f));
        int rb = (int) (r * 0.72f), gb = (int) (g * 0.72f), bb = (int) (b * 0.72f);
        int rx = (int) (r * 0.86f), gx = (int) (g * 0.86f), bx = (int) (b * 0.86f);
        int rz = (int) (r * 0.93f), gz = (int) (g * 0.93f), bz = (int) (b * 0.93f);

        colorQuad(vc, mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, rt, gt, bt, a);
        colorQuad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, rb, gb, bb, a);
        colorQuad(vc, mat, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, rz, gz, bz, a);
        colorQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, rz, gz, bz, a);
        colorQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, rx, gx, bx, a);
        colorQuad(vc, mat, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, rx, gx, bx, a);
    }

    private static void colorQuad(
        VertexConsumer vc, Matrix4f mat,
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

    private static void spawnAmbientParticles(Level level, Vec3 center, MachineEffectSpec spec, int count) {
        ParticleOptions pOpt = switch (spec.particleType()) {
            case "flour" -> ParticleTypes.CLOUD;
            case "steam" -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
            case "ink" -> ParticleTypes.ENCHANT;
            default -> ParticleTypes.END_ROD;
        };
        double spread = Math.max(0.35, spec.radius() > 0.0 ? spec.radius() * 0.65 : spec.particleTravel());
        var rand = level.random;
        for (int i = 0; i < count; i++) {
            double ox = (rand.nextDouble() - 0.5) * 2.0 * spread;
            double oy = (rand.nextDouble() - 0.5) * 2.0 * spread;
            double oz = (rand.nextDouble() - 0.5) * 2.0 * spread;
            level.addParticle(
                pOpt,
                center.x + ox, center.y + oy, center.z + oz,
                (rand.nextDouble() - 0.5) * 0.02,
                0.015 + rand.nextDouble() * 0.02,
                (rand.nextDouble() - 0.5) * 0.02
            );
        }
    }

    private static double wrapDeg(double deg) {
        double r = deg % 360.0;
        return r < 0.0 ? r + 360.0 : r;
    }

    private static double lerpAngleDeg(double prev, double curr, float pt) {
        double delta = curr - prev;
        if (delta > 180.0) delta -= 360.0;
        if (delta < -180.0) delta += 360.0;
        return prev + delta * pt;
    }
}
