package dev.simcreative.domain;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.simcreative.SimCreativeMod;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Pure config/ JSON configuration for Astral Domains (zero external datapacks).
 * Root directory: config/simulated_creative/domains/
 */
public final class DomainConfig {
    public static final int BOSS_MIN_TIER = 3;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile Settings settings = new Settings();
    private static volatile Map<String, DomainDefinition> domains = Collections.emptyMap();
    private static volatile double hostilityHealthFactor = 0.03;
    private static volatile double hostilityDamageFactor = 0.02;
    private static volatile int hostilityMaxTraits = 4;

    private DomainConfig() { }

    public enum ArenaType {
        VOID_CIRCLE,
        NATIVE_STRUCTURE,
        PARKOUR_PLATFORM,
        VAST_OCEAN
    }

    public enum DomainCategory {
        ARTIFACT,
        BOSS,
        ENDLESS
    }

    public static final class Settings {
        public int max_concurrent_instances = 16;
        public int max_party_size = 4;
        public int gate_invite_radius = 8;
        public int loot_countdown_seconds = 30;
        public boolean wipe_on_first_death = false;
        public int default_circle_radius = 42;
        public int default_circle_height = 52;
        public int ocean_half_size = 44;
        public int ocean_depth = 34;
        public int ocean_air_headroom = 8;
        public List<Double> party_health_scaling = new ArrayList<>(List.of(1.0, 1.5, 2.0, 2.5));
        public List<Double> tier_health_scaling = new ArrayList<>(List.of(2.2, 3.2, 4.5, 6.2, 8.5));
        public List<Double> tier_damage_scaling = new ArrayList<>(List.of(1.55, 1.9, 2.35, 2.9, 3.6));
        public List<Integer> tier_hostility_levels = new ArrayList<>(List.of(105, 175, 260, 360, 480));
        public int boss_extra_hostility_level = 25;
        public int party_extra_hostility_per_member = 15;
        public int endless_hostility_per_floor = 18;
        public List<Double> tier_spawn_count_scaling = new ArrayList<>(List.of(1.0, 1.12, 1.25, 1.38, 1.5));
        public int max_spawns_per_entry = 20;
    }

    public static final class LeylineEffect {
        public String effect = "minecraft:strength";
        public int amplifier = 0;
        public int duration_ticks = 200;
        public int interval_ticks = 400;
    }

    public static final class LeylineDisorder {
        public String title = "";
        public String description = "";
        public double mob_health_multiplier = 1.0;
        public double mob_damage_multiplier = 1.0;
        public List<LeylineEffect> player_effects = new ArrayList<>();
    }

    public static final class SpawnEntry {
        public String entity = "minecraft:zombie";
        public int count = 1;
        public boolean boss = false;
        public double health_mult = 1.0;
        public double damage_mult = 1.0;
    }

    public static final class WaveDef {
        public List<SpawnEntry> spawns = new ArrayList<>();
    }

    public static final class RewardEntry {
        public String item = "";
        public int min = 1;
        public int max = 1;
        public int weight = 10;
    }

    public static final class DifficultyDef {
        public int tier = 1;
        public String name = "I";
        public int time_limit_seconds = 420;
        public List<Integer> star_thresholds_remaining = new ArrayList<>(List.of(240, 120, 0));
        public String ticket_item = "simcreative:domain_key_1";
        public int ticket_count = 1;
        public List<WaveDef> waves = new ArrayList<>();
        public List<RewardEntry> guaranteed_rewards = new ArrayList<>();
        public List<RewardEntry> bonus_pool = new ArrayList<>();
    }

    public static final class DomainDefinition {
        public String id = "";
        public String name = "";
        public DomainCategory category = DomainCategory.ARTIFACT;
        public int order = 1;
        public String icon = "simcreative:domain_gate";
        public ArenaType arena_type = ArenaType.VOID_CIRCLE;
        public int arena_radius = 36;
        public int arena_height = 48;
        public String structure_template = "";
        public String floor_palette = "astral";
        public List<String> artifact_sets = new ArrayList<>();
        public LeylineDisorder leyline_disorder = new LeylineDisorder();
        public List<DifficultyDef> difficulties = new ArrayList<>();

        public DifficultyDef difficultyForTier(int tier) {
            if (difficulties == null || difficulties.isEmpty()) return null;
            for (DifficultyDef d : difficulties) {
                if (d != null && d.tier == tier) return d;
            }
            return difficulties.get(0);
        }
    }

    public static Path rootDir() {
        return FMLPaths.CONFIGDIR.get().resolve("simulated_creative").resolve("domains");
    }

    public static Path arenasDir() {
        return rootDir().resolve("arenas");
    }

    public static Settings settings() {
        return settings;
    }

    public static double hostilityHealthFactor() {
        return hostilityHealthFactor;
    }

    public static double hostilityDamageFactor() {
        return hostilityDamageFactor;
    }

    public static int hostilityMaxTraits() {
        return hostilityMaxTraits;
    }

    public static Map<String, DomainDefinition> allDomains() {
        return domains;
    }

    public static boolean isTierAllowed(DomainDefinition def, int tier) {
        if (tier < 1 || tier > 5) return false;
        return def == null || def.category != DomainCategory.BOSS || tier >= BOSS_MIN_TIER;
    }

    public static int clampTier(DomainDefinition def, int tier) {
        int min = (def != null && def.category == DomainCategory.BOSS) ? BOSS_MIN_TIER : 1;
        return Math.max(min, Math.min(5, tier));
    }

    public static DomainDefinition getDomain(String id) {
        return id == null ? null : domains.get(id);
    }

    public static double partyHealthMultiplier(int partySize) {
        List<Double> list = settings.party_health_scaling;
        if (list == null || list.isEmpty()) return 1.0;
        int idx = Math.max(0, Math.min(list.size() - 1, partySize - 1));
        Double v = list.get(idx);
        return (v != null && Double.isFinite(v) && v > 0) ? v : 1.0;
    }

    public static int tierHostilityLevel(int tier) {
        List<Integer> list = settings.tier_hostility_levels;
        if (list == null || list.isEmpty()) return Math.max(10, tier * 40);
        int idx = Math.max(0, Math.min(list.size() - 1, tier - 1));
        Integer v = list.get(idx);
        return (v != null && v > 0) ? v : Math.max(10, tier * 40);
    }

    public static double tierSpawnCountMultiplier(int tier) {
        List<Double> list = settings.tier_spawn_count_scaling;
        if (list == null || list.isEmpty()) return 1.0;
        int idx = Math.max(0, Math.min(list.size() - 1, tier - 1));
        Double v = list.get(idx);
        return (v != null && Double.isFinite(v) && v > 0) ? v : 1.0;
    }

    public static synchronized void reload() {
        Path root = rootDir();
        Path artifactDir = root.resolve("artifact_domains");
        Path bossDir = root.resolve("boss_domains");
        Path arenaDir = arenasDir();
        try {
            Files.createDirectories(artifactDir);
            Files.createDirectories(bossDir);
            Files.createDirectories(arenaDir);
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("无法创建秘境配置目录 {}: {}", root, e.toString());
        }

        // Load or create settings.json
        Path settingsFile = root.resolve("settings.json");
        Settings loadedSettings = null;
        try {
            if (!Files.exists(settingsFile)) {
                Files.writeString(settingsFile, GSON.toJson(new Settings()), StandardCharsets.UTF_8);
            }
            loadedSettings = GSON.fromJson(Files.readString(settingsFile, StandardCharsets.UTF_8), Settings.class);
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("无法读取 {}，使用默认秘境参数: {}", settingsFile, e.toString());
        }
        Settings s = loadedSettings == null ? new Settings() : loadedSettings;
        s.max_concurrent_instances = Math.max(1, Math.min(64, s.max_concurrent_instances));
        s.max_party_size = Math.max(1, Math.min(8, s.max_party_size));
        s.gate_invite_radius = Math.max(2, Math.min(32, s.gate_invite_radius));
        s.loot_countdown_seconds = Math.max(5, Math.min(120, s.loot_countdown_seconds));
        s.default_circle_radius = Math.max(16, Math.min(64, s.default_circle_radius));
        s.default_circle_height = Math.max(24, Math.min(96, s.default_circle_height));
        s.ocean_half_size = Math.max(36, Math.min(96, s.ocean_half_size));
        s.ocean_depth = Math.max(24, Math.min(80, s.ocean_depth));
        s.ocean_air_headroom = Math.max(4, Math.min(20, s.ocean_air_headroom));
        boolean migratedSettings = false;
        if (s.tier_hostility_levels == null || s.tier_hostility_levels.size() < 5
                || s.tier_hostility_levels.equals(List.of(20, 55, 105, 175, 260))) {
            s.tier_hostility_levels = new ArrayList<>(List.of(105, 175, 260, 360, 480));
            migratedSettings = true;
        }
        if (s.tier_health_scaling == null || s.tier_health_scaling.size() < 5
                || s.tier_health_scaling.equals(List.of(1.0, 1.5, 2.2, 3.2, 4.5))) {
            s.tier_health_scaling = new ArrayList<>(List.of(2.2, 3.2, 4.5, 6.2, 8.5));
            migratedSettings = true;
        }
        if (s.tier_damage_scaling == null || s.tier_damage_scaling.size() < 5
                || s.tier_damage_scaling.equals(List.of(1.0, 1.25, 1.55, 1.9, 2.35))) {
            s.tier_damage_scaling = new ArrayList<>(List.of(1.55, 1.9, 2.35, 2.9, 3.6));
            migratedSettings = true;
        }
        if (s.tier_spawn_count_scaling == null || s.tier_spawn_count_scaling.size() < 5) {
            s.tier_spawn_count_scaling = new ArrayList<>(List.of(1.0, 1.12, 1.25, 1.38, 1.5));
        }
        if (migratedSettings) {
            try {
                Files.writeString(settingsFile, GSON.toJson(s), StandardCharsets.UTF_8);
            } catch (Exception ignored) {
            }
        }
        s.boss_extra_hostility_level = Math.max(0, Math.min(500, s.boss_extra_hostility_level));
        s.party_extra_hostility_per_member = Math.max(0, Math.min(200, s.party_extra_hostility_per_member));
        s.endless_hostility_per_floor = Math.max(1, Math.min(200, s.endless_hostility_per_floor));
        s.max_spawns_per_entry = Math.max(4, Math.min(48, s.max_spawns_per_entry));
        settings = s;

        // Seed complete default catalog (11 Artifact Domains + 25 Boss Domains + Endless) without overwriting user edits
        DomainCatalogSeeder.seedMissingDefaults(GSON, root, artifactDir, bossDir);

        List<DomainDefinition> collected = new ArrayList<>();
        loadDirectory(artifactDir, DomainCategory.ARTIFACT, collected);
        loadDirectory(bossDir, DomainCategory.BOSS, collected);
        loadSingleFile(root.resolve("endless.json"), DomainCategory.ENDLESS, collected);
        collected.sort(Comparator.comparingInt((DomainDefinition d) -> d.category.ordinal())
                .thenComparingInt(d -> d.order)
                .thenComparing(d -> d.id));

        Map<String, DomainDefinition> map = new LinkedHashMap<>();
        for (DomainDefinition def : collected) {
            if (def.id != null && !def.id.isBlank()) {
                map.put(def.id, def);
            }
        }
        domains = Collections.unmodifiableMap(map);
        reloadHostilityFactors();
        SimCreativeMod.LOGGER.info("星穹秘境配置已载入：共 {} 个副本（最大并发 {} 个动态维度）",
                domains.size(), settings.max_concurrent_instances);
    }

    /** Reads live L2Hostility linear scaling factors from config/l2configs/l2hostility-server.toml for accurate UI display. */
    private static void reloadHostilityFactors() {
        double hp = 0.03;
        double dmg = 0.02;
        int maxTraits = 4;
        Path toml = FMLPaths.CONFIGDIR.get().resolve("l2configs").resolve("l2hostility-server.toml");
        if (Files.isRegularFile(toml)) {
            try {
                for (String raw : Files.readAllLines(toml, StandardCharsets.UTF_8)) {
                    String line = raw.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int eq = line.indexOf('=');
                    if (eq <= 0) continue;
                    String key = line.substring(0, eq).trim();
                    String val = line.substring(eq + 1).trim();
                    if ("healthFactor".equals(key)) {
                        double parsed = Double.parseDouble(val);
                        if (Double.isFinite(parsed) && parsed >= 0.0) hp = parsed;
                    } else if ("damageFactor".equals(key)) {
                        double parsed = Double.parseDouble(val);
                        if (Double.isFinite(parsed) && parsed >= 0.0) dmg = parsed;
                    } else if ("maxTraitCount".equals(key)) {
                        int parsed = Integer.parseInt(val);
                        if (parsed > 0 && parsed <= 100) maxTraits = parsed;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        hostilityHealthFactor = hp;
        hostilityDamageFactor = dmg;
        hostilityMaxTraits = maxTraits;
    }

    private static void loadDirectory(Path dir, DomainCategory defaultCategory, List<DomainDefinition> out) {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().forEach(path ->
                    loadSingleFile(path, defaultCategory, out));
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("扫描秘境配置目录 {} 失败: {}", dir, e.toString());
        }
    }

    private static void loadSingleFile(Path path, DomainCategory defaultCategory, List<DomainDefinition> out) {
        if (!Files.isRegularFile(path)) return;
        try {
            DomainDefinition def = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), DomainDefinition.class);
            if (def == null) return;
            if (def.id == null || def.id.isBlank()) {
                String fn = path.getFileName().toString();
                def.id = fn.substring(0, fn.length() - 5);
            }
            if (def.name == null || def.name.isBlank()) def.name = def.id;
            if (def.category == null) def.category = defaultCategory;
            if (def.arena_type == null || def.arena_type == ArenaType.NATIVE_STRUCTURE) {
                def.arena_type = ArenaType.VOID_CIRCLE;
                def.structure_template = "";
            }
            if (def.arena_radius <= 0) def.arena_radius = settings.default_circle_radius;
            if (def.arena_height <= 0) def.arena_height = settings.default_circle_height;
            if (def.difficulties == null || def.difficulties.isEmpty()) {
                def.difficulties = defaultFiveDifficulties();
            }
            if (def.category == DomainCategory.BOSS) {
                def.difficulties = normalizeBossDifficulties(def.difficulties);
            }
            out.add(def);
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("跳过无效秘境配置 {}: {}", path.getFileName(), e.toString());
        }
    }

    /** Ensures every Boss Domain exposes Tiers III-V (upgrading legacy Tier-V-only JSONs in-memory cleanly). */
    private static List<DifficultyDef> normalizeBossDifficulties(List<DifficultyDef> existing) {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        Map<Integer, DifficultyDef> byTier = new LinkedHashMap<>();
        DifficultyDef template = null;
        if (existing != null) {
            for (DifficultyDef d : existing) {
                if (d == null) continue;
                if (template == null || d.tier == 5) template = d;
                if (d.tier >= BOSS_MIN_TIER && d.tier <= 5) {
                    byTier.putIfAbsent(d.tier, d);
                }
            }
        }
        List<DifficultyDef> out = new ArrayList<>(3);
        for (int t = BOSS_MIN_TIER; t <= 5; t++) {
            DifficultyDef d = byTier.get(t);
            if (d == null) {
                d = new DifficultyDef();
                d.tier = t;
                d.name = "难度 " + numerals[t - 1];
                d.time_limit_seconds = 420 + t * 35;
                d.star_thresholds_remaining = (template != null && template.star_thresholds_remaining != null && !template.star_thresholds_remaining.isEmpty())
                        ? new ArrayList<>(template.star_thresholds_remaining)
                        : new ArrayList<>(List.of(280, 140, 0));
                d.ticket_item = "simcreative:domain_key_" + t;
                d.ticket_count = (template != null && template.ticket_count > 0) ? template.ticket_count : 1;
                if (template != null && template.waves != null) {
                    for (WaveDef tw : template.waves) {
                        if (tw == null) continue;
                        WaveDef wCopy = new WaveDef();
                        if (tw.spawns != null) {
                            for (SpawnEntry se : tw.spawns) {
                                if (se == null) continue;
                                SpawnEntry c = new SpawnEntry();
                                c.entity = se.entity;
                                c.count = se.count;
                                c.boss = se.boss;
                                c.health_mult = se.health_mult;
                                c.damage_mult = se.damage_mult;
                                wCopy.spawns.add(c);
                            }
                        }
                        d.waves.add(wCopy);
                    }
                }
                if (template != null && template.guaranteed_rewards != null) {
                    for (RewardEntry gr : template.guaranteed_rewards) {
                        if (gr == null) continue;
                        RewardEntry c = new RewardEntry();
                        c.item = gr.item;
                        c.min = gr.min;
                        c.max = gr.max;
                        c.weight = gr.weight;
                        d.guaranteed_rewards.add(c);
                    }
                }
                if (template != null && template.bonus_pool != null) {
                    for (RewardEntry br : template.bonus_pool) {
                        if (br == null) continue;
                        RewardEntry c = new RewardEntry();
                        c.item = br.item;
                        c.min = br.min;
                        c.max = br.max;
                        c.weight = br.weight;
                        d.bonus_pool.add(c);
                    }
                }
            } else {
                d.tier = t;
                if (d.name == null || d.name.isBlank()) d.name = "难度 " + numerals[t - 1];
                if (d.ticket_item == null || d.ticket_item.isBlank()) d.ticket_item = "simcreative:domain_key_" + t;
                if (d.ticket_count <= 0) d.ticket_count = 1;
            }
            out.add(d);
        }
        return out;
    }

    private static void seedStarterConfigsIfEmpty(Path artifactDir, Path bossDir) {
        try {
            boolean artifactEmpty;
            boolean bossEmpty;
            try (Stream<Path> s = Files.list(artifactDir)) {
                artifactEmpty = s.noneMatch(p -> p.getFileName().toString().endsWith(".json"));
            }
            try (Stream<Path> s = Files.list(bossDir)) {
                bossEmpty = s.noneMatch(p -> p.getFileName().toString().endsWith(".json"));
            }
            if (!artifactEmpty && !bossEmpty) return;

            if (artifactEmpty) {
                DomainDefinition berserker = new DomainDefinition();
                berserker.id = "berserker_executor";
                berserker.name = "狂战与执行之庭";
                berserker.category = DomainCategory.ARTIFACT;
                berserker.order = 1;
                berserker.icon = "l2artifacts:berserker_head_5";
                berserker.arena_type = ArenaType.VOID_CIRCLE;
                berserker.arena_radius = 42;
                berserker.arena_height = 52;
                berserker.floor_palette = "crimson";
                berserker.artifact_sets = new ArrayList<>(List.of("berserker", "executor", "damocles"));
                berserker.leyline_disorder.title = "嗜血激荡";
                berserker.leyline_disorder.description = "每20秒赋予全队力量I，敌人生命提升20%";
                berserker.leyline_disorder.mob_health_multiplier = 1.2;
                berserker.leyline_disorder.player_effects.add(new LeylineEffect());
                berserker.difficulties = buildThemedDifficulties(
                        List.of(
                                wave(spawn("minecraft:vindicator", 4, false), spawn("cataclysm:ignited_berserker", 2, false)),
                                wave(spawn("cataclysm:aptrgangr", 2, false), spawn("occultism:wild_hunt_wither_skeleton", 3, false))
                        ),
                        List.of());
                Files.writeString(artifactDir.resolve("berserker_executor.json"), GSON.toJson(berserker), StandardCharsets.UTF_8);
            }

            if (bossEmpty) {
                // Native structure starter: Ignis Burning Arena
                DomainDefinition ignis = new DomainDefinition();
                ignis.id = "boss_ignis";
                ignis.name = "焰魔 · 烈焰竞技场";
                ignis.category = DomainCategory.BOSS;
                ignis.order = 3;
                ignis.icon = "cataclysm:ignitium_ingot";
                ignis.arena_type = ArenaType.NATIVE_STRUCTURE;
                ignis.structure_template = "cataclysm:burning_arena";
                ignis.arena_radius = 42;
                ignis.arena_height = 52;
                ignis.floor_palette = "ember";
                ignis.leyline_disorder.title = "炽焰涌动";
                ignis.leyline_disorder.description = "每20秒赋予全队抗火，敌人攻击提升15%";
                ignis.leyline_disorder.mob_damage_multiplier = 1.15;
                LeylineEffect fireRes = new LeylineEffect();
                fireRes.effect = "minecraft:fire_resistance";
                fireRes.duration_ticks = 300;
                fireRes.interval_ticks = 400;
                ignis.leyline_disorder.player_effects.add(fireRes);
                ignis.difficulties = buildThemedDifficulties(
                        List.of(
                                wave(spawn("cataclysm:ignited_revenant", 2, false), spawn("cataclysm:ignited_berserker", 2, false)),
                                wave(spawn("cataclysm:ignis", 1, true))
                        ),
                        List.of(reward("cataclysm:ignitium_ingot", 1, 2)));
                Files.writeString(bossDir.resolve("boss_ignis.json"), GSON.toJson(ignis), StandardCharsets.UTF_8);

                // Vast ocean starter: The Leviathan
                DomainDefinition leviathan = new DomainDefinition();
                leviathan.id = "boss_leviathan";
                leviathan.name = "利维坦 · 深渊汪洋";
                leviathan.category = DomainCategory.BOSS;
                leviathan.order = 8;
                leviathan.icon = "cataclysm:abyssal_egg";
                leviathan.arena_type = ArenaType.VAST_OCEAN;
                leviathan.arena_radius = 44;
                leviathan.arena_height = 42;
                leviathan.floor_palette = "ocean";
                leviathan.leyline_disorder.title = "深渊暗流";
                leviathan.leyline_disorder.description = "每20秒赋予全队水下呼吸，敌人生命提升15%";
                leviathan.leyline_disorder.mob_health_multiplier = 1.15;
                LeylineEffect waterBreath = new LeylineEffect();
                waterBreath.effect = "minecraft:water_breathing";
                waterBreath.duration_ticks = 360;
                waterBreath.interval_ticks = 400;
                leviathan.leyline_disorder.player_effects.add(waterBreath);
                leviathan.difficulties = buildThemedDifficulties(
                        List.of(
                                wave(spawn("cataclysm:deepling_warlock", 2, false), spawn("cataclysm:deepling_brute", 3, false)),
                                wave(spawn("cataclysm:the_leviathan", 1, true))
                        ),
                        List.of(reward("cataclysm:abyssal_egg", 1, 1)));
                Files.writeString(bossDir.resolve("boss_leviathan.json"), GSON.toJson(leviathan), StandardCharsets.UTF_8);

                // Parkour platform starter: Sculptor
                DomainDefinition sculptor = new DomainDefinition();
                sculptor.id = "boss_sculptor";
                sculptor.name = "通臂大师 · 试炼高台";
                sculptor.category = DomainCategory.BOSS;
                sculptor.order = 12;
                sculptor.icon = "mowziesmobs:earthrend_gauntlet";
                sculptor.arena_type = ArenaType.PARKOUR_PLATFORM;
                sculptor.arena_radius = 42;
                sculptor.arena_height = 64;
                sculptor.floor_palette = "jade";
                sculptor.leyline_disorder.title = "灵石轻身";
                sculptor.leyline_disorder.description = "每15秒赋予全队跳跃提升I";
                LeylineEffect jumpBoost = new LeylineEffect();
                jumpBoost.effect = "minecraft:jump_boost";
                jumpBoost.duration_ticks = 260;
                jumpBoost.interval_ticks = 300;
                sculptor.leyline_disorder.player_effects.add(jumpBoost);
                sculptor.difficulties = buildThemedDifficulties(
                        List.of(
                                wave(spawn("mowziesmobs:bluff", 4, false)),
                                wave(spawn("mowziesmobs:sculptor", 1, true))
                        ),
                        List.of(reward("mowziesmobs:earthrend_gauntlet", 1, 1)));
                Files.writeString(bossDir.resolve("boss_sculptor.json"), GSON.toJson(sculptor), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("写入初始秘境配置失败: {}", e.toString());
        }
    }

    private static SpawnEntry spawn(String entity, int count, boolean boss) {
        SpawnEntry s = new SpawnEntry();
        s.entity = entity;
        s.count = count;
        s.boss = boss;
        return s;
    }

    private static WaveDef wave(SpawnEntry... entries) {
        WaveDef w = new WaveDef();
        for (SpawnEntry e : entries) w.spawns.add(e);
        return w;
    }

    private static RewardEntry reward(String item, int min, int max) {
        RewardEntry r = new RewardEntry();
        r.item = item;
        r.min = min;
        r.max = max;
        r.weight = 20;
        return r;
    }

    private static List<DifficultyDef> buildThemedDifficulties(List<WaveDef> templateWaves, List<RewardEntry> guaranteed) {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        List<DifficultyDef> list = new ArrayList<>(5);
        for (int tier = 1; tier <= 5; tier++) {
            DifficultyDef d = new DifficultyDef();
            d.tier = tier;
            d.name = "难度 " + numerals[tier - 1];
            d.time_limit_seconds = 360 + tier * 30;
            d.star_thresholds_remaining = new ArrayList<>(List.of(240, 120, 0));
            d.ticket_item = "simcreative:domain_key_" + tier;
            d.ticket_count = 1;
            for (WaveDef tw : templateWaves) {
                WaveDef copy = new WaveDef();
                for (SpawnEntry se : tw.spawns) {
                    SpawnEntry c = new SpawnEntry();
                    c.entity = se.entity;
                    c.boss = se.boss;
                    c.count = se.boss ? se.count : (se.count + (tier - 1) / 2);
                    c.health_mult = se.health_mult;
                    c.damage_mult = se.damage_mult;
                    copy.spawns.add(c);
                }
                d.waves.add(copy);
            }
            for (RewardEntry gr : guaranteed) {
                RewardEntry c = new RewardEntry();
                c.item = gr.item;
                c.min = gr.min;
                c.max = gr.max;
                c.weight = gr.weight;
                d.guaranteed_rewards.add(c);
            }
            list.add(d);
        }
        return list;
    }

    private static List<DifficultyDef> defaultFiveDifficulties() {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        List<DifficultyDef> list = new ArrayList<>(5);
        for (int tier = 1; tier <= 5; tier++) {
            DifficultyDef d = new DifficultyDef();
            d.tier = tier;
            d.name = "难度 " + numerals[tier - 1];
            d.time_limit_seconds = 360 + tier * 30;
            d.star_thresholds_remaining = new ArrayList<>(List.of(240, 120, 0));
            d.ticket_item = "simcreative:domain_key_" + tier;
            d.ticket_count = 1;
            list.add(d);
        }
        return list;
    }
}
