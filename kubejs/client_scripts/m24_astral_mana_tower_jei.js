// M2.4 星界魔力聚合塔（W4）与四相星砂 JEI 说明与配方指引

RecipeViewerEvents.addInformation('item', function (event) {
    if (Item.exists('cmnh:astral_mana_tower')) {
        event.add('cmnh:astral_mana_tower', [
            '【星界魔力聚合塔 · 17×33×17】',
            '• 仓口配置：巨型能量输入仓 ×2、物品输入仓、物品输出仓、中型魔源输入仓、中型魔力输入仓。',
            '• 功率工时：6,000,000 FE/t × 600 刻，单批消耗 3,600,000,000 FE、24,000 魔源与 480,000 魔力。',
            '• 加工配方：法师之花 ×8 + 魔力粉 ×8 + 奥术精魂 ×4 + 魔源宝石 ×4 + 精制灵魂石 ×4 → 四相星砂 ×6。',
            '• 启动方式：结构成型后右键主控或在界面点击授权启动，即可持续聚合产出四相星砂。'
        ])
    }

    if (Item.exists('kubejs:four_phase_stardust')) {
        event.add('kubejs:four_phase_stardust', [
            '【四相星砂】',
            '• 获取途径：在 Malum 精魂祭坛以魔源宝石、精制灵魂石、法师之花、魔力粉与奥术精魂单枚灌注，或在星界魔力聚合塔批量产出 6 枚。',
            '• 工业用途：在奥瑞装配器中配合原高级计算引擎 ×1、处理单元 ×1 与坚钢锭 ×1，220 刻扩产为高级计算引擎 ×2。'
        ])
    }
})
