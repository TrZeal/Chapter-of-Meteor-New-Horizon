// 隐藏 Curvy Magic 内部虚拟流体（仅在弯曲管道内部传输使用，避免污染 JEI 列表）
RecipeViewerEvents.removeEntriesCompletely('fluid', function (event) {
    event.remove('curvy_magic:mana')
    event.remove('curvy_magic:source')
})

// 隐藏旧版自定义罐装物品与已退役古遗物模板（仅保留注册表兼容旧存档）
RecipeViewerEvents.removeEntriesCompletely('item', function (event) {
    if (Item.exists('curvy_magic:jarred_bookwyrm')) event.remove('curvy_magic:jarred_bookwyrm')
    if (Item.exists('curvy_magic:jarred_spirit')) event.remove('curvy_magic:jarred_spirit')
    if (Item.exists('curvy_magic:artifact_inlay_smithing_template')) event.remove('curvy_magic:artifact_inlay_smithing_template')
})

// 为新生魔艺原版收容罐、背倍加模板与神化同款古遗物镶嵌补充说明
RecipeViewerEvents.addInformation('item', function (event) {
    if (Item.exists('ars_nouveau:mob_jar')) {
        event.add('ars_nouveau:mob_jar', [
            '搭配仪式火盆与「收容」仪式石板，可将活体神秘学魔灵（魔精、巨灵、火灵、魔王）或活体书龙收容入罐。',
            '装有神秘学魔灵的收容罐摆放在奥术 ME 控制器 5×5×5 范围内，可直接计入驻留魔灵。',
            '装有书龙的收容罐摆放在圆墩墩奶龙或肌肉奶龙腹腔内，每罐直接计入 1 只驻留书龙。'
        ])
    }
    if (Item.exists('curvy_magic:backpack_plus_smithing_template')) {
        event.add('curvy_magic:backpack_plus_smithing_template', [
            '在锻造台放入本模板、任意阶位精妙背包与 1 个木箱，即可为该背包激活「背倍加扩容」属性（完整保留包内物品与升级）。',
            '各阶扩容容量：皮革 54格/3槽 · 铜 96格/5槽 · 铁 144格/7槽 · 金 216格/9槽 · 钻石 288格/11槽 · 下界合金 432格/14槽。',
            '该属性会随背包向更高阶升级永久自动继承，无需重复消耗模板。'
        ])
    }
    if (Item.exists('apotheosis:sigil_of_withdrawal')) {
        event.add('apotheosis:sigil_of_withdrawal', [
            '锻造台模板槽留空，放入已镶嵌的武器与摘除符石，即可无损取下全部已镶嵌的神化宝石或莱特兰古遗物（保留原等级与词条，不损伤武器）。',
            '若同一把武器同时镶有神化宝石与莱特兰古遗物，首次使用优先取下神化宝石，再次使用即可取下全部莱特兰古遗物。'
        ])
    }
    event.add('minecraft:smithing_table', [
        '神化宝石与武器古遗物均在锻造台无模板直接镶嵌（模板槽留空）：',
        '• 放入武器 + 神化宝石：镶入神化宝石孔位；',
        '• 放入武器 + 已鉴定莱特兰古遗物：可镶入完整 5 个部位（头饰、项链、手镯、腰带、身体各 1 枚，仅词条不触发套装效果），与神化宝石完全叠加；',
        '• 放入武器 + 摘除符石（apotheosis:sigil_of_withdrawal）：无损取下全部宝石或古遗物。'
    ])
})
