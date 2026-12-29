// KubeJS 7 / NeoForge 1.21.1
// 前期多路线开荒拓展：星隙门框与星隙裂口自定义传送门、星火引隙针、高热值发酵沼气燃料砖与打工人奶娃手办

StartupEvents.registry('block', function (event) {
    // 星隙门框（支持 Athena 全六面无缝连接纹理的深紫奥术石材 + 镀金雕纹门框；内部光幕由 CurvyMagic 原生无碰撞框星隙光幕承载）
    event.create('cmnh:astral_frame')
        .stoneSoundType()
        .hardness(2.5)
        .resistance(12.0)
        .requiresTool(true)
        .tagBlock('minecraft:mineable/pickaxe')
        .displayName('星隙门框')
})

StartupEvents.registry('item', function (event) {
    // 1. 星火引隙针（点亮闭合星隙门框开启星隙裂口）
    event.create('astral_igniter')
        .displayName('星火引隙针')
        .rarity('uncommon')
        .maxStackSize(1)
        .tooltip('§d右键闭合的星隙门框内侧，撕开一道星隙裂口')
        .tooltip('§7将原料丢入裂口即可原地完成星隙嬗变，3格内箱子自动收集')

    // 2. 发酵沼气燃料砖（热值 6400 tick = 4 倍煤炭 / 2 倍焦炭，供前期青铜与钢锅炉猛烧蒸汽）
    event.create('fermented_poop_briquette')
        .displayName('发酵沼气燃料砖')
        .maxStackSize(64)
        .tooltip('§6高能浓缩生物质固体燃料，单块可烧炼 32 份物品')
        .tooltip('§7塞进青铜锅炉或钢锅炉持续猛产蒸汽')

    // 3. 打工人奶娃手办（Curios 护符饰品：佩戴于饰品栏常驻赋予急迫、迅捷与饱食续航）
    event.create('naiwa_worker_figurine')
        .displayName('打工人奶娃手办')
        .rarity('epic')
        .maxStackSize(1)
        .tooltip('§e托腮沉思的圆润小奶娃打工人吉祥物')
        .tooltip('§6佩戴于饰品护符栏：常驻赋予急迫、迅捷与自动饱食续航')

    // 4. 机械动力序列装配专用过渡半成品（避免与起始原料同 ID 导致置物台机械手重复触发第一步）
    event.create('incomplete_analog_circuit')
        .displayName('模拟电路半成品')
        .maxStackSize(1)

    event.create('incomplete_botania_vial')
        .displayName('植魔精酿小瓶半成品')
        .maxStackSize(1)

    event.create('incomplete_botania_flask')
        .displayName('植魔精酿烧瓶半成品')
        .maxStackSize(1)
})

// 序列装配过渡半成品不占用创造模式物品栏（与机械动力原版 incomplete_* 保持一致）
StartupEvents.modifyCreativeTab('kubejs:tab', function (event) {
    event.remove([
        'kubejs:incomplete_analog_circuit',
        'kubejs:incomplete_botania_vial',
        'kubejs:incomplete_botania_flask'
    ])
})
