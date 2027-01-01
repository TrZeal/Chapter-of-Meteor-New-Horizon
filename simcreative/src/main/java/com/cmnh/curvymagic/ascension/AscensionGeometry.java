package com.cmnh.curvymagic.ascension;

import com.cmnh.curvymagic.ascension.AscensionConstants.HatchKind;
import com.cmnh.curvymagic.ascension.AscensionConstants.OrbitSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.RouteSpec;
import com.cmnh.curvymagic.ascension.AscensionConstants.Stage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Pure-logic voxel blueprint loader, four-way horizontal rotation, two-stage multiblock validator
 * ({@code OUTER} then {@code INNER}), shaft clearance / world-height / dual-controller exclusivity
 * checks, server-authoritative plane-crossing and Y>=500 airburst math, flight prerequisite
 * validation, and the 7 fault-injection regression checks (spec 11.2).
 *
 * <p>100% runnable offline on plain JVM without {@code MinecraftServer}.</p>
 */
public final class AscensionGeometry {
    private static volatile BlueprintData cachedBlueprint;

    // Flight prerequisite status codes
    public static final int PREREQ_OK = 0;
    public static final int ERR_INVALID_TARGET = 1;
    public static final int ERR_STAGE_TOO_LOW = 2;
    public static final int ERR_EYE_MISMATCH = 3;
    public static final int ERR_MISSING_PREREQ_VISIT = 4;
    public static final int ERR_MISSING_NASA_T1 = 5;
    public static final int ERR_MISSING_OXYGEN_SUIT = 6;
    public static final int ERR_MISSING_NETHERITE_SUIT = 7;
    public static final int ERR_UNDER_TIER_ROCKET = 8;
    public static final int ERR_INSUFFICIENT_ENERGY = 9;
    public static final int ERR_INVALID_ORIGIN_DIMENSION = 10;

    private AscensionGeometry() {}

    // -------------------------------------------------------------------------
    // Functional Probes for Offline JVM Testing & Live Server Level Adapters
    // -------------------------------------------------------------------------
    @FunctionalInterface
    public interface BlockProbe {
        /** Returns block registry ID (e.g. {@code "minecraft:polished_deepslate"}). */
        String getBlockId(BlockPos pos);

        default boolean isAir(BlockPos pos) {
            String id = getBlockId(pos);
            return id == null
                || "minecraft:air".equals(id)
                || "minecraft:cave_air".equals(id)
                || "minecraft:void_air".equals(id);
        }

        default boolean hasFluid(BlockPos pos) {
            return false;
        }

        default boolean isClearanceObstructed(BlockPos pos) {
            return !isAir(pos) || hasFluid(pos);
        }
    }

    @FunctionalInterface
    public interface LaunchPadPartProbe {
        /**
         * Returns the native {@code LaunchPadPartProperty} offset {@code {xOffset, yOffset}} at
         * {@code pos} when the block is {@code ad_astra:launch_pad}, or {@code null} if invalid.
         * Native invariant: {@code centerPos.north(xOffset).east(yOffset).equals(pos)}, with
         * {@code {0, 0}} for {@code CENTER}.
         */
        @Nullable
        int[] getPartOffset(BlockPos pos);
    }

    // -------------------------------------------------------------------------
    // Blueprint Data Model & Loader
    // -------------------------------------------------------------------------
    public record LocalVoxel(int lx, int ly, int lz, char symbol) {}

    public record StageBlueprint(
        Stage stage,
        int sizeX,
        int sizeY,
        int sizeZ,
        int originX,
        int originY,
        int originZ,
        int controllerX,
        int controllerY,
        int controllerZ,
        int solidCount,
        List<LocalVoxel> solidVoxels,
        List<LocalVoxel> forcedAirVoxels,
        List<LocalVoxel> portVoxels,
        List<LocalVoxel> launchPadVoxels
    ) {
        public StageBlueprint {
            solidVoxels = List.copyOf(solidVoxels);
            forcedAirVoxels = List.copyOf(forcedAirVoxels);
            portVoxels = List.copyOf(portVoxels);
            launchPadVoxels = List.copyOf(launchPadVoxels);
        }
    }

    public record BlueprintData(
        Map<Character, String> palette,
        Set<String> allowedHatches,
        Set<String> cutCopperVariants,
        List<int[]> ports,
        List<int[]> pedestals,
        int[] clearanceMin,
        int[] clearanceMax,
        int[] exceptPadMin,
        int[] exceptPadMax,
        StageBlueprint inner,
        StageBlueprint outer
    ) {
        public BlueprintData {
            palette = Collections.unmodifiableMap(new LinkedHashMap<>(palette));
            allowedHatches = Collections.unmodifiableSet(new LinkedHashSet<>(allowedHatches));
            cutCopperVariants = Collections.unmodifiableSet(new LinkedHashSet<>(cutCopperVariants));
            ports = Collections.unmodifiableList(new ArrayList<>(ports));
            pedestals = Collections.unmodifiableList(new ArrayList<>(pedestals));
        }

        public StageBlueprint stage(Stage s) {
            return s == Stage.OUTER ? outer : inner;
        }
    }

    /** Lazy-loads and caches the embedded blueprint JSON from classpath. */
    public static BlueprintData getBlueprint() {
        BlueprintData local = cachedBlueprint;
        if (local != null) return local;
        synchronized (AscensionGeometry.class) {
            if (cachedBlueprint == null) {
                String json = AscensionConstants.readClasspathResource(AscensionConstants.BLUEPRINT_RESOURCE_PATH);
                if (json == null) {
                    throw new IllegalStateException("Missing embedded blueprint resource: " + AscensionConstants.BLUEPRINT_RESOURCE_PATH);
                }
                cachedBlueprint = loadFromJson(json);
            }
            return cachedBlueprint;
        }
    }

    /** Parses a full {@code dimensional_ascension_blueprint.json} string (usable offline without classpath). */
    public static BlueprintData loadFromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Blueprint JSON is empty");
        }
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        Map<Character, String> palette = new LinkedHashMap<>();
        JsonObject palObj = root.getAsJsonObject("palette");
        for (Map.Entry<String, JsonElement> entry : palObj.entrySet()) {
            if (entry.getKey().length() != 1) {
                throw new IllegalArgumentException("Invalid palette key: " + entry.getKey());
            }
            palette.put(entry.getKey().charAt(0), entry.getValue().getAsString());
        }

        Set<String> hatches = new LinkedHashSet<>();
        for (JsonElement el : root.getAsJsonArray("hatches")) {
            hatches.add(el.getAsString());
        }

        Set<String> copperVariants = new LinkedHashSet<>();
        JsonObject variantsObj = root.getAsJsonObject("variants");
        if (variantsObj != null && variantsObj.has("c")) {
            for (JsonElement el : variantsObj.getAsJsonArray("c")) {
                copperVariants.add(el.getAsString());
            }
        } else {
            copperVariants.addAll(AscensionConstants.CUT_COPPER_VARIANTS);
        }

        List<int[]> ports = parseCoordList(root.getAsJsonArray("ports"));
        List<int[]> pedestals = parseCoordList(root.getAsJsonArray("pedestals"));

        JsonArray clearanceArr = root.getAsJsonArray("clearance");
        int[] clearanceMin = parseInt3(clearanceArr.get(0).getAsJsonArray());
        int[] clearanceMax = parseInt3(clearanceArr.get(1).getAsJsonArray());

        JsonArray exceptArr = root.getAsJsonArray("exceptPad");
        int[] exceptMin = parseInt3(exceptArr.get(0).getAsJsonArray());
        int[] exceptMax = parseInt3(exceptArr.get(1).getAsJsonArray());

        JsonObject stagesObj = root.getAsJsonObject("stages");
        StageBlueprint inner = parseStage(Stage.INNER, stagesObj.getAsJsonObject("inner"), palette);
        StageBlueprint outer = parseStage(Stage.OUTER, stagesObj.getAsJsonObject("outer"), palette);

        return new BlueprintData(
            palette, hatches, copperVariants, ports, pedestals,
            clearanceMin, clearanceMax, exceptMin, exceptMax,
            inner, outer
        );
    }

    private static StageBlueprint parseStage(Stage stage, JsonObject obj, Map<Character, String> palette) {
        int[] size = parseInt3(obj.getAsJsonArray("size"));
        int[] origin = parseInt3(obj.getAsJsonArray("origin"));
        int[] ctrl = parseInt3(obj.getAsJsonArray("controller"));
        JsonArray layers = obj.getAsJsonArray("layers");

        if (layers.size() != size[1]) {
            throw new IllegalArgumentException(stage + " layer count mismatch: " + layers.size() + " vs " + size[1]);
        }

        List<LocalVoxel> solids = new ArrayList<>();
        List<LocalVoxel> forcedAir = new ArrayList<>();
        List<LocalVoxel> portVoxels = new ArrayList<>();
        List<LocalVoxel> padVoxels = new ArrayList<>();

        for (int y = 0; y < size[1]; y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            if (rows.size() != size[2]) {
                throw new IllegalArgumentException(stage + " z-row count mismatch at y=" + y);
            }
            for (int z = 0; z < size[2]; z++) {
                String row = rows.get(z).getAsString();
                if (row.length() != size[0]) {
                    throw new IllegalArgumentException(stage + " x-width mismatch at y=" + y + ", z=" + z);
                }
                for (int x = 0; x < size[0]; x++) {
                    char sym = row.charAt(x);
                    if (sym == '.') continue;
                    int lx = x - origin[0];
                    int ly = y - origin[1];
                    int lz = z - origin[2];
                    LocalVoxel v = new LocalVoxel(lx, ly, lz, sym);
                    if (sym == 'A') {
                        forcedAir.add(v);
                    } else {
                        if (!palette.containsKey(sym)) {
                            throw new IllegalArgumentException("Unknown blueprint symbol '" + sym + "' in " + stage);
                        }
                        solids.add(v);
                        if (sym == 'P') portVoxels.add(v);
                        if (sym == 'L') padVoxels.add(v);
                    }
                }
            }
        }

        int declaredSolid = obj.has("solid") ? obj.get("solid").getAsInt() : solids.size();
        if (declaredSolid != solids.size()) {
            throw new IllegalArgumentException(stage + " solid count mismatch: parsed=" + solids.size() + " declared=" + declaredSolid);
        }

        return new StageBlueprint(
            stage, size[0], size[1], size[2],
            origin[0], origin[1], origin[2],
            ctrl[0] - origin[0], ctrl[1] - origin[1], ctrl[2] - origin[2],
            solids.size(), solids, forcedAir, portVoxels, padVoxels
        );
    }

    private static List<int[]> parseCoordList(JsonArray arr) {
        List<int[]> out = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            out.add(parseInt3(el.getAsJsonArray()));
        }
        return out;
    }

    private static int[] parseInt3(JsonArray arr) {
        return new int[]{arr.get(0).getAsInt(), arr.get(1).getAsInt(), arr.get(2).getAsInt()};
    }

    // -------------------------------------------------------------------------
    // Four-Way Horizontal Rotation (Invertible Across SOUTH / WEST / NORTH / EAST)
    // Blueprint local +Z points to the front altar (controller at (0, 3, 18)).
    // Facing SOUTH (+Z) is identity; WEST/NORTH/EAST rotate clockwise around +Y.
    // -------------------------------------------------------------------------
    public static Direction normalizeHorizontal(@Nullable Direction facing) {
        if (facing == null || facing.getAxis() == Direction.Axis.Y) {
            return Direction.SOUTH;
        }
        return facing;
    }

    public static BlockPos localToWorldOffset(int lx, int ly, int lz, @Nullable Direction facing) {
        return switch (normalizeHorizontal(facing)) {
            case SOUTH -> new BlockPos(lx, ly, lz);
            case WEST -> new BlockPos(-lz, ly, lx);
            case NORTH -> new BlockPos(-lx, ly, -lz);
            case EAST -> new BlockPos(lz, ly, -lx);
            default -> new BlockPos(lx, ly, lz);
        };
    }

    public static BlockPos worldOffsetToLocal(int wx, int wy, int wz, @Nullable Direction facing) {
        return switch (normalizeHorizontal(facing)) {
            case SOUTH -> new BlockPos(wx, wy, wz);
            case WEST -> new BlockPos(wz, wy, -wx);
            case NORTH -> new BlockPos(-wx, wy, -wz);
            case EAST -> new BlockPos(-wz, wy, wx);
            default -> new BlockPos(wx, wy, wz);
        };
    }

    public static BlockPos localToWorld(BlockPos origin, int lx, int ly, int lz, @Nullable Direction facing) {
        return origin.offset(localToWorldOffset(lx, ly, lz, facing));
    }

    /** Computes launch-shaft base origin {@code O} from controller position {@code C=(0,3,18)}. */
    public static BlockPos originFromController(BlockPos ctrlPos, @Nullable Direction facing) {
        BlockPos ctrlOffset = localToWorldOffset(
            AscensionConstants.CONTROLLER_LOCAL_X,
            AscensionConstants.CONTROLLER_LOCAL_Y,
            AscensionConstants.CONTROLLER_LOCAL_Z,
            facing
        );
        return ctrlPos.subtract(ctrlOffset);
    }

    // -------------------------------------------------------------------------
    // Two-Stage Multiblock Validator (OUTER first, fallback to INNER)
    // -------------------------------------------------------------------------
    public record StructureCheckResult(
        Stage stage,
        @Nullable BlockPos originPos,
        @Nullable BlockPos missingPos,
        @Nullable String missingExpected,
        List<BlockPos> discoveredHatches,
        boolean hasEnergyHatch,
        boolean hasManaHatch,
        boolean hasSourceHatch,
        @Nullable BlockPos launchpadCenterPos,
        List<BlockPos> launchpadAllPositions,
        List<BlockPos> pedestalPositions,
        @Nullable String failureReason,
        @Nullable BlockPos outerMissingPos,
        @Nullable String outerMissingExpected,
        @Nullable String outerFailureReason
    ) {
        public StructureCheckResult {
            discoveredHatches = List.copyOf(discoveredHatches);
            launchpadAllPositions = List.copyOf(launchpadAllPositions);
            pedestalPositions = List.copyOf(pedestalPositions);
        }

        public boolean isFormed() {
            return stage != Stage.NONE;
        }
    }

    public static boolean isValidOriginHeight(int originY, int minBuildHeight, int maxBuildHeight) {
        int safeCeiling = Math.min(maxBuildHeight, (int) AscensionConstants.AIRBURST_Y);
        return originY >= minBuildHeight && (originY + AscensionConstants.SAFETY_MARGIN_Y) < safeCeiling;
    }

    public static StructureCheckResult checkStructure(
        BlockPos ctrlPos,
        @Nullable Direction facing,
        int minBuildHeight,
        int maxBuildHeight,
        BlockProbe blockProbe,
        LaunchPadPartProbe padProbe
    ) {
        return checkStructure(getBlueprint(), ctrlPos, facing, minBuildHeight, maxBuildHeight, blockProbe, padProbe);
    }

    public static StructureCheckResult checkStructure(
        BlueprintData blueprint,
        BlockPos ctrlPos,
        @Nullable Direction facing,
        int minBuildHeight,
        int maxBuildHeight,
        BlockProbe blockProbe,
        LaunchPadPartProbe padProbe
    ) {
        Direction dir = normalizeHorizontal(facing);
        BlockPos origin = originFromController(ctrlPos, dir);

        if (!isValidOriginHeight(origin.getY(), minBuildHeight, maxBuildHeight)) {
            return new StructureCheckResult(
                Stage.NONE, origin, origin, "valid_build_height",
                List.of(), false, false, false,
                null, List.of(), List.of(),
                "Origin Y=" + origin.getY() + " violates height bounds [" + minBuildHeight + ", " + Math.min(maxBuildHeight, 500) + " - 31)",
                null, null, null
            );
        }

        SingleStageAttempt outerAttempt = evaluateStage(blueprint, blueprint.outer(), origin, dir, blockProbe, padProbe);
        if (outerAttempt.valid) {
            return new StructureCheckResult(
                Stage.OUTER, origin, null, null,
                outerAttempt.hatches, outerAttempt.hasEnergy, outerAttempt.hasMana, outerAttempt.hasSource,
                outerAttempt.padCenter, outerAttempt.padAll, outerAttempt.pedestals,
                null, null, null, null
            );
        }

        SingleStageAttempt innerAttempt = evaluateStage(blueprint, blueprint.inner(), origin, dir, blockProbe, padProbe);
        if (innerAttempt.valid) {
            return new StructureCheckResult(
                Stage.INNER, origin, null, null,
                innerAttempt.hatches, innerAttempt.hasEnergy, innerAttempt.hasMana, innerAttempt.hasSource,
                innerAttempt.padCenter, innerAttempt.padAll, innerAttempt.pedestals,
                null, outerAttempt.missingPos, outerAttempt.missingExpected, outerAttempt.failureReason
            );
        }

        return new StructureCheckResult(
            Stage.NONE, origin, innerAttempt.missingPos, innerAttempt.missingExpected,
            innerAttempt.hatches, innerAttempt.hasEnergy, innerAttempt.hasMana, innerAttempt.hasSource,
            innerAttempt.padCenter, innerAttempt.padAll, innerAttempt.pedestals,
            innerAttempt.failureReason,
            outerAttempt.missingPos, outerAttempt.missingExpected, outerAttempt.failureReason
        );
    }

    private static final class SingleStageAttempt {
        boolean valid;
        BlockPos missingPos;
        String missingExpected;
        String failureReason;
        final List<BlockPos> hatches = new ArrayList<>();
        boolean hasEnergy;
        boolean hasMana;
        boolean hasSource;
        BlockPos padCenter;
        final List<BlockPos> padAll = new ArrayList<>();
        final List<BlockPos> pedestals = new ArrayList<>();
    }

    private static SingleStageAttempt evaluateStage(
        BlueprintData bp,
        StageBlueprint stageBp,
        BlockPos origin,
        Direction dir,
        BlockProbe blockProbe,
        LaunchPadPartProbe padProbe
    ) {
        SingleStageAttempt res = new SingleStageAttempt();
        BlockPos padCenter = localToWorld(origin, 0, 3, 0, dir);
        res.padCenter = padCenter;

        // 1. Validate forced air voxels ('A')
        for (LocalVoxel v : stageBp.forcedAirVoxels()) {
            BlockPos wp = localToWorld(origin, v.lx(), v.ly(), v.lz(), dir);
            if (!blockProbe.isAir(wp) || blockProbe.hasFluid(wp)) {
                res.missingPos = wp;
                res.missingExpected = "minecraft:air";
                res.failureReason = "Expected air at " + wp;
                return res;
            }
        }

        // 2. Validate launch-shaft clearance [-3..3] x [3..30] x [-3..3] excluding pad [-1..1] x [3] x [-1..1]
        for (int ly = bp.clearanceMin()[1]; ly <= bp.clearanceMax()[1]; ly++) {
            for (int lz = bp.clearanceMin()[2]; lz <= bp.clearanceMax()[2]; lz++) {
                for (int lx = bp.clearanceMin()[0]; lx <= bp.clearanceMax()[0]; lx++) {
                    if (isInsideBox(lx, ly, lz, bp.exceptPadMin(), bp.exceptPadMax())) {
                        continue;
                    }
                    BlockPos wp = localToWorld(origin, lx, ly, lz, dir);
                    if (blockProbe.isClearanceObstructed(wp)) {
                        res.missingPos = wp;
                        res.missingExpected = "minecraft:air";
                        res.failureReason = "Launch shaft clearance obstructed at " + wp;
                        return res;
                    }
                }
            }
        }

        // 3. Validate all solid voxels
        for (LocalVoxel v : stageBp.solidVoxels()) {
            BlockPos wp = localToWorld(origin, v.lx(), v.ly(), v.lz(), dir);
            String actualId = blockProbe.getBlockId(wp);
            char sym = v.symbol();

            if (sym == 'c') {
                if (actualId == null || !bp.cutCopperVariants().contains(actualId)) {
                    res.missingPos = wp;
                    res.missingExpected = "minecraft:cut_copper";
                    res.failureReason = "Expected cut copper variant at " + wp + ", found " + actualId;
                    return res;
                }
            } else if (sym == 'P') {
                if (AscensionConstants.DEFAULT_PORT_BLOCK_ID.equals(actualId)) {
                    // valid default filler
                } else if (actualId != null && bp.allowedHatches().contains(actualId)) {
                    res.hatches.add(wp);
                    Set<HatchKind> kinds = AscensionConstants.classifyHatchKinds(actualId);
                    if (kinds.contains(HatchKind.ENERGY)) res.hasEnergy = true;
                    if (kinds.contains(HatchKind.MANA)) res.hasMana = true;
                    if (kinds.contains(HatchKind.SOURCE)) res.hasSource = true;
                } else {
                    res.missingPos = wp;
                    res.missingExpected = AscensionConstants.DEFAULT_PORT_BLOCK_ID + "|cmnh:*_input_hatch";
                    res.failureReason = "Expected polished deepslate or allowed input hatch at " + wp + ", found " + actualId;
                    return res;
                }
            } else if (sym == 'L') {
                if (!AscensionConstants.LAUNCH_PAD_ID.equals(actualId)) {
                    res.missingPos = wp;
                    res.missingExpected = AscensionConstants.LAUNCH_PAD_ID;
                    res.failureReason = "Missing launch pad at " + wp + ", found " + actualId;
                    return res;
                }
                int[] partOff = padProbe != null ? padProbe.getPartOffset(wp) : null;
                if (partOff == null || partOff.length < 2) {
                    res.missingPos = wp;
                    res.missingExpected = AscensionConstants.LAUNCH_PAD_ID + "[part]";
                    res.failureReason = "Invalid LaunchPadPartProperty at " + wp;
                    return res;
                }
                BlockPos reconstructed = padCenter.north(partOff[0]).east(partOff[1]);
                if (!reconstructed.equals(wp)) {
                    res.missingPos = wp;
                    res.missingExpected = AscensionConstants.LAUNCH_PAD_ID + "[aligned_part]";
                    res.failureReason = "Launch pad part offset mismatch at " + wp + " (center=" + padCenter + ")";
                    return res;
                }
                if (wp.equals(padCenter) && (partOff[0] != 0 || partOff[1] != 0)) {
                    res.missingPos = wp;
                    res.missingExpected = AscensionConstants.LAUNCH_PAD_ID + "[part=center]";
                    res.failureReason = "Launch pad center block must have PART=CENTER at " + wp;
                    return res;
                }
                res.padAll.add(wp);
            } else {
                String expectedId = bp.palette().get(sym);
                if (expectedId == null || !expectedId.equals(actualId)) {
                    res.missingPos = wp;
                    res.missingExpected = expectedId;
                    res.failureReason = "Expected " + expectedId + " at " + wp + ", found " + actualId;
                    return res;
                }
            }
        }

        // 4. Verify all 3 hatch types present (>= 1 each)
        if (!res.hasEnergy || !res.hasMana || !res.hasSource) {
            List<String> missingKinds = new ArrayList<>();
            if (!res.hasEnergy) missingKinds.add("energy_input_hatch");
            if (!res.hasMana) missingKinds.add("mana_input_hatch");
            if (!res.hasSource) missingKinds.add("source_input_hatch");
            res.missingPos = localToWorld(origin, 0, 0, 25, dir);
            res.missingExpected = String.join(",", missingKinds);
            res.failureReason = "Missing required hatch types: " + String.join(", ", missingKinds);
            return res;
        }

        // 5. Collect 8 pedestals in exact blueprint clockwise order
        for (int[] p : bp.pedestals()) {
            res.pedestals.add(localToWorld(origin, p[0], p[1], p[2], dir));
        }

        res.valid = true;
        return res;
    }

    private static boolean isInsideBox(int x, int y, int z, int[] min, int[] max) {
        return x >= min[0] && x <= max[0]
            && y >= min[1] && y <= max[1]
            && z >= min[2] && z <= max[2];
    }

    // -------------------------------------------------------------------------
    // Dual-Controller Anti-Sharing Exclusivity Pure Check
    // -------------------------------------------------------------------------
    public record ExclusivityResult(boolean allowed, @Nullable BlockPos conflictPos, @Nullable String reason) {}

    public static ExclusivityResult checkExclusivity(
        Set<Long> claimedHatchesByOthers,
        Set<Long> claimedPadsByOthers,
        Collection<BlockPos> candidateHatches,
        Collection<BlockPos> candidatePads
    ) {
        if (claimedHatchesByOthers != null && candidateHatches != null) {
            for (BlockPos hp : candidateHatches) {
                if (claimedHatchesByOthers.contains(hp.asLong())) {
                    return new ExclusivityResult(false, hp, "Hatch already claimed by another station controller at " + hp);
                }
            }
        }
        if (claimedPadsByOthers != null && candidatePads != null) {
            for (BlockPos pp : candidatePads) {
                if (claimedPadsByOthers.contains(pp.asLong())) {
                    return new ExclusivityResult(false, pp, "Launch pad already claimed by another station controller at " + pp);
                }
            }
        }
        return new ExclusivityResult(true, null, null);
    }

    // -------------------------------------------------------------------------
    // Plane-Crossing & Unlicensed Y>=500 Airburst Math (Spec 11.2 Section 7)
    // -------------------------------------------------------------------------
    public enum PlaneCrossOutcome {
        NOT_CROSSED,
        HIT_THROAT,
        MISSED_THROAT_ABORT
    }

    public record PlaneCrossResult(
        PlaneCrossOutcome outcome,
        double intersectX,
        double intersectY,
        double intersectZ,
        double distSq
    ) {
        public boolean hitThroat() {
            return outcome == PlaneCrossOutcome.HIT_THROAT;
        }
    }

    /**
     * Evaluates server-side swept foot movement {@code (x0,y0,z0) -> (x1,y1,z1)} against the
     * horizontal rift plane {@code H = originY + 23.0} centered at {@code (originX + 0.5, originZ + 0.5)}.
     *
     * <p>Strictly accepts upward crossings {@code y0 < H && H <= y1} only. Downward, horizontal,
     * and stationary samples return {@link PlaneCrossOutcome#NOT_CROSSED}.</p>
     */
    public static PlaneCrossResult evaluatePlaneCrossing(
        double x0, double y0, double z0,
        double x1, double y1, double z1,
        double originX, double originY, double originZ
    ) {
        double planeY = originY + AscensionConstants.FLIGHT_PLANE_OFFSET_Y;
        if (!(y0 < planeY && planeY <= y1)) {
            return new PlaneCrossResult(PlaneCrossOutcome.NOT_CROSSED, Double.NaN, planeY, Double.NaN, Double.NaN);
        }
        double u = (planeY - y0) / (y1 - y0);
        double px = x0 + u * (x1 - x0);
        double pz = z0 + u * (z1 - z0);
        double dx = px - (originX + 0.5);
        double dz = pz - (originZ + 0.5);
        double distSq = dx * dx + dz * dz;
        PlaneCrossOutcome outcome = distSq <= AscensionConstants.THROAT_RADIUS_SQ
            ? PlaneCrossOutcome.HIT_THROAT
            : PlaneCrossOutcome.MISSED_THROAT_ABORT;
        return new PlaneCrossResult(outcome, px, planeY, pz, distSq);
    }

    /**
     * Returns {@code true} when an unlicensed rocket must airburst at absolute Y >= 500.0,
     * covering single-tick jumps (e.g. 499 -> 608) and high-altitude reloads (e.g. 600 -> 601).
     */
    public static boolean shouldAirburstUnlicensed(double y0, double y1) {
        return Math.max(y0, y1) >= AscensionConstants.AIRBURST_Y;
    }

    // -------------------------------------------------------------------------
    // Flight Prerequisite Validation & 7 Fault-Injection Regression Checks
    // -------------------------------------------------------------------------
    public static int validateFlightPrereqs(
        @Nullable String originDimension,
        @Nullable String targetDimension,
        @Nullable String insertedEyeId,
        Stage stationStage,
        int rocketTier,
        boolean hasOxygenSuit,
        boolean hasNetheriteSuit,
        boolean hasNasaT1Cert,
        Set<String> visitedSurfaceDimensions,
        long availableFe,
        long availableMana,
        long availableSource
    ) {
        if (!AscensionConstants.OVERWORLD_DIMENSION.equals(originDimension)) {
            return ERR_INVALID_ORIGIN_DIMENSION;
        }
        if (targetDimension == null) {
            return ERR_INVALID_TARGET;
        }

        RouteSpec route = AscensionConstants.findRouteByDimension(targetDimension);
        OrbitSpec orbit = route == null ? AscensionConstants.findOrbitByDimension(targetDimension) : null;
        if (route == null && orbit == null) {
            return ERR_INVALID_TARGET;
        }

        RouteSpec effectiveRoute = route != null ? route : orbit.parentRoute();
        String expectedEye = orbit != null ? orbit.eyeId() : route.eyeId();
        int minTier = orbit != null ? orbit.minTier() : route.minTier();
        Stage requiredStage = effectiveRoute.stage();

        if (!stationStage.meetsRequirement(requiredStage)) {
            return ERR_STAGE_TOO_LOW;
        }
        if (!expectedEye.equals(insertedEyeId)) {
            return ERR_EYE_MISMATCH;
        }
        boolean needsNasa = orbit != null ? orbit.requiresNasaT1() : route.requiresNasaT1();
        if (needsNasa && !hasNasaT1Cert) {
            return ERR_MISSING_NASA_T1;
        }

        Set<String> visited = visitedSurfaceDimensions != null ? visitedSurfaceDimensions : Set.of();
        if (orbit != null) {
            if (!visited.contains(orbit.prereqSurfaceDimension())) {
                return ERR_MISSING_PREREQ_VISIT;
            }
        } else {
            for (String prereqDim : route.prereqDimensions()) {
                if (!visited.contains(prereqDim)) {
                    return ERR_MISSING_PREREQ_VISIT;
                }
            }
        }

        boolean needsNetherite = route != null && route.needsNetheriteSuit();
        boolean needsOxygen = orbit != null ? orbit.needsOxygenSuit() : route.needsOxygenSuit();
        if (needsNetherite && (!hasNetheriteSuit || !hasOxygenSuit)) {
            return ERR_MISSING_NETHERITE_SUIT;
        }
        if (needsOxygen && !hasOxygenSuit) {
            return ERR_MISSING_OXYGEN_SUIT;
        }
        if (availableFe < effectiveRoute.feCost()
            || availableMana < effectiveRoute.manaCost()
            || availableSource < effectiveRoute.sourceCost()) {
            return ERR_INSUFFICIENT_ENERGY;
        }
        if (rocketTier < minTier) {
            return ERR_UNDER_TIER_ROCKET;
        }
        return PREREQ_OK;
    }

    public record FaultCheckResult(boolean rejected, String code, String message) {}

    /**
     * Pure dependency-graph invariant verifier for the 7 fault-injection cases in spec 11.2 §8:
     * <ol>
     *   <li>Launch shaft clearance solid obstruction</li>
     *   <li>T1 rocket requiring Nether {@code minecraft:blaze_rod}</li>
     *   <li>Mana hatch requiring Nether {@code minecraft:quartz}</li>
     *   <li>Glacio eye requiring destination {@code ad_astra:ice_shard}</li>
     *   <li>Nether return requiring {@code minecraft:the_end}</li>
     *   <li>Venus/Glacio requiring {@code ad_astra:mercury}</li>
     *   <li>Unregistered fuel input item ID</li>
     * </ol>
     */
    public static FaultCheckResult validateProgressionEdge(
        String targetNode,
        Collection<String> dependencies,
        Set<String> registeredIds
    ) {
        if (targetNode == null || dependencies == null) {
            return new FaultCheckResult(true, "NULL_NODE", "Null progression node or dependencies");
        }
        Set<String> deps = new HashSet<>(dependencies);
        if ("ad_astra:tier_1_rocket".equals(targetNode) && deps.contains("minecraft:blaze_rod")) {
            return new FaultCheckResult(true, "FAULT_T1_BLAZE_ROD", "Ground T1 rocket must not require Nether blaze_rod");
        }
        if ("cmnh:mana_input_hatch".equals(targetNode) && deps.contains("minecraft:quartz")) {
            return new FaultCheckResult(true, "FAULT_HATCH_QUARTZ", "First-flight mana hatch must not require Nether quartz");
        }
        if ("cmnh:eye_glacio".equals(targetNode) && deps.contains("ad_astra:ice_shard")) {
            return new FaultCheckResult(true, "FAULT_GLACIO_SELF_DEP", "Glacio eye must not require Glacio-only ice_shard");
        }
        if (("@回0".equals(targetNode) || "return:minecraft:the_nether".equals(targetNode))
            && (deps.contains("@1") || deps.contains("minecraft:the_end"))) {
            return new FaultCheckResult(true, "FAULT_NETHER_RETURN_END", "Nether return must not depend on The End");
        }
        if (("@4".equals(targetNode) || "ad_astra:venus".equals(targetNode) || "@6".equals(targetNode) || "ad_astra:glacio".equals(targetNode))
            && (deps.contains("@5") || deps.contains("ad_astra:mercury"))) {
            return new FaultCheckResult(true, "FAULT_MERCURY_HARD_GATE", "Venus/Glacio must not depend on Mercury");
        }
        if (registeredIds != null) {
            for (String dep : deps) {
                if (!dep.startsWith("@") && !registeredIds.contains(dep)) {
                    return new FaultCheckResult(true, "FAULT_UNREGISTERED_ID", "Unregistered dependency ID: " + dep);
                }
            }
        }
        return new FaultCheckResult(false, "OK", "Progression edge valid");
    }

    /**
     * Checks shaft obstruction fault injection directly against a blueprint and coordinate.
     * Returns {@code rejected=true} when a solid block placed at local {@code (lx,ly,lz)}
     * violates launch-shaft clearance.
     */
    public static FaultCheckResult validateClearanceInjection(BlueprintData bp, int lx, int ly, int lz) {
        boolean inClearance = isInsideBox(lx, ly, lz, bp.clearanceMin(), bp.clearanceMax());
        boolean inPadExempt = isInsideBox(lx, ly, lz, bp.exceptPadMin(), bp.exceptPadMax());
        if (inClearance && !inPadExempt) {
            return new FaultCheckResult(true, "FAULT_SHAFT_OBSTRUCTED", "Solid block at local (" + lx + "," + ly + "," + lz + ") violates launch shaft clearance");
        }
        return new FaultCheckResult(false, "OK", "Coordinate outside launch shaft clearance");
    }

    // -------------------------------------------------------------------------
    // Shared 11.3 R7 72-Column Block-Step Rift Surface Geometry (Server & Client)
    // -------------------------------------------------------------------------
    public static final int RIFT_COLUMN_COUNT = 72;
    public static final double RIFT_COLUMN_WIDTH = 0.5;
    public static final double RIFT_HALF_LENGTH = 18.0;
    public static final double RIFT_PLANE_INTERCEPT_Y = 23.0;
    public static final double RIFT_PLANE_SLOPE_X = 0.10;
    public static final double RIFT_PLANE_SLOPE_Z = -0.19;
    private static final double RIFT_PLANE_NORMAL_LEN = Math.sqrt(
        1.0 + RIFT_PLANE_SLOPE_X * RIFT_PLANE_SLOPE_X + RIFT_PLANE_SLOPE_Z * RIFT_PLANE_SLOPE_Z
    );
    private static final double RIFT_PLANE_NX = -RIFT_PLANE_SLOPE_X / RIFT_PLANE_NORMAL_LEN;
    private static final double RIFT_PLANE_NY = 1.0 / RIFT_PLANE_NORMAL_LEN;
    private static final double RIFT_PLANE_NZ = -RIFT_PLANE_SLOPE_Z / RIFT_PLANE_NORMAL_LEN;

    /** 72 quarter-block (0.25m) half-profile steps matching dimensional_rift_effects.json eyeOpen.quarterSteps. */
    public static final int[] RIFT_QUARTER_STEPS = new int[] {
        1, 3, 3, 5, 7, 6, 6, 10, 9, 10,
        10, 13, 12, 16, 18, 17, 15, 12, 9, 18,
        16, 15, 16, 20, 20, 19, 19, 23, 24, 24,
        22, 21, 21, 22, 24, 24, 24, 23, 23, 18,
        12, 16, 18, 19, 20, 19, 21, 22, 22, 23,
        16, 14, 14, 17, 17, 16, 14, 11, 10, 9,
        10, 7, 8, 13, 9, 7, 6, 4, 4, 5, 2, 1
    };

    private static final double[] OPENING_HEIGHT_T = new double[] {
        270.0, 271.0, 272.0, 273.0, 274.0, 278.0, 283.0, 290.0
    };
    private static final double[] OPENING_HEIGHT_V = new double[] {
        0.0, 0.43, 0.82, 1.02, 1.08, 0.965, 1.012, 1.0
    };

    public record RiftCloseProgress(
        double lengthFrac,
        double openFrac,
        double stitchFrac,
        boolean dangerous
    ) {}

    public record RiftColumnQuad(
        int colIndex,
        double x0,
        double x1,
        double zMin,
        double zMax,
        double y00,
        double y10,
        double y11,
        double y01
    ) {}

    public static double riftPlaneY(double lx, double lz) {
        return RIFT_PLANE_INTERCEPT_Y + RIFT_PLANE_SLOPE_X * lx + RIFT_PLANE_SLOPE_Z * lz;
    }

    /** Opening slit growth curve (11.3 R7): t<40 -> 0.025, 40..230 smoothstep -> 1.0, t>=230 -> 1.0. */
    public static double computeOpeningGrowthFraction(double elapsedTicks) {
        if (elapsedTicks < 40.0) {
            return 0.025;
        }
        if (elapsedTicks >= 230.0) {
            return 1.0;
        }
        double p = (elapsedTicks - 40.0) / 190.0;
        return 0.025 + 0.975 * p * p * (3.0 - 2.0 * p);
    }

    /**
     * Opening eye-snap height factor (11.3 R7):
     * t<=270 -> 0; 270..274 piecewise linear; 274..290 piecewise smoothstep; t>=290 -> 1.0.
     */
    public static double computeOpeningHeightFactor(double elapsedTicks) {
        if (elapsedTicks <= OPENING_HEIGHT_T[0]) {
            return 0.0;
        }
        int last = OPENING_HEIGHT_T.length - 1;
        if (elapsedTicks >= OPENING_HEIGHT_T[last]) {
            return OPENING_HEIGHT_V[last];
        }
        for (int i = 0; i < last; i++) {
            double t0 = OPENING_HEIGHT_T[i];
            double t1 = OPENING_HEIGHT_T[i + 1];
            if (elapsedTicks >= t0 && elapsedTicks <= t1) {
                double p = (elapsedTicks - t0) / (t1 - t0);
                double k = (t1 <= 274.0) ? p : (p * p * (3.0 - 2.0 * p));
                return OPENING_HEIGHT_V[i] + (OPENING_HEIGHT_V[i + 1] - OPENING_HEIGHT_V[i]) * k;
            }
        }
        return 1.0;
    }

    /**
     * Computes real-time closing/collapsing progress:
     * <ul>
     *   <li>Normal 100t stitch: 0..20t in-place narrowing, 20..80t cross-stitch inward from both ends,
     *       80..100t zero-width afterglow fadeout.</li>
     *   <li>20t sudden collapse: 0..16t rapid in-place shrink to 0 (dangerous), 16..20t harmless afterglow.</li>
     * </ul>
     */
    public static RiftCloseProgress computeClosingProgress(
        double closeElapsedTicks,
        int totalCloseTicks,
        double startLengthFrac,
        double startOpenFrac,
        boolean collapsing
    ) {
        double sLen = Math.max(0.0, Math.min(1.0, startLengthFrac));
        double sOpen = Math.max(0.0, startOpenFrac);
        double t = Math.max(0.0, closeElapsedTicks);

        if (collapsing) {
            double dangerLimit = (totalCloseTicks == AscensionConstants.COLLAPSE_TICKS)
                ? AscensionConstants.COLLAPSE_DANGER_TICKS
                : Math.max(1.0, totalCloseTicks * 0.8);
            if (t >= dangerLimit || sLen <= 1e-4 || sOpen <= 1e-4) {
                return new RiftCloseProgress(0.0, 0.0, 1.0, false);
            }
            double p = t / dangerLimit;
            double openFrac = sOpen * Math.max(0.0, 1.0 - p * p);
            boolean dangerous = openFrac > 1e-4;
            return new RiftCloseProgress(dangerous ? sLen : 0.0, openFrac, p, dangerous);
        }

        double scale = totalCloseTicks > 0 ? (100.0 / totalCloseTicks) : 1.0;
        double nt = t * scale;
        if (sLen <= 1e-4 || sOpen <= 1e-4 || nt >= 80.0) {
            return new RiftCloseProgress(0.0, 0.0, 1.0, false);
        }
        if (nt < 20.0) {
            double p = nt / 20.0;
            double s = p * p * (3.0 - 2.0 * p);
            double openFrac = sOpen * (1.0 - 0.25 * s);
            return new RiftCloseProgress(sLen, openFrac, 0.0, openFrac > 1e-4);
        }
        double p = (nt - 20.0) / 60.0;
        double s = p * p * (3.0 - 2.0 * p);
        double lenFrac = sLen * Math.max(0.0, 1.0 - s);
        double openFrac = sOpen * 0.75 * Math.max(0.0, 1.0 - s);
        boolean dangerous = lenFrac > 1e-4 && openFrac > 1e-4;
        return new RiftCloseProgress(lenFrac, openFrac, s, dangerous);
    }

    /**
     * Builds the currently active 72-column block-step rift quads in station-local space.
     * Non-empty strictly for OPENING ({@code t >= 271}), READY, IGNITED_LOCKED, unstitched
     * CLOSING, and COLLAPSING first 16 ticks.
     */
    public static List<RiftColumnQuad> buildActiveRiftSurfaceColumns(
        @Nullable AscensionLedgerData.StationPhase phase,
        double elapsedTicks,
        double closeStartLenFrac,
        double closeStartOpenFrac
    ) {
        if (phase == null) {
            return List.of();
        }
        String phaseName = phase.name();
        boolean isOpening = "OPENING".equals(phaseName);
        boolean isSteady = "READY".equals(phaseName) || "IGNITED_LOCKED".equals(phaseName);
        boolean isClosing = "CLOSING".equals(phaseName);
        boolean isCollapsing = "COLLAPSING".equals(phaseName);

        if (!isOpening && !isSteady && !isClosing && !isCollapsing) {
            return List.of();
        }
        if (isOpening && elapsedTicks < AscensionConstants.RIFT_DANGER_FROM_TICK) {
            return List.of();
        }

        double lengthFrac = 1.0;
        double closeOpenScale = 1.0;
        if (isClosing) {
            RiftCloseProgress cp = computeClosingProgress(
                elapsedTicks, AscensionConstants.CLOSE_TICKS, closeStartLenFrac, closeStartOpenFrac, false
            );
            if (!cp.dangerous()) {
                return List.of();
            }
            lengthFrac = cp.lengthFrac();
            closeOpenScale = cp.openFrac();
        } else if (isCollapsing) {
            RiftCloseProgress cp = computeClosingProgress(
                elapsedTicks, AscensionConstants.COLLAPSE_TICKS, closeStartLenFrac, closeStartOpenFrac, true
            );
            if (!cp.dangerous()) {
                return List.of();
            }
            lengthFrac = cp.lengthFrac();
            closeOpenScale = cp.openFrac();
        } else if (isOpening) {
            lengthFrac = computeOpeningGrowthFraction(elapsedTicks);
        }

        double visibleHalfLen = lengthFrac * RIFT_HALF_LENGTH;
        if (visibleHalfLen <= 1e-4) {
            return List.of();
        }

        List<RiftColumnQuad> cols = new ArrayList<>(RIFT_COLUMN_COUNT);
        for (int i = 0; i < RIFT_COLUMN_COUNT; i++) {
            double rawX0 = -RIFT_HALF_LENGTH + i * RIFT_COLUMN_WIDTH;
            double rawX1 = rawX0 + RIFT_COLUMN_WIDTH;
            double absX = Math.min(Math.abs(rawX0), Math.abs(rawX1));
            if (absX >= visibleHalfLen - 1e-9) {
                continue;
            }
            double x0 = Math.max(rawX0, -visibleHalfLen);
            double x1 = Math.min(rawX1, visibleHalfLen);
            if (x1 - x0 <= 1e-6) {
                continue;
            }

            double zPosFull = RIFT_QUARTER_STEPS[i] * 0.25;
            double zNegFull = -RIFT_QUARTER_STEPS[(RIFT_COLUMN_COUNT - 1) - i] * 0.25;
            double zMid = 0.5 * (zPosFull + zNegFull);
            double halfSpan = 0.5 * (zPosFull - zNegFull);
            double u = Math.floor(absX * 2.0) / 36.0;

            double openFactor;
            if (isOpening) {
                double delayTicks = u * u;
                openFactor = computeOpeningHeightFactor(elapsedTicks - delayTicks);
            } else if (isSteady) {
                openFactor = 1.0;
            } else {
                openFactor = closeOpenScale;
            }

            double effHalfSpan = halfSpan * openFactor;
            if (effHalfSpan <= 1e-4) {
                continue;
            }
            double zMin = zMid - effHalfSpan;
            double zMax = zMid + effHalfSpan;
            double y00 = riftPlaneY(x0, zMin);
            double y10 = riftPlaneY(x1, zMin);
            double y11 = riftPlaneY(x1, zMax);
            double y01 = riftPlaneY(x0, zMax);
            cols.add(new RiftColumnQuad(i, x0, x1, zMin, zMax, y00, y10, y11, y01));
        }
        return cols.isEmpty() ? List.of() : Collections.unmodifiableList(cols);
    }

    /** Continuous double-precision inverse transform matching {@code DimensionalRiftSpec.localToWorld}. */
    public static Vec3 worldPointToLocal(BlockPos origin, @Nullable Direction facing, Vec3 worldPoint) {
        double dx = worldPoint.x - (origin.getX() + 0.5);
        double dy = worldPoint.y - origin.getY();
        double dz = worldPoint.z - (origin.getZ() + 0.5);
        return switch (normalizeHorizontal(facing)) {
            case SOUTH -> new Vec3(dx, dy, dz);
            case WEST -> new Vec3(dz, dy, -dx);
            case NORTH -> new Vec3(-dx, dy, -dz);
            case EAST -> new Vec3(-dz, dy, dx);
            default -> new Vec3(dx, dy, dz);
        };
    }

    /** Orthogonal axis-aligned world-to-local AABB transform (exact for all 4 horizontal facings). */
    public static AABB worldBoxToLocal(BlockPos origin, @Nullable Direction facing, AABB box) {
        double minDx = box.minX - (origin.getX() + 0.5);
        double maxDx = box.maxX - (origin.getX() + 0.5);
        double minDy = box.minY - origin.getY();
        double maxDy = box.maxY - origin.getY();
        double minDz = box.minZ - (origin.getZ() + 0.5);
        double maxDz = box.maxZ - (origin.getZ() + 0.5);
        return switch (normalizeHorizontal(facing)) {
            case SOUTH -> new AABB(minDx, minDy, minDz, maxDx, maxDy, maxDz);
            case WEST -> new AABB(minDz, minDy, -maxDx, maxDz, maxDy, -minDx);
            case NORTH -> new AABB(-maxDx, minDy, -maxDz, -minDx, maxDy, -minDz);
            case EAST -> new AABB(-maxDz, minDy, minDx, -minDz, maxDy, maxDx);
            default -> new AABB(minDx, minDy, minDz, maxDx, maxDy, maxDz);
        };
    }

    /**
     * Exact swept AABB vs 72-column tilted rift surface intersection (slab half-thickness
     * {@code halfThickness}), catching both stationary open-in-place overlap and high-speed
     * elytra punch-through across a single tick.
     */
    public static boolean intersectsSweptBoxWithRiftSurface(
        BlockPos origin,
        @Nullable Direction facing,
        @Nullable List<RiftColumnQuad> columns,
        @Nullable AABB prevBox,
        @Nullable AABB curBox,
        double halfThickness
    ) {
        if (origin == null || columns == null || columns.isEmpty() || prevBox == null || curBox == null) {
            return false;
        }
        double ht = Math.max(0.0, halfThickness);
        AABB localPrev = worldBoxToLocal(origin, facing, prevBox);
        AABB localCur = worldBoxToLocal(origin, facing, curBox);
        AABB unionBox = localPrev.minmax(localCur);

        double colMinX = Double.POSITIVE_INFINITY;
        double colMaxX = Double.NEGATIVE_INFINITY;
        double colMinZ = Double.POSITIVE_INFINITY;
        double colMaxZ = Double.NEGATIVE_INFINITY;
        double colMinY = Double.POSITIVE_INFINITY;
        double colMaxY = Double.NEGATIVE_INFINITY;
        for (RiftColumnQuad q : columns) {
            if (q.x0() < colMinX) colMinX = q.x0();
            if (q.x1() > colMaxX) colMaxX = q.x1();
            if (q.zMin() < colMinZ) colMinZ = q.zMin();
            if (q.zMax() > colMaxZ) colMaxZ = q.zMax();
            double qMinY = Math.min(Math.min(q.y00(), q.y10()), Math.min(q.y11(), q.y01()));
            double qMaxY = Math.max(Math.max(q.y00(), q.y10()), Math.max(q.y11(), q.y01()));
            if (qMinY < colMinY) colMinY = qMinY;
            if (qMaxY > colMaxY) colMaxY = qMaxY;
        }
        double yPad = ht * RIFT_PLANE_NORMAL_LEN;
        if (unionBox.maxX < colMinX - ht || unionBox.minX > colMaxX + ht
            || unionBox.maxZ < colMinZ - ht || unionBox.minZ > colMaxZ + ht
            || unionBox.maxY < colMinY - yPad || unionBox.minY > colMaxY + yPad) {
            return false;
        }

        // Analytic swept interval where box touches the infinite tilted rift slab
        double hx = Math.max(localPrev.getXsize(), localCur.getXsize()) * 0.5;
        double hy = Math.max(localPrev.getYsize(), localCur.getYsize()) * 0.5;
        double hz = Math.max(localPrev.getZsize(), localCur.getZsize()) * 0.5;
        double rBox = Math.abs(RIFT_PLANE_NX) * hx + Math.abs(RIFT_PLANE_NY) * hy + Math.abs(RIFT_PLANE_NZ) * hz;
        double slabLimit = ht + rBox;

        Vec3 c0 = localPrev.getCenter();
        Vec3 c1 = localCur.getCenter();
        double d0 = signedDistanceToRiftPlane(c0.x, c0.y, c0.z);
        double d1 = signedDistanceToRiftPlane(c1.x, c1.y, c1.z);
        double dd = d1 - d0;

        double sMin = 0.0;
        double sMax = 1.0;
        if (Math.abs(dd) < 1e-9) {
            if (Math.abs(d0) > slabLimit) {
                return false;
            }
        } else {
            double tA = (-slabLimit - d0) / dd;
            double tB = (slabLimit - d0) / dd;
            sMin = Math.max(0.0, Math.min(tA, tB));
            sMax = Math.min(1.0, Math.max(tA, tB));
            if (sMin > sMax) {
                return false;
            }
        }

        double moveSpan = c1.distanceTo(c0) * (sMax - sMin);
        int steps = Math.max(1, (int) Math.ceil(moveSpan / 0.125));
        if (steps > 256) {
            steps = 256;
        }
        for (int k = 0; k <= steps; k++) {
            double s = (steps == 0) ? sMin : (sMin + (sMax - sMin) * ((double) k / steps));
            AABB sample = lerpBox(localPrev, localCur, s);
            if (boxIntersectsAnyRiftColumn(sample, columns, ht, yPad)) {
                return true;
            }
        }
        return false;
    }

    /** Exact minimum 3D Euclidean distance from world {@code point} to the active 72-column rift surface. */
    public static double distanceToRiftSurface(
        BlockPos origin,
        @Nullable Direction facing,
        @Nullable List<RiftColumnQuad> columns,
        @Nullable Vec3 point
    ) {
        if (origin == null || columns == null || columns.isEmpty() || point == null) {
            return Double.POSITIVE_INFINITY;
        }
        Vec3 lp = worldPointToLocal(origin, facing, point);
        double sd = signedDistanceToRiftPlane(lp.x, lp.y, lp.z);
        double projX = lp.x - sd * RIFT_PLANE_NX;
        double projZ = lp.z - sd * RIFT_PLANE_NZ;
        double minDistSq = Double.POSITIVE_INFINITY;

        for (RiftColumnQuad q : columns) {
            if (projX >= q.x0() && projX <= q.x1() && projZ >= q.zMin() && projZ <= q.zMax()) {
                double dSq = sd * sd;
                if (dSq < minDistSq) {
                    minDistSq = dSq;
                }
                continue;
            }
            double e0 = distSqPointToSegment(lp.x, lp.y, lp.z, q.x0(), q.y00(), q.zMin(), q.x1(), q.y10(), q.zMin());
            if (e0 < minDistSq) minDistSq = e0;
            double e1 = distSqPointToSegment(lp.x, lp.y, lp.z, q.x1(), q.y10(), q.zMin(), q.x1(), q.y11(), q.zMax());
            if (e1 < minDistSq) minDistSq = e1;
            double e2 = distSqPointToSegment(lp.x, lp.y, lp.z, q.x1(), q.y11(), q.zMax(), q.x0(), q.y01(), q.zMax());
            if (e2 < minDistSq) minDistSq = e2;
            double e3 = distSqPointToSegment(lp.x, lp.y, lp.z, q.x0(), q.y01(), q.zMax(), q.x0(), q.y00(), q.zMin());
            if (e3 < minDistSq) minDistSq = e3;
        }
        return Double.isFinite(minDistSq) ? Math.sqrt(minDistSq) : Double.POSITIVE_INFINITY;
    }

    private static double signedDistanceToRiftPlane(double lx, double ly, double lz) {
        return (ly - riftPlaneY(lx, lz)) / RIFT_PLANE_NORMAL_LEN;
    }

    private static AABB lerpBox(AABB a, AABB b, double s) {
        double t = Math.max(0.0, Math.min(1.0, s));
        return new AABB(
            a.minX + (b.minX - a.minX) * t,
            a.minY + (b.minY - a.minY) * t,
            a.minZ + (b.minZ - a.minZ) * t,
            a.maxX + (b.maxX - a.maxX) * t,
            a.maxY + (b.maxY - a.maxY) * t,
            a.maxZ + (b.maxZ - a.maxZ) * t
        );
    }

    private static boolean boxIntersectsAnyRiftColumn(AABB box, List<RiftColumnQuad> columns, double ht, double yPad) {
        double htSq = ht * ht;
        for (RiftColumnQuad q : columns) {
            if (box.maxX < q.x0() - ht || box.minX > q.x1() + ht
                || box.maxZ < q.zMin() - ht || box.minZ > q.zMax() + ht) {
                continue;
            }
            // 1. Direct XZ overlap with exact tilted slab Y bounds
            double ix0 = Math.max(box.minX, q.x0());
            double ix1 = Math.min(box.maxX, q.x1());
            double iz0 = Math.max(box.minZ, q.zMin());
            double iz1 = Math.min(box.maxZ, q.zMax());
            if (ix0 <= ix1 && iz0 <= iz1) {
                double pyMin = riftPlaneY(ix0, iz1);
                double pyMax = riftPlaneY(ix1, iz0);
                if (box.maxY >= pyMin - yPad && box.minY <= pyMax + yPad) {
                    return true;
                }
            }
            // 2. Rounded edge tolerance within halfThickness of column border
            double cx = clamp(0.5 * (box.minX + box.maxX), q.x0(), q.x1());
            double cz = clamp(0.5 * (box.minZ + box.maxZ), q.zMin(), q.zMax());
            if (distSqPointToBox(cx, riftPlaneY(cx, cz), cz, box) <= htSq) {
                return true;
            }
            double[] testXs = new double[]{ clamp(box.minX, q.x0(), q.x1()), clamp(box.maxX, q.x0(), q.x1()) };
            double[] testZs = new double[]{ clamp(box.minZ, q.zMin(), q.zMax()), clamp(box.maxZ, q.zMin(), q.zMax()) };
            for (double tx : testXs) {
                for (double tz : testZs) {
                    if (distSqPointToBox(tx, riftPlaneY(tx, tz), tz, box) <= htSq) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static double distSqPointToBox(double px, double py, double pz, AABB box) {
        double dx = px < box.minX ? (box.minX - px) : (px > box.maxX ? (px - box.maxX) : 0.0);
        double dy = py < box.minY ? (box.minY - py) : (py > box.maxY ? (py - box.maxY) : 0.0);
        double dz = pz < box.minZ ? (box.minZ - pz) : (pz > box.maxZ ? (pz - box.maxZ) : 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private static double distSqPointToSegment(
        double px, double py, double pz,
        double ax, double ay, double az,
        double bx, double by, double bz
    ) {
        double abx = bx - ax;
        double aby = by - ay;
        double abz = bz - az;
        double apx = px - ax;
        double apy = py - ay;
        double apz = pz - az;
        double lenSq = abx * abx + aby * aby + abz * abz;
        double t = lenSq <= 1e-12 ? 0.0 : clamp((apx * abx + apy * aby + apz * abz) / lenSq, 0.0, 1.0);
        double cx = ax + t * abx;
        double cy = ay + t * aby;
        double cz = az + t * abz;
        double dx = px - cx;
        double dy = py - cy;
        double dz = pz - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
