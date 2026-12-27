// 无尽贪婪「权能注入 + 炽岩 → 终末工作台 → 无尽」三阶套娃装备链
// 1. 炽岩工具/武器（炼狱工作台 tier 2）将瞬掘/军械权能卡直接融进原轮廓核心位
// 2. 终末工作台（tier 3）水晶工具/武器/护甲与中子工具/武器套对应炽岩基底，保持完整原轮廓
// 3. 终焉工作台（tier 4）无尽工具/武器/护甲套对应终末工作台装备，保持完整原轮廓

ServerEvents.recipes(function (event) {
    if (!Platform.isLoaded('avaritia')) return

    function shapedTable(tier, resultId, pattern, keyMap, recipeId) {
        if (!Item.exists(resultId)) return
        event.remove({ output: resultId })
        var keyObj = {}
        var keys = Object.keys(keyMap)
        for (var i = 0; i < keys.length; i++) {
            var k = keys[i]
            keyObj[k] = { item: keyMap[k] }
        }
        event.custom({
            type: 'avaritia:shaped_table',
            tier: tier,
            pattern: pattern,
            key: keyObj,
            result: {
                count: 1,
                id: resultId
            }
        }).id(recipeId)
    }

    // ─────────────────────────────────────────────────────────────
    // 一、炽岩工具（4 件，tier 2，权能卡·瞬掘融进工具柄头结合核心）
    // ─────────────────────────────────────────────────────────────
    var blazeToolKey = {
        A: 'minecraft:bone_block',
        B: 'avaritia:diamond_lattice',
        C: 'avaritia:blaze_cube',
        D: 'minecraft:blaze_powder',
        E: 'minecraft:soul_soil',
        M: 'simcreative:module_instant_mine'
    }

    shapedTable(2, 'avaritia:blaze_pickaxe', [
        'DCCCA',
        ' DDAC',
        '  MDC',
        ' E DC',
        'B   D'
    ], blazeToolKey, 'cmnh:avaritia_chain/blaze_pickaxe')

    shapedTable(2, 'avaritia:blaze_shovel', [
        '   DC',
        '  DCD',
        '  MD ',
        ' E   ',
        'B    '
    ], {
        B: 'avaritia:diamond_lattice',
        C: 'avaritia:blaze_cube',
        D: 'minecraft:blaze_powder',
        E: 'minecraft:soul_soil',
        M: 'simcreative:module_instant_mine'
    }, 'cmnh:avaritia_chain/blaze_shovel')

    shapedTable(2, 'avaritia:blaze_axe', [
        '  DDA',
        ' DCA ',
        ' DMCD',
        ' E DD',
        'B    '
    ], blazeToolKey, 'cmnh:avaritia_chain/blaze_axe')

    shapedTable(2, 'avaritia:blaze_hoe', [
        'DDCCA',
        ' DDAC',
        '  M D',
        ' E   ',
        'B    '
    ], blazeToolKey, 'cmnh:avaritia_chain/blaze_hoe')

    // ─────────────────────────────────────────────────────────────
    // 二、炽岩武器（2 件，tier 2，权能卡·军械融进武器核心位）
    // ─────────────────────────────────────────────────────────────
    shapedTable(2, 'avaritia:blaze_sword', [
        '   DC',
        'A DCD',
        'ADMD ',
        ' ED  ',
        'B AA '
    ], {
        A: 'minecraft:bone_block',
        B: 'avaritia:diamond_lattice',
        C: 'avaritia:blaze_cube',
        D: 'minecraft:blaze_powder',
        E: 'minecraft:soul_soil',
        M: 'simcreative:module_armament'
    }, 'cmnh:avaritia_chain/blaze_sword')

    shapedTable(2, 'avaritia:blaze_bow', [
        ' ABBA',
        'ACDDC',
        'BM E ',
        'BDE  ',
        'AC   '
    ], {
        A: 'minecraft:bone_block',
        B: 'avaritia:blaze_cube',
        C: 'avaritia:diamond_lattice',
        D: 'minecraft:blaze_powder',
        E: 'minecraft:soul_soil',
        M: 'simcreative:module_armament'
    }, 'cmnh:avaritia_chain/blaze_bow')

    // ─────────────────────────────────────────────────────────────
    // 三、终末工作台装备（tier 3，前置炽岩装备直接替换进原轮廓核心）
    // ─────────────────────────────────────────────────────────────
    shapedTable(3, 'avaritia:crystal_pickaxe', [
        'CAAAA D',
        ' CCCC  ',
        '    ZCA',
        '   B CA',
        '  B  CA',
        ' B   CA',
        'A     C'
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron_ingot',
        C: 'avaritia:crystal_matrix_ingot',
        D: 'avaritia:neutron',
        Z: 'avaritia:blaze_pickaxe'
    }, 'cmnh:avaritia_chain/crystal_pickaxe')

    shapedTable(3, 'avaritia:crystal_shovel', [
        '    CCC',
        '   CCCC',
        '    ZCC',
        '   B C ',
        '  B    ',
        ' B     ',
        'A      '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron_ingot',
        C: 'avaritia:crystal_matrix_ingot',
        Z: 'avaritia:blaze_shovel'
    }, 'cmnh:avaritia_chain/crystal_shovel')

    shapedTable(3, 'avaritia:crystal_axe', [
        '  CCC  ',
        ' CAA D ',
        ' CAZ   ',
        ' C  AC ',
        '  B CC ',
        ' B     ',
        'A      '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron_ingot',
        C: 'avaritia:crystal_matrix_ingot',
        D: 'avaritia:neutron',
        Z: 'avaritia:blaze_axe'
    }, 'cmnh:avaritia_chain/crystal_axe')

    shapedTable(3, 'avaritia:crystal_hoe', [
        'CAAAAA ',
        ' CCCZ A',
        '     AA',
        '   B CA',
        '  B   C',
        ' B     ',
        'A      '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron_ingot',
        C: 'avaritia:crystal_matrix_ingot',
        Z: 'avaritia:blaze_hoe'
    }, 'cmnh:avaritia_chain/crystal_hoe')

    shapedTable(3, 'avaritia:crystal_sword', [
        '     CA',
        '    CAC',
        ' C CAC ',
        ' CCZC  ',
        'CAAC   ',
        ' BACC  ',
        'A C    '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron',
        C: 'avaritia:crystal_matrix_ingot',
        Z: 'avaritia:blaze_sword'
    }, 'cmnh:avaritia_chain/crystal_sword')

    shapedTable(3, 'avaritia:crystal_bow', [
        '  CDAAC',
        '   CCCD',
        'C Z  B ',
        'DC  B  ',
        'AC B   ',
        'ACB    ',
        'CD     '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron_ingot',
        C: 'avaritia:crystal_matrix_ingot',
        D: 'avaritia:diamond_lattice',
        Z: 'avaritia:blaze_bow'
    }, 'cmnh:avaritia_chain/crystal_bow')

    if (Platform.isLoaded('avaritia_expand')) {
        shapedTable(3, 'avaritia_expand:crystal_helmet', [
            ' BBBBB ',
            'B BAB B',
            'BCBBBCB',
            'CDDZDDC',
            'CBCCCBC',
            ' BDCDB ',
            '       '
        ], {
            A: 'minecraft:nether_star',
            B: 'avaritia:crystal_matrix_ingot',
            C: 'avaritia:crystal_matrix',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia_expand:blaze_helmet'
        }, 'cmnh:avaritia_chain/crystal_helmet')

        shapedTable(3, 'avaritia_expand:crystal_chestplate', [
            '       ',
            'BABCBAB',
            'BCCCCCB',
            'BCCACCB',
            ' BCZCB ',
            ' BCCCB ',
            ' C   C '
        ], {
            A: 'minecraft:nether_star',
            B: 'avaritia:crystal_matrix_ingot',
            C: 'avaritia:crystal_matrix',
            Z: 'avaritia_expand:blaze_chestplate'
        }, 'cmnh:avaritia_chain/crystal_chestplate')

        shapedTable(3, 'avaritia_expand:crystal_leggings', [
            ' CCCCC ',
            ' CBBBC ',
            ' CBZBC ',
            ' CB BC ',
            ' CC CC ',
            ' DB BD '
        ], {
            B: 'avaritia:crystal_matrix_ingot',
            C: 'avaritia:crystal_matrix',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia_expand:blaze_leggings'
        }, 'cmnh:avaritia_chain/crystal_leggings')

        shapedTable(3, 'avaritia_expand:crystal_boots', [
            '       ',
            ' CC CC ',
            ' DC CD ',
            ' DC CD ',
            'BBCZCBB',
            'BAC CAB',
            '       '
        ], {
            A: 'minecraft:nether_star',
            B: 'avaritia:crystal_matrix_ingot',
            C: 'avaritia:crystal_matrix',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia_expand:blaze_boots'
        }, 'cmnh:avaritia_chain/crystal_boots')

        shapedTable(3, 'avaritia_expand:neutron_pickaxe', [
            ' DDDD  ',
            '   DDA ',
            '    ZDD',
            '   D DD',
            '  D   D',
            ' D    D',
            'D      '
        ], {
            A: 'avaritia:neutron',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia:blaze_pickaxe'
        }, 'cmnh:avaritia_chain/neutron_pickaxe')

        shapedTable(3, 'avaritia_expand:neutron_shovel', [
            '    DDD',
            '   DDAD',
            '    ZDD',
            '   D D ',
            '  D    ',
            ' D     ',
            'D      '
        ], {
            A: 'avaritia:neutron',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia:blaze_shovel'
        }, 'cmnh:avaritia_chain/neutron_shovel')

        shapedTable(3, 'avaritia_expand:neutron_axe', [
            '  DDD  ',
            ' DAD   ',
            ' DDZDD ',
            ' D D D ',
            '  D    ',
            ' D     ',
            'D      '
        ], {
            A: 'avaritia:neutron',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia:blaze_axe'
        }, 'cmnh:avaritia_chain/neutron_axe')

        shapedTable(3, 'avaritia_expand:neutron_hoe', [
            ' DDDD A',
            '    DD ',
            '    ZD ',
            '   D  D',
            '  D    ',
            ' D     ',
            'D      '
        ], {
            A: 'avaritia:neutron',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia:blaze_hoe'
        }, 'cmnh:avaritia_chain/neutron_hoe')

        shapedTable(3, 'avaritia_expand:neutron_sword', [
            '     DD',
            '    DDD',
            ' D DZD ',
            ' DDAD  ',
            '  DD   ',
            ' D DD  ',
            'D      '
        ], {
            A: 'avaritia:neutron',
            D: 'avaritia:neutron_ingot',
            Z: 'avaritia:blaze_sword'
        }, 'cmnh:avaritia_chain/neutron_sword')
    }

    // ─────────────────────────────────────────────────────────────
    // 四、终焉工作台无尽装备（tier 4，前置终末装备直接替换进原轮廓核心）
    // ─────────────────────────────────────────────────────────────
    shapedTable(4, 'avaritia:infinity_pickaxe', [
        ' IIIIII B',
        '    IIAA ',
        '     AXAI',
        '     ZAII',
        '    N  II',
        '   N    I',
        '  N     I',
        ' N      I',
        'A        '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_pickaxe'
    }, 'cmnh:avaritia_chain/infinity_pickaxe')

    shapedTable(4, 'avaritia:infinity_shovel', [
        '      III',
        '     IIII',
        '    CIIII',
        '    ACII ',
        '   AXAC  ',
        '   NZ    ',
        '  N      ',
        ' N       ',
        'A        '
    ], {
        A: 'avaritia:crystal_matrix',
        C: 'avaritia:crystal_matrix_ingot',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_shovel'
    }, 'cmnh:avaritia_chain/infinity_shovel')

    shapedTable(4, 'avaritia:infinity_axe', [
        '    II   ',
        '   II  B ',
        '  IIIAA  ',
        '  IIAXA  ',
        '  I ZAII ',
        '   N  II ',
        '  N      ',
        ' N       ',
        'A        '
    ], {
        A: 'avaritia:crystal_matrix',
        B: 'avaritia:neutron',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_axe'
    }, 'cmnh:avaritia_chain/infinity_axe')

    shapedTable(4, 'avaritia:infinity_hoe', [
        ' IIIIIIAA',
        '  IIIIAXA',
        '      ZAI',
        '     N II',
        '    N    ',
        '   N     ',
        '  N      ',
        ' N       ',
        'A        '
    ], {
        A: 'avaritia:crystal_matrix',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_hoe'
    }, 'cmnh:avaritia_chain/infinity_hoe')

    shapedTable(4, 'avaritia:infinity_sword', [
        '       II',
        '      III',
        '     III ',
        '  C III  ',
        'CCAIII   ',
        ' CAXI    ',
        '  ZAAC   ',
        ' N CC    ',
        'A   C    '
    ], {
        A: 'avaritia:crystal_matrix',
        C: 'avaritia:crystal_matrix_ingot',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_sword'
    }, 'cmnh:avaritia_chain/infinity_sword')

    shapedTable(4, 'avaritia:infinity_bow', [
        '      III',
        '  AAIINNP',
        ' AXA   C ',
        ' AZ   C  ',
        ' I   C   ',
        ' I  C    ',
        'IN C     ',
        'INC      ',
        'IP       '
    ], {
        A: 'avaritia:crystal_matrix',
        C: 'avaritia:crystal_matrix_ingot',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        P: 'avaritia:neutron_pile',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_bow'
    }, 'cmnh:avaritia_chain/infinity_bow')

    shapedTable(4, 'avaritia:infinity_crossbow', [
        '   IIIIIP',
        ' AC N  C ',
        ' CXN  C  ',
        'I ZIPC   ',
        'IN PCN   ',
        'I  CNIN  ',
        'I C  NNA ',
        'IC    AAN',
        'P      NN'
    ], {
        A: 'avaritia:crystal_matrix',
        C: 'avaritia:crystal_matrix_ingot',
        I: 'avaritia:infinity_ingot',
        N: 'avaritia:neutron_ingot',
        P: 'avaritia:neutron_pile',
        X: 'avaritia:infinity_catalyst',
        Z: 'avaritia:crystal_bow'
    }, 'cmnh:avaritia_chain/infinity_crossbow')

    shapedTable(4, 'avaritia:infinity_mace', [
        '     CC C',
        '    CIIC ',
        '    CIMIC',
        '     CIIC',
        '    N CC ',
        '   D     ',
        '  N      ',
        ' N       ',
        'C        '
    ], {
        C: 'avaritia:crystal_matrix_ingot',
        D: 'minecraft:breeze_rod',
        I: 'avaritia:infinity_nugget',
        M: Item.exists('avaritia_expand:neutron_mace') ? 'avaritia_expand:neutron_mace' : 'minecraft:heavy_core',
        N: 'avaritia:neutron_ingot'
    }, 'cmnh:avaritia_chain/infinity_mace')

    if (Platform.isLoaded('avaritia_expand')) {
        shapedTable(4, 'avaritia:infinity_helmet', [
            '  NNNNN  ',
            ' NIIIIIN ',
            ' N XIX N ',
            ' NIIIIIN ',
            ' NIIZIIN ',
            ' NI I IN ',
            '         ',
            '         ',
            '         '
        ], {
            I: 'avaritia:infinity_ingot',
            N: 'avaritia:neutron_ingot',
            X: 'avaritia:infinity_catalyst',
            Z: 'avaritia_expand:crystal_helmet'
        }, 'cmnh:avaritia_chain/infinity_helmet')

        shapedTable(4, 'avaritia:infinity_chestplate', [
            ' NN   NN ',
            'NNN   NNN',
            'NNN   NNN',
            ' NIIIIIN ',
            ' NIIXIIN ',
            ' NIIZIIN ',
            ' NIIIIIN ',
            ' NIIIIIN ',
            '  NNNNN  '
        ], {
            I: 'avaritia:infinity_ingot',
            N: 'avaritia:neutron_ingot',
            X: 'avaritia:crystal_matrix',
            Z: 'avaritia_expand:crystal_chestplate'
        }, 'cmnh:avaritia_chain/infinity_chestplate')

        shapedTable(4, 'avaritia:infinity_pants', [
            'NNNNNNNNN',
            'NIIIXIIIN',
            'NINNZNNIN',
            'NIN   NIN',
            'NCN   NCN',
            'NIN   NIN',
            'NIN   NIN',
            'NIN   NIN',
            'NNN   NNN'
        ], {
            C: 'avaritia:crystal_matrix_ingot',
            I: 'avaritia:infinity_ingot',
            N: 'avaritia:neutron_ingot',
            X: 'avaritia:infinity_catalyst',
            Z: 'avaritia_expand:crystal_leggings'
        }, 'cmnh:avaritia_chain/infinity_pants')

        shapedTable(4, 'avaritia:infinity_boots', [
            ' NNN NNN ',
            ' NIN NIN ',
            ' NIN NIN ',
            'NNIN NINN',
            'NIINZNIIN',
            'NNNN NNNN'
        ], {
            I: 'avaritia:infinity_ingot',
            N: 'avaritia:neutron_ingot',
            Z: 'avaritia_expand:crystal_boots'
        }, 'cmnh:avaritia_chain/infinity_boots')
    }
})
