// 隐藏 Curvy Magic 内部虚拟流体（仅在弯曲管道内部传输使用，避免污染 JEI 列表）
RecipeViewerEvents.removeEntriesCompletely('fluid', function (event) {
    event.remove('curvy_magic:mana')
    event.remove('curvy_magic:source')
})

// 为罐装书龙与罐装魔灵补充 JEI 说明页
RecipeViewerEvents.addInformation('item', function (event) {
    if (Item.exists('curvy_magic:jarred_bookwyrm')) {
        event.add('curvy_magic:jarred_bookwyrm', [
            '可直接由遏制罐与书龙护符合成，或手持空遏制罐右键活体书龙装瓶获得。',
            '摆放在圆墩墩奶龙或肌肉奶龙腹腔内时，计入核心运行所需的书龙驻留数量。'
        ])
    }
    if (Item.exists('curvy_magic:jarred_spirit')) {
        event.add('curvy_magic:jarred_spirit', [
            '可由遏制罐、已绑定灵体之书与魔灵调谐宝石合成，或手持空遏制罐右键活体魔灵，亦可用装有魔灵的灵魂宝石右键已放置的空遏制罐获得。',
            '摆放在奥术 ME 控制器附近时，等效于驻留魔灵并消除实体的性能开销。'
        ])
    }
})
