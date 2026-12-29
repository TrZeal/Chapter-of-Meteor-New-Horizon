package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.bridge.GreenhousePlantingManager;
import com.cmnh.curvymagic.bridge.GreenhousePlantingManager.TileSlot;
import com.cmnh.curvymagic.bridge.GreenhouseVisualSync;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Client-side 3D living crop, indoor rain shower, and orbiting Source/Mana energy
 * cluster renderer for all three Starlight Greenhouses.
 *
 * <ul>
 *   <li>Populates all interior farmland tiles (21 / 37 / 61, including center) with
 *       smoothly maturing 3D crops matching the seed(s) in {@code cmnh:planting_hatch}.</li>
 *   <li>Renders a strictly dome-contained indoor rain curtain with splash ripples and
 *       rain droplets across the entire farmland bed.</li>
 *   <li>Orbits condensed churning magical clusters around the dome center:
 *       1 Source + 1 Mana in Small &amp; Medium greenhouses, and 4 alternating
 *       Source → Mana → Source → Mana clusters in the Large greenhouse.</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class GreenhouseCropRenderer {
    private static final double MAX_RENDER_DIST_SQ = 64.0 * 64.0;
    private static final int CHUNK_SCAN_RADIUS = 4;
    private static final int CHUNK_SCAN_INTERVAL = 10;

    private static final int DROPS_PER_COLUMN = 3;
    private static final int TRAIL_SEGMENTS = 14;
    private static final double ORBIT_OMEGA = 1.18; // rad/s (~5.3s per revolution)

    private record InteriorColumn(int dx, int dz, int maxAirDy) {}

    private static final InteriorColumn[] SMALL_COLS = buildInteriorColumns(3, 11);
    private static final InteriorColumn[] MEDIUM_COLS = buildInteriorColumns(4, 19);
    private static final InteriorColumn[] LARGE_COLS = buildInteriorColumns(5, 27);

    private static final Set<MBDMultiblockMachine> TRACKED = new HashSet<>();
    private static final Map<String, Float> SMOOTH_PROGRESS = new HashMap<>();
    private static final Map<ResourceLocation, CropVisualSpec> CROP_SPEC_CACHE = new HashMap<>();

    private static boolean initialized = false;
    private static int clientTickCounter = 0;

    private record ActiveTileSeed(int slotIdx, ResourceLocation itemId, float syncedProgress, int durationTicks) {}

    private record CropVisualSpec(
        Block block,
        boolean isCropBlock,
        IntegerProperty ageProp,
        int minAge,
        int maxAge,
        boolean scaleHeightFromZero
    ) {}

    private GreenhouseCropRenderer() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        NeoForge.EVENT_BUS.addListener(GreenhouseCropRenderer::onClientTick);
        NeoForge.EVENT_BUS.addListener(GreenhouseCropRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            TRACKED.clear();
            SMOOTH_PROGRESS.clear();
            CROP_SPEC_CACHE.clear();
            clientTickCounter = 0;
        });
    }

    private static InteriorColumn[] buildInteriorColumns(int radius, int threshold) {
        List<InteriorColumn> list = new ArrayList<>();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (!isInside(dx, 0, dz, threshold)) continue;
                if (isShell(dx, 0, dz, threshold)) continue;
                int maxAirDy = 0;
                for (int dy = 1; dy <= radius; dy++) {
                    if (isInside(dx, dy, dz, threshold) && !isShell(dx, dy, dz, threshold)) {
                        maxAirDy = dy;
                    } else {
                        break;
                    }
                }
                list.add(new InteriorColumn(dx, dz, Math.max(1, maxAirDy)));
            }
        }
        return list.toArray(new InteriorColumn[0]);
    }

    private static boolean isInside(int dx, int y, int dz, int threshold) {
        return dx * dx + y * y + dz * dz <= threshold;
    }

    private static boolean isShell(int dx, int y, int dz, int threshold) {
        if (!isInside(dx, y, dz, threshold)) return false;
        return !isInside(dx + 1, y, dz, threshold)
            || !isInside(dx - 1, y, dz, threshold)
            || !isInside(dx, y + 1, dz, threshold)
            || !isInside(dx, y, dz + 1, threshold)
            || !isInside(dx, y, dz - 1, threshold);
    }

    private static int radiusFor(ResourceLocation ctrlId) {
        if (HatchSideConfigManager.ID_LARGE_GREENHOUSE.equals(ctrlId)) return 5;
        if (HatchSideConfigManager.ID_MEDIUM_GREENHOUSE.equals(ctrlId)) return 4;
        return 3;
    }

    private static InteriorColumn[] columnsFor(ResourceLocation ctrlId) {
        if (HatchSideConfigManager.ID_LARGE_GREENHOUSE.equals(ctrlId)) return LARGE_COLS;
        if (HatchSideConfigManager.ID_MEDIUM_GREENHOUSE.equals(ctrlId)) return MEDIUM_COLS;
        return SMALL_COLS;
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level clientLevel = mc.level;
        if (clientLevel == null || mc.player == null) return;

        int tick = clientTickCounter++;

        // Prune & discover loaded greenhouse controllers every 10 ticks
        if ((tick % CHUNK_SCAN_INTERVAL) == 0) {
            TRACKED.removeIf(mb ->
                mb == null || mb.getLevel() != clientLevel || mb.isInValid() || !clientLevel.isLoaded(mb.getPos())
            );
            ChunkPos centerChunk = mc.player.chunkPosition();
            var chunkSource = clientLevel.getChunkSource();
            for (int dz = -CHUNK_SCAN_RADIUS; dz <= CHUNK_SCAN_RADIUS; dz++) {
                for (int dx = -CHUNK_SCAN_RADIUS; dx <= CHUNK_SCAN_RADIUS; dx++) {
                    LevelChunk chunk = chunkSource.getChunkNow(centerChunk.x + dx, centerChunk.z + dz);
                    if (chunk == null) continue;
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (be instanceof IMachineBlockEntity mbe
                            && mbe.getMetaMachine() instanceof MBDMultiblockMachine mb
                            && HatchSideConfigManager.isGreenhouseControllerId(mb.getDefinition().id())) {
                            TRACKED.add(mb);
                        }
                    }
                }
            }
        }

        if (TRACKED.isEmpty()) return;
        RandomSource rand = clientLevel.random;
        for (MBDMultiblockMachine mb : TRACKED) {
            if (mb == null || mb.isInValid() || !mb.isFormed()) continue;
            List<ActiveTileSeed> activeTiles = readActiveTiles(mb);
            if (activeTiles.isEmpty()) continue;

            BlockPos ctrlPos = mb.getPos();
            for (ActiveTileSeed te : activeTiles) {
                String key = ctrlPos.asLong() + "#" + te.slotIdx() + "|" + te.itemId();
                float cur = SMOOTH_PROGRESS.getOrDefault(key, te.syncedProgress());
                if (te.syncedProgress() + 0.25f < cur) {
                    cur = te.syncedProgress();
                } else {
                    float step = 1.0f / Math.max(20, te.durationTicks());
                    cur = Mth.clamp(cur + step, 0.0f, 1.0f);
                    cur += (te.syncedProgress() - cur) * 0.28f;
                }
                SMOOTH_PROGRESS.put(key, cur);
            }

            if (mc.player.distanceToSqr(ctrlPos.getX() + 0.5, ctrlPos.getY() + 0.5, ctrlPos.getZ() + 0.5) > MAX_RENDER_DIST_SQ) {
                continue;
            }

            ResourceLocation defId = mb.getDefinition().id();
            int radius = radiusFor(defId);
            InteriorColumn[] cols = columnsFor(defId);
            BlockPos baseCenter = computeBaseCenter(mb, radius);

            // Real indoor rain splash droplets landing across the wet soil & crop leaves
            int splashCount = (radius >= 5) ? 4 : (radius == 4 ? 3 : 2);
            for (int s = 0; s < splashCount; s++) {
                InteriorColumn col = cols[rand.nextInt(cols.length)];
                double px = baseCenter.getX() + col.dx() + 0.16 + rand.nextDouble() * 0.68;
                double py = baseCenter.getY() + 0.96 + rand.nextDouble() * 0.32;
                double pz = baseCenter.getZ() + col.dz() + 0.16 + rand.nextDouble() * 0.68;
                clientLevel.addParticle(ParticleTypes.RAIN, px, py, pz, 0.0, 0.0, 0.0);
            }

            // Occasional growth sparkle directly on one of the planted tiles
            if ((tick % 6) == 0) {
                ActiveTileSeed picked = activeTiles.get(rand.nextInt(activeTiles.size()));
                TileSlot ts = GreenhousePlantingManager.tileForSlot(picked.slotIdx());
                if (ts != null) {
                    Direction front = resolveFront(mb);
                    Direction right = front.getCounterClockWise();
                    BlockPos soilPos = baseCenter.relative(right, ts.gx()).relative(front, ts.gy());
                    double px = soilPos.getX() + 0.18 + rand.nextDouble() * 0.64;
                    double py = soilPos.getY() + 1.12 + rand.nextDouble() * 0.55;
                    double pz = soilPos.getZ() + 0.18 + rand.nextDouble() * 0.64;
                    clientLevel.addParticle(ParticleTypes.HAPPY_VILLAGER, px, py, pz, 0.0, 0.025, 0.0);
                }
            }
        }
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            renderGrowingCrops(event);
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            // Render before TRANSLUCENT_BLOCKS so indoor rain & glowing Source/Mana clusters
            // remain clearly visible through both clear glass (cutout) and stained glass (translucent) domes!
            renderIndoorRainAndEnergyClusters(event);
        }
    }

    private static void renderGrowingCrops(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Level clientLevel = mc.level;
        if (clientLevel == null || TRACKED.isEmpty()) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();

        boolean drewAny = false;
        VertexConsumer cutoutVc = null;
        BlockPos.MutableBlockPos cropPos = new BlockPos.MutableBlockPos();

        for (MBDMultiblockMachine mb : TRACKED) {
            if (mb == null || mb.getLevel() != clientLevel || mb.isInValid() || !mb.isFormed()) continue;
            BlockPos ctrlPos = mb.getPos();
            if (!clientLevel.isLoaded(ctrlPos)) continue;
            if (camPos.distanceToSqr(ctrlPos.getX() + 0.5, ctrlPos.getY() + 0.5, ctrlPos.getZ() + 0.5) > MAX_RENDER_DIST_SQ) {
                continue;
            }

            List<ActiveTileSeed> activeTiles = readActiveTiles(mb);
            if (activeTiles.isEmpty()) continue;

            if (cutoutVc == null) {
                cutoutVc = bufferSource.getBuffer(RenderType.cutout());
            }

            ResourceLocation defId = mb.getDefinition().id();
            int radius = radiusFor(defId);
            Direction front = resolveFront(mb);
            Direction right = front.getCounterClockWise();
            BlockPos baseCenter = computeBaseCenter(mb, radius);

            for (int i = 0; i < activeTiles.size(); i++) {
                ActiveTileSeed te = activeTiles.get(i);
                TileSlot ts = GreenhousePlantingManager.tileForSlot(te.slotIdx());
                if (ts == null) continue;

                BlockPos soilPos = baseCenter.relative(right, ts.gx()).relative(front, ts.gy());
                int wx = soilPos.getX();
                int cropY = soilPos.getY() + 1;
                int wz = soilPos.getZ();
                cropPos.set(wx, cropY, wz);
                if (!clientLevel.isLoaded(cropPos)) continue;
                if (!clientLevel.getBlockState(cropPos).isAir()) continue;

                String smoothKey = ctrlPos.asLong() + "#" + te.slotIdx() + "|" + te.itemId();
                float baseProg = SMOOTH_PROGRESS.getOrDefault(smoothKey, te.syncedProgress());

                int hash = ((ts.gx() * 73856093) ^ (ts.gy() * 19349663)) & 0xFF;
                float phase = ((hash / 255.0f) - 0.5f) * 0.06f;
                float tileProg = Mth.clamp(baseProg + phase, 0.0f, 1.0f);

                CropVisualSpec spec = resolveCropSpec(te.itemId());
                if (spec == null) continue;
                BlockState cropState = stateForProgress(spec, tileProg);

                poseStack.pushPose();
                poseStack.translate(wx - camPos.x, cropY - 0.0625 - camPos.y, wz - camPos.z);

                float scaleXZ;
                float scaleY;
                if (spec.scaleHeightFromZero()) {
                    scaleXZ = 0.34f + 0.62f * tileProg;
                    scaleY = 0.24f + 0.72f * tileProg;
                } else {
                    scaleXZ = 0.92f + 0.08f * tileProg;
                    scaleY = 0.78f + 0.24f * tileProg;
                }
                poseStack.translate(0.5, 0.0, 0.5);
                poseStack.scale(scaleXZ, scaleY, scaleXZ);
                poseStack.translate(-0.5, 0.0, -0.5);

                RandomSource tileRand = RandomSource.create(cropPos.asLong());
                dispatcher.renderBatched(
                    cropState,
                    cropPos,
                    clientLevel,
                    poseStack,
                    cutoutVc,
                    false,
                    tileRand,
                    ModelData.EMPTY,
                    RenderType.cutout()
                );

                poseStack.popPose();
                drewAny = true;
            }
        }

        if (drewAny) {
            bufferSource.endBatch(RenderType.cutout());
        }
    }

    private static void renderIndoorRainAndEnergyClusters(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Level clientLevel = mc.level;
        if (clientLevel == null || TRACKED.isEmpty()) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        double timeSec = Util.getMillis() * 0.001;

        boolean drewAny = false;
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        VertexConsumer solidVc = null;
        VertexConsumer glowVc = null;

        for (MBDMultiblockMachine mb : TRACKED) {
            if (mb == null || mb.getLevel() != clientLevel || mb.isInValid() || !mb.isFormed()) continue;
            BlockPos ctrlPos = mb.getPos();
            if (!clientLevel.isLoaded(ctrlPos)) continue;
            if (camPos.distanceToSqr(ctrlPos.getX() + 0.5, ctrlPos.getY() + 0.5, ctrlPos.getZ() + 0.5) > MAX_RENDER_DIST_SQ) {
                continue;
            }
            if (readActiveTiles(mb).isEmpty()) continue;

            if (solidVc == null) {
                solidVc = bufferSource.getBuffer(RenderType.debugQuads());
                glowVc = bufferSource.getBuffer(RenderType.lightning());
            }

            ResourceLocation defId = mb.getDefinition().id();
            int radius = radiusFor(defId);
            InteriorColumn[] cols = columnsFor(defId);
            BlockPos baseCenter = computeBaseCenter(mb, radius);

            // 1. Strictly dome-contained indoor rain curtain + wet impact ripples
            drawIndoorRain(glowVc, mat, camPos, baseCenter, cols, timeSec);

            // 2. Orbiting condensed Source & Mana clusters:
            //    - Small & Medium (radius 3 / 4): 2 clusters (1 Source + 1 Mana, 180° apart)
            //    - Large (radius 5): 4 clusters alternating Source → Mana → Source → Mana (90° apart)
            drawOrbitingMagicClusters(solidVc, glowVc, mat, baseCenter, radius, timeSec);

            drewAny = true;
        }

        poseStack.popPose();
        if (drewAny) {
            bufferSource.endBatch(RenderType.debugQuads());
            bufferSource.endBatch(RenderType.lightning());
        }
    }

    private static void drawIndoorRain(
        VertexConsumer glowVc,
        Matrix4f mat,
        Vec3 camPos,
        BlockPos baseCenter,
        InteriorColumn[] cols,
        double timeSec
    ) {
        double floorY = baseCenter.getY() + 0.96;

        for (int i = 0; i < cols.length; i++) {
            InteriorColumn col = cols[i];
            int wx = baseCenter.getX() + col.dx();
            int wz = baseCenter.getZ() + col.dz();
            double ceilY = baseCenter.getY() + col.maxAirDy() + 0.84;
            double fallSpan = ceilY - floorY;
            if (fallSpan <= 0.35) continue;

            for (int d = 0; d < DROPS_PER_COLUMN; d++) {
                int seed = mixHash(wx * 374761393 + wz * 668265263 + d * 1442695041);
                double jx = 0.16 + ((seed & 0xFF) / 255.0) * 0.68;
                double jz = 0.16 + (((seed >>> 8) & 0xFF) / 255.0) * 0.68;
                double speed = 4.3 + (((seed >>> 16) & 0xFF) / 255.0) * 1.5; // blocks/sec
                double phase = (((seed >>> 24) & 0xFF) / 255.0);

                double px = wx + jx;
                double pz = wz + jz;

                double cycle = (timeSec * (speed / fallSpan) + phase) % 1.0;
                if (cycle < 0.0) cycle += 1.0;

                double headY = ceilY - cycle * fallSpan;
                double streakLen = Math.min(0.38, fallSpan * 0.32);
                double tailY = Math.min(ceilY, headY + streakLen);
                double clampedHeadY = Math.max(floorY, headY);

                if (tailY > clampedHeadY + 0.03) {
                    // Horizontal camera-facing right vector for billboard raindrop streak
                    double vx = camPos.x - px;
                    double vz = camPos.z - pz;
                    double hLen = Math.sqrt(vx * vx + vz * vz);
                    float rx = 0.014f;
                    float rz = 0.0f;
                    if (hLen > 1e-4) {
                        rx = (float) ((-vz / hLen) * 0.014);
                        rz = (float) ((vx / hLen) * 0.014);
                    }

                    // Soft fade-in at dome top & crisp glistening head near crops
                    float edgeFade = (float) Mth.clamp(Math.min(cycle * 5.0, (1.0 - cycle) * 6.0 + 0.25), 0.0, 1.0);
                    float headA = 0.56f * edgeFade;
                    float tailA = 0.04f * edgeFade;

                    float fx = (float) px;
                    float fz = (float) pz;
                    float yh = (float) clampedHeadY;
                    float yt = (float) tailY;

                    glowVc.addVertex(mat, fx - rx, yh, fz - rz).setColor(0.62f, 0.88f, 1.00f, headA);
                    glowVc.addVertex(mat, fx + rx, yh, fz + rz).setColor(0.62f, 0.88f, 1.00f, headA);
                    glowVc.addVertex(mat, fx + rx, yt, fz + rz).setColor(0.40f, 0.72f, 1.00f, tailA);
                    glowVc.addVertex(mat, fx - rx, yt, fz - rz).setColor(0.40f, 0.72f, 1.00f, tailA);

                    glowVc.addVertex(mat, fx - rx, yt, fz - rz).setColor(0.40f, 0.72f, 1.00f, tailA);
                    glowVc.addVertex(mat, fx + rx, yt, fz + rz).setColor(0.40f, 0.72f, 1.00f, tailA);
                    glowVc.addVertex(mat, fx + rx, yh, fz + rz).setColor(0.62f, 0.88f, 1.00f, headA);
                    glowVc.addVertex(mat, fx - rx, yh, fz - rz).setColor(0.62f, 0.88f, 1.00f, headA);
                }

                // Expanding splash ring right on the wet soil/crop surface at impact
                if (cycle >= 0.86) {
                    float splashU = (float) ((cycle - 0.86) / 0.14);
                    float ringR = 0.03f + 0.11f * splashU;
                    float ringA = 0.36f * (1.0f - splashU);
                    float fy = (float) (floorY + 0.02);
                    float fx = (float) px;
                    float fz = (float) pz;
                    emitFlatDiamondRing(glowVc, mat, fx, fy, fz, ringR, 0.68f, 0.90f, 1.00f, ringA);
                }
            }
        }
    }

    private static void drawOrbitingMagicClusters(
        VertexConsumer solidVc,
        VertexConsumer glowVc,
        Matrix4f mat,
        BlockPos baseCenter,
        int radius,
        double timeSec
    ) {
        final int clusterCount = (radius >= 5) ? 4 : 2;
        final double orbitR;
        final double baseHoverY;
        final float clusterScale;

        if (radius >= 5) {
            orbitR = 2.72;
            baseHoverY = baseCenter.getY() + 2.58;
            clusterScale = 1.15f;
        } else if (radius == 4) {
            orbitR = 1.92;
            baseHoverY = baseCenter.getY() + 2.18;
            clusterScale = 1.00f;
        } else {
            orbitR = 1.22;
            baseHoverY = baseCenter.getY() + 1.78;
            clusterScale = 0.86f;
        }

        double centerX = baseCenter.getX() + 0.5;
        double centerZ = baseCenter.getZ() + 0.5;
        double baseAngle = timeSec * ORBIT_OMEGA;

        Vec3[] trailPts = new Vec3[TRAIL_SEGMENTS + 1];

        for (int idx = 0; idx < clusterCount; idx++) {
            // Even indices (0, 2) = Source (魔源, purple-magenta); Odd indices (1, 3) = Mana (魔力, cyan-aqua)
            // -> Small/Med (2): Source, Mana
            // -> Large (4):     Source, Mana, Source, Mana
            boolean isSource = (idx % 2) == 0;
            double angleOffset = (Math.PI * 2.0 * idx) / clusterCount;
            double theta = baseAngle + angleOffset;

            float coreR = isSource ? 1.00f : 0.76f;
            float coreG = isSource ? 0.74f : 0.99f;
            float coreB = 1.00f;

            float midR = isSource ? 0.86f : 0.06f;
            float midG = isSource ? 0.24f : 0.80f;
            float midB = 1.00f;

            float haloR = isSource ? 0.66f : 0.00f;
            float haloG = isSource ? 0.14f : 0.54f;
            float haloB = isSource ? 0.96f : 0.98f;

            Vec3 headPos = evalClusterOrbitPos(centerX, baseHoverY, centerZ, orbitR, theta, timeSec, idx);
            float pulse = 1.0f + 0.09f * (float) Math.sin(timeSec * 4.2 + idx * 1.7);

            // 1. Multi-shell counter-spinning 3D octahedron energy cluster core ("一团能量")
            float rCore = 0.105f * clusterScale * pulse;
            float rMid = 0.195f * clusterScale * pulse;
            float rOuter = 0.305f * clusterScale * (2.0f - pulse);

            double spinA = timeSec * 2.8 + idx;
            double spinB = -timeSec * 2.1 + idx * 1.3;
            emitRotatedOctahedron(solidVc, mat, headPos.x, headPos.y, headPos.z, rCore, spinA, 0.35, coreR, coreG, coreB, 0.92f);
            emitRotatedOctahedron(glowVc, mat, headPos.x, headPos.y, headPos.z, rMid, spinB, -0.45, midR, midG, midB, 0.56f);
            emitRotatedOctahedron(glowVc, mat, headPos.x, headPos.y, headPos.z, rOuter, spinA * 0.6, 0.6, haloR, haloG, haloB, 0.28f);

            // 2. 4 swirling satellite sub-wisps tightly orbiting the cluster so it reads as a living cloud of magic
            float satDist = 0.23f * clusterScale;
            float satRadius = 0.058f * clusterScale;
            for (int w = 0; w < 4; w++) {
                double wAng = timeSec * 4.6 + w * (Math.PI * 0.5) + idx * 0.9;
                double tilt = 0.55 * Math.sin(w * 1.57 + timeSec * 1.9);
                double sx = headPos.x + Math.cos(wAng) * satDist;
                double sy = headPos.y + Math.sin(wAng * 1.3) * satDist * 0.65 + tilt * 0.08;
                double sz = headPos.z + Math.sin(wAng) * satDist;
                emitRotatedOctahedron(glowVc, mat, sx, sy, sz, satRadius, wAng, 0.2, coreR, coreG, coreB, 0.64f);
                emitRotatedOctahedron(glowVc, mat, sx, sy, sz, satRadius * 1.65f, -wAng, 0.2, midR, midG, midB, 0.28f);
            }

            // 3. Silky curved comet tail ribbon trailing ~52° along the cluster's orbital trajectory
            double trailArc = 0.92; // radians (~52.7°)
            for (int s = 0; s <= TRAIL_SEGMENTS; s++) {
                double frac = s / (double) TRAIL_SEGMENTS;
                double pastTime = timeSec - (frac * trailArc) / ORBIT_OMEGA;
                double pastTheta = theta - frac * trailArc;
                trailPts[s] = evalClusterOrbitPos(centerX, baseHoverY, centerZ, orbitR, pastTheta, pastTime, idx);
            }
            drawCometWake(glowVc, mat, trailPts, 0.145f * clusterScale, midR, midG, midB, haloR, haloG, haloB);
        }
    }

    private static Vec3 evalClusterOrbitPos(
        double centerX,
        double baseHoverY,
        double centerZ,
        double orbitR,
        double theta,
        double tSec,
        int idx
    ) {
        double radialBreath = orbitR * (1.0 + 0.045 * Math.sin(tSec * 2.2 + idx * Math.PI * 0.5));
        double x = centerX + Math.cos(theta) * radialBreath;
        double z = centerZ + Math.sin(theta) * radialBreath;
        double y = baseHoverY + 0.14 * Math.sin(theta * 2.0 + tSec * 1.3 + idx * 1.1);
        return new Vec3(x, y, z);
    }

    private static void drawCometWake(
        VertexConsumer glowVc,
        Matrix4f mat,
        Vec3[] pts,
        float headRadius,
        float hr, float hg, float hb,
        float tr, float tg, float tb
    ) {
        int segs = pts.length - 1;
        for (int s = 0; s < segs; s++) {
            float u0 = s / (float) segs;
            float u1 = (s + 1) / (float) segs;
            float inv0 = 1.0f - u0;
            float inv1 = 1.0f - u1;

            float r0 = headRadius * (0.15f + 0.85f * inv0);
            float r1 = headRadius * (0.15f + 0.85f * inv1);
            float a0 = 0.44f * inv0 * inv0;
            float a1 = 0.44f * inv1 * inv1;

            float cr0 = Mth.lerp(u0, hr, tr), cg0 = Mth.lerp(u0, hg, tg), cb0 = Mth.lerp(u0, hb, tb);
            float cr1 = Mth.lerp(u1, hr, tr), cg1 = Mth.lerp(u1, hg, tg), cb1 = Mth.lerp(u1, hb, tb);

            Vec3 p0 = pts[s];
            Vec3 p1 = pts[s + 1];
            Vec3 tan = p1.subtract(p0);
            if (tan.lengthSqr() < 1e-8) continue;
            tan = tan.normalize();

            Vec3 up = new Vec3(0.0, 1.0, 0.0);
            Vec3 side = tan.cross(up);
            if (side.lengthSqr() < 1e-6) side = new Vec3(1.0, 0.0, 0.0);
            else side = side.normalize();
            Vec3 binorm = tan.cross(side).normalize();

            emitGradientRibbon(glowVc, mat, p0, p1, side.scale(r0), side.scale(r1), cr0, cg0, cb0, a0, cr1, cg1, cb1, a1);
            emitGradientRibbon(glowVc, mat, p0, p1, binorm.scale(r0), binorm.scale(r1), cr0, cg0, cb0, a0, cr1, cg1, cb1, a1);
        }
    }

    private static void emitGradientRibbon(
        VertexConsumer vc,
        Matrix4f mat,
        Vec3 p0, Vec3 p1,
        Vec3 off0, Vec3 off1,
        float r0, float g0, float b0, float a0,
        float r1, float g1, float b1, float a1
    ) {
        float x0 = (float) (p0.x - off0.x), y0 = (float) (p0.y - off0.y), z0 = (float) (p0.z - off0.z);
        float x1 = (float) (p0.x + off0.x), y1 = (float) (p0.y + off0.y), z1 = (float) (p0.z + off0.z);
        float x2 = (float) (p1.x + off1.x), y2 = (float) (p1.y + off1.y), z2 = (float) (p1.z + off1.z);
        float x3 = (float) (p1.x - off1.x), y3 = (float) (p1.y - off1.y), z3 = (float) (p1.z - off1.z);

        vc.addVertex(mat, x0, y0, z0).setColor(r0, g0, b0, a0);
        vc.addVertex(mat, x1, y1, z1).setColor(r0, g0, b0, a0);
        vc.addVertex(mat, x2, y2, z2).setColor(r1, g1, b1, a1);
        vc.addVertex(mat, x3, y3, z3).setColor(r1, g1, b1, a1);

        vc.addVertex(mat, x3, y3, z3).setColor(r1, g1, b1, a1);
        vc.addVertex(mat, x2, y2, z2).setColor(r1, g1, b1, a1);
        vc.addVertex(mat, x1, y1, z1).setColor(r0, g0, b0, a0);
        vc.addVertex(mat, x0, y0, z0).setColor(r0, g0, b0, a0);
    }

    private static void emitRotatedOctahedron(
        VertexConsumer vc,
        Matrix4f mat,
        double cx, double cy, double cz,
        float radius,
        double yaw,
        double pitch,
        float r, float g, float b, float a
    ) {
        float cyaw = (float) Math.cos(yaw), syaw = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);

        // Local axes rotated by yaw & pitch so each energy shell tumbles smoothly in 3D
        float ux = cyaw * radius, uy = 0.0f, uz = syaw * radius;
        float vx = -syaw * sp * radius, vy = cp * radius, vz = cyaw * sp * radius;
        float wx = syaw * cp * radius, wy = sp * radius, wz = -cyaw * cp * radius;

        float ox = (float) cx, oy = (float) cy, oz = (float) cz;
        float tx = ox + vx, ty = oy + vy, tz = oz + vz;     // top
        float bx = ox - vx, by = oy - vy, bz = oz - vz;     // bottom
        float px0 = ox + ux, py0 = oy + uy, pz0 = oz + uz;  // +U
        float px1 = ox + wx, py1 = oy + wy, pz1 = oz + wz;  // +W
        float px2 = ox - ux, py2 = oy - uy, pz2 = oz - uz;  // -U
        float px3 = ox - wx, py3 = oy - wy, pz3 = oz - wz;  // -W

        // Upper 4 faces (degenerate-4th-vertex triangle quads for QUADS buffer)
        emitTriAsQuad(vc, mat, tx, ty, tz, px0, py0, pz0, px1, py1, pz1, r, g, b, a);
        emitTriAsQuad(vc, mat, tx, ty, tz, px1, py1, pz1, px2, py2, pz2, r, g, b, a);
        emitTriAsQuad(vc, mat, tx, ty, tz, px2, py2, pz2, px3, py3, pz3, r, g, b, a);
        emitTriAsQuad(vc, mat, tx, ty, tz, px3, py3, pz3, px0, py0, pz0, r, g, b, a);
        // Lower 4 faces
        emitTriAsQuad(vc, mat, bx, by, bz, px1, py1, pz1, px0, py0, pz0, r, g, b, a);
        emitTriAsQuad(vc, mat, bx, by, bz, px2, py2, pz2, px1, py1, pz1, r, g, b, a);
        emitTriAsQuad(vc, mat, bx, by, bz, px3, py3, pz3, px2, py2, pz2, r, g, b, a);
        emitTriAsQuad(vc, mat, bx, by, bz, px0, py0, pz0, px3, py3, pz3, r, g, b, a);
    }

    private static void emitTriAsQuad(
        VertexConsumer vc,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float r, float g, float b, float a
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);

        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
    }

    private static void emitFlatDiamondRing(
        VertexConsumer vc,
        Matrix4f mat,
        float cx, float cy, float cz,
        float r,
        float cr, float cg, float cb, float ca
    ) {
        float t = Math.max(0.012f, r * 0.24f);
        float ri = Math.max(0.002f, r - t);
        emitHorizQuad(vc, mat, cx, cy, cz + ri, cx, cy, cz + r, cx + r, cy, cz, cx + ri, cy, cz, cr, cg, cb, ca);
        emitHorizQuad(vc, mat, cx + ri, cy, cz, cx + r, cy, cz, cx, cy, cz - r, cx, cy, cz - ri, cr, cg, cb, ca);
        emitHorizQuad(vc, mat, cx, cy, cz - ri, cx, cy, cz - r, cx - r, cy, cz, cx - ri, cy, cz, cr, cg, cb, ca);
        emitHorizQuad(vc, mat, cx - ri, cy, cz, cx - r, cy, cz, cx, cy, cz + r, cx, cy, cz + ri, cr, cg, cb, ca);
    }

    private static void emitHorizQuad(
        VertexConsumer vc,
        Matrix4f mat,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        float cr, float cg, float cb, float ca
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x1, y1, z1).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x2, y2, z2).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x3, y3, z3).setColor(cr, cg, cb, ca);

        vc.addVertex(mat, x3, y3, z3).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x2, y2, z2).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x1, y1, z1).setColor(cr, cg, cb, ca);
        vc.addVertex(mat, x0, y0, z0).setColor(cr, cg, cb, ca);
    }

    private static int mixHash(int x) {
        x ^= (x >>> 16);
        x *= 0x7feb352d;
        x ^= (x >>> 15);
        x *= 0x846ca68b;
        x ^= (x >>> 16);
        return x;
    }

    private static Direction resolveFront(MBDMultiblockMachine mb) {
        Direction front = mb.getFrontFacing().orElse(Direction.NORTH);
        return front.getAxis().isHorizontal() ? front : Direction.NORTH;
    }

    private static BlockPos computeBaseCenter(MBDMultiblockMachine mb, int radius) {
        Direction front = resolveFront(mb);
        return mb.getPos().relative(front.getOpposite(), radius).below(1);
    }

    private static List<ActiveTileSeed> readActiveTiles(MBDMultiblockMachine mb) {
        List<ActiveTileSeed> out = new ArrayList<>();
        CompoundTag custom = mb.getCustomData();
        if (custom == null || !custom.contains(GreenhouseVisualSync.TAG_KEY, Tag.TAG_COMPOUND)) {
            return out;
        }
        CompoundTag vis = custom.getCompound(GreenhouseVisualSync.TAG_KEY);
        if (!vis.getBoolean(GreenhouseVisualSync.KEY_WORKING)) return out;

        ListTag list = vis.getList(GreenhouseVisualSync.KEY_TILES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slotIdx = entry.getInt(GreenhouseVisualSync.KEY_SLOT);
            if (slotIdx < 0 || slotIdx >= GreenhousePlantingManager.LARGE_SLOT_COUNT) continue;
            String idStr = entry.getString(GreenhouseVisualSync.KEY_ID);
            if (idStr.isEmpty()) continue;
            ResourceLocation rl = ResourceLocation.tryParse(idStr);
            if (rl == null) continue;
            float p = Mth.clamp(entry.getInt(GreenhouseVisualSync.KEY_PROGRESS) / 1000.0f, 0.0f, 1.0f);
            int dur = Math.max(20, entry.getInt(GreenhouseVisualSync.KEY_DURATION));
            out.add(new ActiveTileSeed(slotIdx, rl, p, dur));
        }
        return out;
    }

    private static CropVisualSpec resolveCropSpec(ResourceLocation itemId) {
        return CROP_SPEC_CACHE.computeIfAbsent(itemId, id -> {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) return null;

            Block block = null;
            if (item == Items.MELON_SEEDS) {
                block = Blocks.MELON_STEM;
            } else if (item == Items.PUMPKIN_SEEDS) {
                block = Blocks.PUMPKIN_STEM;
            } else if (item == Items.COCOA_BEANS) {
                block = Blocks.JUNGLE_SAPLING;
            } else if (item == Items.KELP) {
                block = Blocks.KELP_PLANT;
            } else if (item == Items.BAMBOO) {
                block = Blocks.BAMBOO_SAPLING;
            } else if (item instanceof BlockItem bi) {
                block = bi.getBlock();
            }
            if (block == null || block == Blocks.AIR) return null;

            if (block instanceof CropBlock crop) {
                return new CropVisualSpec(block, true, null, 0, crop.getMaxAge(), false);
            }

            BlockState def = block.defaultBlockState();
            for (Property<?> prop : def.getProperties()) {
                if (prop instanceof IntegerProperty ip && "age".equals(ip.getName())) {
                    int min = Integer.MAX_VALUE;
                    int max = Integer.MIN_VALUE;
                    for (int v : ip.getPossibleValues()) {
                        if (v < min) min = v;
                        if (v > max) max = v;
                    }
                    if (max > min) {
                        return new CropVisualSpec(block, false, ip, min, max, false);
                    }
                }
            }
            return new CropVisualSpec(block, false, null, 0, 0, true);
        });
    }

    private static BlockState stateForProgress(CropVisualSpec spec, float progress) {
        if (spec.isCropBlock() && spec.block() instanceof CropBlock crop) {
            int age = Mth.clamp((int) Math.floor(progress * (spec.maxAge() + 0.999f)), 0, spec.maxAge());
            return crop.getStateForAge(age);
        }
        if (spec.ageProp() != null) {
            int span = spec.maxAge() - spec.minAge();
            int age = Mth.clamp(spec.minAge() + (int) Math.floor(progress * (span + 0.999f)), spec.minAge(), spec.maxAge());
            return spec.block().defaultBlockState().setValue(spec.ageProp(), age);
        }
        return spec.block().defaultBlockState();
    }
}
