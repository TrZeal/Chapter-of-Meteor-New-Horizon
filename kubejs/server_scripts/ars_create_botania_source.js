// 植物魔法原版植物酿造台 × 机械动力分液池 × 新生魔艺炼金产魔联动脚本
// 1. 完整保留植物魔法原版植物酿造台（botania:brew）全部 20 种精酿（支持小瓶、精灵烧瓶、薰香棒与污血坠饰）
// 2. 为全部 20 种精酿小瓶（250 mB）与烧瓶（500 mB）提供机械动力分液池（create:emptying）配方：
//    产出携带真实颜色/效果（minecraft:potion_contents）与植魔标记（minecraft:custom_data.cmnh_botania_brew = true）
//    的 create:potion 流体，供 CurvyMagic 增强后的炼金魔源通道抽取并触发 1.8× 植魔酿造产魔加成
// 3. 补充「魔源果实 + 水 → 机械动力搅拌 → 低阶魔源果实微光药水流体」与「绯红命血秘药」炼金产魔配方

const CMNH_BOTANIA_BREWS = [
    {
        id: 'fleetfeet',
        color: 0x33EBFF,
        effects: [
            { id: 'minecraft:speed', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'vigor',
        color: 0xFFC700,
        effects: [
            { id: 'minecraft:strength', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'revitalization',
        color: 0xCD5CAB,
        effects: [
            { id: 'minecraft:regeneration', duration: 500, amplifier: 1 },
        ],
    },
    {
        id: 'restoration',
        color: 0xCD5CAB,
        effects: [
            { id: 'minecraft:regeneration', duration: 2400, amplifier: 0 },
        ],
    },
    {
        id: 'magmaskin',
        color: 0xFF9900,
        effects: [
            { id: 'minecraft:fire_resistance', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'fortitude',
        color: 0x9146F0,
        effects: [
            { id: 'minecraft:resistance', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'shielding',
        color: 0xE7CC5E,
        effects: [
            { id: 'minecraft:absorption', duration: 1800, amplifier: 3 },
        ],
    },
    {
        id: 'owlsight',
        color: 0xC2FF66,
        effects: [
            { id: 'minecraft:night_vision', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'gills',
        color: 0x98DAC0,
        effects: [
            { id: 'minecraft:water_breathing', duration: 9600, amplifier: 0 },
        ],
    },
    {
        id: 'adrenaline',
        color: 0xD9C043,
        effects: [
            { id: 'minecraft:haste', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'mending',
        color: 0xF82423,
        effects: [
            { id: 'minecraft:instant_health', duration: 1, amplifier: 1 },
        ],
    },
    {
        id: 'crimson_shade',
        color: 0xC30000,
        effects: [
            { id: 'botania:bloodthirst', duration: 7200, amplifier: 0 },
        ],
    },
    {
        id: 'vanitys_emptiness',
        color: 0xFCE8FA,
        effects: [
            { id: 'botania:emptiness', duration: 7200, amplifier: 0 },
        ],
    },
    {
        id: 'overload',
        color: 0x47453D,
        effects: [
            { id: 'minecraft:strength', duration: 1800, amplifier: 3 },
            { id: 'minecraft:speed', duration: 1800, amplifier: 2 },
            { id: 'minecraft:weakness', duration: 3600, amplifier: 1 },
            { id: 'minecraft:hunger', duration: 200, amplifier: 2 },
        ],
    },
    {
        id: 'upsurging',
        color: 0x786297,
        effects: [
            { id: 'minecraft:jump_boost', duration: 1800, amplifier: 1 },
        ],
    },
    {
        id: 'cloaking',
        color: 0x7F8392,
        effects: [
            { id: 'minecraft:invisibility', duration: 1800, amplifier: 0 },
        ],
    },
    {
        id: 'absolution',
        color: 0xFFFFFF,
        effects: [
            { id: 'botania:absolution', duration: 1, amplifier: 0 },
        ],
    },
    {
        id: 'feather_feet',
        color: 0x26A5FF,
        effects: [
            { id: 'botania:feather_feet', duration: 1800, amplifier: 0 },
        ],
    },
    {
        id: 'crossed_souls',
        color: 0x47453D,
        effects: [
            { id: 'botania:soul_cross', duration: 1800, amplifier: 0 },
        ],
    },
    {
        id: 'marine_allure',
        color: 0x00547F,
        effects: [
            { id: 'botania:allure', duration: 4800, amplifier: 0 },
        ],
    },
]

const CMNH_BREW_VESSELS = [
    {
        suffix: 'vial',
        emptyItem: 'botania:managlass_vial',
        filledItem: 'botania:brew_vial',
        fluidAmount: 250,
    },
    {
        suffix: 'flask',
        emptyItem: 'botania:alfglass_flask',
        filledItem: 'botania:brew_flask',
        fluidAmount: 500,
    },
]

ServerEvents.recipes(function (event) {
    var hasCreate = Platform.isLoaded('create')
    var hasBotania = Platform.isLoaded('botania')
    var hasArs = Platform.isLoaded('ars_nouveau')

    if (hasBotania && hasCreate) {
        // 保留植物魔法原版植物酿造台全部 20 种精酿，仅额外提供机械动力分液池倒空联动
        CMNH_BOTANIA_BREWS.forEach(function (brew) {
            var brewId = 'botania:' + brew.id

            CMNH_BREW_VESSELS.forEach(function (vessel) {
                // 机械动力分液池：清空精酿瓶返还空瓶胚，同时产出带植魔标记的 create:potion 流体
                event.custom({
                    type: 'create:emptying',
                    ingredients: [
                        {
                            type: 'neoforge:components',
                            items: vessel.filledItem,
                            strict: false,
                            components: {
                                'botania:brew': brewId,
                            },
                        },
                    ],
                    results: [
                        { id: vessel.emptyItem },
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
