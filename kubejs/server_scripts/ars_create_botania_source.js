// 植物魔法精酿 × 机械动力序列装配 × 新生魔艺炼金产魔联动脚本
// 1. 屏蔽植物魔法原版植物酿造台（botania:brew）直出配方，保留魔法玻璃小瓶与精灵玻璃烧瓶瓶胚
// 2. 改由机械动力序列装配（create:sequenced_assembly）生产 14 种核心植魔精酿小瓶与烧瓶
// 3. 为全部 14 种精酿小瓶（250 mB）与烧瓶（500 mB）提供机械动力分液池（create:emptying）配方：
//    产出携带真实颜色/效果（minecraft:potion_contents）与植魔标记（minecraft:custom_data.cmnh_botania_brew = true）
//    的 create:potion 流体，供 CurvyMagic 增强后的炼金魔源通道抽取并触发 1.8× 植魔酿造产魔加成
// 4. 补充「魔源果实 + 水 → 机械动力搅拌 → 低阶魔源果实微光药水流体」，作为前期微量炼金产魔过渡

const CMNH_BOTANIA_BREWS = [
    {
        id: 'fleetfeet',
        firstDeploy: 'minecraft:sugar',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:redstone',
        color: 0x33EBFF,
        effects: [
            { id: 'minecraft:speed', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'vigor',
        firstDeploy: 'minecraft:blaze_powder',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:glowstone_dust',
        color: 0xFFC700,
        effects: [
            { id: 'minecraft:strength', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'revitalization',
        firstDeploy: 'minecraft:ghast_tear',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:glowstone_dust',
        color: 0xCD5CAB,
        effects: [
            { id: 'minecraft:regeneration', duration: 500, amplifier: 1 },
        ],
    },
    {
        id: 'restoration',
        firstDeploy: 'minecraft:nether_wart',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:ghast_tear',
        color: 0xCD5CAB,
        effects: [
            { id: 'minecraft:regeneration', duration: 2400, amplifier: 0 },
        ],
    },
    {
        id: 'magmaskin',
        firstDeploy: 'minecraft:magma_cream',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:netherrack',
        color: 0xFF9900,
        effects: [
            { id: 'minecraft:fire_resistance', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'fortitude',
        firstDeploy: 'minecraft:iron_ingot',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:leather',
        color: 0x9146F0,
        effects: [
            { id: 'minecraft:resistance', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'shielding',
        firstDeploy: 'minecraft:golden_apple',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:baked_potato',
        color: 0xE7CC5E,
        effects: [
            { id: 'minecraft:absorption', duration: 1800, amplifier: 3 },
        ],
    },
    {
        id: 'owlsight',
        firstDeploy: 'minecraft:golden_carrot',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:spider_eye',
        color: 0xC2FF66,
        effects: [
            { id: 'minecraft:night_vision', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'gills',
        firstDeploy: 'minecraft:prismarine_crystals',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:glowstone_dust',
        color: 0x98DAC0,
        effects: [
            { id: 'minecraft:water_breathing', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'adrenaline',
        firstDeploy: 'minecraft:gold_nugget',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:sugar',
        color: 0xD9C043,
        effects: [
            { id: 'minecraft:haste', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'mending',
        firstDeploy: 'minecraft:glistering_melon_slice',
        manaCatalyst: 'botania:mana_powder',
        secondDeploy: 'minecraft:potato',
        color: 0xF82423,
        effects: [
            { id: 'minecraft:instant_health', duration: 1, amplifier: 1 },
        ],
    },
    {
        id: 'crimson_shade',
        firstDeploy: 'minecraft:fermented_spider_eye',
        manaCatalyst: 'botania:mana_pearl',
        secondDeploy: 'minecraft:fire_charge',
        color: 0xC30000,
        effects: [
            { id: 'botania:bloodthirst', duration: 7200, amplifier: 0 },
        ],
    },
    {
        id: 'vanitys_emptiness',
        firstDeploy: 'minecraft:ender_pearl',
        manaCatalyst: 'botania:mana_pearl',
        secondDeploy: 'minecraft:gunpowder',
        color: 0xFCE8FA,
        effects: [
            { id: 'botania:emptiness', duration: 7200, amplifier: 0 },
        ],
    },
    {
        id: 'overload',
        firstDeploy: 'botania:manasteel_ingot',
        manaCatalyst: 'botania:mana_diamond',
        secondDeploy: 'minecraft:blaze_powder',
        color: 0x47453D,
        effects: [
            { id: 'minecraft:strength', duration: 1800, amplifier: 3 },
            { id: 'minecraft:speed', duration: 1800, amplifier: 2 },
            { id: 'minecraft:weakness', duration: 3600, amplifier: 1 },
            { id: 'minecraft:hunger', duration: 200, amplifier: 2 },
        ],
    },
]

const CMNH_BREW_VESSELS = [
    {
        suffix: 'vial',
        emptyItem: 'botania:managlass_vial',
        transitionalItem: 'kubejs:incomplete_botania_vial',
        filledItem: 'botania:brew_vial',
        waterAmount: 250,
        fluidAmount: 250,
    },
    {
        suffix: 'flask',
        emptyItem: 'botania:alfglass_flask',
        transitionalItem: 'kubejs:incomplete_botania_flask',
        filledItem: 'botania:brew_flask',
        waterAmount: 500,
        fluidAmount: 500,
    },
]

ServerEvents.recipes(function (event) {
    var hasCreate = Platform.isLoaded('create')
    var hasBotania = Platform.isLoaded('botania')
    var hasArs = Platform.isLoaded('ars_nouveau')

    if (hasBotania && hasCreate) {
        // 移除植物魔法原版植物酿造台直出配方（保留空小瓶/空烧瓶合成）
        event.remove({ type: 'botania:brew' })

        CMNH_BOTANIA_BREWS.forEach(function (brew) {
            var brewId = 'botania:' + brew.id

            CMNH_BREW_VESSELS.forEach(function (vessel) {
                var emptyId = vessel.emptyItem
                var transId = Item.exists(vessel.transitionalItem) ? vessel.transitionalItem : emptyId
                var filledId = vessel.filledItem

                // 1) 机械动力序列装配：唯一首料装配 → 注水 → 植魔催化物装配 → 辅料装配 → 辊压封口
                event.custom({
                    type: 'create:sequenced_assembly',
                    ingredient: { item: emptyId },
                    transitional_item: { id: transId },
                    loops: 1,
                    sequence: [
                        {
                            type: 'create:deploying',
                            ingredients: [
                                { item: transId },
                                { item: brew.firstDeploy },
                            ],
                            results: [{ id: transId }],
                        },
                        {
                            type: 'create:filling',
                            ingredients: [
                                { item: transId },
                                {
                                    type: 'neoforge:single',
                                    amount: vessel.waterAmount,
                                    fluid: 'minecraft:water',
                                },
                            ],
                            results: [{ id: transId }],
                        },
                        {
                            type: 'create:deploying',
                            ingredients: [
                                { item: transId },
                                { item: brew.manaCatalyst },
                            ],
                            results: [{ id: transId }],
                        },
                        {
                            type: 'create:deploying',
                            ingredients: [
                                { item: transId },
                                { item: brew.secondDeploy },
                            ],
                            results: [{ id: transId }],
                        },
                        {
                            type: 'create:pressing',
                            ingredients: [{ item: transId }],
                            results: [{ id: transId }],
                        },
                    ],
                    results: [
                        {
                            id: filledId,
                            components: {
                                'botania:brew': brewId,
                            },
                        },
                    ],
                }).id('cmnh:sequenced_assembly/botania_brew_' + brew.id + '_' + vessel.suffix)

                // 2) 机械动力分液池：清空精酿瓶返还空瓶胚，同时产出带植魔标记的 create:potion 流体
                event.custom({
                    type: 'create:emptying',
                    ingredients: [
                        {
                            type: 'neoforge:components',
                            items: filledId,
                            strict: false,
                            components: {
                                'botania:brew': brewId,
                            },
                        },
                    ],
                    results: [
                        { id: emptyId },
                        {
                            id: 'create:potion',
                            amount: vessel.fluidAmount,
                            components: {
                                'create:potion_fluid_bottle_type': 'regular',
                                'minecraft:potion_contents': {
                                    custom_color: brew.color,
                                    custom_effects: brew.effects,
                                },
                                'minecraft:custom_data': {
                                    cmnh_botania_brew: true,
                                },
                            },
                        },
                    ],
                }).id('cmnh:emptying/botania_brew_' + brew.id + '_' + vessel.suffix)
            })
        })
    }

    // 3) 前期过渡：魔源果实 + 水 → 机械动力搅拌 → 低阶魔源果实药水流体（供炼金魔源通道微量产魔）
    if (hasCreate && hasArs) {
        event.custom({
            type: 'create:mixing',
            ingredients: [
                { item: 'ars_nouveau:sourceberry_bush' },
                { item: 'ars_nouveau:sourceberry_bush' },
                { item: 'ars_nouveau:sourceberry_bush' },
                { item: 'ars_nouveau:sourceberry_bush' },
                {
                    type: 'neoforge:single',
                    amount: 250,
                    fluid: 'minecraft:water',
                },
            ],
            results: [
                {
                    id: 'create:potion',
                    amount: 250,
                    components: {
                        'create:potion_fluid_bottle_type': 'regular',
                        'minecraft:potion_contents': {
                            custom_color: 0xA642E2,
                            custom_effects: [
                                {
                                    id: 'minecraft:glowing',
                                    duration: 100,
                                    amplifier: 0,
                                },
                            ],
                        },
                    },
                },
            ],
        }).id('cmnh:mixing/sourceberry_low_tier_potion')
    }

    // 4) 四脉合流顶阶炼金产魔：血魔法生命源质 + 植魔魔力粉 + 魔艺法师之花 + 原生灵质 → 机械动力加热搅拌 → 2.4× 绯红命血秘药流体
    if (hasCreate && hasArs && hasBotania && Platform.isLoaded('neovitae')) {
        event.custom({
            type: 'create:mixing',
            heat_requirement: 'heated',
            ingredients: [
                { item: 'ars_nouveau:magebloom' },
                { item: 'botania:mana_powder' },
                { item: 'neovitae:raw_spiritus' },
                {
                    type: 'neoforge:single',
                    amount: 250,
                    fluid: 'neovitae:essentia_vitae_source',
                },
            ],
            results: [
                {
                    id: 'create:potion',
                    amount: 250,
                    components: {
                        'create:potion_fluid_bottle_type': 'regular',
                        'minecraft:potion_contents': {
                            custom_color: 0xC91A3B,
                            custom_effects: [
                                { id: 'minecraft:regeneration', duration: 2400, amplifier: 1 },
                                { id: 'minecraft:strength', duration: 2400, amplifier: 1 },
                                { id: 'minecraft:absorption', duration: 2400, amplifier: 2 },
                            ],
                        },
                        'minecraft:custom_data': {
                            cmnh_blood_elixir: true,
                        },
                    },
                },
            ],
        }).id('cmnh:mixing/crimson_vitae_source_elixir')
    }
})
