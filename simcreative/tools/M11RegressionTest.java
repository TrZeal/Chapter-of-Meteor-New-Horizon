import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionConstants.EyeRecipe;
import com.cmnh.curvymagic.ascension.AscensionConstants.HatchKind;
import com.cmnh.curvymagic.ascension.AscensionConstants.ResourceVerifyResult;
import com.cmnh.curvymagic.ascension.AscensionConstants.RouteSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.Stage;
import com.cmnh.curvymagic.ascension.AscensionFlightService;
import com.cmnh.curvymagic.ascension.AscensionFlightService.TransferReconcileAction;
import com.cmnh.curvymagic.ascension.AscensionFlightService.TransferReconcileOutcome;
import com.cmnh.curvymagic.ascension.AscensionGeometry;
import com.cmnh.curvymagic.ascension.AscensionGeometry.BlockProbe;
import com.cmnh.curvymagic.ascension.AscensionGeometry.BlueprintData;
import com.cmnh.curvymagic.ascension.AscensionGeometry.ExclusivityResult;
import com.cmnh.curvymagic.ascension.AscensionGeometry.FaultCheckResult;
import com.cmnh.curvymagic.ascension.AscensionGeometry.LaunchPadPartProbe;
import com.cmnh.curvymagic.ascension.AscensionGeometry.LocalVoxel;
import com.cmnh.curvymagic.ascension.AscensionGeometry.PlaneCrossOutcome;
import com.cmnh.curvymagic.ascension.AscensionGeometry.PlaneCrossResult;
import com.cmnh.curvymagic.ascension.AscensionGeometry.RiftColumnQuad;
import com.cmnh.curvymagic.ascension.AscensionGeometry.StageBlueprint;
import com.cmnh.curvymagic.ascension.AscensionGeometry.StructureCheckResult;
import com.cmnh.curvymagic.ascension.AscensionLedgerData;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.EyeCommitReason;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.PendingEyeClaim;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.ReturnRight;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationPhase;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StationRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.StrandedCargoRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.UnderTierConfirm;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageRecord;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.VoyageState;
import com.cmnh.curvymagic.ascension.AscensionLedgerData.WreckageClaim;
import com.cmnh.curvymagic.ascension.AscensionNetwork;
import com.cmnh.curvymagic.ascension.AscensionNetwork.ClientRocketShieldState;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RiftSyncPayload;
import com.cmnh.curvymagic.ascension.AscensionNetwork.RocketShieldSyncPayload;
import com.cmnh.curvymagic.ascension.AscensionStationService;
import com.cmnh.curvymagic.ascension.AscensionStationService.HazardWarningOutcome;
import com.cmnh.curvymagic.ascension.AscensionStationService.LaunchEnergyReadiness;
import com.cmnh.curvymagic.ascension.AscensionStationService.MaintenanceTickResult;
import com.cmnh.curvymagic.ascension.DimensionGateGuard;
import com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge;
import com.cmnh.curvymagic.client.DimensionalRiftRenderer;
import com.cmnh.curvymagic.client.DimensionalRiftRenderer.DryRunReport;
import com.cmnh.curvymagic.client.DimensionalRiftRenderer.LayerBreakdown;
import com.cmnh.curvymagic.client.DimensionalRiftSpec;
import com.cmnh.curvymagic.client.DimensionalRiftSpec.RouteVisualSpec;
import com.cmnh.curvymagic.client.RocketShieldRenderer;
import com.lowdragmc.mbd2.api.pattern.BlockPattern;
import com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern;
import com.lowdragmc.mbd2.api.pattern.MultiblockShapeInfo;
import com.lowdragmc.mbd2.api.pattern.Predicates;
import com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;

/**
 * Offline pure-JVM regression suite for v0.18.0 M11 (spec 11.2 / ABBA Dimensional Ascension Station):
 *   Suite 1: Two-stage structure formation, embedded blueprint, 4-way rotation, cut copper variants,
 *            launch pad PART alignment, shaft clearance, height bounds, 27-port hatch checks & exclusivity.
 *   Suite 2: ABBA persistent ledger (64-bit 3-energy accounting, II-B eye reservation/commit/refund/claim,
 *            voyage state machine, atomic 10-slot cargo handover, III-B return & stranded cargo,
 *            surface visits, NASA T1, Blood Altar T4, full CompoundTag round-trip).
 *   Suite 3: Plane-crossing geometry, 5-second release-then-confirm under-tier state machine, Y>=500 airburst.
 *   Suite 4: Global cross-dimension gate pure logic (DimensionGateGuard.shouldAllowDimensionTravel).
 *   Suite 5: All 7 mandatory fault-injection checks (spec 11.2 L251).
 *   Suite 6: DimensionalRiftSpec & DimensionalRiftRenderer offline vertex dry-run, LOD & BufferSource test.
 */
public final class M11RegressionTest {
    private static final String EXPECTED_BLUEPRINT_SHA256 =
        "8ae04bf6727b061487b05bb345d0821498490e40327a8b801602a0c3d5837f03";

    private static final Direction[] HORIZONTAL_FACINGS = {
        Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private static int passed = 0;

    private static void check(boolean cond, String label) {
        if (!cond) {
            throw new AssertionError("FAILED: " + label);
        }
        passed++;
    }

    private static void checkApprox(double actual, double expected, double eps, String label) {
        if (Double.isNaN(actual) || Math.abs(actual - expected) > eps) {
            throw new AssertionError("FAILED: " + label + " (actual=" + actual + ", expected=" + expected + ")");
        }
        passed++;
    }

    public static void main(String[] args) {
        try {
            LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
            ModList.of(List.of(), List.of());
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();

            runSuite1GeometryAndStructure();
            runSuite2LedgerAndStateMachine();
            runSuite3PlaneCrossingUnderTierAndAirburst();
            runSuite4DimensionGateGuard();
            runSuite5FaultInjections();
            runSuite6RiftRendererAndSpec();
            runSuite7AuditReworkAndEyeHaloRegression();
            runSuite8AuditRound3ClosureRegression();
            runSuite9AuditRound4FinalClosureRegression();
            runSuite10AuditRound5FinalClosureRegression();
            runSuite11AuditRound6FinalClosureRegression();
            runSuite12AuditRound7FinalClosureRegression();
            runSuite13AuditRound8LateSourceRocketRecoveryRegression();
            runSuite14AuditRound9PostBurnFuelSyncAndAntiReboundRegression();
            runSuite15AuditRound10CountdownSlotTransferFuelConservationRegression();
            runSuite16AuditQaDualPreviewAndRound10P2Regression();
            runSuite17MbdGadgetPassthroughAndCreativeOuterBuildRegression();
            runSuite18LiveReverifyFourBlockersClosureRegression();
            runSuite19Audit01812FinalFourFixesAndMixinScopeRegression();
            runSuite20ModuleAInputAssemblyAndP2ChineseMessagesRegression();
            runSuite21ModuleB113R7MaintenanceBufferShieldAndBreachRegression();
            runSuite22ModuleBC72ColumnGeometryAndShieldRendererRegression();
            runSuite23Audit0190ReworkFiveFixesRegression();
            runSuite24Audit0191ReworkFourFixesRegression();
            runSuite25Audit0192FinalClosureRegression();
            runSuite26V0194UnorderedAltarAndRiftLayersRegression();

            System.out.println("M11RegressionTest PASS: " + passed + "/" + passed + " assertions");
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            System.exit(1);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers for synthetic world construction & headless BufferSource
    // -------------------------------------------------------------------------
    private static final class MapWorld {
        final Map<BlockPos, String> blocks = new HashMap<>();
        final Set<BlockPos> fluids = new HashSet<>();
        final Map<BlockPos, int[]> padParts = new HashMap<>();

        BlockProbe blockProbe() {
            return new BlockProbe() {
                @Override
                public String getBlockId(BlockPos pos) {
                    return blocks.getOrDefault(pos, "minecraft:air");
                }

                @Override
                public boolean hasFluid(BlockPos pos) {
                    return fluids.contains(pos);
                }
            };
        }

        LaunchPadPartProbe padProbe() {
            return pos -> padParts.get(pos);
        }
    }

    private static MapWorld buildStageWorld(
        BlueprintData bp,
        StageBlueprint stageBp,
        BlockPos origin,
        Direction facing,
        String cutCopperId,
        List<String> hatchOverrides
    ) {
        MapWorld world = new MapWorld();
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, facing);
        int portIdx = 0;

        for (LocalVoxel v : stageBp.solidVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), facing);
            char sym = v.symbol();
            if (sym == 'c') {
                world.blocks.put(wp, cutCopperId);
            } else if (sym == 'P') {
                String blockId = (hatchOverrides != null && portIdx < hatchOverrides.size())
                    ? hatchOverrides.get(portIdx)
                    : AscensionConstants.DEFAULT_PORT_BLOCK_ID;
                world.blocks.put(wp, blockId);
                portIdx++;
            } else if (sym == 'L') {
                world.blocks.put(wp, AscensionConstants.LAUNCH_PAD_ID);
                int xOff = padCenter.getZ() - wp.getZ();
                int yOff = wp.getX() - padCenter.getX();
                world.padParts.put(wp, new int[]{xOff, yOff});
            } else {
                world.blocks.put(wp, bp.palette().get(sym));
            }
        }
        return world;
    }

    private static VoyageRecord makeVoyage(
        String id,
        UUID controllerUuid,
        BlockPos origin,
        UUID riderUuid,
        UUID teamUuid,
        int rocketTier,
        String eyeId,
        String targetDim,
        boolean isOrbit,
        boolean isStationBuild
    ) {
        CompoundTag sealed = new CompoundTag();
        sealed.putInt("SlotCount", 10);
        sealed.putString("Marker", "cargo_" + id);
        return new VoyageRecord(
            id,
            controllerUuid,
            origin,
            Direction.SOUTH,
            Stage.OUTER,
            origin.offset(0, 3, 0),
            UUID.randomUUID(),
            riderUuid,
            teamUuid,
            rocketTier,
            eyeId,
            targetDim,
            isOrbit,
            isStationBuild,
            AscensionConstants.OVERWORLD_DIMENSION,
            new BlockPos(120, 72, -45),
            819_200L,
            80_000L,
            8_000L,
            5000L,
            sealed,
            2400L,
            false,
            new CompoundTag()
        );
    }

    private static final class HeadlessRealBufferSource extends MultiBufferSource.BufferSource {
        int finishedBatches = 0;

        HeadlessRealBufferSource(
            ByteBufferBuilder sharedBuffer,
            Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> fixedBuffers
        ) {
            super(sharedBuffer, fixedBuffers);
        }

        @Override
        public void endBatch(RenderType renderType) {
            BufferBuilder builder = this.startedBuilders.remove(renderType);
            if (builder != null) {
                MeshData mesh = builder.build();
                if (mesh != null) {
                    mesh.close();
                    finishedBatches++;
                }
            }
            if (this.lastSharedType == renderType) {
                this.lastSharedType = null;
            }
        }
    }

    private static final class CapturingVertexConsumer implements VertexConsumer {
        final List<float[]> positions = new ArrayList<>();
        final List<float[]> uvs = new ArrayList<>();
        final List<Integer> alphas = new ArrayList<>();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            positions.add(new float[]{x, y, z});
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            alphas.add(a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            uvs.add(new float[]{u, v});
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

    private static final class CapturingBufferSource extends MultiBufferSource.BufferSource {
        final Map<RenderType, CapturingVertexConsumer> captured = new HashMap<>();

        CapturingBufferSource(ByteBufferBuilder sharedBuffer) {
            super(sharedBuffer, new Object2ObjectLinkedOpenHashMap<>());
        }

        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            return captured.computeIfAbsent(renderType, k -> new CapturingVertexConsumer());
        }

        @Override
        public void endBatch(RenderType renderType) {
            // Capture-only buffer source; no GL flush needed
        }
    }

    private static double avgYOfFirstVertices(List<float[]> verts, int count) {
        double sum = 0.0;
        for (int i = 0; i < count; i++) {
            sum += verts.get(i)[1];
        }
        return sum / count;
    }

    private static double planetSouthFaceYawDeg(List<float[]> planetVerts) {
        double cx = 0.0, cz = 0.0;
        for (int i = 0; i < 24; i++) {
            cx += planetVerts.get(i)[0];
            cz += planetVerts.get(i)[2];
        }
        cx /= 24.0;
        cz /= 24.0;
        // South face is quad index 4 (vertices 16..19)
        double fx = 0.0, fz = 0.0;
        for (int i = 16; i < 20; i++) {
            fx += planetVerts.get(i)[0];
            fz += planetVerts.get(i)[2];
        }
        fx /= 4.0;
        fz /= 4.0;
        return Math.toDegrees(Math.atan2(fx - cx, fz - cz));
    }

    private static double shortestAngleDegDiff(double aDeg, double bDeg) {
        double d = (bDeg - aDeg) % 360.0;
        if (d > 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return Math.abs(d);
    }

    private static double periodicUnitDiff(double a, double b) {
        double d = Math.abs((b - a) % 1.0);
        return Math.min(d, 1.0 - d);
    }

    // -------------------------------------------------------------------------
    // Suite 1: Two-stage structure formation & AscensionGeometry invariants
    // -------------------------------------------------------------------------
    private static void runSuite1GeometryAndStructure() {
        System.out.println("[Suite 1] AscensionGeometry two-stage formation & invariants...");
        BlueprintData bp = AscensionGeometry.getBlueprint();
        check(bp != null, "embedded dimensional_ascension_blueprint.json loaded");

        // 1a. Inner & Outer blueprint dimensions, origin, controller, solid counts
        StageBlueprint inner = bp.inner();
        StageBlueprint outer = bp.outer();
        check(inner.sizeX() == 17 && inner.sizeY() == 6 && inner.sizeZ() == 34,
            "inner dimensions == 17x6x34");
        check(inner.originX() == 8 && inner.originY() == 0 && inner.originZ() == 8,
            "inner origin == [8,0,8]");
        check(inner.controllerX() == 0 && inner.controllerY() == 3 && inner.controllerZ() == 18,
            "inner controller local == (0,3,18)");
        check(inner.solidCount() == 879, "inner solid voxel count == 879");
        check(inner.portVoxels().size() == 27, "inner port count == 27");
        check(inner.launchPadVoxels().size() == 9, "inner launch pad count == 9");

        check(outer.sizeX() == 45 && outer.sizeY() == 18 && outer.sizeZ() == 48,
            "outer dimensions == 45x18x48");
        check(outer.originX() == 22 && outer.originY() == 0 && outer.originZ() == 22,
            "outer origin == [22,0,22]");
        check(outer.controllerX() == 0 && outer.controllerY() == 3 && outer.controllerZ() == 18,
            "outer controller local == (0,3,18)");
        check(outer.solidCount() == 3367, "outer solid voxel count == 3367");
        check(outer.portVoxels().size() == 27, "outer port count == 27");
        check(outer.launchPadVoxels().size() == 9, "outer launch pad count == 9");
        check(bp.pedestals().size() == 8, "8 clockwise pedestals defined");
        check(bp.allowedHatches().size() == 16, "16 allowed hatches defined (12 single + 4 input assemblies)");
        check(bp.cutCopperVariants().size() == 8, "8 cut copper variants defined");

        // 1b. Four-way horizontal rotation invertibility & originFromController alignment
        BlockPos origin = new BlockPos(100, 64, -200);
        int[][] probeLocals = {{0, 3, 18}, {-7, 0, 20}, {15, 11, -9}, {3, 2, 15}, {0, 0, 0}};
        for (Direction facing : HORIZONTAL_FACINGS) {
            BlockPos ctrlPos = AscensionGeometry.localToWorld(origin, 0, 3, 18, facing);
            BlockPos recoveredOrigin = AscensionGeometry.originFromController(ctrlPos, facing);
            check(origin.equals(recoveredOrigin), "originFromController aligns for facing " + facing);

            for (int[] lc : probeLocals) {
                BlockPos wOff = AscensionGeometry.localToWorldOffset(lc[0], lc[1], lc[2], facing);
                BlockPos back = AscensionGeometry.worldOffsetToLocal(wOff.getX(), wOff.getY(), wOff.getZ(), facing);
                check(back.getX() == lc[0] && back.getY() == lc[1] && back.getZ() == lc[2],
                    "rotation invertible for " + facing + " local=(" + lc[0] + "," + lc[1] + "," + lc[2] + ")");
            }
        }

        // 1c. OUTER-first priority over INNER across all 4 facings
        List<String> baseHatches = List.of(
            "cmnh:energy_input_hatch",
            "cmnh:mana_input_hatch",
            "cmnh:source_input_hatch"
        );
        for (Direction facing : HORIZONTAL_FACINGS) {
            BlockPos ctrlPos = AscensionGeometry.localToWorld(origin, 0, 3, 18, facing);
            MapWorld outerWorld = buildStageWorld(bp, outer, origin, facing, "minecraft:cut_copper", baseHatches);
            StructureCheckResult outerRes = AscensionGeometry.checkStructure(
                bp, ctrlPos, facing, -64, 320, outerWorld.blockProbe(), outerWorld.padProbe()
            );
            check(outerRes.stage() == Stage.OUTER && outerRes.isFormed(),
                "full outer structure forms Stage.OUTER for facing " + facing);
            check(outerRes.launchpadAllPositions().size() == 9 && outerRes.pedestalPositions().size() == 8,
                "outer result captures 9 pad blocks and 8 pedestals for " + facing);

            // Remove one outer-only voxel -> must fall back to Stage.INNER
            Set<BlockPos> innerCoords = new HashSet<>();
            for (LocalVoxel v : inner.solidVoxels()) {
                innerCoords.add(AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), facing));
            }
            BlockPos outerOnlyPos = null;
            for (LocalVoxel v : outer.solidVoxels()) {
                BlockPos wp = AscensionGeometry.localToWorld(origin, v.lx(), v.ly(), v.lz(), facing);
                if (!innerCoords.contains(wp)) {
                    outerOnlyPos = wp;
                    break;
                }
            }
            check(outerOnlyPos != null, "located outer-only voxel for fallback test");
            outerWorld.blocks.remove(outerOnlyPos);
            StructureCheckResult fallbackRes = AscensionGeometry.checkStructure(
                bp, ctrlPos, facing, -64, 320, outerWorld.blockProbe(), outerWorld.padProbe()
            );
            check(fallbackRes.stage() == Stage.INNER && fallbackRes.outerMissingPos() != null,
                "missing outer-only block falls back to Stage.INNER for facing " + facing);
        }

        // 1d. All 8 cut copper variants accepted; non-cut copper rejected
        BlockPos ctrlSouth = AscensionGeometry.localToWorld(origin, 0, 3, 18, Direction.SOUTH);
        for (String copperVariant : AscensionConstants.CUT_COPPER_VARIANTS) {
            MapWorld w = buildStageWorld(bp, inner, origin, Direction.SOUTH, copperVariant, baseHatches);
            StructureCheckResult r = AscensionGeometry.checkStructure(
                bp, ctrlSouth, Direction.SOUTH, -64, 320, w.blockProbe(), w.padProbe()
            );
            check(r.stage() == Stage.INNER, "cut copper variant accepted: " + copperVariant);
        }
        MapWorld badCopperWorld = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:copper_block", baseHatches);
        StructureCheckResult badCopperRes = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, badCopperWorld.blockProbe(), badCopperWorld.padProbe()
        );
        check(badCopperRes.stage() == Stage.NONE, "non-cut copper block rejected");

        // 1e. LaunchPadBlock PART exact matching (north(xOff).east(yOff)) & wrong PART rejection
        MapWorld badPadCorner = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        BlockPos padCorner = AscensionGeometry.localToWorld(origin, 1, 3, 1, Direction.SOUTH);
        badPadCorner.padParts.put(padCorner, new int[]{1, 1}); // wrong sign: north(1).east(1) != (x+1, z+1)
        StructureCheckResult badPadCornerRes = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, badPadCorner.blockProbe(), badPadCorner.padProbe()
        );
        check(badPadCornerRes.stage() == Stage.NONE, "wrong LaunchPad PART on corner rejected");

        MapWorld badPadCenter = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, Direction.SOUTH);
        badPadCenter.padParts.put(padCenter, new int[]{0, 1});
        StructureCheckResult badPadCenterRes = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, badPadCenter.blockProbe(), badPadCenter.padProbe()
        );
        check(badPadCenterRes.stage() == Stage.NONE, "non-CENTER LaunchPad PART at pad center rejected");

        MapWorld nullPadPart = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        nullPadPart.padParts.remove(padCorner);
        StructureCheckResult nullPadRes = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, nullPadPart.blockProbe(), nullPadPart.padProbe()
        );
        check(nullPadRes.stage() == Stage.NONE, "missing/null LaunchPad PART rejected");

        // 1f. Clearance [-3..3]x[3..30] solid/fluid obstruction rejected; pad exemption [-1..1]x[3] allowed
        MapWorld solidClearance = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        solidClearance.blocks.put(AscensionGeometry.localToWorld(origin, 0, 4, 0, Direction.SOUTH), "minecraft:stone");
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, solidClearance.blockProbe(), solidClearance.padProbe()).stage() == Stage.NONE,
            "solid block at clearance (0,4,0) rejected");

        MapWorld edgeClearance = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        edgeClearance.blocks.put(AscensionGeometry.localToWorld(origin, 3, 30, -3, Direction.SOUTH), "minecraft:glass");
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, edgeClearance.blockProbe(), edgeClearance.padProbe()).stage() == Stage.NONE,
            "solid block at clearance corner (3,30,-3) rejected");

        MapWorld fluidClearance = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        fluidClearance.fluids.add(AscensionGeometry.localToWorld(origin, -2, 12, 2, Direction.SOUTH));
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, fluidClearance.blockProbe(), fluidClearance.padProbe()).stage() == Stage.NONE,
            "fluid inside clearance box rejected");

        // Outer border right outside clearance (4, 10, 0) does not obstruct
        MapWorld outsideClearance = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        outsideClearance.blocks.put(AscensionGeometry.localToWorld(origin, 4, 10, 0, Direction.SOUTH), "minecraft:stone");
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, outsideClearance.blockProbe(), outsideClearance.padProbe()).stage() == Stage.INNER,
            "block outside clearance box (4,10,0) allowed while pad exemption [-1..1]x[3] passes");

        // 1g. Height safety ceiling: O.y + 31 >= 500 rejected
        check(AscensionGeometry.isValidOriginHeight(468, -64, 512), "O.y=468 (468+31=499 < 500) valid");
        check(!AscensionGeometry.isValidOriginHeight(469, -64, 512), "O.y=469 (469+31=500 >= 500) rejected");
        check(!AscensionGeometry.isValidOriginHeight(480, -64, 512), "O.y=480 rejected");
        BlockPos highOrigin = new BlockPos(0, 469, 0);
        BlockPos highCtrl = AscensionGeometry.localToWorld(highOrigin, 0, 3, 18, Direction.SOUTH);
        MapWorld highWorld = buildStageWorld(bp, inner, highOrigin, Direction.SOUTH, "minecraft:cut_copper", baseHatches);
        check(AscensionGeometry.checkStructure(bp, highCtrl, Direction.SOUTH, -64, 512, highWorld.blockProbe(), highWorld.padProbe()).stage() == Stage.NONE,
            "checkStructure rejects O.y + 31 >= 500");

        // 1h. 27 P ports: missing any of FE/Mana/Source rejected; all 12 hatch types mixed allowed
        List<List<String>> missingOneKindSets = List.of(
            List.of("cmnh:mana_input_hatch", "cmnh:source_input_hatch"),
            List.of("cmnh:energy_input_hatch", "cmnh:source_input_hatch"),
            List.of("cmnh:energy_input_hatch", "cmnh:mana_input_hatch")
        );
        for (int i = 0; i < missingOneKindSets.size(); i++) {
            MapWorld w = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", missingOneKindSets.get(i));
            StructureCheckResult r = AscensionGeometry.checkStructure(
                bp, ctrlSouth, Direction.SOUTH, -64, 320, w.blockProbe(), w.padProbe()
            );
            check(r.stage() == Stage.NONE, "missing hatch kind case #" + i + " rejected");
        }

        List<String> all16Hatches = new ArrayList<>(AscensionConstants.ALLOWED_HATCHES);
        check(all16Hatches.size() == 16, "all 16 hatches (12 single + 4 assemblies) enumerated");
        MapWorld mixed16World = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper", all16Hatches);
        StructureCheckResult mixed16Res = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, mixed16World.blockProbe(), mixed16World.padProbe()
        );
        check(mixed16Res.stage() == Stage.INNER
                && mixed16Res.discoveredHatches().size() == 16
                && mixed16Res.hasEnergyHatch() && mixed16Res.hasManaHatch() && mixed16Res.hasSourceHatch(),
            "all 16 hatch tiers/kinds mixed in 27 P ports accepted");

        // Cross-tier mix (e.g. EV Energy + LV Mana + HV Source)
        MapWorld crossTierWorld = buildStageWorld(bp, inner, origin, Direction.SOUTH, "minecraft:cut_copper",
            List.of("cmnh:ev_energy_input_hatch", "cmnh:mana_input_hatch", "cmnh:hv_source_input_hatch"));
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, crossTierWorld.blockProbe(), crossTierWorld.padProbe()).stage() == Stage.INNER,
            "cross-tier EV/LV/HV hatch mix accepted");

        // Verify HatchKind classification for all 16 (single hatches via classifyHatch, assemblies via classifyHatchKinds)
        for (String h : AscensionConstants.ALLOWED_HATCHES) {
            check(!AscensionConstants.classifyHatchKinds(h).isEmpty(), "classifyHatchKinds non-empty for " + h);
            if (!AscensionConstants.isInputAssembly(h)) {
                check(AscensionConstants.classifyHatch(h) != null, "classifyHatch non-null for single hatch " + h);
            }
        }
        check(AscensionConstants.classifyHatch("minecraft:polished_deepslate") == null,
            "classifyHatch null for filler block");

        // 1i. Dual-controller anti-sharing exclusivity (shared hatch or shared launch pad rejected)
        BlockPos h1 = new BlockPos(10, 64, 10);
        BlockPos h2 = new BlockPos(11, 64, 10);
        BlockPos p1 = new BlockPos(20, 67, 20);
        BlockPos p2 = new BlockPos(21, 67, 20);

        ExclusivityResult okEx = AscensionGeometry.checkExclusivity(
            Set.of(h1.asLong()), Set.of(p1.asLong()), List.of(h2), List.of(p2)
        );
        check(okEx.allowed() && okEx.conflictPos() == null, "disjoint controllers pass checkExclusivity");

        ExclusivityResult hatchConflict = AscensionGeometry.checkExclusivity(
            Set.of(h1.asLong()), Set.of(p1.asLong()), List.of(h1, h2), List.of(p2)
        );
        check(!hatchConflict.allowed() && h1.equals(hatchConflict.conflictPos()),
            "shared hatch between two controllers rejected by checkExclusivity");

        ExclusivityResult padConflict = AscensionGeometry.checkExclusivity(
            Set.of(h1.asLong()), Set.of(p1.asLong()), List.of(h2), List.of(p1, p2)
        );
        check(!padConflict.allowed() && p1.equals(padConflict.conflictPos()),
            "shared launch pad between two controllers rejected by checkExclusivity");
    }

    // -------------------------------------------------------------------------
    // Suite 2: ABBA Ledger, 64-bit Energy, II-B Eye, III-B Return & NBT Round-Trip
    // -------------------------------------------------------------------------
    private static void runSuite2LedgerAndStateMachine() {
        System.out.println("[Suite 2] AscensionLedgerData ABBA accounting, II-B/III-B & NBT...");
        AscensionLedgerData ledger = AscensionLedgerData.createForTest();

        BlockPos ctrlPos = new BlockPos(0, 67, 18);
        BlockPos origin = new BlockPos(0, 64, 0);
        StationRecord station = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());

        // 2a. 64-bit long batched accounting, min ratio, high->low target preserves surplus
        long addedFe1 = ledger.depositEnergy(ctrlPos, 2_500_000_000L);
        long addedFe2 = ledger.depositEnergy(ctrlPos, 3_000_000_000L);
        check(addedFe1 == 2_500_000_000L && addedFe2 == 3_000_000_000L && station.accountFe == 5_500_000_000L,
            "64-bit long FE batched deposit exceeds 32-bit int without overflow");

        ledger.depositMana(ctrlPos, 1_000_000L);
        ledger.depositMana(ctrlPos, 800_000L);
        ledger.depositSource(ctrlPos, 40_000L);
        check(station.accountMana == 1_800_000L && station.accountSource == 40_000L,
            "Mana & Source batched deposit exact");

        // Ratio is min(FE, Mana, Source) against Glacio (51.2M / 1.8M / 160K): FE=1.0, Mana=1.0, Source=0.25
        double ratio = ledger.computeChargeRatio(ctrlPos, 51_200_000L, 1_800_000L, 160_000L);
        checkApprox(ratio, 0.25, 1e-9, "computeChargeRatio returns minimum of three ratios (0.25)");

        // Insufficient energy cannot consume (atomic)
        check(!ledger.consumeEnergyForTarget(ctrlPos, 51_200_000L, 1_800_000L, 160_000L),
            "insufficient Source rejects consumeEnergyForTarget without partial deduction");
        check(station.accountFe == 5_500_000_000L && station.accountMana == 1_800_000L && station.accountSource == 40_000L,
            "balances unchanged after rejected consumeEnergyForTarget");

        // Top up Source to Glacio level, then switch to cheaper Moon target (819_200 / 80_000 / 8_000) -> surplus retained
        ledger.depositSource(ctrlPos, 120_000L);
        checkApprox(ledger.computeChargeRatio(ctrlPos, 51_200_000L, 1_800_000L, 160_000L), 1.0, 1e-9,
            "charge ratio reaches 1.0 when all three energies funded");
        check(ledger.consumeEnergyForTarget(ctrlPos, 819_200L, 80_000L, 8_000L),
            "high-cost balance switching to low-cost target succeeds");
        check(station.accountFe == 5_500_000_000L - 819_200L
                && station.accountMana == 1_720_000L
                && station.accountSource == 152_000L,
            "switching from high-cost to low-cost preserves exact surplus difference");

        // Saturation test on separate station
        BlockPos satPos = new BlockPos(500, 67, 500);
        StationRecord satStation = ledger.getOrCreateStation(satPos, UUID.randomUUID());
        ledger.depositEnergy(satPos, Long.MAX_VALUE - 10L);
        long satAdded = ledger.depositEnergy(satPos, 100L);
        check(satAdded == 10L && satStation.accountFe == Long.MAX_VALUE, "64-bit energy deposit saturates safely");

        // Dual-controller claim exclusivity through ledger
        BlockPos ctrlB = new BlockPos(30, 67, 18);
        BlockPos sharedHatch = new BlockPos(10, 64, 25);
        BlockPos padA = new BlockPos(0, 67, 0);
        BlockPos padB = new BlockPos(30, 67, 0);
        check(ledger.claimStationComponents(ctrlPos, List.of(sharedHatch), List.of(padA)).allowed(),
            "controller A claims hatch and pad");
        check(!ledger.claimStationComponents(ctrlB, List.of(sharedHatch), List.of(padB)).allowed(),
            "controller B rejected when sharing hatch with controller A");
        check(!ledger.claimStationComponents(ctrlB, List.of(new BlockPos(35, 64, 25)), List.of(padA)).allowed(),
            "controller B rejected when sharing launch pad with controller A");

        // 2b. II-B Eye consumption & refund state machine (idempotency + broken controller PendingEyeClaim)
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID team1 = UUID.randomUUID();
        UUID team2 = UUID.randomUUID();

        // Case 1: Reserve -> commit TRANSFER_COMMITTED (idempotent, no double deduction)
        station.insertedEyeId = "cmnh:eye_moon";
        VoyageRecord vCommit = makeVoyage("v_commit", station.controllerUuid, origin, playerA, team1, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        check(ledger.registerVoyage(vCommit), "register v_commit");
        check(!ledger.registerVoyage(vCommit), "duplicate voyageId rejected");
        check(ledger.reserveEyeForVoyage(ctrlPos, "v_commit"), "reserve eye for v_commit");
        check(!ledger.commitEyeConsumption("v_commit", null), "null EyeCommitReason rejected");
        check(ledger.commitEyeConsumption("v_commit", EyeCommitReason.TRANSFER_COMMITTED),
            "II-B commit TRANSFER_COMMITTED consumes eye once");
        check(station.insertedEyeId == null && station.eyeReservedByVoyageId == null
                && vCommit.eyeSettled && vCommit.eyeConsumed,
            "controller eye slot cleared and voyage marked consumed");
        check(!ledger.commitEyeConsumption("v_commit", EyeCommitReason.TRANSFER_COMMITTED),
            "II-B duplicate commit blocked (idempotent)");
        check(!ledger.refundEyeOnAbort("v_commit", playerA),
            "II-B refund blocked after committed consumption");

        // Case 2: Reserve -> commit CONFIRMED_UNDER_TIER_BURST
        station.insertedEyeId = "cmnh:eye_mars";
        VoyageRecord vBurst = makeVoyage("v_burst", station.controllerUuid, origin, playerA, team1, 1,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        check(ledger.registerVoyage(vBurst) && ledger.reserveEyeForVoyage(ctrlPos, "v_burst"),
            "reserve eye for under-tier burst voyage");
        check(ledger.commitEyeConsumption("v_burst", EyeCommitReason.CONFIRMED_UNDER_TIER_BURST),
            "II-B commit CONFIRMED_UNDER_TIER_BURST consumes eye once");
        check(!ledger.commitEyeConsumption("v_burst", EyeCommitReason.CONFIRMED_UNDER_TIER_BURST),
            "II-B duplicate under-tier burst commit blocked");

        // Case 3: Reserve -> abort on intact station -> eye unlocked back to slot (idempotent)
        station.insertedEyeId = "cmnh:eye_venus";
        VoyageRecord vAbort = makeVoyage("v_abort", station.controllerUuid, origin, playerA, team1, 3,
            "cmnh:eye_venus", "ad_astra:venus", false, false);
        check(ledger.registerVoyage(vAbort) && ledger.reserveEyeForVoyage(ctrlPos, "v_abort"),
            "reserve eye for abortable voyage");
        check(ledger.refundEyeOnAbort("v_abort", playerA), "II-B abort refunds eye to intact station slot");
        check("cmnh:eye_venus".equals(station.insertedEyeId) && station.eyeReservedByVoyageId == null
                && vAbort.eyeSettled && !vAbort.eyeConsumed,
            "intact station retains refunded eye and unlocks reservation");
        check(!ledger.refundEyeOnAbort("v_abort", playerA), "II-B duplicate abort refund blocked (idempotent)");
        check(!ledger.commitEyeConsumption("v_abort", EyeCommitReason.TRANSFER_COMMITTED),
            "II-B commit blocked after abort refund");

        // Case 4: Controller destroyed -> abort routes to unique PendingEyeClaim
        BlockPos brokenCtrl = new BlockPos(80, 67, 18);
        StationRecord brokenStation = ledger.getOrCreateStation(brokenCtrl, UUID.randomUUID());
        brokenStation.insertedEyeId = "cmnh:eye_glacio";
        VoyageRecord vBroken = makeVoyage("v_broken", brokenStation.controllerUuid, new BlockPos(80, 64, 0),
            playerA, team1, 4, "cmnh:eye_glacio", "ad_astra:glacio", false, false);
        check(ledger.registerVoyage(vBroken) && ledger.reserveEyeForVoyage(brokenCtrl, "v_broken"),
            "reserve eye on soon-to-be-broken controller");
        ledger.markStationDestroyed(brokenCtrl);
        check(ledger.refundEyeOnAbort("v_broken", playerA), "abort on destroyed controller creates PendingEyeClaim");
        check(ledger.getUnclaimedPendingEyes(playerA).size() == 1, "exactly 1 PendingEyeClaim queued");
        check(ledger.claimPendingEyeOnce(playerB, "v_broken") == null, "non-owner cannot claim PendingEyeClaim");
        PendingEyeClaim eyeClaim = ledger.claimPendingEyeOnce(playerA, "v_broken");
        check(eyeClaim != null && "cmnh:eye_glacio".equals(eyeClaim.eyeItemId), "owner claims PendingEyeClaim once");
        check(ledger.claimPendingEyeOnce(playerA, "v_broken") == null, "second PendingEyeClaim claim blocked");

        // 2c. Voyage state machine legal/illegal transitions, atomic 10-slot handover & departure wreckage
        VoyageRecord vSm = makeVoyage("v_sm", station.controllerUuid, origin, playerA, team1, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        check(ledger.registerVoyage(vSm), "register v_sm");
        check(!ledger.transitionVoyage("v_sm", VoyageState.LANDED), "illegal RESERVED->LANDED rejected");
        check(!ledger.transitionVoyage("v_sm", VoyageState.SETTLED), "illegal RESERVED->SETTLED rejected");
        check(!ledger.transitionVoyage("v_sm", VoyageState.RESERVED), "self RESERVED->RESERVED rejected");
        check(ledger.transitionVoyage("v_sm", VoyageState.IGNITED), "legal RESERVED->IGNITED");
        check(!ledger.transitionVoyage("v_sm", VoyageState.LANDED), "illegal IGNITED->LANDED rejected");
        check(ledger.transitionVoyage("v_sm", VoyageState.TRANSFERRING), "legal IGNITED->TRANSFERRING");
        check(ledger.transitionVoyage("v_sm", VoyageState.LANDED), "legal TRANSFERRING->LANDED");
        check(ledger.transitionVoyage("v_sm", VoyageState.RECOVERING), "legal LANDED->RECOVERING");
        check(ledger.transitionVoyage("v_sm", VoyageState.LANDED), "legal RECOVERING->LANDED (channel canceled)");
        check(ledger.transitionVoyage("v_sm", VoyageState.RECOVERING), "legal LANDED->RECOVERING retry");
        check(ledger.transitionVoyage("v_sm", VoyageState.SETTLED), "legal RECOVERING->SETTLED");
        check(!ledger.transitionVoyage("v_sm", VoyageState.LANDED), "terminal SETTLED->LANDED rejected");

        // Atomic 10-slot handover & audit freeze
        check(ledger.markCargoHandedOverOnce("v_sm"), "10-slot cargo atomic handover succeeds once");
        check(!ledger.markCargoHandedOverOnce("v_sm"), "second 10-slot cargo handover blocked (anti-dupe)");
        VoyageRecord vAudit = makeVoyage("v_audit", station.controllerUuid, origin, playerA, team1, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        ledger.registerVoyage(vAudit);
        ledger.freezeVoyageForAudit("v_audit");
        check(!ledger.markCargoHandedOverOnce("v_audit"), "audit-frozen voyage blocks cargo handover");

        // Departure wreckage single claim
        CompoundTag wreckInv = new CompoundTag();
        wreckInv.putInt("Slots", 10);
        WreckageClaim wreck = new WreckageClaim("v_burst", playerA, AscensionConstants.OVERWORLD_DIMENSION, origin, wreckInv);
        check(ledger.recordWreckageClaim(wreck), "record departure WreckageClaim");
        check(!ledger.recordWreckageClaim(wreck), "duplicate WreckageClaim rejected");
        check(ledger.claimWreckageOnce(playerB, "v_burst") == null, "other player cannot claim WreckageClaim");
        WreckageClaim claimedWreck = ledger.claimWreckageOnce(playerA, "v_burst");
        check(claimedWreck != null && claimedWreck.tenSlotInventoryTag.getInt("Slots") == 10,
            "owner claims departure wreckage once with 10-slot payload");
        check(ledger.claimWreckageOnce(playerA, "v_burst") == null, "second wreckage claim blocked (anti-dupe)");

        // 2d. III-B ReturnRight (normal vs /cmnh return), StrandedCargoRecord proximity & death semantics
        BlockPos marsLanding = new BlockPos(120, 72, -45);
        ReturnRight normalRight = new ReturnRight(
            playerA, "v_sm", "ad_astra:mars", marsLanding,
            AscensionConstants.OVERWORLD_DIMENSION, origin.above(3), ctrlPos
        );
        ledger.grantReturnRight(normalRight);
        check(ledger.acquireReturnLock(playerA, false), "normal return acquires ReturnRight lock");
        check(!ledger.acquireReturnLock(playerA, true), "concurrent /cmnh return blocked while normal return locked");
        ledger.releaseReturnLock(playerA);
        check(ledger.acquireReturnLock(playerA, false), "re-acquire normal return after release");
        ReturnRight consumedNormal = ledger.consumeReturnRight(playerA);
        check(consumedNormal != null && !consumedNormal.emergencyMode && ledger.getReturnRight(playerA) == null,
            "normal return consumes ReturnRight and returns with uncollected rocket & cargo");

        // /cmnh return emergency mode -> parks StrandedCargoRecord at original dimension & coordinates
        ReturnRight emergencyRight = new ReturnRight(
            playerA, "v_emerg", "ad_astra:mars", marsLanding,
            AscensionConstants.OVERWORLD_DIMENSION, origin.above(3), ctrlPos
        );
        ledger.grantReturnRight(emergencyRight);
        check(ledger.acquireReturnLock(playerA, true), "/cmnh return acquires emergency lock");
        ReturnRight consumedEmerg = ledger.consumeReturnRight(playerA);
        check(consumedEmerg != null && consumedEmerg.emergencyMode, "/cmnh return consumes ReturnRight in emergencyMode");

        CompoundTag cargoTag = new CompoundTag();
        cargoTag.putString("Item0", "ad_astra:desh_ingot");
        StrandedCargoRecord stranded = new StrandedCargoRecord(
            "v_emerg", playerA, "ad_astra:mars", marsLanding,
            "ad_astra:tier_2_rocket", 2, 1850L, cargoTag
        );
        check(ledger.parkStrandedCargo(stranded), "park StrandedCargoRecord on /cmnh return");
        check(!ledger.parkStrandedCargo(stranded), "duplicate StrandedCargoRecord rejected");
        check(ledger.claimStrandedCargoIfNearby(playerA, "v_emerg", AscensionConstants.OVERWORLD_DIMENSION,
            marsLanding, AscensionFlightService.STRANDED_CLAIM_MAX_DIST) == null,
            "cross-dimension remote claim of StrandedCargoRecord rejected");
        check(ledger.claimStrandedCargoIfNearby(playerA, "v_emerg", "ad_astra:mars",
            marsLanding.offset(20, 0, 0), AscensionFlightService.STRANDED_CLAIM_MAX_DIST) == null,
            "out-of-range remote claim of StrandedCargoRecord rejected");
        check(ledger.claimStrandedCargoIfNearby(playerB, "v_emerg", "ad_astra:mars",
            marsLanding, AscensionFlightService.STRANDED_CLAIM_MAX_DIST) == null,
            "other player physical claim of StrandedCargoRecord rejected");
        StrandedCargoRecord claimedCargo = ledger.claimStrandedCargoIfNearby(
            playerA, "v_emerg", "ad_astra:mars", marsLanding.offset(5, 0, 0), AscensionFlightService.STRANDED_CLAIM_MAX_DIST
        );
        check(claimedCargo != null && claimedCargo.remainingFuelMb == 1850L
                && "ad_astra:desh_ingot".equals(claimedCargo.cargoInventoryTag.getString("Item0")),
            "owner physical proximity claim of StrandedCargoRecord succeeds once");
        check(ledger.claimStrandedCargoIfNearby(playerA, "v_emerg", "ad_astra:mars",
            marsLanding, AscensionFlightService.STRANDED_CLAIM_MAX_DIST) == null,
            "second claim of StrandedCargoRecord blocked");

        // Death revokes ReturnRight ONLY while preserving unclaimed StrandedCargoRecord
        ledger.grantReturnRight(new ReturnRight(
            playerA, "v_death", "ad_astra:venus", new BlockPos(10, 80, 10),
            AscensionConstants.OVERWORLD_DIMENSION, origin, ctrlPos
        ));
        ledger.parkStrandedCargo(new StrandedCargoRecord(
            "v_death", playerA, "ad_astra:venus", new BlockPos(10, 80, 10),
            "ad_astra:tier_3_rocket", 3, 2100L, cargoTag
        ));
        check(ledger.revokeReturnRightOnDeath(playerA), "death revokes active ReturnRight");
        check(ledger.getReturnRight(playerA) == null, "ReturnRight absent after death");
        check(ledger.getUnclaimedStrandedCargos(playerA).size() == 1,
            "unclaimed StrandedCargoRecord preserved after death");

        // 2e. Surface visits (surface only, no orbit, no cross-team carry), NASA T1 & Blood Altar T4
        check(ledger.recordSurfaceVisit(playerA, team1, "ad_astra:moon"), "surface landing ad_astra:moon recorded");
        check(!ledger.recordSurfaceVisit(playerA, team1, "ad_astra:moon_orbit"), "orbit landing ad_astra:moon_orbit rejected");
        check(!ledger.recordSurfaceVisit(playerA, team1, "ad_astra:earth_orbit"), "orbit landing ad_astra:earth_orbit rejected");
        check(!ledger.recordSurfaceVisit(playerA, team1, "unknown:planet"), "unknown dimension visit rejected");
        check(ledger.hasSurfaceVisit(playerA, team1, "ad_astra:moon"), "playerA has moon surface visit");
        check(ledger.hasSurfaceVisit(playerB, team1, "ad_astra:moon"), "teammate playerB shares team1 moon visit");
        check(!ledger.hasSurfaceVisit(playerB, team2, "ad_astra:moon"),
            "switching team does NOT carry old team1 surface visit to team2");
        check(ledger.hasSurfaceVisit(playerA, team2, "ad_astra:moon"),
            "playerA personal surface visit retained across team switch");

        check(ledger.recordNasaT1Craft(playerA, team1), "NASA T1 certification recorded");
        check(ledger.hasNasaT1Certification(playerA, team1) && ledger.hasNasaT1Certification(playerB, team1),
            "NASA T1 certification shared within current team");
        check(!ledger.hasNasaT1Certification(playerB, team2),
            "NASA T1 team certification does not leak across team switch");

        check(ledger.recordBloodAltarTier4(team1), "Blood Altar Tier 4 recorded for team1");
        check(ledger.hasBloodAltarTier4(team1) && !ledger.hasBloodAltarTier4(team2) && !ledger.hasBloodAltarTier4(null),
            "Blood Altar Tier 4 strictly scoped to certified team");

        // 2f. Full CompoundTag serialization round-trip
        ledger.registerUnderTierPrompt(playerB, UUID.randomUUID(), "ad_astra:mars", 9000L);
        CompoundTag savedTag = ledger.save(new CompoundTag(), null);
        AscensionLedgerData reloaded = AscensionLedgerData.load(savedTag, null);

        StationRecord reloadedStation = reloaded.getStation(ctrlPos);
        check(reloadedStation != null
                && reloadedStation.accountFe == station.accountFe
                && reloadedStation.accountMana == station.accountMana
                && reloadedStation.accountSource == station.accountSource
                && "cmnh:eye_venus".equals(reloadedStation.insertedEyeId),
            "StationRecord 64-bit balances & eye survive CompoundTag round-trip");
        VoyageRecord reloadedVoyage = reloaded.getVoyage("v_sm");
        check(reloadedVoyage != null && reloadedVoyage.state == VoyageState.SETTLED && reloadedVoyage.cargoHandedOver,
            "VoyageRecord state & handover flag survive CompoundTag round-trip");
        check(reloaded.hasSurfaceVisit(playerA, team1, "ad_astra:moon")
                && !reloaded.hasSurfaceVisit(playerB, team2, "ad_astra:moon")
                && reloaded.hasNasaT1Certification(playerA, team1)
                && reloaded.hasBloodAltarTier4(team1),
            "surface visits, NASA T1 & Blood Altar T4 survive CompoundTag round-trip");
        check(reloaded.getUnclaimedStrandedCargos(playerA).size() == 1
                && reloaded.getUnclaimedStrandedCargos(playerA).get(0).remainingFuelMb == 2100L,
            "StrandedCargoRecord survives CompoundTag round-trip");
        check(reloaded.getUnderTierConfirm(playerB) != null
                && "ad_astra:mars".equals(reloaded.getUnderTierConfirm(playerB).targetDimension),
            "UnderTierConfirm survives CompoundTag round-trip");
    }

    // -------------------------------------------------------------------------
    // Suite 3: Plane-crossing geometry, 5s under-tier confirm & Y>=500 airburst
    // -------------------------------------------------------------------------
    private static void runSuite3PlaneCrossingUnderTierAndAirburst() {
        System.out.println("[Suite 3] Plane crossing, 5s under-tier confirm & Y>=500 airburst...");
        double ox = 10.0, oy = 64.0, oz = 20.0; // H = 87.0, center = (10.5, 20.5)

        // 3a. evaluatePlaneCrossing
        PlaneCrossResult centerHit = AscensionGeometry.evaluatePlaneCrossing(
            10.5, 86.0, 20.5, 10.5, 88.0, 20.5, ox, oy, oz
        );
        check(centerHit.hitThroat() && centerHit.outcome() == PlaneCrossOutcome.HIT_THROAT,
            "vertical center upward crossing hits throat");
        checkApprox(centerHit.intersectY(), 87.0, 1e-9, "intersectY == O.y + 23");
        checkApprox(centerHit.distSq(), 0.0, 1e-9, "center crossing distSq == 0");

        PlaneCrossResult exactPlaneY1 = AscensionGeometry.evaluatePlaneCrossing(
            10.5, 86.5, 20.5, 10.5, 87.0, 20.5, ox, oy, oz
        );
        check(exactPlaneY1.hitThroat(), "exact y0 < H == y1 upward crossing hits throat");

        PlaneCrossResult boundaryHit = AscensionGeometry.evaluatePlaneCrossing(
            12.0, 86.0, 20.5, 12.0, 88.0, 20.5, ox, oy, oz
        );
        check(boundaryHit.hitThroat() && Math.abs(boundaryHit.distSq() - 2.25) < 1e-9,
            "exact radius 1.5 (distSq == 2.25) hits throat");

        PlaneCrossResult sweptAngledHit = AscensionGeometry.evaluatePlaneCrossing(
            8.5, 85.0, 20.5, 12.5, 89.0, 20.5, ox, oy, oz
        );
        check(sweptAngledHit.hitThroat() && Math.abs(sweptAngledHit.distSq()) < 1e-9,
            "swept angled segment intersecting center at H hits throat");

        PlaneCrossResult outsideMiss = AscensionGeometry.evaluatePlaneCrossing(
            12.01, 86.0, 20.5, 12.01, 88.0, 20.5, ox, oy, oz
        );
        check(outsideMiss.outcome() == PlaneCrossOutcome.MISSED_THROAT_ABORT && outsideMiss.distSq() > 2.25,
            "distSq > 2.25 returns MISSED_THROAT_ABORT");

        check(AscensionGeometry.evaluatePlaneCrossing(10.5, 88.0, 20.5, 10.5, 86.0, 20.5, ox, oy, oz)
                .outcome() == PlaneCrossOutcome.NOT_CROSSED,
            "downward crossing returns NOT_CROSSED");
        check(AscensionGeometry.evaluatePlaneCrossing(10.0, 87.0, 20.5, 11.0, 87.0, 20.5, ox, oy, oz)
                .outcome() == PlaneCrossOutcome.NOT_CROSSED,
            "horizontal movement at y=H returns NOT_CROSSED");
        check(AscensionGeometry.evaluatePlaneCrossing(10.5, 87.0, 20.5, 10.5, 89.0, 20.5, ox, oy, oz)
                .outcome() == PlaneCrossOutcome.NOT_CROSSED,
            "starting on y0 == H returns NOT_CROSSED");
        check(AscensionGeometry.evaluatePlaneCrossing(10.5, 80.0, 20.5, 10.5, 86.99, 20.5, ox, oy, oz)
                .outcome() == PlaneCrossOutcome.NOT_CROSSED,
            "segment below H returns NOT_CROSSED");
        check(AscensionGeometry.evaluatePlaneCrossing(10.5, 87.01, 20.5, 10.5, 95.0, 20.5, ox, oy, oz)
                .outcome() == PlaneCrossOutcome.NOT_CROSSED,
            "segment above H returns NOT_CROSSED");

        // 3b. Under-tier 5-second release-then-confirm state machine
        int underTierCode = AscensionGeometry.validateFlightPrereqs(
            AscensionConstants.OVERWORLD_DIMENSION, "ad_astra:mars", "cmnh:eye_mars",
            Stage.OUTER, 1, true, false, true, Set.of("ad_astra:moon"),
            3_276_800L, 240_000L, 18_000L
        );
        check(underTierCode == AscensionGeometry.ERR_UNDER_TIER_ROCKET,
            "T1 rocket targeting Mars (T2) triggers ERR_UNDER_TIER_ROCKET");

        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        UUID rider = UUID.randomUUID();
        UUID rocket = UUID.randomUUID();
        UnderTierConfirm prompt = ledger.registerUnderTierPrompt(rider, rocket, "ad_astra:mars", 1000L);
        check(prompt.expireTick == 1100L && !prompt.releasedAfterPrompt,
            "initial under-tier stop sets 100-tick (5s) window with releasedAfterPrompt=false");
        check(!ledger.tryConsumeUnderTierConfirm(rider, rocket, "ad_astra:mars", 1010L),
            "holding key without release cannot force launch");
        check(ledger.markUnderTierKeyReleased(rider, rocket, 1020L),
            "key release within 5s window recorded");
        check(!ledger.tryConsumeUnderTierConfirm(rider, rocket, "ad_astra:venus", 1030L),
            "mismatched target dimension rejected");
        check(!ledger.tryConsumeUnderTierConfirm(rider, UUID.randomUUID(), "ad_astra:mars", 1030L),
            "mismatched rocket UUID rejected");
        check(ledger.tryConsumeUnderTierConfirm(rider, rocket, "ad_astra:mars", 1100L),
            "second press after release at exact 5s boundary (t=1100) allowed");
        check(!ledger.tryConsumeUnderTierConfirm(rider, rocket, "ad_astra:mars", 1100L),
            "under-tier confirmation is single-use");

        // Expired (> 5s / 100 ticks) must fail
        ledger.registerUnderTierPrompt(rider, rocket, "ad_astra:mars", 2000L);
        check(ledger.markUnderTierKeyReleased(rider, rocket, 2020L), "release before expiry");
        check(!ledger.tryConsumeUnderTierConfirm(rider, rocket, "ad_astra:mars", 2101L),
            "confirmation after 5s (> 100 ticks) rejected as expired");
        check(ledger.getUnderTierConfirm(rider) == null, "expired confirmation evicted");

        ledger.registerUnderTierPrompt(rider, rocket, "ad_astra:mars", 3000L);
        check(!ledger.markUnderTierKeyReleased(rider, rocket, 3101L),
            "key release after expiry rejected");

        // 3c. Non-station Y >= 500 airburst
        check(AscensionGeometry.shouldAirburstUnlicensed(499.0, 500.0), "airburst 499->500 triggers");
        check(AscensionGeometry.shouldAirburstUnlicensed(499.0, 608.0), "airburst 499->608 single-tick jump triggers");
        check(AscensionGeometry.shouldAirburstUnlicensed(600.0, 601.0), "airburst 600->601 reload triggers");
        check(AscensionGeometry.shouldAirburstUnlicensed(500.0, 499.0), "airburst 500->499 triggers");
        check(!AscensionGeometry.shouldAirburstUnlicensed(0.0, 499.9), "airburst 0->499.9 does NOT trigger");
    }

    // -------------------------------------------------------------------------
    // Suite 4: Global Cross-Dimension Gate Guard pure logic
    // -------------------------------------------------------------------------
    private static void runSuite4DimensionGateGuard() {
        System.out.println("[Suite 4] DimensionGateGuard.shouldAllowDimensionTravel...");
        String ow = DimensionGateGuard.OVERWORLD_DIM;

        // Same dimension allowed
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, ow, true, false, false),
            "same-dimension living travel allowed");
        check(DimensionGateGuard.shouldAllowDimensionTravel("minecraft:the_nether", "minecraft:the_nether", true, false, false),
            "same-dimension Nether travel allowed");

        // Unlicensed cross-dimension travel blocked
        String[] blockedTargets = {
            "minecraft:the_nether",
            "minecraft:the_end",
            "ad_astra:moon",
            DimensionGateGuard.IRONS_POCKET_DIM,
            DimensionGateGuard.NEOVITAE_DUNGEON_DIM
        };
        for (String target : blockedTargets) {
            check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, target, true, false, false),
                "unlicensed cross-dim living travel blocked: " + target);
        }

        // Spatial storage blocks living/player even with ticket or domain flag; preserves non-living
        check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, DimensionGateGuard.AE2_SPATIAL_STORAGE_DIM, true, false, false),
            "spatial_storage blocks living entry");
        check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, DimensionGateGuard.AE2_SPATIAL_STORAGE_DIM, true, true, true),
            "spatial_storage blocks living entry even with ticket/domain flag");
        check(!DimensionGateGuard.shouldAllowDimensionTravel(DimensionGateGuard.AE2_SPATIAL_STORAGE_DIM, ow, true, true, true),
            "spatial_storage blocks living exit");
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, DimensionGateGuard.AE2_SPATIAL_STORAGE_DIM, false, false, false),
            "spatial_storage preserves non-living transfers");

        // Pocket dimension strictly blocked even with ticket
        check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, DimensionGateGuard.IRONS_POCKET_DIM, true, true, false),
            "pocket_dimension blocks living entry even with ticket");

        // Unmanned non-living logistics preserved
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, "minecraft:the_nether", false, false, false),
            "unmanned non-living cross-dim logistics preserved");

        // Exact one-time voyage ticket allowed
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, "minecraft:the_nether", true, true, false),
            "one-time voyage ticket allows Nether travel");
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, "ad_astra:moon", true, true, false),
            "one-time voyage ticket allows Moon travel");
        check(DimensionGateGuard.shouldAllowDimensionTravel("ad_astra:moon", ow, true, true, false),
            "one-time return ticket allows Moon->Overworld travel");

        // 4A Astral Domain: verified member only; forged prefix without verification rejected
        String domainDim = "simcreative:domain_inst_1042";
        check(DimensionGateGuard.shouldAllowDimensionTravel(ow, domainDim, true, false, true),
            "4A verified member allowed Overworld->domain_inst");
        check(DimensionGateGuard.shouldAllowDimensionTravel(domainDim, ow, true, false, true),
            "4A verified member allowed domain_inst->Overworld");
        check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, "simcreative:domain_inst_forged", true, false, false),
            "unverified player with forged domain_inst prefix rejected");
        check(!DimensionGateGuard.shouldAllowDimensionTravel("simcreative:domain_inst_forged", ow, true, false, false),
            "unverified exit from forged domain_inst prefix rejected");
        check(!DimensionGateGuard.shouldAllowDimensionTravel("minecraft:the_nether", domainDim, true, false, true),
            "non-Overworld -> domain_inst rejected even if verified");
        check(!DimensionGateGuard.shouldAllowDimensionTravel(ow, "simcreative:domain_inst_", true, false, true),
            "empty suffix domain_inst_ rejected");
        check(!DimensionGateGuard.shouldAllowDimensionTravel(null, ow, true, true, true),
            "null source dimension rejected");
    }

    // -------------------------------------------------------------------------
    // Suite 5: All 7 Mandatory Fault Injections (Spec 11.2 L251)
    // -------------------------------------------------------------------------
    private static void runSuite5FaultInjections() {
        System.out.println("[Suite 5] Spec 11.2 L251 7 mandatory fault injections...");
        BlueprintData bp = AscensionGeometry.getBlueprint();
        Set<String> registeredIds = Set.of(
            "minecraft:blaze_rod",
            "minecraft:quartz",
            "minecraft:coal_block",
            "minecraft:iron_ingot",
            "ad_astra:steel_ingot",
            "ad_astra:fuel",
            "ad_astra:ice_shard",
            "botania:manasteel_ingot"
        );

        // Fault (1): Solid block placed inside launch shaft clearance must be rejected
        FaultCheckResult f1 = AscensionGeometry.validateClearanceInjection(bp, 0, 5, 0);
        check(f1.rejected() && "FAULT_SHAFT_OBSTRUCTED".equals(f1.code()),
            "Fault #1: solid block in launch shaft (0,5,0) rejected");
        FaultCheckResult f1Pad = AscensionGeometry.validateClearanceInjection(bp, 0, 3, 0);
        check(!f1Pad.rejected(), "Fault #1 control: launch pad exemption (0,3,0) allowed");

        // Fault (2): T1 rocket prerequisite must NOT depend on blaze_rod
        FaultCheckResult f2 = AscensionGeometry.validateProgressionEdge(
            "ad_astra:tier_1_rocket", List.of("ad_astra:steel_ingot", "minecraft:blaze_rod"), registeredIds
        );
        check(f2.rejected() && "FAULT_T1_BLAZE_ROD".equals(f2.code()),
            "Fault #2: T1 rocket depending on minecraft:blaze_rod rejected");
        check(!AscensionGeometry.validateProgressionEdge(
            "ad_astra:tier_1_rocket", List.of("ad_astra:steel_ingot", "minecraft:iron_ingot"), registeredIds
        ).rejected(), "Fault #2 control: ground-only T1 rocket dependencies accepted");

        // Fault (3): Mana hatch / first-flight base must NOT depend on quartz
        FaultCheckResult f3 = AscensionGeometry.validateProgressionEdge(
            "cmnh:mana_input_hatch", List.of("botania:manasteel_ingot", "minecraft:quartz"), registeredIds
        );
        check(f3.rejected() && "FAULT_HATCH_QUARTZ".equals(f3.code()),
            "Fault #3: mana_input_hatch depending on minecraft:quartz rejected");
        EyeRecipe netherEyeRecipe = AscensionConstants.EYE_RECIPES.get(0);
        check(!netherEyeRecipe.centerItemId().contains("quartz")
                && !netherEyeRecipe.centerItemId().contains("blaze")
                && netherEyeRecipe.clockwiseRing().stream().noneMatch(s -> s.contains("quartz") || s.contains("blaze")),
            "Fault #3 live check: first-flight eye_the_nether recipe has zero quartz & zero blaze");

        // Fault (4): Glacio eye recipe must NOT contain ad_astra:ice_shard
        FaultCheckResult f4 = AscensionGeometry.validateProgressionEdge(
            "cmnh:eye_glacio", List.of("ad_astra:ice_shard"), registeredIds
        );
        check(f4.rejected() && "FAULT_GLACIO_SELF_DEP".equals(f4.code()),
            "Fault #4: eye_glacio depending on ad_astra:ice_shard rejected");
        EyeRecipe glacioRecipe = AscensionConstants.findAltarRecipeById("cmnh:eye_glacio");
        check(glacioRecipe != null
                && !"ad_astra:ice_shard".equals(glacioRecipe.centerItemId())
                && !glacioRecipe.clockwiseRing().contains("ad_astra:ice_shard"),
            "Fault #4 live check: embedded cmnh:eye_glacio recipe contains zero ad_astra:ice_shard");

        // Fault (5): Nether return must NOT depend on The End
        FaultCheckResult f5a = AscensionGeometry.validateProgressionEdge(
            "@回0", List.of("@1"), registeredIds
        );
        FaultCheckResult f5b = AscensionGeometry.validateProgressionEdge(
            "return:minecraft:the_nether", List.of("minecraft:the_end"), null
        );
        check(f5a.rejected() && "FAULT_NETHER_RETURN_END".equals(f5a.code())
                && f5b.rejected() && "FAULT_NETHER_RETURN_END".equals(f5b.code()),
            "Fault #5: Nether return depending on The End rejected");

        // Fault (6): Venus prerequisite requires ONLY Mars, never Mercury
        FaultCheckResult f6 = AscensionGeometry.validateProgressionEdge(
            "ad_astra:venus", List.of("ad_astra:mercury"), null
        );
        check(f6.rejected() && "FAULT_MERCURY_HARD_GATE".equals(f6.code()),
            "Fault #6: Venus depending on Mercury rejected");
        RouteSpec venusRoute = AscensionConstants.findRouteByDimension("ad_astra:venus");
        check(venusRoute != null && venusRoute.prereqDimensions().equals(List.of("ad_astra:mars")),
            "Fault #6 live check: Venus prereqDimensions is strictly [ad_astra:mars]");
        int venusPrereqOk = AscensionGeometry.validateFlightPrereqs(
            AscensionConstants.OVERWORLD_DIMENSION, "ad_astra:venus", "cmnh:eye_venus",
            Stage.OUTER, 3, true, true, true, Set.of("ad_astra:mars"),
            venusRoute.feCost(), venusRoute.manaCost(), venusRoute.sourceCost()
        );
        check(venusPrereqOk == AscensionGeometry.PREREQ_OK,
            "Fault #6 live check: Venus flight succeeds with Mars visit alone (without Mercury)");

        // Fault (7): Unregistered fuel input ID must be rejected
        FaultCheckResult f7 = AscensionGeometry.validateProgressionEdge(
            "cmnh:rocket_fuel", List.of("ad_astra:unregistered_ghost_fuel"), registeredIds
        );
        check(f7.rejected() && "FAULT_UNREGISTERED_ID".equals(f7.code()),
            "Fault #7: unregistered fuel input ID rejected");
        check(!AscensionGeometry.validateProgressionEdge(
            "cmnh:rocket_fuel", List.of("ad_astra:fuel"), registeredIds
        ).rejected(), "Fault #7 control: registered fuel ID accepted");

        // Embedded rift JSON <-> Java constants consistency check
        ResourceVerifyResult embeddedCheck = AscensionConstants.verifyAgainstEmbeddedRiftEffects();
        check(embeddedCheck.ok(), "AscensionConstants matches embedded dimensional_rift_effects.json: " + embeddedCheck.errors());
    }

    // -------------------------------------------------------------------------
    // Suite 6: DimensionalRiftSpec & DimensionalRiftRenderer offline vertex/LOD
    // -------------------------------------------------------------------------
    private static void runSuite6RiftRendererAndSpec() {
        System.out.println("[Suite 6] DimensionalRiftSpec & DimensionalRiftRenderer offline vertices & LOD...");
        DimensionalRiftSpec spec = DimensionalRiftSpec.loadEmbedded();
        check("cmnh.tear/11.3-R7".equals(spec.schema()), "rift spec schema == cmnh.tear/11.3-R7");
        check(EXPECTED_BLUEPRINT_SHA256.equals(spec.blueprintSha256()), "rift spec blueprintSHA256 matches locked blueprint");
        check(spec.openTicks() == 300 && spec.closeTicks() == 100 && spec.collapseTicks() == 20 && spec.windowTicks() == 0,
            "rift spec 11.3 R7 ticks == open 300 / close 100 / collapse 20 / window 0");
        check(spec.routes().size() == 7, "rift spec has exactly 7 routes");

        String[] expDims = {
            "minecraft:the_nether", "minecraft:the_end", "ad_astra:moon",
            "ad_astra:mars", "ad_astra:venus", "ad_astra:mercury", "ad_astra:glacio"
        };
        String[] expPrimary = {"#ff7337", "#c079ff", "#75c7ff", "#ff4764", "#ffa824", "#57f5cd", "#7391ff"};
        String[] expEdge = {"#ffd68e", "#fff3b0", "#e5faff", "#ffbd83", "#fffbc2", "#ceffed", "#69ffef"};
        double[] expAmp = {1.0, 1.13, 0.66, 1.12, 1.37, 0.84, 1.25};

        for (int i = 0; i < 7; i++) {
            RouteVisualSpec r = spec.routeAt(i);
            check(expDims[i].equals(r.dimension()), "route " + i + " dimension == " + expDims[i]);
            check(expPrimary[i].equalsIgnoreCase(r.primaryColorHex())
                    && r.primaryColor() == DimensionalRiftSpec.parseHexColor(expPrimary[i]),
                "route " + i + " primary color == " + expPrimary[i]);
            check(expEdge[i].equalsIgnoreCase(r.edgeColorHex())
                    && r.edgeColor() == DimensionalRiftSpec.parseHexColor(expEdge[i]),
                "route " + i + " edge color == " + expEdge[i]);
            checkApprox(r.amplitude(), expAmp[i], 1e-9, "route " + i + " amplitude == " + expAmp[i]);
        }

        // 4-way rotated AABB verification
        BlockPos origin = new BlockPos(100, 64, 200);
        double[] bMin = spec.boundsMin();
        double[] bMax = spec.boundsMax();
        for (Direction facing : HORIZONTAL_FACINGS) {
            AABB aabb = spec.computeWorldBounds(origin, facing);
            for (double lx : new double[]{bMin[0], bMax[0]}) {
                for (double ly : new double[]{bMin[1], bMax[1]}) {
                    for (double lz : new double[]{bMin[2], bMax[2]}) {
                        Vec3 wp = DimensionalRiftSpec.localToWorld(origin, facing, lx, ly, lz);
                        check(wp.x >= aabb.minX && wp.x <= aabb.maxX
                                && wp.y >= aabb.minY && wp.y <= aabb.maxY
                                && wp.z >= aabb.minZ && wp.z <= aabb.maxZ,
                            "rotated AABB encloses corner for facing " + facing);
                    }
                }
            }
        }

        // LOD 48 / 96 / 160 cutoffs and distance culling
        int[] lodCutoffs = spec.lod();
        check(lodCutoffs.length == 3 && lodCutoffs[0] == 48 && lodCutoffs[1] == 96 && lodCutoffs[2] == 160,
            "LOD cutoffs == [48, 96, 160]");
        check(spec.selectLodLevel(0.0) == 0, "dist 0 -> LOD0");
        check(spec.selectLodLevel(48.0) == 0, "dist 48 -> LOD0");
        check(spec.selectLodLevel(48.01) == 1, "dist 48.01 -> LOD1");
        check(spec.selectLodLevel(96.0) == 1, "dist 96 -> LOD1");
        check(spec.selectLodLevel(96.01) == 2, "dist 96.01 -> LOD2");
        check(spec.selectLodLevel(160.0) == 2, "dist 160 -> LOD2");
        check(spec.selectLodLevel(160.01) == -1, "dist 160.01 -> culled (-1)");
        check(spec.selectLodLevel(Double.NaN) == -1, "dist NaN -> culled (-1)");

        // dryRunBuildVertices across all 7 routes x 3 LODs -> strict monotonic decrease LOD0 > LOD1 > LOD2 > 0
        for (int routeIdx = 0; routeIdx < 7; routeIdx++) {
            DryRunReport r0 = DimensionalRiftRenderer.dryRunBuildVertices(spec, routeIdx, 0, 2.5);
            DryRunReport r1 = DimensionalRiftRenderer.dryRunBuildVertices(spec, routeIdx, 1, 2.5);
            DryRunReport r2 = DimensionalRiftRenderer.dryRunBuildVertices(spec, routeIdx, 2, 2.5);
            check(r0.poseStackBalanced() && r1.poseStackBalanced() && r2.poseStackBalanced(),
                "route " + routeIdx + " PoseStack balanced across all LODs");
            check(r0.coreVertices() > 0 && r0.glowVertices() > 0
                    && r0.coreVertices() % 4 == 0 && r0.glowVertices() % 4 == 0,
                "route " + routeIdx + " LOD0 emits quad-aligned core & glow vertices");
            check(r0.totalVertices() > r1.totalVertices()
                    && r1.totalVertices() > r2.totalVertices()
                    && r2.totalVertices() > 0,
                "route " + routeIdx + " vertex count strictly monotonic LOD0(" + r0.totalVertices()
                    + ") > LOD1(" + r1.totalVertices() + ") > LOD2(" + r2.totalVertices() + ") > 0");
        }
        DryRunReport culledReport = DimensionalRiftRenderer.dryRunBuildVertices(spec, 0, -1, 1.0);
        check(culledReport.totalVertices() == 0 && culledReport.poseStackBalanced(),
            "culled LOD -1 emits 0 vertices with balanced PoseStack");

        // Headless real MultiBufferSource.BufferSource + RegisterRenderBuffersEvent -> renderSingleRiftForTest
        Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> fixedMap = new Object2ObjectLinkedOpenHashMap<>();
        RegisterRenderBuffersEvent regEvent = new RegisterRenderBuffersEvent(fixedMap);
        DimensionalRiftRenderer.onRegisterRenderBuffers(regEvent);
        check(fixedMap.containsKey(DimensionalRiftRenderer.RIFT_VOID_PORTAL_TYPE),
            "RIFT_VOID_PORTAL_TYPE registered in fixed render buffers");
        check(DimensionalRiftRenderer.RIFT_SPACE_OVERLAY_TYPES.length == 7,
            "RIFT_SPACE_OVERLAY_TYPES defines all 7 dimension overlays");
        for (int oi = 0; oi < DimensionalRiftRenderer.RIFT_SPACE_OVERLAY_TYPES.length; oi++) {
            check(fixedMap.containsKey(DimensionalRiftRenderer.RIFT_SPACE_OVERLAY_TYPES[oi]),
                "RIFT_SPACE_OVERLAY_TYPES[" + oi + "] registered in fixed render buffers");
        }
        check(DimensionalRiftRenderer.RIFT_PLANET_TYPES.length == 5,
            "RIFT_PLANET_TYPES defines all 5 planet render types");
        for (int pi = 0; pi < DimensionalRiftRenderer.RIFT_PLANET_TYPES.length; pi++) {
            check(fixedMap.containsKey(DimensionalRiftRenderer.RIFT_PLANET_TYPES[pi]),
                "RIFT_PLANET_TYPES[" + pi + "] registered in fixed render buffers");
        }
        check(fixedMap.containsKey(DimensionalRiftRenderer.RIFT_CORE_TYPE),
            "RIFT_CORE_TYPE registered in fixed render buffers");
        check(fixedMap.containsKey(DimensionalRiftRenderer.RIFT_GLOW_TYPE),
            "RIFT_GLOW_TYPE registered in fixed render buffers");
        // Duplicate registration must remain safe
        DimensionalRiftRenderer.onRegisterRenderBuffers(regEvent);

        try (ByteBufferBuilder shared = new ByteBufferBuilder(65536)) {
            HeadlessRealBufferSource bufferSource = new HeadlessRealBufferSource(shared, fixedMap);
            StationPhase[] activePhases = {
                StationPhase.CHARGING, StationPhase.OPENING, StationPhase.READY, StationPhase.CLOSING
            };
            for (int routeIdx = 0; routeIdx < 7; routeIdx++) {
                Direction facing = HORIZONTAL_FACINGS[routeIdx % HORIZONTAL_FACINGS.length];
                StationPhase phase = activePhases[routeIdx % activePhases.length];
                BlockPos ctrl = AscensionGeometry.localToWorld(origin, 0, 3, 18, facing);
                RiftSyncPayload payload = new RiftSyncPayload(
                    ctrl,
                    origin,
                    (byte) facing.ordinal(),
                    true,
                    routeIdx,
                    (byte) Stage.OUTER.ordinal(),
                    (byte) phase.ordinal(),
                    100L,
                    0x112000L + routeIdx,
                    0.75f
                );
                for (int lod = 0; lod <= 2; lod++) {
                    PoseStack ps = new PoseStack();
                    DryRunReport rep = DimensionalRiftRenderer.renderSingleRiftForTest(
                        ps, bufferSource, spec, payload, 115.0, 0.25f, lod, false
                    );
                    check(rep.poseStackBalanced() && ps.clear() && rep.totalVertices() > 0,
                        "renderSingleRiftForTest OK for route=" + routeIdx + " phase=" + phase + " lod=" + lod);
                }
            }
            check(bufferSource.finishedBatches >= 42,
                "HeadlessRealBufferSource flushed all 7x3x2 core+glow batches (" + bufferSource.finishedBatches + ")");
        } finally {
            for (ByteBufferBuilder buf : fixedMap.values()) {
                buf.close();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Suite 7: 0.18.1 Second-Round Audit Fixes (P0-1..3, P1-1..5) & 7 Eye 3D Halos
    // -------------------------------------------------------------------------
    private static void runSuite7AuditReworkAndEyeHaloRegression() {
        System.out.println("[Suite 7] 0.18.1 Audit Rework (P0/P1) & 7 Dimensional Eye 3D Halos...");
        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        BlockPos origin = new BlockPos(200, 64, -120);
        BlockPos ctrlPos = new BlockPos(200, 67, -102);
        StationRecord station = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());

        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID team1 = UUID.randomUUID();

        // 7a. P0-1: Transient ReturnRight locks force-cleared across save->load & startup reconciliation
        ReturnRight lockedRight = new ReturnRight(
            playerA, "v_p0_lock", "ad_astra:moon", new BlockPos(40, 70, 40),
            AscensionConstants.OVERWORLD_DIMENSION, origin.above(3), ctrlPos
        );
        ledger.grantReturnRight(lockedRight);
        check(ledger.acquireReturnLock(playerA, true), "P0-1 setup: acquire emergency return lock");
        check(lockedRight.lockedInProgress && lockedRight.emergencyMode, "P0-1 setup: lock flags set in memory");

        CompoundTag savedLockTag = ledger.save(new CompoundTag(), null);
        // Simulate legacy save where LockedInProgress/EmergencyMode were persisted as true
        ListTag rrList = savedLockTag.getList("ReturnRights", Tag.TAG_COMPOUND);
        check(rrList.size() == 1, "P0-1 serialized ReturnRights has 1 entry");
        rrList.getCompound(0).putBoolean("LockedInProgress", true);
        rrList.getCompound(0).putBoolean("EmergencyMode", true);

        AscensionLedgerData reloadedLock = AscensionLedgerData.load(savedLockTag, null);
        reloadedLock.reconcileTransientStatesOnStartup();
        ReturnRight recoveredRight = reloadedLock.getReturnRight(playerA);
        check(recoveredRight != null && !recoveredRight.lockedInProgress && !recoveredRight.emergencyMode,
            "P0-1 load + reconcileTransientStatesOnStartup clears persisted transient return locks");
        check(reloadedLock.acquireReturnLock(playerA, false),
            "P0-1 normal return lock can be acquired cleanly after restart");
        reloadedLock.releaseReturnLock(playerA);
        check(reloadedLock.acquireReturnLock(playerA, true),
            "P0-1 /cmnh return emergency lock can be acquired cleanly after restart");

        // Startup reconciliation of RECOVERING voyages (unhanded -> LANDED, handed -> SETTLED)
        VoyageRecord vRecUnhanded = makeVoyage("v_rec_unhanded", station.controllerUuid, origin, playerA, team1, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        VoyageRecord vRecHanded = makeVoyage("v_rec_handed", station.controllerUuid, origin, playerB, team1, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        ledger.registerVoyage(vRecUnhanded);
        ledger.registerVoyage(vRecHanded);
        for (String vid : List.of("v_rec_unhanded", "v_rec_handed")) {
            ledger.transitionVoyage(vid, VoyageState.IGNITED);
            ledger.transitionVoyage(vid, VoyageState.TRANSFERRING);
            ledger.transitionVoyage(vid, VoyageState.LANDED);
            ledger.transitionVoyage(vid, VoyageState.RECOVERING);
        }
        ledger.markCargoHandedOverOnce("v_rec_handed");
        ledger.reconcileTransientStatesOnStartup();
        check(ledger.getVoyage("v_rec_unhanded").state == VoyageState.LANDED,
            "P0-1 startup reconciliation resets unhanded RECOVERING voyage to LANDED");
        check(ledger.getVoyage("v_rec_handed").state == VoyageState.SETTLED,
            "P0-1 startup reconciliation settles handed-over RECOVERING voyage to SETTLED");

        // 7b. P0-2: Death landing-zone cargo parking, native fuel ID retention & batched partial claiming
        CompoundTag itemA = new CompoundTag();
        itemA.putString("id", "ad_astra:desh_ingot");
        itemA.putInt("count", 16);
        CompoundTag itemB = new CompoundTag();
        itemB.putString("id", "minecraft:diamond");
        itemB.putInt("count", 8);
        ListTag twoItems = new ListTag();
        twoItems.add(itemA.copy());
        twoItems.add(itemB.copy());
        CompoundTag cargoTwo = new CompoundTag();
        cargoTwo.put("Items", twoItems.copy());

        VoyageRecord vCryo = new VoyageRecord(
            "v_cryo_death",
            station.controllerUuid,
            origin,
            Direction.SOUTH,
            Stage.OUTER,
            origin.offset(0, 3, 0),
            UUID.randomUUID(),
            playerA,
            team1,
            3,
            "cmnh:eye_venus",
            "ad_astra:venus",
            false,
            false,
            AscensionConstants.OVERWORLD_DIMENSION,
            new BlockPos(64, 80, -32),
            12_800_000L,
            500_000L,
            36_000L,
            8000L,
            cargoTwo,
            2750L,
            "ad_astra:cryo_fuel",
            false,
            new CompoundTag()
        );
        check(ledger.registerVoyage(vCryo) && "ad_astra:cryo_fuel".equals(vCryo.sealedFuelFluidId),
            "P0-2 VoyageRecord preserves native sealedFuelFluidId (ad_astra:cryo_fuel)");

        BlockPos venusSite = new BlockPos(64, 80, -32);
        ledger.grantReturnRight(new ReturnRight(
            playerA, "v_cryo_death", "ad_astra:venus", venusSite,
            AscensionConstants.OVERWORLD_DIMENSION, origin.above(3), ctrlPos
        ));
        check(ledger.markCargoHandedOverOnce("v_cryo_death"), "P0-2 death parks cargo atomically once");
        check(ledger.parkStrandedCargo(new StrandedCargoRecord(
            "v_cryo_death", playerA, "ad_astra:venus", venusSite,
            "ad_astra:tier_3_rocket", 3, vCryo.sealedFuelMb, vCryo.sealedFuelFluidId, vCryo.sealedInventoryTag
        )), "P0-2 StrandedCargoRecord parked before ReturnRight death revocation");
        check(ledger.revokeReturnRightOnDeath(playerA) && ledger.getReturnRight(playerA) == null,
            "P0-2 ReturnRight revoked on death while StrandedCargoRecord persists");

        check(ledger.peekStrandedCargoIfNearby(playerA, "v_cryo_death", AscensionConstants.OVERWORLD_DIMENSION, venusSite, 12.0) == null,
            "P0-2 cross-dimension peekStrandedCargoIfNearby rejected");
        StrandedCargoRecord peek1 = ledger.peekStrandedCargoIfNearby(playerA, "v_cryo_death", "ad_astra:venus", venusSite.offset(3, 0, 0), 12.0);
        check(peek1 != null && !peek1.rocketClaimed && "ad_astra:cryo_fuel".equals(peek1.sealedFuelFluidId) && peek1.remainingFuelMb == 2750L,
            "P0-2 nearby peek returns rocket unclaimed + native ad_astra:cryo_fuel + 2750mB");

        // Batch 1: take 1 item only; rocket still unclaimed -> record stays with 1 item
        ListTag oneItemLeft = new ListTag();
        oneItemLeft.add(itemB.copy());
        check(ledger.updateStrandedCargoRemaining(playerA, "v_cryo_death", false, oneItemLeft),
            "P0-2 partial batch 1 updates remaining items in place");
        StrandedCargoRecord afterBatch1 = ledger.getStrandedCargo("v_cryo_death");
        check(afterBatch1 != null && !afterBatch1.rocketClaimed && !afterBatch1.claimed
                && afterBatch1.cargoInventoryTag.getList("Items", Tag.TAG_COMPOUND).size() == 1,
            "P0-2 after batch 1 record retained with rocketClaimed=false and 1 remaining item");

        // Batch 2: claim rocket, 1 item still left -> record still retained with rocketClaimed=true
        check(ledger.updateStrandedCargoRemaining(playerA, "v_cryo_death", true, oneItemLeft),
            "P0-2 partial batch 2 marks rocketClaimed=true while 1 item remains");
        StrandedCargoRecord afterBatch2 = ledger.getStrandedCargo("v_cryo_death");
        check(afterBatch2 != null && afterBatch2.rocketClaimed && !afterBatch2.claimed
                && afterBatch2.cargoInventoryTag.getList("Items", Tag.TAG_COMPOUND).size() == 1,
            "P0-2 after batch 2 record retained with rocketClaimed=true and 1 item");

        // Batch 3: take final item -> record removed cleanly, no double claim
        check(ledger.updateStrandedCargoRemaining(playerA, "v_cryo_death", true, new ListTag()),
            "P0-2 final batch 3 completes stranded cargo claim");
        check(ledger.getStrandedCargo("v_cryo_death") == null,
            "P0-2 fully claimed StrandedCargoRecord removed from ledger");
        check(!ledger.updateStrandedCargoRemaining(playerA, "v_cryo_death", true, new ListTag()),
            "P0-2 repeat update after full claim rejected (zero duplication)");

        // WreckageClaim batched partial claiming
        WreckageClaim partialWreck = new WreckageClaim(
            "v_wreck_batch", playerA, AscensionConstants.OVERWORLD_DIMENSION, origin,
            cargoTwo, "ad_astra:cryo_fuel", 900L
        );
        check(ledger.recordWreckageClaim(partialWreck), "P0-2 record WreckageClaim with fuel ID");
        check(ledger.updateWreckageClaimRemaining(playerA, "v_wreck_batch", true, oneItemLeft),
            "P0-2 partial WreckageClaim leaves 1 item in place");
        check(ledger.getWreckageClaim("v_wreck_batch") != null
                && ledger.getWreckageClaim("v_wreck_batch").tenSlotInventoryTag.getList("Items", Tag.TAG_COMPOUND).size() == 1,
            "P0-2 partial WreckageClaim retained with 1 item");
        check(ledger.updateWreckageClaimRemaining(playerA, "v_wreck_batch", true, new ListTag()),
            "P0-2 final WreckageClaim batch completes");
        check(ledger.getWreckageClaim("v_wreck_batch") == null,
            "P0-2 fully claimed WreckageClaim removed");

        // 7c. P0-3: TRANSFERRING state query & terminal reconciliation
        VoyageRecord vTxArrived = makeVoyage("v_tx_arrived", station.controllerUuid, origin, playerA, team1, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        VoyageRecord vTxAborted = makeVoyage("v_tx_aborted", station.controllerUuid, origin, playerB, team1, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        ledger.registerVoyage(vTxArrived);
        ledger.registerVoyage(vTxAborted);
        for (String vid : List.of("v_tx_arrived", "v_tx_aborted")) {
            ledger.transitionVoyage(vid, VoyageState.IGNITED);
            ledger.transitionVoyage(vid, VoyageState.TRANSFERRING);
        }
        check(ledger.getVoyagesInState(VoyageState.TRANSFERRING).size() == 2,
            "P0-3 getVoyagesInState(TRANSFERRING) returns both in-flight voyages");
        check(ledger.transitionVoyage("v_tx_arrived", VoyageState.LANDED),
            "P0-3 TRANSFERRING -> LANDED when rider confirmed in targetDimension");
        check(ledger.transitionVoyage("v_tx_aborted", VoyageState.ABORTED),
            "P0-3 TRANSFERRING -> ABORTED when rider remained in originDimension");
        check(ledger.getVoyagesInState(VoyageState.TRANSFERRING).isEmpty(),
            "P0-3 getVoyagesInState(TRANSFERRING) empty after reconciliation");
        check(!ledger.transitionVoyage("v_tx_aborted", VoyageState.LANDED),
            "P0-3 terminal ABORTED cannot transition to LANDED");

        // 7d. P1-1: Station 3-energy reservation (reserve does NOT deduct; release preserves; commit deducts once)
        BlockPos resCtrl = new BlockPos(300, 67, 18);
        StationRecord resSt = ledger.getOrCreateStation(resCtrl, UUID.randomUUID());
        ledger.depositEnergy(resCtrl, 40_000L);
        ledger.depositMana(resCtrl, 12_000L);
        ledger.depositSource(resCtrl, 1_000L);

        check(!resSt.reserveEnergyForOpening(50_000L, 12_000L, 1_000L),
            "P1-1 insufficient balance rejected by reserveEnergyForOpening");
        check(resSt.reserveEnergyForOpening(40_000L, 12_000L, 1_000L),
            "P1-1 reserveEnergyForOpening(40000, 12000, 1000) succeeds");
        check(resSt.accountFe == 40_000L && resSt.accountMana == 12_000L && resSt.accountSource == 1_000L,
            "P1-1 accountFe/Mana/Source untouched while reserved");
        check(resSt.reservedFe == 40_000L && resSt.reservedMana == 12_000L && resSt.reservedSource == 1_000L,
            "P1-1 reservedFe/Mana/Source recorded accurately");

        resSt.releaseReservedEnergy();
        check(resSt.reservedFe == 0L && resSt.reservedMana == 0L && resSt.reservedSource == 0L
                && resSt.accountFe == 40_000L && resSt.accountMana == 12_000L && resSt.accountSource == 1_000L,
            "P1-1 releaseReservedEnergy clears reservation while keeping account balances intact");

        check(resSt.reserveEnergyForOpening(40_000L, 12_000L, 1_000L),
            "P1-1 re-reserve before commit succeeds");
        resSt.commitReservedEnergy();
        check(resSt.accountFe == 0L && resSt.accountMana == 0L && resSt.accountSource == 0L
                && resSt.reservedFe == 0L && resSt.reservedMana == 0L && resSt.reservedSource == 0L,
            "P1-1 commitReservedEnergy deducts exact reserved energy to 0/0/0");
        resSt.commitReservedEnergy();
        check(resSt.accountFe == 0L && resSt.accountMana == 0L && resSt.accountSource == 0L,
            "P1-1 second commitReservedEnergy is idempotent");

        // 7e. P1-2: Atomic front-altar extraction rollback on slot 5 refusal (zero energy, zero output)
        List<Integer> rolledBackSlots = new ArrayList<>();
        boolean[] energyAndOutputCommitted = new boolean[]{false};
        boolean slot5Result = AscensionStationService.executeAtomicAltarConsumeForTest(
            8,
            false,
            slotIdx -> slotIdx != 4,
            () -> true,
            rolledBackSlots::add,
            () -> energyAndOutputCommitted[0] = true
        );
        check(!slot5Result, "P1-2 slot 5 refusal aborts atomic altar consumption");
        check(rolledBackSlots.equals(List.of(3, 2, 1, 0)),
            "P1-2 slots 0..3 rolled back in exact reverse order [3,2,1,0], got " + rolledBackSlots);
        check(!energyAndOutputCommitted[0], "P1-2 zero energy deducted and zero output emitted on slot refusal");

        rolledBackSlots.clear();
        boolean centerFailResult = AscensionStationService.executeAtomicAltarConsumeForTest(
            8,
            false,
            slotIdx -> true,
            () -> false,
            rolledBackSlots::add,
            () -> energyAndOutputCommitted[0] = true
        );
        check(!centerFailResult && rolledBackSlots.equals(List.of(7, 6, 5, 4, 3, 2, 1, 0)) && !energyAndOutputCommitted[0],
            "P1-2 center extraction failure rolls back all 8 pedestals in reverse order without commit");

        rolledBackSlots.clear();
        boolean happyAltar = AscensionStationService.executeAtomicAltarConsumeForTest(
            8,
            true,
            slotIdx -> true,
            null,
            rolledBackSlots::add,
            () -> energyAndOutputCommitted[0] = true
        );
        check(happyAltar && rolledBackSlots.isEmpty() && energyAndOutputCommitted[0],
            "P1-2 valid 8-pedestal keepCenter=true altar commits cleanly with zero rollbacks");

        // 7f. P1-3: Real NeoVitae Blood Altar block ID
        check("neovitae:ara_vitae".equals(AscensionStationService.NEOVITAE_ALTAR_ID),
            "P1-3 AscensionStationService.NEOVITAE_ALTAR_ID == neovitae:ara_vitae");

        // 7g. P1-4: Under-tier 5-second release-then-confirm gate
        UUID riderU = UUID.randomUUID();
        UUID rocketU = UUID.randomUUID();
        ledger.registerUnderTierPrompt(riderU, rocketU, "ad_astra:venus", 5000L);
        check(!ledger.tryConsumeUnderTierConfirm(riderU, rocketU, "ad_astra:venus", 5010L),
            "P1-4 second press before markUnderTierKeyReleased blocked");
        check(ledger.markUnderTierKeyReleased(riderU, rocketU, 5020L),
            "P1-4 markUnderTierKeyReleased recorded within 5s window");
        check(ledger.tryConsumeUnderTierConfirm(riderU, rocketU, "ad_astra:venus", 5050L),
            "P1-4 second press within 5s after release succeeds");
        ledger.registerUnderTierPrompt(riderU, rocketU, "ad_astra:venus", 6000L);
        check(ledger.markUnderTierKeyReleased(riderU, rocketU, 6020L),
            "P1-4 second prompt release recorded");
        check(!ledger.tryConsumeUnderTierConfirm(riderU, rocketU, "ad_astra:venus", 6101L),
            "P1-4 confirmation after > 5s (101 ticks) rejected as expired");

        // 7h. P1-5: Full genuine oxygen validation + NASA Workbench device owner persistence
        check(!AscensionFlightService.isValidFullOxygenTank("minecraft:water", 1000L, 1000L),
            "P1-5 water rejected as space-suit oxygen");
        check(!AscensionFlightService.isValidFullOxygenTank("ad_astra:oil", 1000L, 1000L),
            "P1-5 oil rejected as space-suit oxygen");
        check(!AscensionFlightService.isValidFullOxygenTank("ad_astra:fuel", 1000L, 1000L),
            "P1-5 rocket fuel rejected as space-suit oxygen");
        check(!AscensionFlightService.isValidFullOxygenTank("ad_astra:oxygen", 500L, 1000L),
            "P1-5 half-full ad_astra:oxygen rejected");
        check(!AscensionFlightService.isValidFullOxygenTank("ad_astra:oxygen", 0L, 0L),
            "P1-5 zero-capacity tank rejected");
        check(!AscensionFlightService.isValidFullOxygenTank(null, 1000L, 1000L),
            "P1-5 null fluid ID rejected");
        check(AscensionFlightService.isValidFullOxygenTank("ad_astra:oxygen", 1000L, 1000L),
            "P1-5 full ad_astra:oxygen accepted");
        check(AscensionFlightService.isValidFullOxygenTank("#ad_astra:oxygen", 3000L, 3000L),
            "P1-5 full #ad_astra:oxygen tag accepted");

        BlockPos nasaPos = new BlockPos(42, 70, -18);
        check(ledger.registerNasaWorkbenchOwner(nasaPos.asLong(), team1),
            "P1-5 registerNasaWorkbenchOwner stores device team UUID");
        check(team1.equals(ledger.getNasaWorkbenchOwner(nasaPos.asLong())),
            "P1-5 getNasaWorkbenchOwner resolves exact team UUID");
        check(ledger.recordFirstIgnitionAssembly(playerA, team1),
            "P1-7 recordFirstIgnitionAssembly records player + team");

        CompoundTag roundTripTag = ledger.save(new CompoundTag(), null);
        AscensionLedgerData roundTripLedger = AscensionLedgerData.load(roundTripTag, null);
        check(team1.equals(roundTripLedger.getNasaWorkbenchOwner(nasaPos.asLong())),
            "P1-5 NASA Workbench owner mapping survives NBT save->load");
        check(roundTripLedger.hasFirstIgnitionAssembly(playerA, team1)
                && roundTripLedger.hasFirstIgnitionAssembly(playerB, team1),
            "P1-7 first-ignition assembly record survives NBT save->load and shares within team");
        check("ad_astra:cryo_fuel".equals(roundTripLedger.getVoyage("v_cryo_death").sealedFuelFluidId),
            "P0-2 VoyageRecord sealedFuelFluidId survives NBT save->load");
        check(roundTripLedger.removeNasaWorkbenchOwner(nasaPos.asLong())
                && roundTripLedger.getNasaWorkbenchOwner(nasaPos.asLong()) == null,
            "P1-5 removeNasaWorkbenchOwner clears mapping cleanly");

        // 7i. R3: All 7 Dimensional Eye socket 3D halos offline vertex emission & strict LOD monotonicity
        for (int routeIdx = 0; routeIdx < 7; routeIdx++) {
            int h0 = DimensionalRiftRenderer.dryRunEyeHaloVertices(routeIdx, 0, 2.5);
            int h1 = DimensionalRiftRenderer.dryRunEyeHaloVertices(routeIdx, 1, 2.5);
            int h2 = DimensionalRiftRenderer.dryRunEyeHaloVertices(routeIdx, 2, 2.5);
            int hCulled = DimensionalRiftRenderer.dryRunEyeHaloVertices(routeIdx, -1, 2.5);
            check(h0 > 0 && h1 > 0 && h2 > 0
                    && h0 % 4 == 0 && h1 % 4 == 0 && h2 % 4 == 0,
                "R3 eye halo route=" + routeIdx + " emits positive quad-aligned vertices across LOD 0/1/2");
            check(h0 > h1 && h1 > h2,
                "R3 eye halo route=" + routeIdx + " strictly monotonic LOD0(" + h0 + ") > LOD1(" + h1 + ") > LOD2(" + h2 + ")");
            check(hCulled == 0, "R3 eye halo route=" + routeIdx + " culled LOD -1 emits 0 vertices");
        }
    }

    // -------------------------------------------------------------------------
    // Suite 8: 0.18.2 Round-3 Audit Closure (3xP0, 4xP1, UI/Client Cache)
    // -------------------------------------------------------------------------
    private static void runSuite8AuditRound3ClosureRegression() {
        System.out.println("[Suite 8] 0.18.2 Round-3 Audit Closure (P0-1..3, P1-1..4, UI/Cache)...");

        // 8a. P0-1: 200t Ad Astra countdown + climb kinematics never falsely aborted at 200t
        check(AscensionFlightService.ASCENSION_CHUNK_TICKET != null,
            "P0-1 dedicated ASCENSION_CHUNK_TICKET initialized");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.RESERVED, 200L),
            "P0-1 RESERVED at exact 200t boundary not timed out");
        check(AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.RESERVED, 201L),
            "P0-1 RESERVED exceeding 200t triggers preload timeout");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.IGNITED, 200L),
            "P0-1 IGNITED at t=200 never aborted by preload timeout");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.IGNITED, 220L),
            "P0-1 IGNITED at t=220 never aborted by preload timeout");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.IGNITED, 260L),
            "P0-1 IGNITED at t=260 never aborted by preload timeout");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.IGNITED, 300L),
            "P0-1 IGNITED at t=300 never aborted by preload timeout");

        int crossTickGround = AscensionFlightService.simulateCountdownAndClimbCrossing(64.0, 64.0, 200, 0.05, 0.005);
        int crossTickPad = AscensionFlightService.simulateCountdownAndClimbCrossing(
            64.0, 64.0 + AscensionConstants.PAD_FOOT_Y, 200, 0.05, 0.005
        );
        check(crossTickGround == 287 && crossTickGround < AscensionFlightService.IGNITED_VOYAGE_DEADLINE_TICKS,
            "P0-1 200t countdown + climb from O.y crosses O.y+23 at exact t=287 (got " + crossTickGround + ")");
        check(crossTickPad == 282 && crossTickPad < AscensionFlightService.IGNITED_VOYAGE_DEADLINE_TICKS,
            "P0-1 200t countdown + climb from pad foot crosses O.y+23 at exact t=282 (got " + crossTickPad + ")");

        // 8b. P0-2: Return transfer failure rollback preserves LANDED, ReturnRight & zero handover
        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        BlockPos origin = new BlockPos(400, 64, -200);
        BlockPos ctrlPos = new BlockPos(400, 67, -182);
        StationRecord station = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID team1 = UUID.randomUUID();
        UUID team2 = UUID.randomUUID();

        VoyageRecord vRet = makeVoyage("v_p02_ret", station.controllerUuid, origin, playerA, team1, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        ledger.registerVoyage(vRet);
        ledger.transitionVoyage("v_p02_ret", VoyageState.IGNITED);
        ledger.transitionVoyage("v_p02_ret", VoyageState.TRANSFERRING);
        ledger.transitionVoyage("v_p02_ret", VoyageState.LANDED);
        ReturnRight rr = new ReturnRight(
            playerA, "v_p02_ret", "ad_astra:mars", new BlockPos(10, 72, 10),
            AscensionConstants.OVERWORLD_DIMENSION, origin.above(3), ctrlPos
        );
        ledger.grantReturnRight(rr);
        check(ledger.acquireReturnLock(playerA, false), "P0-2 acquire return lock before attempt");
        check(ledger.transitionVoyage("v_p02_ret", VoyageState.RECOVERING), "P0-2 transition LANDED -> RECOVERING");

        boolean[] committedFlag = new boolean[]{false};
        boolean failedAttempt = AscensionFlightService.commitReturnOnlyIfArrived(
            false,
            () -> {
                committedFlag[0] = true;
                ledger.markCargoHandedOverOnce("v_p02_ret");
                ledger.consumeReturnRight(playerA);
                ledger.transitionVoyage("v_p02_ret", VoyageState.SETTLED);
            },
            () -> {
                ledger.releaseReturnLock(playerA);
                ledger.transitionVoyage("v_p02_ret", VoyageState.LANDED);
            }
        );
        check(!failedAttempt && !committedFlag[0], "P0-2 canceled return teleport returns false with zero commit");
        check(vRet.state == VoyageState.LANDED && !vRet.cargoHandedOver,
            "P0-2 failed return rolls voyage back to LANDED with cargoHandedOver=false");
        check(ledger.getReturnRight(playerA) != null && !ledger.getReturnRight(playerA).lockedInProgress,
            "P0-2 failed return keeps ReturnRight alive and releases lock for retry");
        check(!ledger.hasClaimForVoyage("v_p02_ret"), "P0-2 failed return parks zero stranded/wreckage records");
        check(ledger.acquireReturnLock(playerA, true), "P0-2 retry lock acquisition succeeds cleanly after rollback");

        boolean succeededAttempt = AscensionFlightService.commitReturnOnlyIfArrived(
            true,
            () -> {
                ledger.markCargoHandedOverOnce("v_p02_ret");
                ledger.consumeReturnRight(playerA);
                ledger.transitionVoyage("v_p02_ret", VoyageState.SETTLED);
            },
            () -> ledger.releaseReturnLock(playerA)
        );
        check(succeededAttempt && vRet.state == VoyageState.SETTLED && vRet.cargoHandedOver
                && ledger.getReturnRight(playerA) == null,
            "P0-2 confirmed Overworld arrival commits handover, consumes ReturnRight, and settles voyage");

        // 8c. P0-3: TRANSFERRING restart anti-dupe decision matrix
        check(AscensionFlightService.reconcileTransferringDecision(false, true, true, false, false)
                == TransferReconcileAction.ABORT_SOURCE_ROCKET_INTACT,
            "P0-3 live source rocket + player in origin -> ABORT_SOURCE_ROCKET_INTACT (zero snapshot WreckageClaim)");
        check(AscensionFlightService.reconcileTransferringDecision(true, true, true, false, false)
                == TransferReconcileAction.LAND_DESTROY_SOURCE_AND_PARK,
            "P0-3 live source rocket + player in target -> LAND_DESTROY_SOURCE_AND_PARK");
        check(AscensionFlightService.reconcileTransferringDecision(true, true, true, true, false)
                == TransferReconcileAction.FREEZE_FOR_AUDIT,
            "P0-3 live source rocket + already handed over -> FREEZE_FOR_AUDIT");
        check(AscensionFlightService.reconcileTransferringDecision(false, false, false, false, false)
                == TransferReconcileAction.FREEZE_FOR_AUDIT,
            "P0-3 unverified origin chunk (origin) -> FREEZE_FOR_AUDIT");
        check(AscensionFlightService.reconcileTransferringDecision(true, false, false, false, false)
                == TransferReconcileAction.FREEZE_FOR_AUDIT,
            "P0-3 unverified origin chunk (target) -> FREEZE_FOR_AUDIT");
        check(AscensionFlightService.reconcileTransferringDecision(false, false, true, false, false)
                == TransferReconcileAction.ABORT_RECORD_WRECKAGE,
            "P0-3 absent source rocket + origin + unclaimed -> ABORT_RECORD_WRECKAGE");
        check(AscensionFlightService.reconcileTransferringDecision(false, false, true, false, true)
                == TransferReconcileAction.ABORT_NO_CARGO,
            "P0-3 absent source rocket + existing claim -> ABORT_NO_CARGO (dedup)");
        check(AscensionFlightService.reconcileTransferringDecision(true, false, true, false, false)
                == TransferReconcileAction.LAND_PARK_STRANDED,
            "P0-3 absent source rocket + target + unclaimed -> LAND_PARK_STRANDED");
        check(AscensionFlightService.reconcileTransferringDecision(true, false, true, false, true)
                == TransferReconcileAction.LAND_ALREADY_HANDED_OVER,
            "P0-3 absent source rocket + target + existing claim -> LAND_ALREADY_HANDED_OVER");

        // 8d. P1-1: NASA dim@pos cross-dimension isolation, anti-overwrite & 7F0B per-part tracking
        long samePosLong = new BlockPos(12, 65, -30).asLong();
        check(ledger.registerNasaWorkbenchOwnerIfAbsent(AscensionConstants.OVERWORLD_DIMENSION, samePosLong, team1),
            "P1-1 register NASA workbench owner in overworld");
        check(!ledger.registerNasaWorkbenchOwnerIfAbsent(AscensionConstants.OVERWORLD_DIMENSION, samePosLong, team2),
            "P1-1 registerNasaWorkbenchOwnerIfAbsent refuses overwriting existing owner");
        check(ledger.registerNasaWorkbenchOwnerIfAbsent("ad_astra:moon", samePosLong, team2),
            "P1-1 same BlockPos in ad_astra:moon stored independently from overworld");
        check(team1.equals(ledger.getNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, samePosLong))
                && team2.equals(ledger.getNasaWorkbenchOwner("ad_astra:moon", samePosLong)),
            "P1-1 NASA workbench owners strictly isolated by dimension + pos");

        check(ledger.recordFirstIgnitionPart(playerA, team1, AscensionLedgerData.FIRST_IGNITION_PART_ROCKET),
            "P1-1 record individual 7F0B rocket part");
        check(ledger.hasFirstIgnitionPart(playerA, team1, "rocket")
                && !ledger.hasFirstIgnitionPart(playerA, team1, "fuel")
                && !ledger.hasFirstIgnitionPart(playerA, team1, "eye"),
            "P1-1 recording rocket part does NOT auto-check fuel or eye parts");
        check(ledger.hasFirstIgnitionPart(playerB, team1, "rocket")
                && !ledger.hasFirstIgnitionPart(playerB, team2, "rocket"),
            "P1-1 7F0B per-part progress shared within current team only");

        // 8e. P1-2: Strict per-rocket UnderTier release binding
        UUID rktA = UUID.randomUUID();
        UUID rktB = UUID.randomUUID();
        ledger.registerUnderTierPrompt(playerB, rktA, "ad_astra:mars", 1000L);
        check(!ledger.markUnderTierReleasedForRocket(playerB, rktB, 1010L),
            "P1-2 markUnderTierReleasedForRocket rejects mismatched rocket UUID");
        check(!ledger.markUnderTierReleasedForRocket(playerB, rktA, 1101L),
            "P1-2 markUnderTierReleasedForRocket rejects expired tick");
        check(ledger.markUnderTierReleasedForRocket(playerB, rktA, 1020L),
            "P1-2 markUnderTierReleasedForRocket accepts exact player + rocket within window");
        check(ledger.tryConsumeUnderTierConfirm(playerB, rktA, "ad_astra:mars", 1030L),
            "P1-2 second press succeeds after exact rocket release");

        // 8f. P1-4: Live VoyageRecord in-place partial pod claiming & voyageId claim deduplication
        CompoundTag podItem = new CompoundTag();
        podItem.putString("id", "minecraft:iron_ingot");
        podItem.putInt("count", 4);
        ListTag podItems = new ListTag();
        podItems.add(podItem);
        CompoundTag podCargo = new CompoundTag();
        podCargo.put("Items", podItems);

        VoyageRecord vPod = new VoyageRecord(
            "v_pod_batch", station.controllerUuid, origin, Direction.SOUTH, Stage.OUTER,
            origin.offset(0, 3, 0), UUID.randomUUID(), playerA, team1, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, new BlockPos(5, 70, 5),
            0L, 0L, 0L, 9000L, podCargo, 1500L, "ad_astra:fuel", false, new CompoundTag()
        );
        ledger.registerVoyage(vPod);
        check(vPod.hasUnclaimedCargoOrRocket() && !vPod.rocketClaimed,
            "P1-4 fresh VoyageRecord reports unclaimed rocket + cargo");
        check(ledger.updateVoyageRemainingCargo(playerA, "v_pod_batch", true, podItems),
            "P1-4 batch 1 claims rocket while leaving cargo on live VoyageRecord");
        check(vPod.rocketClaimed && !vPod.cargoHandedOver && vPod.hasUnclaimedCargoOrRocket(),
            "P1-4 after rocket claim, VoyageRecord still retains cargo and cargoHandedOver=false");

        // Dedup across save -> load even after claim is fully settled and removed
        StrandedCargoRecord dedupRec = new StrandedCargoRecord(
            "v_dedup_once", playerA, "ad_astra:moon", new BlockPos(1, 70, 1),
            "ad_astra:tier_1_rocket", 1, 500L, "ad_astra:fuel", new CompoundTag()
        );
        check(ledger.parkStrandedCargo(dedupRec), "P1-4 initial parkStrandedCargo succeeds");
        check(ledger.hasClaimForVoyage("v_dedup_once"), "P1-4 hasClaimForVoyage true while active");
        check(ledger.updateStrandedCargoRemaining(playerA, "v_dedup_once", true, new ListTag()),
            "P1-4 complete claim removes active StrandedCargoRecord");
        check(ledger.getStrandedCargo("v_dedup_once") == null && ledger.hasClaimForVoyage("v_dedup_once"),
            "P1-4 hasClaimForVoyage remains true after settlement to block replay");
        check(!ledger.parkStrandedCargo(dedupRec), "P1-4 replay parkStrandedCargo blocked by hasClaimForVoyage");
        check(!ledger.recordWreckageClaim(new WreckageClaim("v_dedup_once", playerA,
            AscensionConstants.OVERWORLD_DIMENSION, origin, new CompoundTag())),
            "P1-4 replay recordWreckageClaim blocked by hasClaimForVoyage");

        CompoundTag s8Tag = ledger.save(new CompoundTag(), null);
        AscensionLedgerData s8Reloaded = AscensionLedgerData.load(s8Tag, null);
        check(team1.equals(s8Reloaded.getNasaWorkbenchOwner(AscensionConstants.OVERWORLD_DIMENSION, samePosLong))
                && team2.equals(s8Reloaded.getNasaWorkbenchOwner("ad_astra:moon", samePosLong)),
            "P1-1 NASA dim@pos owner registry survives NBT round-trip");
        check(s8Reloaded.hasFirstIgnitionPart(playerA, team1, "rocket")
                && !s8Reloaded.hasFirstIgnitionPart(playerA, team1, "fuel"),
            "P1-1 7F0B per-part record survives NBT round-trip");
        check(s8Reloaded.getVoyage("v_pod_batch").rocketClaimed
                && s8Reloaded.getVoyage("v_pod_batch").hasUnclaimedCargoOrRocket(),
            "P1-4 VoyageRecord.rocketClaimed survives NBT round-trip");
        check(s8Reloaded.hasClaimForVoyage("v_dedup_once"),
            "P1-4 settled voyageId claim dedup survives NBT round-trip");
        check(s8Reloaded.updateVoyageRemainingCargo(playerA, "v_pod_batch", true, new ListTag())
                && s8Reloaded.getVoyage("v_pod_batch").cargoHandedOver
                && !s8Reloaded.getVoyage("v_pod_batch").hasUnclaimedCargoOrRocket(),
            "P1-4 final pod batch marks VoyageRecord cargoHandedOver=true");

        // 8g. UI & Client Cache: EYE_LOADED / 0% CHARGING socket display + 100t TTL & cross-dim prune
        DimensionalRiftSpec spec = DimensionalRiftSpec.loadEmbedded();
        check(!AscensionStationService.isRiftOpenPhase(StationPhase.IDLE)
                && !AscensionStationService.isRiftOpenPhase(StationPhase.EYE_LOADED)
                && !AscensionStationService.isRiftOpenPhase(StationPhase.CHARGING),
            "UI isRiftOpenPhase false for IDLE/EYE_LOADED/CHARGING");
        check(AscensionStationService.isRiftOpenPhase(StationPhase.OPENING)
                && AscensionStationService.isRiftOpenPhase(StationPhase.READY)
                && AscensionStationService.isRiftOpenPhase(StationPhase.IGNITED_LOCKED)
                && AscensionStationService.isRiftOpenPhase(StationPhase.CLOSING)
                && AscensionStationService.isRiftOpenPhase(StationPhase.COLLAPSING),
            "UI isRiftOpenPhase true for OPENING/READY/IGNITED_LOCKED/CLOSING/COLLAPSING");

        DryRunReport eyeLoadedRep = DimensionalRiftRenderer.dryRunBuildVertices(
            spec, 0, 0, 1.0, Stage.INNER, StationPhase.EYE_LOADED, 42L, 0.0f, false
        );
        DryRunReport zeroChargeRep = DimensionalRiftRenderer.dryRunBuildVertices(
            spec, 0, 0, 1.0, Stage.INNER, StationPhase.CHARGING, 42L, 0.0f, false
        );
        DryRunReport readyRep = DimensionalRiftRenderer.dryRunBuildVertices(
            spec, 0, 0, 1.0, Stage.INNER, StationPhase.READY, 42L, 1.0f, false
        );
        check(eyeLoadedRep.poseStackBalanced() && eyeLoadedRep.totalVertices() > 0
                && eyeLoadedRep.totalVertices() < readyRep.totalVertices(),
            "UI EYE_LOADED renders floating eye + 3D halo while keeping 36x12 rift closed");
        check(zeroChargeRep.poseStackBalanced() && zeroChargeRep.totalVertices() > 0
                && zeroChargeRep.totalVertices() < readyRep.totalVertices(),
            "UI 0% CHARGING renders floating eye + 3D halo while keeping 36x12 rift closed");

        AscensionNetwork.clearClientCache();
        RiftSyncPayload cachePayload = new RiftSyncPayload(
            ctrlPos, origin, (byte) Direction.SOUTH.ordinal(), true, 0,
            (byte) Stage.INNER.ordinal(), (byte) StationPhase.EYE_LOADED.ordinal(), 1000L, 77L, 0.0f
        );
        AscensionNetwork.applyClientRiftSync(cachePayload, "minecraft:the_nether", 1000L);
        check(AscensionNetwork.CLIENT_RIFTS.isEmpty() && AscensionNetwork.CLIENT_RIFT_ENTRIES.isEmpty(),
            "Cache non-Overworld RiftSyncPayload rejected");
        AscensionNetwork.applyClientRiftSync(cachePayload, AscensionConstants.OVERWORLD_DIMENSION, 1000L);
        check(AscensionNetwork.CLIENT_RIFTS.containsKey(ctrlPos)
                && AscensionNetwork.CLIENT_RIFT_ENTRIES.containsKey(ctrlPos),
            "Cache Overworld RiftSyncPayload stored with timestamp");
        AscensionNetwork.pruneExpiredOrOtherDimRifts(AscensionConstants.OVERWORLD_DIMENSION, 1099L, 100L);
        check(AscensionNetwork.CLIENT_RIFTS.containsKey(ctrlPos),
            "Cache entry within 100t heartbeat TTL retained");
        AscensionNetwork.pruneExpiredOrOtherDimRifts(AscensionConstants.OVERWORLD_DIMENSION, 1101L, 100L);
        check(AscensionNetwork.CLIENT_RIFTS.isEmpty() && AscensionNetwork.CLIENT_RIFT_ENTRIES.isEmpty(),
            "Cache entry exceeding 100t heartbeat TTL pruned automatically");
        AscensionNetwork.applyClientRiftSync(cachePayload, AscensionConstants.OVERWORLD_DIMENSION, 2000L);
        AscensionNetwork.pruneExpiredOrOtherDimRifts("ad_astra:moon", 2005L, 100L);
        check(AscensionNetwork.CLIENT_RIFTS.isEmpty() && AscensionNetwork.CLIENT_RIFT_ENTRIES.isEmpty(),
            "Cache cleared immediately on dimension switch away from Overworld");
    }

    // -------------------------------------------------------------------------
    // Suite 9: 0.18.3 Round-4 Final Closure (2xP0, 5xP1, CLOSING Rift/Eye Gap)
    // -------------------------------------------------------------------------
    private static void runSuite9AuditRound4FinalClosureRegression() {
        System.out.println("[Suite 9] 0.18.3 Round-4 Final Closure (P0-1..2, P1-1..5, CLOSING Gap)...");

        // 9a. P0-1: Occupant-mismatch abort strictly assigns rocket & cargo ONLY to voyage.riderUuid
        UUID ownerA = UUID.randomUUID();
        UUID impostorB = UUID.randomUUID();
        check(ownerA.equals(AscensionFlightService.resolveRecoveryCargoRecipient(ownerA, impostorB)),
            "P0-1 resolveRecoveryCargoRecipient(ownerA, impostorB) always returns ownerA");
        check(ownerA.equals(AscensionFlightService.resolveRecoveryCargoRecipient(ownerA, null)),
            "P0-1 resolveRecoveryCargoRecipient(ownerA, null) returns ownerA");
        check(ownerA.equals(AscensionFlightService.resolveRecoveryCargoRecipient(ownerA, ownerA)),
            "P0-1 resolveRecoveryCargoRecipient(ownerA, ownerA) returns ownerA");

        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        BlockPos origin = new BlockPos(500, 64, -300);
        BlockPos ctrlPos = new BlockPos(500, 67, -282);
        StationRecord station = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());
        CompoundTag ownerCargo = new CompoundTag();
        ListTag cargoItems = new ListTag();
        CompoundTag stackTag = new CompoundTag();
        stackTag.putString("id", "ad_astra:ostrum_ingot");
        stackTag.putInt("count", 12);
        cargoItems.add(stackTag);
        ownerCargo.put("Items", cargoItems);

        WreckageClaim ownerWreck = new WreckageClaim(
            "v_impostor_abort",
            AscensionFlightService.resolveRecoveryCargoRecipient(ownerA, impostorB),
            AscensionConstants.OVERWORLD_DIMENSION,
            origin,
            ownerCargo,
            "ad_astra:cryo_fuel",
            1800L
        );
        check(ledger.recordWreckageClaim(ownerWreck), "P0-1 record owner-bound WreckageClaim");
        check(ledger.claimWreckageOnce(impostorB, "v_impostor_abort") == null,
            "P0-1 replacement occupant impostorB gets zero items from owner WreckageClaim");
        check(ledger.claimWreckageOnce(ownerA, "v_impostor_abort") != null,
            "P0-1 original voyage.riderUuid ownerA reclaims cargo by voyageId");

        // 9b. P0-2: Cold-restart multi-tick areEntitiesLoaded state machine
        check(AscensionFlightService.evaluateColdRestartReconcile(false, 0, false, false, false, false)
                == TransferReconcileOutcome.WAIT_FREEZE_FOR_ENTITIES,
            "P0-2 unloaded entity sections -> WAIT_FREEZE_FOR_ENTITIES");
        check(AscensionFlightService.evaluateColdRestartReconcile(false, 5, true, false, false, false)
                == TransferReconcileOutcome.WAIT_FREEZE_FOR_ENTITIES,
            "P0-2 even with high counter, any unloaded section -> WAIT_FREEZE_FOR_ENTITIES");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 1, false, false, false, false)
                == TransferReconcileOutcome.WAIT_FREEZE_FOR_ENTITIES,
            "P0-2 readyTicks=1 (<2) -> WAIT_FREEZE_FOR_ENTITIES");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 2, false, true, false, false)
                == TransferReconcileOutcome.ABORT_SOURCE_ROCKET_INTACT,
            "P0-2 readyTicks=2 + alive source rocket + !playerInTarget -> ABORT_SOURCE_ROCKET_INTACT (zero dupe wreckage)");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 2, false, false, false, false)
                == TransferReconcileOutcome.ABORT_RECORD_WRECKAGE,
            "P0-2 readyTicks=2 + absent source rocket + !playerInTarget -> ABORT_RECORD_WRECKAGE");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 2, true, true, false, false)
                == TransferReconcileOutcome.LAND_DESTROY_SOURCE_AND_PARK,
            "P0-2 readyTicks=2 + alive source rocket + playerInTarget -> LAND_DESTROY_SOURCE_AND_PARK");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 2, true, false, false, false)
                == TransferReconcileOutcome.LAND_PARK_STRANDED,
            "P0-2 readyTicks=2 + absent source rocket + playerInTarget -> LAND_PARK_STRANDED");
        check(AscensionFlightService.evaluateColdRestartReconcile(true, 2, true, false, false, true)
                == TransferReconcileOutcome.LAND_ALREADY_HANDED_OVER,
            "P0-2 readyTicks=2 + existing claim -> LAND_ALREADY_HANDED_OVER (dedup)");

        // 9c. P1-1: Independent per-voyage 3-energy hold survives station CLOSING & NBT round-trip
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);

        VoyageRecord vHold = makeVoyage("v_energy_hold_1", station.controllerUuid, origin, ownerA, null, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        check(ledger.registerVoyage(vHold), "P1-1 register v_energy_hold_1");
        check(ledger.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P1-1 opening reserves 40000/12000/1000");
        check(ledger.attachEnergyHoldToVoyage(ctrlPos, "v_energy_hold_1", 40_000L, 12_000L, 1_000L),
            "P1-1 attachEnergyHoldToVoyage binds hold to v_energy_hold_1");
        check(station.getAvailableFe() == 0L && station.getAvailableMana() == 0L && station.getAvailableSource() == 0L,
            "P1-1 available balance drops to 0 while hold is active (blocks overdraft)");
        check(!station.reserveEnergyForOpening(1L, 0L, 0L),
            "P1-1 second voyage cannot overdraft held 3-energy");

        // Simulate 36-tick CLOSING calling releaseReservedEnergy() + save/load across restart
        station.releaseReservedEnergy();
        check(station.hasVoyageEnergyHold("v_energy_hold_1"),
            "P1-1 releaseReservedEnergy during CLOSING never clears voyageEnergyHolds");
        CompoundTag holdSaved = ledger.save(new CompoundTag(), null);
        AscensionLedgerData holdReloaded = AscensionLedgerData.load(holdSaved, null);
        StationRecord holdSt = holdReloaded.getStation(ctrlPos);
        check(holdSt != null && holdSt.hasVoyageEnergyHold("v_energy_hold_1")
                && holdSt.accountFe == 40_000L && holdSt.accountMana == 12_000L && holdSt.accountSource == 1_000L,
            "P1-1 voyageEnergyHolds & balances survive save->load across restart");
        check(holdReloaded.commitVoyageEnergyHold(ctrlPos, "v_energy_hold_1"),
            "P1-1 commitVoyageEnergyHold commits held energy after CLOSING & restart");
        check(holdSt.accountFe == 0L && holdSt.accountMana == 0L && holdSt.accountSource == 0L
                && !holdSt.hasVoyageEnergyHold("v_energy_hold_1")
                && holdReloaded.getVoyage("v_energy_hold_1").energySettled,
            "P1-1 account balances deducted cleanly to 0/0/0 and voyage marked energySettled=true");
        check(!holdReloaded.commitVoyageEnergyHold(ctrlPos, "v_energy_hold_1"),
            "P1-1 second commitVoyageEnergyHold is idempotent (returns false)");

        // Release hold path preserves balances
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        VoyageRecord vAbortHold = makeVoyage("v_energy_hold_abort", station.controllerUuid, origin, ownerA, null, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        ledger.registerVoyage(vAbortHold);
        check(ledger.attachEnergyHoldToVoyage(ctrlPos, "v_energy_hold_abort", 40_000L, 12_000L, 1_000L),
            "P1-1 attach hold for abortable voyage");
        check(ledger.releaseVoyageEnergyHold(ctrlPos, "v_energy_hold_abort"),
            "P1-1 releaseVoyageEnergyHold releases without deducting account");
        check(station.accountFe == 80_000L && station.accountMana == 24_000L && station.accountSource == 2_000L,
            "P1-1 account balances preserved intact on releaseVoyageEnergyHold");

        // 9d. P1-2: Strict exact rocket item ID matching (reject parts like rocket_fin / rocket_nose_cone)
        check(!AscensionFlightService.isExactRocketItemId("ad_astra:rocket_fin"),
            "P1-2 ad_astra:rocket_fin rejected by isExactRocketItemId");
        check(!AscensionFlightService.isExactRocketItemId("ad_astra:rocket_nose_cone"),
            "P1-2 ad_astra:rocket_nose_cone rejected by isExactRocketItemId");
        check(!AscensionFlightService.isExactRocketItemId("minecraft:firework_rocket"),
            "P1-2 minecraft:firework_rocket rejected by isExactRocketItemId");
        check(!AscensionFlightService.isExactRocketItemId(null),
            "P1-2 null rejected by isExactRocketItemId");
        check(AscensionFlightService.isExactRocketItemId("ad_astra:tier_1_rocket")
                && AscensionFlightService.isExactRocketItemId("ad_astra:tier_2_rocket")
                && AscensionFlightService.isExactRocketItemId("ad_astra:tier_3_rocket")
                && AscensionFlightService.isExactRocketItemId("ad_astra:tier_4_rocket"),
            "P1-2 exact ad_astra:tier_1_rocket..tier_4_rocket accepted");

        // 9e. P1-3: Async RESERVED 200t preload timeout vs IGNITED exemption + station timeout handler bound
        check(AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.RESERVED, 201L),
            "P1-3 RESERVED at 201t triggers async preload timeout");
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.IGNITED, 250L),
            "P1-3 IGNITED at 250t exempt from preload timeout");
        check(AscensionStationService.stationIgnitionTimeoutHandler != null,
            "P1-3 AscensionStationService.stationIgnitionTimeoutHandler is bound");

        // 9f. P1-5: C2S UnderTierReleasePayload rocketEntityId strict verification
        check(AscensionNetwork.underTierReleaseEntityHandler != null,
            "P1-5 AscensionNetwork.underTierReleaseEntityHandler is bound");
        check(!AscensionFlightService.validateUnderTierReleaseEntity(101, 202),
            "P1-5 mismatched rocketEntityId rejected");
        check(!AscensionFlightService.validateUnderTierReleaseEntity(-1, -1),
            "P1-5 negative rocketEntityId rejected");
        check(AscensionFlightService.validateUnderTierReleaseEntity(101, 101),
            "P1-5 matching rocketEntityId accepted");

        // 9g. UI CLOSING gap: preserved closingRouteIndex + hasEye=false renders closing rift with ZERO eye/halo vertices
        DimensionalRiftSpec spec = DimensionalRiftSpec.loadEmbedded();
        Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder> fixedMap = new Object2ObjectLinkedOpenHashMap<>();
        DimensionalRiftRenderer.onRegisterRenderBuffers(new RegisterRenderBuffersEvent(fixedMap));
        try (ByteBufferBuilder shared = new ByteBufferBuilder(65536)) {
            HeadlessRealBufferSource buf = new HeadlessRealBufferSource(shared, fixedMap);
            RiftSyncPayload closingNoEye = new RiftSyncPayload(
                ctrlPos, origin, (byte) Direction.SOUTH.ordinal(),
                true, false, 3, (byte) Stage.OUTER.ordinal(), (byte) StationPhase.CLOSING.ordinal(),
                100L, 0x999L, 0.0f
            );
            RiftSyncPayload closingWithEye = new RiftSyncPayload(
                ctrlPos, origin, (byte) Direction.SOUTH.ordinal(),
                true, true, 3, (byte) Stage.OUTER.ordinal(), (byte) StationPhase.CLOSING.ordinal(),
                100L, 0x999L, 0.0f
            );
            RiftSyncPayload invalidNegRoute = new RiftSyncPayload(
                ctrlPos, origin, (byte) Direction.SOUTH.ordinal(),
                true, false, -1, (byte) Stage.OUTER.ordinal(), (byte) StationPhase.CLOSING.ordinal(),
                100L, 0x999L, 0.0f
            );
            PoseStack ps1 = new PoseStack();
            DryRunReport repNoEye = DimensionalRiftRenderer.renderSingleRiftForTest(
                ps1, buf, spec, closingNoEye, 110.0, 0.0f, 0, false
            );
            PoseStack ps2 = new PoseStack();
            DryRunReport repWithEye = DimensionalRiftRenderer.renderSingleRiftForTest(
                ps2, buf, spec, closingWithEye, 110.0, 0.0f, 0, false
            );
            PoseStack ps3 = new PoseStack();
            DryRunReport repNegRoute = DimensionalRiftRenderer.renderSingleRiftForTest(
                ps3, buf, spec, invalidNegRoute, 110.0, 0.0f, 0, false
            );
            check(repNoEye.poseStackBalanced() && ps1.clear() && repNoEye.totalVertices() > 0,
                "UI CLOSING with hasEye=false and closingRouteIndex=3 emits positive closing rift vertices");
            check(repWithEye.poseStackBalanced() && ps2.clear() && repNoEye.totalVertices() < repWithEye.totalVertices(),
                "UI CLOSING with hasEye=false omits consumed eye core, aura, 3D halo & inner beams");
            check(repNegRoute.poseStackBalanced() && ps3.clear() && repNegRoute.totalVertices() == 0,
                "UI routeIndex=-1 emits 0 vertices and never falls back to route 0");

            DryRunReport eyeOnlyDry = DimensionalRiftRenderer.dryRunBuildVertices(
                spec, 3, 0, 1.0, Stage.OUTER, StationPhase.EYE_LOADED, 0x999L, 0.0f, false, false
            );
            check(eyeOnlyDry.totalVertices() == 0 && eyeOnlyDry.poseStackBalanced(),
                "UI EYE_LOADED with hasEye=false emits 0 vertices");
        } finally {
            for (ByteBufferBuilder b : fixedMap.values()) {
                b.close();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Suite 10: 0.18.4 Round-5 Final Closure (P0, P1-1..3, P2)
    // -------------------------------------------------------------------------
    private static void runSuite10AuditRound5FinalClosureRegression() {
        System.out.println("[Suite 10] 0.18.4 Round-5 Final Closure (P0, P1-1..3, P2)...");

        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        BlockPos origin = new BlockPos(600, 64, -400);
        BlockPos ctrlPos = new BlockPos(600, 67, -382);
        StationRecord station = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());

        // 10a. P0: Unreserved RESERVED preload cancel/timeout MUST NOT conjure eye or emit PendingEyeClaim
        station.insertedEyeId = "cmnh:eye_the_nether";
        station.selectedTarget = "minecraft:the_nether";
        station.phase = StationPhase.READY;
        VoyageRecord vPreload = makeVoyage("v_r5_preload", station.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        check(ledger.registerVoyage(vPreload), "P0 register unreserved RESERVED preload voyage");

        // Player cancels opening and extracts the eye physically from the station (slot now empty)
        station.insertedEyeId = null;
        station.selectedTarget = null;
        station.eyeReservedByVoyageId = null;
        station.phase = StationPhase.IDLE;

        // Calling refundEyeOnAbort or commitEyeConsumption for unreserved preload MUST fail & NEVER refill slot!
        check(!ledger.refundEyeOnAbort("v_r5_preload", playerA),
            "P0 refundEyeOnAbort rejects unreserved RESERVED preload (no lock ownership)");
        check(station.insertedEyeId == null,
            "P0 empty eye slot stays null after unreserved preload refund attempt (zero eye dupe)");
        check(!ledger.commitEyeConsumption("v_r5_preload", EyeCommitReason.TRANSFER_COMMITTED),
            "P0 commitEyeConsumption rejects unreserved RESERVED preload");

        // Even if controller is destroyed, unreserved RESERVED preload MUST NOT emit PendingEyeClaim
        BlockPos brokenCtrl2 = new BlockPos(620, 67, -382);
        StationRecord brokenSt2 = ledger.getOrCreateStation(brokenCtrl2, UUID.randomUUID());
        VoyageRecord vPreloadBroken = makeVoyage("v_r5_preload_broken", brokenSt2.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        ledger.registerVoyage(vPreloadBroken);
        ledger.markStationDestroyed(brokenCtrl2);
        check(!ledger.refundEyeOnAbort("v_r5_preload_broken", playerA),
            "P0 destroyed station rejects refundEyeOnAbort for unreserved RESERVED preload");
        check(ledger.getUnclaimedPendingEyes(playerA).isEmpty(),
            "P0 zero PendingEyeClaim emitted for unreserved preload on broken station");

        // Preload-only abort cleanly marks ABORTED + settled without touching station
        AscensionFlightService.abortReservedPreloadRecordOnly(ledger, vPreload);
        check(vPreload.state == VoyageState.ABORTED && vPreload.eyeSettled && vPreload.energySettled
                && station.insertedEyeId == null && station.phase == StationPhase.IDLE,
            "P0 abortReservedPreloadRecordOnly settles RESERVED preload cleanly without touching station");

        // Broken controller with genuine unreserved eye in slot still queues exactly 1 PendingEyeClaim via dedicated helper
        check(ledger.recordBrokenStationUnreservedEye("broken_real_1", playerA, "cmnh:eye_mars", brokenCtrl2),
            "P0 genuine unreserved eye on broken station queues PendingEyeClaim");
        check(ledger.getUnclaimedPendingEyes(playerA).size() == 1,
            "P0 exactly 1 PendingEyeClaim for genuine broken station eye");
        check(ledger.claimPendingEyeOnce(playerA, "broken_real_1") != null,
            "P0 owner reclaims genuine broken station PendingEyeClaim once");

        // 10b. P1-1: Real production sequence lockStationRecordForIgnition -> settleStationForVoyage -> RiftSyncPayload -> 36t CLOSING
        // Success branch (eyeConsumed = true)
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        station.insertedEyeId = "cmnh:eye_the_nether";
        station.selectedTarget = "minecraft:the_nether";
        station.phase = StationPhase.READY;
        check(ledger.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P1-1 reserve opening 3-energy for success branch");

        VoyageRecord vOk = makeVoyage("v_r5_ok", station.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        check(ledger.registerVoyage(vOk), "P1-1 register v_r5_ok");
        check(AscensionStationService.lockStationRecordForIgnition(ledger, station, "v_r5_ok", 1000L),
            "P1-1 lockStationRecordForIgnition locks eye + holds 3-energy + sets IGNITED_LOCKED");
        check(station.phase == StationPhase.IGNITED_LOCKED
                && "v_r5_ok".equals(station.activeVoyageId)
                && "v_r5_ok".equals(station.eyeReservedByVoyageId),
            "P1-1 station locked on v_r5_ok");

        check(AscensionStationService.settleStationForVoyage(ledger, station, vOk, "v_r5_ok", true, 1287L),
            "P1-1 atomic settleStationForVoyage(eyeConsumed=true) transitions current station");
        check(station.phase == StationPhase.COLLAPSING
                && station.activeVoyageId == null
                && station.eyeReservedByVoyageId == null
                && station.insertedEyeId == null
                && station.riftRouteLocked
                && station.closingRouteIndex == 0,
            "P1-1 depleted post-departure enters 20t COLLAPSING with cleared IDs/eye and preserved closingRouteIndex=0");
        check(station.accountFe == 0L && station.accountMana == 0L && station.accountSource == 0L
                && vOk.eyeSettled && vOk.eyeConsumed && vOk.energySettled,
            "P1-1 3-energy deducted to 0/0/0 and voyage eye/energy marked settled");

        RiftSyncPayload okClosingPayload = AscensionStationService.buildRiftSyncPayload(station, Direction.SOUTH, Stage.INNER);
        check(okClosingPayload.active() && !okClosingPayload.hasEye()
                && okClosingPayload.phaseOrdinal() == (byte) StationPhase.COLLAPSING.ordinal()
                && okClosingPayload.routeIndex() == 0,
            "P1-1 RiftSyncPayload immediately carries active=true, hasEye=false, phase=COLLAPSING, routeIndex=0");
        check(!AscensionStationService.advanceClosingPhaseIfReady(ledger, station, 1287L + 19L),
            "P1-1 COLLAPSING still active at +19t");
        check(AscensionStationService.advanceClosingPhaseIfReady(ledger, station, 1287L + 20L),
            "P1-1 COLLAPSING completes naturally at +20t");
        check(station.phase == StationPhase.IDLE && station.closingRouteIndex == -1 && !station.riftRouteLocked,
            "P1-1 after 20t COLLAPSING, station returns to IDLE with closingRouteIndex=-1");

        // Abort branch (eyeConsumed = false, intact supplied station stays READY then manual 100t CLOSING)
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        station.insertedEyeId = "cmnh:eye_the_nether";
        station.selectedTarget = "minecraft:the_nether";
        station.phase = StationPhase.READY;
        check(ledger.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P1-1 reserve opening 3-energy for abort branch");
        VoyageRecord vAbort = makeVoyage("v_r5_abort", station.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        ledger.registerVoyage(vAbort);
        check(AscensionStationService.lockStationRecordForIgnition(ledger, station, "v_r5_abort", 2000L),
            "P1-1 lockStationRecordForIgnition for abort branch");
        check(AscensionStationService.settleStationForVoyage(ledger, station, vAbort, "v_r5_abort", false, 2050L),
            "P1-1 atomic settleStationForVoyage(eyeConsumed=false) exits IGNITED_LOCKED");
        check(station.phase == StationPhase.READY
                && station.activeVoyageId == null
                && station.eyeReservedByVoyageId == null
                && "cmnh:eye_the_nether".equals(station.insertedEyeId)
                && station.accountFe == 40_000L && station.accountMana == 12_000L && station.accountSource == 1_000L,
            "P1-1 abort clears lock into READY (never stuck IGNITED_LOCKED), preserves eye & 3-energy");
        check(AscensionStationService.cancelOpeningForRecord(ledger, station, 2050L)
                && station.phase == StationPhase.CLOSING,
            "P1-1 manual cancel transitions READY -> 100t CLOSING");
        check(!AscensionStationService.advanceClosingPhaseIfReady(ledger, station, 2050L + 99L),
            "P1-1 100t CLOSING still active at +99t");
        check(AscensionStationService.advanceClosingPhaseIfReady(ledger, station, 2050L + 100L)
                && station.phase == StationPhase.EYE_LOADED && station.closingRouteIndex == -1,
            "P1-1 manual 100t CLOSING returns to EYE_LOADED with closingRouteIndex=-1");

        // Late old voyage settlement MUST NOT disturb newer voyage occupying station
        station.phase = StationPhase.READY;
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        VoyageRecord vOld = makeVoyage("v_r5_old", station.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        VoyageRecord vNew = makeVoyage("v_r5_new", station.controllerUuid, origin, playerB, null, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        ledger.registerVoyage(vOld);
        ledger.registerVoyage(vNew);
        check(ledger.attachEnergyHoldToVoyage(ctrlPos, "v_r5_old", 40_000L, 12_000L, 1_000L),
            "P1-1 attach independent energy hold for old late voyage");
        check(AscensionStationService.lockStationRecordForIgnition(ledger, station, "v_r5_new", 3000L),
            "P1-1 newer voyage v_r5_new occupies IGNITED_LOCKED station");
        check(!AscensionStationService.settleStationForVoyage(ledger, station, vOld, "v_r5_old", true, 3010L),
            "P1-1 late settlement of v_r5_old returns false (does not disturb station phase)");
        check(station.phase == StationPhase.IGNITED_LOCKED
                && "v_r5_new".equals(station.activeVoyageId)
                && "v_r5_new".equals(station.eyeReservedByVoyageId)
                && vOld.energySettled && station.accountFe == 40_000L,
            "P1-1 late settlement deducts v_r5_old hold while preserving v_r5_new lock & phase intact");

        // 10c. P1-2: Strict placement token attribution & disk-load rejection
        AscensionFlightService.clearPendingRocketPlacersForTest();
        BlockPos padPos = new BlockPos(600, 67, -400);
        AscensionFlightService.registerPendingRocketPlacer(
            AscensionConstants.OVERWORLD_DIMENSION, padPos, playerA, teamA, 5000L
        );
        check(AscensionFlightService.recordRocketPlacementFromToken(
                ledger, AscensionConstants.OVERWORLD_DIMENSION, padPos, true, 5000L) == null,
            "P1-2 loadedFromDisk=true never consumes token or records 7F0B rocket part");
        check(!ledger.hasFirstIgnitionPart(playerA, teamA, "rocket"),
            "P1-2 disk load leaves 7F0B rocket part unrecorded");
        check(AscensionFlightService.recordRocketPlacementFromToken(
                ledger, AscensionConstants.OVERWORLD_DIMENSION, padPos, false, 5003L) == null,
            "P1-2 expired token (>2 ticks) rejected");
        check(AscensionFlightService.recordRocketPlacementFromToken(
                ledger, AscensionConstants.OVERWORLD_DIMENSION, padPos, false, 5003L) == null,
            "P1-2 missing token (bystander/command spawn) rejected");

        AscensionFlightService.registerPendingRocketPlacer(
            AscensionConstants.OVERWORLD_DIMENSION, padPos, playerA, teamA, 5010L
        );
        UUID recordedPlacer = AscensionFlightService.recordRocketPlacementFromToken(
            ledger, AscensionConstants.OVERWORLD_DIMENSION, padPos, false, 5011L
        );
        check(playerA.equals(recordedPlacer)
                && ledger.hasFirstIgnitionPart(playerA, teamA, "rocket")
                && !ledger.hasFirstIgnitionPart(playerB, null, "rocket"),
            "P1-2 valid short-lived placement token credits ONLY true placer + team, never bystander");

        // 10d. P1-3: RESERVED 200t hard limit + startup cleanup of ownerless RESERVED voyages
        check(!AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.RESERVED, 200L)
                && AscensionFlightService.shouldAbortForPreloadTimeout(VoyageState.RESERVED, 201L),
            "P1-3 RESERVED hard timeout triggers at >200 ticks");
        VoyageRecord vOrphanRes = makeVoyage("v_r5_orphan_res", station.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        check(ledger.registerVoyage(vOrphanRes) && vOrphanRes.state == VoyageState.RESERVED,
            "P1-3 register ownerless RESERVED preload before restart");
        ledger.reconcileTransientStatesOnStartup();
        check(vOrphanRes.state == VoyageState.ABORTED && vOrphanRes.eyeSettled && vOrphanRes.energySettled,
            "P1-3 reconcileTransientStatesOnStartup cleans ownerless RESERVED without touching station");
        check("v_r5_new".equals(station.activeVoyageId) && station.phase == StationPhase.IGNITED_LOCKED,
            "P1-3 ownerless RESERVED cleanup leaves station active voyage untouched");

        // 10e. P2: Offline TRANSFERRING 0-ticket policy & fail-closed return when all spots fail
        check(!AscensionFlightService.shouldHoldAuditChunkTickets(false, VoyageState.TRANSFERRING),
            "P2 offline player TRANSFERRING holds 0 audit chunk tickets");
        check(AscensionFlightService.shouldHoldAuditChunkTickets(true, VoyageState.TRANSFERRING),
            "P2 online player TRANSFERRING arms 9 audit chunk tickets");
        check(!AscensionFlightService.shouldHoldAuditChunkTickets(true, VoyageState.LANDED),
            "P2 non-TRANSFERRING state holds 0 audit chunk tickets");
        check(!AscensionFlightService.canProceedWithReturnTeleport(null)
                && AscensionFlightService.canProceedWithReturnTeleport(origin),
            "P2 return fails closed when verified safe spot is null (preserves ReturnRight & LANDED)");
    }

    // -------------------------------------------------------------------------
    // Suite 11: 0.18.5 Round-6 Final Closure (P0 Detached Eye, P1 Center+Hand, P2 Cancel+Filter)
    // -------------------------------------------------------------------------
    private static void runSuite11AuditRound6FinalClosureRegression() {
        System.out.println("[Suite 11] 0.18.5 Round-6 Final Closure (P0 Detached Eye, P1 Center+Hand, P2 Cancel+Filter)...");

        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        UUID teamB = UUID.randomUUID();
        BlockPos origin = new BlockPos(700, 64, -500);
        BlockPos ctrlPos = new BlockPos(700, 67, -482);

        // 11a. P0: Broken controller during TRANSFERRING -> detachedLockedEyeId persisted -> ABORTED emits exactly 1 PendingEyeClaim
        AscensionLedgerData ledger1 = AscensionLedgerData.createForTest();
        StationRecord st1 = ledger1.getOrCreateStation(ctrlPos, UUID.randomUUID());
        ledger1.depositEnergy(ctrlPos, 40_000L);
        ledger1.depositMana(ctrlPos, 12_000L);
        ledger1.depositSource(ctrlPos, 1_000L);
        st1.insertedEyeId = "cmnh:eye_mars";
        st1.selectedTarget = "ad_astra:mars";
        st1.phase = StationPhase.READY;
        check(ledger1.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P0-R6 reserve energy for TRANSFERRING broken-station test");

        VoyageRecord vTransAbort = makeVoyage("v_r6_trans_abort", st1.controllerUuid, origin, playerA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        check(ledger1.registerVoyage(vTransAbort), "P0-R6 register v_r6_trans_abort");
        check(AscensionStationService.lockStationRecordForIgnition(ledger1, st1, "v_r6_trans_abort", 100L),
            "P0-R6 lock station for v_r6_trans_abort");
        ledger1.transitionVoyage("v_r6_trans_abort", VoyageState.IGNITED);
        ledger1.transitionVoyage("v_r6_trans_abort", VoyageState.TRANSFERRING);

        // Break controller while voyage is TRANSFERRING
        check(AscensionStationService.settleBrokenStationRecord(ledger1, st1, playerA, 150L) == null,
            "P0-R6 breaking controller during TRANSFERRING does not world-drop eye");
        check("cmnh:eye_mars".equals(vTransAbort.detachedLockedEyeId)
                && !vTransAbort.eyeSettled
                && st1.insertedEyeId == null
                && st1.eyeReservedByVoyageId == null
                && ledger1.getUnclaimedPendingEyes(playerA).isEmpty(),
            "P0-R6 locked eye detached onto voyage.detachedLockedEyeId with 0 premature PendingEyeClaims");

        // Rebuild a new controller at the exact same BlockPos with a different eye before restart
        StationRecord rebuilt = ledger1.getOrCreateStation(ctrlPos, null);
        rebuilt.insertedEyeId = "cmnh:eye_moon";
        rebuilt.phase = StationPhase.EYE_LOADED;

        // NBT save -> load simulating cold restart
        CompoundTag saved1 = ledger1.save(new CompoundTag(), null);
        AscensionLedgerData reloaded1 = AscensionLedgerData.load(saved1, null);
        VoyageRecord vReloaded = reloaded1.getVoyage("v_r6_trans_abort");
        StationRecord stRebuilt = reloaded1.getStation(ctrlPos);
        check(vReloaded != null && "cmnh:eye_mars".equals(vReloaded.detachedLockedEyeId),
            "P0-R6 detachedLockedEyeId survives NBT save->load cold restart");

        // Cold-restart reconcile settles ABORTED (eyeConsumed=false)
        reloaded1.transitionVoyage("v_r6_trans_abort", VoyageState.ABORTED);
        check(!AscensionStationService.settleStationForVoyage(reloaded1, stRebuilt, vReloaded, "v_r6_trans_abort", false, 300L),
            "P0-R6 settling detached voyage does not disturb rebuilt station phase");
        check(vReloaded.eyeSettled && vReloaded.detachedLockedEyeId.isEmpty()
                && reloaded1.hasPendingEyeClaimForVoyage("v_r6_trans_abort")
                && reloaded1.getUnclaimedPendingEyes(playerA).size() == 1
                && "cmnh:eye_mars".equals(reloaded1.getUnclaimedPendingEyes(playerA).get(0).eyeItemId),
            "P0-R6 ABORTED detached voyage issues exactly 1 PendingEyeClaim and clears detachedLockedEyeId");
        check("cmnh:eye_moon".equals(stRebuilt.insertedEyeId) && stRebuilt.phase == StationPhase.EYE_LOADED,
            "P0-R6 newly rebuilt station at original BlockPos retains its own eye & phase untouched");

        // Duplicate late settlement is strictly idempotent (still exactly 1 PendingEyeClaim)
        AscensionStationService.settleStationForVoyage(reloaded1, stRebuilt, vReloaded, "v_r6_trans_abort", false, 320L);
        check(reloaded1.getUnclaimedPendingEyes(playerA).size() == 1,
            "P0-R6 duplicate late settlement still yields exactly 1 PendingEyeClaim (idempotent)");
        check(reloaded1.claimPendingEyeOnce(playerA, "v_r6_trans_abort") != null
                && reloaded1.hasPendingEyeClaimForVoyage("v_r6_trans_abort"),
            "P0-R6 owner claims PendingEyeClaim once while hasPendingEyeClaimForVoyage stays true");

        // Same TRANSFERRING broken-controller flow settling as LANDED (eyeConsumed=true) -> 0 PendingEyeClaims
        AscensionLedgerData ledger2 = AscensionLedgerData.createForTest();
        StationRecord st2 = ledger2.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st2.accountFe = 12_800_000L;
        st2.accountMana = 600_000L;
        st2.accountSource = 48_000L;
        st2.insertedEyeId = "cmnh:eye_venus";
        st2.selectedTarget = "ad_astra:venus";
        st2.phase = StationPhase.READY;
        check(ledger2.reserveEnergyForOpening(ctrlPos, 12_800_000L, 600_000L, 48_000L),
            "P0-R6 reserve energy for LANDED detached eye flow");
        VoyageRecord vTransLand = makeVoyage("v_r6_trans_land", st2.controllerUuid, origin, playerA, teamA, 3,
            "cmnh:eye_venus", "ad_astra:venus", false, false);
        ledger2.registerVoyage(vTransLand);
        check(AscensionStationService.lockStationRecordForIgnition(ledger2, st2, "v_r6_trans_land", 100L),
            "P0-R6 lock station for LANDED detached eye flow");
        ledger2.transitionVoyage("v_r6_trans_land", VoyageState.IGNITED);
        ledger2.transitionVoyage("v_r6_trans_land", VoyageState.TRANSFERRING);
        AscensionStationService.settleBrokenStationRecord(ledger2, st2, playerA, 150L);
        check("cmnh:eye_venus".equals(vTransLand.detachedLockedEyeId),
            "P0-R6 detachedLockedEyeId recorded for LANDED flow");
        AscensionStationService.settleStationForVoyage(ledger2, null, vTransLand, "v_r6_trans_land", true, 250L);
        check(vTransLand.eyeSettled && vTransLand.eyeConsumed && vTransLand.detachedLockedEyeId.isEmpty()
                && !ledger2.hasPendingEyeClaimForVoyage("v_r6_trans_land")
                && ledger2.getUnclaimedPendingEyes(playerA).isEmpty(),
            "P0-R6 LANDED detached voyage consumes eye cleanly with 0 PendingEyeClaims even when station==null");

        // Unreserved RESERVED preload on broken controller still emits 0 PendingEyeClaims
        StationRecord st3 = ledger2.getOrCreateStation(new BlockPos(740, 67, -482), UUID.randomUUID());
        VoyageRecord vUnresPre = makeVoyage("v_r6_unres_pre", st3.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        ledger2.registerVoyage(vUnresPre);
        AscensionStationService.settleBrokenStationRecord(ledger2, st3, playerA, 260L);
        check(vUnresPre.detachedLockedEyeId.isEmpty() && !ledger2.refundEyeOnAbort("v_r6_unres_pre", playerA)
                && ledger2.getUnclaimedPendingEyes(playerA).isEmpty(),
            "P0-R6 unreserved RESERVED preload on broken controller emits 0 PendingEyeClaims");

        // 11b. P1: Strict CENTER launchpad part + main/off-hand attribution (zero neighbor scan)
        AscensionLedgerData ledger3 = AscensionLedgerData.createForTest();
        AscensionFlightService.clearPendingRocketPlacersForTest();
        BlockPos centerPad = new BlockPos(700, 67, -500);
        BlockPos westEdgePad = centerPad.west(); // part=bottom/left (non-CENTER)

        // Same tick: playerA clicks non-CENTER edge -> rejected; playerB clicks CENTER -> registered
        check(!AscensionFlightService.recordRocketPlaceIntentForTest(
                AscensionConstants.OVERWORLD_DIMENSION, westEdgePad.asLong(), false,
                "ad_astra:tier_1_rocket", "MAIN_HAND", playerA, teamA, 6000L),
            "P1-R6 non-CENTER launchpad click (part=bottom) rejected");
        check(AscensionFlightService.recordRocketPlaceIntentForTest(
                AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(), true,
                "ad_astra:tier_1_rocket", "MAIN_HAND", playerB, teamB, 6000L),
            "P1-R6 CENTER launchpad MAIN_HAND click registered");
        UUID credited1 = AscensionFlightService.consumeRocketJoinForTest(
            ledger3, AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(),
            "ad_astra:tier_1_rocket", false, 6000L
        );
        check(playerB.equals(credited1)
                && !ledger3.hasFirstIgnitionPart(playerA, teamA, "rocket")
                && ledger3.hasFirstIgnitionPart(playerB, teamB, "rocket"),
            "P1-R6 rocket spawn at CENTER credits ONLY playerB (playerA stays empty)");

        // OFF_HAND placement on CENTER succeeds; loadedFromDisk=true never credits; wrong rocket item rejected
        AscensionLedgerData ledger4 = AscensionLedgerData.createForTest();
        AscensionFlightService.clearPendingRocketPlacersForTest();
        check(AscensionFlightService.recordRocketPlaceIntentForTest(
                AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(), true,
                "ad_astra:tier_2_rocket", "OFF_HAND", playerA, teamA, 6100L),
            "P1-R6 OFF_HAND click on CENTER launchpad registered");
        check(AscensionFlightService.consumeRocketJoinForTest(
                ledger4, AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(),
                "ad_astra:tier_2_rocket", true, 6100L) == null,
            "P1-R6 loadedFromDisk=true ignored for OFF_HAND token");
        check(AscensionFlightService.consumeRocketJoinForTest(
                ledger4, AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(),
                "ad_astra:tier_1_rocket", false, 6100L) == null,
            "P1-R6 mismatched rocket tier/item ID does not consume token");
        UUID creditedOff = AscensionFlightService.consumeRocketJoinForTest(
            ledger4, AscensionConstants.OVERWORLD_DIMENSION, centerPad.asLong(),
            "ad_astra:tier_2_rocket", false, 6101L
        );
        check(playerA.equals(creditedOff) && ledger4.hasFirstIgnitionPart(playerA, teamA, "rocket"),
            "P1-R6 OFF_HAND CENTER rocket placement accurately records 7F0B rocket part");

        // 11c. P2: Cancel opening immediately cancels RESERVED preloads + Nether/Planet candidate border/mayInteract filter
        check(AscensionStationService.stationCancelPreloadsHandler != null,
            "P2-R6 AscensionStationService.stationCancelPreloadsHandler is bound");
        AscensionLedgerData ledger5 = AscensionLedgerData.createForTest();
        StationRecord st5 = ledger5.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st5.insertedEyeId = "cmnh:eye_the_nether";
        st5.selectedTarget = "minecraft:the_nether";
        st5.phase = StationPhase.READY;
        VoyageRecord vPreCancel = makeVoyage("v_r6_cancel_pre", st5.controllerUuid, origin, playerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        ledger5.registerVoyage(vPreCancel);
        AscensionFlightService.seedPreloadStateForTest("v_r6_cancel_pre", vPreCancel.rocketUuid, "minecraft:the_nether", 7000L, 7200L);
        check(AscensionFlightService.hasActivePreloadStateForTest("v_r6_cancel_pre", vPreCancel.rocketUuid),
            "P2-R6 preload ticket & rocket mapping active before cancel");
        check(AscensionStationService.cancelOpeningForRecord(ledger5, st5, 7010L) && st5.phase == StationPhase.CLOSING,
            "P2-R6 cancelOpeningForRecord transitions READY -> CLOSING");
        int canceledCnt = AscensionFlightService.cancelReservedPreloadsForControllerRecord(ledger5, st5, null);
        check(canceledCnt == 1
                && vPreCancel.state == VoyageState.ABORTED
                && vPreCancel.eyeSettled && vPreCancel.energySettled
                && !AscensionFlightService.hasActivePreloadStateForTest("v_r6_cancel_pre", vPreCancel.rocketUuid)
                && "cmnh:eye_the_nether".equals(st5.insertedEyeId)
                && ledger5.getUnclaimedPendingEyes(playerA).isEmpty(),
            "P2-R6 cancel immediately aborts RESERVED preload, clears tickets/mapping, and never refunds/dupes eye");

        // Candidate presearch filter skips out-of-border and !mayInteract candidates and selects next valid safe spot
        boolean[][] candidates = new boolean[][]{
            {false, true, true},   // out of world border -> skip
            {true, false, true},   // !mayInteract (protected claim) -> skip
            {true, true, false},   // unsafe floor/headroom -> skip
            {true, true, true}     // valid safe candidate -> pick
        };
        int chosenIdx = -1;
        for (int i = 0; i < candidates.length; i++) {
            if (AscensionFlightService.isPresearchCandidateAllowed(candidates[i][0], candidates[i][1], candidates[i][2])) {
                chosenIdx = i;
                break;
            }
        }
        check(chosenIdx == 3
                && !AscensionFlightService.isPresearchCandidateAllowed(false, true, true)
                && !AscensionFlightService.isPresearchCandidateAllowed(true, false, true)
                && AscensionFlightService.isPresearchCandidateAllowed(true, true, true),
            "P2-R6 Nether/Planet candidate filter skips out-of-border & !mayInteract spots and picks next safe spot");
    }

    // -------------------------------------------------------------------------
    // Suite 12: 0.18.6 Round-7 Final Closure (P0 Broken IGNITED, P2 READY Auto-Closing, UI Notice)
    // -------------------------------------------------------------------------
    private static void runSuite12AuditRound7FinalClosureRegression() {
        System.out.println("[Suite 12] 0.18.6 Round-7 Final Closure (P0 Broken IGNITED, P2 READY Auto-Closing, UI Notice)...");

        UUID riderA = UUID.randomUUID();
        UUID breakerB = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        BlockPos origin = new BlockPos(800, 64, -600);
        BlockPos ctrlPos = new BlockPos(800, 67, -582);

        // 12a. P0: Other player (breakerB != riderA) breaks controller during IGNITED (countdown + mid-flight + heartbeat missing)
        check(AscensionStationService.stationBrokenIgnitedAbortHandler != null,
            "P0-R7 AscensionStationService.stationBrokenIgnitedAbortHandler is bound");

        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        StationRecord st = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        st.insertedEyeId = "cmnh:eye_the_nether";
        st.eyeOwnerUuid = riderA;
        st.selectedTarget = "minecraft:the_nether";
        st.phase = StationPhase.READY;
        check(ledger.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P0-R7 reserve 40000/12000/1000 before IGNITED lock");

        VoyageRecord vIgn = makeVoyage("v_r7_ignited_break", st.controllerUuid, origin, riderA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        check(ledger.registerVoyage(vIgn), "P0-R7 register IGNITED voyage");
        check(AscensionStationService.lockStationRecordForIgnition(ledger, st, "v_r7_ignited_break", 1000L),
            "P0-R7 lock station attaches 40000/12000/1000 voyageEnergyHold");
        ledger.transitionVoyage("v_r7_ignited_break", VoyageState.IGNITED);
        check(st.hasVoyageEnergyHold("v_r7_ignited_break") && st.getAvailableFe() == 0L,
            "P0-R7 active hold locks 40000 FE before controller break");

        AscensionFlightService.seedActiveRocketVoyageForTest(vIgn.rocketUuid, vIgn.voyageId);
        check(AscensionFlightService.hasActiveRocketVoyageForTest(vIgn.rocketUuid, vIgn.voyageId),
            "P0-R7 active rocket voyage tracking armed before break");

        // Wrap broken-ignited callback to observe invocation & verify real production callback executes too
        AscensionStationService.BrokenIgnitedAbortHandler origBrokenHandler =
            AscensionStationService.stationBrokenIgnitedAbortHandler;
        int[] brokenCallbackHits = new int[]{0};
        UUID[] capturedRecipient = new UUID[]{null};
        AscensionStationService.stationBrokenIgnitedAbortHandler = (lvl, pos, v, breaker) -> {
            brokenCallbackHits[0]++;
            capturedRecipient[0] = AscensionFlightService.resolveRecoveryCargoRecipient(v.riderUuid, breaker);
            if (origBrokenHandler != null) {
                origBrokenHandler.onBrokenStationWithIgnitedVoyage(lvl, pos, v, breaker);
            }
        };
        try {
            String dropEye = AscensionStationService.settleBrokenControllerRecord(ledger, st, null, breakerB, 1050L);
            check(dropEye == null, "P0-R7 broken IGNITED controller does not drop eye in world");
        } finally {
            AscensionStationService.stationBrokenIgnitedAbortHandler = origBrokenHandler;
        }

        check(brokenCallbackHits[0] == 1 && riderA.equals(capturedRecipient[0]),
            "P0-R7 broken IGNITED controller invokes source-world recovery callback attributing cargo strictly to riderA");
        check(!AscensionFlightService.hasActiveRocketVoyageForTest(vIgn.rocketUuid, vIgn.voyageId),
            "P0-R7 ACTIVE_VOYAGE_BY_ROCKET cleared on broken IGNITED controller");
        check(vIgn.state == VoyageState.ABORTED && vIgn.eyeSettled && !vIgn.eyeConsumed,
            "P0-R7 IGNITED voyage aborted and eyeSettled=true");
        check(st.destroyed && st.insertedEyeId == null && st.eyeReservedByVoyageId == null && st.activeVoyageId == null,
            "P0-R7 broken station eye slot stays null and locks cleared");
        check(ledger.getUnclaimedPendingEyes(breakerB).isEmpty(),
            "P0-R7 breakerB receives 0 PendingEyeClaims (cannot steal riderA eye)");
        check(ledger.getUnclaimedPendingEyes(riderA).size() == 1
                && "cmnh:eye_the_nether".equals(ledger.getUnclaimedPendingEyes(riderA).get(0).eyeItemId)
                && ledger.hasPendingEyeClaimForVoyage("v_r7_ignited_break"),
            "P0-R7 riderA receives exactly 1 PendingEyeClaim for v_r7_ignited_break");
        check(!st.hasVoyageEnergyHold("v_r7_ignited_break")
                && st.getTotalHeldFe() == 0L
                && st.accountFe == 40_000L && st.getAvailableFe() == 40_000L,
            "P0-R7 voyageEnergyHold fully released (availableFe == accountFe == 40000)");

        // Rebuild controller at exact same pos AND survive full NBT save -> load restart with zero energy hold leak
        StationRecord rebuiltNow = ledger.getOrCreateStation(ctrlPos, null);
        check(!rebuiltNow.destroyed && !rebuiltNow.hasVoyageEnergyHold("v_r7_ignited_break")
                && rebuiltNow.getAvailableFe() == 40_000L && rebuiltNow.insertedEyeId == null,
            "P0-R7 immediate rebuild at same pos has 0 leaked hold, availableFe=40000, empty eye slot");

        CompoundTag savedTag = ledger.save(new CompoundTag(), null);
        AscensionLedgerData reloaded = AscensionLedgerData.load(savedTag, null);
        StationRecord rebuiltAfterRestart = reloaded.getOrCreateStation(ctrlPos, null);
        check(!rebuiltAfterRestart.hasVoyageEnergyHold("v_r7_ignited_break")
                && rebuiltAfterRestart.accountFe == 40_000L && rebuiltAfterRestart.getAvailableFe() == 40_000L
                && reloaded.getUnclaimedPendingEyes(riderA).size() == 1,
            "P0-R7 rebuilt station after full NBT save->load has 0 leaked hold & availableFe=40000");

        // Idempotent duplicate settlement produces 0 extra eyes & never refills slot
        AscensionStationService.settleBrokenStationRecord(reloaded, rebuiltAfterRestart, breakerB, 1100L);
        check(reloaded.getUnclaimedPendingEyes(riderA).size() == 1
                && reloaded.getUnclaimedPendingEyes(breakerB).isEmpty()
                && rebuiltAfterRestart.insertedEyeId == null,
            "P0-R7 duplicate broken settlement strictly idempotent (still 1 eye for riderA, 0 for breakerB)");

        // Heartbeat missing-controller path (breakerUuid == null) during mid-ascent IGNITED
        AscensionLedgerData hbLedger = AscensionLedgerData.createForTest();
        BlockPos hbCtrl = new BlockPos(820, 67, -582);
        StationRecord hbSt = hbLedger.getOrCreateStation(hbCtrl, UUID.randomUUID());
        hbLedger.depositEnergy(hbCtrl, 40_000L);
        hbLedger.depositMana(hbCtrl, 12_000L);
        hbLedger.depositSource(hbCtrl, 1_000L);
        hbSt.insertedEyeId = "cmnh:eye_moon";
        hbSt.eyeOwnerUuid = riderA;
        hbSt.selectedTarget = "ad_astra:moon";
        hbSt.phase = StationPhase.READY;
        hbLedger.reserveEnergyForOpening(hbCtrl, 40_000L, 12_000L, 1_000L);
        VoyageRecord vHb = makeVoyage("v_r7_hb_missing", hbSt.controllerUuid, origin, riderA, teamA, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        hbLedger.registerVoyage(vHb);
        AscensionStationService.lockStationRecordForIgnition(hbLedger, hbSt, "v_r7_hb_missing", 2000L);
        hbLedger.transitionVoyage("v_r7_hb_missing", VoyageState.IGNITED);
        AscensionFlightService.seedActiveRocketVoyageForTest(vHb.rocketUuid, vHb.voyageId);
        AscensionStationService.settleBrokenControllerRecord(hbLedger, hbSt, null, null, 2150L);
        check(vHb.state == VoyageState.ABORTED
                && !AscensionFlightService.hasActiveRocketVoyageForTest(vHb.rocketUuid, vHb.voyageId)
                && hbLedger.getUnclaimedPendingEyes(riderA).size() == 1
                && !hbSt.hasVoyageEnergyHold("v_r7_hb_missing")
                && hbSt.getAvailableFe() == 40_000L,
            "P0-R7 heartbeat missing controller (breaker==null) aborts IGNITED, clears tracking, gives 1 eye to riderA & frees hold");

        // 12b. P0 regression guard: TRANSFERRING detached eye & unreserved RESERVED 0 refund intact
        AscensionLedgerData regLedger = AscensionLedgerData.createForTest();
        BlockPos regCtrl = new BlockPos(840, 67, -582);
        StationRecord regSt = regLedger.getOrCreateStation(regCtrl, UUID.randomUUID());
        regSt.insertedEyeId = "cmnh:eye_mars";
        regSt.selectedTarget = "ad_astra:mars";
        regSt.phase = StationPhase.READY;
        VoyageRecord vRegTrans = makeVoyage("v_r7_reg_trans", regSt.controllerUuid, origin, riderA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        regLedger.registerVoyage(vRegTrans);
        AscensionStationService.lockStationRecordForIgnition(regLedger, regSt, "v_r7_reg_trans", 3000L);
        regLedger.transitionVoyage("v_r7_reg_trans", VoyageState.IGNITED);
        regLedger.transitionVoyage("v_r7_reg_trans", VoyageState.TRANSFERRING);
        AscensionStationService.settleBrokenControllerRecord(regLedger, regSt, null, breakerB, 3050L);
        check("cmnh:eye_mars".equals(vRegTrans.detachedLockedEyeId)
                && regLedger.getUnclaimedPendingEyes(riderA).isEmpty()
                && regLedger.getUnclaimedPendingEyes(breakerB).isEmpty(),
            "P0-R7 regression guard: TRANSFERRING broken station still defers via detachedLockedEyeId with 0 premature claims");
        regLedger.transitionVoyage("v_r7_reg_trans", VoyageState.ABORTED);
        AscensionStationService.settleStationForVoyage(regLedger, regSt, vRegTrans, "v_r7_reg_trans", false, 3100L);
        check(regLedger.getUnclaimedPendingEyes(riderA).size() == 1 && regLedger.getUnclaimedPendingEyes(breakerB).isEmpty(),
            "P0-R7 regression guard: TRANSFERRING final ABORT gives 1 eye strictly to riderA");

        StationRecord unresSt = regLedger.getOrCreateStation(new BlockPos(860, 67, -582), UUID.randomUUID());
        VoyageRecord vUnres = makeVoyage("v_r7_unres_res", unresSt.controllerUuid, origin, riderA, teamA, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        regLedger.registerVoyage(vUnres);
        AscensionStationService.settleBrokenControllerRecord(regLedger, unresSt, null, breakerB, 3200L);
        check(!regLedger.hasPendingEyeClaimForVoyage("v_r7_unres_res")
                && regLedger.getUnclaimedPendingEyes(breakerB).isEmpty(),
            "P0-R7 regression guard: unreserved RESERVED preload on broken station emits 0 PendingEyeClaims");

        // 12c. P2: READY auto-CLOSING on structure loss AND window expiry both invoke stationCancelPreloadsHandler
        AscensionLedgerData readyLedger = AscensionLedgerData.createForTest();
        BlockPos readyCtrl = new BlockPos(880, 67, -582);
        StationRecord readySt = readyLedger.getOrCreateStation(readyCtrl, UUID.randomUUID());
        readySt.insertedEyeId = "cmnh:eye_the_nether";
        readySt.selectedTarget = "minecraft:the_nether";
        readySt.phase = StationPhase.READY;
        readySt.windowEndTick = 5000L;

        VoyageRecord vPreStruct = makeVoyage("v_r7_ready_struct", readySt.controllerUuid, origin, riderA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        readyLedger.registerVoyage(vPreStruct);
        AscensionFlightService.seedPreloadStateForTest("v_r7_ready_struct", vPreStruct.rocketUuid, "minecraft:the_nether", 4900L, 5100L);

        java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, BlockPos> origCancelHandler =
            AscensionStationService.stationCancelPreloadsHandler;
        int[] cancelHandlerCalls = new int[]{0};
        AscensionStationService.stationCancelPreloadsHandler = (lvl, pos) -> {
            cancelHandlerCalls[0]++;
            AscensionFlightService.cancelReservedPreloadsForControllerRecord(readyLedger, readySt, null);
        };
        try {
            // Case 1: READY structure loss -> auto CLOSING + cancel preloads
            check(AscensionStationService.tickReadyAutoClosing(null, readyLedger, readySt, false, 4950L),
                "P2-R7 READY structure loss transitions to CLOSING");
            check(readySt.phase == StationPhase.CLOSING
                    && cancelHandlerCalls[0] == 1
                    && vPreStruct.state == VoyageState.ABORTED
                    && !AscensionFlightService.hasActivePreloadStateForTest("v_r7_ready_struct", vPreStruct.rocketUuid)
                    && "cmnh:eye_the_nether".equals(readySt.insertedEyeId)
                    && readyLedger.getUnclaimedPendingEyes(riderA).isEmpty(),
                "P2-R7 READY structure loss triggers cancelPreloads, aborts RESERVED, clears ticket/map & keeps eye intact");

            // Case 2: READY window expiry -> auto CLOSING + cancel preloads
            readySt.phase = StationPhase.READY;
            readySt.windowEndTick = 6000L;
            VoyageRecord vPreExpire = makeVoyage("v_r7_ready_expire", readySt.controllerUuid, origin, riderA, teamA, 1,
                "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
            readyLedger.registerVoyage(vPreExpire);
            AscensionFlightService.seedPreloadStateForTest("v_r7_ready_expire", vPreExpire.rocketUuid, "minecraft:the_nether", 5950L, 6150L);

            check(!AscensionStationService.tickReadyAutoClosing(null, readyLedger, readySt, true, 5999L),
                "P2-R7 READY does not auto-close before windowEndTick");
            check(AscensionStationService.tickReadyAutoClosing(null, readyLedger, readySt, true, 6000L),
                "P2-R7 READY window expiry transitions to CLOSING");
            check(readySt.phase == StationPhase.CLOSING
                    && cancelHandlerCalls[0] == 2
                    && vPreExpire.state == VoyageState.ABORTED
                    && !AscensionFlightService.hasActivePreloadStateForTest("v_r7_ready_expire", vPreExpire.rocketUuid)
                    && "cmnh:eye_the_nether".equals(readySt.insertedEyeId)
                    && readyLedger.getUnclaimedPendingEyes(riderA).isEmpty(),
                "P2-R7 READY window expiry triggers cancelPreloads, aborts RESERVED, clears ticket/map & keeps eye intact");
        } finally {
            AscensionStationService.stationCancelPreloadsHandler = origCancelHandler;
        }

        // 12d. UI Notice: accurately distinguishes intact station return vs broken-station PendingEyeClaim, zero parentheses
        String intactMsg = AscensionFlightService.formatAbortedEyeOutcomeNotice(false, false);
        String intactRocketMsg = AscensionFlightService.formatAbortedEyeOutcomeNotice(false, true);
        String pendingMsg = AscensionFlightService.formatAbortedEyeOutcomeNotice(true, false);
        String pendingRocketMsg = AscensionFlightService.formatAbortedEyeOutcomeNotice(true, true);
        check(intactMsg.contains("退回基站") && !intactMsg.contains("待领记录")
                && !intactMsg.contains("（") && !intactMsg.contains("）"),
            "UI-R7 intact station notice reports return to station with zero lecturing parentheses");
        check(intactRocketMsg.contains("原火箭及舱货仍在源世界") && intactRocketMsg.contains("退回基站")
                && !intactRocketMsg.contains("（") && !intactRocketMsg.contains("）"),
            "UI-R7 intact station + source rocket notice accurate with zero lecturing parentheses");
        check(pendingMsg.contains("原基站已损毁") && pendingMsg.contains("待领记录") && pendingMsg.contains("右键任意维度飞升基站主控即可领取")
                && !pendingMsg.contains("（") && !pendingMsg.contains("）"),
            "UI-R7 broken-station PendingEyeClaim notice states broken station, pending claim & claim action without parentheses");
        check(pendingRocketMsg.contains("原火箭及舱货仍在源世界") && pendingRocketMsg.contains("待领记录")
                && pendingRocketMsg.contains("右键任意维度飞升基站主控即可领取")
                && !pendingRocketMsg.contains("（") && !pendingRocketMsg.contains("）"),
            "UI-R7 broken-station + source rocket PendingEyeClaim notice accurate without parentheses");
    }

    // -------------------------------------------------------------------------
    // Suite 13: 0.18.7 Round-8 Single P0 (Persistent Late Source-Rocket Recovery)
    // -------------------------------------------------------------------------
    private static void runSuite13AuditRound8LateSourceRocketRecoveryRegression() {
        System.out.println("[Suite 13] 0.18.7 Round-8 Single P0 (Persistent Late Source-Rocket Recovery)...");

        UUID ownerA = UUID.randomUUID();
        UUID breakerB = UUID.randomUUID();
        UUID riderNew = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        BlockPos origin = new BlockPos(900, 64, -700);
        BlockPos ctrlPos = new BlockPos(900, 67, -682);

        // Build live cargo payload: 1 T1 rocket + 7 diamonds
        CompoundTag liveCargo = new CompoundTag();
        ListTag diamondList = new ListTag();
        CompoundTag dTag = new CompoundTag();
        dTag.putString("id", "minecraft:diamond");
        dTag.putInt("count", 7);
        diamondList.add(dTag);
        liveCargo.put("Items", diamondList);

        // 13a. Controller loads first, rocket chunk NOT loaded -> broken by other player (breakerB) & heartbeat missing
        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        StationRecord st = ledger.getOrCreateStation(ctrlPos, UUID.randomUUID());
        ledger.depositEnergy(ctrlPos, 40_000L);
        ledger.depositMana(ctrlPos, 12_000L);
        ledger.depositSource(ctrlPos, 1_000L);
        st.insertedEyeId = "cmnh:eye_the_nether";
        st.eyeOwnerUuid = ownerA;
        st.selectedTarget = "minecraft:the_nether";
        st.phase = StationPhase.READY;
        check(ledger.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P0-R8 reserve 40000/12000/1000 before IGNITED lock");

        VoyageRecord vLate = makeVoyage("v_r8_late_rocket", st.controllerUuid, origin, ownerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        check(ledger.registerVoyage(vLate), "P0-R8 register IGNITED voyage v_r8_late_rocket");
        check(AscensionStationService.lockStationRecordForIgnition(ledger, st, "v_r8_late_rocket", 1000L),
            "P0-R8 lock station for v_r8_late_rocket");
        ledger.transitionVoyage("v_r8_late_rocket", VoyageState.IGNITED);
        AscensionFlightService.seedActiveRocketVoyageForTest(vLate.rocketUuid, vLate.voyageId);

        AscensionFlightService.DeferredRecoveryResult deferred = AscensionFlightService.handleBrokenControllerIgnitedRecovery(
            ledger, st, vLate, breakerB, false, null, 0L, null, true, true, 1050L
        );
        check(!deferred.capturedNow() && deferred.markedPending() && !deferred.cargoHandedOver(),
            "P0-R8 unloaded rocket defers recovery (capturedNow=false, markedPending=true, cargoHandedOver=false)");
        check(vLate.state == VoyageState.ABORTED
                && vLate.pendingSourceRocketRecovery
                && ledger.findPendingSourceRecoveryByRocket(vLate.rocketUuid) == vLate
                && ledger.getPendingSourceRecoveryVoyages().size() == 1,
            "P0-R8 voyage ABORTED + pendingSourceRocketRecovery=true + O(1) rocketUuid index active");
        check(ledger.getWreckageClaim("v_r8_late_rocket") == null
                && !ledger.hasClaimForVoyage("v_r8_late_rocket")
                && !vLate.cargoHandedOver,
            "P0-R8 zero premature WreckageClaim created while rocket entity is unloaded");
        check(ledger.getUnclaimedPendingEyes(ownerA).size() == 1
                && ledger.getUnclaimedPendingEyes(breakerB).isEmpty()
                && !st.hasVoyageEnergyHold("v_r8_late_rocket")
                && st.getAvailableFe() == 40_000L,
            "P0-R8 ownerA gets 1 PendingEyeClaim, breakerB gets 0, voyageEnergyHold released (availableFe=40000)");
        check(!AscensionFlightService.hasActiveRocketVoyageForTest(vLate.rocketUuid, vLate.voyageId)
                && !AscensionFlightService.hasActivePreloadStateForTest(vLate.voyageId, vLate.rocketUuid),
            "P0-R8 transient rocket map & preload tickets cleared (zero offline chunk tickets)");
        check(deferred.noticeMessage().contains("原火箭所在区块尚未加载")
                && deferred.noticeMessage().contains("待其加载后将自动安全回收火箭与货物")
                && !deferred.noticeMessage().contains("已在源世界安全回收")
                && !deferred.noticeMessage().contains("（") && !deferred.noticeMessage().contains("）"),
            "P0-R8 deferred notice accurately tells player recovery awaits chunk load with zero lecturing parentheses");

        String nonBrokenDeferredNotice = AscensionFlightService.formatDeferredSourceRecoveryNotice(false);
        check(nonBrokenDeferredNotice.contains("原火箭所在区块尚未加载")
                && !nonBrokenDeferredNotice.contains("原基站主控已损毁")
                && !nonBrokenDeferredNotice.contains("（") && !nonBrokenDeferredNotice.contains("）"),
            "P0-R8 non-broken deferred notice accurate with zero lecturing parentheses");

        // 13b. Full NBT save -> load simulating cold restart: pending flag & rocketUuid index survive intact
        CompoundTag savedTag = ledger.save(new CompoundTag(), null);
        AscensionLedgerData reloaded = AscensionLedgerData.load(savedTag, null);
        VoyageRecord vReloaded = reloaded.findPendingSourceRecoveryByRocket(vLate.rocketUuid);
        check(vReloaded != null
                && "v_r8_late_rocket".equals(vReloaded.voyageId)
                && vReloaded.pendingSourceRocketRecovery
                && !vReloaded.cargoHandedOver
                && reloaded.getPendingSourceRecoveryVoyages().size() == 1,
            "P0-R8 pendingSourceRocketRecovery & rocketUuid index survive NBT save->load cold restart");

        // 13c. Rebuild new controller at exact same pos & lock a brand-new voyage before late rocket arrives
        StationRecord rebuiltSt = reloaded.getOrCreateStation(ctrlPos, null);
        rebuiltSt.insertedEyeId = "cmnh:eye_moon";
        rebuiltSt.eyeOwnerUuid = riderNew;
        rebuiltSt.selectedTarget = "ad_astra:moon";
        rebuiltSt.phase = StationPhase.READY;
        check(reloaded.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L),
            "P0-R8 rebuilt station reserves 40000/12000/1000 for new voyage");
        VoyageRecord vNew = makeVoyage("v_r8_rebuilt_new", rebuiltSt.controllerUuid, origin, riderNew, null, 1,
            "cmnh:eye_moon", "ad_astra:moon", false, false);
        reloaded.registerVoyage(vNew);
        check(AscensionStationService.lockStationRecordForIgnition(reloaded, rebuiltSt, "v_r8_rebuilt_new", 2000L),
            "P0-R8 rebuilt station locks new voyage v_r8_rebuilt_new");
        reloaded.transitionVoyage("v_r8_rebuilt_new", VoyageState.IGNITED);
        check(reloaded.findPendingSourceRecoveryByRocket(vLate.rocketUuid) == vReloaded,
            "P0-R8 old pending source-rocket recovery completely independent of rebuilt station & new voyage");

        // 13d. Late rocket entity loads from disk (carrying 1 T1 + 7 diamonds) -> intercepted & handed over once to ownerA
        AscensionFlightService.LateRocketArrivalResult arrival = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloaded, vLate.rocketUuid, breakerB, liveCargo, 1500L, "ad_astra:fuel", false, false, 2045L
        );
        check(arrival.intercepted() && arrival.parkedToWreckage() && arrival.cargoHandedOver()
                && ownerA.equals(arrival.recipientUuid()),
            "P0-R8 late-loaded rocket intercepted, handed over once strictly to ownerA (never breakerB)");
        check(!vReloaded.pendingSourceRocketRecovery
                && reloaded.findPendingSourceRecoveryByRocket(vLate.rocketUuid) == null
                && reloaded.getPendingSourceRecoveryVoyages().isEmpty(),
            "P0-R8 pendingSourceRocketRecovery cleared and rocketUuid index emptied after capture");
        WreckageClaim lateClaim = reloaded.getWreckageClaim("v_r8_late_rocket");
        check(lateClaim != null && ownerA.equals(lateClaim.playerUuid)
                && lateClaim.sealedFuelMb == 1500L
                && lateClaim.tenSlotInventoryTag.getList("Items", Tag.TAG_COMPOUND).size() == 1
                && lateClaim.tenSlotInventoryTag.getList("Items", Tag.TAG_COMPOUND).getCompound(0).getInt("count") == 7,
            "P0-R8 WreckageClaim preserves exact 7 diamonds + 1500mB fuel strictly for ownerA");
        check(arrival.noticeMessage() != null
                && arrival.noticeMessage().contains("已安全回收")
                && !arrival.noticeMessage().contains("（") && !arrival.noticeMessage().contains("）"),
            "P0-R8 completion notice emitted only upon real capture with zero lecturing parentheses");
        check(rebuiltSt.phase == StationPhase.IGNITED_LOCKED
                && "v_r8_rebuilt_new".equals(rebuiltSt.activeVoyageId)
                && "cmnh:eye_moon".equals(rebuiltSt.insertedEyeId)
                && rebuiltSt.hasVoyageEnergyHold("v_r8_rebuilt_new")
                && rebuiltSt.accountFe == 40_000L,
            "P0-R8 late capture leaves rebuilt station lock, eye & 3-energy hold 100% untouched");

        // 13e. Second cold restart + duplicate late arrival & duplicate settleBrokenStationRecord -> strictly idempotent
        CompoundTag saved2 = reloaded.save(new CompoundTag(), null);
        AscensionLedgerData reloaded2 = AscensionLedgerData.load(saved2, null);
        AscensionFlightService.LateRocketArrivalResult dupArrival = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloaded2, vLate.rocketUuid, breakerB, liveCargo, 1500L, "ad_astra:fuel", true, true, 2200L
        );
        check(!dupArrival.intercepted() && !dupArrival.cargoHandedOver()
                && reloaded2.getUnclaimedPendingEyes(ownerA).size() == 1
                && reloaded2.getUnclaimedWreckageForPlayer(ownerA).size() == 1
                && reloaded2.getUnclaimedWreckageForPlayer(breakerB).isEmpty(),
            "P0-R8 second cold restart + duplicate arrival strictly idempotent (0 extra cargo, 0 extra eyes)");
        check(reloaded2.claimWreckageOnce(breakerB, "v_r8_late_rocket") == null
                && reloaded2.claimWreckageOnce(ownerA, "v_r8_late_rocket") != null,
            "P0-R8 only ownerA can claim late-captured rocket + 7 diamonds");

        // 13f. Consecutive missing-ticks evaluator: offline resets to 0 forever; online + 3x3 loaded closes cleanly at tick 2
        AscensionFlightService.MissingTicksDecision off1 = AscensionFlightService.evaluatePendingRecoveryMissingTicks(false, true, 1);
        AscensionFlightService.MissingTicksDecision unl1 = AscensionFlightService.evaluatePendingRecoveryMissingTicks(true, false, 1);
        AscensionFlightService.MissingTicksDecision on1 = AscensionFlightService.evaluatePendingRecoveryMissingTicks(true, true, 0);
        AscensionFlightService.MissingTicksDecision on2 = AscensionFlightService.evaluatePendingRecoveryMissingTicks(true, true, on1.nextConsecutiveTicks());
        check(off1.nextConsecutiveTicks() == 0 && !off1.shouldCloseWithoutRocket()
                && unl1.nextConsecutiveTicks() == 0 && !unl1.shouldCloseWithoutRocket(),
            "P0-R8 offline owner or unloaded origin 3x3 resets missing counter to 0 and keeps waiting persistently");
        check(on1.nextConsecutiveTicks() == 1 && !on1.shouldCloseWithoutRocket()
                && on2.nextConsecutiveTicks() == 2 && on2.shouldCloseWithoutRocket(),
            "P0-R8 online owner + naturally loaded 3x3 for 2 consecutive ticks closes missing-rocket recovery cleanly");

        // Verify closeout without rocket clears pending flag without fabricating cargo or extra eyes
        AscensionLedgerData closeLedger = AscensionLedgerData.createForTest();
        BlockPos closeCtrl = new BlockPos(940, 67, -682);
        StationRecord closeSt = closeLedger.getOrCreateStation(closeCtrl, UUID.randomUUID());
        closeSt.insertedEyeId = "cmnh:eye_mars";
        closeSt.eyeOwnerUuid = ownerA;
        closeSt.selectedTarget = "ad_astra:mars";
        closeSt.phase = StationPhase.READY;
        VoyageRecord vMissing = makeVoyage("v_r8_missing_close", closeSt.controllerUuid, origin, ownerA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        closeLedger.registerVoyage(vMissing);
        AscensionStationService.lockStationRecordForIgnition(closeLedger, closeSt, "v_r8_missing_close", 3000L);
        closeLedger.transitionVoyage("v_r8_missing_close", VoyageState.IGNITED);
        AscensionStationService.settleBrokenStationRecord(closeLedger, closeSt, null, 3050L);
        check(vMissing.pendingSourceRocketRecovery && closeLedger.findPendingSourceRecoveryByRocket(vMissing.rocketUuid) == vMissing,
            "P0-R8 heartbeat-missing broken station queues pendingSourceRocketRecovery via settleBrokenStationRecord");
        check(closeLedger.clearPendingSourceRocketRecovery("v_r8_missing_close")
                && !vMissing.pendingSourceRocketRecovery
                && closeLedger.findPendingSourceRecoveryByRocket(vMissing.rocketUuid) == null
                && !closeLedger.hasClaimForVoyage("v_r8_missing_close")
                && closeLedger.getUnclaimedPendingEyes(ownerA).size() == 1,
            "P0-R8 missing-rocket closeout clears pending state with 0 fabricated cargo and still exactly 1 eye");
    }

    // -------------------------------------------------------------------------
    // Suite 14: 0.18.8 Round-9 Single P1 (Post-Burn Fuel Sync & Cold-Restart Anti-Rebound)
    // -------------------------------------------------------------------------
    private static void runSuite14AuditRound9PostBurnFuelSyncAndAntiReboundRegression() {
        System.out.println("[Suite 14] 0.18.8 Round-9 Single P1 (Post-Burn Fuel Sync & Cold-Restart Anti-Rebound)...");

        UUID ownerA = UUID.randomUUID();
        UUID bystanderB = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        BlockPos origin = new BlockPos(960, 64, -760);
        BlockPos ctrlPos = new BlockPos(960, 67, -742);

        CompoundTag cargo7Diamonds = new CompoundTag();
        ListTag items = new ListTag();
        CompoundTag d = new CompoundTag();
        d.putString("id", "minecraft:diamond");
        d.putInt("count", 7);
        items.add(d);
        cargo7Diamonds.put("Items", items);

        // 14a. Normal fuel 3000 -> 0 mB: persisted across NBT cold restart & blocks rebound to 3000 mB
        AscensionLedgerData ledger1 = AscensionLedgerData.createForTest();
        StationRecord st1 = ledger1.getOrCreateStation(ctrlPos, UUID.randomUUID());
        ledger1.depositEnergy(ctrlPos, 40_000L);
        ledger1.depositMana(ctrlPos, 12_000L);
        ledger1.depositSource(ctrlPos, 1_000L);
        st1.insertedEyeId = "cmnh:eye_the_nether";
        st1.eyeOwnerUuid = ownerA;
        st1.selectedTarget = "minecraft:the_nether";
        st1.phase = StationPhase.READY;
        ledger1.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L);
        VoyageRecord vNormal = new VoyageRecord(
            "v_r9_normal_zero", st1.controllerUuid, origin, Direction.SOUTH, Stage.INNER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargo7Diamonds, 3000L, "ad_astra:fuel", false, new CompoundTag()
        );
        check(ledger1.registerVoyage(vNormal), "P1-R9 register normal-fuel voyage");
        check(AscensionStationService.lockStationRecordForIgnition(ledger1, st1, "v_r9_normal_zero", 1000L),
            "P1-R9 lock station for normal-fuel voyage");
        ledger1.transitionVoyage("v_r9_normal_zero", VoyageState.IGNITED);

        // Native consumeFuel(false) burns 3000 -> 0 mB
        check(ledger1.findLatestUnsettledVoyageByRocket(vNormal.rocketUuid) == vNormal,
            "P1-R9 findLatestUnsettledVoyageByRocket locates IGNITED normal-fuel voyage");
        check(ledger1.recordPostIgnitionFuel("v_r9_normal_zero", "", 0L),
            "P1-R9 recordPostIgnitionFuel accepts 0L as first-class post-burn value");
        check(vNormal.postIgnitionFuelRecorded && vNormal.postIgnitionFuelMb == 0L
                && vNormal.postIgnitionFuelFluidId.isEmpty() && vNormal.sealedFuelMb == 0L,
            "P1-R9 postIgnitionFuelRecorded=true, postIgnitionFuelMb=0L, sealedFuelMb synced to 0L");

        // Break controller while rocket unloaded -> save -> load cold restart
        AscensionFlightService.handleBrokenControllerIgnitedRecovery(
            ledger1, st1, vNormal, bystanderB, false, null, 0L, null, false, false, 1020L
        );
        CompoundTag savedNormal = ledger1.save(new CompoundTag(), null);
        AscensionLedgerData reloadedNormal = AscensionLedgerData.load(savedNormal, null);
        VoyageRecord vNormalReloaded = reloadedNormal.getVoyage("v_r9_normal_zero");
        check(vNormalReloaded != null && vNormalReloaded.postIgnitionFuelRecorded
                && vNormalReloaded.postIgnitionFuelMb == 0L
                && vNormalReloaded.postIgnitionFuelFluidId.isEmpty(),
            "P1-R9 postIgnitionFuelRecorded=true & 0L survive full NBT save->load cold restart");

        // Simulate stale .mca rebound returning 3000 mB on late arrival -> MUST reconcile to 0 mB
        AscensionFlightService.RocketFuelInfo zeroReconciled = AscensionFlightService.reconcilePostBurnFuel(
            vNormalReloaded, "ad_astra:fuel", 3000L
        );
        check(zeroReconciled.amountMb() == 0L && zeroReconciled.fluidId().isEmpty(),
            "P1-R9 reconcilePostBurnFuel clamps stale 3000 mB rebound back to 0 mB");

        AscensionFlightService.LateRocketArrivalResult arrivalNormal = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloadedNormal, vNormal.rocketUuid, null, cargo7Diamonds, 3000L, "ad_astra:fuel", false, false, 1100L
        );
        WreckageClaim claimNormal = reloadedNormal.getWreckageClaim("v_r9_normal_zero");
        check(arrivalNormal.intercepted() && claimNormal != null
                && claimNormal.sealedFuelMb == 0L
                && AscensionFlightService.buildRocketStackWithFuel("ad_astra:tier_1_rocket", claimNormal.sealedFuelFluidId, claimNormal.sealedFuelMb).isEmpty(),
            "P1-R9 late recovery writes WreckageClaim.sealedFuelMb=0L and never injects fuel into 0 mB rocket");

        // 14b. Cryo fuel 3000 -> 2000 mB (ad_astra:cryo_fuel): survives cold restart, blocks 3000 rebound, no double-charge
        AscensionLedgerData ledger2 = AscensionLedgerData.createForTest();
        StationRecord st2 = ledger2.getOrCreateStation(ctrlPos, UUID.randomUUID());
        ledger2.depositEnergy(ctrlPos, 40_000L);
        ledger2.depositMana(ctrlPos, 12_000L);
        ledger2.depositSource(ctrlPos, 1_000L);
        st2.insertedEyeId = "cmnh:eye_mars";
        st2.eyeOwnerUuid = ownerA;
        st2.selectedTarget = "ad_astra:mars";
        st2.phase = StationPhase.READY;
        ledger2.reserveEnergyForOpening(ctrlPos, 40_000L, 12_000L, 1_000L);
        VoyageRecord vCryo = new VoyageRecord(
            "v_r9_cryo_2000", st2.controllerUuid, origin, Direction.SOUTH, Stage.OUTER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargo7Diamonds, 3000L, "ad_astra:cryo_fuel", false, new CompoundTag()
        );
        ledger2.registerVoyage(vCryo);
        AscensionStationService.lockStationRecordForIgnition(ledger2, st2, "v_r9_cryo_2000", 2000L);
        ledger2.transitionVoyage("v_r9_cryo_2000", VoyageState.IGNITED);
        check(ledger2.recordPostIgnitionFuel("v_r9_cryo_2000", "ad_astra:cryo_fuel", 2000L),
            "P1-R9 recordPostIgnitionFuel records 2000 mB ad_astra:cryo_fuel");

        AscensionFlightService.handleBrokenControllerIgnitedRecovery(
            ledger2, st2, vCryo, bystanderB, false, null, 0L, null, false, false, 2020L
        );
        CompoundTag savedCryo = ledger2.save(new CompoundTag(), null);
        AscensionLedgerData reloadedCryo = AscensionLedgerData.load(savedCryo, null);
        VoyageRecord vCryoReloaded = reloadedCryo.getVoyage("v_r9_cryo_2000");
        check(vCryoReloaded != null && vCryoReloaded.postIgnitionFuelRecorded
                && vCryoReloaded.postIgnitionFuelMb == 2000L
                && "ad_astra:cryo_fuel".equals(vCryoReloaded.postIgnitionFuelFluidId),
            "P1-R9 2000 mB ad_astra:cryo_fuel survives NBT save->load cold restart");

        // Rebound 3000 -> clamped to exact 2000 (not 3000, not double-burned 1000)
        AscensionFlightService.RocketFuelInfo cryoRebound = AscensionFlightService.reconcilePostBurnFuel(
            vCryoReloaded, "ad_astra:cryo_fuel", 3000L
        );
        check(cryoRebound.amountMb() == 2000L && "ad_astra:cryo_fuel".equals(cryoRebound.fluidId()),
            "P1-R9 reconcilePostBurnFuel clamps 3000 mB rebound to exact 2000 mB ad_astra:cryo_fuel");

        // 14c. Legitimate subsequent fuel decrease (2000 -> 1200 mB) preserved intact
        AscensionFlightService.RocketFuelInfo cryoLower = AscensionFlightService.reconcilePostBurnFuel(
            vCryoReloaded, "ad_astra:cryo_fuel", 1200L
        );
        check(cryoLower.amountMb() == 1200L && "ad_astra:cryo_fuel".equals(cryoLower.fluidId()),
            "P1-R9 legitimate lower fuel 1200 mB preserved without alteration");

        // Late arrival with 3000 mB rebound stores exact 2000 mB ad_astra:cryo_fuel in WreckageClaim
        AscensionFlightService.LateRocketArrivalResult arrivalCryo = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloadedCryo, vCryo.rocketUuid, null, cargo7Diamonds, 3000L, "ad_astra:cryo_fuel", false, false, 2100L
        );
        WreckageClaim claimCryo = reloadedCryo.getWreckageClaim("v_r9_cryo_2000");
        check(arrivalCryo.intercepted() && claimCryo != null
                && claimCryo.sealedFuelMb == 2000L
                && "ad_astra:cryo_fuel".equals(claimCryo.sealedFuelFluidId),
            "P1-R9 late cryo recovery produces exact 2000 mB ad_astra:cryo_fuel (zero rebound, zero double-burn)");

        // 14d. patchSerializedFluidAttachmentTag on real NeoForge ad_astra:fluids ListTag & CompoundTag layouts
        ListTag nfFluidsList = new ListTag();
        CompoundTag tank0 = new CompoundTag();
        tank0.putString("id", "ad_astra:cryo_fuel");
        tank0.putInt("amount", 3000);
        nfFluidsList.add(tank0);

        Tag patched2000 = AscensionFlightService.patchSerializedFluidAttachmentTag(nfFluidsList, "ad_astra:cryo_fuel", 2000L);
        check(patched2000 instanceof ListTag pl && pl.size() == 1
                && pl.getCompound(0).getInt("amount") == 2000
                && "ad_astra:cryo_fuel".equals(pl.getCompound(0).getString("id")),
            "P1-R9 patchSerializedFluidAttachmentTag patches NeoForge ListTag 3000 -> 2000 preserving ad_astra:cryo_fuel");
        check(tank0.getInt("amount") == 3000,
            "P1-R9 patchSerializedFluidAttachmentTag does not mutate original input tag");

        Tag patchedZero = AscensionFlightService.patchSerializedFluidAttachmentTag(nfFluidsList, "", 0L);
        check(patchedZero instanceof ListTag pz && pz.size() == 1
                && pz.getCompound(0).isEmpty(),
            "P1-R9 patchSerializedFluidAttachmentTag clears NeoForge FluidStack entry to {} for 0 mB");

        CompoundTag botariumWrap = new CompoundTag();
        ListTag storedFluids = new ListTag();
        CompoundTag bTank = new CompoundTag();
        bTank.putString("Fluid", "ad_astra:cryo_fuel");
        bTank.putLong("Amount", 3000L);
        storedFluids.add(bTank);
        botariumWrap.put("StoredFluids", storedFluids);

        Tag patchedBot2000 = AscensionFlightService.patchSerializedFluidAttachmentTag(botariumWrap, "ad_astra:cryo_fuel", 2000L);
        check(patchedBot2000 instanceof CompoundTag bc
                && bc.getList("StoredFluids", Tag.TAG_COMPOUND).getCompound(0).getLong("Amount") == 2000L
                && "ad_astra:cryo_fuel".equals(bc.getList("StoredFluids", Tag.TAG_COMPOUND).getCompound(0).getString("Fluid")),
            "P1-R9 patchSerializedFluidAttachmentTag patches Botarium CompoundTag 3000 -> 2000");

        Tag patchedBotZero = AscensionFlightService.patchSerializedFluidAttachmentTag(botariumWrap, "", 0L);
        check(patchedBotZero instanceof CompoundTag bz
                && bz.getList("StoredFluids", Tag.TAG_COMPOUND).getCompound(0).getLong("Amount") == 0L,
            "P1-R9 patchSerializedFluidAttachmentTag zeroes Botarium CompoundTag Amount to 0L");

        // 14e. Claim idempotency & ownership isolation
        check(reloadedCryo.claimWreckageOnce(bystanderB, "v_r9_cryo_2000") == null,
            "P1-R9 bystanderB cannot claim ownerA cryo WreckageClaim");
        WreckageClaim claimedCryo = reloadedCryo.claimWreckageOnce(ownerA, "v_r9_cryo_2000");
        check(claimedCryo != null && claimedCryo.sealedFuelMb == 2000L
                && "ad_astra:cryo_fuel".equals(claimedCryo.sealedFuelFluidId),
            "P1-R9 ownerA first claim succeeds with exact 2000 mB ad_astra:cryo_fuel");
        check(reloadedCryo.claimWreckageOnce(ownerA, "v_r9_cryo_2000") == null,
            "P1-R9 ownerA second claim returns null (0 duplication)");
    }

    // -------------------------------------------------------------------------
    // Suite 15: 0.18.9 Round-10 Single P1 (Native Countdown Slot 0<->1 Refill / Drain / Swap)
    // -------------------------------------------------------------------------
    private static void runSuite15AuditRound10CountdownSlotTransferFuelConservationRegression() {
        System.out.println("[Suite 15] 0.18.9 Round-10 Single P1 (Countdown Slot 0<->1 Refill / Drain / Swap)...");

        UUID ownerA = UUID.randomUUID();
        UUID bystanderB = UUID.randomUUID();
        UUID teamA = UUID.randomUUID();
        BlockPos origin = new BlockPos(1020, 64, -820);
        BlockPos ctrlPos = new BlockPos(1020, 67, -802);

        CompoundTag cargoItems = new CompoundTag();
        ListTag list = new ListTag();
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "minecraft:diamond");
        stack.putInt("count", 5);
        list.add(stack);
        cargoItems.put("Items", list);

        // 15a. Full 3000 mB normal fuel + 4th bucket in slot 0: burn 3000->0, countdown 0->1 refill 0->1000
        AscensionLedgerData ledger1 = AscensionLedgerData.createForTest();
        StationRecord st1 = ledger1.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st1.insertedEyeId = "cmnh:eye_the_nether";
        st1.eyeOwnerUuid = ownerA;
        st1.selectedTarget = "minecraft:the_nether";
        st1.phase = StationPhase.READY;
        VoyageRecord vRefillNormal = new VoyageRecord(
            "v_r10_refill_normal", st1.controllerUuid, origin, Direction.SOUTH, Stage.INNER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargoItems, 3000L, "ad_astra:fuel", false, new CompoundTag()
        );
        ledger1.registerVoyage(vRefillNormal);
        AscensionStationService.lockStationRecordForIgnition(ledger1, st1, "v_r10_refill_normal", 1000L);
        ledger1.transitionVoyage("v_r10_refill_normal", VoyageState.IGNITED);
        check(ledger1.recordPostIgnitionFuel("v_r10_refill_normal", "", 0L),
            "P1-R10 normal fuel burn records 0 mB post-ignition");

        // Native countdown slot 0->1 refill 0 -> 1000 mB ad_astra:fuel
        check(AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger1, "v_r10_refill_normal", vRefillNormal.rocketUuid,
                true, "", 0L, "ad_astra:fuel", 1000L),
            "P1-R10 slot 0->1 normal refill 0->1000 updates trusted fuel");
        check(vRefillNormal.postIgnitionFuelRecorded
                && vRefillNormal.postIgnitionFuelMb == 1000L
                && "ad_astra:fuel".equals(vRefillNormal.postIgnitionFuelFluidId)
                && vRefillNormal.sealedFuelMb == 1000L,
            "P1-R10 VoyageRecord trusted & sealed fuel updated to 1000 mB ad_astra:fuel");

        // Normal throat seal / immediate recovery reconciliation retains full 1000 mB (never truncated to 0)
        AscensionFlightService.RocketFuelInfo normalSeal = AscensionFlightService.reconcilePostBurnFuel(
            vRefillNormal, "ad_astra:fuel", 1000L
        );
        check(normalSeal.amountMb() == 1000L && "ad_astra:fuel".equals(normalSeal.fluidId()),
            "P1-R10 throat seal / immediate recovery preserves 1000 mB normal refill");

        // Cold restart + late recovery preserves 1000 mB (and still clamps stale 3000 rebound to 1000)
        AscensionFlightService.handleBrokenControllerIgnitedRecovery(
            ledger1, st1, vRefillNormal, bystanderB, false, null, 0L, null, false, false, 1020L
        );
        AscensionLedgerData reloaded1 = AscensionLedgerData.load(ledger1.save(new CompoundTag(), null), null);
        AscensionFlightService.LateRocketArrivalResult arrival1 = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloaded1, vRefillNormal.rocketUuid, null, cargoItems, 1000L, "ad_astra:fuel", false, false, 1100L
        );
        WreckageClaim claim1 = reloaded1.getWreckageClaim("v_r10_refill_normal");
        check(arrival1.intercepted() && claim1 != null
                && claim1.sealedFuelMb == 1000L
                && "ad_astra:fuel".equals(claim1.sealedFuelFluidId),
            "P1-R10 cold-restart late recovery preserves exact 1000 mB ad_astra:fuel");

        // 15b. Full 3000 mB cryo fuel + 4th bucket in slot 0: burn 3000->2000, countdown 0->1 refill 2000->3000
        AscensionLedgerData ledger2 = AscensionLedgerData.createForTest();
        StationRecord st2 = ledger2.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st2.insertedEyeId = "cmnh:eye_mars";
        st2.eyeOwnerUuid = ownerA;
        st2.selectedTarget = "ad_astra:mars";
        st2.phase = StationPhase.READY;
        VoyageRecord vRefillCryo = new VoyageRecord(
            "v_r10_refill_cryo", st2.controllerUuid, origin, Direction.SOUTH, Stage.OUTER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargoItems, 3000L, "ad_astra:cryo_fuel", false, new CompoundTag()
        );
        ledger2.registerVoyage(vRefillCryo);
        AscensionStationService.lockStationRecordForIgnition(ledger2, st2, "v_r10_refill_cryo", 2000L);
        ledger2.transitionVoyage("v_r10_refill_cryo", VoyageState.IGNITED);
        check(ledger2.recordPostIgnitionFuel("v_r10_refill_cryo", "ad_astra:cryo_fuel", 2000L),
            "P1-R10 cryo fuel burn records 2000 mB post-ignition");

        check(AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger2, "v_r10_refill_cryo", vRefillCryo.rocketUuid,
                true, "ad_astra:cryo_fuel", 2000L, "ad_astra:cryo_fuel", 3000L),
            "P1-R10 slot 0->1 cryo refill 2000->3000 updates trusted fuel");
        AscensionFlightService.RocketFuelInfo cryoSeal = AscensionFlightService.reconcilePostBurnFuel(
            vRefillCryo, "ad_astra:cryo_fuel", 3000L
        );
        check(cryoSeal.amountMb() == 3000L && "ad_astra:cryo_fuel".equals(cryoSeal.fluidId()),
            "P1-R10 throat seal / immediate recovery preserves 3000 mB cryo refill (never truncated to 2000)");

        AscensionFlightService.handleBrokenControllerIgnitedRecovery(
            ledger2, st2, vRefillCryo, bystanderB, false, null, 0L, null, false, false, 2020L
        );
        AscensionLedgerData reloaded2 = AscensionLedgerData.load(ledger2.save(new CompoundTag(), null), null);
        AscensionFlightService.LateRocketArrivalResult arrival2 = AscensionFlightService.reconcilePendingSourceRocketArrival(
            reloaded2, vRefillCryo.rocketUuid, null, cargoItems, 3000L, "ad_astra:cryo_fuel", false, false, 2100L
        );
        WreckageClaim claim2 = reloaded2.getWreckageClaim("v_r10_refill_cryo");
        check(arrival2.intercepted() && claim2 != null
                && claim2.sealedFuelMb == 3000L
                && "ad_astra:cryo_fuel".equals(claim2.sealedFuelFluidId),
            "P1-R10 cold-restart late recovery preserves exact 3000 mB ad_astra:cryo_fuel");

        // 15c. Empty bucket drain 2000 -> 1000 mB cryo: across cold restart blocks rebound to 2000/3000
        AscensionLedgerData ledger3 = AscensionLedgerData.createForTest();
        StationRecord st3 = ledger3.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st3.insertedEyeId = "cmnh:eye_mars";
        st3.eyeOwnerUuid = ownerA;
        st3.selectedTarget = "ad_astra:mars";
        st3.phase = StationPhase.READY;
        VoyageRecord vDrain = new VoyageRecord(
            "v_r10_drain_cryo", st3.controllerUuid, origin, Direction.SOUTH, Stage.OUTER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 2,
            "cmnh:eye_mars", "ad_astra:mars", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargoItems, 3000L, "ad_astra:cryo_fuel", false, new CompoundTag()
        );
        ledger3.registerVoyage(vDrain);
        AscensionStationService.lockStationRecordForIgnition(ledger3, st3, "v_r10_drain_cryo", 3000L);
        ledger3.transitionVoyage("v_r10_drain_cryo", VoyageState.IGNITED);
        ledger3.recordPostIgnitionFuel("v_r10_drain_cryo", "ad_astra:cryo_fuel", 2000L);
        check(AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger3, "v_r10_drain_cryo", vDrain.rocketUuid,
                true, "ad_astra:cryo_fuel", 2000L, "ad_astra:cryo_fuel", 1000L),
            "P1-R10 empty bucket drain 2000->1000 updates trusted fuel to 1000 mB");

        AscensionLedgerData reloaded3 = AscensionLedgerData.load(ledger3.save(new CompoundTag(), null), null);
        VoyageRecord vDrainReloaded = reloaded3.getVoyage("v_r10_drain_cryo");
        AscensionFlightService.RocketFuelInfo drainRebound = AscensionFlightService.reconcilePostBurnFuel(
            vDrainReloaded, "ad_astra:cryo_fuel", 2000L
        );
        check(drainRebound.amountMb() == 1000L && "ad_astra:cryo_fuel".equals(drainRebound.fluidId()),
            "P1-R10 after bucket drain 2000->1000, cold-restart rebound to 2000/3000 clamped to 1000 mB");

        // 15d. Zero then fuel-type swap: normal 3000 -> 0 -> slot 0 cryo bucket -> 1000 mB ad_astra:cryo_fuel
        AscensionLedgerData ledger4 = AscensionLedgerData.createForTest();
        StationRecord st4 = ledger4.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st4.insertedEyeId = "cmnh:eye_the_nether";
        st4.eyeOwnerUuid = ownerA;
        st4.selectedTarget = "minecraft:the_nether";
        st4.phase = StationPhase.READY;
        VoyageRecord vSwap = new VoyageRecord(
            "v_r10_swap_cryo", st4.controllerUuid, origin, Direction.SOUTH, Stage.INNER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargoItems, 3000L, "ad_astra:fuel", false, new CompoundTag()
        );
        ledger4.registerVoyage(vSwap);
        AscensionStationService.lockStationRecordForIgnition(ledger4, st4, "v_r10_swap_cryo", 4000L);
        ledger4.transitionVoyage("v_r10_swap_cryo", VoyageState.IGNITED);
        ledger4.recordPostIgnitionFuel("v_r10_swap_cryo", "", 0L);
        check(AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger4, "v_r10_swap_cryo", vSwap.rocketUuid,
                true, "", 0L, "ad_astra:cryo_fuel", 1000L),
            "P1-R10 post-zero swap to cryo fuel 0->1000 ad_astra:cryo_fuel updates trusted fuel");

        AscensionLedgerData reloaded4 = AscensionLedgerData.load(ledger4.save(new CompoundTag(), null), null);
        VoyageRecord vSwapReloaded = reloaded4.getVoyage("v_r10_swap_cryo");
        AscensionFlightService.RocketFuelInfo swapCheck = AscensionFlightService.reconcilePostBurnFuel(
            vSwapReloaded, "ad_astra:cryo_fuel", 1000L
        );
        check(vSwapReloaded != null && vSwapReloaded.postIgnitionFuelMb == 1000L
                && "ad_astra:cryo_fuel".equals(vSwapReloaded.postIgnitionFuelFluidId)
                && swapCheck.amountMb() == 1000L && "ad_astra:cryo_fuel".equals(swapCheck.fluidId()),
            "P1-R10 post-zero swap to 1000 mB ad_astra:cryo_fuel survives cold restart cleanly");

        // 15e. Negative control: slotsChanged == false rejects stale 3000 mB rebound (trusted cap stays 0 / 2000)
        AscensionLedgerData ledger5 = AscensionLedgerData.createForTest();
        StationRecord st5 = ledger5.getOrCreateStation(ctrlPos, UUID.randomUUID());
        st5.insertedEyeId = "cmnh:eye_the_nether";
        st5.eyeOwnerUuid = ownerA;
        st5.selectedTarget = "minecraft:the_nether";
        st5.phase = StationPhase.READY;
        VoyageRecord vNoTransfer = new VoyageRecord(
            "v_r10_no_slot_change", st5.controllerUuid, origin, Direction.SOUTH, Stage.INNER,
            origin.offset(0, 3, 0), UUID.randomUUID(), ownerA, teamA, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false,
            AscensionConstants.OVERWORLD_DIMENSION, null,
            0L, 0L, 0L, 9000L, cargoItems, 3000L, "ad_astra:fuel", false, new CompoundTag()
        );
        ledger5.registerVoyage(vNoTransfer);
        ledger5.recordPostIgnitionFuel("v_r10_no_slot_change", "", 0L);
        check(!AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger5, "v_r10_no_slot_change", vNoTransfer.rocketUuid,
                false, "", 0L, "ad_astra:fuel", 3000L),
            "P1-R10 slotsChanged=false strictly rejects raising trusted fuel from 0 to 3000");
        AscensionFlightService.RocketFuelInfo blocked0 = AscensionFlightService.reconcilePostBurnFuel(
            vNoTransfer, "ad_astra:fuel", 3000L
        );
        check(blocked0.amountMb() == 0L && blocked0.fluidId().isEmpty(),
            "P1-R10 without slot transfer, stale 3000 mB rebound still clamped to 0 mB");

        ledger5.recordPostIgnitionFuel("v_r10_no_slot_change", "ad_astra:cryo_fuel", 2000L);
        check(!AscensionFlightService.applyNativeSlotFluidTransfer(
                ledger5, "v_r10_no_slot_change", vNoTransfer.rocketUuid,
                false, "ad_astra:cryo_fuel", 2000L, "ad_astra:cryo_fuel", 3000L),
            "P1-R10 slotsChanged=false strictly rejects raising trusted fuel from 2000 to 3000");
        AscensionFlightService.RocketFuelInfo blocked2000 = AscensionFlightService.reconcilePostBurnFuel(
            vNoTransfer, "ad_astra:cryo_fuel", 3000L
        );
        check(blocked2000.amountMb() == 2000L && "ad_astra:cryo_fuel".equals(blocked2000.fluidId()),
            "P1-R10 without slot transfer, stale 3000 mB rebound still clamped to 2000 mB");

        // 15f. Single-claim idempotency & ownership isolation for refilled WreckageClaim
        check(reloaded2.claimWreckageOnce(bystanderB, "v_r10_refill_cryo") == null,
            "P1-R10 bystanderB cannot claim ownerA refilled cryo WreckageClaim");
        WreckageClaim claimedOnce = reloaded2.claimWreckageOnce(ownerA, "v_r10_refill_cryo");
        check(claimedOnce != null && claimedOnce.sealedFuelMb == 3000L
                && "ad_astra:cryo_fuel".equals(claimedOnce.sealedFuelFluidId),
            "P1-R10 ownerA single claim yields exact 3000 mB ad_astra:cryo_fuel");
        check(reloaded2.claimWreckageOnce(ownerA, "v_r10_refill_cryo") == null,
            "P1-R10 ownerA second claim returns null (0 duplication)");
    }

    // -------------------------------------------------------------------------
    // Suite 16: 0.18.10 QA P0 Dual Preview Bridge + Round-10 P2-1 / P2-2
    // -------------------------------------------------------------------------
    private static void runSuite16AuditQaDualPreviewAndRound10P2Regression() {
        System.out.println("[Suite 16] 0.18.10 QA P0 Dual Preview Bridge + Round-10 P2-1/P2-2...");

        // 16a. QA P0: Mbd2ShapeInfoBridge.dualPreviewFactory returns strictly typed MultiblockShapeInfo[]
        java.util.function.Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> bothNullFactory =
            Mbd2ShapeInfoBridge.dualPreviewFactory(() -> null, 1, () -> null, 1);
        MultiblockShapeInfo[] emptyArr = bothNullFactory.apply(null);
        check(emptyArr != null
                && emptyArr.getClass() == MultiblockShapeInfo[].class
                && emptyArr.length == 0,
            "QA-P0 dualPreviewFactory(null, null) returns empty strongly-typed MultiblockShapeInfo[]");

        BlockPattern miniPattern1 = FactoryBlockPattern.start()
            .aisle("C")
            .where('C', Predicates.controller(Mbd2ShapeInfoBridge.strictBlock("minecraft:stone")))
            .build();
        BlockPattern miniPattern2 = FactoryBlockPattern.start()
            .aisle("CS")
            .where('C', Predicates.controller(Mbd2ShapeInfoBridge.strictBlock("minecraft:stone")))
            .where('S', Mbd2ShapeInfoBridge.strictBlock("minecraft:cobblestone"))
            .build();

        java.util.function.Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> dualOkFactory =
            Mbd2ShapeInfoBridge.dualPreviewFactory(() -> miniPattern1, 1, () -> miniPattern2, 1);
        MultiblockShapeInfo[] dualArr = dualOkFactory.apply(null);
        check(dualArr != null
                && dualArr.getClass() == MultiblockShapeInfo[].class
                && dualArr.length == 2
                && dualArr[0] != null && dualArr[1] != null,
            "QA-P0 dualPreviewFactory returns 2-element strongly-typed MultiblockShapeInfo[]");
        check(dualOkFactory.apply(null) == dualArr,
            "QA-P0 dualPreviewFactory caches non-empty strongly-typed MultiblockShapeInfo[] result");

        java.util.function.Function<MultiblockMachineDefinition, MultiblockShapeInfo[]> fallbackFactory =
            Mbd2ShapeInfoBridge.dualPreviewFactory(
                () -> miniPattern1, 1,
                () -> { throw new RuntimeException("simulated outer preview failure"); }, 1
            );
        MultiblockShapeInfo[] fallbackArr = fallbackFactory.apply(null);
        check(fallbackArr != null
                && fallbackArr.getClass() == MultiblockShapeInfo[].class
                && fallbackArr.length == 1
                && fallbackArr[0] != null,
            "QA-P0 dualPreviewFactory gracefully falls back to 1-element MultiblockShapeInfo[] when one stage throws");

        // 16b. P2-1: O(1) unsettledVoyageByRocketUuid index short-circuit with 1,000+ settled historical voyages
        AscensionLedgerData bigLedger = AscensionLedgerData.createForTest();
        BlockPos origin = new BlockPos(1100, 64, -900);
        BlockPos ctrlPos = new BlockPos(1100, 67, -882);
        StationRecord st = bigLedger.getOrCreateStation(ctrlPos, UUID.randomUUID());
        UUID rider = UUID.randomUUID();
        for (int i = 0; i < 1050; i++) {
            String vid = "v_hist_" + i;
            VoyageRecord hist = makeVoyage(vid, st.controllerUuid, origin, rider, null, 1,
                "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
            bigLedger.registerVoyage(hist);
            bigLedger.transitionVoyage(vid, VoyageState.IGNITED);
            bigLedger.transitionVoyage(vid, VoyageState.TRANSFERRING);
            bigLedger.transitionVoyage(vid, VoyageState.LANDED);
            bigLedger.markCargoHandedOverOnce(vid);
            bigLedger.transitionVoyage(vid, VoyageState.SETTLED);
        }
        VoyageRecord liveUnsettled = makeVoyage("v_live_o1", st.controllerUuid, origin, rider, null, 1,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        bigLedger.registerVoyage(liveUnsettled);
        bigLedger.transitionVoyage("v_live_o1", VoyageState.IGNITED);

        AscensionLedgerData bigReloaded = AscensionLedgerData.load(bigLedger.save(new CompoundTag(), null), null);
        UUID untrackedRocket = UUID.randomUUID();
        check(bigReloaded.findLatestUnsettledVoyageByRocket(untrackedRocket) == null,
            "P2-1 untracked rocket short-circuits to null in O(1) amidst 1050 settled historical voyages");
        VoyageRecord foundLive = bigReloaded.findLatestUnsettledVoyageByRocket(liveUnsettled.rocketUuid);
        check(foundLive != null && "v_live_o1".equals(foundLive.voyageId),
            "P2-1 O(1) index resolves active unsettled voyage immediately after NBT save->load");
        bigReloaded.markCargoHandedOverOnce("v_live_o1");
        bigReloaded.transitionVoyage("v_live_o1", VoyageState.ABORTED);
        check(bigReloaded.findLatestUnsettledVoyageByRocket(liveUnsettled.rocketUuid) == null,
            "P2-1 settled/handed-over voyage is evicted from O(1) rocket index cleanly");

        // 16c. P2-2: Unbound Y>=500 airburst clears POST_IGNITION_FUEL_BY_ROCKET & LAST_NATIVE_BURN_TICK_BY_ROCKET
        UUID unboundRocket = UUID.randomUUID();
        AscensionFlightService.seedFuelTrackingCachesForTest(unboundRocket, "ad_astra:fuel", 0L, 4200L);
        check(AscensionFlightService.hasFuelTrackingCacheForTest(unboundRocket),
            "P2-2 fuel tracking caches populated after unbound native consumeFuel(false)");
        AscensionFlightService.cleanupUnboundAirburstCachesForTest(unboundRocket);
        check(!AscensionFlightService.hasFuelTrackingCacheForTest(unboundRocket),
            "P2-2 unbound Y>=500 airburst cleanup clears both POST_IGNITION_FUEL_BY_ROCKET and LAST_NATIVE_BURN_TICK_BY_ROCKET");
    }

    // -------------------------------------------------------------------------
    // Suite 17: 0.18.11 Live P0 mbd_gadgets Passthrough & 4-Facing Creative Outer Build
    // -------------------------------------------------------------------------
    private static void runSuite17MbdGadgetPassthroughAndCreativeOuterBuildRegression() {
        System.out.println("[Suite 17] 0.18.11 Live P0 mbd_gadgets Passthrough & 4-Facing Creative Outer Build...");

        // 17a. Exhaustive truth table for evaluateMbdGadgetRightClick
        for (boolean creative : new boolean[]{false, true}) {
            for (boolean sneaking : new boolean[]{false, true}) {
                for (boolean formed : new boolean[]{false, true}) {
                    check(AscensionStationService.evaluateMbdGadgetRightClick(false, creative, sneaking, formed)
                            == AscensionStationService.GadgetInteractionDecision.HANDLE_STATION_NORMAL,
                        "P0-17 non-gadget always routes to HANDLE_STATION_NORMAL (" + creative + "," + sneaking + "," + formed + ")");
                }
            }
        }
        for (boolean sneaking : new boolean[]{false, true}) {
            for (boolean formed : new boolean[]{false, true}) {
                check(AscensionStationService.evaluateMbdGadgetRightClick(true, false, sneaking, formed)
                        == AscensionStationService.GadgetInteractionDecision.PASS_THROUGH_TO_MBD2,
                    "P0-17 survival + mbd_gadgets always passes through to MBD2 (" + sneaking + "," + formed + ")");
            }
        }
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, false, false)
                == AscensionStationService.GadgetInteractionDecision.PASS_THROUGH_TO_MBD2,
            "P0-17 creative + mbd_gadgets + not sneaking + inner unformed passes through to MBD2 inner build");
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, true, false)
                == AscensionStationService.GadgetInteractionDecision.BUILD_CREATIVE_OUTER,
            "P0-17 creative + mbd_gadgets + sneaking + inner unformed triggers BUILD_CREATIVE_OUTER");
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, true, true)
                == AscensionStationService.GadgetInteractionDecision.BUILD_CREATIVE_OUTER,
            "P0-17 creative + mbd_gadgets + sneaking + inner formed triggers BUILD_CREATIVE_OUTER");
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, false, true)
                == AscensionStationService.GadgetInteractionDecision.BUILD_CREATIVE_OUTER,
            "P0-17 creative + mbd_gadgets + not sneaking + inner formed triggers BUILD_CREATIVE_OUTER");

        // 17b. 4-facing planCreativeOuterBuild -> MapWorld -> AscensionGeometry.checkStructure == Stage.OUTER
        BlueprintData bp = AscensionGeometry.getBlueprint();
        Direction[] facings = new Direction[]{Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
        for (Direction facing : facings) {
            BlockPos ctrlPos = new BlockPos(200, 70, -150);
            BlockPos origin = AscensionGeometry.originFromController(ctrlPos, facing);
            BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, facing);

            List<AscensionStationService.CreativePlacementOp> ops =
                AscensionStationService.planCreativeOuterBuild(ctrlPos, facing);
            check(!ops.isEmpty(), "P0-17 facing=" + facing + " planCreativeOuterBuild produces operations");

            int padCenterCount = 0;
            int padTotalCount = 0;
            boolean touchesCtrl = false;
            AscensionStationService.CreativePlacementOp sampleSolidOp = null;
            AscensionStationService.CreativePlacementOp sampleAirOp = null;
            for (AscensionStationService.CreativePlacementOp op : ops) {
                if (op.pos().equals(ctrlPos)) touchesCtrl = true;
                if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                    padTotalCount++;
                    if (op.launchPadCenter()) padCenterCount++;
                } else if (op.airClear() && sampleAirOp == null) {
                    sampleAirOp = op;
                } else if (!op.airClear() && sampleSolidOp == null) {
                    sampleSolidOp = op;
                }
            }
            check(!touchesCtrl && padCenterCount == 1 && padTotalCount == 9,
                "P0-17 facing=" + facing + " skips ctrlPos and plans 1 pad center + 9 total launch_pad tiles");

            // Bedrock protection verification against both solid and airClear operations
            check(sampleSolidOp != null
                    && AscensionStationService.shouldPreserveExistingOnCreativeBuild("minecraft:bedrock", sampleSolidOp)
                    && sampleAirOp != null
                    && AscensionStationService.shouldPreserveExistingOnCreativeBuild("minecraft:bedrock", sampleAirOp),
                "P0-17 facing=" + facing + " protects minecraft:bedrock from both solid placement and air clear");

            MapWorld world = new MapWorld();
            world.blocks.put(ctrlPos, AscensionConstants.STATION_CONTROLLER_ID);

            // Pre-place 1 legal upgraded energy hatch at port #5 (must be preserved)
            LocalVoxel port5 = bp.outer().portVoxels().get(5);
            BlockPos prePlacedHatchPos = AscensionGeometry.localToWorld(origin, port5.lx(), port5.ly(), port5.lz(), facing).immutable();
            world.blocks.put(prePlacedHatchPos, "cmnh:ev_energy_input_hatch");

            // Pre-place 1 bedrock block below the station & obstructing dirt in shaft clearance
            BlockPos bedrockGuardPos = origin.below();
            world.blocks.put(bedrockGuardPos, "minecraft:bedrock");
            BlockPos shaftDirtPos = AscensionGeometry.localToWorld(origin, 0, 10, 0, facing).immutable();
            world.blocks.put(shaftDirtPos, "minecraft:dirt");

            for (AscensionStationService.CreativePlacementOp op : ops) {
                String existing = world.blocks.getOrDefault(op.pos(), "minecraft:air");
                if (AscensionStationService.shouldPreserveExistingOnCreativeBuild(existing, op)) {
                    continue;
                }
                if (op.airClear()) {
                    world.blocks.put(op.pos(), "minecraft:air");
                } else if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                    world.blocks.put(op.pos(), AscensionConstants.LAUNCH_PAD_ID);
                    int xOff = padCenter.getZ() - op.pos().getZ();
                    int yOff = op.pos().getX() - padCenter.getX();
                    world.padParts.put(op.pos(), new int[]{xOff, yOff});
                } else {
                    world.blocks.put(op.pos(), op.blockId());
                }
            }

            StructureCheckResult res = AscensionGeometry.checkStructure(
                ctrlPos, facing, -64, 320, world.blockProbe(), world.padProbe()
            );
            check(res.stage() == Stage.OUTER
                    && res.missingPos() == null
                    && res.launchpadAllPositions().size() == 9
                    && res.hasEnergyHatch() && res.hasManaHatch() && res.hasSourceHatch(),
                "P0-17 facing=" + facing + " forms Stage.OUTER cleanly with 0 missing blocks and 9 launch_pad blocks (err=" + res.failureReason() + ")");
            check("cmnh:ev_energy_input_hatch".equals(world.blocks.get(prePlacedHatchPos)),
                "P0-17 facing=" + facing + " preserves pre-placed cmnh:ev_energy_input_hatch");
            check("minecraft:bedrock".equals(world.blocks.get(bedrockGuardPos))
                    && "minecraft:air".equals(world.blocks.get(shaftDirtPos)),
                "P0-17 facing=" + facing + " preserves bedrock and clears obstructing shaft dirt");
        }
    }

    // -------------------------------------------------------------------------
    // Suite 18: 0.18.12 Live Reverify 4 Blockers Closure (2xP0 + 2xP1)
    // -------------------------------------------------------------------------
    private static void runSuite18LiveReverifyFourBlockersClosureRegression() {
        System.out.println("[Suite 18] 0.18.12 Live Reverify 4 Blockers Closure (2xP0 + 2xP1)...");

        // 18a. P1-1: Mode & hand matrix (RECIPE_DEBUGGER never builds; offhand gadget yields main hand)
        for (boolean creative : new boolean[]{false, true}) {
            for (boolean sneaking : new boolean[]{false, true}) {
                for (boolean innerReady : new boolean[]{false, true}) {
                    check(AscensionStationService.evaluateMbdGadgetRightClick(true, false, creative, sneaking, innerReady)
                            == AscensionStationService.GadgetInteractionDecision.PASS_THROUGH_TO_MBD2,
                        "P1-1 default RECIPE_DEBUGGER always passes through even when creative/sneaking (" + creative + "," + sneaking + "," + innerReady + ")");
                }
            }
        }
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, false, true, true)
                == AscensionStationService.GadgetInteractionDecision.PASS_THROUGH_TO_MBD2,
            "P1-1 survival MULTIBLOCK_BUILDER always passes through to MBD2");
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, true, false, false)
                == AscensionStationService.GadgetInteractionDecision.PASS_THROUGH_TO_MBD2,
            "P1-1 creative MULTIBLOCK_BUILDER 1st click (no inner shell) passes through to MBD2");
        check(AscensionStationService.evaluateMbdGadgetRightClick(true, true, true, false, true)
                == AscensionStationService.GadgetInteractionDecision.BUILD_CREATIVE_OUTER,
            "P1-1 creative MULTIBLOCK_BUILDER 2nd click (inner shell built) upgrades to BUILD_CREATIVE_OUTER");
        check(AscensionStationService.shouldYieldMainHandToOffhandGadget(
                net.minecraft.world.InteractionHand.MAIN_HAND, false, true, false),
            "P1-1 main-hand stick + offhand mbd_gadgets yields MAIN_HAND so OFF_HAND receives event");
        check(!AscensionStationService.shouldYieldMainHandToOffhandGadget(
                net.minecraft.world.InteractionHand.MAIN_HAND, false, true, true),
            "P1-1 main-hand Dimensional Eye + offhand mbd_gadgets does NOT yield MAIN_HAND");
        check(!AscensionStationService.shouldYieldMainHandToOffhandGadget(
                net.minecraft.world.InteractionHand.OFF_HAND, true, true, false),
            "P1-1 OFF_HAND carrying mbd_gadgets does NOT yield");

        // 18b. P0-1: 1st-click inner shell (0 hatches) -> auto-fill 3 missing hatches -> Stage.INNER -> 2nd click Stage.OUTER
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos ctrlPos = new BlockPos(320, 70, -240);
        Direction facing = Direction.SOUTH;
        BlockPos origin = AscensionGeometry.originFromController(ctrlPos, facing);
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, facing);

        // Simulate native MBD2 first-click inner build (all P = polished_deepslate, 0 hatches)
        MapWorld innerWorld = buildStageWorld(bp, bp.inner(), origin, facing, "minecraft:cut_copper", List.of());
        check(AscensionGeometry.checkStructure(ctrlPos, facing, -64, 320, innerWorld.blockProbe(), innerWorld.padProbe()).stage()
                == Stage.NONE,
            "P0-1 raw MBD2 inner shell with 0 hatches initially reports Stage.NONE");
        check(AscensionStationService.isInnerShellBuilt(
                ctrlPos, facing, -64, 320, innerWorld.blockProbe(), innerWorld.padProbe()),
            "P0-1 isInnerShellBuilt detects 0-hatch inner shell + 9 launchpad blocks as ready");

        // Pre-install 1 upgraded energy hatch to verify auto-fill preserves it and only fills mana + source
        LocalVoxel innerPort4 = bp.inner().portVoxels().get(4);
        BlockPos customHatchPos = AscensionGeometry.localToWorld(origin, innerPort4.lx(), innerPort4.ly(), innerPort4.lz(), facing).immutable();
        innerWorld.blocks.put(customHatchPos, "cmnh:hv_energy_input_hatch");

        List<AscensionStationService.CreativePlacementOp> fillOps =
            AscensionStationService.planMissingDefaultHatchesForInner(ctrlPos, facing, innerWorld.blockProbe(), p -> true);
        check(fillOps.size() == 2,
            "P0-1 planMissingDefaultHatchesForInner adds only the 2 missing hatches when energy hatch already exists");
        for (AscensionStationService.CreativePlacementOp op : fillOps) {
            check(!op.pos().equals(customHatchPos), "P0-1 auto-fill never overwrites existing legal hatch");
            innerWorld.blocks.put(op.pos(), op.blockId());
        }
        StructureCheckResult afterFill = AscensionGeometry.checkStructure(
            ctrlPos, facing, -64, 320, innerWorld.blockProbe(), innerWorld.padProbe()
        );
        check(afterFill.stage() == Stage.INNER
                && afterFill.discoveredHatches().size() == 3
                && afterFill.launchpadAllPositions().size() == 9
                && "cmnh:hv_energy_input_hatch".equals(innerWorld.blocks.get(customHatchPos)),
            "P0-1 after first-click auto-fill reaches Stage.INNER + 3 hatches + 9 launchpads preserving custom hatch");

        // Second click upgrades INNER -> OUTER
        List<AscensionStationService.CreativePlacementOp> outerOps =
            AscensionStationService.planCreativeOuterBuild(ctrlPos, facing);
        for (AscensionStationService.CreativePlacementOp op : outerOps) {
            String cur = innerWorld.blocks.getOrDefault(op.pos(), "minecraft:air");
            if (AscensionStationService.shouldPreserveExistingOnCreativeBuild(cur, op)) continue;
            if (op.airClear()) {
                innerWorld.blocks.put(op.pos(), "minecraft:air");
            } else if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                innerWorld.blocks.put(op.pos(), AscensionConstants.LAUNCH_PAD_ID);
                innerWorld.padParts.put(op.pos(), new int[]{ padCenter.getZ() - op.pos().getZ(), op.pos().getX() - padCenter.getX() });
            } else {
                innerWorld.blocks.put(op.pos(), op.blockId());
            }
        }
        StructureCheckResult afterUpgrade = AscensionGeometry.checkStructure(
            ctrlPos, facing, -64, 320, innerWorld.blockProbe(), innerWorld.padProbe()
        );
        check(afterUpgrade.stage() == Stage.OUTER
                && afterUpgrade.hasEnergyHatch() && afterUpgrade.hasManaHatch() && afterUpgrade.hasSourceHatch()
                && afterUpgrade.launchpadAllPositions().size() == 9,
            "P0-1 2nd click upgrades cleanly from Stage.INNER to Stage.OUTER + 3 hatches + 9 launchpads");

        // 18c. P0-2: Atomic preflight blocks all 4 obstacle classes with 0 writes
        // Case 1: padCenter.east() has minecraft:bedrock -> MUST block before padBlock.setPlacedBy can overwrite it
        BlockPos padEast = padCenter.east().immutable();
        AscensionStationService.CreativeBuildPreflightResult resPadBedrock =
            AscensionStationService.validateCreativeOuterPreflight(ctrlPos, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return p.equals(padEast) ? "minecraft:bedrock" : "minecraft:air"; }
            });
        check(!resPadBedrock.allowed()
                && "INDESTRUCTIBLE_BLOCK".equals(resPadBedrock.reasonCode())
                && padEast.equals(resPadBedrock.blockedPos()),
            "P0-2 preflight blocks when padCenter.east() is minecraft:bedrock (0 blocks written)");

        // Case 2: outer required solid voxel has minecraft:bedrock -> MUST block (no half-built INNER or false green message)
        LocalVoxel sampleOuterSolid = null;
        for (LocalVoxel v : bp.outer().solidVoxels()) {
            if (v.symbol() != 'C' && v.symbol() != 'L' && v.symbol() != 'P') {
                sampleOuterSolid = v;
                break;
            }
        }
        BlockPos outerBedrockPos = AscensionGeometry.localToWorld(origin, sampleOuterSolid.lx(), sampleOuterSolid.ly(), sampleOuterSolid.lz(), facing).immutable();
        AscensionStationService.CreativeBuildPreflightResult resOuterBedrock =
            AscensionStationService.validateCreativeOuterPreflight(ctrlPos, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return p.equals(outerBedrockPos) ? "minecraft:bedrock" : "minecraft:air"; }
            });
        check(!resOuterBedrock.allowed()
                && "INDESTRUCTIBLE_BLOCK".equals(resOuterBedrock.reasonCode())
                && outerBedrockPos.equals(resOuterBedrock.blockedPos()),
            "P0-2 preflight blocks when outer required solid voxel is minecraft:bedrock");

        // Case 3: Controller at Y=315 (exceeds world height ceiling Y=320) -> MUST block with OUT_OF_BOUNDS
        BlockPos highCtrl = new BlockPos(320, 315, -240);
        AscensionStationService.CreativeBuildPreflightResult resOutOfBounds =
            AscensionStationService.validateCreativeOuterPreflight(highCtrl, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
            });
        check(!resOutOfBounds.allowed() && "OUT_OF_BOUNDS".equals(resOutOfBounds.reasonCode()),
            "P0-2 preflight blocks controller at Y=315 with OUT_OF_BOUNDS (0 writes)");

        // Case 4: Exclusivity conflict & no-permission -> MUST block
        AscensionStationService.CreativeBuildPreflightResult resConflict =
            AscensionStationService.validateCreativeOuterPreflight(ctrlPos, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
                @Override public boolean isClaimedByOtherStation(BlockPos p) { return p.equals(padCenter); }
            });
        check(!resConflict.allowed() && "EXCLUSIVITY_CONFLICT".equals(resConflict.reasonCode()),
            "P0-2 preflight blocks when launchpad is claimed by another station");

        AscensionStationService.CreativeBuildPreflightResult resNoPerm =
            AscensionStationService.validateCreativeOuterPreflight(ctrlPos, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
                @Override public boolean canInteract(BlockPos p) { return !p.equals(padCenter); }
            });
        check(!resNoPerm.allowed() && "NO_PERMISSION".equals(resNoPerm.reasonCode()),
            "P0-2 preflight blocks when target chunk/pos denies interaction");

        // Case 5: Clean open world passes preflight
        AscensionStationService.CreativeBuildPreflightResult resClean =
            AscensionStationService.validateCreativeOuterPreflight(ctrlPos, facing, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
            });
        check(resClean.allowed(), "P0-2 preflight succeeds cleanly on unobstructed in-bounds site");

        // 18d. P1-2: Mbd2ShapeInfoBridge multi-recipeType settings, additionalRecipeLogics & icon/catalyst helpers
        var stationRtId = net.minecraft.resources.ResourceLocation.parse("cmnh:dimensional_ascension_station");
        var eyeRtId = net.minecraft.resources.ResourceLocation.parse("cmnh:dimensional_ascension_eye");
        var logicSettings = Mbd2ShapeInfoBridge.createDisabledRecipeLogicSettings(stationRtId, eyeRtId);
        check(logicSettings != null
                && Mbd2ShapeInfoBridge.isRecipeLogicDisabled(logicSettings)
                && stationRtId.equals(logicSettings.recipeType())
                && logicSettings.additionalRecipeLogics().size() == 1
                && eyeRtId.equals(logicSettings.additionalRecipeLogics().get(0).recipeType())
                && Mbd2ShapeInfoBridge.isRecipeLogicDisabled(logicSettings.additionalRecipeLogics().get(0)),
            "P1-2 Mbd2ShapeInfoBridge.createDisabledRecipeLogicSettings keeps logic disabled and registers eyeRt in native additionalRecipeLogics");
        check(!Mbd2ShapeInfoBridge.configureRecipeTypeIcon(null, "cmnh:eye_the_nether")
                && !Mbd2ShapeInfoBridge.isMachineRunningRecipeType(null, null, null),
            "P1-2 Mbd2ShapeInfoBridge icon & catalyst helpers safely handle null inputs");
        try {
            Class<?> defMixinCls = Class.forName("com.cmnh.curvymagic.mixin.Mbd2MachineDefinitionMixin");
            check(defMixinCls != null, "P1-2 Mbd2MachineDefinitionMixin is compiled and present");
        } catch (Throwable t) {
            check(false, "P1-2 Mbd2MachineDefinitionMixin missing: " + t);
        }
    }

    // -------------------------------------------------------------------------
    // Suite 19: 0.18.13 Final 4 Fixes (Rhino Disambig, Cross-Station, Y=292, Hatch Alloc, CN Msg)
    // -------------------------------------------------------------------------
    private static void runSuite19Audit01812FinalFourFixesAndMixinScopeRegression() {
        System.out.println("[Suite 19] 0.18.13 Final 4 Fixes (Rhino Disambig, Cross-Station, Y=292, Hatch Alloc, CN Msg)...");

        // 19a. P0-1: Sole public createDisabledRecipeLogicSettings(ResourceLocation, ResourceLocation) (zero Rhino ambiguity)
        List<java.lang.reflect.Method> createMethods = Arrays.stream(Mbd2ShapeInfoBridge.class.getMethods())
            .filter(m -> "createDisabledRecipeLogicSettings".equals(m.getName()))
            .toList();
        check(createMethods.size() == 1
                && createMethods.get(0).getParameterCount() == 2
                && createMethods.get(0).getParameterTypes()[0] == net.minecraft.resources.ResourceLocation.class
                && createMethods.get(0).getParameterTypes()[1] == net.minecraft.resources.ResourceLocation.class
                && !createMethods.get(0).isVarArgs(),
            "P0-1 Mbd2ShapeInfoBridge exposes exactly 1 public createDisabledRecipeLogicSettings(ResourceLocation, ResourceLocation)");

        // 19b. P0-2: Cross-station A/B collision (A=(16,135,16) NORTH formed; B=(20,138,16) NORTH plans deepslate_tiles over A pad (16,135,34))
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos ctrlA = new BlockPos(16, 135, 16);
        BlockPos ctrlB = new BlockPos(20, 138, 16);
        Direction north = Direction.NORTH;
        BlockPos originA = AscensionGeometry.originFromController(ctrlA, north);
        BlockPos padCenterA = AscensionGeometry.localToWorld(originA, 0, 3, 0, north);
        check(padCenterA.equals(new BlockPos(16, 135, 34)),
            "P0-2 station A (16,135,16) NORTH launchpad center is (16,135,34)");

        Set<BlockPos> stationAClaims = new HashSet<>();
        stationAClaims.add(ctrlA);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                stationAClaims.add(padCenterA.offset(dx, 0, dz).immutable());
            }
        }
        AscensionStationService.CreativeBuildPreflightResult resCrossAB =
            AscensionStationService.validateCreativeOuterPreflight(ctrlB, north, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) {
                    if (p.equals(ctrlA)) return AscensionConstants.STATION_CONTROLLER_ID;
                    if (stationAClaims.contains(p)) return AscensionConstants.LAUNCH_PAD_ID;
                    return "minecraft:air";
                }
                @Override public boolean isClaimedByOtherStation(BlockPos p) { return stationAClaims.contains(p); }
            });
        check(!resCrossAB.allowed() && "EXCLUSIVITY_CONFLICT".equals(resCrossAB.reasonCode()),
            "P0-2 station B preflight blocks with EXCLUSIVITY_CONFLICT when solid deepslate_tiles overlaps station A pad (16,135,34)");

        // Other station controller block at a non-claimed solid voxel ALSO blocked by EXCLUSIVITY_CONFLICT
        BlockPos baseCtrl = new BlockPos(400, 80, -300);
        BlockPos baseOrigin = AscensionGeometry.originFromController(baseCtrl, Direction.SOUTH);
        LocalVoxel nonPortSolid = null;
        for (LocalVoxel v : bp.outer().solidVoxels()) {
            if (v.symbol() != 'C' && v.symbol() != 'L' && v.symbol() != 'P') {
                nonPortSolid = v;
                break;
            }
        }
        BlockPos otherCtrlOverlapPos = AscensionGeometry.localToWorld(baseOrigin, nonPortSolid.lx(), nonPortSolid.ly(), nonPortSolid.lz(), Direction.SOUTH).immutable();
        AscensionStationService.CreativeBuildPreflightResult resOtherCtrl =
            AscensionStationService.validateCreativeOuterPreflight(baseCtrl, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) {
                    return p.equals(otherCtrlOverlapPos) ? AscensionConstants.STATION_CONTROLLER_ID : "minecraft:air";
                }
            });
        check(!resOtherCtrl.allowed()
                && "EXCLUSIVITY_CONFLICT".equals(resOtherCtrl.reasonCode())
                && otherCtrlOverlapPos.equals(resOtherCtrl.blockedPos()),
            "P0-2 preflight rejects overlapping another station controller block with EXCLUSIVITY_CONFLICT (0 writes)");

        // Incompatible preserved block (e.g. infusion pedestal on non-port solid voxel or launchpad in airClear) -> PROTECTED_CONFLICT
        AscensionStationService.CreativeBuildPreflightResult resProtectedSolid =
            AscensionStationService.validateCreativeOuterPreflight(baseCtrl, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) {
                    return p.equals(otherCtrlOverlapPos) ? AscensionConstants.PEDESTAL_ID : "minecraft:air";
                }
            });
        check(!resProtectedSolid.allowed() && "PROTECTED_CONFLICT".equals(resProtectedSolid.reasonCode()),
            "P0-2 preflight rejects incompatible preserved pedestal on non-pedestal solid voxel with PROTECTED_CONFLICT");

        BlockPos shaftAirPos = AscensionGeometry.localToWorld(baseOrigin, 0, 12, 0, Direction.SOUTH).immutable();
        AscensionStationService.CreativeBuildPreflightResult resProtectedAir =
            AscensionStationService.validateCreativeOuterPreflight(baseCtrl, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) {
                    return p.equals(shaftAirPos) ? AscensionConstants.LAUNCH_PAD_ID : "minecraft:air";
                }
            });
        check(!resProtectedAir.allowed() && "PROTECTED_CONFLICT".equals(resProtectedAir.reasonCode()),
            "P0-2 preflight rejects preserved launch_pad inside airClear shaft with PROTECTED_CONFLICT");

        // 19c. P1-3: Critical height boundary Y=292 (O=289, O+31=320 -> REJECT) vs Y=291 (O=288, O+31=319 -> ALLOW)
        BlockPos ctrlY292 = new BlockPos(400, 292, -300);
        BlockPos ctrlY291 = new BlockPos(400, 291, -300);
        AscensionStationService.CreativeBuildPreflightResult resY292 =
            AscensionStationService.validateCreativeOuterPreflight(ctrlY292, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
            });
        AscensionStationService.CreativeBuildPreflightResult resY291 =
            AscensionStationService.validateCreativeOuterPreflight(ctrlY291, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) { return "minecraft:air"; }
            });
        check(!resY292.allowed() && "OUT_OF_BOUNDS".equals(resY292.reasonCode()),
            "P1-3 controller at Y=292 (O=289, O+31=320) rejected by preflight with OUT_OF_BOUNDS");
        check(resY291.allowed(),
            "P1-3 controller at Y=291 (O=288, O+31=319 < 320) passes preflight cleanly");

        // 19d. P1-4: 27 P slots pre-filled with polished_deepslate + 2 energy hatches on ports 0..1 -> allocates mana & source -> Stage.OUTER
        MapWorld hatchWorld = new MapWorld();
        hatchWorld.blocks.put(baseCtrl, AscensionConstants.STATION_CONTROLLER_ID);
        List<BlockPos> allOuterPorts = new ArrayList<>();
        for (LocalVoxel pv : bp.outer().portVoxels()) {
            BlockPos wp = AscensionGeometry.localToWorld(baseOrigin, pv.lx(), pv.ly(), pv.lz(), Direction.SOUTH).immutable();
            allOuterPorts.add(wp);
            hatchWorld.blocks.put(wp, AscensionConstants.DEFAULT_PORT_BLOCK_ID);
        }
        check(allOuterPorts.size() == 27, "P1-4 outer blueprint has 27 P port slots");
        BlockPos p0 = allOuterPorts.get(0);
        BlockPos p1 = allOuterPorts.get(1);
        hatchWorld.blocks.put(p0, "cmnh:mv_energy_input_hatch");
        hatchWorld.blocks.put(p1, "cmnh:hv_energy_input_hatch");

        AscensionStationService.OuterHatchAllocation alloc =
            AscensionStationService.planMissingOuterHatches(baseCtrl, Direction.SOUTH, hatchWorld.blockProbe(), p -> true);
        check(alloc.sufficient()
                && alloc.assignments().size() == 2
                && alloc.assignments().containsValue("cmnh:mana_input_hatch")
                && alloc.assignments().containsValue("cmnh:source_input_hatch")
                && !alloc.assignments().containsKey(p0)
                && !alloc.assignments().containsKey(p1),
            "P1-4 planMissingOuterHatches allocates missing mana & source hatches into free polished_deepslate slots while preserving both energy hatches");

        BlockPos basePadCenter = AscensionGeometry.localToWorld(baseOrigin, 0, 3, 0, Direction.SOUTH);
        Set<BlockPos> outerPortSet = new HashSet<>(allOuterPorts);
        for (AscensionStationService.CreativePlacementOp op : AscensionStationService.planCreativeOuterBuild(baseCtrl, Direction.SOUTH)) {
            BlockPos wp = op.pos();
            String existingId = hatchWorld.blocks.getOrDefault(wp, "minecraft:air");
            if (op.airClear()) {
                hatchWorld.blocks.put(wp, "minecraft:air");
            } else if (AscensionConstants.LAUNCH_PAD_ID.equals(op.blockId())) {
                hatchWorld.blocks.put(wp, AscensionConstants.LAUNCH_PAD_ID);
                hatchWorld.padParts.put(wp, new int[]{ basePadCenter.getZ() - wp.getZ(), wp.getX() - basePadCenter.getX() });
            } else if (alloc.assignments().containsKey(wp)) {
                hatchWorld.blocks.put(wp, alloc.assignments().get(wp));
            } else if (outerPortSet.contains(wp)) {
                if (!bp.allowedHatches().contains(existingId) && !AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(existingId)) {
                    hatchWorld.blocks.put(wp, AscensionConstants.DEFAULT_PORT_BLOCK_ID);
                }
            } else if (!AscensionStationService.shouldPreserveExistingOnCreativeBuild(existingId, op)) {
                hatchWorld.blocks.put(wp, op.blockId());
            }
        }
        StructureCheckResult outerRes = AscensionGeometry.checkStructure(
            baseCtrl, Direction.SOUTH, -64, 320, hatchWorld.blockProbe(), hatchWorld.padProbe()
        );
        check(outerRes.stage() == Stage.OUTER
                && outerRes.hasEnergyHatch() && outerRes.hasManaHatch() && outerRes.hasSourceHatch()
                && "cmnh:mv_energy_input_hatch".equals(hatchWorld.blocks.get(p0))
                && "cmnh:hv_energy_input_hatch".equals(hatchWorld.blocks.get(p1)),
            "P1-4 outer build with 2 existing energy hatches + 25 polished_deepslate reaches Stage.OUTER preserving both energy hatches");

        // All 27 P slots filled with energy hatches -> INSUFFICIENT_PORT_CAPACITY (0 writes)
        AscensionStationService.CreativeBuildPreflightResult resFullPorts =
            AscensionStationService.validateCreativeOuterPreflight(baseCtrl, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) {
                    return outerPortSet.contains(p) ? "cmnh:energy_input_hatch" : "minecraft:air";
                }
            });
        check(!resFullPorts.allowed() && "INSUFFICIENT_PORT_CAPACITY".equals(resFullPorts.reasonCode()),
            "P1-4 preflight rejects with INSUFFICIENT_PORT_CAPACITY when all 27 P ports are occupied by energy hatches");

        // 19e. P1-4: Chinese structure failure formatting contains zero English internal tokens
        String cnHatch = AscensionStationService.formatStructureFailureForPlayer("Missing required hatch types: source_input_hatch");
        String cnExpected = AscensionStationService.formatStructureFailureForPlayer("Expected minecraft:deepslate_tiles at BlockPos{x=1, y=2, z=3}, found minecraft:air");
        String cnHeight = AscensionStationService.formatStructureFailureForPlayer("Origin Y=289 violates height bounds [-64, 320 - 31)");
        check(cnHatch.contains("魔源输入仓") && !cnHatch.contains("Missing") && !cnHatch.contains("source_input_hatch"),
            "P1-4 formatStructureFailureForPlayer translates missing source_input_hatch into pure Chinese");
        check(!cnExpected.contains("Expected") && !cnExpected.contains("BlockPos") && cnExpected.contains("结构方块"),
            "P1-4 formatStructureFailureForPlayer translates Expected/BlockPos into pure Chinese");
        check(!cnHeight.contains("Origin") && !cnHeight.contains("height bounds") && cnHeight.contains("高度"),
            "P1-4 formatStructureFailureForPlayer translates height bounds into pure Chinese");
    }

    // -------------------------------------------------------------------------
    // Suite 20: 0.19.0 Module A — 16 Hatches, 4-Tier Input Assemblies & P2 CN Messages
    // -------------------------------------------------------------------------
    private static void runSuite20ModuleAInputAssemblyAndP2ChineseMessagesRegression() {
        System.out.println("[Suite 20] 0.19.0 Module A: 16 Hatches, 4-Tier Input Assemblies & P2 CN Messages...");
        BlueprintData bp = AscensionGeometry.getBlueprint();
        check(AscensionConstants.ALLOWED_HATCHES.size() == 16 && bp.allowedHatches().size() == 16,
            "S20 ALLOWED_HATCHES and blueprint allowlist both have 16 entries");
        check(AscensionConstants.INPUT_ASSEMBLIES.size() == 4,
            "S20 INPUT_ASSEMBLIES contains all 4 tiers");
        for (String asmId : AscensionConstants.INPUT_ASSEMBLIES) {
            check(AscensionConstants.isInputAssembly(asmId)
                    && AscensionConstants.ALLOWED_HATCHES.contains(asmId)
                    && AscensionConstants.classifyHatchKinds(asmId).size() == 3
                    && AscensionConstants.classifyHatchKinds(asmId).contains(HatchKind.ENERGY)
                    && AscensionConstants.classifyHatchKinds(asmId).contains(HatchKind.MANA)
                    && AscensionConstants.classifyHatchKinds(asmId).contains(HatchKind.SOURCE),
                "S20 assembly " + asmId + " satisfies ENERGY+MANA+SOURCE simultaneously");
        }
        check(!AscensionConstants.isInputAssembly("cmnh:energy_input_hatch"),
            "S20 single energy hatch is not classified as input assembly");

        // Single assembly forms Stage.OUTER cleanly across all 4 tiers x 4 horizontal facings with discoveredHatches.size() == 1
        BlockPos origin = new BlockPos(500, 72, -300);
        for (String asmId : AscensionConstants.INPUT_ASSEMBLIES) {
            for (Direction facing : HORIZONTAL_FACINGS) {
                BlockPos ctrlPos = AscensionGeometry.localToWorld(origin, 0, 3, 18, facing);
                MapWorld w = buildStageWorld(bp, bp.outer(), origin, facing, "minecraft:cut_copper", List.of(asmId));
                StructureCheckResult res = AscensionGeometry.checkStructure(
                    bp, ctrlPos, facing, -64, 320, w.blockProbe(), w.padProbe()
                );
                check(res.stage() == Stage.OUTER
                        && res.discoveredHatches().size() == 1
                        && res.hasEnergyHatch() && res.hasManaHatch() && res.hasSourceHatch(),
                    "S20 single " + asmId + " forms OUTER for facing " + facing + " with exactly 1 physical hatch");
            }
        }

        // Mixed assemblies + single hatches -> exact physical count (no virtual 3x duplication)
        BlockPos ctrlSouth = AscensionGeometry.localToWorld(origin, 0, 3, 18, Direction.SOUTH);
        MapWorld mixedAsm = buildStageWorld(
            bp, bp.inner(), origin, Direction.SOUTH, "minecraft:cut_copper",
            List.of("cmnh:mv_input_assembly", "cmnh:ev_input_assembly", "cmnh:energy_input_hatch")
        );
        StructureCheckResult mixedRes = AscensionGeometry.checkStructure(
            bp, ctrlSouth, Direction.SOUTH, -64, 320, mixedAsm.blockProbe(), mixedAsm.padProbe()
        );
        check(mixedRes.stage() == Stage.INNER && mixedRes.discoveredHatches().size() == 3,
            "S20 mixed 2 assemblies + 1 single hatch registers exactly 3 physical hatch coordinates");

        // Non-whitelisted blocks & 2/3 single hatches rejected
        MapWorld badPort = buildStageWorld(
            bp, bp.inner(), origin, Direction.SOUTH, "minecraft:cut_copper",
            List.of("cmnh:input_assembly", "cmnh:item_input_hatch")
        );
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, badPort.blockProbe(), badPort.padProbe()).stage() == Stage.NONE,
            "S20 non-whitelisted cmnh:item_input_hatch in P port rejected");

        MapWorld twoOfThree = buildStageWorld(
            bp, bp.inner(), origin, Direction.SOUTH, "minecraft:cut_copper",
            List.of("cmnh:energy_input_hatch", "cmnh:mana_input_hatch")
        );
        check(AscensionGeometry.checkStructure(bp, ctrlSouth, Direction.SOUTH, -64, 320, twoOfThree.blockProbe(), twoOfThree.padProbe()).stage() == Stage.NONE,
            "S20 2/3 single hatches without source or assembly rejected");

        // Creative auto-fill allocators recognize pre-installed assembly and emit 0 extra hatches
        MapWorld preAsmInner = buildStageWorld(
            bp, bp.inner(), origin, Direction.SOUTH, "minecraft:cut_copper",
            List.of("cmnh:hv_input_assembly")
        );
        check(AscensionStationService.planMissingDefaultHatchesForInner(
                ctrlSouth, Direction.SOUTH, preAsmInner.blockProbe(), p -> true).isEmpty(),
            "S20 planMissingDefaultHatchesForInner adds 0 extra hatches when hv_input_assembly already present");
        AscensionStationService.OuterHatchAllocation asmAlloc =
            AscensionStationService.planMissingOuterHatches(ctrlSouth, Direction.SOUTH, preAsmInner.blockProbe(), p -> true);
        check(asmAlloc.sufficient() && asmAlloc.assignments().isEmpty() && asmAlloc.missingHatchIds().isEmpty(),
            "S20 planMissingOuterHatches adds 0 extra hatches when hv_input_assembly already present");

        // P2 Chinese display formatting: zero raw English IDs, safe fallback for unknown block
        check("基岩".equals(AscensionStationService.formatBlockDisplayName("minecraft:bedrock")),
            "S20 formatBlockDisplayName maps minecraft:bedrock -> 基岩");
        check("不可破坏的方块".equals(AscensionStationService.formatBlockDisplayName("unknown_mod:mystery_unbreakable")),
            "S20 formatBlockDisplayName falls back to 不可破坏的方块 for unknown IDs");
        BlockPos padCenter = AscensionGeometry.localToWorld(origin, 0, 3, 0, Direction.SOUTH);
        BlockPos padEast = padCenter.east().immutable();
        AscensionStationService.CreativeBuildPreflightResult preBedrock =
            AscensionStationService.validateCreativeOuterPreflight(ctrlSouth, Direction.SOUTH, new AscensionStationService.CreativePreflightProbe() {
                @Override public boolean isInWorldBounds(BlockPos p) { return p.getY() >= -64 && p.getY() < 320; }
                @Override public int minBuildHeight() { return -64; }
                @Override public int maxBuildHeight() { return 320; }
                @Override public String getBlockId(BlockPos p) { return p.equals(padEast) ? "minecraft:bedrock" : "minecraft:air"; }
            });
        check(!preBedrock.allowed()
                && preBedrock.userMessage() != null
                && preBedrock.userMessage().contains("基岩")
                && !preBedrock.userMessage().contains("minecraft:bedrock"),
            "S20 preflight indestructible message uses localized 基岩 with zero minecraft:bedrock literal");
    }

    // -------------------------------------------------------------------------
    // Suite 21: 0.19.0 Module B — 11.3 R7 Timing, Per-Tick Maintenance, Shield Source & Breach
    // -------------------------------------------------------------------------
    private static void runSuite21ModuleB113R7MaintenanceBufferShieldAndBreachRegression() {
        System.out.println("[Suite 21] 0.19.0 Module B: 11.3 R7 Timing, Maintenance, Buffer, Shield & Breach...");

        // 21a. 11.3 R7 timing constants
        check(AscensionConstants.OPEN_TICKS == 300
                && AscensionConstants.CLOSE_TICKS == 100
                && AscensionConstants.WINDOW_TICKS == 0
                && AscensionConstants.COLLAPSE_TICKS == 20
                && AscensionConstants.COLLAPSE_DANGER_TICKS == 16
                && AscensionConstants.MAINTENANCE_PERIOD_TICKS == 1200
                && AscensionConstants.MAINTENANCE_BUFFER_TICKS == 400
                && AscensionConstants.RIFT_DANGER_FROM_TICK == 271
                && AscensionConstants.RIFT_IGNITE_FROM_TICK == 300,
            "S21 all 11.3 R7 timing/maintenance constants match specification");

        // 21b. Exact per-tick ceil(k * perTrip / 1200) maintenance across all 7 routes (including Glacio 51.2M)
        AscensionLedgerData ledger = AscensionLedgerData.createForTest();
        BlockPos ctrl = new BlockPos(700, 67, -500);
        BlockPos origin = new BlockPos(700, 64, -518);
        StationRecord st = ledger.getOrCreateStation(ctrl, UUID.randomUUID());
        st.phase = StationPhase.READY;
        for (RouteSpec route : AscensionConstants.ROUTES) {
            st.accountFe = route.feCost() * 2L;
            st.accountMana = route.manaCost() * 2L;
            st.accountSource = route.sourceCost() * 2L;
            st.reservedFe = 0L;
            st.reservedMana = 0L;
            st.reservedSource = 0L;
            long sumFe = 0L, sumMana = 0L, sumSrc = 0L;
            for (int tick = 1; tick <= 1200; tick++) {
                MaintenanceTickResult tr = AscensionStationService.tickMaintenanceAccounting(st, route, false);
                check(tr.sustained() && tr.paidThisTick() && !tr.enteredCollapsing(),
                    "S21 route " + route.dimension() + " sustained at tick " + tick);
                sumFe += tr.feDeducted();
                sumMana += tr.manaDeducted();
                sumSrc += tr.sourceDeducted();
                if (tick == 1 || tick == 7 || tick == 400 || tick == 600 || tick == 1199 || tick == 1200) {
                    check(sumFe == AscensionConstants.computeMaintenanceCumulativeCost(tick, route.feCost())
                            && sumMana == AscensionConstants.computeMaintenanceCumulativeCost(tick, route.manaCost())
                            && sumSrc == AscensionConstants.computeMaintenanceCumulativeCost(tick, route.sourceCost()),
                        "S21 route " + route.dimension() + " cumulative cost at k=" + tick + " equals exact ceil(k*P/1200)");
                }
            }
            check(sumFe == route.feCost() && sumMana == route.manaCost() && sumSrc == route.sourceCost(),
                "S21 route " + route.dimension() + " 1200t total equals exact single-trip cost");
        }

        // 21c. NBT round-trip preserves per-route stepMod & switching routes does not corrupt remainders
        RouteSpec glacio = AscensionConstants.ROUTES.get(6);
        RouteSpec nether = AscensionConstants.ROUTES.get(0);
        st.accountFe = glacio.feCost() * 2L;
        st.accountMana = glacio.manaCost() * 2L;
        st.accountSource = glacio.sourceCost() * 2L;
        long gFeBefore = 0L;
        for (int k = 0; k < 17; k++) {
            gFeBefore += AscensionStationService.tickMaintenanceAccounting(st, glacio, false).feDeducted();
        }
        // Interleave Nether ticks then save->load
        AscensionStationService.tickMaintenanceAccounting(st, nether, false);
        CompoundTag savedMaint = ledger.save(new CompoundTag(), null);
        AscensionLedgerData reloadedMaint = AscensionLedgerData.load(savedMaint, null);
        StationRecord stReloaded = reloadedMaint.getStation(ctrl);
        check(stReloaded != null
                && stReloaded.getOrCreateMaintenanceStepMod(glacio.dimension())[0] == 17
                && stReloaded.getOrCreateMaintenanceStepMod(nether.dimension())[0] == 1,
            "S21 per-route maintenance stepMods survive NBT round-trip and route switching independently");
        long gFeAfter = gFeBefore;
        for (int k = 17; k < 1200; k++) {
            gFeAfter += AscensionStationService.tickMaintenanceAccounting(stReloaded, glacio, false).feDeducted();
        }
        check(gFeAfter == glacio.feCost(),
            "S21 Glacio 51.2M maintenance sum across NBT reload equals exact 51,200,000 FE");

        // 21d. Strict balance isolation: maintenance NEVER dips into reserved*, voyageEnergyHolds, or voyageShieldSourceHolds
        stReloaded.accountFe = 40_000L;
        stReloaded.accountMana = 12_000L;
        stReloaded.accountSource = 1_100L;
        stReloaded.reservedFe = 40_000L;
        stReloaded.reservedMana = 12_000L;
        stReloaded.reservedSource = 1_000L;
        check(stReloaded.attachShieldSourceHold("v_iso_shield", 100L), "S21 attach independent 100 Source shield hold");
        check(stReloaded.getAvailableFe() == 0L && stReloaded.getAvailableMana() == 0L && stReloaded.getAvailableSource() == 0L,
            "S21 available balances are 0 when reserved* + shield hold lock full account");
        MaintenanceTickResult lockedShort = AscensionStationService.tickMaintenanceAccounting(stReloaded, nether, true);
        check(!lockedShort.paidThisTick() && !lockedShort.enteredCollapsing()
                && lockedShort.instabilityLevel() == AscensionNetwork.INSTABILITY_CRITICAL
                && stReloaded.accountFe == 40_000L && stReloaded.accountMana == 12_000L && stReloaded.accountSource == 1_100L,
            "S21 IGNITED_LOCKED shortfall never dips into reserved/shield holds and stays protected");
        MaintenanceTickResult unlockedShort = AscensionStationService.tickMaintenanceAccounting(stReloaded, nether, false);
        check(!unlockedShort.paidThisTick() && unlockedShort.enteredCollapsing()
                && unlockedShort.instabilityLevel() == AscensionNetwork.INSTABILITY_COLLAPSING
                && stReloaded.accountFe == 40_000L && stReloaded.accountMana == 12_000L && stReloaded.accountSource == 1_100L,
            "S21 non-locked shortfall triggers COLLAPSING without touching reserved/shield holds");
        stReloaded.releaseShieldSourceHold("v_iso_shield");
        stReloaded.releaseReservedEnergy();

        // 21e. 400t buffer instability tiers (0/1/2/3), hasFullMaintenanceBuffer, and always-open READY (windowEndTick==0)
        long fullBufFe = AscensionConstants.computeMaintenanceBufferRequired(nether.feCost());
        long fullBufMana = AscensionConstants.computeMaintenanceBufferRequired(nether.manaCost());
        long fullBufSrc = AscensionConstants.computeMaintenanceBufferRequired(nether.sourceCost());
        stReloaded.phase = StationPhase.READY;
        stReloaded.windowEndTick = 0L;
        stReloaded.insertedEyeId = "cmnh:eye_the_nether";
        check(!AscensionStationService.tickReadyAutoClosing(null, reloadedMaint, stReloaded, true, 999_999L),
            "S21 always-open READY (windowEndTick==0) never auto-closes on elapsed time");

        stReloaded.accountFe = fullBufFe;
        stReloaded.accountMana = fullBufMana;
        stReloaded.accountSource = fullBufSrc;
        check(AscensionStationService.hasFullMaintenanceBuffer(stReloaded, nether)
                && AscensionStationService.computeEquivalentBufferTicks(stReloaded, nether) == 400
                && AscensionStationService.computeInstabilityLevel(StationPhase.READY, 400) == AscensionNetwork.INSTABILITY_NORMAL,
            "S21 full 400t buffer -> hasFullMaintenanceBuffer=true & INSTABILITY_NORMAL(0)");
        stReloaded.accountFe = fullBufFe / 2L;
        int warnBuf = AscensionStationService.computeEquivalentBufferTicks(stReloaded, nether);
        check(!AscensionStationService.hasFullMaintenanceBuffer(stReloaded, nether)
                && warnBuf > 100 && warnBuf <= 200
                && AscensionStationService.computeInstabilityLevel(StationPhase.READY, warnBuf) == AscensionNetwork.INSTABILITY_WARNING,
            "S21 5-10s buffer -> hasFullMaintenanceBuffer=false & INSTABILITY_WARNING(1)");
        stReloaded.accountFe = fullBufFe / 5L;
        int critBuf = AscensionStationService.computeEquivalentBufferTicks(stReloaded, nether);
        check(critBuf > 0 && critBuf <= 100
                && AscensionStationService.computeInstabilityLevel(StationPhase.READY, critBuf) == AscensionNetwork.INSTABILITY_CRITICAL,
            "S21 <=5s buffer -> INSTABILITY_CRITICAL(2)");

        // 21f. Shield activation Source [100, 1800, 4800, 16000]: idempotent once, never dips into reserved, non-refundable on abort
        check(AscensionConstants.getShieldActivationSource(1) == 100L
                && AscensionConstants.getShieldActivationSource(2) == 1800L
                && AscensionConstants.getShieldActivationSource(3) == 4800L
                && AscensionConstants.getShieldActivationSource(4) == 16000L,
            "S21 shield activation Source costs == [100, 1800, 4800, 16000]");
        UUID rider = UUID.randomUUID();
        VoyageRecord vShield = makeVoyage("v_s21_shield", stReloaded.controllerUuid, origin, rider, null, 3,
            "cmnh:eye_the_nether", "minecraft:the_nether", false, false);
        reloadedMaint.registerVoyage(vShield);
        stReloaded.accountSource = 1_000L;
        stReloaded.reservedSource = 1_000L;
        check(!AscensionFlightService.chargeShieldActivationSourceOnce(stReloaded, vShield, 3)
                && stReloaded.accountSource == 1_000L && !vShield.shieldSourceConsumed,
            "S21 insufficient available Source rejects shield charge without touching reservedSource");
        stReloaded.accountSource = 1_000L + 4_800L;
        check(AscensionFlightService.chargeShieldActivationSourceOnce(stReloaded, vShield, 3)
                && stReloaded.accountSource == 1_000L
                && vShield.shieldActivationSourceCharged == 4_800L
                && vShield.shieldSourceConsumed,
            "S21 chargeShieldActivationSourceOnce deducts exact 4800 Source for T3 rocket");
        check(AscensionFlightService.chargeShieldActivationSourceOnce(stReloaded, vShield, 3)
                && stReloaded.accountSource == 1_000L,
            "S21 second chargeShieldActivationSourceOnce call is strictly idempotent (0 double-charge)");
        reloadedMaint.transitionVoyage("v_s21_shield", VoyageState.ABORTED);
        AscensionStationService.settleStationForVoyage(reloadedMaint, stReloaded, vShield, "v_s21_shield", false, 6500L);
        check(stReloaded.accountSource == 1_000L && vShield.shieldSourceConsumed,
            "S21 subsequent voyage abort never refunds already-consumed 4800 shield activation Source");

        // 21g. Confirmed under-tier breach settlement: destroys rocket+fuel, saves 10-slot cargo once, commits eye/3-energy, keeps supplied rift READY
        AscensionLedgerData breachLedger = AscensionLedgerData.createForTest();
        StationRecord bSt = breachLedger.getOrCreateStation(ctrl, UUID.randomUUID());
        bSt.accountFe = 40_000L + fullBufFe;
        bSt.accountMana = 12_000L + fullBufMana;
        bSt.accountSource = 1_000L + fullBufSrc + 100L;
        bSt.insertedEyeId = "cmnh:eye_mars";
        bSt.selectedTarget = "ad_astra:mars";
        bSt.phase = StationPhase.READY;
        bSt.closingRouteIndex = 3;
        check(breachLedger.reserveEnergyForOpening(ctrl, 40_000L, 12_000L, 1_000L), "S21 breach setup reserve");
        VoyageRecord vBreach = makeVoyage("v_s21_breach", bSt.controllerUuid, origin, rider, null, 1,
            "cmnh:eye_mars", "ad_astra:mars", false, false);
        vBreach.underTierConfirmed = true;
        ListTag items = new ListTag();
        CompoundTag item0 = new CompoundTag();
        item0.putString("id", "minecraft:diamond");
        item0.putInt("count", 5);
        items.add(item0);
        CompoundTag cargo10 = new CompoundTag();
        cargo10.put("Items", items);
        vBreach.sealedInventoryTag = cargo10;
        breachLedger.registerVoyage(vBreach);
        check(AscensionStationService.lockStationRecordForIgnition(breachLedger, bSt, "v_s21_breach", 7000L),
            "S21 breach station locked");
        check(AscensionFlightService.chargeShieldActivationSourceOnce(bSt, vBreach, 1),
            "S21 breach T1 shield Source (100) charged once");

        check(AscensionFlightService.settleConfirmedUnderTierBreachLedger(breachLedger, bSt, vBreach, 7080L),
            "S21 settleConfirmedUnderTierBreachLedger succeeds once");
        check(!AscensionFlightService.settleConfirmedUnderTierBreachLedger(breachLedger, bSt, vBreach, 7081L),
            "S21 second settleConfirmedUnderTierBreachLedger is strictly idempotent");
        check(vBreach.state == VoyageState.DESTROYED
                && vBreach.underTierBreachSettled
                && vBreach.rocketClaimed
                && vBreach.eyeSettled && vBreach.eyeConsumed && vBreach.energySettled,
            "S21 breach marks voyage DESTROYED, rocketClaimed=true, eye & 3-energy committed");
        List<WreckageClaim> breachWrecks = breachLedger.getUnclaimedWreckageForPlayer(rider);
        check(breachWrecks.size() == 1
                && breachWrecks.get(0).sealedFuelMb == 0L
                && breachWrecks.get(0).tenSlotInventoryTag.getList("Items", Tag.TAG_COMPOUND).size() == 1,
            "S21 breach preserves 10-slot cargo once with 0 fuel & no destroyed rocket item");
        check(bSt.phase == StationPhase.READY
                && bSt.insertedEyeId == null
                && bSt.riftRouteLocked
                && "ad_astra:mars".equals(bSt.selectedTarget),
            "S21 breach leaves intact supplied rift open in READY with empty eye slot and locked route");
    }

    // -------------------------------------------------------------------------
    // Suite 22: 0.19.0 Module B/C — 72-Column Rift Surface Geometry & Shield Renderer
    // -------------------------------------------------------------------------
    private static void runSuite22ModuleBC72ColumnGeometryAndShieldRendererRegression() {
        System.out.println("[Suite 22] 0.19.0 Module B/C: 72-Column Rift Geometry & 4-Tier Shield Renderer...");

        // 22a. Opening slit growth curve (0.025 -> smoothstep -> 1.0)
        checkApprox(AscensionGeometry.computeOpeningGrowthFraction(0.0), 0.025, 1e-9, "S22 growth(0) == 0.025");
        checkApprox(AscensionGeometry.computeOpeningGrowthFraction(39.0), 0.025, 1e-9, "S22 growth(39) == 0.025");
        checkApprox(AscensionGeometry.computeOpeningGrowthFraction(135.0), 0.5125, 1e-6, "S22 growth(135) == 0.5125");
        checkApprox(AscensionGeometry.computeOpeningGrowthFraction(230.0), 1.0, 1e-9, "S22 growth(230) == 1.0");
        checkApprox(AscensionGeometry.computeOpeningGrowthFraction(300.0), 1.0, 1e-9, "S22 growth(300) == 1.0");

        // 22b. Exact eye-open height keyframes
        double[][] expectedKeys = {
            {270.0, 0.0}, {271.0, 0.43}, {272.0, 0.82}, {273.0, 1.02},
            {274.0, 1.08}, {278.0, 0.965}, {283.0, 1.012}, {290.0, 1.0}
        };
        for (double[] kv : expectedKeys) {
            checkApprox(AscensionGeometry.computeOpeningHeightFactor(kv[0]), kv[1], 1e-9,
                "S22 heightFactor(" + kv[0] + ") == " + kv[1]);
        }

        // 22c. Active 72-column surface schedule (OPENING t=270 empty, t=271 lethal; READY 72 cols; CLOSING partial; COLLAPSING 16t/4t)
        check(AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.OPENING, 270.0, 1.0, 1.0).isEmpty(),
            "S22 OPENING t=270 emits 0 lethal surface columns");
        check(!AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.OPENING, 271.0, 1.0, 1.0).isEmpty(),
            "S22 OPENING t=271 emits lethal surface columns");
        List<RiftColumnQuad> readyCols = AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.READY, 300.0, 1.0, 1.0);
        check(readyCols.size() == 72, "S22 READY builds all 72 block-step columns");

        List<RiftColumnQuad> partialClose = AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.CLOSING, 10.0, 0.5, 0.8);
        check(!partialClose.isEmpty() && partialClose.size() < 72,
            "S22 CLOSING from closeStartLengthFrac=0.5 narrows strictly within partial span (" + partialClose.size() + " cols)");
        check(AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.CLOSING, 80.0, 1.0, 1.0).isEmpty(),
            "S22 CLOSING t=80 (80..100t afterglow) is zero-width harmless");

        check(!AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.COLLAPSING, 15.0, 1.0, 1.0).isEmpty(),
            "S22 COLLAPSING t=15 (first 16t) remains lethal");
        check(AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.COLLAPSING, 16.0, 1.0, 1.0).isEmpty()
                && AscensionGeometry.buildActiveRiftSurfaceColumns(StationPhase.COLLAPSING, 19.0, 1.0, 1.0).isEmpty(),
            "S22 COLLAPSING t=16..19 (last 4t afterglow) is zero-width harmless");

        // 22d. Swept AABB intersection (center, tilted ends, fast elytra punch-through; safe at pad, wings, stitched ends)
        BlockPos origin = new BlockPos(100, 64, 200);
        Direction facing = Direction.SOUTH;
        Vec3 centerPt = DimensionalRiftSpec.localToWorld(origin, facing, 0.0, AscensionGeometry.riftPlaneY(0.0, 0.0), 0.0);
        AABB centerBox = new AABB(centerPt.x - 0.3, centerPt.y - 0.9, centerPt.z - 0.3, centerPt.x + 0.3, centerPt.y + 0.9, centerPt.z + 0.3);
        check(AscensionGeometry.intersectsSweptBoxWithRiftSurface(
                origin, facing, readyCols, centerBox, centerBox, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS),
            "S22 stationary player overlapping rift center is detected");

        for (double endX : new double[]{-17.5, 17.5}) {
            Vec3 endPt = DimensionalRiftSpec.localToWorld(origin, facing, endX, AscensionGeometry.riftPlaneY(endX, 0.0), 0.0);
            AABB endBox = new AABB(endPt.x - 0.3, endPt.y - 0.5, endPt.z - 0.3, endPt.x + 0.3, endPt.y + 0.5, endPt.z + 0.3);
            check(AscensionGeometry.intersectsSweptBoxWithRiftSurface(
                    origin, facing, readyCols, endBox, endBox, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS),
                "S22 tilted end column x=" + endX + " accurately detected");
        }

        // High-speed elytra punch-through in a single tick (y=15 -> y=32 across y=23)
        Vec3 belowPt = DimensionalRiftSpec.localToWorld(origin, facing, 4.0, 15.0, 0.0);
        Vec3 abovePt = DimensionalRiftSpec.localToWorld(origin, facing, 4.0, 32.0, 0.0);
        AABB prevFast = new AABB(belowPt.x - 0.3, belowPt.y, belowPt.z - 0.3, belowPt.x + 0.3, belowPt.y + 1.8, belowPt.z + 0.3);
        AABB curFast = new AABB(abovePt.x - 0.3, abovePt.y, abovePt.z - 0.3, abovePt.x + 0.3, abovePt.y + 1.8, abovePt.z + 0.3);
        check(AscensionGeometry.intersectsSweptBoxWithRiftSurface(
                origin, facing, readyCols, prevFast, curFast, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS),
            "S22 high-speed single-tick elytra punch-through is caught by swept intersection");

        // Safe zones: launchpad y=3, wing tip (-17, 10, 0), and stitched-off ends during CLOSING
        Vec3 padPt = DimensionalRiftSpec.localToWorld(origin, facing, 0.0, 3.0, 0.0);
        AABB padBox = new AABB(padPt.x - 0.3, padPt.y, padPt.z - 0.3, padPt.x + 0.3, padPt.y + 1.8, padPt.z + 0.3);
        Vec3 wingPt = DimensionalRiftSpec.localToWorld(origin, facing, -17.0, 10.0, 0.0);
        AABB wingBox = new AABB(wingPt.x - 0.3, wingPt.y, wingPt.z - 0.3, wingPt.x + 0.3, wingPt.y + 1.8, wingPt.z + 0.3);
        Vec3 farEndPt = DimensionalRiftSpec.localToWorld(origin, facing, 16.0, AscensionGeometry.riftPlaneY(16.0, 0.0), 0.0);
        AABB farEndBox = new AABB(farEndPt.x - 0.3, farEndPt.y - 0.5, farEndPt.z - 0.3, farEndPt.x + 0.3, farEndPt.y + 0.5, farEndPt.z + 0.3);
        check(!AscensionGeometry.intersectsSweptBoxWithRiftSurface(origin, facing, readyCols, padBox, padBox, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS)
                && !AscensionGeometry.intersectsSweptBoxWithRiftSurface(origin, facing, readyCols, wingBox, wingBox, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS)
                && !AscensionGeometry.intersectsSweptBoxWithRiftSurface(origin, facing, partialClose, farEndBox, farEndBox, AscensionConstants.RIFT_HAZARD_HALF_THICKNESS),
            "S22 launchpad, wing tip, and stitched-off CLOSING ends are never falsely hit");

        // 22e. Renderer dry-runs: DimensionalRiftRenderer (incl. COLLAPSING) & RocketShieldRenderer (4 tiers x 4 states)
        DimensionalRiftSpec spec = DimensionalRiftSpec.loadEmbedded();
        DryRunReport openEarly = DimensionalRiftRenderer.dryRunBuildVertices(spec, 0, 0, 1.0, Stage.OUTER, StationPhase.OPENING, 11L, 1.0f, false);
        DryRunReport openSnap = DimensionalRiftRenderer.dryRunBuildVertices(spec, 0, 0, 14.0, Stage.OUTER, StationPhase.OPENING, 11L, 1.0f, false);
        DryRunReport closingMid = DimensionalRiftRenderer.dryRunBuildVertices(spec, 0, 0, 1.5, Stage.OUTER, StationPhase.CLOSING, 11L, 1.0f, false);
        DryRunReport collapsingMid = DimensionalRiftRenderer.dryRunBuildVertices(spec, 0, 0, 0.4, Stage.OUTER, StationPhase.COLLAPSING, 11L, 1.0f, false);
        check(openEarly.poseStackBalanced() && openEarly.totalVertices() > 0
                && openSnap.poseStackBalanced() && openSnap.totalVertices() > 0
                && closingMid.poseStackBalanced() && closingMid.totalVertices() > 0
                && collapsingMid.poseStackBalanced() && collapsingMid.totalVertices() > 0,
            "S22 DimensionalRiftRenderer dry-run emits valid balanced vertices for OPENING/CLOSING/COLLAPSING");

        byte[] activeShieldStates = {
            AscensionNetwork.SHIELD_STATE_IGNITED,
            AscensionNetwork.SHIELD_STATE_PASSING_NORMAL,
            AscensionNetwork.SHIELD_STATE_UNDERTIER_OVERLOAD,
            AscensionNetwork.SHIELD_STATE_SHATTERED
        };
        for (int tier = 1; tier <= 4; tier++) {
            check(RocketShieldRenderer.dryRunBuildShieldVertices(tier, AscensionNetwork.SHIELD_STATE_OFF, 0.0, 5.0) == 0,
                "S22 RocketShieldRenderer OFF emits 0 vertices for tier " + tier);
            for (byte stCode : activeShieldStates) {
                int sv = RocketShieldRenderer.dryRunBuildShieldVertices(tier, stCode, 4.0, 6.0);
                check(sv > 0 && sv % 4 == 0,
                    "S22 RocketShieldRenderer tier=" + tier + " state=" + stCode + " emits quad-aligned vertices (" + sv + ")");
            }
        }
    }

    // -------------------------------------------------------------------------
    // Suite 23: 0.19.1 Audit Rework Closure (1xP0 + 3xP1 + 1xP2)
    // -------------------------------------------------------------------------
    private static void runSuite23Audit0190ReworkFiveFixesRegression() {
        System.out.println("[Suite 23] 0.19.1 Audit Rework Closure (P0 400t/35s + P1 Throttle/Unload/Jade + P2 Shield)...");

        // 23a. [P0] Sustained full 400t buffer across all 7 routes, 1-tick outage drop, 35s offline precharge & second-flight reload
        long maxShieldPrecharge = AscensionConstants.getShieldActivationSource(AscensionConstants.MAX_ROCKET_TIER);
        for (RouteSpec route : AscensionConstants.ROUTES) {
            StationRecord st = new StationRecord(new BlockPos(800, 67, -600), UUID.randomUUID());
            st.phase = StationPhase.READY;
            st.insertedEyeId = route.eyeId();
            st.selectedTarget = route.dimension();
            st.accountFe = route.feCost();
            st.accountMana = route.manaCost();
            st.accountSource = route.sourceCost();
            st.reservedFe = route.feCost();
            st.reservedMana = route.manaCost();
            st.reservedSource = route.sourceCost();

            long sumFe = 0L;
            long sumMana = 0L;
            long sumSrc = 0L;
            for (int tick = 1; tick <= 150; tick++) {
                long[] targets = AscensionStationService.computePeriodicEnergyTargets(st, route, true);
                st.accountFe += Math.max(0L, targets[0] - st.getAvailableFe());
                st.accountMana += Math.max(0L, targets[1] - st.getAvailableMana());
                st.accountSource += Math.max(0L, targets[2] - st.getAvailableSource());

                MaintenanceTickResult tr = AscensionStationService.tickMaintenanceAccounting(st, route, false);
                check(tr.sustained() && tr.paidThisTick() && !tr.enteredCollapsing(),
                    "S23a route " + route.dimension() + " sustained at tick " + tick);
                check(AscensionStationService.hasFullMaintenanceBuffer(st, route) && st.maintenanceBufferTicks == 400,
                    "S23a route " + route.dimension() + " hits exact 400t full buffer after deduction at tick " + tick);
                sumFe += tr.feDeducted();
                sumMana += tr.manaDeducted();
                sumSrc += tr.sourceDeducted();
            }
            check(sumFe == AscensionConstants.computeMaintenanceCumulativeCost(150L, route.feCost())
                    && sumMana == AscensionConstants.computeMaintenanceCumulativeCost(150L, route.manaCost())
                    && sumSrc == AscensionConstants.computeMaintenanceCumulativeCost(150L, route.sourceCost()),
                "S23a route " + route.dimension() + " 150t total deduction matches exact ceil(150*P/1200)");
            check(st.getAvailableFe() == AscensionConstants.computeMaintenanceBufferRequired(route.feCost())
                    && st.getAvailableMana() == AscensionConstants.computeMaintenanceBufferRequired(route.manaCost())
                    && st.getAvailableSource() == AscensionConstants.computeMaintenanceBufferRequired(route.sourceCost()) + maxShieldPrecharge,
                "S23a route " + route.dimension() + " post-deduction net balance has zero overfill");

            // 1-tick supply outage drops strictly below 400t and blocks ignition gate
            AscensionStationService.tickMaintenanceAccounting(st, route, false);
            check(!AscensionStationService.hasFullMaintenanceBuffer(st, route) && st.maintenanceBufferTicks < 400,
                "S23a route " + route.dimension() + " 1-tick outage immediately drops below 400t gate");
        }

        // Offline 35s precharge (700t = 300t OPENING + 400t buffer) -> open with 0 external supply -> ready at exact 400t
        RouteSpec nether = AscensionConstants.ROUTES.get(0);
        StationRecord preSt = new StationRecord(new BlockPos(801, 67, -600), UUID.randomUUID());
        preSt.phase = StationPhase.EYE_LOADED;
        preSt.insertedEyeId = nether.eyeId();
        preSt.selectedTarget = nether.dimension();
        long[] preTargets = AscensionStationService.computePeriodicEnergyTargets(preSt, nether, true);
        check(preTargets[0] == 63_334L && preTargets[1] == 19_000L && preTargets[2] == 1_584L + maxShieldPrecharge,
            "S23a Nether EYE_LOADED 35s precharge target == 63,334 FE / 19,000 Mana / 1,584+16,000 Source");

        preSt.accountFe = 63_334L;
        preSt.accountMana = 19_000L;
        preSt.accountSource = 1_584L + 100L; // Exact 35s maintenance + T1 shield Source
        check(preSt.reserveEnergyForOpening(40_000L, 12_000L, 1_000L), "S23a offline precharge reserves trip energy");
        preSt.phase = StationPhase.OPENING;
        for (int t = 0; t < AscensionConstants.OPEN_TICKS; t++) {
            MaintenanceTickResult tr = AscensionStationService.tickMaintenanceAccounting(preSt, nether, false);
            check(tr.sustained() && tr.paidThisTick() && !tr.enteredCollapsing(),
                "S23a offline 300t OPENING tick " + t + " sustained");
        }
        preSt.phase = StationPhase.READY;
        check(AscensionStationService.hasFullMaintenanceBuffer(preSt, nether)
                && preSt.getAvailableFe() == 13_334L
                && preSt.getAvailableMana() == 4_000L
                && preSt.getAvailableSource() == 334L + 100L,
            "S23a offline 35s precharge finishes 300t OPENING with exact 13,334/4,000/434 (full 400t + T1 shield)");

        // Second-flight reload after first departure (reserved==0, riftRouteLocked==true, same eye re-inserted)
        StationRecord secSt = new StationRecord(new BlockPos(802, 67, -600), UUID.randomUUID());
        secSt.phase = StationPhase.READY;
        secSt.riftRouteLocked = true;
        secSt.insertedEyeId = nether.eyeId();
        secSt.selectedTarget = nether.dimension();
        secSt.accountFe = 13_334L;
        secSt.accountMana = 4_000L;
        secSt.accountSource = 334L;
        long[] secTargets = AscensionStationService.computePeriodicEnergyTargets(secSt, nether, true);
        secSt.accountFe += Math.max(0L, secTargets[0] - secSt.getAvailableFe());
        secSt.accountMana += Math.max(0L, secTargets[1] - secSt.getAvailableMana());
        secSt.accountSource += Math.max(0L, secTargets[2] - secSt.getAvailableSource());
        AscensionStationService.tickMaintenanceAccounting(secSt, nether, false);
        check(AscensionStationService.hasFullMaintenanceBuffer(secSt, nether)
                && secSt.getAvailableFe() == 40_000L + 13_334L
                && secSt.getAvailableMana() == 12_000L + 4_000L
                && secSt.getAvailableSource() == 1_000L + 334L + maxShieldPrecharge,
            "S23a second-flight reload replenishes unreservedTrip + full 400t buffer + shield Source");

        // 23b. [P1-2] Overflow-safe warning throttle starting at small tick t=4 + real production enter/stay/leave/re-enter path
        Map<String, Long> warnTimestamps = new HashMap<>();
        check(AscensionStationService.shouldEmitThrottledWarning(warnTimestamps, "defer:s23", 4L, 40L)
                && Long.valueOf(4L).equals(warnTimestamps.get("defer:s23")),
            "S23b first warning at t=4 returns true and stores 4L");
        check(!AscensionStationService.shouldEmitThrottledWarning(warnTimestamps, "defer:s23", 5L, 40L)
                && !AscensionStationService.shouldEmitThrottledWarning(warnTimestamps, "defer:s23", 43L, 40L),
            "S23b within 40t cooldown (t=5, t=43) returns false");
        check(AscensionStationService.shouldEmitThrottledWarning(warnTimestamps, "defer:s23", 44L, 40L)
                && Long.valueOf(44L).equals(warnTimestamps.get("defer:s23")),
            "S23b after 40t cooldown (t=44) returns true and updates timestamp to 44L");

        AscensionStationService.clearHazardWarningRuntimeState();
        UUID s23Player = UUID.randomUUID();
        BlockPos s23Ctrl = new BlockPos(805, 67, -605);
        HazardWarningOutcome wEnter = AscensionStationService.evaluateHazardProximityWarning(s23Player, s23Ctrl, true, 4L, 20L);
        check(wEnter.emitActionbar() && wEnter.playSound() && wEnter.inWarningZone(),
            "S23b production evaluateHazardProximityWarning fires actionbar + sound on first entry at t=4");
        HazardWarningOutcome wStay = AscensionStationService.evaluateHazardProximityWarning(s23Player, s23Ctrl, true, 10L, 20L);
        check(!wStay.emitActionbar() && !wStay.playSound() && wStay.inWarningZone(),
            "S23b staying in 6-block zone at t=10 suppresses repeat actionbar & sound");
        HazardWarningOutcome wLeave = AscensionStationService.evaluateHazardProximityWarning(s23Player, s23Ctrl, false, 12L, 20L);
        check(!wLeave.emitActionbar() && !wLeave.playSound() && !wLeave.inWarningZone(),
            "S23b leaving 6-block zone at t=12 cleanly resets membership via production path");
        HazardWarningOutcome wReenter = AscensionStationService.evaluateHazardProximityWarning(s23Player, s23Ctrl, true, 24L, 20L);
        check(wReenter.emitActionbar() && wReenter.playSound() && wReenter.inWarningZone(),
            "S23b re-entering 6-block zone at t=24 immediately replays sound & actionbar");
        AscensionStationService.clearHazardWarningRuntimeState();

        // 23c. [P1-3] Partial chunk unload freeze clock compensation & StationRecord.lastActiveTick NBT round-trip
        long adjustedStart = AscensionStationService.computeUnloadFreezeAdjustedStartTick(100L, 156L, 450L);
        check(adjustedStart == 393L && (450L - adjustedStart) == 57L,
            "S23c unload freeze compensation shifts phaseStartTick 100 -> 393 (elapsed continues at 57t)");
        check(AscensionStationService.computeUnloadFreezeAdjustedStartTick(100L, 156L, 157L) == 100L,
            "S23c adjacent normal tick (156 -> 157) keeps phaseStartTick=100 untouched");
        StationRecord tickPersist = new StationRecord(new BlockPos(888, 67, -888), UUID.randomUUID());
        tickPersist.lastActiveTick = 987654L;
        StationRecord tickReloaded = StationRecord.fromTag(tickPersist.toTag());
        check(tickReloaded.lastActiveTick == 987654L,
            "S23c StationRecord.lastActiveTick survives toTag/fromTag NBT round-trip");

        // 23d. [P1-4] Jade READY status strictly aligns with trip + 400t buffer + shield Source gates and eye presence
        StationRecord jSt = new StationRecord(new BlockPos(900, 67, -900), UUID.randomUUID());
        jSt.phase = StationPhase.READY;
        jSt.insertedEyeId = nether.eyeId();
        jSt.selectedTarget = nether.dimension();
        // Unreserved trip shortfall case (reserved == 0, balance only covers buffer)
        jSt.accountFe = 13_334L;
        jSt.accountMana = 4_000L;
        jSt.accountSource = 334L;
        check("补足本班航费中".equals(AscensionStationService.resolveJadeStatusText(true, null, jSt, nether, false)),
            "S23d Jade READY with unreserved trip shortfall reports 补足本班航费中");

        // First-flight reserved trip + min shield Source, 399t buffer (1 FE short of 400t)
        jSt.reservedFe = 40_000L;
        jSt.reservedMana = 12_000L;
        jSt.reservedSource = 1_000L;
        jSt.accountFe = 40_000L + 13_333L; // 399t / 19.9s -> 1 FE short of full 400t buffer
        jSt.accountMana = 12_000L + 4_000L;
        jSt.accountSource = 1_000L + 334L + 100L;
        String statusShort = AscensionStationService.resolveJadeStatusText(true, null, jSt, nether, false);
        check(!AscensionStationService.hasFullMaintenanceBuffer(jSt, nether)
                && statusShort.contains("缓冲")
                && !"裂隙就绪".equals(statusShort),
            "S23d Jade READY at 399t (19.9s) with reserved trip reports 缓冲补能中 and never falsely claims 裂隙就绪");
        jSt.accountFe = 40_000L + 13_334L;
        String statusFull = AscensionStationService.resolveJadeStatusText(true, null, jSt, nether, false);
        check(AscensionStationService.hasFullMaintenanceBuffer(jSt, nether) && "裂隙就绪".equals(statusFull),
            "S23d Jade READY at full 400t + reserved trip + min shield Source reports 裂隙就绪");
        jSt.insertedEyeId = null;
        String statusNoEye = AscensionStationService.resolveJadeStatusText(true, null, jSt, nether, false);
        check("裂隙维持中 · 缺少维度之眼".equals(statusNoEye),
            "S23d Jade READY with empty eye slot reports 裂隙维持中 · 缺少维度之眼");

        // 23e. [P2-5] Rocket shield same-state heartbeat preserves serverStartTick on both server tracker and client cache
        AscensionNetwork.clearClientRocketShields();
        int testRocketId = 424242;
        BlockPos shieldOrigin = new BlockPos(100, 64, 200);
        byte southOrd = (byte) Direction.SOUTH.ordinal();
        check(AscensionFlightService.resolveRocketShieldStartTick(testRocketId, AscensionNetwork.SHIELD_STATE_IGNITED, 1000L) == 1000L
                && AscensionFlightService.resolveRocketShieldStartTick(testRocketId, AscensionNetwork.SHIELD_STATE_IGNITED, 1020L) == 1000L
                && AscensionFlightService.resolveRocketShieldStartTick(testRocketId, AscensionNetwork.SHIELD_STATE_PASSING_NORMAL, 1060L) == 1060L,
            "S23e server resolveRocketShieldStartTick preserves 1000L on same-state heartbeat and resets to 1060L on state change");
        AscensionFlightService.resolveRocketShieldStartTick(testRocketId, AscensionNetwork.SHIELD_STATE_OFF, 1080L);

        AscensionNetwork.applyClientRocketShieldSync(
            new RocketShieldSyncPayload(testRocketId, 2, AscensionNetwork.SHIELD_STATE_IGNITED, 1000L, shieldOrigin, southOrd),
            AscensionConstants.OVERWORLD_DIMENSION, 1000L
        );
        AscensionNetwork.applyClientRocketShieldSync(
            new RocketShieldSyncPayload(testRocketId, 2, AscensionNetwork.SHIELD_STATE_IGNITED, 1020L, shieldOrigin, southOrd),
            AscensionConstants.OVERWORLD_DIMENSION, 1020L
        );
        AscensionNetwork.applyClientRocketShieldSync(
            new RocketShieldSyncPayload(testRocketId, 2, AscensionNetwork.SHIELD_STATE_IGNITED, 1040L, shieldOrigin, southOrd),
            AscensionConstants.OVERWORLD_DIMENSION, 1040L
        );
        ClientRocketShieldState hbState = AscensionNetwork.CLIENT_ROCKET_SHIELDS.get(testRocketId);
        check(hbState != null && hbState.payload().serverStartTick() == 1000L
                && hbState.payload().shieldState() == AscensionNetwork.SHIELD_STATE_IGNITED,
            "S23e client cache keeps serverStartTick=1000L across 1020L/1040L same-state heartbeats");

        AscensionNetwork.applyClientRocketShieldSync(
            new RocketShieldSyncPayload(testRocketId, 2, AscensionNetwork.SHIELD_STATE_PASSING_NORMAL, 1060L, shieldOrigin, southOrd),
            AscensionConstants.OVERWORLD_DIMENSION, 1060L
        );
        ClientRocketShieldState passState = AscensionNetwork.CLIENT_ROCKET_SHIELDS.get(testRocketId);
        check(passState != null && passState.payload().serverStartTick() == 1060L
                && passState.payload().shieldState() == AscensionNetwork.SHIELD_STATE_PASSING_NORMAL,
            "S23e client cache updates serverStartTick to 1060L on state transition to PASSING_NORMAL");

        AscensionNetwork.applyClientRocketShieldSync(
            new RocketShieldSyncPayload(testRocketId, 2, AscensionNetwork.SHIELD_STATE_OFF, 1080L, shieldOrigin, southOrd),
            AscensionConstants.OVERWORLD_DIMENSION, 1080L
        );
        check(!AscensionNetwork.CLIENT_ROCKET_SHIELDS.containsKey(testRocketId),
            "S23e client cache removes rocket shield entry on SHIELD_STATE_OFF");
    }

    // -------------------------------------------------------------------------
    // Suite 24: 0.19.2 Audit Rework Closure (2xP1 + 2xP2)
    // -------------------------------------------------------------------------
    private static void runSuite24Audit0191ReworkFourFixesRegression() {
        System.out.println("[Suite 24] 0.19.2 Audit Rework Closure (Chunk Range + Launch Readiness + Floor Sec + Composite Warn)...");

        // 24a. [P1-1] Blueprint-derived chunk keys: NORTH (16228,130,16038) includes lz=25 chunk (1014,1001) & zero opposite-side over-inclusion
        BlueprintData bp = AscensionGeometry.getBlueprint();
        BlockPos northCtrl = new BlockPos(16228, 130, 16038);
        BlockPos northOrigin = AscensionGeometry.originFromController(northCtrl, Direction.NORTH);
        check(northOrigin.equals(new BlockPos(16228, 127, 16056)),
            "S24a NORTH controller (16228,130,16038) resolves exact origin (16228,127,16056)");
        long lz25Chunk = ChunkPos.asLong(1014, 1001);
        Set<Long> northOuterChunks = AscensionStationService.computeRequiredChunkKeys(northCtrl, Direction.NORTH, Stage.OUTER, null);
        Set<Long> northInnerChunks = AscensionStationService.computeRequiredChunkKeys(northCtrl, Direction.NORTH, Stage.INNER, null);
        check(northOuterChunks.contains(lz25Chunk) && northInnerChunks.contains(lz25Chunk),
            "S24a NORTH OUTER and INNER both include lz=25 world z=16031 chunk (1014,1001)");
        check(!northOuterChunks.contains(ChunkPos.asLong(1014, 1000)) && !northInnerChunks.contains(ChunkPos.asLong(1014, 1000)),
            "S24a NORTH OUTER and INNER do not over-include chunk (1014,1000) past lz=25");

        // Exact opposite-side boundary checks:
        // INNER minLz=-8: ctrlZ=16037 -> originZ=16055 -> lz=-8 is z=16063 (cz=1003), lz=-9 is z=16064 (cz=1004, MUST NOT be included)
        Set<Long> innerOppCheck = AscensionStationService.computeRequiredChunkKeys(
            new BlockPos(16228, 130, 16037), Direction.NORTH, Stage.INNER, null
        );
        check(innerOppCheck.contains(ChunkPos.asLong(1014, 1003))
                && !innerOppCheck.contains(ChunkPos.asLong(1014, 1004)),
            "S24a NORTH INNER opposite boundary stops at lz=-8 (cz=1003) and excludes lz=-9 (cz=1004)");
        // OUTER minLz=-22: ctrlZ=16039 -> originZ=16057 -> lz=-22 is z=16079 (cz=1004), lz=-23 is z=16080 (cz=1005, MUST NOT be included)
        Set<Long> outerOppCheck = AscensionStationService.computeRequiredChunkKeys(
            new BlockPos(16228, 130, 16039), Direction.NORTH, Stage.OUTER, null
        );
        check(outerOppCheck.contains(ChunkPos.asLong(1014, 1004))
                && !outerOppCheck.contains(ChunkPos.asLong(1014, 1005)),
            "S24a NORTH OUTER opposite boundary stops at lz=-22 (cz=1004) and excludes lz=-23 (cz=1005)");

        // Exhaustive 4 facings x (INNER, OUTER): 100% of solidVoxels (incl. P), forcedAirVoxels, 9 launchpad tiles & claimed hatches covered
        BlockPos testCtrl = new BlockPos(512, 80, -768);
        for (Direction facing : HORIZONTAL_FACINGS) {
            BlockPos testOrigin = AscensionGeometry.originFromController(testCtrl, facing);
            BlockPos extraHatch = testCtrl.offset(35, 0, -25);
            List<Long> claimed = List.of(extraHatch.asLong());
            for (Stage stage : new Stage[]{Stage.INNER, Stage.OUTER}) {
                StageBlueprint sbp = bp.stage(stage);
                Set<Long> req = AscensionStationService.computeRequiredChunkKeys(testCtrl, facing, stage, claimed);
                check(req.contains(ChunkPos.asLong(testCtrl.getX() >> 4, testCtrl.getZ() >> 4))
                        && req.contains(ChunkPos.asLong(extraHatch.getX() >> 4, extraHatch.getZ() >> 4)),
                    "S24a facing=" + facing + " stage=" + stage + " includes controller & claimed hatch chunks");
                for (LocalVoxel v : sbp.solidVoxels()) {
                    BlockPos wp = AscensionGeometry.localToWorld(testOrigin, v.lx(), v.ly(), v.lz(), facing);
                    check(req.contains(ChunkPos.asLong(wp.getX() >> 4, wp.getZ() >> 4)),
                        "S24a facing=" + facing + " stage=" + stage + " covers solid voxel " + wp);
                }
                for (LocalVoxel v : sbp.forcedAirVoxels()) {
                    BlockPos wp = AscensionGeometry.localToWorld(testOrigin, v.lx(), v.ly(), v.lz(), facing);
                    check(req.contains(ChunkPos.asLong(wp.getX() >> 4, wp.getZ() >> 4)),
                        "S24a facing=" + facing + " stage=" + stage + " covers forcedAir voxel " + wp);
                }
                for (LocalVoxel v : sbp.launchPadVoxels()) {
                    BlockPos wp = AscensionGeometry.localToWorld(testOrigin, v.lx(), v.ly(), v.lz(), facing);
                    check(req.contains(ChunkPos.asLong(wp.getX() >> 4, wp.getZ() >> 4)),
                        "S24a facing=" + facing + " stage=" + stage + " covers launchpad tile " + wp);
                }
            }
        }

        // 24b. [P1-2] Second-flight unified LaunchEnergyReadiness + Jade status consistency
        RouteSpec nether = AscensionConstants.ROUTES.get(0);
        StationRecord s24St = new StationRecord(new BlockPos(910, 67, -910), UUID.randomUUID());
        s24St.phase = StationPhase.READY;
        s24St.riftRouteLocked = true;
        s24St.selectedTarget = nether.dimension();
        s24St.insertedEyeId = nether.eyeId();
        s24St.reservedFe = 0L;
        s24St.reservedMana = 0L;
        s24St.reservedSource = 0L;
        s24St.accountFe = 14_334L;
        s24St.accountMana = 4_500L;
        s24St.accountSource = 470L;

        LaunchEnergyReadiness rShortTrip = AscensionStationService.evaluateLaunchEnergyReadiness(s24St, nether, 1);
        check(!rShortTrip.hasUnreservedTrip() && !rShortTrip.isReadyToLaunch(),
            "S24b second-flight 14,334/4,500/470 with reserved=0 fails hasUnreservedTrip & isReadyToLaunch");
        check("补足本班航费中".equals(AscensionStationService.resolveJadeStatusText(true, null, s24St, nether, false)),
            "S24b Jade status reports 补足本班航费中 (never 裂隙就绪) when second-flight trip energy is short");

        // Trip + full 400t buffer present, but missing 100 Source shield activation
        s24St.accountFe = 53_334L;
        s24St.accountMana = 16_000L;
        s24St.accountSource = 1_334L;
        LaunchEnergyReadiness rShortShield = AscensionStationService.evaluateLaunchEnergyReadiness(s24St, nether, 1);
        check(rShortShield.hasUnreservedTrip()
                && rShortShield.hasFullBuffer()
                && !rShortShield.hasMinShieldSource()
                && !rShortShield.isReadyToLaunch(),
            "S24b 53,334/16,000/1,334 satisfies trip+400t buffer but fails hasMinShieldSource");
        check("补足护盾魔源中".equals(AscensionStationService.resolveJadeStatusText(true, null, s24St, nether, false)),
            "S24b Jade status reports 补足护盾魔源中 when only shield Source is missing");

        // Add T1 shield Source (100): ready for T1, still NOT ready for T4 (needs 16,000)
        s24St.accountSource = 1_434L;
        LaunchEnergyReadiness rT1Ready = AscensionStationService.evaluateLaunchEnergyReadiness(s24St, nether, 1);
        LaunchEnergyReadiness rT4Short = AscensionStationService.evaluateLaunchEnergyReadiness(s24St, nether, 4);
        check(rT1Ready.isReadyToLaunch()
                && "裂隙就绪".equals(AscensionStationService.resolveJadeStatusText(true, null, s24St, nether, false)),
            "S24b 53,334/16,000/1,434 passes T1 isReadyToLaunch and Jade reports 裂隙就绪");
        check(rT4Short.hasUnreservedTrip()
                && rT4Short.hasFullBuffer()
                && !rT4Short.hasMinShieldSource()
                && !rT4Short.isReadyToLaunch()
                && rT4Short.minShieldSource() == 16_000L,
            "S24b same station still rejects T4 rocket needing 16,000 shield Source");

        // 24c. [P2-3] Floored 0.1s buffer formatting & frozen/deferred Jade status
        check(Float.compare(AscensionStationService.floorBufferSecondsTenth(399), 19.9f) == 0
                && "19.9s".equals(AscensionStationService.formatBufferSecondsFloor(399)),
            "S24c 399t floors strictly to 19.9f / 19.9s (never rounds up to 20.0s)");
        check(Float.compare(AscensionStationService.floorBufferSecondsTenth(400), 20.0f) == 0
                && "20.0s".equals(AscensionStationService.formatBufferSecondsFloor(400)),
            "S24c 400t equals exact 20.0f / 20.0s");
        check(Float.compare(AscensionStationService.floorBufferSecondsTenth(1), 0.0f) == 0
                && "0.0s".equals(AscensionStationService.formatBufferSecondsFloor(0)),
            "S24c 1t floors to 0.0f and 0t formats as 0.0s");
        check("等待区块加载".equals(AscensionStationService.resolveJadeStatusText(true, null, s24St, nether, false, true, false)),
            "S24c frozenByUnload reports 等待区块加载");
        check("等待附近玩家离开".equals(AscensionStationService.resolveJadeStatusText(true, null, s24St, nether, false, false, true)),
            "S24c deferredResumeForPlayer reports 等待附近玩家离开");

        // 24d. [P2-4] Composite (playerUuid, ctrlPos) production hazard proximity warning path
        AscensionStationService.clearHazardWarningRuntimeState();
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        BlockPos station1 = new BlockPos(1000, 67, -1000);
        BlockPos station2 = new BlockPos(1100, 67, -1000);

        HazardWarningOutcome a1Enter = AscensionStationService.evaluateHazardProximityWarning(playerA, station1, true, 4L, 20L);
        check(a1Enter.emitActionbar() && a1Enter.playSound() && a1Enter.inWarningZone(),
            "S24d PlayerA enters Station1 at t=4 -> emitActionbar=true, playSound=true");
        HazardWarningOutcome a1Stay = AscensionStationService.evaluateHazardProximityWarning(playerA, station1, true, 10L, 20L);
        check(!a1Stay.emitActionbar() && !a1Stay.playSound() && a1Stay.inWarningZone(),
            "S24d PlayerA stays at Station1 at t=10 -> emitActionbar=false, playSound=false");

        // Player B at same Station 1 at t=6 is NOT masked by Player A
        HazardWarningOutcome b1Enter = AscensionStationService.evaluateHazardProximityWarning(playerB, station1, true, 6L, 20L);
        check(b1Enter.emitActionbar() && b1Enter.playSound() && b1Enter.inWarningZone(),
            "S24d PlayerB enters same Station1 at t=6 -> independent emitActionbar=true, playSound=true");

        // Player A at different Station 2 at t=6 does NOT cross-talk with Station 1
        HazardWarningOutcome a2Enter = AscensionStationService.evaluateHazardProximityWarning(playerA, station2, true, 6L, 20L);
        check(a2Enter.emitActionbar() && a2Enter.playSound() && a2Enter.inWarningZone(),
            "S24d PlayerA enters different Station2 at t=6 -> independent emitActionbar=true, playSound=true");

        // Player A leaves Station 1 at t=12 -> re-enters at t=14 -> sound immediately replays without manual map removal
        HazardWarningOutcome a1Leave = AscensionStationService.evaluateHazardProximityWarning(playerA, station1, false, 12L, 20L);
        check(!a1Leave.emitActionbar() && !a1Leave.playSound() && !a1Leave.inWarningZone(),
            "S24d PlayerA leaves Station1 at t=12 -> false, false");
        HazardWarningOutcome a1Reenter = AscensionStationService.evaluateHazardProximityWarning(playerA, station1, true, 14L, 20L);
        check(a1Reenter.playSound() && a1Reenter.inWarningZone(),
            "S24d PlayerA re-enters Station1 at t=14 -> playSound=true via real production exit/re-entry");
        AscensionStationService.clearHazardWarningRuntimeState();
    }

    // -------------------------------------------------------------------------
    // Suite 25: 0.19.3 Final Closure (Real Maintenance Buffer Telemetry + Isolated Defer Cooldown)
    // -------------------------------------------------------------------------
    private static void runSuite25Audit0192FinalClosureRegression() {
        System.out.println("[Suite 25] 0.19.3 Final Closure (Real Maintenance Buffer + Isolated Defer Cooldown)...");

        // 25a. [P1] Nether READY second-flight unreserved outage (14,334 / 4,500 / 470):
        //      real maintenance buffer stays 400t (20.0s, instab=0) before & after eye reload, then decays smoothly to 0 -> collapse
        RouteSpec nether = AscensionConstants.ROUTES.get(0);
        StationRecord st = new StationRecord(new BlockPos(1200, 67, -1200), UUID.randomUUID());
        st.phase = StationPhase.READY;
        st.riftRouteLocked = true;
        st.selectedTarget = nether.dimension();
        st.insertedEyeId = null;
        st.reservedFe = 0L;
        st.reservedMana = 0L;
        st.reservedSource = 0L;
        st.accountFe = 14_334L;
        st.accountMana = 4_500L;
        st.accountSource = 470L;

        int bufEmptyEye = AscensionStationService.computeEquivalentBufferTicks(st, nether);
        byte instabEmptyEye = AscensionStationService.computeInstabilityLevel(st.phase, bufEmptyEye);
        String msgEmptyEye = AscensionStationService.formatReadyRiftStatusMessage(st, nether);
        check(bufEmptyEye == 400
                && Float.compare(AscensionStationService.floorBufferSecondsTenth(bufEmptyEye), 20.0f) == 0
                && instabEmptyEye == AscensionNetwork.INSTABILITY_NORMAL
                && "裂隙维持中 · 缺少维度之眼".equals(AscensionStationService.resolveJadeStatusText(true, null, st, nether, false))
                && msgEmptyEye.contains("维持缓冲 20.0s"),
            "S25a empty-eye READY with 14,334/4,500/470 shows 20.0s real maintenance buffer & instab=0");

        // Re-insert Eye of the Molten Core: Jade status switches to 补足本班航费中 while maintenance buffer stays 20.0s / instab=0
        st.insertedEyeId = nether.eyeId();
        int bufAfterReload = AscensionStationService.computeEquivalentBufferTicks(st, nether);
        byte instabAfterReload = AscensionStationService.computeInstabilityLevel(st.phase, bufAfterReload);
        String msgAfterReload = AscensionStationService.formatReadyRiftStatusMessage(st, nether);
        check(bufAfterReload == 400
                && Float.compare(AscensionStationService.floorBufferSecondsTenth(bufAfterReload), 20.0f) == 0
                && instabAfterReload == AscensionNetwork.INSTABILITY_NORMAL
                && "补足本班航费中".equals(AscensionStationService.resolveJadeStatusText(true, null, st, nether, false))
                && msgAfterReload.contains("维持缓冲 20.0s")
                && msgAfterReload.contains("待补足本班航费"),
            "S25a after eye reload, status=补足本班航费中 while Jade & right-click both report real 20.0s buffer & instab=0");

        // Drain with 0 external supply until collapse: verify monotonic decay crossing 380 / 320 / 230 / 30 / 0
        int[] checkpoints = {380, 320, 230, 30, 0};
        boolean[] seenCheckpoint = new boolean[checkpoints.length];
        int prevBuf = bufAfterReload;
        boolean collapsed = false;
        for (int step = 1; step <= 600; step++) {
            MaintenanceTickResult tr = AscensionStationService.tickMaintenanceAccounting(st, nether, false);
            int curBuf = AscensionStationService.computeEquivalentBufferTicks(st, nether);
            check(curBuf <= prevBuf, "S25a real maintenance buffer monotonically non-increasing during outage (step=" + step + ")");
            prevBuf = curBuf;
            String expectedBufText = AscensionStationService.formatBufferSecondsFloor(curBuf);
            String clickMsg = AscensionStationService.formatReadyRiftStatusMessage(st, nether);
            check(clickMsg.contains("维持缓冲 " + expectedBufText),
                "S25a right-click buffer text matches floored real buffer " + expectedBufText + " at step " + step);
            for (int ci = 0; ci < checkpoints.length; ci++) {
                if (curBuf == checkpoints[ci]) {
                    seenCheckpoint[ci] = true;
                }
            }
            if (tr.enteredCollapsing()) {
                collapsed = true;
                check(curBuf == 0 && tr.instabilityLevel() == AscensionNetwork.INSTABILITY_COLLAPSING,
                    "S25a outage reaches COLLAPSING cleanly at 0 buffer ticks (step=" + step + ")");
                break;
            }
        }
        check(collapsed, "S25a sustained outage eventually triggers COLLAPSING");
        for (int ci = 0; ci < checkpoints.length; ci++) {
            check(seenCheckpoint[ci], "S25a real buffer passed through exact checkpoint " + checkpoints[ci] + "t");
        }

        // First-flight reserved trip with 399t buffer still reports 19.9s & 缓冲补能中 consistently
        StationRecord firstSt = new StationRecord(new BlockPos(1201, 67, -1200), UUID.randomUUID());
        firstSt.phase = StationPhase.READY;
        firstSt.insertedEyeId = nether.eyeId();
        firstSt.selectedTarget = nether.dimension();
        firstSt.reservedFe = 40_000L;
        firstSt.reservedMana = 12_000L;
        firstSt.reservedSource = 1_000L;
        firstSt.accountFe = 40_000L + 13_333L; // 399t
        firstSt.accountMana = 12_000L + 4_000L;
        firstSt.accountSource = 1_000L + 334L + 100L;
        int firstBuf = AscensionStationService.computeEquivalentBufferTicks(firstSt, nether);
        String firstClickMsg = AscensionStationService.formatReadyRiftStatusMessage(firstSt, nether);
        check(firstBuf == 399
                && Float.compare(AscensionStationService.floorBufferSecondsTenth(firstBuf), 19.9f) == 0
                && "缓冲补能中".equals(AscensionStationService.resolveJadeStatusText(true, null, firstSt, nether, false))
                && firstClickMsg.contains("维持缓冲 19.9s"),
            "S25a first-flight reserved 399t reports 19.9s & 缓冲补能中 consistently");

        // 25b. [P2] Full CHARGING tick loop t=41..105: clearStationHazardTracking never resets DEFER_WARN_TICKS
        AscensionStationService.clearHazardWarningRuntimeState();
        UUID deferPlayer = UUID.randomUUID();
        BlockPos deferCtrl = new BlockPos(1250, 67, -1250);
        List<Long> firedTicks = new ArrayList<>();
        for (long t = 41L; t <= 105L; t++) {
            if (AscensionStationService.shouldEmitDeferWarning(deferPlayer, deferCtrl, t, 60L)) {
                firedTicks.add(t);
            }
            // Mirrors onServerTickPost non-open phase cleanup running at the end of every CHARGING tick
            AscensionStationService.clearStationHazardTracking(deferCtrl);
        }
        check(firedTicks.equals(List.of(41L, 101L)),
            "S25b 65 CHARGING ticks (t=41..105) emit defer warning exactly twice at [41, 101], got " + firedTicks);

        // Station teardown (clearStationDeferWarnings) resets defer cooldown immediately
        AscensionStationService.clearStationDeferWarnings(deferCtrl);
        check(AscensionStationService.shouldEmitDeferWarning(deferPlayer, deferCtrl, 106L, 60L),
            "S25b clearStationDeferWarnings on station teardown allows fresh defer warning at t=106");

        // Full runtime state reset (server stop) resets defer cooldown immediately
        AscensionStationService.clearHazardWarningRuntimeState();
        check(AscensionStationService.shouldEmitDeferWarning(deferPlayer, deferCtrl, 107L, 60L),
            "S25b clearHazardWarningRuntimeState on server stop allows fresh defer warning at t=107");
        AscensionStationService.clearHazardWarningRuntimeState();
    }

    // -------------------------------------------------------------------------
    // Suite 26: 0.19.4 End Portal Void + 7 Space Overlays + 5 Block Planets + Unordered Altar Multiset
    // -------------------------------------------------------------------------
    private static void runSuite26V0194UnorderedAltarAndRiftLayersRegression() {
        System.out.println("[Suite 26] 0.19.4 Unordered 8-Pedestal Multiset & Multi-Layer Rift/Planet Renderer...");

        // 26a. Unordered multiset matching & uniqueness across all 9 front-altar recipes
        check(AscensionConstants.ALL_ALTAR_RECIPES.size() == 9,
            "S26a ALL_ALTAR_RECIPES contains all 9 front-altar recipes (7 eyes + 2 NeoVitae)");
        Set<String> multisetKeys = new HashSet<>();
        for (EyeRecipe rec : AscensionConstants.ALL_ALTAR_RECIPES) {
            List<String> expected = rec.clockwiseRing();
            check(expected.size() == 8, "S26a recipe " + rec.recipeId() + " has 8 ring items");

            List<String> sortedKeyList = new ArrayList<>(expected);
            Collections.sort(sortedKeyList);
            String sig = rec.centerItemId() + "||" + String.join(",", sortedKeyList);
            check(multisetKeys.add(sig),
                "S26a unordered multiset signature unique for recipe " + rec.recipeId());

            // Exact reversed ring matches
            List<String> reversed = new ArrayList<>(expected);
            Collections.reverse(reversed);
            check(AscensionConstants.matchesUnorderedRing(expected, reversed),
                "S26a matchesUnorderedRing accepts reversed ring for " + rec.recipeId());
            EyeRecipe revMatched = AscensionConstants.matchAltarRecipe(
                rec.centerItemId(), reversed, rec.requiredStage(), rec.requiresBloodAltarT4()
            );
            check(revMatched == rec,
                "S26a matchAltarRecipe matches exact recipe " + rec.recipeId() + " on reversed ring");

            // Arbitrary shuffled permutation matches (rotate by 3 + pair swaps)
            List<String> shuffled = new ArrayList<>(expected);
            Collections.rotate(shuffled, 3);
            Collections.swap(shuffled, 0, 5);
            Collections.swap(shuffled, 2, 7);
            check(AscensionConstants.matchesUnorderedRing(expected, shuffled),
                "S26a matchesUnorderedRing accepts shuffled permutation for " + rec.recipeId());
            EyeRecipe shufMatched = AscensionConstants.matchAltarRecipe(
                rec.centerItemId(), shuffled, rec.requiredStage(), rec.requiresBloodAltarT4()
            );
            check(shufMatched == rec,
                "S26a matchAltarRecipe matches exact recipe " + rec.recipeId() + " on shuffled ring");

            // Missing item (length 7) strictly rejected
            List<String> missingOne = new ArrayList<>(expected.subList(0, 7));
            check(!AscensionConstants.matchesUnorderedRing(expected, missingOne),
                "S26a matchesUnorderedRing rejects length-7 ring for " + rec.recipeId());
            check(AscensionConstants.matchAltarRecipe(
                    rec.centerItemId(), missingOne, rec.requiredStage(), rec.requiresBloodAltarT4()) == null,
                "S26a matchAltarRecipe rejects missing item for " + rec.recipeId());

            // Substituted wrong item strictly rejected
            List<String> wrongItem = new ArrayList<>(expected);
            wrongItem.set(3, "minecraft:dirt");
            check(!AscensionConstants.matchesUnorderedRing(expected, wrongItem),
                "S26a matchesUnorderedRing rejects substituted item for " + rec.recipeId());
            check(AscensionConstants.matchAltarRecipe(
                    rec.centerItemId(), wrongItem, rec.requiredStage(), rec.requiresBloodAltarT4()) == null,
                "S26a matchAltarRecipe rejects substituted item for " + rec.recipeId());
        }

        // 26b. 0.19.4 Multi-layer rift breakdown: Pass 1A End Portal Void, Pass 1B 7 Space Overlays, Pass 1C 5 Block Planets
        DimensionalRiftSpec spec = DimensionalRiftSpec.loadEmbedded();
        for (int routeIdx = 0; routeIdx < 7; routeIdx++) {
            LayerBreakdown readyLod0 = DimensionalRiftRenderer.dryRunLayerBreakdown(
                spec, routeIdx, 0, 2.5, Stage.OUTER, StationPhase.READY, false
            );
            LayerBreakdown readyLod2 = DimensionalRiftRenderer.dryRunLayerBreakdown(
                spec, routeIdx, 2, 2.5, Stage.OUTER, StationPhase.READY, false
            );
            LayerBreakdown readyMinimal = DimensionalRiftRenderer.dryRunLayerBreakdown(
                spec, routeIdx, 0, 2.5, Stage.OUTER, StationPhase.READY, true
            );
            check(readyLod0.poseStackBalanced() && readyLod2.poseStackBalanced() && readyMinimal.poseStackBalanced(),
                "S26b route " + routeIdx + " PoseStack balanced across LOD0/LOD2/minimal");
            check(readyLod0.voidPortalVertices() > 0 && readyLod0.spaceOverlayVertices() > 0,
                "S26b route " + routeIdx + " READY emits non-zero End Portal void & space overlay vertices");

            if (routeIdx <= 1) {
                check(readyLod0.planetVertices() == 0 && readyLod2.planetVertices() == 0 && readyMinimal.planetVertices() == 0,
                    "S26b Nether/End route " + routeIdx + " emits 0 planet vertices in READY");
            } else {
                check(readyLod0.planetVertices() > 0 && (readyLod0.planetVertices() % 4) == 0
                        && readyLod2.planetVertices() > 0 && (readyLod2.planetVertices() % 4) == 0
                        && readyMinimal.planetVertices() > 0 && (readyMinimal.planetVertices() % 4) == 0,
                    "S26b planet route " + routeIdx + " emits quad-aligned clipped planet vertices in READY (LOD0/LOD2/minimal)");
            }

            // Closed / un-opened / stitched-zero states must emit 0 planet vertices (no leftover floating planet)
            LayerBreakdown bIdle = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 1.0, Stage.OUTER, StationPhase.IDLE, false);
            LayerBreakdown bEye = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 1.0, Stage.OUTER, StationPhase.EYE_LOADED, false);
            LayerBreakdown bChg = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 1.0, Stage.OUTER, StationPhase.CHARGING, false);
            LayerBreakdown bOpenEarly = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 1.0, Stage.OUTER, StationPhase.OPENING, false);
            LayerBreakdown bCloseEnd = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 4.5, Stage.OUTER, StationPhase.CLOSING, false);
            LayerBreakdown bCollapseEnd = DimensionalRiftRenderer.dryRunLayerBreakdown(spec, routeIdx, 0, 0.9, Stage.OUTER, StationPhase.COLLAPSING, false);
            check(bIdle.planetVertices() == 0 && bIdle.poseStackBalanced()
                    && bEye.planetVertices() == 0 && bEye.poseStackBalanced()
                    && bChg.planetVertices() == 0 && bChg.poseStackBalanced()
                    && bOpenEarly.planetVertices() == 0 && bOpenEarly.poseStackBalanced()
                    && bCloseEnd.planetVertices() == 0 && bCloseEnd.poseStackBalanced()
                    && bCollapseEnd.planetVertices() == 0 && bCollapseEnd.poseStackBalanced(),
                "S26b route " + routeIdx + " closed/un-opened/stitched-zero states emit 0 planet vertices with balanced PoseStack");
        }

        // 26d. 0.19.5 Audit P2: Phase-independent continuous animTimeSec continuity & large-gameTime precision
        double bigTime0 = 20_000_000.0 / 20.0;
        double bigTime1 = 20_000_001.0 / 20.0;
        float bigSpin0 = DimensionalRiftRenderer.computePlanetSpinRadians(bigTime0);
        float bigSpin1 = DimensionalRiftRenderer.computePlanetSpinRadians(bigTime1);
        double bigBob0 = DimensionalRiftRenderer.computePlanetBobOffsetY(bigTime0);
        double bigBob1 = DimensionalRiftRenderer.computePlanetBobOffsetY(bigTime1);
        double bigDrift0 = DimensionalRiftRenderer.wrapUnitDrift(bigTime0, 0.016);
        double bigDrift1 = DimensionalRiftRenderer.wrapUnitDrift(bigTime1, 0.016);
        double bigSpinDeltaDeg = shortestAngleDegDiff(Math.toDegrees(bigSpin0), Math.toDegrees(bigSpin1));
        check(Float.isFinite(bigSpin0) && Float.isFinite(bigSpin1)
                && bigSpin0 >= 0.0f && bigSpin0 < (float) (Math.PI * 2.0 + 1e-4)
                && bigSpinDeltaDeg >= 0.9 && bigSpinDeltaDeg <= 1.1,
            "S26d computePlanetSpinRadians smooth at gameTime=20,000,000 (delta=" + bigSpinDeltaDeg + " deg/tick)");
        check(Double.isFinite(bigBob0) && Double.isFinite(bigBob1)
                && Math.abs(bigBob0) <= 0.1801 && Math.abs(bigBob1 - bigBob0) < 0.02,
            "S26d computePlanetBobOffsetY finite & smooth at gameTime=20,000,000");
        check(Double.isFinite(bigDrift0) && Double.isFinite(bigDrift1)
                && bigDrift0 >= 0.0 && bigDrift0 < 1.0
                && periodicUnitDiff(bigDrift0, bigDrift1) < 0.005,
            "S26d wrapUnitDrift finite & smooth at gameTime=20,000,000");

        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos ctrl = new BlockPos(0, 67, 18);
        StationPhase[][] phasePairs = {
            {StationPhase.OPENING, StationPhase.READY},
            {StationPhase.READY, StationPhase.IGNITED_LOCKED},
            {StationPhase.READY, StationPhase.CLOSING}
        };
        double[][] gameTimes = {
            {1299.0, 1300.0},
            {1499.0, 1500.0},
            {1599.0, 1600.0}
        };
        long[][] startTicks = {
            {1000L, 1300L},
            {1300L, 1500L},
            {1300L, 1600L}
        };
        int[] continuityRoutes = {0, 2}; // Nether (0) and Moon (2)
        try (ByteBufferBuilder shared = new ByteBufferBuilder(4096)) {
            for (int rIdx : continuityRoutes) {
                for (int tc = 0; tc < phasePairs.length; tc++) {
                    RiftSyncPayload pA = new RiftSyncPayload(
                        ctrl, origin, (byte) Direction.SOUTH.ordinal(), true, true, rIdx,
                        (byte) Stage.OUTER.ordinal(), (byte) phasePairs[tc][0].ordinal(),
                        startTicks[tc][0], 0x51A7E11L + rIdx, 1.0f, 1.0f, 1.0f, 20.0f, (byte) 0, false
                    );
                    RiftSyncPayload pB = new RiftSyncPayload(
                        ctrl, origin, (byte) Direction.SOUTH.ordinal(), true, true, rIdx,
                        (byte) Stage.OUTER.ordinal(), (byte) phasePairs[tc][1].ordinal(),
                        startTicks[tc][1], 0x51A7E11L + rIdx, 1.0f, 1.0f, 1.0f, 20.0f, (byte) 0, false
                    );
                    CapturingBufferSource capA = new CapturingBufferSource(shared);
                    CapturingBufferSource capB = new CapturingBufferSource(shared);
                    PoseStack psA = new PoseStack();
                    PoseStack psB = new PoseStack();
                    DryRunReport repA = DimensionalRiftRenderer.renderSingleRiftForTest(psA, capA, spec, pA, gameTimes[tc][0], 0.0f, 0, false);
                    DryRunReport repB = DimensionalRiftRenderer.renderSingleRiftForTest(psB, capB, spec, pB, gameTimes[tc][1], 0.0f, 0, false);
                    String tag = "S26d route=" + rIdx + " " + phasePairs[tc][0] + "->" + phasePairs[tc][1];
                    check(repA.poseStackBalanced() && psA.clear() && repB.poseStackBalanced() && psB.clear(),
                        tag + " PoseStack balanced");

                    // Space overlay UV continuity (mod 1.0 delta < 0.005)
                    RenderType overlayRt = DimensionalRiftRenderer.RIFT_SPACE_OVERLAY_TYPES[rIdx];
                    CapturingVertexConsumer ovA = capA.captured.get(overlayRt);
                    CapturingVertexConsumer ovB = capB.captured.get(overlayRt);
                    check(ovA != null && ovB != null && !ovA.uvs.isEmpty() && !ovB.uvs.isEmpty(),
                        tag + " captured non-empty space overlay UVs");
                    double du = periodicUnitDiff(ovA.uvs.get(0)[0], ovB.uvs.get(0)[0]);
                    double dv = periodicUnitDiff(ovA.uvs.get(0)[1], ovB.uvs.get(0)[1]);
                    check(du < 0.005 && dv < 0.005,
                        tag + " space overlay UV continuous across serverStartTick reset (du=" + du + ", dv=" + dv + ")");

                    // Moon (routeIndex=2): verify projected 3D planet centroid continuity across phase transitions
                    if (rIdx == 2) {
                        CapturingVertexConsumer plA = capA.captured.get(DimensionalRiftRenderer.RIFT_PLANET_TYPES[0]);
                        CapturingVertexConsumer plB = capB.captured.get(DimensionalRiftRenderer.RIFT_PLANET_TYPES[0]);
                        check(plA != null && plB != null
                                && !plA.positions.isEmpty() && (plA.positions.size() % 4) == 0
                                && !plB.positions.isEmpty() && (plB.positions.size() % 4) == 0,
                            tag + " captured quad-aligned projected Moon planet vertices before & after transition");
                        double[] cA = computeDegenerateQuadAreaCentroid(plA.positions);
                        double[] cB = computeDegenerateQuadAreaCentroid(plB.positions);
                        double distShift = Math.sqrt(
                            (cB[0] - cA[0]) * (cB[0] - cA[0])
                            + (cB[1] - cA[1]) * (cB[1] - cA[1])
                            + (cB[2] - cA[2]) * (cB[2] - cA[2])
                        );
                        check(distShift < 0.06,
                            tag + " projected Moon planet centroid continuous across transition (shift=" + distShift + ")");
                    }
                }
            }
        }

        // 26e. 0.19.6 Portal-window strict 72-column clipping + multi-viewpoint 3D parallax + double-sided + grazing guard
        List<RiftColumnQuad> readyCols = AscensionGeometry.buildActiveRiftSurfaceColumns(
            StationPhase.READY, 300.0, 1.0, 1.0
        );
        Vec3 camBelow = new Vec3(0.0, 4.0, 0.0);
        Vec3 camOblique = new Vec3(6.0, 4.0, 4.0);
        Vec3 camAbove = new Vec3(0.0, 42.0, 0.0);
        Vec3 camSide = new Vec3(16.0, 12.0, 7.0);
        Vec3[] testCams = {camBelow, camOblique, camAbove, camSide};
        String[] camNames = {"below", "oblique", "above", "side"};

        try (ByteBufferBuilder shared = new ByteBufferBuilder(8192)) {
            for (int rIdx = 2; rIdx <= 6; rIdx++) {
                int pIdx = rIdx - 2;
                RiftSyncPayload readyPayload = new RiftSyncPayload(
                    ctrl, origin, (byte) Direction.SOUTH.ordinal(), true, true, rIdx,
                    (byte) Stage.OUTER.ordinal(), (byte) StationPhase.READY.ordinal(),
                    1000L, 0x51A7E11L + rIdx, 1.0f, 1.0f, 1.0f, 20.0f, (byte) 0, false
                );

                double[] belowCentroidLocal = null;
                double[] obliqueCentroidLocal = null;

                for (int ci = 0; ci < testCams.length; ci++) {
                    Vec3 cam = testCams[ci];
                    CapturingBufferSource cap = new CapturingBufferSource(shared);
                    PoseStack ps = new PoseStack();
                    DryRunReport rep = DimensionalRiftRenderer.renderSingleRiftForTest(
                        ps, cap, spec, readyPayload, 1400.0, 0.0f, 0, false, cam
                    );
                    String tag = "S26e route=" + rIdx + " cam=" + camNames[ci];
                    check(rep.poseStackBalanced() && ps.clear(), tag + " PoseStack balanced");

                    CapturingVertexConsumer pl = cap.captured.get(DimensionalRiftRenderer.RIFT_PLANET_TYPES[pIdx]);
                    check(pl != null && !pl.positions.isEmpty() && (pl.positions.size() % 4) == 0,
                        tag + " emits non-zero quad-aligned clipped planet vertices (" + (pl != null ? pl.positions.size() : 0) + ")");

                    // Hard guarantee: EVERY output vertex (lx, ly, lz) sits strictly on the exact rift plane (zero Y offset)
                    // AND every triangle's 3 screen-ray back-projections onto the rift plane stay inside the SAME active 72-col quad
                    double normLen = Math.sqrt(
                        1.0 + AscensionGeometry.RIFT_PLANE_SLOPE_X * AscensionGeometry.RIFT_PLANE_SLOPE_X
                            + AscensionGeometry.RIFT_PLANE_SLOPE_Z * AscensionGeometry.RIFT_PLANE_SLOPE_Z
                    );
                    double pnx = -AscensionGeometry.RIFT_PLANE_SLOPE_X / normLen;
                    double pny = 1.0 / normLen;
                    double pnz = -AscensionGeometry.RIFT_PLANE_SLOPE_Z / normLen;
                    double hCamLocal = cam.x * pnx
                        + (cam.y - AscensionGeometry.RIFT_PLANE_INTERCEPT_Y) * pny
                        + cam.z * pnz;

                    for (int qi = 0; qi < pl.positions.size(); qi += 4) {
                        double[] triRx = new double[3];
                        double[] triRz = new double[3];
                        for (int vk = 0; vk < 3; vk++) {
                            float[] p = pl.positions.get(qi + vk);
                            check(Float.isFinite(p[0]) && Float.isFinite(p[1]) && Float.isFinite(p[2]),
                                tag + " vertex #" + (qi + vk) + " finite");
                            double lx = p[0] - (origin.getX() + 0.5);
                            double ly = p[1] - origin.getY();
                            double lz = p[2] - (origin.getZ() + 0.5);
                            double expectedY = AscensionGeometry.riftPlaneY(lx, lz);
                            check(Math.abs(ly - expectedY) < 1e-4,
                                tag + " vertex #" + (qi + vk) + " lies strictly on exact riftPlaneY (dy=" + Math.abs(ly - expectedY) + ")");

                            double rdx = lx - cam.x;
                            double rdy = ly - cam.y;
                            double rdz = lz - cam.z;
                            double rDenom = rdx * pnx + rdy * pny + rdz * pnz;
                            check(Math.abs(rDenom) > 1e-9,
                                tag + " vertex #" + (qi + vk) + " screen ray non-parallel to rift plane");
                            double tRay = -hCamLocal / rDenom;
                            triRx[vk] = cam.x + tRay * rdx;
                            triRz[vk] = cam.z + tRay * rdz;
                        }
                        boolean allThreeInSameCol = false;
                        for (RiftColumnQuad col : readyCols) {
                            boolean ok = true;
                            for (int vk = 0; vk < 3; vk++) {
                                if (triRx[vk] < col.x0() - 1e-4 || triRx[vk] > col.x1() + 1e-4
                                    || triRz[vk] < col.zMin() - 1e-4 || triRz[vk] > col.zMax() + 1e-4) {
                                    ok = false;
                                    break;
                                }
                            }
                            if (ok) {
                                allThreeInSameCol = true;
                                break;
                            }
                        }
                        check(allThreeInSameCol,
                            tag + " triangle @" + qi + " screen-ray back-projections all lie inside the SAME active 72-column quad");
                    }

                    if (ci == 0 || ci == 1) {
                        double[] worldC = computeDegenerateQuadAreaCentroid(pl.positions);
                        double[] localC = new double[]{
                            worldC[0] - (origin.getX() + 0.5),
                            worldC[1] - origin.getY(),
                            worldC[2] - (origin.getZ() + 0.5)
                        };
                        if (ci == 0) belowCentroidLocal = localC;
                        else obliqueCentroidLocal = localC;
                    }
                }

                // True 3D behind-window parallax: moving camera by (+6, 0, +4) shifts distant planet projection on the
                // portal glass in (+X, +Z) while its camera-relative offset shifts opposite in (-X, -Z)
                check(belowCentroidLocal != null && obliqueCentroidLocal != null,
                    "S26e route=" + rIdx + " captured below & oblique centroids");
                check(obliqueCentroidLocal[0] > belowCentroidLocal[0] + 1.0
                        && obliqueCentroidLocal[2] > belowCentroidLocal[2] + 0.5
                        && (obliqueCentroidLocal[0] - camOblique.x) < (belowCentroidLocal[0] - camBelow.x) - 1.0
                        && (obliqueCentroidLocal[2] - camOblique.z) < (belowCentroidLocal[2] - camBelow.z) - 0.5,
                    "S26e route=" + rIdx + " exhibits true behind-portal-window 3D parallax (below="
                        + belowCentroidLocal[0] + "," + belowCentroidLocal[2]
                        + " oblique=" + obliqueCentroidLocal[0] + "," + obliqueCentroidLocal[2] + ")");

                // Grazing camera guard (|hCam| < 0.45): emits 0 planet vertices with zero NaN/exceptions
                CapturingBufferSource capGraze = new CapturingBufferSource(shared);
                PoseStack psGraze = new PoseStack();
                DryRunReport repGraze = DimensionalRiftRenderer.renderSingleRiftForTest(
                    psGraze, capGraze, spec, readyPayload, 1400.0, 0.0f, 0, false, new Vec3(0.0, 23.1, 0.0)
                );
                CapturingVertexConsumer plGraze = capGraze.captured.get(DimensionalRiftRenderer.RIFT_PLANET_TYPES[pIdx]);
                check(repGraze.poseStackBalanced() && psGraze.clear()
                        && (plGraze == null || plGraze.positions.isEmpty()),
                    "S26e route=" + rIdx + " grazing camera (0,23.1,0) safely emits 0 planet vertices");
            }

            // 26f. 0.19.8 Audit P2: Zero-discard RENDERTYPE_BEACON_BEAM_SHADER + DefaultVertexFormat.BLOCK & full double-sided fade
            RenderStateShard expectedBeaconShader = ShaderShardProbe.beaconBeam();
            RenderStateShard legacyDiscardShader = ShaderShardProbe.posColorTexLightmap();
            for (int pi = 0; pi < DimensionalRiftRenderer.RIFT_PLANET_TYPES.length; pi++) {
                RenderType planetRt = DimensionalRiftRenderer.RIFT_PLANET_TYPES[pi];
                check(planetRt.format() == DefaultVertexFormat.BLOCK,
                    "S26f RIFT_PLANET_TYPES[" + pi + "] format == DefaultVertexFormat.BLOCK");
                RenderStateShard actualShader = ShaderShardProbe.extractShaderStateShard(planetRt);
                check(actualShader == expectedBeaconShader && actualShader != legacyDiscardShader,
                    "S26f RIFT_PLANET_TYPES[" + pi + "] uses zero-discard RENDERTYPE_BEACON_BEAM_SHADER");
            }

            double fadeNormLen = Math.sqrt(
                1.0 + AscensionGeometry.RIFT_PLANE_SLOPE_X * AscensionGeometry.RIFT_PLANE_SLOPE_X
                    + AscensionGeometry.RIFT_PLANE_SLOPE_Z * AscensionGeometry.RIFT_PLANE_SLOPE_Z
            );
            double fnx = -AscensionGeometry.RIFT_PLANE_SLOPE_X / fadeNormLen;
            double fny = 1.0 / fadeNormLen;
            double fnz = -AscensionGeometry.RIFT_PLANE_SLOPE_Z / fadeNormLen;
            RiftSyncPayload moonPayload = new RiftSyncPayload(
                ctrl, origin, (byte) Direction.SOUTH.ordinal(), true, true, 2,
                (byte) Stage.OUTER.ordinal(), (byte) StationPhase.READY.ordinal(),
                1000L, 0x51A7E11L + 2, 1.0f, 1.0f, 1.0f, 20.0f, (byte) 0, false
            );
            double[] fadeHeights = {2.5, 1.80, 1.35, 0.90, 0.803, 0.802, 0.55, 0.451, 0.449};
            for (double sideSign : new double[]{-1.0, 1.0}) {
                String sideTag = sideSign < 0.0 ? "below" : "above";
                int[] capturedAlphas = new int[fadeHeights.length];
                for (int hi = 0; hi < fadeHeights.length; hi++) {
                    double signedH = sideSign * fadeHeights[hi];
                    Vec3 fadeCam = new Vec3(
                        signedH * fnx,
                        AscensionGeometry.RIFT_PLANE_INTERCEPT_Y + signedH * fny,
                        signedH * fnz
                    );
                    CapturingBufferSource capFade = new CapturingBufferSource(shared);
                    PoseStack psFade = new PoseStack();
                    DryRunReport repFade = DimensionalRiftRenderer.renderSingleRiftForTest(
                        psFade, capFade, spec, moonPayload, 1400.0, 0.0f, 0, false, fadeCam
                    );
                    check(repFade.poseStackBalanced() && psFade.clear(),
                        "S26f " + sideTag + " h=" + signedH + " PoseStack balanced");

                    CapturingVertexConsumer plFade = capFade.captured.get(DimensionalRiftRenderer.RIFT_PLANET_TYPES[0]);
                    if (hi <= 6) {
                        check(plFade != null && !plFade.positions.isEmpty()
                                && plFade.alphas.size() == plFade.positions.size(),
                            "S26f " + sideTag + " |h|=" + fadeHeights[hi] + " emits non-zero planet vertices with alphas");
                        int expectedAlpha = DimensionalRiftRenderer.computePlanetGrazingAlpha(signedH);
                        for (int a : plFade.alphas) {
                            check(a == expectedAlpha,
                                "S26f " + sideTag + " |h|=" + fadeHeights[hi] + " vertex alpha == " + expectedAlpha + " (got " + a + ")");
                        }
                        capturedAlphas[hi] = expectedAlpha;
                    } else {
                        check(plFade == null || plFade.positions.isEmpty(),
                            "S26f " + sideTag + " |h|=" + fadeHeights[hi] + " smoothly faded to 0 vertices");
                        capturedAlphas[hi] = 0;
                    }
                }
                check(capturedAlphas[0] == 255,
                    "S26f " + sideTag + " |h|=2.5 alpha == 255");
                check(capturedAlphas[4] == 26 && capturedAlphas[5] == 25,
                    "S26f " + sideTag + " |h|=0.803 -> 26 and |h|=0.802 -> 25 (zero 0.1 discard cliff, delta=1/255)");
                check(capturedAlphas[6] == 2,
                    "S26f " + sideTag + " |h|=0.55 -> alpha == 2");
                check(capturedAlphas[0] > capturedAlphas[1]
                        && capturedAlphas[1] > capturedAlphas[2]
                        && capturedAlphas[2] > capturedAlphas[3]
                        && capturedAlphas[3] > capturedAlphas[4]
                        && capturedAlphas[4] > capturedAlphas[5]
                        && capturedAlphas[5] > capturedAlphas[6]
                        && capturedAlphas[6] > 0,
                    "S26f " + sideTag + " alphas strictly monotonically decrease 255 > "
                        + capturedAlphas[1] + " > " + capturedAlphas[2] + " > " + capturedAlphas[3]
                        + " > 26 > 25 > 2 > 0");
                check(capturedAlphas[7] == 0 && capturedAlphas[8] == 0,
                    "S26f " + sideTag + " |h|=0.451 and |h|=0.449 smoothly reach 0 vertices");
            }
        }
    }

    private static final class ShaderShardProbe extends RenderStateShard {
        private ShaderShardProbe() {
            super("m11_shader_probe", () -> {}, () -> {});
        }

        static RenderStateShard beaconBeam() {
            return RENDERTYPE_BEACON_BEAM_SHADER;
        }

        static RenderStateShard posColorTexLightmap() {
            return POSITION_COLOR_TEX_LIGHTMAP_SHADER;
        }

        static RenderStateShard extractShaderStateShard(RenderType rt) {
            try {
                Object compositeState = null;
                for (Class<?> cls = rt.getClass(); cls != null && compositeState == null; cls = cls.getSuperclass()) {
                    for (Field f : cls.getDeclaredFields()) {
                        if (f.getType() == RenderType.CompositeState.class) {
                            f.setAccessible(true);
                            compositeState = f.get(rt);
                            break;
                        }
                    }
                }
                if (compositeState == null) {
                    throw new AssertionError("Could not locate CompositeState field on " + rt.getClass().getName());
                }
                for (Field f : RenderType.CompositeState.class.getDeclaredFields()) {
                    if (f.getType() == ShaderStateShard.class) {
                        f.setAccessible(true);
                        return (RenderStateShard) f.get(compositeState);
                    }
                }
                throw new AssertionError("Could not locate ShaderStateShard field on RenderType.CompositeState");
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("Failed to inspect ShaderStateShard on " + rt, e);
            }
        }
    }

    private static double[] computeDegenerateQuadAreaCentroid(List<float[]> verts) {
        double sumArea = 0.0;
        double sumX = 0.0;
        double sumY = 0.0;
        double sumZ = 0.0;
        for (int i = 0; i + 3 < verts.size(); i += 4) {
            float[] a = verts.get(i);
            float[] b = verts.get(i + 1);
            float[] c = verts.get(i + 2);
            double abx = b[0] - a[0], aby = b[1] - a[1], abz = b[2] - a[2];
            double acx = c[0] - a[0], acy = c[1] - a[1], acz = c[2] - a[2];
            double cx = aby * acz - abz * acy;
            double cy = abz * acx - abx * acz;
            double cz = abx * acy - aby * acx;
            double area = 0.5 * Math.sqrt(cx * cx + cy * cy + cz * cz);
            if (area > 1e-9) {
                sumArea += area;
                sumX += area * (a[0] + b[0] + c[0]) / 3.0;
                sumY += area * (a[1] + b[1] + c[1]) / 3.0;
                sumZ += area * (a[2] + b[2] + c[2]) / 3.0;
            }
        }
        if (sumArea <= 1e-9) {
            return new double[]{0.0, 0.0, 0.0};
        }
        return new double[]{sumX / sumArea, sumY / sumArea, sumZ / sumArea};
    }
}
