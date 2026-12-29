// 在 JEI 中隐藏高危/禁用/创造复制物品并标红说明

const CMNH_BANNED_JEI_ITEMS = [
    'oritech:nuke',
    'oritech:low_yield_nuke',
    'oritech:black_hole_block',
    'alexscaves:nuclear_bomb',
    'mysticalagriculture:infusion_altar',
    'mysticalagriculture:awakening_altar',
    'sophisticatedbackpacks:inception_upgrade',
    'sophisticatedbackpacks:stack_upgrade_omega_tier',
    'sophisticatedstorage:stack_upgrade_omega_tier',
    'botania:loonium',
    'botania:floating_loonium',
    'botania:ring_of_loki',
    'relics:chorus_staff',
    'relics:clot_of_time',
    'relics:midnight_mantle',
    'relics:glitchy_mantle',
    'relics:ring_of_the_seven_deadly_sins',
    'poopsky:toilet_plug',
    'poopsky:toilet_plug_wand',
    'flyimpact:nether_star_crumb',
    'flyimpact:nether_star_fragment',
    'flyimpact:end_crystal_shard',
    'ars_nouveau:volcanic_sourcelink',
    'ars_nouveau:mycelial_sourcelink',
    'ars_nouveau:vitalic_sourcelink',
    'ars_nouveau:agronomic_sourcelink',
    'modern_industrialization:lv_steam_turbine',
    'modern_industrialization:mv_steam_turbine',
    'modern_industrialization:hv_steam_turbine',
    'oritech:powered_furnace_block',
    'oritech:fragment_forge_block',
]

const CMNH_BANNED_MI_TURBINES = [
    'modern_industrialization:lv_steam_turbine',
    'modern_industrialization:mv_steam_turbine',
    'modern_industrialization:hv_steam_turbine',
]

const CMNH_BANNED_ORITECH_OVERLAP = [
    'oritech:powered_furnace_block',
    'oritech:fragment_forge_block',
]

const CMNH_BANNED_ARS_SOURCELINKS = [
    'ars_nouveau:volcanic_sourcelink',
    'ars_nouveau:mycelial_sourcelink',
    'ars_nouveau:vitalic_sourcelink',
    'ars_nouveau:agronomic_sourcelink',
]

RecipeViewerEvents.removeEntriesCompletely('item', function (event) {
    CMNH_BANNED_JEI_ITEMS.forEach(function (id) {
        if (Item.exists(id)) {
            event.remove(id)
        }
    })
    if (Platform.isLoaded('more_tier_upgrade')) {
        event.remove('@more_tier_upgrade')
    }
    if (Platform.isLoaded('avaritia_expand')) {
        event.remove(/^avaritia_expand:.*tnt.*/i)
    }
    if (Platform.isLoaded('poopsky')) {
        event.remove(/^poopsky:.*(tnt|time|freeze|stop|clock).*/i)
    }
})

// 序列装配过渡半成品仅在 JEI 右侧索引栏隐藏（保留序列装配配方内的步骤展示）
RecipeViewerEvents.removeEntries('item', function (event) {
    [
        'kubejs:incomplete_analog_circuit',
        'kubejs:incomplete_botania_vial',
        'kubejs:incomplete_botania_flask'
    ].forEach(function (id) {
        if (Item.exists(id)) {
            event.remove(id)
        }
    })
})

// 仅在客户端 JEI 隐藏神秘农业原版注魔/觉醒分页（保留服务端配方供星穹双祭坛仪式引擎读取）
RecipeViewerEvents.removeCategories(function (event) {
    if (Platform.isLoaded('mysticalagriculture')) {
        event.remove(['mysticalagriculture:infusion', 'mysticalagriculture:awakening'])
    }
})

ItemEvents.modifyTooltips(function (event) {
    CMNH_BANNED_JEI_ITEMS.forEach(function (id) {
        if (
            id !== 'mysticalagriculture:infusion_altar' &&
            id !== 'mysticalagriculture:awakening_altar' &&
            CMNH_BANNED_ARS_SOURCELINKS.indexOf(id) === -1 &&
            CMNH_BANNED_MI_TURBINES.indexOf(id) === -1 &&
            CMNH_BANNED_ORITECH_OVERLAP.indexOf(id) === -1 &&
            Item.exists(id)
        ) {
            event.add(id, ['§c已禁用：防炸档与平衡保护'])
        }
    })
    CMNH_BANNED_MI_TURBINES.forEach(function (id) {
        if (Item.exists(id)) {
            event.add(id, ['§c已禁用：MI 电气时代请接入奥瑞科技发电体系供电（支持 1 EU = 10 FE 直供）。'])
        }
    })
    CMNH_BANNED_ORITECH_OVERLAP.forEach(function (id) {
        if (Item.exists(id)) {
            event.add(id, ['§c已禁用：基础熔炼与矿石精加工请使用现代工业化（MI）机器体系。'])
        }
    })
    CMNH_BANNED_ARS_SOURCELINKS.forEach(function (id) {
        if (Item.exists(id)) {
            event.add(id, ['§c已禁用：请使用炼金魔源通道获取魔源。'])
        }
    })
    if (Item.exists('ars_nouveau:alchemical_sourcelink')) {
        event.add('ars_nouveau:alchemical_sourcelink', [
            '§a炼金产魔核心',
            '§7· 前期：可投入魔源果实或低阶药水进行产魔。',
            '§7· 中后期：可从流体储罐抽取药水流体高速产魔。',
            '§b· 植魔联动：经植物酿造台酿制并由分液池倒出的植物魔法药水流体享有 1.8× 产魔加成。',
        ])
    }
    if (Platform.isLoaded('more_tier_upgrade')) {
        event.add('@more_tier_upgrade', ['§c已禁用：超高倍率堆叠升级易致数据损坏'])
    }
    if (Item.exists('mysticalagriculture:infusion_altar')) {
        event.add('mysticalagriculture:infusion_altar', ['§c已禁用：请使用星穹注魔祭坛。'])
    }
    if (Item.exists('mysticalagriculture:awakening_altar')) {
        event.add('mysticalagriculture:awakening_altar', ['§c已禁用：请使用星穹觉醒祭坛。'])
    }
    if (Item.exists('avaritia:endest_pearl')) {
        event.add('avaritia:endest_pearl', ['§e终局合成材料，已禁用右键投掷。'])
    }
    if (Item.exists('mekanism:steel_casing')) {
        event.add('mekanism:steel_casing', ['§b通用机械后期工业骨架，需打通奥术网络与中压铝工业后解锁。'])
    }
})
