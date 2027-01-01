package com.cmnh.curvymagic.client;

import com.cmnh.curvymagic.ascension.AscensionConstants;
import com.cmnh.curvymagic.ascension.AscensionGeometry;
import com.cmnh.curvymagic.ascension.AscensionLedgerData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Data-driven specification, pure boundary math, LOD selector, and 4-way rotated bounding-box
 * evaluator for the 36x12 seven-color Dimensional Ascension Station rift renderer.
 *
 * <p>Intentionally free of client-only classes so offline JVM regression suites can load and
 * verify JSON parsing, boundary equations, LOD tiers, and rotated AABBs headlessly.</p>
 */
public final class DimensionalRiftSpec {
    public static final String RESOURCE_PATH = AscensionConstants.RIFT_EFFECTS_RESOURCE_PATH;
    public static final double TAU = Math.PI * 2.0;

    private static final Pattern PLANE_PATTERN = Pattern.compile(
        "y=([+-]?[0-9]+(?:\\.[0-9]+)?)([+-][0-9]+(?:\\.[0-9]+)?)\\*x([+-][0-9]+(?:\\.[0-9]+)?)\\*z"
    );

    public record RouteVisualSpec(
        int index,
        String dimension,
        String name,
        String eyeId,
        String label,
        String primaryColorHex,
        String edgeColorHex,
        int primaryColor,
        int edgeColor,
        String stage,
        int tier,
        double amplitude,
        String pupilType
    ) {}

    private static volatile DimensionalRiftSpec cachedInstance;

    private final String schema;
    private final String status;
    private final String blueprintSha256;
    private final List<RouteVisualSpec> routes;
    private final double[] center;
    private final double[] halfAxes;
    private final String planeExpr;
    private final double planeInterceptY;
    private final double planeSlopeX;
    private final double planeSlopeZ;
    private final double throatRadius;
    private final double flightY;
    private final int openTicks;
    private final int windowTicks;
    private final int closeTicks;
    private final int collapseTicks;
    private final int pulsePeriodTicks;
    private final int[] pulseOffsetTicks;
    private final int[] lod;
    private final int[] segments;
    private final int[] filaments;
    private final int[] dust;
    private final int[] fragments;
    private final double[] boundsMin;
    private final double[] boundsMax;
    private final double[] rims;
    private final List<double[]> innerTips;
    private final List<double[]> outerTips;
    private final List<double[]> wingTips;
    private final double[] outerTetherU;
    private final double[] innerTetherU;
    private final int wingOffsetTicks;
    private final int[] quarterSteps;
    private final double[] eyePos;
    private final double eyeBob;
    private final double spinRadPerSec;
    private final int ambientDebris;

    private DimensionalRiftSpec(
        String schema,
        String status,
        String blueprintSha256,
        List<RouteVisualSpec> routes,
        double[] center,
        double[] halfAxes,
        String planeExpr,
        double planeInterceptY,
        double planeSlopeX,
        double planeSlopeZ,
        double throatRadius,
        double flightY,
        int openTicks,
        int windowTicks,
        int closeTicks,
        int collapseTicks,
        int pulsePeriodTicks,
        int[] pulseOffsetTicks,
        int[] lod,
        int[] segments,
        int[] filaments,
        int[] dust,
        int[] fragments,
        double[] boundsMin,
        double[] boundsMax,
        double[] rims,
        List<double[]> innerTips,
        List<double[]> outerTips,
        List<double[]> wingTips,
        double[] outerTetherU,
        double[] innerTetherU,
        int wingOffsetTicks,
        int[] quarterSteps,
        double[] eyePos,
        double eyeBob,
        double spinRadPerSec,
        int ambientDebris
    ) {
        this.schema = schema;
        this.status = status;
        this.blueprintSha256 = blueprintSha256;
        this.routes = Collections.unmodifiableList(routes);
        this.center = center;
        this.halfAxes = halfAxes;
        this.planeExpr = planeExpr;
        this.planeInterceptY = planeInterceptY;
        this.planeSlopeX = planeSlopeX;
        this.planeSlopeZ = planeSlopeZ;
        this.throatRadius = throatRadius;
        this.flightY = flightY;
        this.openTicks = openTicks;
        this.windowTicks = windowTicks;
        this.closeTicks = closeTicks;
        this.collapseTicks = collapseTicks;
        this.pulsePeriodTicks = pulsePeriodTicks;
        this.pulseOffsetTicks = pulseOffsetTicks;
        this.lod = lod;
        this.segments = segments;
        this.filaments = filaments;
        this.dust = dust;
        this.fragments = fragments;
        this.boundsMin = boundsMin;
        this.boundsMax = boundsMax;
        this.rims = rims;
        this.innerTips = Collections.unmodifiableList(innerTips);
        this.outerTips = Collections.unmodifiableList(outerTips);
        this.wingTips = Collections.unmodifiableList(wingTips);
        this.outerTetherU = outerTetherU;
        this.innerTetherU = innerTetherU;
        this.wingOffsetTicks = wingOffsetTicks;
        this.quarterSteps = quarterSteps;
        this.eyePos = eyePos;
        this.eyeBob = eyeBob;
        this.spinRadPerSec = spinRadPerSec;
        this.ambientDebris = ambientDebris;
    }

    /** Lazy-loads and caches the frozen rift effects specification from classpath. */
    public static DimensionalRiftSpec getInstance() {
        DimensionalRiftSpec cur = cachedInstance;
        if (cur != null) {
            return cur;
        }
        synchronized (DimensionalRiftSpec.class) {
            cur = cachedInstance;
            if (cur != null) {
                return cur;
            }
            cur = loadEmbedded();
            cachedInstance = cur;
            return cur;
        }
    }

    /** Alias for {@link #getInstance()} matching {@link MultiblockEffectsSpec#getEmbedded()}. */
    public static DimensionalRiftSpec getEmbedded() {
        return getInstance();
    }

    /** Reads and parses {@value #RESOURCE_PATH} directly from classpath without caching. */
    public static DimensionalRiftSpec loadEmbedded() {
        try (InputStream in = DimensionalRiftSpec.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing embedded dimensional rift spec: " + RESOURCE_PATH);
            }
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return loadFromJson(json);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed reading embedded dimensional rift spec", ex);
        }
    }

    /** Parses a {@code dimensional_rift_effects.json} payload (offline JVM test entrypoint). */
    public static DimensionalRiftSpec loadFromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Dimensional rift effects JSON is empty");
        }
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();

        String schema = root.has("schema") ? root.get("schema").getAsString() : "cmnh.tear/11.2";
        String status = root.has("status") ? root.get("status").getAsString() : "";
        String blueprintSha = root.has("blueprintSHA256") ? root.get("blueprintSHA256").getAsString() : "";

        List<RouteVisualSpec> routes = new ArrayList<>();
        JsonArray routesArr = root.getAsJsonArray("routes");
        if (routesArr == null || routesArr.isEmpty()) {
            throw new IllegalArgumentException("Dimensional rift effects JSON missing 'routes'");
        }
        for (int i = 0; i < routesArr.size(); i++) {
            JsonObject r = routesArr.get(i).getAsJsonObject();
            String primaryHex = r.get("color").getAsString();
            String edgeHex = r.get("edge").getAsString();
            routes.add(new RouteVisualSpec(
                i,
                r.get("dimension").getAsString(),
                r.has("name") ? r.get("name").getAsString() : "",
                r.has("eye") ? r.get("eye").getAsString() : "",
                r.has("label") ? r.get("label").getAsString() : "",
                primaryHex,
                edgeHex,
                parseHexColor(primaryHex),
                parseHexColor(edgeHex),
                r.has("stage") ? r.get("stage").getAsString() : "inner",
                r.has("tier") ? r.get("tier").getAsInt() : 1,
                r.get("amplitude").getAsDouble(),
                r.has("pupil") ? r.get("pupil").getAsString() : ""
            ));
        }

        double[] center = parseDoubleArray(root.getAsJsonArray("center"), 3);
        double[] halfAxes = parseDoubleArray(root.getAsJsonArray("halfAxes"), 2);

        String planeExpr = root.has("plane") ? root.get("plane").getAsString() : "y=23+0.10*x-0.19*z";
        double planeY = center[1];
        double planeSx = 0.10;
        double planeSz = -0.19;
        String compactPlane = planeExpr.replace(" ", "");
        Matcher m = PLANE_PATTERN.matcher(compactPlane);
        if (m.matches()) {
            planeY = Double.parseDouble(m.group(1));
            planeSx = Double.parseDouble(m.group(2));
            planeSz = Double.parseDouble(m.group(3));
        }

        double throatRadius = root.has("throatRadius") ? root.get("throatRadius").getAsDouble() : 1.5;
        double flightY = root.has("flightY") ? root.get("flightY").getAsDouble() : 23.0;

        JsonObject ticksObj = root.getAsJsonObject("ticks");
        int openTicks = root.has("openTicks")
            ? root.get("openTicks").getAsInt()
            : (ticksObj != null && ticksObj.has("open") ? ticksObj.get("open").getAsInt() : AscensionConstants.OPEN_TICKS);
        int windowTicks = root.has("windowTicks")
            ? root.get("windowTicks").getAsInt()
            : (ticksObj != null && ticksObj.has("window") ? ticksObj.get("window").getAsInt() : AscensionConstants.WINDOW_TICKS);
        int closeTicks = root.has("closeTicks")
            ? root.get("closeTicks").getAsInt()
            : (ticksObj != null && ticksObj.has("close") ? ticksObj.get("close").getAsInt() : AscensionConstants.CLOSE_TICKS);
        int collapseTicks = root.has("collapseTicks")
            ? root.get("collapseTicks").getAsInt()
            : (ticksObj != null && ticksObj.has("collapse") ? ticksObj.get("collapse").getAsInt() : AscensionConstants.COLLAPSE_TICKS);
        int pulsePeriodTicks = root.has("pulsePeriodTicks")
            ? root.get("pulsePeriodTicks").getAsInt()
            : (ticksObj != null && ticksObj.has("pulsePeriod") ? ticksObj.get("pulsePeriod").getAsInt() : 24);
        int[] pulseOffsetTicks = root.has("pulseOffsetTicks")
            ? parseIntArray(root.getAsJsonArray("pulseOffsetTicks"), 4)
            : (ticksObj != null && ticksObj.has("pulseOffset")
                ? parseIntArray(ticksObj.getAsJsonArray("pulseOffset"), 4)
                : new int[] {0, 6, 12, 18});

        int[] lod = parseIntArray(root.getAsJsonArray("lod"), 3);
        int[] segments = parseIntArray(root.getAsJsonArray("segments"), 3);
        int[] dust = parseIntArray(root.getAsJsonArray("dust"), 3);
        int[] fragments = parseIntArray(root.getAsJsonArray("fragments"), 3);

        JsonArray boundsArr = root.getAsJsonArray("bounds");
        double[] boundsMin = parseDoubleArray(boundsArr.get(0).getAsJsonArray(), 3);
        double[] boundsMax = parseDoubleArray(boundsArr.get(1).getAsJsonArray(), 3);

        List<double[]> innerTips = parseVec3List(root.getAsJsonArray("innerTips"));
        List<double[]> outerTips = parseVec3List(root.getAsJsonArray("outerTips"));

        JsonObject tethersObj = root.getAsJsonObject("tethers");
        List<double[]> wingTips = (tethersObj != null && tethersObj.has("wingTips"))
            ? parseVec3List(tethersObj.getAsJsonArray("wingTips"))
            : List.of(new double[] {-17.0, 10.0, 0.0}, new double[] {17.0, 10.0, 0.0});
        double[] outerTetherU = (tethersObj != null && tethersObj.has("outerU"))
            ? parseDoubleArray(tethersObj.getAsJsonArray("outerU"), 6)
            : new double[] {-0.64, -0.48, 0.64, 0.48, -1.0, 1.0};
        double[] innerTetherU = (tethersObj != null && tethersObj.has("innerU"))
            ? parseDoubleArray(tethersObj.getAsJsonArray("innerU"), 4)
            : new double[] {-0.72, -0.36, 0.72, 0.36};
        int wingOffsetTicks = (tethersObj != null && tethersObj.has("wingOffsetTicks"))
            ? tethersObj.get("wingOffsetTicks").getAsInt()
            : 3;

        JsonObject eyeOpenObj = root.getAsJsonObject("eyeOpen");
        int[] quarterSteps;
        if (eyeOpenObj != null && eyeOpenObj.has("quarterSteps")
            && eyeOpenObj.getAsJsonArray("quarterSteps").size() == AscensionGeometry.RIFT_COLUMN_COUNT) {
            quarterSteps = parseIntArray(eyeOpenObj.getAsJsonArray("quarterSteps"), AscensionGeometry.RIFT_COLUMN_COUNT);
        } else {
            quarterSteps = AscensionGeometry.RIFT_QUARTER_STEPS.clone();
        }

        JsonObject proc = root.getAsJsonObject("procedural");
        double[] rims = proc != null && proc.has("rims")
            ? parseDoubleArray(proc.getAsJsonArray("rims"), 4)
            : new double[] {1.0, 1.04, 1.08, 1.12};
        int[] filaments = proc != null && proc.has("filaments")
            ? parseIntArray(proc.getAsJsonArray("filaments"), 3)
            : new int[] {25, 10, 0};
        double[] eyePos = proc != null && proc.has("eye")
            ? parseDoubleArray(proc.getAsJsonArray("eye"), 3)
            : new double[] {0.0, 5.2, 18.0};
        double eyeBob = proc != null && proc.has("eyeBob") ? proc.get("eyeBob").getAsDouble() : 0.16;
        double spinRadPerSec = proc != null && proc.has("spinRadPerSec") ? proc.get("spinRadPerSec").getAsDouble() : 0.07;
        int ambientDebris = proc != null && proc.has("ambientDebris") ? proc.get("ambientDebris").getAsInt() : 8;

        return new DimensionalRiftSpec(
            schema, status, blueprintSha, routes,
            center, halfAxes,
            planeExpr, planeY, planeSx, planeSz,
            throatRadius, flightY,
            openTicks, windowTicks, closeTicks, collapseTicks,
            pulsePeriodTicks, pulseOffsetTicks,
            lod, segments, filaments, dust, fragments,
            boundsMin, boundsMax,
            rims, innerTips, outerTips, wingTips,
            outerTetherU, innerTetherU, wingOffsetTicks, quarterSteps,
            eyePos, eyeBob, spinRadPerSec, ambientDebris
        );
    }

    // -------------------------------------------------------------------------
    // Frozen Procedural Boundary Math & Pure Geometry Functions
    // -------------------------------------------------------------------------

    /**
     * Deterministic uniform noise in {@code [0.0, 1.0)} keyed by {@code (seed, bucket)}.
     * Matches the periodic 96-bucket wrap {@code round(96*a/tau) % 96} in {@code dimensional_rift_effects.json}.
     */
    public static double deterministicNoise(long seed, int bucket) {
        int wrapped = Math.floorMod(bucket, 96);
        long z = seed ^ (0x9E3779B97F4A7C15L * (wrapped + 1L));
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (z >>> 11) * 0x1.0p-53;
    }

    /**
     * Evaluates the frozen rift boundary perturbation scalar {@code k(a, t, amplitude, seed)}:
     * {@code amplitude * (0.034*sin(9a+1.3t) + 0.054*sin(21a-t) + 0.037*cos(37a+0.6t) + 0.17*(noise(seed, round(96a/tau)%96) - 0.5))}.
     */
    public static double evalBoundaryPerturbation(double a, double t, double amplitude, long seed) {
        int bucket = Math.floorMod((int) Math.round(96.0 * a / TAU), 96);
        double noise = deterministicNoise(seed, bucket);
        return amplitude * (
            0.034 * Math.sin(9.0 * a + 1.3 * t)
            + 0.054 * Math.sin(21.0 * a - t)
            + 0.037 * Math.cos(37.0 * a + 0.6 * t)
            + 0.17 * (noise - 0.5)
        );
    }

    /**
     * Evaluates the frozen 36x12 tilted rift boundary point in station-local coordinates:
     * <ul>
     *   <li>{@code x = 18 * cos(a) * f * (1 + 0.6*k)}</li>
     *   <li>{@code z = 6 * sin(a) * f * (1 + 1.5*k)}</li>
     *   <li>{@code y = 23 + 0.10*x - 0.19*z + 0.31*amplitude*f*cos(13a + t) + offset}</li>
     * </ul>
     */
    public static Vec3 evalRiftBoundary(double a, double t, double amplitude, double f, long seed, double offset) {
        double k = evalBoundaryPerturbation(a, t, amplitude, seed);
        double x = 18.0 * Math.cos(a) * f * (1.0 + 0.6 * k);
        double z = 6.0 * Math.sin(a) * f * (1.0 + 1.5 * k);
        double y = 23.0 + 0.10 * x - 0.19 * z + 0.31 * amplitude * f * Math.cos(13.0 * a + t) + offset;
        return new Vec3(x, y, z);
    }

    /**
     * Evaluates the tilted rift plane height {@code y = 23 + 0.10*x - 0.19*z} in local space.
     */
    public double evalPlaneY(double x, double z) {
        return planeInterceptY + planeSlopeX * x + planeSlopeZ * z;
    }

    /**
     * Selects LOD level from camera distance:
     * <ul>
     *   <li>{@code 0}: near ({@code dist <= lod[0]}, default {@code <= 48})</li>
     *   <li>{@code 1}: mid ({@code dist <= lod[1]}, default {@code <= 96})</li>
     *   <li>{@code 2}: far ({@code dist <= lod[2]}, default {@code <= 160})</li>
     *   <li>{@code -1}: culled ({@code dist > lod[2]} or {@code NaN})</li>
     * </ul>
     */
    public int selectLodLevel(double dist) {
        if (Double.isNaN(dist) || dist > lod[2]) {
            return -1;
        }
        if (dist <= lod[0]) {
            return 0;
        }
        if (dist <= lod[1]) {
            return 1;
        }
        return 2;
    }

    /**
     * Computes the world-space AABB for the local rift bounds {@code [[-30,-1,-26],[30,34,28]]}
     * rotated by {@code facing} around {@code origin} using the station's exact 4-way rotation.
     */
    public AABB computeWorldBounds(BlockPos origin, @Nullable Direction facing) {
        return computeWorldBounds(origin, facing, boundsMin, boundsMax);
    }

    /**
     * Pure 4-way rotated world bounding box calculation for arbitrary local min/max bounds.
     */
    public static AABB computeWorldBounds(
        BlockPos origin,
        @Nullable Direction facing,
        double[] min,
        double[] max
    ) {
        Objects.requireNonNull(origin, "origin");
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        double[] xs = {min[0], max[0]};
        double[] zs = {min[2], max[2]};

        double minWx = Double.POSITIVE_INFINITY;
        double maxWx = Double.NEGATIVE_INFINITY;
        double minWz = Double.POSITIVE_INFINITY;
        double maxWz = Double.NEGATIVE_INFINITY;

        for (double lx : xs) {
            for (double lz : zs) {
                double rx = rotateLocalX(lx, lz, dir);
                double rz = rotateLocalZ(lx, lz, dir);
                if (rx < minWx) minWx = rx;
                if (rx > maxWx) maxWx = rx;
                if (rz < minWz) minWz = rz;
                if (rz > maxWz) maxWz = rz;
            }
        }

        return new AABB(
            origin.getX() + minWx,
            origin.getY() + min[1],
            origin.getZ() + minWz,
            origin.getX() + maxWx + 1.0,
            origin.getY() + max[1] + 1.0,
            origin.getZ() + maxWz + 1.0
        );
    }

    /** Converts a station-local coordinate into world space relative to launch-shaft base origin {@code O}. */
    public static Vec3 localToWorld(BlockPos origin, @Nullable Direction facing, double lx, double ly, double lz) {
        Direction dir = AscensionGeometry.normalizeHorizontal(facing);
        return new Vec3(
            origin.getX() + 0.5 + rotateLocalX(lx, lz, dir),
            origin.getY() + ly,
            origin.getZ() + 0.5 + rotateLocalZ(lx, lz, dir)
        );
    }

    /** Matches {@link AscensionGeometry#localToWorldOffset(int, int, int, Direction)} horizontal X rotation. */
    public static double rotateLocalX(double lx, double lz, Direction facing) {
        return switch (AscensionGeometry.normalizeHorizontal(facing)) {
            case SOUTH -> lx;
            case WEST -> -lz;
            case NORTH -> -lx;
            case EAST -> lz;
            default -> lx;
        };
    }

    /** Matches {@link AscensionGeometry#localToWorldOffset(int, int, int, Direction)} horizontal Z rotation. */
    public static double rotateLocalZ(double lx, double lz, Direction facing) {
        return switch (AscensionGeometry.normalizeHorizontal(facing)) {
            case SOUTH -> lz;
            case WEST -> lx;
            case NORTH -> -lz;
            case EAST -> -lx;
            default -> lz;
        };
    }

    /**
     * Yaw angle (degrees) for {@code Axis.YP.rotationDegrees(yaw)} that matches
     * {@link #rotateLocalX} and {@link #rotateLocalZ} for all 4 horizontal facings.
     */
    public static float facingYawDegrees(@Nullable Direction facing) {
        return switch (AscensionGeometry.normalizeHorizontal(facing)) {
            case SOUTH -> 0.0f;
            case WEST -> -90.0f;
            case NORTH -> 180.0f;
            case EAST -> 90.0f;
            default -> 0.0f;
        };
    }

    /**
     * Evaluates rift expansion factor {@code f in [0, 1]} for the current station phase and elapsed ticks
     * aligned with spec 11.3 R7 (300t opening, always-open steady state, 100t stitch, 20t collapse).
     */
    public double computePhaseScale(
        AscensionLedgerData.StationPhase phase,
        double elapsedTicks,
        float chargeRatio
    ) {
        if (phase == null) {
            return 0.0;
        }
        return switch (phase) {
            case IDLE, EYE_LOADED -> 0.0;
            case CHARGING -> {
                double c = Math.max(0.0, Math.min(1.0, chargeRatio));
                yield c <= 0.0 ? 0.0 : (0.08 + 0.20 * c);
            }
            case OPENING -> {
                double growth = AscensionGeometry.computeOpeningGrowthFraction(elapsedTicks);
                double height = AscensionGeometry.computeOpeningHeightFactor(elapsedTicks);
                yield Math.max(0.025, Math.max(growth * 0.45, Math.min(1.08, height)));
            }
            case READY, IGNITED_LOCKED -> 1.0;
            case CLOSING -> {
                double p = Math.max(0.0, Math.min(1.0, elapsedTicks / Math.max(1.0, closeTicks)));
                yield Math.max(0.0, 1.0 - p);
            }
            case COLLAPSING -> {
                double p = Math.max(0.0, Math.min(1.0, elapsedTicks / Math.max(1.0, collapseTicks)));
                yield Math.max(0.0, 1.0 - p);
            }
        };
    }

    /** Shared server/client opening slit growth fraction (11.3 R7). */
    public double computeOpeningGrowthFraction(double elapsedTicks) {
        return AscensionGeometry.computeOpeningGrowthFraction(elapsedTicks);
    }

    /** Shared server/client opening eye-snap height factor (11.3 R7). */
    public double computeOpeningHeightFactor(double elapsedTicks) {
        return AscensionGeometry.computeOpeningHeightFactor(elapsedTicks);
    }

    /** Shared server/client 100t stitch / 20t collapse progress (11.3 R7). */
    public AscensionGeometry.RiftCloseProgress computeClosingProgress(
        double closeElapsedTicks,
        double startLengthFrac,
        double startOpenFrac,
        boolean collapsing
    ) {
        return AscensionGeometry.computeClosingProgress(
            closeElapsedTicks,
            collapsing ? collapseTicks : closeTicks,
            startLengthFrac,
            startOpenFrac,
            collapsing
        );
    }

    /** Shared server/client 72-column active rift surface contour (100% identical to server hazard). */
    public List<AscensionGeometry.RiftColumnQuad> buildActiveRiftSurfaceColumns(
        AscensionLedgerData.StationPhase phase,
        double elapsedTicks,
        double closeStartLenFrac,
        double closeStartOpenFrac
    ) {
        return AscensionGeometry.buildActiveRiftSurfaceColumns(phase, elapsedTicks, closeStartLenFrac, closeStartOpenFrac);
    }

    /** 24-tick cyclic energy pulse travel fraction {@code [0, 1)} for beam {@code beamIndex} (wings delayed by {@code wingOffsetTicks}). */
    public double computeBeamPulseProgress(double elapsedTicks, int beamIndex, boolean isWing) {
        int period = Math.max(1, pulsePeriodTicks);
        int offset = (pulseOffsetTicks != null && pulseOffsetTicks.length > 0)
            ? pulseOffsetTicks[Math.floorMod(beamIndex, pulseOffsetTicks.length)]
            : 0;
        if (isWing) {
            offset += wingOffsetTicks;
        }
        double shifted = elapsedTicks - offset;
        double mod = shifted - Math.floor(shifted / period) * period;
        return mod / period;
    }

    public static int parseHexColor(String hex) {
        String s = hex.startsWith("#") ? hex.substring(1) : hex;
        return Integer.parseInt(s, 16) & 0xFFFFFF;
    }

    // -------------------------------------------------------------------------
    // Accessors
    // -------------------------------------------------------------------------

    public String schema() {
        return schema;
    }

    public String status() {
        return status;
    }

    public String blueprintSha256() {
        return blueprintSha256;
    }

    public List<RouteVisualSpec> routes() {
        return routes;
    }

    public RouteVisualSpec routeAt(int routeIndex) {
        if (routeIndex < 0 || routeIndex >= routes.size()) {
            return routes.get(0);
        }
        return routes.get(routeIndex);
    }

    public double centerX() {
        return center[0];
    }

    public double centerY() {
        return center[1];
    }

    public double centerZ() {
        return center[2];
    }

    public double[] center() {
        return center.clone();
    }

    public double halfAxisX() {
        return halfAxes[0];
    }

    public double halfAxisZ() {
        return halfAxes[1];
    }

    public double[] halfAxes() {
        return halfAxes.clone();
    }

    public String planeExpr() {
        return planeExpr;
    }

    public double planeInterceptY() {
        return planeInterceptY;
    }

    public double planeSlopeX() {
        return planeSlopeX;
    }

    public double planeSlopeZ() {
        return planeSlopeZ;
    }

    public double throatRadius() {
        return throatRadius;
    }

    public double flightY() {
        return flightY;
    }

    public int openTicks() {
        return openTicks;
    }

    public int windowTicks() {
        return windowTicks;
    }

    public int closeTicks() {
        return closeTicks;
    }

    public int collapseTicks() {
        return collapseTicks;
    }

    public int pulsePeriodTicks() {
        return pulsePeriodTicks;
    }

    public int[] pulseOffsetTicks() {
        return pulseOffsetTicks.clone();
    }

    public List<double[]> wingTips() {
        return wingTips;
    }

    public double[] outerTetherU() {
        return outerTetherU.clone();
    }

    public double[] innerTetherU() {
        return innerTetherU.clone();
    }

    public int wingOffsetTicks() {
        return wingOffsetTicks;
    }

    public int[] quarterSteps() {
        return quarterSteps.clone();
    }

    public int[] lod() {
        return lod.clone();
    }

    public int[] segments() {
        return segments.clone();
    }

    public int[] filaments() {
        return filaments.clone();
    }

    public int[] dust() {
        return dust.clone();
    }

    public int[] fragments() {
        return fragments.clone();
    }

    public int segmentsForLod(int lodLevel) {
        return (lodLevel < 0 || lodLevel >= segments.length) ? 0 : segments[lodLevel];
    }

    public int filamentsForLod(int lodLevel) {
        return (lodLevel < 0 || lodLevel >= filaments.length) ? 0 : filaments[lodLevel];
    }

    public int dustForLod(int lodLevel) {
        return (lodLevel < 0 || lodLevel >= dust.length) ? 0 : dust[lodLevel];
    }

    public int fragmentsForLod(int lodLevel) {
        return (lodLevel < 0 || lodLevel >= fragments.length) ? 0 : fragments[lodLevel];
    }

    public double[] boundsMin() {
        return boundsMin.clone();
    }

    public double[] boundsMax() {
        return boundsMax.clone();
    }

    public double[] rims() {
        return rims.clone();
    }

    public List<double[]> innerTips() {
        return innerTips;
    }

    public List<double[]> outerTips() {
        return outerTips;
    }

    public double[] eyePos() {
        return eyePos.clone();
    }

    public double eyeX() {
        return eyePos[0];
    }

    public double eyeY() {
        return eyePos[1];
    }

    public double eyeZ() {
        return eyePos[2];
    }

    public double eyeBob() {
        return eyeBob;
    }

    public double spinRadPerSec() {
        return spinRadPerSec;
    }

    public int ambientDebris() {
        return ambientDebris;
    }

    // -------------------------------------------------------------------------
    // Parsing Helpers
    // -------------------------------------------------------------------------

    private static double[] parseDoubleArray(JsonArray arr, int expectedLen) {
        if (arr == null || arr.size() < expectedLen) {
            throw new IllegalArgumentException("Expected JSON array of length >= " + expectedLen);
        }
        double[] out = new double[arr.size()];
        for (int i = 0; i < arr.size(); i++) {
            out[i] = arr.get(i).getAsDouble();
        }
        return out;
    }

    private static int[] parseIntArray(JsonArray arr, int expectedLen) {
        if (arr == null || arr.size() < expectedLen) {
            throw new IllegalArgumentException("Expected JSON int array of length >= " + expectedLen);
        }
        int[] out = new int[arr.size()];
        for (int i = 0; i < arr.size(); i++) {
            out[i] = arr.get(i).getAsInt();
        }
        return out;
    }

    private static List<double[]> parseVec3List(JsonArray arr) {
        List<double[]> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (JsonElement el : arr) {
            list.add(parseDoubleArray(el.getAsJsonArray(), 3));
        }
        return list;
    }
}
