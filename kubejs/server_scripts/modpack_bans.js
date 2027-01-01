// 整合包高危 / 破坏平衡 / 创造无限复制 / 防炸档统一禁用与收紧脚本

var CMNH_BANNED_CRAFT_AND_USE = [
    // 一、炸服 / 毁图 / 坏档高危物品
    'oritech:nuke',
    'oritech:low_yield_nuke',
    'oritech:black_hole_block',
    'alexscaves:nuclear_bomb',
    'industrialforegoing:infinity_nuke',
    'sophisticatedbackpacks:inception_upgrade',
    'sophisticatedbackpacks:stack_upgrade_omega_tier',
    'sophisticatedstorage:stack_upgrade_omega_tier',
    // 二、进度破坏 / 超模物品（保留 Artifacts 永恒牛排）
    'mysticalagriculture:infusion_altar',
    'mysticalagriculture:awakening_altar',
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
    // 三、新生魔艺产魔体系收口（仅保留炼金魔源通道）
    'ars_nouveau:volcanic_sourcelink',
    'ars_nouveau:mycelial_sourcelink',
    'ars_nouveau:vitalic_sourcelink',
    'ars_nouveau:agronomic_sourcelink',
]

// 四、各模组创造类物品与无尽联动创造组件：仅移除合成配方（统一收口至通用创造单元与创造模式获取），允许正常放置与使用
var CMNH_CREATIVE_RECIPE_ONLY = [
    'mekanism:creative_bin',
    'mekanism:creative_energy_cube',
    'mekanism:creative_fluid_tank',
    'mekanism:creative_chemical_tank',
    'storagedrawers:creative_storage_upgrade',
    'storagedrawers:creative_vending_upgrade',
    'ae2:creative_energy_cell',
    'ae2:creative_item_cell',
    'ae2:creative_fluid_cell',
    'appmek:creative_chemical_cell',
    'arseng:creative_source_cell',
    'appbot:creative_mana_cell',
    'botania:creative_pool',
    'botania:creative_mana_pool',
    'avaritia_integration:infinity_mana_pool',
    'avaritia_integration:asgard_dandelion',
    'avaritia_integration:asgard_dandelion_floating',
    'avaritia_integration:creative_compressed_iron',
    'avaritia_integration:creative_mechanism',
    'avaritia_integration:creative_compound',
    'mysticalagradditions:creative_essence',
    'pneumaticcraft:creative_compressor',
    'pneumaticcraft:creative_compressed_iron_block',
    'create:creative_motor',
    'create:creative_fluid_tank',
    'create:creative_crate',
    'create:creative_blaze_cake',
    'ars_nouveau:creative_source_jar',
    'ars_nouveau:creative_spell_book',
    'oritech:creative_tank_block',
    'oritech:creative_storage_block',
]

var CMNH_BANNED_BLOCKS = [
    'oritech:nuke',
    'oritech:low_yield_nuke',
    'oritech:black_hole_block',
    'alexscaves:nuclear_bomb',
    'mysticalagriculture:infusion_altar',
    'mysticalagriculture:awakening_altar',
    'botania:loonium',
    'botania:floating_loonium',
    'ars_nouveau:volcanic_sourcelink',
    'ars_nouveau:mycelial_sourcelink',
    'ars_nouveau:vitalic_sourcelink',
    'ars_nouveau:agronomic_sourcelink',
]

var CMNH_BANNED_ENTITIES = [
    'industrialforegoing:infinity_nuke',
]

function isCmnhBannedId(id) {
    if (!id) return false
    if (CMNH_BANNED_CRAFT_AND_USE.indexOf(id) !== -1) return true
    if (id.indexOf('more_tier_upgrade:') === 0) return true
    if (id.indexOf('avaritia_expand:') === 0 && /tnt/i.test(id)) return true
    if (id.indexOf('poopsky:') === 0 && /(tnt|time|freeze|stop|clock)/i.test(id)) return true
    return false
}

function isCmnhBannedBlockId(id) {
    if (!id) return false
    if (CMNH_BANNED_BLOCKS.indexOf(id) !== -1) return true
    if (id.indexOf('avaritia_expand:') === 0 && /tnt/i.test(id)) return true
    if (id.indexOf('poopsky:') === 0 && /(tnt|time|freeze|stop|clock)/i.test(id)) return true
    return false
}

function isCmnhBannedEntityId(id) {
    if (!id) return false
    return CMNH_BANNED_ENTITIES.indexOf(id) !== -1
}

ServerEvents.recipes(function (event) {
    CMNH_BANNED_CRAFT_AND_USE.forEach(function (id) {
        if (Item.exists(id)) {
            event.remove({ output: id })
        }
    })
    CMNH_CREATIVE_RECIPE_ONLY.forEach(function (id) {
        if (Item.exists(id)) {
            event.remove({ output: id })
        }
    })
    // 禁用全部「更多精妙堆叠」超高倍率堆叠升级，防止大 NBT 爆包/坏档
    event.remove({ mod: 'more_tier_upgrade' })
    // 禁用无尽贪婪拓展 TNT 与空中厕所爆炸/时停类合成
    event.remove({ mod: 'avaritia_expand', output: /.*tnt.*/i })
    event.remove({ mod: 'poopsky', output: /.*(tnt|time|freeze|stop|clock).*/i })

    // 精确移除无尽创造物品配方、机械动力跳过 9×9 终焉台配方、粪便刷核废料与廉价中子素链、以及苍蝇桶越级稀有矿产出
    ;[
        'avaritia:ae2_creative_energy_cell',
        'avaritia:botania_creative_pool',
        'avaritia:botania_mana_tablet',
        'avaritia:creative_storage_upgrade',
        'avaritia:eio_creative_power',
        'avaritia:mek_creative_bin',
        'avaritia:mek_creative_chemical_tank',
        'avaritia:mek_creative_energy_cube',
        'avaritia:mek_creative_fluid_tank',
        'industrialforegoing:dissolution_chamber/infinity_nuke',
        'avaritia_integration:infinity_mana_pool',
        'avaritia_integration:creative_compressed_iron',
        'avaritia_integration:create/creative_compound',
        'avaritia_integration:create/creative_mechanism',
        'avaritia_integration:create/mechanical_crafting/cosmic_meatballs',
        'avaritia_integration:create/mechanical_crafting/ultimate_stew',
        'avaritia_integration:create/mechanical_crafting/endest_pearl',
        'botania:petal_apothecary/asgard_dandelion',
        'botania:asgard_dandelion_floating',
        'mysticalagradditions:creative_essence',
        'mekanismpoop:centrifuging/poop_waste_to_nuclear_waste',
        'mekanism:collector/neutron_block',
        'mekanism:collector/neutron_dust',
        'mekanism:enriching/neutron_ingot',
        'poopsky:toilet_plug_wand',
        'poopsky:fly_barrel/certus',
        'poopsky:fly_barrel/sky_dust',
        'poopsky:fly_barrel/diamond',
        'poopsky:fly_barrel/emerald',
        'poopsky:fly_barrel/netherite',
        'poopsky:fly_barrel/osmium',
        'poopsky:fly_barrel/uranium',
        'poopsky:fly_barrel/fluorite',
        'poopsky:fly_barrel/lead',
        'poopsky:fly_barrel/tin',
        'poopsky:fly_barrel/magenta',
        'flyimpact:fly_barrel/nether_star',
        'flyimpact:fly_barrel/end_crystal',
        'flyimpact:nether_star_fragment',
        'flyimpact:nether_star_from_fragments',
        'flyimpact:end_crystal_from_shards',
    ].forEach(function (rid) {
        event.remove({ id: rid })
    })
})

BlockEvents.placed(function (event) {
    var id = String(event.block.id)
    if (!isCmnhBannedBlockId(id)) return
    if (event.entity && event.entity.isPlayer()) {
        event.entity.tell('§c[整合包保护] 该方块已被禁用，无法放置。')
    }
    event.cancel()
})

BlockEvents.rightClicked(function (event) {
    var blockId = event.block ? String(event.block.id) : ''
    if (isCmnhBannedBlockId(blockId)) {
        if (event.player) {
            event.player.tell('§c[整合包保护] 该方块已被禁用，无法交互。')
        }
        event.cancel()
        return
    }
    var itemId = event.item ? String(event.item.id) : ''
    if (!isCmnhBannedEntityId(itemId)) return
    if (event.player) {
        event.player.tell('§c[整合包保护] 该物品已被整合包禁用。')
    }
    event.cancel()
})

EntityEvents.spawned(function (event) {
    if (event.level && event.level.clientSide) return
    var entityType = event.entity ? String(event.entity.type) : ''
    if (!isCmnhBannedEntityId(entityType)) return
    event.cancel()
})

ItemEvents.entityInteracted(function (event) {
    var targetType = event.target ? String(event.target.type) : ''
    if (isCmnhBannedEntityId(targetType)) {
        if (event.player) {
            event.player.tell('§c[整合包保护] 该实体已被禁用，无法交互。')
        }
        event.cancel()
        return
    }
    var itemId = event.item ? String(event.item.id) : ''
    if (!isCmnhBannedEntityId(itemId)) return
    if (event.player) {
        event.player.tell('§c[整合包保护] 该物品已被整合包禁用。')
    }
    event.cancel()
})

ItemEvents.rightClicked(function (event) {
    var id = String(event.item.id)
    if (id === 'avaritia:endest_pearl') {
        if (event.player) {
            event.player.tell('§c[整合包保护] 终望珍珠已禁用投掷，仅作为终局合成材料使用。')
        }
        event.cancel()
        return
    }
    if (!isCmnhBannedId(id)) return
    if (event.player) {
        event.player.tell('§c[整合包保护] 该物品已被整合包禁用。')
    }
    event.cancel()
})
