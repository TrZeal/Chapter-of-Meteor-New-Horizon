package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.nailong.NailongControllerManager;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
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
 * Discovers loaded Nailong multiblock controllers on the client (since MBD2's
 * {@code MachineOnLoadEvent}/{@code MachineTickEvent} fire server-side only) and
 * renders a dense organic golden vascular web strictly confined inside the real
 * hollow belly cavity (zero wall bleed-through on thin concave shells), driven by
 * a crisp cardiac Lub-DUB heartbeat core wrap whenever a Nailong core is formed
 * and {@code "working"}.
 */
@OnlyIn(Dist.CLIENT)
public final class NailongBellyBeamRenderer {
    private static final double MAX_RENDER_DIST_SQ = 72.0 * 72.0;
    private static final int CHUNK_SCAN_RADIUS = 5;
    private static final int CHUNK_SCAN_INTERVAL = 10;

    private static final int MAIN_SEGMENTS = 12;
    private static final int BRANCH_SEGMENTS = 7;
    private static final int BRIDGE_SEGMENTS = 6;

    private static final int EXTRA_FIB_RAYS = 48;
    private static final int MAX_MAIN_ARTERIES = 42;
    private static final double MIN_ANCHOR_SPACING_SQ = 2.1 * 2.1;
    private static final double RAY_STEP = 0.20;
    private static final double WALL_RETRACT = 0.10;

    private static final float[] BRANCH_MERGE_TS = {0.22f, 0.42f, 0.62f};
    private static final int MAX_CROSS_BRIDGES = 32;
    private static final double BRIDGE_MIN_DIST = 3.2;
    private static final double BRIDGE_MAX_DIST = 8.8;

    /** Cardiac double-beat cycle duration in seconds (~65 BPM, Lub-DUB + flat diastolic rest). */
    private static final double BEAT_PERIOD = 0.92;

    private static boolean initialized = false;
    private static int clientTickCounter = 0;

    /** Cached strictly-contained vascular topology per controller position: zero raycasts/block reads per frame. */
    private static final Map<BlockPos, CachedVascularLayout> LAYOUT_CACHE = new HashMap<>();

    private record ArteryCurve(
        Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
        Vec3 sideA,
        boolean isPrimary,
        int index
    ) {}

    private record CapillaryCurve(
        int parentIndex,
        float mergeT,
        Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3
    ) {}

    private record BridgeCurve(
        float avgT,
        Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3
    ) {}

    private record CachedVascularLayout(
        Direction front,
        ResourceLocation kindId,
        ArteryCurve[] arteries,
        CapillaryCurve[] capillaries,
        BridgeCurve[] bridges
    ) {}

    private NailongBellyBeamRenderer() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(NailongBellyBeamRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(NailongBellyBeamRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            NailongControllerManager.clearClientTracked();
            LAYOUT_CACHE.clear();
            clientTickCounter = 0;
        });
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level clientLevel = mc.level;
        if (clientLevel == null || mc.player == null) return;

        if ((clientTickCounter++ % CHUNK_SCAN_INTERVAL) != 0) return;

        // Prune unloaded / invalid tracked controllers
        var it = NailongControllerManager.clientTrackedMachines().iterator();
        while (it.hasNext()) {
            MBDMultiblockMachine mb = it.next();
            if (mb == null || mb.getLevel() != clientLevel || mb.isInValid() || !clientLevel.isLoaded(mb.getPos())) {
                if (mb != null) LAYOUT_CACHE.remove(mb.getPos());
                it.remove();
            }
        }

        // Discover all Nailong controllers in loaded chunks within ±5 chunks of the player
        ChunkPos centerChunk = mc.player.chunkPosition();
        var chunkSource = clientLevel.getChunkSource();
        for (int dz = -CHUNK_SCAN_RADIUS; dz <= CHUNK_SCAN_RADIUS; dz++) {
            for (int dx = -CHUNK_SCAN_RADIUS; dx <= CHUNK_SCAN_RADIUS; dx++) {
                LevelChunk chunk = chunkSource.getChunkNow(centerChunk.x + dx, centerChunk.z + dz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof IMachineBlockEntity mbe
                        && mbe.getMetaMachine() instanceof MBDMultiblockMachine mb
                        && NailongControllerManager.isNailongMachine(mb)) {
                        NailongControllerManager.trackClientMachine(mb);
                    }
                }
            }
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        Level clientLevel = mc.level;
        if (clientLevel == null) return;

        var machines = NailongControllerManager.clientTrackedMachines();
        if (machines.isEmpty()) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        double timeSec = Util.getMillis() * 0.001;

        boolean drewAny = false;
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        VertexConsumer solidVc = null;
        VertexConsumer glowVc = null;
        Matrix4f mat = poseStack.last().pose();

        var it = machines.iterator();
        while (it.hasNext()) {
            MBDMultiblockMachine mb = it.next();
            if (mb == null || mb.getLevel() != clientLevel || mb.isInValid() || !clientLevel.isLoaded(mb.getPos())) {
                if (mb != null) LAYOUT_CACHE.remove(mb.getPos());
                it.remove();
                continue;
            }
            if (!mb.isFormed() || mb.getMachineState() == null || !"working".equals(mb.getMachineState().name())) {
                continue;
            }

            BlockPos ctrlPos = mb.getPos();
            double cx = ctrlPos.getX() + 0.5;
            double cy = ctrlPos.getY() + 0.5;
            double cz = ctrlPos.getZ() + 0.5;
            if (camPos.distanceToSqr(cx, cy, cz) > MAX_RENDER_DIST_SQ) continue;

            if (solidVc == null) {
                solidVc = bufferSource.getBuffer(RenderType.debugQuads());
                glowVc = bufferSource.getBuffer(RenderType.lightning());
            }

            ResourceLocation kindId = mb.getDefinition().id();
            int[][] tethers = NailongControllerManager.tethersForKind(kindId);
            Direction front = mb.getFrontFacing().orElse(Direction.NORTH);
            if (!front.getAxis().isHorizontal()) front = Direction.NORTH;
            Direction left = front.getCounterClockWise();

            CachedVascularLayout layout = getOrBuildLayout(clientLevel, ctrlPos, front, left, kindId, tethers);
            renderVascularNetwork(solidVc, glowVc, mat, ctrlPos, layout, timeSec);
            drewAny = true;
        }

        poseStack.popPose();
        if (drewAny) {
            bufferSource.endBatch(RenderType.debugQuads());
            bufferSource.endBatch(RenderType.lightning());
        }
    }

    // ── Strict Hollow-Belly Cavity BFS & Containment Geometry (Cached Once) ──

    private static int[] cavityLocalBounds(ResourceLocation kindId) {
        return NailongControllerManager.cavityLocalBounds(kindId);
    }

    private static boolean isCavityPassable(BlockState st) {
        if (st.isAir()) return true;
        return st.is(Blocks.LIGHT) && !st.getValue(LightBlock.WATERLOGGED);
    }

    private static boolean isSolidShell(BlockState st) {
        return !st.isAir() && !st.is(Blocks.LIGHT);
    }

    private static int highestSolidYInColumn(
        Level level,
        int wx,
        int wz,
        int minY,
        int maxY,
        Map<Long, Integer> cache
    ) {
        long key = (((long) wx) << 32) | (wz & 0xFFFFFFFFL);
        Integer cached = cache.get(key);
        if (cached != null) return cached;

        int topSolid = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int yMax = Math.min(level.getMaxBuildHeight() - 1, maxY);
        int yMin = Math.max(level.getMinBuildHeight(), minY);
        for (int y = yMax; y >= yMin; y--) {
            cursor.set(wx, y, wz);
            if (!level.isLoaded(cursor)) continue;
            if (isSolidShell(level.getBlockState(cursor))) {
                topSolid = y;
                break;
            }
        }
        cache.put(key, topSolid);
        return topSolid;
    }

    private static Set<BlockPos> collectBellyInterior(
        Level level,
        BlockPos ctrlPos,
        Direction front,
        Direction left,
        ResourceLocation kindId
    ) {
        int[] b = cavityLocalBounds(kindId);
        int minL = b[0], maxL = b[1];
        int minDy = b[2], maxDy = b[3];
        int minF = b[4], maxF = b[5];

        int cx = ctrlPos.getX();
        int cy = ctrlPos.getY();
        int cz = ctrlPos.getZ();
        int minScanY = cy + minDy;
        int maxRoofY = cy + maxDy;

        Map<Long, Integer> roofCache = new HashMap<>();
        Set<BlockPos> cavity = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();

        for (Direction dir : Direction.values()) {
            tryEnqueueCavity(
                level, ctrlPos.relative(dir), cx, cy, cz, left, front,
                minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue
            );
        }
        if (queue.isEmpty()) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        tryEnqueueCavity(
                            level, ctrlPos.offset(dx, dy, dz), cx, cy, cz, left, front,
                            minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue
                        );
                    }
                }
            }
        }

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.values()) {
                tryEnqueueCavity(
                    level, cur.relative(dir), cx, cy, cz, left, front,
                    minL, maxL, minDy, maxDy, minF, maxF, minScanY, maxRoofY, roofCache, cavity, queue
                );
            }
        }
        return cavity;
    }

    private static void tryEnqueueCavity(
        Level level,
        BlockPos pos,
        int cx, int cy, int cz,
        Direction left, Direction front,
        int minL, int maxL, int minDy, int maxDy, int minF, int maxF,
        int minScanY, int maxRoofY,
        Map<Long, Integer> roofCache,
        Set<BlockPos> cavity,
        Deque<BlockPos> queue
    ) {
        if (cavity.contains(pos)) return;
        int rx = pos.getX() - cx;
        int ry = pos.getY() - cy;
        int rz = pos.getZ() - cz;
        if (ry < minDy || ry > maxDy) return;
        int localL = rx * left.getStepX() + rz * left.getStepZ();
        if (localL < minL || localL > maxL) return;
        int localF = rx * front.getStepX() + rz * front.getStepZ();
        if (localF < minF || localF > maxF) return;
        if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()) return;
        if (!level.isLoaded(pos)) return;
        if (!isCavityPassable(level.getBlockState(pos))) return;

        int roofY = highestSolidYInColumn(level, pos.getX(), pos.getZ(), minScanY, maxRoofY, roofCache);
        if (roofY <= pos.getY()) return;

        BlockPos imm = pos.immutable();
        cavity.add(imm);
        queue.add(imm);
    }

    /**
     * Marches from {@code origin} along unit vector {@code dir} in fine 0.20-block steps.
     * Every step must remain strictly inside {@code interiorCavity} (or {@code ctrlPos}).
     * When the first solid shell block is hit directly from an interior cavity step,
     * returns the last interior cavity position retracted by {@link #WALL_RETRACT} blocks
     * so vessels never poke through 1-block-thick walls. Exits into outdoor air return {@code null}.
     */
    private static Vec3 raycastInsideCavity(
        Level level,
        Vec3 origin,
        Vec3 dir,
        BlockPos ctrlPos,
        Set<BlockPos> cavity,
        double minDist,
        double maxDist
    ) {
        Vec3 lastInside = null;
        boolean steppedInCavity = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (double t = RAY_STEP; t <= maxDist; t += RAY_STEP) {
            Vec3 p = origin.add(dir.scale(t));
            int bx = (int) Math.floor(p.x);
            int by = (int) Math.floor(p.y);
            int bz = (int) Math.floor(p.z);
            cursor.set(bx, by, bz);

            if (cursor.equals(ctrlPos)) {
                continue;
            }
            if (cavity.contains(cursor)) {
                steppedInCavity = true;
                lastInside = p;
                continue;
            }

            if (!level.isLoaded(cursor)) return null;
            BlockState st = level.getBlockState(cursor);
            if (isSolidShell(st) && steppedInCavity && lastInside != null && t >= minDist) {
                Vec3 retracted = lastInside.subtract(dir.scale(WALL_RETRACT));
                BlockPos rPos = BlockPos.containing(retracted);
                if (cavity.contains(rPos)) {
                    return retracted;
                }
                return lastInside;
            }
            // Ray exited the interior cavity without hitting a real inner wall (e.g. rear archway)
            return null;
        }
        return null;
    }

    /**
     * Verifies every sample point along a cubic Bezier curve — plus a safety margin envelope
     * around interior mid-points — lies strictly inside {@code interiorCavity} (or {@code ctrlPos}).
     */
    private static boolean isCurveStrictlyInside(
        Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
        int samples,
        float margin,
        BlockPos ctrlPos,
        Set<BlockPos> cavity
    ) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int s = 0; s <= samples; s++) {
            float u = s / (float) samples;
            Vec3 pt = evalCubicBezier(p0, p1, p2, p3, u);
            cursor.set((int) Math.floor(pt.x), (int) Math.floor(pt.y), (int) Math.floor(pt.z));
            if (!cursor.equals(ctrlPos) && !cavity.contains(cursor)) {
                return false;
            }
            // Enforce radial safety clearance on inner body segments so tube radius never bleeds through 1-block shells
            if (margin > 0.0f && s >= 2 && s <= samples - 2 && !cursor.equals(ctrlPos)) {
                if (!isPointInCavityOrCtrl(pt.x + margin, pt.y, pt.z, ctrlPos, cavity, cursor)
                    || !isPointInCavityOrCtrl(pt.x - margin, pt.y, pt.z, ctrlPos, cavity, cursor)
                    || !isPointInCavityOrCtrl(pt.x, pt.y + margin, pt.z, ctrlPos, cavity, cursor)
                    || !isPointInCavityOrCtrl(pt.x, pt.y - margin, pt.z, ctrlPos, cavity, cursor)
                    || !isPointInCavityOrCtrl(pt.x, pt.y, pt.z + margin, ctrlPos, cavity, cursor)
                    || !isPointInCavityOrCtrl(pt.x, pt.y, pt.z - margin, ctrlPos, cavity, cursor)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isPointInCavityOrCtrl(
        double x, double y, double z,
        BlockPos ctrlPos,
        Set<BlockPos> cavity,
        BlockPos.MutableBlockPos cursor
    ) {
        cursor.set((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return cursor.equals(ctrlPos) || cavity.contains(cursor);
    }

    private static CachedVascularLayout getOrBuildLayout(
        Level level,
        BlockPos ctrlPos,
        Direction front,
        Direction left,
        ResourceLocation kindId,
        int[][] baseTethers
    ) {
        CachedVascularLayout existing = LAYOUT_CACHE.get(ctrlPos);
        if (existing != null && existing.front == front && java.util.Objects.equals(existing.kindId, kindId)) {
            return existing;
        }

        Set<BlockPos> cavity = collectBellyInterior(level, ctrlPos, front, left, kindId);
        Vec3 coreCenter = new Vec3(ctrlPos.getX() + 0.5, ctrlPos.getY() + 0.5, ctrlPos.getZ() + 0.5);
        Vec3 backDir = new Vec3(-front.getStepX(), 0.0, -front.getStepZ());

        // 1. Raycast 16 canonical directions + 48 Fibonacci-sphere directions strictly inside interiorCavity
        List<Vec3> candidateDirs = new ArrayList<>(baseTethers.length + EXTRA_FIB_RAYS);
        for (int[] t : baseTethers) {
            Vec3 d = new Vec3(
                left.getStepX() * t[0] + front.getStepX() * t[2],
                t[1],
                left.getStepZ() * t[0] + front.getStepZ() * t[2]
            );
            if (d.lengthSqr() > 1e-4) candidateDirs.add(d.normalize());
        }
        double goldenAngle = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int k = 0; k < EXTRA_FIB_RAYS; k++) {
            double y = 1.0 - (2.0 * (k + 0.5) / EXTRA_FIB_RAYS);
            double rad = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double theta = goldenAngle * k;
            Vec3 rayDir = new Vec3(Math.cos(theta) * rad, y, Math.sin(theta) * rad);
            if (rayDir.dot(backDir) > 0.68 && Math.abs(rayDir.y) < 0.38) continue;
            candidateDirs.add(rayDir);
        }

        List<Vec3> acceptedAnchors = new ArrayList<>(MAX_MAIN_ARTERIES);
        List<ArteryCurve> arteries = new ArrayList<>(MAX_MAIN_ARTERIES);
        double[] curveScales = {1.0, 0.5, 0.25, 0.0};

        for (int idx = 0; idx < candidateDirs.size() && arteries.size() < MAX_MAIN_ARTERIES; idx++) {
            Vec3 dir = candidateDirs.get(idx);
            double minDist = (idx < baseTethers.length) ? 1.5 : 2.0;
            Vec3 hit = raycastInsideCavity(level, coreCenter, dir, ctrlPos, cavity, minDist, 24.0);
            if (hit == null) continue;
            if (isTooCloseToExisting(hit, acceptedAnchors)) continue;

            ArteryCurve curve = buildValidatedArtery(
                hit, coreCenter, ctrlPos, cavity, arteries.size(), idx < baseTethers.length, curveScales
            );
            if (curve != null) {
                acceptedAnchors.add(hit);
                arteries.add(curve);
            }
        }

        // 2. Build up to 3 strictly-contained branching capillaries per artery by raycasting from interior merge points
        List<CapillaryCurve> capillaries = new ArrayList<>(arteries.size() * 3);
        double[] yawSpreadDeg = {-36.0, 36.0, 0.0, -52.0, 52.0};
        double[] pitchSpreadDeg = {22.0, -22.0, 38.0, -34.0, 14.0};

        for (int i = 0; i < arteries.size(); i++) {
            ArteryCurve a = arteries.get(i);
            Vec3 upBasis = Math.abs(a.p0.subtract(coreCenter).normalize().y) < 0.90
                ? new Vec3(0.0, 1.0, 0.0)
                : new Vec3(1.0, 0.0, 0.0);

            for (int b = 0; b < BRANCH_MERGE_TS.length; b++) {
                float mt = BRANCH_MERGE_TS[b];
                Vec3 mergePt = evalCubicBezier(a.p0, a.p1, a.p2, a.p3, mt);
                Vec3 mergeTan = evalCubicBezierTangent(a.p0, a.p1, a.p2, a.p3, mt);
                Vec3 towardWall = a.p0.subtract(mergePt);
                if (towardWall.lengthSqr() < 0.16) continue;
                Vec3 baseOut = towardWall.normalize();

                Vec3 tan1 = baseOut.cross(upBasis);
                if (tan1.lengthSqr() < 1e-4) tan1 = baseOut.cross(new Vec3(1.0, 0.0, 0.0));
                tan1 = tan1.normalize();
                Vec3 tan2 = baseOut.cross(tan1).normalize();

                CapillaryCurve builtCap = null;
                for (int attempt = 0; attempt < 4 && builtCap == null; attempt++) {
                    int perm = (b + attempt + (i % 3)) % yawSpreadDeg.length;
                    double yaw = Math.toRadians(yawSpreadDeg[perm] + ((i * 7 + b * 11) % 9 - 4) * 2.5);
                    double pitch = Math.toRadians(pitchSpreadDeg[(perm + b) % pitchSpreadDeg.length]);

                    Vec3 rayDir = baseOut.scale(Math.cos(yaw) * Math.cos(pitch))
                        .add(tan1.scale(Math.sin(yaw) * Math.cos(pitch)))
                        .add(tan2.scale(Math.sin(pitch)))
                        .normalize();

                    Vec3 capRoot = raycastInsideCavity(level, mergePt, rayDir, ctrlPos, cavity, 1.3, 8.5);
                    if (capRoot == null) continue;
                    if (capRoot.distanceToSqr(a.p0) < 1.1 * 1.1) continue;

                    double bDist = mergePt.distanceTo(capRoot);
                    Vec3 bDir = mergePt.subtract(capRoot).scale(1.0 / bDist);

                    for (double sc : curveScales) {
                        Vec3 bp1 = capRoot.add(bDir.scale(bDist * 0.34))
                            .add(0.0, -Math.min(0.32, bDist * 0.07) * sc, 0.0)
                            .add(a.sideA.scale((b - 1) * 0.18 * sc));
                        Vec3 bp2 = mergePt.subtract(mergeTan.scale(Math.min(0.95, bDist * 0.32) * Math.max(0.25, sc)));

                        if (isCurveStrictlyInside(capRoot, bp1, bp2, mergePt, 12, 0.08f, ctrlPos, cavity)) {
                            builtCap = new CapillaryCurve(i, mt, capRoot, bp1, bp2, mergePt);
                            break;
                        }
                    }
                }
                if (builtCap != null) {
                    capillaries.add(builtCap);
                }
            }
        }

        // 3. Build strictly-contained inter-artery anastomoses (cross-bridges); discard any that touch shell
        List<double[]> candidatePairs = new ArrayList<>();
        for (int i = 0; i < arteries.size(); i++) {
            for (int j = i + 1; j < arteries.size(); j++) {
                double d = arteries.get(i).p0.distanceTo(arteries.get(j).p0);
                if (d >= BRIDGE_MIN_DIST && d <= BRIDGE_MAX_DIST) {
                    candidatePairs.add(new double[]{i, j, d});
                }
            }
        }
        candidatePairs.sort(Comparator.comparingDouble(arr -> arr[2]));

        int[] degree = new int[arteries.size()];
        List<BridgeCurve> bridges = new ArrayList<>(MAX_CROSS_BRIDGES);
        for (double[] pair : candidatePairs) {
            if (bridges.size() >= MAX_CROSS_BRIDGES) break;
            int aIdx = (int) pair[0];
            int bIdx = (int) pair[1];
            if (degree[aIdx] >= 2 || degree[bIdx] >= 2) continue;

            ArteryCurve a = arteries.get(aIdx);
            ArteryCurve b = arteries.get(bIdx);
            float tA = 0.24f + ((aIdx * 5 + bIdx * 3) % 5) * 0.04f;
            float tB = 0.24f + ((aIdx * 3 + bIdx * 7) % 5) * 0.04f;
            Vec3 pA = evalCubicBezier(a.p0, a.p1, a.p2, a.p3, tA);
            Vec3 pB = evalCubicBezier(b.p0, b.p1, b.p2, b.p3, tB);
            double span = pA.distanceTo(pB);
            if (span < 0.7 || span > 9.5) continue;

            Vec3 mid = pA.add(pB).scale(0.5);
            Vec3 toCore = coreCenter.subtract(mid);
            Vec3 inDir = toCore.lengthSqr() > 1e-4 ? toCore.normalize() : new Vec3(0.0, 1.0, 0.0);
            float baseBow = 0.22f + ((aIdx * 7 + bIdx) % 4) * 0.08f;

            // Try curving gently inward toward coreCenter so bridges hug concave cavities without clipping walls
            double[][] bridgeTries = {
                { baseBow, 0.08 },
                { baseBow * 0.5, 0.35 },
                { 0.0, 0.75 },
                { 0.0, 1.35 }
            };
            BridgeCurve validBridge = null;
            for (double[] tr : bridgeTries) {
                double pull = tr[0] + tr[1];
                Vec3 c1 = pA.lerp(pB, 0.33).add(inDir.scale(pull)).add(0.0, -0.10, 0.0);
                Vec3 c2 = pA.lerp(pB, 0.67).add(inDir.scale(pull)).add(0.0, -0.10, 0.0);
                if (isCurveStrictlyInside(pA, c1, c2, pB, 12, 0.08f, ctrlPos, cavity)) {
                    validBridge = new BridgeCurve(0.5f * (tA + tB), pA, c1, c2, pB);
                    break;
                }
            }
            if (validBridge != null) {
                degree[aIdx]++;
                degree[bIdx]++;
                bridges.add(validBridge);
            }
        }

        CachedVascularLayout built = new CachedVascularLayout(
            front,
            kindId,
            arteries.toArray(new ArteryCurve[0]),
            capillaries.toArray(new CapillaryCurve[0]),
            bridges.toArray(new BridgeCurve[0])
        );
        // Only cache once chunks are loaded and a real cavity was found
        if (cavity.size() >= 20 && !arteries.isEmpty()) {
            LAYOUT_CACHE.put(ctrlPos.immutable(), built);
        }
        return built;
    }

    private static ArteryCurve buildValidatedArtery(
        Vec3 p0,
        Vec3 coreCenter,
        BlockPos ctrlPos,
        Set<BlockPos> cavity,
        int index,
        boolean canonical,
        double[] curveScales
    ) {
        Vec3 wallToCore = coreCenter.subtract(p0);
        double dist = wallToCore.length();
        if (dist < 0.75) return null;
        Vec3 dir = wallToCore.scale(1.0 / dist);

        Vec3 radialOut = dir.scale(-1.0);
        Vec3 p3 = coreCenter;

        Vec3 upRef = Math.abs(dir.y) < 0.90 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
        Vec3 sideA = dir.cross(upRef).normalize();
        Vec3 sideB = dir.cross(sideA).normalize();

        double curlSign = ((index & 1) == 0) ? 1.0 : -1.0;
        double baseSag = Math.min(1.15, dist * 0.095) * (dir.y > 0.35 ? 0.45 : 1.0);
        double baseCurl = Math.min(0.68, dist * 0.06);
        double baseSideB = ((index % 3) - 1) * 0.18;

        for (double sc : curveScales) {
            Vec3 p1 = p0.add(dir.scale(dist * 0.32))
                .add(0.0, -baseSag * 0.75 * sc, 0.0)
                .add(sideA.scale(curlSign * baseCurl * sc))
                .add(sideB.scale(baseSideB * sc));

            Vec3 p2 = coreCenter.add(radialOut.scale(Math.min(1.65, dist * 0.28) * Math.max(0.25, sc)))
                .add(0.0, -baseSag * 0.35 * sc, 0.0)
                .add(sideA.scale(-curlSign * baseCurl * 0.55 * sc))
                .add(sideB.scale(-baseSideB * 0.65 * sc));

            if (isCurveStrictlyInside(p0, p1, p2, p3, 18, 0.14f, ctrlPos, cavity)) {
                boolean isPrimary = canonical || ((index & 1) == 0);
                return new ArteryCurve(p0, p1, p2, p3, sideA, isPrimary, index);
            }
        }
        return null;
    }

    private static boolean isTooCloseToExisting(Vec3 candidate, List<Vec3> existing) {
        for (Vec3 p : existing) {
            if (candidate.distanceToSqr(p) < MIN_ANCHOR_SPACING_SQ) return true;
        }
        return false;
    }

    /**
     * Authentic cardiac double-beat envelope (Lub-DUB contraction + strictly flat 0.0 diastolic rest).
     * <ul>
     *   <li>LUB {@code [0.000, 0.095]}: rapid rise to 0.62 over 0.022, crisp snap recoil</li>
     *   <li>DUB {@code [0.135, 0.275]}: explosive ventricular peak to 1.00 over 0.025, sharp recoil</li>
     *   <li>Diastole {@code [0.275, 1.000)}: strictly 0.0 (stillness until next double-thump)</li>
     * </ul>
     */
    private static float cardiacBeatEnvelope(float p) {
        if (p < 0.095f) {
            if (p < 0.022f) {
                float u = p / 0.022f;
                float inv = 1.0f - u;
                return 0.62f * (1.0f - inv * inv * inv);
            }
            float d = (p - 0.022f) / 0.073f;
            float decay = (float) Math.pow(1.0f - d, 2.2);
            return 0.62f * decay;
        }
        if (p >= 0.135f && p < 0.275f) {
            if (p < 0.160f) {
                float u = (p - 0.135f) / 0.025f;
                float inv = 1.0f - u;
                return 1.00f * (1.0f - inv * inv * inv);
            }
            float d = (p - 0.160f) / 0.115f;
            float decay = (float) Math.pow(1.0f - d, 2.4);
            return 1.00f * decay;
        }
        return 0.0f;
    }

    private static void renderVascularNetwork(
        VertexConsumer solidVc,
        VertexConsumer glowVc,
        Matrix4f mat,
        BlockPos ctrlPos,
        CachedVascularLayout layout,
        double timeSec
    ) {
        double cx = ctrlPos.getX() + 0.5;
        double cy = ctrlPos.getY() + 0.5;
        double cz = ctrlPos.getZ() + 0.5;

        float beatPhase = (float) ((timeSec % BEAT_PERIOD) / BEAT_PERIOD);
        float beat = cardiacBeatEnvelope(beatPhase);

        // 1. Crisp Lub-DUB cardiac heartbeat wrap + dual expanding shockwave shells around core block
        drawCoreHeartbeat(solidVc, glowVc, mat, cx, cy, cz, beatPhase, beat);

        Vec3[] mainPts = new Vec3[MAIN_SEGMENTS + 1];
        float[] mainRad = new float[MAIN_SEGMENTS + 1];
        float[] mainPulse = new float[MAIN_SEGMENTS + 1];

        Vec3[] branchPts = new Vec3[BRANCH_SEGMENTS + 1];
        float[] branchRad = new float[BRANCH_SEGMENTS + 1];
        float[] branchPulse = new float[BRANCH_SEGMENTS + 1];

        Vec3[] bridgePts = new Vec3[BRIDGE_SEGMENTS + 1];
        float[] bridgeRad = new float[BRIDGE_SEGMENTS + 1];
        float[] bridgePulse = new float[BRIDGE_SEGMENTS + 1];

        // Outward systolic pressure waves launched from core (u=1) -> belly wall (u=0) on LUB & DUB
        float lubWaveU = (beatPhase >= 0.015f && beatPhase < 0.52f)
            ? 1.0f - (beatPhase - 0.015f) / 0.505f
            : -1.0f;
        float dubWaveU = (beatPhase >= 0.145f && beatPhase < 0.86f)
            ? 1.0f - (beatPhase - 0.145f) / 0.715f
            : -1.0f;

        // 2. Render strictly-contained main arteries (tiny bounded cardiac jolt <= 0.045 blocks near core)
        for (ArteryCurve a : layout.arteries) {
            double curlSign = ((a.index & 1) == 0) ? 1.0 : -1.0;
            Vec3 p2Live = a.p2.add(a.sideA.scale(beat * 0.042 * curlSign));

            float baseRadius = a.isPrimary ? 0.072f : 0.052f;
            float endBonus = a.isPrimary ? 0.036f : 0.024f;
            float arteryLag = (a.index % 5) * 0.018f;

            for (int s = 0; s <= MAIN_SEGMENTS; s++) {
                float u = s / (float) MAIN_SEGMENTS;
                mainPts[s] = evalCubicBezier(a.p0, a.p1, p2Live, a.p3, u);

                float endFlare = (2.0f * u - 1.0f) * (2.0f * u - 1.0f);
                float rootThump = (u > 0.65f) ? beat * ((u - 0.65f) / 0.35f) : 0.0f;
                float lubPulse = (lubWaveU >= 0.0f) ? 0.58f * pulseBell(u, lubWaveU + arteryLag, 0.14f) : 0.0f;
                float dubPulse = (dubWaveU >= 0.0f) ? 1.00f * pulseBell(u, dubWaveU + arteryLag, 0.16f) : 0.0f;
                float pStrength = Math.min(1.0f, Math.max(rootThump * 0.85f, Math.max(lubPulse, dubPulse)));

                mainPulse[s] = pStrength;
                mainRad[s] = baseRadius + endBonus * endFlare + 0.028f * pStrength + 0.018f * rootThump;
            }

            drawCurvedVessel(
                solidVc, glowVc, mat,
                mainPts, mainRad, mainPulse, MAIN_SEGMENTS,
                1.00f, a.isPrimary ? 0.78f : 0.75f, 0.06f, a.isPrimary ? 0.88f : 0.82f,
                1.00f, 0.86f, 0.14f, a.isPrimary ? 0.34f : 0.28f,
                1.52f
            );
        }

        // 3. Render strictly-contained branching capillaries
        for (CapillaryCurve c : layout.capillaries) {
            float capWaveU = (dubWaveU >= 0.0f && dubWaveU <= c.mergeT)
                ? (dubWaveU / c.mergeT)
                : -1.0f;

            for (int s = 0; s <= BRANCH_SEGMENTS; s++) {
                float u = s / (float) BRANCH_SEGMENTS;
                branchPts[s] = evalCubicBezier(c.p0, c.p1, c.p2, c.p3, u);
                float pGlow = (capWaveU >= 0.0f) ? 0.85f * pulseBell(u, capWaveU, 0.24f) : 0.0f;
                branchPulse[s] = pGlow;
                float taper = 1.0f - 0.22f * u;
                branchRad[s] = 0.030f * taper + 0.015f * pGlow;
            }

            drawCurvedVessel(
                solidVc, glowVc, mat,
                branchPts, branchRad, branchPulse, BRANCH_SEGMENTS,
                0.96f, 0.72f, 0.08f, 0.72f,
                1.00f, 0.84f, 0.12f, 0.24f,
                1.42f
            );
        }

        // 4. Render strictly-contained inter-artery anastomoses (cross-bridges)
        for (BridgeCurve cb : layout.bridges) {
            float bridgeGlow = (dubWaveU >= 0.0f) ? 0.72f * pulseBell(cb.avgT, dubWaveU, 0.18f) : 0.0f;

            for (int s = 0; s <= BRIDGE_SEGMENTS; s++) {
                float u = s / (float) BRIDGE_SEGMENTS;
                bridgePts[s] = evalCubicBezier(cb.p0, cb.p1, cb.p2, cb.p3, u);
                float endThick = 1.0f + 0.25f * (2.0f * u - 1.0f) * (2.0f * u - 1.0f);
                bridgePulse[s] = bridgeGlow;
                bridgeRad[s] = 0.020f * endThick + 0.010f * bridgeGlow;
            }

            drawCurvedVessel(
                solidVc, glowVc, mat,
                bridgePts, bridgeRad, bridgePulse, BRIDGE_SEGMENTS,
                0.94f, 0.70f, 0.08f, 0.64f,
                1.00f, 0.84f, 0.14f, 0.20f,
                1.38f
            );
        }
    }

    /**
     * Renders the 3-layer cardiac heartbeat wrap around the central controller block:
     * <ol>
     *   <li>Tight pericardium membrane that snaps outward sharply on LUB &amp; DUB and rests calmly during diastole.</li>
     *   <li>LUB outer shockwave shell ({@code p ∈ [0.01, 0.19]}): expands {@code 0.54 -> 0.86} with quadratic fade.</li>
     *   <li>DUB primary shockwave shell ({@code p ∈ [0.145, 0.48]}): expands {@code 0.56 -> 1.22} with crisp dissipation.</li>
     * </ol>
     */
    private static void drawCoreHeartbeat(
        VertexConsumer solidVc,
        VertexConsumer glowVc,
        Matrix4f mat,
        double cx, double cy, double cz,
        float p,
        float beat
    ) {
        float periHalf = 0.515f + 0.145f * beat;
        float periR = 1.00f;
        float periG = 0.78f + 0.19f * beat;
        float periB = 0.10f + 0.48f * beat;
        float periA = 0.15f + 0.43f * beat;
        emitGlowingBox(glowVc, mat, cx, cy, cz, periHalf, periR, periG, periB, periA);

        if (beat > 0.05f) {
            emitGlowingBox(
                solidVc, mat, cx, cy, cz,
                0.506f + 0.055f * beat,
                1.00f, 0.88f + 0.08f * beat, 0.16f + 0.30f * beat,
                0.36f * beat
            );
        }

        if (p >= 0.01f && p < 0.19f) {
            float u = (p - 0.01f) / 0.18f;
            float inv = 1.0f - u;
            float expand = 1.0f - inv * inv;
            float half = 0.54f + 0.32f * expand;
            float alpha = 0.38f * inv * inv;
            emitGlowingBox(glowVc, mat, cx, cy, cz, half, 1.00f, 0.90f, 0.24f, alpha);
        }

        if (p >= 0.145f && p < 0.48f) {
            float u = (p - 0.145f) / 0.335f;
            float inv = 1.0f - u;
            float expand = 1.0f - (float) Math.pow(inv, 2.4);
            float half = 0.56f + 0.66f * expand;
            float alpha = 0.52f * inv * inv;
            emitGlowingBox(glowVc, mat, cx, cy, cz, half, 1.00f, 0.94f, 0.38f, alpha);
        }
    }

    private static void drawCurvedVessel(
        VertexConsumer solidVc,
        VertexConsumer glowVc,
        Matrix4f mat,
        Vec3[] pts,
        float[] radii,
        float[] pulses,
        int segments,
        float sr, float sg, float sb, float sa,
        float gr, float gg, float gb, float ga,
        float auraScale
    ) {
        Vec3[] uAxis = new Vec3[segments + 1];
        Vec3[] vAxis = new Vec3[segments + 1];

        Vec3 prevTan = pts[1].subtract(pts[0]);
        if (prevTan.lengthSqr() < 1e-8) prevTan = new Vec3(0.0, 1.0, 0.0);
        else prevTan = prevTan.normalize();

        Vec3 refUp = Math.abs(prevTan.y) < 0.90 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
        uAxis[0] = prevTan.cross(refUp).normalize();
        vAxis[0] = prevTan.cross(uAxis[0]).normalize();

        for (int k = 1; k <= segments; k++) {
            Vec3 tan = (k < segments) ? pts[k + 1].subtract(pts[k - 1]) : pts[k].subtract(pts[k - 1]);
            if (tan.lengthSqr() < 1e-8) {
                uAxis[k] = uAxis[k - 1];
                vAxis[k] = vAxis[k - 1];
                continue;
            }
            tan = tan.normalize();
            Vec3 projU = uAxis[k - 1].subtract(tan.scale(uAxis[k - 1].dot(tan)));
            if (projU.lengthSqr() < 1e-6) {
                Vec3 alt = Math.abs(tan.y) < 0.90 ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
                projU = tan.cross(alt);
            }
            uAxis[k] = projU.normalize();
            vAxis[k] = tan.cross(uAxis[k]).normalize();
        }

        for (int s = 0; s < segments; s++) {
            Vec3 a = pts[s];
            Vec3 b = pts[s + 1];
            float r0 = radii[s];
            float r1 = radii[s + 1];
            float p = Math.max(pulses[s], pulses[s + 1]);

            float cr = Math.min(1.0f, sr + (1.00f - sr) * p * 0.45f);
            float cg = Math.min(1.0f, sg + (0.95f - sg) * p * 0.55f);
            float cb = Math.min(1.0f, sb + (0.45f - sb) * p * 0.65f);
            float ca = Math.min(0.96f, sa + 0.08f * p);

            emitTaperedRibbon(solidVc, mat, a, b, uAxis[s].scale(r0), uAxis[s + 1].scale(r1), cr, cg, cb, ca);
            emitTaperedRibbon(solidVc, mat, a, b, vAxis[s].scale(r0), vAxis[s + 1].scale(r1), cr, cg, cb, ca);

            float ar0 = r0 * auraScale;
            float ar1 = r1 * auraScale;
            float lr = gr + (1.00f - gr) * p;
            float lg = gg + (0.96f - gg) * p;
            float lb = gb + (0.48f - gb) * p;
            float la = Math.min(0.92f, ga + (0.92f - ga) * p);

            emitTaperedRibbon(glowVc, mat, a, b, uAxis[s].scale(ar0), uAxis[s + 1].scale(ar1), lr, lg, lb, la);
            emitTaperedRibbon(glowVc, mat, a, b, vAxis[s].scale(ar0), vAxis[s + 1].scale(ar1), lr, lg, lb, la);
        }
    }

    private static void emitTaperedRibbon(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 p0, Vec3 p1,
        Vec3 off0, Vec3 off1,
        float r, float g, float b, float a
    ) {
        float x0 = (float) (p0.x - off0.x), y0 = (float) (p0.y - off0.y), z0 = (float) (p0.z - off0.z);
        float x1 = (float) (p0.x + off0.x), y1 = (float) (p0.y + off0.y), z1 = (float) (p0.z + off0.z);
        float x2 = (float) (p1.x + off1.x), y2 = (float) (p1.y + off1.y), z2 = (float) (p1.z + off1.z);
        float x3 = (float) (p1.x - off1.x), y3 = (float) (p1.y - off1.y), z3 = (float) (p1.z - off1.z);

        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);

        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
    }

    private static void emitGlowingBox(
        VertexConsumer vc,
        Matrix4f mat,
        double cx, double cy, double cz,
        float h,
        float r, float g, float b, float a
    ) {
        float x0 = (float) (cx - h), x1 = (float) (cx + h);
        float y0 = (float) (cy - h), y1 = (float) (cy + h);
        float z0 = (float) (cz - h), z1 = (float) (cz + h);

        emitBoxQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a); // +Z
        emitBoxQuad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a); // -Z
        emitBoxQuad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a); // +X
        emitBoxQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a); // -X
        emitBoxQuad(vc, mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a); // +Y
        emitBoxQuad(vc, mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a); // -Y
    }

    private static void emitBoxQuad(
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

    private static Vec3 dominantFaceNormal(Vec3 v) {
        double ax = Math.abs(v.x);
        double ay = Math.abs(v.y);
        double az = Math.abs(v.z);
        if (ax >= ay && ax >= az) return new Vec3(v.x >= 0 ? 1.0 : -1.0, 0.0, 0.0);
        if (ay >= ax && ay >= az) return new Vec3(0.0, v.y >= 0 ? 1.0 : -1.0, 0.0);
        return new Vec3(0.0, 0.0, v.z >= 0 ? 1.0 : -1.0);
    }

    private static Vec3 evalCubicBezier(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float t) {
        double u = 1.0 - t;
        double b0 = u * u * u;
        double b1 = 3.0 * u * u * t;
        double b2 = 3.0 * u * t * t;
        double b3 = t * t * t;
        return new Vec3(
            b0 * p0.x + b1 * p1.x + b2 * p2.x + b3 * p3.x,
            b0 * p0.y + b1 * p1.y + b2 * p2.y + b3 * p3.y,
            b0 * p0.z + b1 * p1.z + b2 * p2.z + b3 * p3.z
        );
    }

    private static Vec3 evalCubicBezierTangent(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float t) {
        double u = 1.0 - t;
        double d0 = 3.0 * u * u;
        double d1 = 6.0 * u * t;
        double d2 = 3.0 * t * t;
        Vec3 tan = new Vec3(
            d0 * (p1.x - p0.x) + d1 * (p2.x - p1.x) + d2 * (p3.x - p2.x),
            d0 * (p1.y - p0.y) + d1 * (p2.y - p1.y) + d2 * (p3.y - p2.y),
            d0 * (p1.z - p0.z) + d1 * (p2.z - p1.z) + d2 * (p3.z - p2.z)
        );
        double len = tan.length();
        return len > 1e-5 ? tan.scale(1.0 / len) : new Vec3(0.0, 1.0, 0.0);
    }

    private static float pulseBell(float u, float head, float halfWindow) {
        float d = Math.abs(u - head);
        if (d >= halfWindow) return 0.0f;
        float c = (float) Math.cos((d / halfWindow) * (Math.PI * 0.5));
        return c * c;
    }
}
