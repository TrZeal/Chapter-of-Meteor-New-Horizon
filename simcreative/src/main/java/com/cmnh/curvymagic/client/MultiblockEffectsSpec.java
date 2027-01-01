package com.cmnh.curvymagic.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Pure data-driven loader and geometry/curve/LOD evaluator for the frozen
 * {@code 10-特效渲染规格.json} specification bundled at
 * {@code /assets/cmnh/multiblock_effects.json}.
 *
 * <p>Intentionally free of {@code @OnlyIn(Dist.CLIENT)} and client-only classes
 * so offline JVM regression suites can verify every coordinate transform, curve,
 * LOD threshold, state transition, and bounding box headlessly.</p>
 */
public final class MultiblockEffectsSpec {
    public static final String RESOURCE_PATH = "/assets/cmnh/multiblock_effects.json";

    public enum VisualState {
        OFF,
        IDLE,
        WORKING
    }

    public record LodTier(double until, int segments, double particles) {}

    public record CubeMotion(double degPerTickX, double degPerTickY, double degPerTickZ, float alpha) {}

    public record RotatingCubeSpec(
        double edge,
        double tiltX,
        double tiltY,
        double tiltZ,
        String texture,
        String kind,
        int tintRgb,
        double lineWidth,
        CubeMotion idle,
        CubeMotion working
    ) {}

    public record RingSpec(
        double radius,
        double tiltX,
        double tiltZ,
        double periodTicks,
        double width
    ) {}

    public record BeamSpec(
        double startX, double startY, double startZ,
        double endX, double endY, double endZ,
        double width,
        int colorIndex
    ) {}

    public record MovingPartSpec(
        String name,
        double startX, double startY, double startZ,
        double sizeX, double sizeY, double sizeZ,
        double travelX, double travelY, double travelZ,
        double periodTicks,
        String surface,
        boolean surfaceIsHex,
        int surfaceRgb,
        String curve,
        double rotX, double rotY, double rotZ,
        double phase,
        double idlePhase,
        float emission,
        boolean visibleAtIdle,
        boolean extendToTop,
        double sweepMinX, double sweepMinY, double sweepMinZ,
        double sweepMaxX, double sweepMaxY, double sweepMaxZ
    ) {}

    public record StateVisualParams(float opacity, double speed, boolean beams, int particles) {}

    public record MachineEffectSpec(
        String code,
        ResourceLocation controllerId,
        String style,
        boolean animated,
        double offsetX, double offsetY, double offsetZ,
        int[] colorsRgb,
        List<RotatingCubeSpec> rotatingCubes,
        List<MovingPartSpec> movingParts,
        List<RingSpec> rings,
        List<BeamSpec> beams,
        StateVisualParams idleParams,
        StateVisualParams workingParams,
        String particleType,
        double particleTravel,
        double boundsMinX, double boundsMinY, double boundsMinZ,
        double boundsMaxX, double boundsMaxY, double boundsMaxZ,
        double maxReach,
        double radius,
        double keepClearRadius
    ) {
        public int colorAt(int idx) {
            if (colorsRgb.length == 0) return 0xFFFFFF;
            return colorsRgb[Math.floorMod(idx, colorsRgb.length)];
        }
    }

    private static volatile MultiblockEffectsSpec EMBEDDED;

    private final String schema;
    private final String sha256;
    private final List<LodTier> lodTiers;
    private final Map<String, VisualState> stateMap;
    private final Map<String, MachineEffectSpec> byCode;
    private final Map<ResourceLocation, MachineEffectSpec> animatedByController;

    private MultiblockEffectsSpec(
        String schema,
        String sha256,
        List<LodTier> lodTiers,
        Map<String, VisualState> stateMap,
        Map<String, MachineEffectSpec> byCode,
        Map<ResourceLocation, MachineEffectSpec> animatedByController
    ) {
        this.schema = schema;
        this.sha256 = sha256;
        this.lodTiers = Collections.unmodifiableList(lodTiers);
        this.stateMap = Collections.unmodifiableMap(stateMap);
        this.byCode = Collections.unmodifiableMap(byCode);
        this.animatedByController = Collections.unmodifiableMap(animatedByController);
    }

    public static MultiblockEffectsSpec getEmbedded() {
        MultiblockEffectsSpec cur = EMBEDDED;
        if (cur != null) return cur;
        synchronized (MultiblockEffectsSpec.class) {
            cur = EMBEDDED;
            if (cur != null) return cur;
            cur = loadEmbedded();
            EMBEDDED = cur;
            return cur;
        }
    }

    public static MultiblockEffectsSpec loadEmbedded() {
        try (InputStream in = MultiblockEffectsSpec.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                throw new IllegalStateException("Missing embedded multiblock effects spec: " + RESOURCE_PATH);
            }
            byte[] raw = in.readAllBytes();
            return parseBytes(raw);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed reading embedded multiblock effects spec", ex);
        }
    }

    public static MultiblockEffectsSpec parseBytes(byte[] raw) {
        String digest = sha256Hex(raw);
        String json = new String(raw, StandardCharsets.UTF_8);
        return parseJson(json, digest);
    }

    public static MultiblockEffectsSpec parseJson(String json, String sha256) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String schema = root.get("schema").getAsString();

        List<LodTier> lods = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("lod")) {
            JsonObject o = el.getAsJsonObject();
            lods.add(new LodTier(
                o.get("until").getAsDouble(),
                o.get("segments").getAsInt(),
                o.get("particles").getAsDouble()
            ));
        }

        Map<String, VisualState> states = new HashMap<>();
        JsonObject stObj = root.getAsJsonObject("states");
        for (Map.Entry<String, JsonElement> e : stObj.entrySet()) {
            states.put(e.getKey(), parseVisualState(e.getValue().getAsString()));
        }

        Map<String, MachineEffectSpec> byCode = new LinkedHashMap<>();
        Map<ResourceLocation, MachineEffectSpec> animated = new LinkedHashMap<>();

        JsonObject effects = root.getAsJsonObject("effects");
        for (Map.Entry<String, JsonElement> e : effects.entrySet()) {
            String code = e.getKey();
            JsonObject obj = e.getValue().getAsJsonObject();
            ResourceLocation ctrlId = ResourceLocation.parse(obj.get("controller").getAsString());
            String style = obj.get("style").getAsString();
            boolean isAnimated = "cube".equals(style) || "machine".equals(style);

            if (!isAnimated) {
                MachineEffectSpec nativeSpec = new MachineEffectSpec(
                    code, ctrlId, style, false,
                    0, 0, 0,
                    new int[0], List.of(), List.of(), List.of(), List.of(),
                    new StateVisualParams(0f, 0.0, false, 0),
                    new StateVisualParams(0f, 0.0, false, 0),
                    "", 0.0,
                    0, 0, 0, 0, 0, 0,
                    0.0, 0.0, 0.0
                );
                byCode.put(code, nativeSpec);
                continue;
            }

            double[] offset = vec3(obj.getAsJsonArray("offset"));
            JsonArray colArr = obj.getAsJsonArray("colors");
            int[] colors = new int[colArr.size()];
            for (int i = 0; i < colArr.size(); i++) {
                colors[i] = parseHexColor(colArr.get(i).getAsString());
            }

            List<RotatingCubeSpec> cubes = new ArrayList<>();
            if (obj.has("rotatingCubes")) {
                for (JsonElement ce : obj.getAsJsonArray("rotatingCubes")) {
                    JsonObject co = ce.getAsJsonObject();
                    double[] tilt = vec3(co.getAsJsonArray("tiltXYZ"));
                    JsonObject idO = co.getAsJsonObject("idle");
                    double[] idDeg = vec3(idO.getAsJsonArray("degPerTickXYZ"));
                    JsonObject wkO = co.getAsJsonObject("working");
                    double[] wkDeg = vec3(wkO.getAsJsonArray("degPerTickXYZ"));
                    cubes.add(new RotatingCubeSpec(
                        co.get("edge").getAsDouble(),
                        tilt[0], tilt[1], tilt[2],
                        co.has("texture") ? co.get("texture").getAsString() : "voxel-grid-8x8",
                        co.has("kind") ? co.get("kind").getAsString() : "solid",
                        parseHexColor(co.get("tint").getAsString()),
                        co.has("lineWidth") ? co.get("lineWidth").getAsDouble() : 0.03,
                        new CubeMotion(idDeg[0], idDeg[1], idDeg[2], idO.get("alpha").getAsFloat()),
                        new CubeMotion(wkDeg[0], wkDeg[1], wkDeg[2], wkO.get("alpha").getAsFloat())
                    ));
                }
            }

            List<RingSpec> rings = new ArrayList<>();
            if (obj.has("rings")) {
                for (JsonElement re : obj.getAsJsonArray("rings")) {
                    JsonObject ro = re.getAsJsonObject();
                    rings.add(new RingSpec(
                        ro.get("radius").getAsDouble(),
                        ro.get("tiltX").getAsDouble(),
                        ro.get("tiltZ").getAsDouble(),
                        ro.get("periodTicks").getAsDouble(),
                        ro.get("width").getAsDouble()
                    ));
                }
            }

            List<BeamSpec> beams = new ArrayList<>();
            if (obj.has("beams")) {
                for (JsonElement be : obj.getAsJsonArray("beams")) {
                    JsonObject bo = be.getAsJsonObject();
                    double[] s = vec3(bo.getAsJsonArray("start"));
                    double[] en = vec3(bo.getAsJsonArray("end"));
                    beams.add(new BeamSpec(
                        s[0], s[1], s[2],
                        en[0], en[1], en[2],
                        bo.get("width").getAsDouble(),
                        bo.has("colorIndex") ? bo.get("colorIndex").getAsInt() : 0
                    ));
                }
            }

            List<MovingPartSpec> parts = new ArrayList<>();
            if (obj.has("movingParts")) {
                for (JsonElement pe : obj.getAsJsonArray("movingParts")) {
                    JsonObject po = pe.getAsJsonObject();
                    double[] st = vec3(po.getAsJsonArray("start"));
                    double[] sz = vec3(po.getAsJsonArray("size"));
                    double[] tr = vec3(po.getAsJsonArray("travel"));
                    double[] rot = po.has("rotationPerCycleXYZ")
                        ? vec3(po.getAsJsonArray("rotationPerCycleXYZ"))
                        : new double[] {0, 0, 0};
                    JsonArray sw = po.getAsJsonArray("sweep");
                    double[] swMin = vec3(sw.get(0).getAsJsonArray());
                    double[] swMax = vec3(sw.get(1).getAsJsonArray());
                    String surf = po.get("surface").getAsString();
                    boolean isHex = surf.startsWith("#");
                    int surfRgb = isHex ? parseHexColor(surf) : fallbackSurfaceRgb(surf);
                    String curve = po.get("curve").getAsString();
                    double idlePhase = po.has("idle") ? po.get("idle").getAsDouble() : 0.0;
                    boolean idleVis = !isHiddenAtIdle(curve);
                    boolean extendToTop = po.has("extendToTop") && po.get("extendToTop").getAsBoolean();
                    parts.add(new MovingPartSpec(
                        po.get("name").getAsString(),
                        st[0], st[1], st[2],
                        sz[0], sz[1], sz[2],
                        tr[0], tr[1], tr[2],
                        po.get("periodTicks").getAsDouble(),
                        surf, isHex, surfRgb,
                        curve,
                        rot[0], rot[1], rot[2],
                        po.has("phase") ? po.get("phase").getAsDouble() : 0.0,
                        idlePhase,
                        po.has("emission") ? po.get("emission").getAsFloat() : 0f,
                        idleVis,
                        extendToTop,
                        swMin[0], swMin[1], swMin[2],
                        swMax[0], swMax[1], swMax[2]
                    ));
                }
            }

            JsonObject idleO = obj.getAsJsonObject("idle");
            JsonObject workO = obj.getAsJsonObject("working");
            StateVisualParams idleP = new StateVisualParams(
                idleO.get("opacity").getAsFloat(),
                idleO.get("speed").getAsDouble(),
                idleO.get("beams").getAsBoolean(),
                idleO.get("particles").getAsInt()
            );
            StateVisualParams workP = new StateVisualParams(
                workO.get("opacity").getAsFloat(),
                workO.get("speed").getAsDouble(),
                workO.get("beams").getAsBoolean(),
                workO.get("particles").getAsInt()
            );

            JsonArray rb = obj.getAsJsonArray("renderBoundsRelative");
            double[] rbMin = vec3(rb.get(0).getAsJsonArray());
            double[] rbMax = vec3(rb.get(1).getAsJsonArray());

            MachineEffectSpec mSpec = new MachineEffectSpec(
                code, ctrlId, style, true,
                offset[0], offset[1], offset[2],
                colors,
                Collections.unmodifiableList(cubes),
                Collections.unmodifiableList(parts),
                Collections.unmodifiableList(rings),
                Collections.unmodifiableList(beams),
                idleP, workP,
                obj.has("particleType") ? obj.get("particleType").getAsString() : "spark",
                obj.has("particleTravel") ? obj.get("particleTravel").getAsDouble() : 0.42,
                rbMin[0], rbMin[1], rbMin[2],
                rbMax[0], rbMax[1], rbMax[2],
                obj.has("maxReach") ? obj.get("maxReach").getAsDouble() : 16.0,
                obj.has("radius") ? obj.get("radius").getAsDouble() : 0.0,
                obj.has("keepClearRadius") ? obj.get("keepClearRadius").getAsDouble() : 0.0
            );
            byCode.put(code, mSpec);
            animated.put(ctrlId, mSpec);
        }

        return new MultiblockEffectsSpec(schema, sha256, lods, states, byCode, animated);
    }

    public String schema() {
        return schema;
    }

    public String sha256() {
        return sha256;
    }

    public List<LodTier> lodTiers() {
        return lodTiers;
    }

    public Map<String, MachineEffectSpec> allByCode() {
        return byCode;
    }

    public Map<ResourceLocation, MachineEffectSpec> animatedByController() {
        return animatedByController;
    }

    @Nullable
    public MachineEffectSpec forController(@Nullable ResourceLocation controllerId) {
        if (controllerId == null) return null;
        return animatedByController.get(controllerId);
    }

    public boolean isAnimatedController(@Nullable ResourceLocation controllerId) {
        return controllerId != null && animatedByController.containsKey(controllerId);
    }

    public VisualState resolveVisualState(boolean loaded, boolean formed, @Nullable String machineStateName) {
        if (!loaded || !formed) {
            return VisualState.OFF;
        }
        if (machineStateName == null || machineStateName.isEmpty()) {
            return VisualState.IDLE;
        }
        VisualState mapped = stateMap.get(machineStateName);
        if (mapped != null) {
            return mapped;
        }
        return "working".equals(machineStateName) ? VisualState.WORKING : VisualState.IDLE;
    }

    @Nullable
    public LodTier selectLod(double distance) {
        if (Double.isNaN(distance) || distance < 0.0) {
            return lodTiers.isEmpty() ? null : lodTiers.get(0);
        }
        for (int i = 0; i < lodTiers.size(); i++) {
            LodTier t = lodTiers.get(i);
            if (distance <= t.until()) {
                return t;
            }
        }
        return null;
    }

    public double maxLodDistance() {
        if (lodTiers.isEmpty()) return 0.0;
        return lodTiers.get(lodTiers.size() - 1).until();
    }

    // ── Exact 4-Facing Right-Handed Basis Transform: world = C_center + u*R + v*Y + w*F ──

    public static Direction normalizeFacing(@Nullable Direction front) {
        if (front == null || !front.getAxis().isHorizontal()) {
            return Direction.NORTH;
        }
        return front;
    }

    /**
     * Right-handed local basis transform matching {@code verify10.py}:
     * {@code F = front}, {@code Y = (0,1,0)}, {@code R = front.getCounterClockWise()},
     * so {@code R x Y = F} for all four horizontal facings.
     */
    public static Vec3 localToWorld(BlockPos ctrlPos, Direction front, double u, double v, double w) {
        Direction f = normalizeFacing(front);
        Direction r = f.getCounterClockWise();
        double cx = ctrlPos.getX() + 0.5;
        double cy = ctrlPos.getY() + 0.5;
        double cz = ctrlPos.getZ() + 0.5;
        return new Vec3(
            cx + u * r.getStepX() + w * f.getStepX(),
            cy + v,
            cz + u * r.getStepZ() + w * f.getStepZ()
        );
    }

    /**
     * Yaw angle (radians around +Y) aligning local {@code (R=(1,0,0), Y=(0,1,0), F=(0,0,1))}
     * onto world basis {@code (front.getCounterClockWise(), Y, front)}.
     */
    public static float facingYawRadians(Direction front) {
        return switch (normalizeFacing(front)) {
            case SOUTH -> 0.0f;
            case EAST -> (float) (Math.PI * 0.5);
            case NORTH -> (float) Math.PI;
            case WEST -> (float) (-Math.PI * 0.5);
            default -> (float) Math.PI;
        };
    }

    /**
     * Computes world-space render culling {@link AABB} rotated for the controller's facing,
     * covering {@code renderBoundsRelative}, effect core clearance, beams, and moving-part sweeps.
     */
    public static AABB computeWorldRenderBounds(BlockPos ctrlPos, Direction front, MachineEffectSpec spec) {
        double minU = spec.boundsMinX();
        double minV = spec.boundsMinY();
        double minW = spec.boundsMinZ();
        double maxU = spec.boundsMaxX();
        double maxV = spec.boundsMaxY();
        double maxW = spec.boundsMaxZ();

        if (spec.keepClearRadius() > 0.0) {
            double pad = spec.keepClearRadius();
            minU = Math.min(minU, spec.offsetX() - pad);
            minV = Math.min(minV, spec.offsetY() - pad);
            minW = Math.min(minW, spec.offsetZ() - pad);
            maxU = Math.max(maxU, spec.offsetX() + pad);
            maxV = Math.max(maxV, spec.offsetY() + pad);
            maxW = Math.max(maxW, spec.offsetZ() + pad);
        }
        for (BeamSpec b : spec.beams()) {
            double pad = Math.max(0.1, b.width());
            minU = Math.min(minU, Math.min(b.startX(), b.endX()) - pad);
            minV = Math.min(minV, Math.min(b.startY(), b.endY()) - pad);
            minW = Math.min(minW, Math.min(b.startZ(), b.endZ()) - pad);
            maxU = Math.max(maxU, Math.max(b.startX(), b.endX()) + pad);
            maxV = Math.max(maxV, Math.max(b.startY(), b.endY()) + pad);
            maxW = Math.max(maxW, Math.max(b.startZ(), b.endZ()) + pad);
        }
        for (MovingPartSpec p : spec.movingParts()) {
            minU = Math.min(minU, p.sweepMinX());
            minV = Math.min(minV, p.sweepMinY());
            minW = Math.min(minW, p.sweepMinZ());
            maxU = Math.max(maxU, p.sweepMaxX());
            maxV = Math.max(maxV, p.sweepMaxY());
            maxW = Math.max(maxW, p.sweepMaxZ());
        }

        double[] us = {minU, maxU};
        double[] vs = {minV, maxV};
        double[] ws = {minW, maxW};
        double wxMin = Double.POSITIVE_INFINITY;
        double wyMin = Double.POSITIVE_INFINITY;
        double wzMin = Double.POSITIVE_INFINITY;
        double wxMax = Double.NEGATIVE_INFINITY;
        double wyMax = Double.NEGATIVE_INFINITY;
        double wzMax = Double.NEGATIVE_INFINITY;
        for (double u : us) {
            for (double v : vs) {
                for (double w : ws) {
                    Vec3 p = localToWorld(ctrlPos, front, u, v, w);
                    if (p.x < wxMin) wxMin = p.x;
                    if (p.y < wyMin) wyMin = p.y;
                    if (p.z < wzMin) wzMin = p.z;
                    if (p.x > wxMax) wxMax = p.x;
                    if (p.y > wyMax) wyMax = p.y;
                    if (p.z > wzMax) wzMax = p.z;
                }
            }
        }
        return new AABB(wxMin, wyMin, wzMin, wxMax, wyMax, wzMax);
    }

    // ── Exact Curve Evaluators from 10-特效渲染规格.json ──

    public static double frac(double x) {
        return x - Math.floor(x);
    }

    public static boolean isHiddenAtIdle(String curve) {
        return "arc".equals(curve) || "pulse".equals(curve) || "coil".equals(curve) || "curtain".equals(curve);
    }

    public static double evalCurveS(String curve, double u) {
        double uu = frac(u);
        return switch (curve) {
            case "harmonic", "curtain" -> 0.5 * (1.0 - Math.cos(2.0 * Math.PI * uu));
            case "press" -> {
                if (uu < 0.30) {
                    yield 0.5 * (1.0 - Math.cos(Math.PI * (uu / 0.30)));
                } else if (uu < 0.43) {
                    yield 1.0;
                } else if (uu < 0.93) {
                    yield 0.5 * (1.0 + Math.cos(Math.PI * ((uu - 0.43) / 0.50)));
                } else {
                    yield 0.0;
                }
            }
            case "spinZ" -> 0.0;
            case "arc", "pulse", "coil" -> uu;
            default -> 0.5 * (1.0 - Math.cos(2.0 * Math.PI * uu));
        };
    }

    public static double evalArcOffsetY(double q, double t) {
        return (0.39 * Math.sin(25.0 * q + 0.6 * t) + 0.16 * Math.sin(87.0 * q - 0.8 * t))
            * Math.sin(Math.PI * q);
    }

    public static double evalCoilBrightness(double u) {
        double c = Math.cos(Math.PI * frac(u));
        return 0.13 + 0.85 * Math.pow(c, 18.0);
    }

    /**
     * Exact right-handed intrinsic X -&gt; Y -&gt; Z Euler rotation matching {@code 10-特效渲染规格.json}
     * and {@code turn(p, angles)} in {@code 10-多方块3D视觉预览.html}:
     * first rotates around X by {@code degX}, then around Y by {@code degY}, then around Z by {@code degZ}
     * ({@code p' = Rz(degZ) * Ry(degY) * Rx(degX) * p}).
     */
    public static Vector3f rotateEulerXYZ(Vector3f point, double degX, double degY, double degZ) {
        double rx = Math.toRadians(degX);
        double ry = Math.toRadians(degY);
        double rz = Math.toRadians(degZ);
        double cx = Math.cos(rx), sx = Math.sin(rx);
        double cy = Math.cos(ry), sy = Math.sin(ry);
        double cz = Math.cos(rz), sz = Math.sin(rz);

        double x = point.x;
        double y = point.y;
        double z = point.z;

        // 1. Rotate around X
        double y1 = y * cx - z * sx;
        double z1 = y * sx + z * cx;
        // 2. Rotate around Y
        double x2 = x * cy + z1 * sy;
        double z2 = z1 * cy - x * sy;
        // 3. Rotate around Z
        double x3 = x2 * cz - y1 * sz;
        double y3 = y1 * cz + x2 * sz;
        return new Vector3f((float) x3, (float) y3, (float) z2);
    }

    /**
     * Builds the equivalent JOML {@link Matrix4f} for {@link #rotateEulerXYZ} via right-multiplication
     * ({@code M = Rz(degZ) * Ry(degY) * Rx(degX)}).
     */
    public static Matrix4f eulerXYZMatrix(float degX, float degY, float degZ) {
        return new Matrix4f()
            .rotateZ((float) Math.toRadians(degZ))
            .rotateY((float) Math.toRadians(degY))
            .rotateX((float) Math.toRadians(degX));
    }

    // ── Parsing Helpers ──

    private static VisualState parseVisualState(String raw) {
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "working" -> VisualState.WORKING;
            case "idle" -> VisualState.IDLE;
            default -> VisualState.OFF;
        };
    }

    private static double[] vec3(JsonArray arr) {
        return new double[] {
            arr.get(0).getAsDouble(),
            arr.get(1).getAsDouble(),
            arr.get(2).getAsDouble()
        };
    }

    public static int parseHexColor(String hex) {
        String s = hex.startsWith("#") ? hex.substring(1) : hex;
        return Integer.parseInt(s, 16) & 0xFFFFFF;
    }

    private static int fallbackSurfaceRgb(String blockId) {
        return switch (blockId) {
            case "create:brass_block" -> 0xD4A84F;
            case "create:polished_cut_ochrum" -> 0xB89454;
            case "immersiveengineering:sheetmetal_steel" -> 0x6F7780;
            case "immersiveengineering:sheetmetal_copper" -> 0xB86A45;
            case "oritech:iron_plating_block" -> 0x8A929B;
            case "malum:runewood_boards" -> 0x6E4934;
            case "cmnh:egg_white" -> 0xF3EEE6;
            case "ars_nouveau:smooth_gilded_sourcestone_mosaic" -> 0x7A578F;
            default -> 0xB8C2CC;
        };
    }

    private static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(Character.forDigit((b >>> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
