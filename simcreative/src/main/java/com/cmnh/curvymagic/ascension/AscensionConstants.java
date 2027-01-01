package com.cmnh.curvymagic.ascension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * Authoritative constants, route/orbit tables, front-altar recipes, hatch/variant definitions,
 * and timing/physics thresholds for the Dimensional Ascension Station (spec 11.2 / ABBA).
 *
 * <p>Pure Java 21 with zero MinecraftServer dependency for offline JVM unit testing.</p>
 */
public final class AscensionConstants {
    public static final String NAMESPACE = "cmnh";
    public static final String SCHEMA_DECISION = "ABBA";

    public static final String STATION_CONTROLLER_ID = "cmnh:dimensional_ascension_station";
    public static final String LAUNCH_PAD_ID = "ad_astra:launch_pad";
    public static final String PEDESTAL_ID = "mysticalagriculture:infusion_pedestal";
    public static final String DEFAULT_PORT_BLOCK_ID = "minecraft:polished_deepslate";
    public static final String OVERWORLD_DIMENSION = "minecraft:overworld";

    public static final String BLUEPRINT_RESOURCE_PATH = "/assets/cmnh/dimensional_ascension_blueprint.json";
    public static final String RIFT_EFFECTS_RESOURCE_PATH = "/assets/cmnh/dimensional_rift_effects.json";

    // Controller local coordinates relative to launch-shaft base origin O=(0,0,0)
    public static final int CONTROLLER_LOCAL_X = 0;
    public static final int CONTROLLER_LOCAL_Y = 3;
    public static final int CONTROLLER_LOCAL_Z = 18;

    // Launch-shaft clearance box [-3,3,-3]..[3,30,3] and launch-pad exemption [-1,3,-1]..[1,3,1]
    public static final int CLEARANCE_MIN_X = -3;
    public static final int CLEARANCE_MIN_Y = 3;
    public static final int CLEARANCE_MIN_Z = -3;
    public static final int CLEARANCE_MAX_X = 3;
    public static final int CLEARANCE_MAX_Y = 30;
    public static final int CLEARANCE_MAX_Z = 3;

    public static final int EXCEPT_PAD_MIN_X = -1;
    public static final int EXCEPT_PAD_MIN_Y = 3;
    public static final int EXCEPT_PAD_MIN_Z = -1;
    public static final int EXCEPT_PAD_MAX_X = 1;
    public static final int EXCEPT_PAD_MAX_Y = 3;
    public static final int EXCEPT_PAD_MAX_Z = 1;

    // Timing, flight, maintenance, hazard, and shield constants (spec 11.3 R7)
    public static final int EYE_CRAFT_TICKS = 100;
    public static final int OPEN_TICKS = 300;
    /** 0 indicates always-open steady state (no fixed auto-close countdown; sustained by maintenance). */
    public static final int WINDOW_TICKS = 0;
    public static final int IGNITION_EXTEND_MAX = 400;
    public static final int CLOSE_TICKS = 100;
    public static final int COLLAPSE_TICKS = 20;
    public static final int COLLAPSE_DANGER_TICKS = 16;
    public static final int MAINTENANCE_PERIOD_TICKS = 1200;
    public static final int MAINTENANCE_BUFFER_TICKS = 400;
    public static final int INSTABILITY_WARNING_TICKS = 200;
    public static final int INSTABILITY_CRITICAL_TICKS = 100;
    public static final int RIFT_DANGER_FROM_TICK = 271;
    public static final int RIFT_IGNITE_FROM_TICK = 300;
    public static final double RIFT_HAZARD_HALF_THICKNESS = 0.18;
    public static final double RIFT_WARNING_DISTANCE = 6.0;
    public static final int RETURN_CHANNEL_TICKS = 100;
    public static final int UNDER_TIER_CONFIRM_TICKS = 100;
    public static final int PRELOAD_TIMEOUT_TICKS = 200;
    public static final int POST_LAND_PROTECT_TICKS = 200;
    public static final int ROCKET_COUNTDOWN_TICKS = 200;
    public static final int SAFETY_MARGIN_Y = 31;
    public static final int MAX_ROCKET_TIER = 4;

    /** Activation Source cost indexed by rocket/shield tier 1..4 (index 0 unused). */
    public static final long[] SHIELD_ACTIVATION_SOURCE_BY_TIER = new long[]{
        0L, 100L, 1800L, 4800L, 16000L
    };

    /** 4-tier magic field shield item IDs (tiers 1..4). */
    public static final List<String> SHIELD_ITEM_IDS = List.of(
        "kubejs:magic_field_shield_1",
        "kubejs:magic_field_shield_2",
        "kubejs:magic_field_shield_3",
        "kubejs:magic_field_shield_4"
    );

    /** 4-tier magic field shield sRGB colors matching SHIELD_ITEM_IDS (tiers 1..4). */
    public static final int[] SHIELD_COLORS_RGB = new int[]{
        0x65E5CD, 0x84BEFF, 0xFF9965, 0xCF9BFF
    };

    public static final double PAD_FOOT_Y = 2.625;
    public static final double FLIGHT_PLANE_OFFSET_Y = 23.0;
    public static final double THROAT_RADIUS = 1.5;
    public static final double THROAT_RADIUS_SQ = 2.25;
    public static final double AIRBURST_Y = 500.0;
    public static final float VISUAL_BLAST_POWER = 4.0f;

    public enum Stage {
        NONE(0, "none"),
        INNER(1, "inner"),
        OUTER(2, "outer");

        private final int rank;
        private final String id;

        Stage(int rank, String id) {
            this.rank = rank;
            this.id = id;
        }

        public int rank() {
            return rank;
        }

        public String id() {
            return id;
        }

        public boolean meetsRequirement(Stage required) {
            return required != null && this.rank >= required.rank;
        }

        public static Stage fromId(@Nullable String id) {
            if (id == null) return NONE;
            return switch (id.toLowerCase(Locale.ROOT)) {
                case "inner" -> INNER;
                case "outer" -> OUTER;
                default -> NONE;
            };
        }
    }

    public enum HatchKind {
        ENERGY,
        MANA,
        SOURCE
    }

    public record RouteSpec(
        int index,
        String dimension,
        String displayName,
        String eyeId,
        String eyeLabel,
        String colorHex,
        String edgeHex,
        Stage stage,
        int minTier,
        List<Integer> prereqRouteIndices,
        List<String> prereqDimensions,
        boolean requiresNasaT1,
        long feCost,
        long manaCost,
        long sourceCost,
        boolean needsOxygenSuit,
        boolean needsNetheriteSuit,
        double amplitude,
        String pupil
    ) {
        public RouteSpec {
            prereqRouteIndices = List.copyOf(prereqRouteIndices);
            prereqDimensions = List.copyOf(prereqDimensions);
        }
    }

    public record OrbitSpec(
        String dimension,
        int routeIndex,
        int minTier,
        String eyeId,
        String prereqSurfaceDimension,
        boolean needsOxygenSuit,
        boolean requiresNasaT1,
        Map<String, Integer> stationMaterials
    ) {
        public OrbitSpec {
            stationMaterials = Collections.unmodifiableMap(new LinkedHashMap<>(stationMaterials));
        }

        public RouteSpec parentRoute() {
            return ROUTES.get(routeIndex);
        }
    }

    public record EyeRecipe(
        String recipeId,
        String outputItemId,
        int outputCount,
        String centerItemId,
        boolean keepCenter,
        List<String> clockwiseRing,
        Stage requiredStage,
        int durationTicks,
        long feCost,
        long manaCost,
        long sourceCost,
        boolean requiresBloodAltarT4
    ) {
        public EyeRecipe {
            clockwiseRing = List.copyOf(clockwiseRing);
            if (clockwiseRing.size() != 8) {
                throw new IllegalArgumentException("Front-altar recipe must specify exactly 8 clockwise pedestals: " + recipeId);
            }
        }

        public boolean requiresEnergy() {
            return feCost > 0L || manaCost > 0L || sourceCost > 0L;
        }
    }

    public record ResourceVerifyResult(boolean ok, List<String> errors) {
        public ResourceVerifyResult {
            errors = List.copyOf(errors);
        }
    }

    // -------------------------------------------------------------------------
    // 7 Surface Routes (0..6)
    // -------------------------------------------------------------------------
    public static final List<RouteSpec> ROUTES = List.of(
        new RouteSpec(
            0, "minecraft:the_nether", "下界",
            "cmnh:eye_the_nether", "熔心之眼", "#ff7337", "#ffd68e",
            Stage.INNER, 1, List.of(), List.of(), false,
            40_000L, 12_000L, 1_000L,
            false, false, 1.0, "竖瞳"
        ),
        new RouteSpec(
            1, "minecraft:the_end", "末地",
            "cmnh:eye_the_end", "寂星之眼", "#c079ff", "#fff3b0",
            Stage.INNER, 1, List.of(0), List.of("minecraft:the_nether"), false,
            240_000L, 50_000L, 4_000L,
            false, false, 1.13, "菱瞳"
        ),
        new RouteSpec(
            2, "ad_astra:moon", "月球",
            "cmnh:eye_moon", "银弦之眼", "#75c7ff", "#e5faff",
            Stage.OUTER, 1, List.of(0), List.of("minecraft:the_nether"), true,
            819_200L, 80_000L, 8_000L,
            true, false, 0.66, "缺月"
        ),
        new RouteSpec(
            3, "ad_astra:mars", "火星",
            "cmnh:eye_mars", "赤砂之眼", "#ff4764", "#ffbd83",
            Stage.OUTER, 2, List.of(2), List.of("ad_astra:moon"), true,
            3_276_800L, 240_000L, 18_000L,
            true, false, 1.12, "双横"
        ),
        new RouteSpec(
            4, "ad_astra:venus", "金星",
            "cmnh:eye_venus", "灼冠之眼", "#ffa824", "#fffbc2",
            Stage.OUTER, 3, List.of(3), List.of("ad_astra:mars"), true,
            12_800_000L, 600_000L, 48_000L,
            true, true, 1.37, "日冕"
        ),
        new RouteSpec(
            5, "ad_astra:mercury", "水星",
            "cmnh:eye_mercury", "曙镜之眼", "#57f5cd", "#ceffed",
            Stage.OUTER, 3, List.of(3), List.of("ad_astra:mars"), true,
            12_800_000L, 600_000L, 48_000L,
            true, true, 0.84, "六芒"
        ),
        new RouteSpec(
            6, "ad_astra:glacio", "霜原星",
            "cmnh:eye_glacio", "霜冕之眼", "#7391ff", "#69ffef",
            Stage.OUTER, 4, List.of(4), List.of("ad_astra:venus"), true,
            51_200_000L, 1_800_000L, 160_000L,
            true, false, 1.25, "雪晶"
        )
    );

    // -------------------------------------------------------------------------
    // 6 Orbit / Space-Station Routes
    // -------------------------------------------------------------------------
    public static final List<OrbitSpec> ORBITS = List.of(
        new OrbitSpec(
            "ad_astra:earth_orbit", 2, 1, "cmnh:eye_moon", "ad_astra:moon",
            true, true,
            orderedMaterials(
                "create:iron_sheet", 64,
                "oritech:steel_ingot", 32,
                "ad_astra:desh_ingot", 32,
                "ad_astra:desh_plate", 32
            )
        ),
        new OrbitSpec(
            "ad_astra:moon_orbit", 2, 1, "cmnh:eye_moon", "ad_astra:moon",
            true, true,
            orderedMaterials(
                "create:iron_sheet", 64,
                "oritech:steel_ingot", 32,
                "ad_astra:desh_ingot", 32,
                "ad_astra:desh_plate", 32
            )
        ),
        new OrbitSpec(
            "ad_astra:mars_orbit", 3, 2, "cmnh:eye_mars", "ad_astra:mars",
            true, true,
            orderedMaterials(
                "oritech:steel_ingot", 32,
                "immersiveengineering:plate_steel", 64,
                "ad_astra:ostrum_ingot", 32,
                "ad_astra:ostrum_plate", 32
            )
        ),
        new OrbitSpec(
            "ad_astra:venus_orbit", 4, 3, "cmnh:eye_venus", "ad_astra:venus",
            true, true,
            orderedMaterials(
                "oritech:steel_ingot", 64,
                "immersiveengineering:plate_steel", 64,
                "ad_astra:calorite_ingot", 32,
                "ad_astra:calorite_plate", 32
            )
        ),
        new OrbitSpec(
            "ad_astra:mercury_orbit", 5, 3, "cmnh:eye_mercury", "ad_astra:mercury",
            true, true,
            orderedMaterials(
                "oritech:steel_ingot", 64,
                "immersiveengineering:plate_steel", 64,
                "ad_astra:calorite_ingot", 32,
                "ad_astra:calorite_plate", 32
            )
        ),
        new OrbitSpec(
            "ad_astra:glacio_orbit", 6, 4, "cmnh:eye_glacio", "ad_astra:glacio",
            true, true,
            orderedMaterials(
                "immersiveengineering:plate_steel", 32,
                "ad_astra:desh_ingot", 32,
                "ad_astra:ostrum_plate", 32,
                "ad_astra:calorite_plate", 32
            )
        )
    );

    // -------------------------------------------------------------------------
    // 7 Dimensional Eye Recipes (100 ticks, zero energy, strict clockwise 8 pedestals)
    // -------------------------------------------------------------------------
    public static final List<EyeRecipe> EYE_RECIPES = List.of(
        new EyeRecipe(
            "cmnh:eye_the_nether", "cmnh:eye_the_nether", 1,
            "minecraft:obsidian", false,
            List.of(
                "minecraft:coal_block",
                "minecraft:redstone_block",
                "create:copper_sheet",
                "botania:manasteel_ingot",
                "ars_nouveau:source_gem",
                "botania:manasteel_ingot",
                "create:copper_sheet",
                "minecraft:redstone_block"
            ),
            Stage.INNER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_the_end", "cmnh:eye_the_end", 1,
            "minecraft:ender_eye", false,
            List.of(
                "minecraft:blaze_rod",
                "minecraft:obsidian",
                "minecraft:ender_pearl",
                "minecraft:glowstone",
                "minecraft:diamond",
                "minecraft:glowstone",
                "minecraft:ender_pearl",
                "minecraft:obsidian"
            ),
            Stage.INNER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_moon", "cmnh:eye_moon", 1,
            "ad_astra:nasa_workbench", true,
            List.of(
                "kubejs:lunar_coordinates",
                "create:copper_sheet",
                "kubejs:ribbed_aluminum_skin",
                "minecraft:amethyst_shard",
                "ad_astra:steel_engine",
                "minecraft:amethyst_shard",
                "kubejs:ribbed_aluminum_skin",
                "create:copper_sheet"
            ),
            Stage.OUTER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_mars", "cmnh:eye_mars", 1,
            "ad_astra:desh_ingot", false,
            List.of(
                "ad_astra:moon_cobblestone",
                "ad_astra:desh_plate",
                "minecraft:redstone_block",
                "minecraft:gold_ingot",
                "minecraft:compass",
                "minecraft:gold_ingot",
                "minecraft:redstone_block",
                "ad_astra:desh_plate"
            ),
            Stage.OUTER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_venus", "cmnh:eye_venus", 1,
            "ad_astra:ostrum_ingot", false,
            List.of(
                "kubejs:stellar_navigation_wafer",
                "ad_astra:ostrum_plate",
                "ad_astra:mars_cobblestone",
                "minecraft:gold_ingot",
                "minecraft:blaze_rod",
                "minecraft:gold_ingot",
                "ad_astra:mars_cobblestone",
                "ad_astra:ostrum_plate"
            ),
            Stage.OUTER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_mercury", "cmnh:eye_mercury", 1,
            "ad_astra:ostrum_ingot", false,
            List.of(
                "kubejs:stellar_navigation_wafer",
                "ad_astra:ostrum_plate",
                "ad_astra:moon_cobblestone",
                "minecraft:amethyst_shard",
                "minecraft:spyglass",
                "minecraft:amethyst_shard",
                "ad_astra:moon_cobblestone",
                "ad_astra:ostrum_plate"
            ),
            Stage.OUTER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        ),
        new EyeRecipe(
            "cmnh:eye_glacio", "cmnh:eye_glacio", 1,
            "ad_astra:calorite_ingot", false,
            List.of(
                "kubejs:thermal_engine_liner",
                "ad_astra:calorite_plate",
                "minecraft:blue_ice",
                "ad_astra:ostrum_ingot",
                "kubejs:stellar_navigation_wafer",
                "ad_astra:ostrum_ingot",
                "minecraft:blue_ice",
                "ad_astra:calorite_plate"
            ),
            Stage.OUTER, EYE_CRAFT_TICKS, 0L, 0L, 0L, false
        )
    );

    // -------------------------------------------------------------------------
    // 2 Blood Magic (NeoVitae 1.21.1) Front-Altar Fallback Recipes
    // Verified against 11.2 dependency manifest (neovitae:* registry IDs):
    //   - neovitae:ritual_diviner_tenebrae, neovitae:tabula_spiritus,
    //     neovitae:blood_orb_master, neovitae:strong_tau,
    //     neovitae:weak_tau, neovitae:raw_demonite
    // -------------------------------------------------------------------------
    public static final EyeRecipe BLOOD_RECIPE_WEAK_TAU = new EyeRecipe(
        "cmnh:altar_weak_tau", "neovitae:weak_tau", 1,
        "neovitae:ritual_diviner_tenebrae", true,
        List.of(
            "minecraft:wheat_seeds",
            "minecraft:gold_ingot",
            "neovitae:tabula_spiritus",
            "minecraft:soul_sand",
            "minecraft:wheat_seeds",
            "minecraft:gold_ingot",
            "neovitae:tabula_spiritus",
            "minecraft:soul_sand"
        ),
        Stage.INNER, 200, 40_000L, 12_000L, 1_000L, false
    );

    public static final EyeRecipe BLOOD_RECIPE_RAW_DEMONITE = new EyeRecipe(
        "cmnh:altar_raw_demonite", "neovitae:raw_demonite", 2,
        "neovitae:blood_orb_master", true,
        List.of(
            "neovitae:strong_tau",
            "minecraft:raw_iron",
            "minecraft:obsidian",
            "minecraft:blaze_powder",
            "neovitae:strong_tau",
            "minecraft:raw_iron",
            "minecraft:obsidian",
            "minecraft:blaze_powder"
        ),
        Stage.INNER, 400, 240_000L, 50_000L, 4_000L, true
    );

    public static final List<EyeRecipe> BLOOD_MAGIC_RECIPES = List.of(
        BLOOD_RECIPE_WEAK_TAU,
        BLOOD_RECIPE_RAW_DEMONITE
    );

    public static final List<EyeRecipe> ALL_ALTAR_RECIPES;

    // -------------------------------------------------------------------------
    // 16 Allowed Hatches (12 single hatches + 4 tiered Starlight Input Assemblies)
    // -------------------------------------------------------------------------
    public static final Set<String> ENERGY_HATCHES = orderedSet(
        "cmnh:energy_input_hatch",
        "cmnh:mv_energy_input_hatch",
        "cmnh:hv_energy_input_hatch",
        "cmnh:ev_energy_input_hatch"
    );

    public static final Set<String> SOURCE_HATCHES = orderedSet(
        "cmnh:source_input_hatch",
        "cmnh:mv_source_input_hatch",
        "cmnh:hv_source_input_hatch",
        "cmnh:ev_source_input_hatch"
    );

    public static final Set<String> MANA_HATCHES = orderedSet(
        "cmnh:mana_input_hatch",
        "cmnh:mv_mana_input_hatch",
        "cmnh:hv_mana_input_hatch",
        "cmnh:ev_mana_input_hatch"
    );

    public static final List<String> INPUT_ASSEMBLIES = List.of(
        "cmnh:input_assembly",
        "cmnh:mv_input_assembly",
        "cmnh:hv_input_assembly",
        "cmnh:ev_input_assembly"
    );

    private static final Set<String> INPUT_ASSEMBLY_SET = orderedSet(
        "cmnh:input_assembly",
        "cmnh:mv_input_assembly",
        "cmnh:hv_input_assembly",
        "cmnh:ev_input_assembly"
    );

    private static final Set<HatchKind> ALL_HATCH_KINDS =
        Collections.unmodifiableSet(EnumSet.allOf(HatchKind.class));
    private static final Set<HatchKind> ONLY_ENERGY_KIND =
        Collections.unmodifiableSet(EnumSet.of(HatchKind.ENERGY));
    private static final Set<HatchKind> ONLY_MANA_KIND =
        Collections.unmodifiableSet(EnumSet.of(HatchKind.MANA));
    private static final Set<HatchKind> ONLY_SOURCE_KIND =
        Collections.unmodifiableSet(EnumSet.of(HatchKind.SOURCE));

    public static final Set<String> ALLOWED_HATCHES = orderedSet(
        "cmnh:energy_input_hatch",
        "cmnh:source_input_hatch",
        "cmnh:mana_input_hatch",
        "cmnh:mv_energy_input_hatch",
        "cmnh:mv_source_input_hatch",
        "cmnh:mv_mana_input_hatch",
        "cmnh:hv_energy_input_hatch",
        "cmnh:hv_source_input_hatch",
        "cmnh:hv_mana_input_hatch",
        "cmnh:ev_energy_input_hatch",
        "cmnh:ev_source_input_hatch",
        "cmnh:ev_mana_input_hatch",
        "cmnh:input_assembly",
        "cmnh:mv_input_assembly",
        "cmnh:hv_input_assembly",
        "cmnh:ev_input_assembly"
    );

    // -------------------------------------------------------------------------
    // 8 Cut Copper Variants (all oxidation + waxed states)
    // -------------------------------------------------------------------------
    public static final Set<String> CUT_COPPER_VARIANTS = orderedSet(
        "minecraft:cut_copper",
        "minecraft:exposed_cut_copper",
        "minecraft:weathered_cut_copper",
        "minecraft:oxidized_cut_copper",
        "minecraft:waxed_cut_copper",
        "minecraft:waxed_exposed_cut_copper",
        "minecraft:waxed_weathered_cut_copper",
        "minecraft:waxed_oxidized_cut_copper"
    );

    // -------------------------------------------------------------------------
    // 27 Port ('P') local coordinates & 8 clockwise Pedestal ('p') local coordinates
    // -------------------------------------------------------------------------
    public static final List<int[]> PORT_LOCAL_COORDS = Collections.unmodifiableList(List.of(
        new int[]{-7, 0, 16}, new int[]{-7, 0, 17}, new int[]{-7, 0, 18}, new int[]{-7, 0, 19}, new int[]{-7, 0, 20},
        new int[]{-6, 0, 14}, new int[]{-6, 0, 15}, new int[]{-6, 0, 21}, new int[]{-6, 0, 22},
        new int[]{-4, 0, 24}, new int[]{-3, 0, 24},
        new int[]{-2, 0, 25}, new int[]{-1, 0, 25}, new int[]{0, 0, 25}, new int[]{1, 0, 25}, new int[]{2, 0, 25},
        new int[]{3, 0, 24}, new int[]{4, 0, 24},
        new int[]{6, 0, 14}, new int[]{6, 0, 15}, new int[]{6, 0, 21}, new int[]{6, 0, 22},
        new int[]{7, 0, 16}, new int[]{7, 0, 17}, new int[]{7, 0, 18}, new int[]{7, 0, 19}, new int[]{7, 0, 20}
    ));

    public static final List<int[]> PEDESTAL_LOCAL_COORDS = Collections.unmodifiableList(List.of(
        new int[]{0, 2, 14},
        new int[]{3, 2, 15},
        new int[]{4, 2, 18},
        new int[]{3, 2, 21},
        new int[]{0, 2, 22},
        new int[]{-3, 2, 21},
        new int[]{-4, 2, 18},
        new int[]{-3, 2, 15}
    ));

    private static final Map<String, RouteSpec> ROUTES_BY_EYE;
    private static final Map<String, RouteSpec> ROUTES_BY_DIMENSION;
    private static final Map<String, OrbitSpec> ORBITS_BY_DIMENSION;
    private static final Map<String, EyeRecipe> RECIPES_BY_ID;

    static {
        List<EyeRecipe> all = new ArrayList<>(EYE_RECIPES.size() + BLOOD_MAGIC_RECIPES.size());
        all.addAll(EYE_RECIPES);
        all.addAll(BLOOD_MAGIC_RECIPES);
        ALL_ALTAR_RECIPES = Collections.unmodifiableList(all);

        Map<String, RouteSpec> byEye = new LinkedHashMap<>();
        Map<String, RouteSpec> byDim = new LinkedHashMap<>();
        for (RouteSpec r : ROUTES) {
            byEye.put(r.eyeId(), r);
            byDim.put(r.dimension(), r);
        }
        ROUTES_BY_EYE = Collections.unmodifiableMap(byEye);
        ROUTES_BY_DIMENSION = Collections.unmodifiableMap(byDim);

        Map<String, OrbitSpec> orbByDim = new LinkedHashMap<>();
        for (OrbitSpec o : ORBITS) {
            orbByDim.put(o.dimension(), o);
        }
        ORBITS_BY_DIMENSION = Collections.unmodifiableMap(orbByDim);

        Map<String, EyeRecipe> recById = new LinkedHashMap<>();
        for (EyeRecipe rec : ALL_ALTAR_RECIPES) {
            recById.put(rec.recipeId(), rec);
        }
        RECIPES_BY_ID = Collections.unmodifiableMap(recById);
    }

    private AscensionConstants() {}

    private static Map<String, Integer> orderedMaterials(Object... pairs) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], (Integer) pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    private static Set<String> orderedSet(String... items) {
        Set<String> set = new LinkedHashSet<>();
        Collections.addAll(set, items);
        return Collections.unmodifiableSet(set);
    }

    // -------------------------------------------------------------------------
    // Lookup & Classification Helpers
    // -------------------------------------------------------------------------
    public static boolean isValidDimensionalEye(@Nullable String itemId) {
        return itemId != null && ROUTES_BY_EYE.containsKey(itemId);
    }

    @Nullable
    public static RouteSpec findRouteByEye(@Nullable String itemId) {
        return itemId == null ? null : ROUTES_BY_EYE.get(itemId);
    }

    @Nullable
    public static RouteSpec findRouteByDimension(@Nullable String dimId) {
        return dimId == null ? null : ROUTES_BY_DIMENSION.get(dimId);
    }

    @Nullable
    public static RouteSpec findRouteByIndex(int index) {
        if (index < 0 || index >= ROUTES.size()) return null;
        return ROUTES.get(index);
    }

    @Nullable
    public static OrbitSpec findOrbitByDimension(@Nullable String dimId) {
        return dimId == null ? null : ORBITS_BY_DIMENSION.get(dimId);
    }

    public static List<OrbitSpec> findOrbitsByEye(@Nullable String eyeId) {
        if (eyeId == null) return List.of();
        List<OrbitSpec> out = new ArrayList<>();
        for (OrbitSpec o : ORBITS) {
            if (eyeId.equals(o.eyeId())) out.add(o);
        }
        return Collections.unmodifiableList(out);
    }

    public static boolean isAscensionManagedDimension(@Nullable String dimId) {
        return dimId != null && (ROUTES_BY_DIMENSION.containsKey(dimId) || ORBITS_BY_DIMENSION.containsKey(dimId));
    }

    public static long getShieldActivationSource(int rocketTier) {
        if (rocketTier < 1) {
            return 0L;
        }
        int idx = Math.min(rocketTier, SHIELD_ACTIVATION_SOURCE_BY_TIER.length - 1);
        return SHIELD_ACTIVATION_SOURCE_BY_TIER[idx];
    }

    @Nullable
    public static String getShieldItemId(int tier) {
        if (tier < 1 || tier > SHIELD_ITEM_IDS.size()) {
            return null;
        }
        return SHIELD_ITEM_IDS.get(tier - 1);
    }

    public static int getShieldColorRgb(int tier) {
        if (tier < 1 || tier > SHIELD_COLORS_RGB.length) {
            return SHIELD_COLORS_RGB[0];
        }
        return SHIELD_COLORS_RGB[tier - 1];
    }

    public static int getShieldTierFromItemId(@Nullable String itemId) {
        if (itemId == null) return 0;
        for (int i = 0; i < SHIELD_ITEM_IDS.size(); i++) {
            if (SHIELD_ITEM_IDS.get(i).equals(itemId)) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * Exact overflow-safe cumulative maintenance cost for {@code elapsedTicks} at rate
     * {@code perTripCost / MAINTENANCE_PERIOD_TICKS (1200t)}:
     * {@code fullPeriods * perTripCost + ceil(remTicks * perTripCost / 1200)}.
     */
    public static long computeMaintenanceCumulativeCost(long elapsedTicks, long perTripCost) {
        if (elapsedTicks <= 0L || perTripCost <= 0L) {
            return 0L;
        }
        long fullPeriods = elapsedTicks / MAINTENANCE_PERIOD_TICKS;
        long remTicks = elapsedTicks % MAINTENANCE_PERIOD_TICKS;
        long fullCost = Math.multiplyExact(fullPeriods, perTripCost);
        if (remTicks == 0L) {
            return fullCost;
        }
        long remCost;
        if (perTripCost <= (Long.MAX_VALUE - (MAINTENANCE_PERIOD_TICKS - 1L)) / remTicks) {
            remCost = (remTicks * perTripCost + MAINTENANCE_PERIOD_TICKS - 1L) / MAINTENANCE_PERIOD_TICKS;
        } else {
            BigInteger num = BigInteger.valueOf(remTicks)
                .multiply(BigInteger.valueOf(perTripCost))
                .add(BigInteger.valueOf(MAINTENANCE_PERIOD_TICKS - 1L));
            remCost = num.divide(BigInteger.valueOf(MAINTENANCE_PERIOD_TICKS)).longValueExact();
        }
        return Math.addExact(fullCost, remCost);
    }

    /**
     * Full 20-second (400t = 1/3 period) maintenance buffer requirement: {@code ceil(perTripCost / 3)}.
     */
    public static long computeMaintenanceBufferRequired(long perTripCost) {
        if (perTripCost <= 0L) {
            return 0L;
        }
        return (perTripCost + 2L) / 3L;
    }

    public static boolean isInputAssembly(@Nullable String blockId) {
        return blockId != null && INPUT_ASSEMBLY_SET.contains(blockId);
    }

    /**
     * Returns all {@link HatchKind} capabilities provided by {@code blockId}:
     * all three kinds ({@code ENERGY, MANA, SOURCE}) for a 4-tier Starlight Input Assembly,
     * a singleton set for a dedicated single hatch, or an empty set otherwise.
     */
    public static Set<HatchKind> classifyHatchKinds(@Nullable String blockId) {
        if (blockId == null) return Set.of();
        if (INPUT_ASSEMBLY_SET.contains(blockId)) return ALL_HATCH_KINDS;
        if (ENERGY_HATCHES.contains(blockId)) return ONLY_ENERGY_KIND;
        if (MANA_HATCHES.contains(blockId)) return ONLY_MANA_KIND;
        if (SOURCE_HATCHES.contains(blockId)) return ONLY_SOURCE_KIND;
        return Set.of();
    }

    @Nullable
    public static HatchKind classifyHatch(@Nullable String blockId) {
        if (blockId == null) return null;
        if (ENERGY_HATCHES.contains(blockId)) return HatchKind.ENERGY;
        if (MANA_HATCHES.contains(blockId)) return HatchKind.MANA;
        if (SOURCE_HATCHES.contains(blockId)) return HatchKind.SOURCE;
        return null;
    }

    public static boolean isAllowedHatch(@Nullable String blockId) {
        return blockId != null && ALLOWED_HATCHES.contains(blockId);
    }

    public static boolean isCutCopperVariant(@Nullable String blockId) {
        return blockId != null && CUT_COPPER_VARIANTS.contains(blockId);
    }

    @Nullable
    public static EyeRecipe findAltarRecipeById(@Nullable String recipeId) {
        return recipeId == null ? null : RECIPES_BY_ID.get(recipeId);
    }

    /**
     * Order-independent multiset matcher for the 8 front-altar pedestals.
     * Both lists must be non-null of length 8 with non-null item IDs.
     */
    public static boolean matchesUnorderedRing(
        @Nullable List<String> expectedRing,
        @Nullable List<String> actualRing
    ) {
        if (expectedRing == null || actualRing == null
            || expectedRing.size() != 8 || actualRing.size() != 8) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            if (expectedRing.get(i) == null || actualRing.get(i) == null) {
                return false;
            }
        }
        List<String> sortedExpected = new ArrayList<>(expectedRing);
        List<String> sortedActual = new ArrayList<>(actualRing);
        Collections.sort(sortedExpected);
        Collections.sort(sortedActual);
        return sortedExpected.equals(sortedActual);
    }

    /**
     * Unordered 8-pedestal multiset matcher for both the 7 Dimensional Eye recipes and the
     * 2 NeoVitae fallback recipes.
     */
    @Nullable
    public static EyeRecipe matchAltarRecipe(
        @Nullable String centerItemId,
        @Nullable List<String> clockwiseRingItems,
        Stage currentStage,
        boolean hasBloodAltarT4
    ) {
        if (centerItemId == null || clockwiseRingItems == null || clockwiseRingItems.size() != 8) {
            return null;
        }
        for (EyeRecipe rec : ALL_ALTAR_RECIPES) {
            if (!currentStage.meetsRequirement(rec.requiredStage())) continue;
            if (rec.requiresBloodAltarT4() && !hasBloodAltarT4) continue;
            if (!rec.centerItemId().equals(centerItemId)) continue;
            if (matchesUnorderedRing(rec.clockwiseRing(), clockwiseRingItems)) {
                return rec;
            }
        }
        return null;
    }

    /**
     * Validates the hardcoded 7 routes and 7 eye recipes against the embedded
     * {@code /assets/cmnh/dimensional_rift_effects.json} resource on the classpath.
     */
    public static ResourceVerifyResult verifyAgainstEmbeddedRiftEffects() {
        String json = readClasspathResource(RIFT_EFFECTS_RESOURCE_PATH);
        if (json == null) {
            return new ResourceVerifyResult(false, List.of("Missing classpath resource: " + RIFT_EFFECTS_RESOURCE_PATH));
        }
        return verifyAgainstRiftEffectsJson(json);
    }

    public static ResourceVerifyResult verifyAgainstRiftEffectsJson(String jsonText) {
        List<String> errors = new ArrayList<>();
        if (jsonText == null || jsonText.isBlank()) {
            return new ResourceVerifyResult(false, List.of("Empty rift effects JSON"));
        }
        JsonObject root = JsonParser.parseString(jsonText).getAsJsonObject();
        JsonArray routesArr = root.getAsJsonArray("routes");
        if (routesArr == null || routesArr.size() != ROUTES.size()) {
            errors.add("Expected " + ROUTES.size() + " routes in JSON, found " + (routesArr == null ? 0 : routesArr.size()));
            return new ResourceVerifyResult(false, errors);
        }
        for (int i = 0; i < ROUTES.size(); i++) {
            RouteSpec r = ROUTES.get(i);
            EyeRecipe rec = EYE_RECIPES.get(i);
            JsonObject jr = routesArr.get(i).getAsJsonObject();
            if (!r.dimension().equals(jr.get("dimension").getAsString())) {
                errors.add("Route " + i + " dimension mismatch");
            }
            if (!r.eyeId().equals(jr.get("eye").getAsString())) {
                errors.add("Route " + i + " eye mismatch");
            }
            if (r.minTier() != jr.get("tier").getAsInt()) {
                errors.add("Route " + i + " tier mismatch");
            }
            if (!r.stage().id().equals(jr.get("stage").getAsString())) {
                errors.add("Route " + i + " stage mismatch");
            }
            if (r.feCost() != jr.get("FE").getAsLong()
                || r.manaCost() != jr.get("Mana").getAsLong()
                || r.sourceCost() != jr.get("Source").getAsLong()) {
                errors.add("Route " + i + " energy cost mismatch");
            }
            if (!rec.centerItemId().equals(jr.get("center").getAsString())) {
                errors.add("Recipe " + i + " center mismatch");
            }
            if (rec.keepCenter() != jr.get("keepCenter").getAsBoolean()) {
                errors.add("Recipe " + i + " keepCenter mismatch");
            }
            JsonArray ringArr = jr.getAsJsonArray("ring");
            List<String> jsonRing = new ArrayList<>();
            if (ringArr != null) {
                for (JsonElement el : ringArr) {
                    jsonRing.add(el.getAsString());
                }
            }
            if (!Objects.equals(rec.clockwiseRing(), jsonRing)) {
                errors.add("Recipe " + i + " ring mismatch");
            }
        }
        return new ResourceVerifyResult(errors.isEmpty(), errors);
    }

    /** Utility reader for classpath UTF-8 resources (returns null if absent). */
    @Nullable
    static String readClasspathResource(String path) {
        try (InputStream in = AscensionConstants.class.getResourceAsStream(path)) {
            if (in == null) return null;
            StringBuilder sb = new StringBuilder();
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                char[] buf = new char[4096];
                int n;
                while ((n = reader.read(buf)) >= 0) {
                    sb.append(buf, 0, n);
                }
            }
            return sb.toString();
        } catch (IOException e) {
            return null;
        }
    }
}
