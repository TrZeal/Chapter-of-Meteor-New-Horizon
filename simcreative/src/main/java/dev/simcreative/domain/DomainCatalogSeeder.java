package dev.simcreative.domain;

import com.google.gson.Gson;
import dev.simcreative.SimCreativeMod;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds the complete default Astral Domains catalog into config/simulated_creative/domains/
 * without overwriting user-edited JSON files:
 * - 11 Artifact Domains covering all 29 L2Artifacts sets (tiers I-V -> ranks 1-5)
 * - 25 Pure Mod Boss Domains (Cataclysm 8, Mowzie 4, Alex's Caves 4, Ars Nouveau 1, Occultism 1,
 *   Goety 4, Goety Hostility 1, Iron's Spells 'n Spellbooks 2)
 * - 1 Endless Abyss domain (infinite floors, 3-pick-1 blessings, milestones & server leaderboard)
 */
public final class DomainCatalogSeeder {
    private DomainCatalogSeeder() { }

    public static void seedMissingDefaults(Gson gson, Path root, Path artifactDir, Path bossDir) {
        try {
            // ── 11 Artifact Domains (100% coverage of all 29 L2Artifacts sets) ──
            writeIfMissing(gson, artifactDir, artifact(
                    "berserker_executor", "狂战与执行之庭", 1, "l2artifacts:berserker_head_5", "crimson",
                    List.of("berserker", "executor", "damocles"),
                    "嗜血激荡", "每20秒赋予全队力量I，敌人生命提升20%", 1.2, 1.0,
                    eff("minecraft:strength", 0, 240, 400),
                    List.of(
                            wave(spawn("minecraft:vindicator", 4, false), spawn("cataclysm:ignited_berserker", 2, false)),
                            wave(spawn("cataclysm:aptrgangr", 2, false), spawn("occultism:wild_hunt_wither_skeleton", 3, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "archer_long_shooter", "破风狙击之庭", 2, "l2artifacts:archer_head_5", "astral",
                    List.of("archer", "long_shooter"),
                    "疾风箭雨", "每20秒赋予全队迅捷I，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:speed", 0, 240, 400),
                    List.of(
                            wave(spawn("minecraft:stray", 4, false), spawn("minecraft:pillager", 3, false)),
                            wave(spawn("cataclysm:royal_draugr", 3, false), spawn("ars_nouveau:wilden_hunter", 2, false), spawn("cataclysm:wadjet", 1, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "froze_physical", "寒风冻土之庭", 3, "l2artifacts:froze_head_5", "frost",
                    List.of("froze", "physical", "protection"),
                    "凛冬重甲", "每20秒赋予全队抗性提升I，敌人生命提升20%", 1.2, 1.0,
                    eff("minecraft:resistance", 0, 200, 400),
                    List.of(
                            wave(spawn("cataclysm:draugr", 4, false), spawn("neovitae:daemonium_glaciaris", 2, false)),
                            wave(spawn("cataclysm:elite_draugr", 3, false), spawn("mowziesmobs:bluff", 3, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "thermal_gilded", "赤焰炉金之庭", 4, "l2artifacts:thermal_head_5", "ember",
                    List.of("thermal", "gilded"),
                    "熔炉炽热", "每20秒赋予全队抗火，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("minecraft:blaze", 4, false), spawn("minecraft:piglin_brute", 3, false)),
                            wave(spawn("cataclysm:ignited_revenant", 2, false), spawn("occultism:afrit_wild", 2, false), spawn("neovitae:daemonium_ignis", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "poisonous_fungus", "毒辐菌沼之庭", 5, "l2artifacts:poisonous_head_5", "toxic",
                    List.of("poisonous", "fungus"),
                    "剧毒孢子", "每20秒赋予全队生命恢复I，敌人生命提升15%", 1.15, 1.0,
                    eff("minecraft:regeneration", 0, 180, 400),
                    List.of(
                            wave(spawn("minecraft:bogged", 4, false), spawn("alexscaves:gammaroach", 4, false)),
                            wave(spawn("alexscaves:brainiac", 2, false), spawn("neovitae:daemonium_corrodis", 2, false), spawn("neovitae:daemonium_pestis", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "vampire_flesh_gluttony", "血肉猩红之庭", 6, "l2artifacts:vampire_head_5", "crimson",
                    List.of("vampire", "flesh", "gluttony"),
                    "猩红渴望", "每20秒赋予全队饱和与力量I，敌人生命提升20%", 1.2, 1.05,
                    eff("minecraft:saturation", 0, 60, 400),
                    List.of(
                            wave(spawn("alexscaves:vesper", 5, false), spawn("alexscaves:corrodent", 3, false)),
                            wave(spawn("neovitae:daemonium_cruoris", 2, false), spawn("neovitae:daemonium_voraxis", 2, false), spawn("neovitae:daemonium_doloris", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "abyss_fury_cell", "深渊亡魂之庭", 7, "l2artifacts:abyss_medal_head_5", "astral",
                    List.of("abyss_medal", "fury_of_fallen", "cell"),
                    "虚空侵蚀", "每20秒赋予全队力量II，敌人生命与攻击提升20%", 1.2, 1.2,
                    eff("minecraft:strength", 1, 200, 400),
                    List.of(
                            wave(spawn("alexscaves:underzealot", 4, false), spawn("cataclysm:deepling_brute", 3, false)),
                            wave(spawn("alexscaves:watcher", 2, false), spawn("cataclysm:deepling_warlock", 2, false), spawn("neovitae:daemonium_fervidis", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "mage_saint_perfection", "奥术圣殿之庭", 8, "l2artifacts:mage_head_5", "astral",
                    List.of("mage", "saint", "perfection"),
                    "圣辉屏障", "每20秒赋予全队伤害吸收II，敌人生命提升15%", 1.15, 1.0,
                    eff("minecraft:absorption", 1, 240, 400),
                    List.of(
                            wave(spawn("minecraft:witch", 3, false), spawn("minecraft:evoker", 2, false), spawn("cataclysm:deepling_priest", 2, false)),
                            wave(spawn("ars_nouveau:blazing_weald_walker", 2, false), spawn("ars_nouveau:vexing_weald_walker", 2, false), spawn("alexscaves:licowitch", 1, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "pirate_wrath", "沧海海盗之庭", 9, "l2artifacts:pirate_head_5", "frost",
                    List.of("pirate", "wrath"),
                    "狂涛雷涌", "每20秒赋予全队海豚的恩惠与急迫I，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:haste", 0, 260, 400),
                    List.of(
                            wave(spawn("cataclysm:drowned_host", 4, false), spawn("cataclysm:cindaria", 3, false)),
                            wave(spawn("cataclysm:hippocamtus", 2, false), spawn("cataclysm:clawdian", 2, false), spawn("alexscaves:deep_one_knight", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "gambler_scroll_clover", "赌徒兵策之庭", 10, "l2artifacts:gambler_head_5", "ember",
                    List.of("gambler", "ancient_scroll", "luck_clover"),
                    "命轮奇谋", "每20秒赋予全队幸运II，敌人生命提升15%", 1.15, 1.1,
                    eff("minecraft:luck", 1, 300, 400),
                    List.of(
                            wave(spawn("cataclysm:koboleton", 5, false), spawn("cataclysm:the_watcher", 3, false)),
                            wave(spawn("cataclysm:kobolediator", 2, false), spawn("cataclysm:the_prowler", 2, false), spawn("occultism:possessed_evoker", 2, false))
                    )));

            writeIfMissing(gson, artifactDir, artifact(
                    "slimy_sun_flora", "翠阳史莱姆之庭", 11, "l2artifacts:slimy_head_5", "jade",
                    List.of("slimy", "photosynthesis", "sun_block"),
                    "日光滋养", "每15秒赋予全队跳跃提升I与生命恢复I", 1.1, 1.0,
                    eff("minecraft:jump_boost", 0, 240, 300),
                    List.of(
                            wave(spawn("alexscaves:ferrouslime", 4, false), spawn("alexscaves:caramel_cube", 3, false), spawn("neovitae:slime_vitae", 3, false)),
                            wave(spawn("mowziesmobs:foliaath", 3, false), spawn("mowziesmobs:umvuthana", 4, false))
                    )));

            // ── 25 Pure Mod Boss Domains (Cataclysm 8, Mowzie 4, Alex's Caves 4, Ars 1, Occultism 1, Goety 4, GoetyHostility 1, Iron's Spells 2) ──
            // Cataclysm (8)
            writeIfMissing(gson, bossDir, boss(
                    "boss_ender_guardian", "末影守卫 · 废墟堡垒", 1, "cataclysm:void_core",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "astral",
                    "虚空震荡", "每20秒赋予全队缓降，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:slow_falling", 0, 160, 400),
                    List.of(
                            wave(spawn("cataclysm:endermaptera", 4, false), spawn("cataclysm:ender_golem", 1, false)),
                            wave(spawn("cataclysm:ender_guardian", 1, true))
                    ),
                    List.of(reward("cataclysm:void_core", 1, 1), reward("cataclysm:music_disc_ender_guardian", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_netherite_monstrosity", "下界合金巨兽 · 灵魂锻炉", 2, "cataclysm:monstrous_horn",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "ember",
                    "熔岩锻魂", "每20秒赋予全队抗火，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("minecraft:piglin_brute", 3, false), spawn("minecraft:magma_cube", 3, false)),
                            wave(spawn("cataclysm:netherite_monstrosity", 1, true))
                    ),
                    List.of(reward("cataclysm:monstrous_horn", 1, 2), reward("cataclysm:music_disc_netherite_monstrosity", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_ignis", "焰魔 · 烈焰竞技场", 3, "cataclysm:ignitium_ingot",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "ember",
                    "炽焰涌动", "每20秒赋予全队抗火，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("cataclysm:ignited_revenant", 2, false), spawn("cataclysm:ignited_berserker", 2, false)),
                            wave(spawn("cataclysm:ignis", 1, true))
                    ),
                    List.of(reward("cataclysm:ignitium_ingot", 1, 2), reward("cataclysm:burning_ashes", 1, 2), reward("cataclysm:music_disc_ignis", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_harbinger", "先驱者 · 古代工厂", 4, "cataclysm:witherite_ingot",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "crimson",
                    "过载核心", "每20秒赋予全队急迫I，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:haste", 0, 240, 400),
                    List.of(
                            wave(spawn("cataclysm:the_watcher", 3, false), spawn("cataclysm:the_prowler", 2, false)),
                            wave(spawn("cataclysm:the_harbinger", 1, true))
                    ),
                    List.of(reward("cataclysm:witherite_ingot", 1, 2), reward("cataclysm:music_disc_the_harbinger", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_ancient_remnant", "远古遗魂 · 诅咒金字塔", 5, "cataclysm:ancient_metal_ingot",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "ember",
                    "沙暴残响", "每20秒赋予全队迅捷I，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:speed", 0, 240, 400),
                    List.of(
                            wave(spawn("cataclysm:kobolediator", 2, false), spawn("cataclysm:wadjet", 2, false)),
                            wave(spawn("cataclysm:ancient_remnant", 1, true))
                    ),
                    List.of(reward("cataclysm:ancient_metal_ingot", 2, 4), reward("cataclysm:remnant_skull", 1, 1), reward("cataclysm:music_disc_ancient_remnant", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_maledictus", "咒翼灵骸 · 霜冻监狱", 6, "cataclysm:cursium_ingot",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "frost",
                    "幽魂寒牢", "每20秒赋予全队力量I，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:strength", 0, 240, 400),
                    List.of(
                            wave(spawn("cataclysm:aptrgangr", 2, false), spawn("cataclysm:elite_draugr", 3, false)),
                            wave(spawn("cataclysm:maledictus", 1, true))
                    ),
                    List.of(reward("cataclysm:cursium_ingot", 1, 2), reward("cataclysm:music_disc_maledictus", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_scylla", "斯库拉 · 卫城天穹", 7, "cataclysm:lacrima",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "frost",
                    "霆浪风暴", "每20秒赋予全队水下呼吸，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:water_breathing", 0, 300, 400),
                    List.of(
                            wave(spawn("cataclysm:clawdian", 2, false), spawn("cataclysm:hippocamtus", 2, false)),
                            wave(spawn("cataclysm:scylla", 1, true))
                    ),
                    List.of(reward("cataclysm:lacrima", 1, 2), reward("cataclysm:essence_of_the_storm", 1, 1), reward("cataclysm:music_disc_scylla", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_leviathan", "利维坦 · 深渊汪洋", 8, "cataclysm:abyssal_egg",
                    DomainConfig.ArenaType.VAST_OCEAN, "", 44, 42, "ocean",
                    "深渊暗流", "每20秒赋予全队水下呼吸，敌人生命提升15%", 1.15, 1.0,
                    eff("minecraft:water_breathing", 0, 360, 400),
                    List.of(
                            wave(spawn("cataclysm:deepling_warlock", 2, false), spawn("cataclysm:deepling_brute", 3, false)),
                            wave(spawn("cataclysm:the_leviathan", 1, true))
                    ),
                    List.of(reward("cataclysm:abyssal_egg", 1, 1), reward("cataclysm:tidal_claws", 1, 1), reward("cataclysm:music_disc_the_leviathan", 1, 1))));

            // Mowzie's Mobs (4)
            writeIfMissing(gson, bossDir, boss(
                    "boss_wroughtnaut", "钢铁守护者 · 锻铁密室", 9, "mowziesmobs:wrought_axe",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 38, 48, "astral",
                    "精钢壁垒", "每20秒赋予全队抗性提升I，首领生命提升10%", 1.1, 1.0,
                    eff("minecraft:resistance", 0, 200, 400),
                    List.of(
                            wave(spawn("mowziesmobs:ferrous_wroughtnaut", 1, true))
                    ),
                    List.of(reward("mowziesmobs:wrought_axe", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_frostmaw", "霜冻巨兽 · 冰晶巢穴", 10, "mowziesmobs:ice_crystal",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 40, 48, "frost",
                    "极寒吐息", "每20秒赋予全队迅捷I，首领生命提升10%", 1.1, 1.0,
                    eff("minecraft:speed", 0, 240, 400),
                    List.of(
                            wave(spawn("minecraft:stray", 3, false)),
                            wave(spawn("mowziesmobs:frostmaw", 1, true))
                    ),
                    List.of(reward("mowziesmobs:ice_crystal", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_umvuthi", "太阳鸟 · 乌姆塔纳圣林", 11, "mowziesmobs:sol_visage",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 40, 48, "ember",
                    "烈日恩赐", "每20秒赋予全队抗火，敌人生命提升10%", 1.1, 1.0,
                    eff("minecraft:fire_resistance", 0, 260, 400),
                    List.of(
                            wave(spawn("mowziesmobs:umvuthana", 4, false), spawn("mowziesmobs:umvuthana_raptor", 2, false)),
                            wave(spawn("mowziesmobs:umvuthi", 1, true))
                    ),
                    List.of(reward("mowziesmobs:sol_visage", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_sculptor", "通臂大师 · 登阶云台", 12, "mowziesmobs:earthrend_gauntlet",
                    DomainConfig.ArenaType.PARKOUR_PLATFORM, "", 42, 64, "jade",
                    "灵石轻身", "每15秒赋予全队跳跃提升I", 1.0, 1.0,
                    eff("minecraft:jump_boost", 0, 260, 300),
                    List.of(
                            wave(spawn("mowziesmobs:bluff", 4, false)),
                            wave(spawn("mowziesmobs:sculptor", 1, true))
                    ),
                    List.of(reward("mowziesmobs:earthrend_gauntlet", 1, 1))));

            // Alex's Caves (4)
            writeIfMissing(gson, bossDir, boss(
                    "boss_luxtructosaurus", "暝煌龙 · 火山穹庭", 13, "alexscaves:tectonic_shard",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 46, 62, "ember",
                    "地壳震怒", "每20秒赋予全队抗火，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("alexscaves:vallumraptor", 4, false), spawn("alexscaves:tremorsaurus", 1, false)),
                            wave(spawn("alexscaves:luxtructosaurus", 1, true))
                    ),
                    List.of(reward("alexscaves:tectonic_shard", 2, 4), reward("alexscaves:amber_curiosity", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_tremorzilla", "撼地斯拉 · 核爆穹庭", 14, "alexscaves:uranium",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 46, 62, "toxic",
                    "辐射激涌", "每20秒赋予全队生命恢复I，首领生命提升20%", 1.2, 1.05,
                    eff("minecraft:regeneration", 0, 200, 400),
                    List.of(
                            wave(spawn("alexscaves:brainiac", 3, false), spawn("alexscaves:gammaroach", 4, false)),
                            wave(spawn("alexscaves:tremorzilla", 1, true))
                    ),
                    List.of(reward("alexscaves:uranium", 4, 8), reward("alexscaves:tremorzilla_egg", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_hullbreaker", "碎船兽 · 深渊海沟", 15, "alexscaves:immortal_embryo",
                    DomainConfig.ArenaType.VAST_OCEAN, "", 44, 42, "ocean",
                    "海沟暗压", "每20秒赋予全队水下呼吸与夜视，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:water_breathing", 0, 360, 400),
                    List.of(
                            wave(spawn("alexscaves:deep_one_knight", 2, false), spawn("alexscaves:deep_one_mage", 2, false)),
                            wave(spawn("alexscaves:hullbreaker", 1, true))
                    ),
                    List.of(reward("alexscaves:immortal_embryo", 1, 1), reward("alexscaves:pearl", 3, 6))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_forsaken", "遗弃者 · 荒芜幽渊", 16, "alexscaves:pure_darkness",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "astral",
                    "幽渊凝视", "每20秒赋予全队夜视，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:night_vision", 0, 400, 400),
                    List.of(
                            wave(spawn("alexscaves:underzealot", 4, false), spawn("alexscaves:watcher", 2, false)),
                            wave(spawn("alexscaves:forsaken", 1, true))
                    ),
                    List.of(reward("alexscaves:pure_darkness", 2, 4))));

            // Magic Bosses (2)
            writeIfMissing(gson, bossDir, boss(
                    "boss_wilden_chimera", "荒野奇美拉 · 秘林仪庭", 17, "ars_nouveau:wilden_tribute",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "jade",
                    "魔源共鸣", "每20秒赋予全队速度I与生命恢复I", 1.1, 1.0,
                    eff("minecraft:regeneration", 0, 180, 400),
                    List.of(
                            wave(spawn("ars_nouveau:wilden_hunter", 2, false), spawn("ars_nouveau:wilden_guardian", 2, false), spawn("ars_nouveau:wilden_stalker", 2, false)),
                            wave(spawn("ars_nouveau:wilden_boss", 1, true))
                    ),
                    List.of(reward("ars_nouveau:wilden_tribute", 1, 1), reward("ars_nouveau:source_gem", 4, 8))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_marid_unbound", "未受缚的魔王 · 异界祭坛", 18, "occultism:marid_essence",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "crimson",
                    "异界献祭", "每20秒赋予全队力量I，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:strength", 0, 240, 400),
                    List.of(
                            wave(spawn("occultism:afrit_wild", 2, false), spawn("occultism:wild_hunt_wither_skeleton", 3, false)),
                            wave(spawn("occultism:marid_unbound", 1, true))
                    ),
                    List.of(reward("occultism:marid_essence", 1, 2), reward("occultism:iesnium_ingot", 2, 4))));

            // Goety (4) + Goety Hostility (1)
            writeIfMissing(gson, bossDir, boss(
                    "boss_goety_apostle", "使徒 · 渎神祭坛", 19, "goety:unholy_blood",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 44, 56, "crimson",
                    "渎神圣焰", "每20秒赋予全队抗火，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("goety:heretic", 3, false), spawn("goety:wither_necromancer", 2, false)),
                            wave(spawn("goety:apostle", 1, true))
                    ),
                    List.of(reward("goety:unholy_blood", 1, 1), reward("goety:forbidden_fragment", 1, 2), reward("goety:music_disc_apostle", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_goety_vizier", "灾厄宰相 · 暗影厅堂", 20, "goety:soul_ruby",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "astral",
                    "暗影诏令", "每20秒赋予全队伤害吸收I，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:absorption", 0, 240, 400),
                    List.of(
                            wave(spawn("goety:minister", 1, false), spawn("goety:conquillager", 3, false), spawn("goety:inquillager", 2, false)),
                            wave(spawn("goety:vizier", 1, true))
                    ),
                    List.of(reward("goety:soul_ruby", 1, 1), reward("goety:ravaging_scroll", 1, 1), reward("goety:music_disc_vizier", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_goety_redstone_monstrosity", "红石巨兽 · 熔铁巨炉", 21, "goety:redstone_monstrosity_head",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 44, 54, "ember",
                    "红石过载", "每20秒赋予全队抗火，首领生命提升20%", 1.2, 1.0,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("goety:hostile_redstone_golem", 2, false), spawn("goety:crusher", 3, false)),
                            wave(spawn("goety:hostile_redstone_monstrosity", 1, true))
                    ),
                    List.of(reward("goety:reinforced_redstone_block", 1, 2), reward("goety:dark_ingot", 2, 4), reward("goety:music_disc_rm", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_goety_ender_keeper", "末影守护者 · 虚空回廊", 22, "goety:void_echo",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "astral",
                    "虚空凝视", "每20秒赋予全队缓降，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:slow_falling", 0, 180, 400),
                    List.of(
                            wave(spawn("goety:watchling", 3, false), spawn("goety:blastling", 2, false), spawn("goety:snareling", 2, false)),
                            wave(spawn("goety:ender_keeper", 1, true))
                    ),
                    List.of(reward("goety:void_echo", 1, 2), reward("goety:shadow_essence", 2, 4), reward("goety:music_disc_keeper", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_goety_wildfire", "野火 · 炽焰炼狱", 23, "goety:blazing_helm",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 40, 50, "ember",
                    "炼狱盾焰", "每20秒赋予全队抗火，敌人攻击提升15%", 1.0, 1.15,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("goetyhostility:inferno", 3, false), spawn("minecraft:blaze", 3, false)),
                            wave(spawn("goetyhostility:wildfire", 1, true))
                    ),
                    List.of(reward("goety:blazing_helm", 1, 1), reward("goetyhostility:cooled_magma_block", 4, 8), reward("goetyhostility:music_disc_wildfire", 1, 1))));

            // Iron's Spells 'n Spellbooks (2)
            writeIfMissing(gson, bossDir, boss(
                    "boss_irons_dead_king", "死者之王 · 地下墓穴", 24, "irons_spellbooks:necronomicon_spell_book",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "crimson",
                    "亡君挽歌", "每20秒赋予全队力量I，首领生命提升15%", 1.15, 1.0,
                    eff("minecraft:strength", 0, 240, 400),
                    List.of(
                            wave(spawn("irons_spellbooks:necromancer", 3, false), spawn("irons_spellbooks:cryomancer", 2, false)),
                            wave(spawn("irons_spellbooks:dead_king", 1, true))
                    ),
                    List.of(reward("irons_spellbooks:tarnished_helmet", 1, 1), reward("irons_spellbooks:arcane_essence", 8, 16), reward("irons_spellbooks:necronomicon_spell_book", 1, 1))));

            writeIfMissing(gson, bossDir, boss(
                    "boss_irons_fire_boss", "提洛斯回响 · 远古城堡", 25, "irons_spellbooks:pyrium_ingot",
                    DomainConfig.ArenaType.VOID_CIRCLE, "", 42, 52, "ember",
                    "原初受火", "每20秒赋予全队抗火，首领攻击提升15%", 1.0, 1.15,
                    eff("minecraft:fire_resistance", 0, 300, 400),
                    List.of(
                            wave(spawn("irons_spellbooks:citadel_keeper", 3, false), spawn("irons_spellbooks:pyromancer", 2, false)),
                            wave(spawn("irons_spellbooks:fire_boss", 1, true))
                    ),
                    List.of(reward("irons_spellbooks:pyrium_ingot", 1, 2), reward("irons_spellbooks:cinder_essence", 4, 8), reward("irons_spellbooks:divine_soulshard", 1, 2))));

            // ── 1 Endless Abyss Domain ──
            Path endlessFile = root.resolve("endless.json");
            if (!Files.exists(endlessFile)) {
                DomainConfig.DomainDefinition endless = new DomainConfig.DomainDefinition();
                endless.id = "endless_abyss";
                endless.name = "星渊无尽";
                endless.category = DomainConfig.DomainCategory.ENDLESS;
                endless.order = 1;
                endless.icon = "simcreative:domain_key_5";
                endless.arena_type = DomainConfig.ArenaType.VOID_CIRCLE;
                endless.arena_radius = 44;
                endless.arena_height = 56;
                endless.floor_palette = "astral";
                endless.leyline_disorder.title = "无尽潮汐";
                endless.leyline_disorder.description = "每清一层三选一星渊赐福，每5层降临模组首领";
                endless.difficulties = buildDifficulties(List.of(), List.of(), 180);
                Files.writeString(endlessFile, gson.toJson(endless), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            SimCreativeMod.LOGGER.error("释放完整星穹秘境配置失败: {}", e.toString());
        }
    }

    private static void writeIfMissing(Gson gson, Path dir, DomainConfig.DomainDefinition def) throws Exception {
        Path file = dir.resolve(def.id + ".json");
        if (!Files.exists(file)) {
            Files.writeString(file, gson.toJson(def), StandardCharsets.UTF_8);
        }
    }

    private static DomainConfig.DomainDefinition artifact(
            String id, String name, int order, String icon, String palette,
            List<String> sets, String leyTitle, String leyDesc, double mobHp, double mobDmg,
            DomainConfig.LeylineEffect effect, List<DomainConfig.WaveDef> waves) {
        DomainConfig.DomainDefinition d = new DomainConfig.DomainDefinition();
        d.id = id;
        d.name = name;
        d.category = DomainConfig.DomainCategory.ARTIFACT;
        d.order = order;
        d.icon = icon;
        d.arena_type = DomainConfig.ArenaType.VOID_CIRCLE;
        d.arena_radius = 42;
        d.arena_height = 52;
        d.floor_palette = palette;
        d.artifact_sets = new ArrayList<>(sets);
        d.leyline_disorder.title = leyTitle;
        d.leyline_disorder.description = leyDesc;
        d.leyline_disorder.mob_health_multiplier = mobHp;
        d.leyline_disorder.mob_damage_multiplier = mobDmg;
        if (effect != null) d.leyline_disorder.player_effects.add(effect);
        d.difficulties = buildDifficulties(waves, List.of(), 360);
        return d;
    }

    private static DomainConfig.DomainDefinition boss(
            String id, String name, int order, String icon,
            DomainConfig.ArenaType arenaType, String structureId, int radius, int height, String palette,
            String leyTitle, String leyDesc, double mobHp, double mobDmg,
            DomainConfig.LeylineEffect effect, List<DomainConfig.WaveDef> waves,
            List<DomainConfig.RewardEntry> guaranteed) {
        DomainConfig.DomainDefinition d = new DomainConfig.DomainDefinition();
        d.id = id;
        d.name = name;
        d.category = DomainConfig.DomainCategory.BOSS;
        d.order = order;
        d.icon = icon;
        d.arena_type = arenaType;
        d.structure_template = structureId;
        d.arena_radius = radius;
        d.arena_height = height;
        d.floor_palette = palette;
        d.leyline_disorder.title = leyTitle;
        d.leyline_disorder.description = leyDesc;
        d.leyline_disorder.mob_health_multiplier = mobHp;
        d.leyline_disorder.mob_damage_multiplier = mobDmg;
        if (effect != null) d.leyline_disorder.player_effects.add(effect);
        d.difficulties = buildBossTiersIIItoV(waves, guaranteed, 420);
        return d;
    }

    private static DomainConfig.LeylineEffect eff(String id, int amp, int dur, int interval) {
        DomainConfig.LeylineEffect e = new DomainConfig.LeylineEffect();
        e.effect = id;
        e.amplifier = amp;
        e.duration_ticks = dur;
        e.interval_ticks = interval;
        return e;
    }

    private static DomainConfig.SpawnEntry spawn(String entity, int count, boolean boss) {
        DomainConfig.SpawnEntry s = new DomainConfig.SpawnEntry();
        s.entity = entity;
        s.count = count;
        s.boss = boss;
        return s;
    }

    private static DomainConfig.WaveDef wave(DomainConfig.SpawnEntry... entries) {
        DomainConfig.WaveDef w = new DomainConfig.WaveDef();
        for (DomainConfig.SpawnEntry e : entries) w.spawns.add(e);
        return w;
    }

    private static DomainConfig.RewardEntry reward(String item, int min, int max) {
        DomainConfig.RewardEntry r = new DomainConfig.RewardEntry();
        r.item = item;
        r.min = min;
        r.max = max;
        r.weight = 20;
        return r;
    }

    /** All 25 Boss Domains expose Tiers III-V (simcreative:domain_key_3..5, Epic/Legendary/Mythic artifacts). */
    private static List<DomainConfig.DifficultyDef> buildBossTiersIIItoV(
            List<DomainConfig.WaveDef> templateWaves, List<DomainConfig.RewardEntry> guaranteed, int baseSeconds) {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        List<DomainConfig.DifficultyDef> list = new ArrayList<>(3);
        for (int tier = DomainConfig.BOSS_MIN_TIER; tier <= 5; tier++) {
            DomainConfig.DifficultyDef d = new DomainConfig.DifficultyDef();
            d.tier = tier;
            d.name = "难度 " + numerals[tier - 1];
            d.time_limit_seconds = baseSeconds + tier * 35;
            d.star_thresholds_remaining = new ArrayList<>(List.of(baseSeconds * 2 / 3, baseSeconds / 3, 0));
            d.ticket_item = "simcreative:domain_key_" + tier;
            d.ticket_count = 1;
            if (!templateWaves.isEmpty()) {
                for (DomainConfig.WaveDef tw : templateWaves) {
                    d.waves.add(copyWave(tw, 0));
                }
            }
            for (DomainConfig.RewardEntry gr : guaranteed) {
                DomainConfig.RewardEntry c = new DomainConfig.RewardEntry();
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

    private static List<DomainConfig.DifficultyDef> buildDifficulties(
            List<DomainConfig.WaveDef> templateWaves, List<DomainConfig.RewardEntry> guaranteed, int baseSeconds) {
        String[] numerals = {"I", "II", "III", "IV", "V"};
        boolean hasBossWave = templateWaves.stream().anyMatch(
                w -> w.spawns.stream().anyMatch(se -> se.boss));
        List<DomainConfig.DifficultyDef> list = new ArrayList<>(5);
        for (int tier = 1; tier <= 5; tier++) {
            DomainConfig.DifficultyDef d = new DomainConfig.DifficultyDef();
            d.tier = tier;
            d.name = "难度 " + numerals[tier - 1];
            d.time_limit_seconds = baseSeconds + tier * 35;
            d.star_thresholds_remaining = new ArrayList<>(List.of(baseSeconds * 2 / 3, baseSeconds / 3, 0));
            d.ticket_item = "simcreative:domain_key_" + tier;
            d.ticket_count = 1;

            // Keep base wave counts clean so runtime tier_spawn_count_scaling (1.0x - 1.5x) is the single multiplier.
            // Artifact domains are strictly capped at most 2 waves across all tiers I-V.
            if (!templateWaves.isEmpty()) {
                int maxWaves = hasBossWave ? templateWaves.size() : Math.min(2, templateWaves.size());
                for (int i = 0; i < maxWaves; i++) {
                    d.waves.add(copyWave(templateWaves.get(i), 0));
                }
            }
            for (DomainConfig.RewardEntry gr : guaranteed) {
                DomainConfig.RewardEntry c = new DomainConfig.RewardEntry();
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

    private static DomainConfig.WaveDef copyWave(DomainConfig.WaveDef src, int extraPerNonBoss) {
        DomainConfig.WaveDef copy = new DomainConfig.WaveDef();
        for (DomainConfig.SpawnEntry se : src.spawns) {
            DomainConfig.SpawnEntry c = new DomainConfig.SpawnEntry();
            c.entity = se.entity;
            c.boss = se.boss;
            c.count = se.boss ? se.count : (se.count + extraPerNonBoss);
            c.health_mult = se.health_mult;
            c.damage_mult = se.damage_mult;
            copy.spawns.add(c);
        }
        return copy;
    }
}
