// KubeJS 7 / NeoForge 1.21.1
// 双奶龙多方块 7 种自定义建筑方块的中期量产合成配方（8 块原版建筑方块围 1 份中期核心材料）

ServerEvents.recipes(function (event) {
    var RECIPES = [
        { id: 'yellow_peach', out: '32x cmnh:yellow_peach', ring: 'minecraft:yellow_concrete', core: 'create:brass_ingot' },
        { id: 'egg_white', out: '16x cmnh:egg_white', ring: 'minecraft:smooth_sandstone', core: 'botania:livingrock' },
        { id: 'milk_algae', out: '8x cmnh:milk_algae', ring: 'minecraft:lime_concrete', core: 'mysticalagriculture:prudentium_essence' },
        { id: 'longan_pit', out: '8x cmnh:longan_pit', ring: 'minecraft:black_concrete', core: 'ae2:fluix_crystal' },
        { id: 'egg_yolk', out: '8x cmnh:egg_yolk', ring: 'minecraft:yellow_terracotta', core: 'ars_nouveau:source_gem' },
        { id: 'flavor_gradient_gloves', out: '16x cmnh:flavor_gradient_gloves', ring: 'minecraft:gray_terracotta', core: 'pneumaticcraft:ingot_iron_compressed' },
        { id: 'brown_coconut', out: '16x cmnh:brown_coconut', ring: 'minecraft:brown_terracotta', core: 'mekanism:alloy_infused' }
    ]

    for (var i = 0; i < RECIPES.length; i++) {
        var r = RECIPES[i]
        event.shaped(r.out, [
            'RRR',
            'RCR',
            'RRR'
        ], {
            R: r.ring,
            C: r.core
        }).id('cmnh:nailong_blocks/' + r.id)
    }
})
