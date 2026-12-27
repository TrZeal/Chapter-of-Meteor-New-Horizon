// KubeJS 7 / NeoForge 1.21.1
// 双奶龙多方块专用 7 种自定义建筑方块（模型、方块状态与语言文件由 kubejs/assets/cmnh/ 显式提供）

StartupEvents.registry('block', function (event) {
    var NAILONG_BLOCKS = [
        { id: 'cmnh:yellow_peach', zh: '黄桃' },
        { id: 'cmnh:egg_white', zh: '蛋白' },
        { id: 'cmnh:milk_algae', zh: '奶藻' },
        { id: 'cmnh:longan_pit', zh: '龙眼核' },
        { id: 'cmnh:egg_yolk', zh: '蛋黄' },
        { id: 'cmnh:flavor_gradient_gloves', zh: '风味渐变手套' },
        { id: 'cmnh:brown_coconut', zh: '棕椰' }
    ]

    for (var i = 0; i < NAILONG_BLOCKS.length; i++) {
        var b = NAILONG_BLOCKS[i]
        event.create(b.id)
            .stoneSoundType()
            .hardness(1.8)
            .resistance(6.0)
            .requiresTool(true)
            .tagBlock('minecraft:mineable/pickaxe')
            .displayName(b.zh)
    }
})
