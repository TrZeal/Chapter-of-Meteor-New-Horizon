// 前期星隙裂口与 v0.2.0 主线核心组件的 JEI 说明页

RecipeViewerEvents.addInformation('item', function (event) {
    var PORTAL_HEADER = [
        '【星隙裂口】',
        '搭建：用「星隙门框」围出内宽与内高在 2×2 至 5×5 的闭合矩形框，手持「星火引隙针」右键门框内侧拉开光幕。',
        '收集：将原料以掉落物投入光幕即可原地嬗变；门旁 3 格内摆放箱子或木桶会自动回收产物。'
    ]

    event.add('cmnh:astral_frame', PORTAL_HEADER.concat([
        '',
        '星隙嬗变一览：',
        '• 煤炭 → 焦炭 + 50% 硫粉',
        '• 粘土球 → 卡米尼特砖',
        '• 海带 → 传动带',
        '• 紫水晶碎片 → 魔源宝石 + 35% 活化水晶碎片',
        '• 青金石 → 下级精华 + 50% 额外下级精华',
        '• 粗铜 / 粗锡 → 2× 铜粉 / 2× 锡粉',
        '• 腐肉 → 皮革 + 25% 粘液球',
        '• 下界石英 → 血魔法原生灵质 + 25% 魔源宝石'
    ]))

    event.add('kubejs:astral_igniter', PORTAL_HEADER)

    if (Item.exists('tfmg:coal_coke')) {
        event.add('tfmg:coal_coke', [
            '焦炭获取与通用标签（#c:coal_coke）：',
            '• 与沉浸工程焦炭共享 #c:coal_coke 标签，可直接通用于原始窑炼钢、魔艺灌注炼钢与余烬压印炼钢。',
            '• 获取途径：星火原始窑快烧、星隙裂口投掷煤炭、白雏菊点化煤炭块，以及沉浸工程或 TFMG 焦炉。'
        ])
    }

    if (Item.exists('embers:caminite_brick')) {
        event.add('embers:caminite_brick', [
            '卡米尼特砖获取途径：',
            '• 余烬原生配方烧制，或在星火原始窑、星隙裂口、白雏菊处直接转换。'
        ])
    }

    if (Item.exists('industrialforegoing:dryrubber')) {
        event.add('industrialforegoing:dryrubber', [
            '干橡胶获取途径：',
            '• 由工业先锋流体提取器抽取乳胶并经乳胶加工单元凝结而成，烧炼可得工业先锋塑料。'
        ])
    }

    event.add('ars_nouveau:source_gem', [
        '星隙裂口嬗变：投掷紫水晶碎片 1:1 转为魔源宝石，35% 副产活化水晶碎片。'
    ])
    event.add('mysticalagriculture:inferium_essence', [
        '星隙裂口嬗变：投掷青金石转为下级精华，50% 额外副产 1~2 份下级精华。'
    ])

    var WANJI_INFO = [
        '【万机星穹传送门】',
        '结构：外尺寸固定 9 宽 × 4 高，仅需在四角各摆放 1 块「万机星穹锚点」，四边与内部 32 格保持空气。',
        '投掷兑换一览：',
        '• 银锭 / 金锭 / 绿宝石 / 钻石 → 1:1 大便',
        '• 通用创造单元 → 1:1 博士后证书'
    ]

    event.add('curvy_magic:wanji_portal_anchor', WANJI_INFO)
    event.add('poopsky:shit', WANJI_INFO)
    event.add('simcreative:postdoc_certificate', [
        '【终极授证】',
        '将 1 枚「通用创造单元」投入 9×4 四角无边框「万机星穹传送门」光幕，原地 1:1 获颁「博士后证书」。',
        '手持右键可随时在生存模式与创造模式间切换。'
    ])

    event.add('kubejs:naiwa_worker_figurine', [
        '【打工人奶娃手办】',
        '佩戴于 Curios 护符槽位（或手持右键一键佩戴），常驻提供急迫 I、迅捷 I 与自动饱食续航。'
    ])

    if (Item.exists('kubejs:arcane_printed_matrix')) {
        event.add('kubejs:arcane_printed_matrix', [
            '【魔导印制件】',
            '通过加热搅拌制成。用于合成量子机壳，也可在工作台将一件高级计算引擎扩产为两件。'
        ])
    }

    if (Item.exists('kubejs:quantum_circuit')) {
        event.add('kubejs:quantum_circuit', [
            '【量子电路】',
            '由奥瑞七阶核心 ×1、八倍电容 ×1、AE2 工程处理器 ×2 与超导体 ×1 合成，单次产出 4 枚，是跨模组后期的核心电子元件。'
        ])
    }

    if (Item.exists('kubejs:quantum_casing')) {
        event.add('kubejs:quantum_casing', [
            '【量子机壳】',
            '汇集通用机械感应外壳、奥瑞七阶核心、量子电路、魔导印制件与多脉冒险结晶铸成，是终局结构的核心框架。'
        ])
    }

    if (Item.exists('kubejs:lunar_coordinates')) {
        event.add('kubejs:lunar_coordinates', [
            '【月球坐标】',
            '在「深空监听站」中以任意 AE2 压印模板为不消耗模板，输入纸与铜线解码生成。'
        ])
    }

    if (Item.exists('kubejs:stellar_navigation_wafer')) {
        event.add('kubejs:stellar_navigation_wafer', [
            '【星际导航片】',
            '在「深空监听站」中以「月火星图」为不消耗母版，输入铜板与红石批量复制，用于奥瑞七阶核心汇流。'
        ])
    }

    if (Item.exists('kubejs:calibrated_infinity_circuit')) {
        event.add('kubejs:calibrated_infinity_circuit', [
            '【校准永恒无尽控制电路】',
            '在「深空监听站」中以「比邻星图」为不消耗母版，校准「永恒无尽控制电路」所得，用于合成通用创造单元。'
        ])
    }
})

ItemEvents.modifyTooltips(function (event) {
    event.modify('kubejs:naiwa_worker_figurine', function (tooltip) {
        try {
            tooltip.removeIf(function (line) {
                var s = line ? String(line.getString()) : ''
                return s.indexOf('手持右键捏一捏') !== -1 || s.indexOf('佩戴于饰品护符栏') !== -1
            })
        } catch (err) {
            // ignore
        }
        tooltip.add('§6佩戴于饰品护符栏：常驻赋予急迫、迅捷与自动饱食续航')
    })
})
