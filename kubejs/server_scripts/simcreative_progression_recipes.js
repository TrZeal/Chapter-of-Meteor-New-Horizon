ServerEvents.recipes(event => {
    const DISC = 'kubejs:alien_music_disc'
    const PCB = 'pneumaticcraft:printed_circuit_board'
    const QUARTZ_GLASS = 'ae2:quartz_glass'

    // ─────────────────────────────────────────────────────────────
    // 外星唱片：击败灾变全部 8 个 Boss 后取得第 9 张唱片，再合成。
    // 后续 AE 门槛会反复保留这张唱片作为“通关钥匙”，不会被消耗。
    // ─────────────────────────────────────────────────────────────
    event.shaped('kubejs:alien_music_disc', [
        'ABC',
        'DEF',
        'GHI'
    ], {
        A: 'cataclysm:music_disc_ancient_remnant',
        B: 'cataclysm:music_disc_ender_guardian',
        C: 'cataclysm:music_disc_ignis',
        D: 'cataclysm:music_disc_maledictus',
        E: 'cataclysm:music_disc_netherite_monstrosity',
        F: 'cataclysm:music_disc_scylla',
        G: 'cataclysm:music_disc_the_cataclysmfarer',
        H: 'cataclysm:music_disc_the_harbinger',
        I: 'cataclysm:music_disc_the_leviathan'
    })

    // ─────────────────────────────────────────────────────────────
    // 开局顺序：现代化工业 Get Started → 气动工艺。
    // 压缩铁块仍可用气动工艺原版的 TNT 爆炸法先拿到；但压力管
    // （几乎所有气动设备、压力室、装配机的起点）需要钢机壳，
    // 因此必须先在现代化工业里炼出钢并制作钢机壳，气动工艺才能展开。
    // ─────────────────────────────────────────────────────────────
    event.remove({ output: 'pneumaticcraft:pressure_tube' })
    event.shaped('8x pneumaticcraft:pressure_tube', [
        'IGI',
        ' M '
    ], {
        I: '#c:ingots/compressed_iron',
        G: '#c:glass_blocks',
        M: 'modern_industrialization:steel_machine_casing'
    })

    // ─────────────────────────────────────────────────────────────
    // 灾变唱片 → 气动工艺 → 应用能源。
    // 三台 AE 起步机器都要求外星唱片（合成后保留）和 PNC 印刷电路板。
    // 原版 AE 配方全部移除，避免从旧配方绕过。
    // ─────────────────────────────────────────────────────────────
    event.remove({ output: 'ae2:charger' })
    event.remove({ output: 'ae2:inscriber' })
    event.remove({ output: 'ae2:energy_acceptor' })

    // 关闭应用气动、现代工业化与奥瑞科技的 AE2 越级捷径配方：
    // 1) 神秘方块只能由外星唱片右键无瑕母岩获得；
    // 2) 印刷电路与三大处理器必须经过真实压印模板与压印器；
    // 3) 充能赛特斯石英必须经过 AE2 充能器；
    // 4) 禁止亚马龙平板直接用绿宝石购买 AE2 物资。
    ;[
        'appliedpneumatics:assembly/not_so_mysterious_cube_to_mysterious_cube',
        'appliedpneumatics:assembly/certus_quartz_crystal_to_calculation_processor_print',
        'appliedpneumatics:assembly/diamond_to_engineering_processor_print',
        'appliedpneumatics:assembly/gold_ingot_to_logic_processor_print',
        'appliedpneumatics:assembly/silicon_to_silicon_print',
        'appliedpneumatics:amadron/emerald_to_air_cell_shell',
        'appliedpneumatics:amadron/emerald_to_blank_pattern',
        'appliedpneumatics:amadron/emerald_to_certus_quartz_crystal',
        'appliedpneumatics:amadron/emerald_to_fluid_cell_housing',
        'appliedpneumatics:amadron/emerald_to_fluix_crystal',
        'appliedpneumatics:amadron/emerald_to_item_cell_housing',
        'appliedpneumatics:amadron/emerald_to_sky_stone_block',
        'modern_industrialization:compat/ae2/calculation_processor',
        'modern_industrialization:compat/ae2/engineering_processor',
        'modern_industrialization:compat/ae2/logic_processor',
        'modern_industrialization:compat/ae2/electrolyzer/ae2_certus_quartz_crystal_to_ae2_charged_certus_quartz_crystal',
        'oritech:laser/compat/ae2/chargedquartz'
    ].forEach(rid => event.remove({ id: rid }))

    event.shaped('ae2:charger', [
        'ABA',
        'ADP',
        'ABA'
    ], {
        A: '#c:ingots/iron',
        B: '#c:ingots/copper',
        D: DISC,
        P: PCB
    }).keepIngredient(DISC)

    event.shaped('ae2:inscriber', [
        'ABA',
        'CDP',
        'ABA'
    ], {
        A: '#c:ingots/iron',
        B: 'minecraft:piston',
        C: '#c:ingots/copper',
        D: DISC,
        P: PCB
    }).keepIngredient(DISC)

    event.shaped('ae2:energy_acceptor', [
        'ABA',
        'CDP',
        'ABA'
    ], {
        A: '#c:ingots/iron',
        B: QUARTZ_GLASS,
        C: '#c:ingots/copper',
        D: DISC,
        P: PCB
    }).keepIngredient(DISC)

    // ─────────────────────────────────────────────────────────────
    // 奥术 ME 网络（Arcane Grid）：
    // 原版 ME 控制器与普通 AE2 线缆已被 Arcane Grid 禁用，
    // 改用需要「魔源 + 魔力 + >4.5 bar 气压 + 生命源质 + 附近魔灵」五维驱动的奥术 ME 控制器与奥术线缆。
    // ─────────────────────────────────────────────────────────────
    if (Platform.isLoaded('arcanegrid') && Platform.isLoaded('botania')) {
        event.remove({ output: 'arcanegrid:controller' })
        event.shaped('arcanegrid:controller', [
            'SPO',
            'MEV',
            'FGF'
        ], {
            S: 'ars_nouveau:source_gem',
            P: PCB,
            O: Platform.isLoaded('occultism') ? 'occultism:spirit_attuned_gem' : 'ars_nouveau:source_gem',
            M: 'botania:manasteel_ingot',
            E: 'ae2:engineering_processor',
            V: Platform.isLoaded('neovitae') ? 'neovitae:tabula_rasa' : 'botania:manasteel_ingot',
            F: 'ae2:fluix_crystal',
            G: QUARTZ_GLASS
        }).id('cmnh:arcanegrid_controller_fivefold')

        event.shaped('4x arcanegrid:arcane_smart_cable', [
            'CSC',
            'MFM',
            'CRC'
        ], {
            C: 'ae2:fluix_glass_cable',
            S: 'ars_nouveau:source_gem',
            M: 'botania:manasteel_ingot',
            F: 'minecraft:glowstone_dust',
            R: 'minecraft:redstone'
        })

        event.shapeless('4x arcanegrid:arcane_smart_cable', [
            'ae2:fluix_smart_cable',
            'ae2:fluix_smart_cable',
            'ae2:fluix_smart_cable',
            'ae2:fluix_smart_cable',
            'ars_nouveau:source_gem',
            'botania:manasteel_ingot'
        ])

        event.shapeless('arcanegrid:arcane_dense_smart_cable', [
            'arcanegrid:arcane_smart_cable',
            'arcanegrid:arcane_smart_cable',
            'arcanegrid:arcane_smart_cable',
            'arcanegrid:arcane_smart_cable',
            'ars_nouveau:source_gem',
            'botania:manasteel_ingot'
        ])

        ;[
            'white', 'orange', 'magenta', 'light_blue',
            'yellow', 'lime', 'pink', 'gray',
            'light_gray', 'cyan', 'purple', 'blue',
            'brown', 'green', 'red', 'black'
        ].forEach(color => {
            event.shaped(`8x arcanegrid:arcane_smart_cable_${color}`, [
                'CCC',
                'CDC',
                'CCC'
            ], {
                C: 'arcanegrid:arcane_smart_cable',
                D: `minecraft:${color}_dye`
            })
            event.shapeless('arcanegrid:arcane_smart_cable', [
                `arcanegrid:arcane_smart_cable_${color}`
            ])

            event.shaped(`8x arcanegrid:arcane_dense_smart_cable_${color}`, [
                'CCC',
                'CDC',
                'CCC'
            ], {
                C: 'arcanegrid:arcane_dense_smart_cable',
                D: `minecraft:${color}_dye`
            })
            event.shapeless('arcanegrid:arcane_dense_smart_cable', [
                `arcanegrid:arcane_dense_smart_cable_${color}`
            ])
        })
    }

    // ─────────────────────────────────────────────────────────────
    // 强化箱子 & 精妙背包 × 现代工业化联动：
    // 1) 气动工艺强化箱子：压缩铁锭 → MI 铁板，石砖墙 → 黑曜石，黑曜石 → MI 钢锭，金粒 → 铁锭
    // 2) 基础精妙背包：木箱 → 强化箱子，线 → MI 橡胶片（保留 basic_backpack 序列化器）
    // 3) 下界合金背包：锻造台升级材料由下界合金锭改为下界合金块（保留升级序列化器，不丢失背包内容）
    // ─────────────────────────────────────────────────────────────
    if (Platform.isLoaded('pneumaticcraft')) {
        event.remove({ id: 'pneumaticcraft:reinforced_chest' })
        event.shaped('pneumaticcraft:reinforced_chest', [
            'IGI',
            'WCW',
            'IOI'
        ], {
            I: 'modern_industrialization:iron_plate',
            G: '#c:ingots/iron',
            W: '#c:obsidians',
            C: '#c:chests/wooden',
            O: 'modern_industrialization:steel_ingot'
        })
    }

    if (Platform.isLoaded('sophisticatedbackpacks')) {
        event.remove({ id: 'sophisticatedbackpacks:backpack' })
        event.custom({
            type: 'sophisticatedbackpacks:basic_backpack',
            category: 'misc',
            pattern: [
                'SLS',
                'SCS',
                'LLL'
            ],
            key: {
                S: { item: 'modern_industrialization:rubber_sheet' },
                L: { tag: 'c:leathers' },
                C: { item: 'pneumaticcraft:reinforced_chest' }
            },
            result: { count: 1, id: 'sophisticatedbackpacks:backpack' }
        })

        event.remove({ id: 'sophisticatedbackpacks:netherite_backpack' })
        event.custom({
            type: 'sophisticatedbackpacks:smithing_backpack_upgrade',
            template: { item: 'minecraft:netherite_upgrade_smithing_template' },
            base: { item: 'sophisticatedbackpacks:diamond_backpack' },
            addition: { item: 'minecraft:netherite_block' },
            result: { count: 1, id: 'sophisticatedbackpacks:netherite_backpack' }
        })

        // 背倍加升级锻造模板（按原版锻造模板轮廓，钻石改为金锭；支持初制与 1→2 原版复制）
        if (Item.exists('curvy_magic:backpack_plus_smithing_template')) {
            event.shaped('curvy_magic:backpack_plus_smithing_template', [
                'GCG',
                'GLG',
                'GGG'
            ], {
                G: '#c:ingots/gold',
                C: '#c:chests/wooden',
                L: '#c:leathers'
            }).id('cmnh:backpack_plus_smithing_template_initial')

            event.shaped('2x curvy_magic:backpack_plus_smithing_template', [
                'GTG',
                'GCG',
                'GGG'
            ], {
                G: '#c:ingots/gold',
                T: 'curvy_magic:backpack_plus_smithing_template',
                C: '#c:chests/wooden'
            }).id('cmnh:backpack_plus_smithing_template_copy')

            // 六阶精妙背包全阶锻造扩容（模板 + 任意阶背包 + 木箱 → 激活永久继承的背倍加属性）
            ;[
                ['leather', 'sophisticatedbackpacks:backpack'],
                ['copper', 'sophisticatedbackpacks:copper_backpack'],
                ['iron', 'sophisticatedbackpacks:iron_backpack'],
                ['gold', 'sophisticatedbackpacks:gold_backpack'],
                ['diamond', 'sophisticatedbackpacks:diamond_backpack'],
                ['netherite', 'sophisticatedbackpacks:netherite_backpack']
            ].forEach(pair => {
                if (Item.exists(pair[1])) {
                    event.custom({
                        type: 'curvy_magic:backpack_plus_smithing',
                        template: { item: 'curvy_magic:backpack_plus_smithing_template' },
                        base: { item: pair[1] },
                        addition: { tag: 'c:chests/wooden' },
                        result: { id: pair[1], count: 1 }
                    }).id(`cmnh:backpack_plus_smithing_${pair[0]}`)
                }
            })
        }
    }

    // 武器莱特兰古遗物镶嵌（完全采用神化宝石同款无模板锻造台方式：模板槽留空，直接镶入一整套 5 部位古遗物，仅词条不触发套装效果；用神化摘除符石无损取下）
    if (Platform.isLoaded('l2artifacts')) {
        var INLAY_PREVIEW_WEAPONS = [
            { item: 'minecraft:diamond_sword' },
            { item: 'minecraft:netherite_sword' },
            { item: 'minecraft:diamond_axe' },
            { item: 'minecraft:netherite_axe' },
            { item: 'minecraft:bow' },
            { item: 'minecraft:crossbow' },
            { item: 'minecraft:trident' },
            { item: 'minecraft:mace' }
        ]

        event.custom({
            type: 'curvy_magic:artifact_inlay_smithing',
            base: INLAY_PREVIEW_WEAPONS,
            addition: [
                { tag: 'l2artifacts:head' },
                { tag: 'l2artifacts:necklace' },
                { tag: 'l2artifacts:bracelet' },
                { tag: 'l2artifacts:belt' },
                { tag: 'l2artifacts:body' }
            ],
            result: { id: 'minecraft:netherite_sword', count: 1 }
        }).id('cmnh:artifact_inlay_smithing')

        if (Item.exists('apotheosis:sigil_of_withdrawal')) {
            event.custom({
                type: 'curvy_magic:artifact_withdrawal_smithing',
                base: INLAY_PREVIEW_WEAPONS,
                addition: { item: 'apotheosis:sigil_of_withdrawal' },
                result: { id: 'minecraft:netherite_sword', count: 1 }
            }).id('cmnh:artifact_withdrawal_smithing')
        }
    }

    // ─────────────────────────────────────────────────────────────
    // 模拟创造（simcreative）完整配方。
    // 设计顺序：便宜的绑定卡 → AE 中期硬件 → 逐级昂贵的资源单元
    // → 九张主题权能卡 → 九卡归一，亲手合成毕业的通用创造单元。
    // ─────────────────────────────────────────────────────────────

    // 绑定卡：便宜、可重复制作，保持多人绑定玩法的日常消耗属性。
    event.shapeless('simcreative:binding_card', [
        'minecraft:paper',
        'minecraft:gold_ingot',
        'ae2:fluix_crystal',
        'ae2:charged_certus_quartz_crystal'
    ])

    // 奶豆核心（29×28×24 多方块主控，替代原单方块权能端口）：黄桃 + 奶藻 + 石英玻璃 + 魔源宝石块 + AE 核心硬件。
    const NAIDOU_YELLOW_PEACH = Item.exists('cmnh:yellow_peach') ? 'cmnh:yellow_peach' : 'minecraft:yellow_concrete'
    const NAIDOU_MILK_ALGAE = Item.exists('cmnh:milk_algae') ? 'cmnh:milk_algae' : 'minecraft:lime_concrete'
    if (Item.exists('cmnh:naidou_controller')) {
        event.shaped('cmnh:naidou_controller', [
            'YGY',
            'FCA',
            'QSQ'
        ], {
            Y: NAIDOU_YELLOW_PEACH,
            G: NAIDOU_MILK_ALGAE,
            F: 'ae2:formation_core',
            C: 'ae2:calculation_processor',
            A: 'ae2:annihilation_core',
            Q: QUARTZ_GLASS,
            S: 'ars_nouveau:source_gem_block'
        }).id('cmnh:naidou_controller')
    }

    // 权能终端（便携无线终端）：以原版 ME 终端为中心，外加两块石英玻璃与两颗福鲁伊克斯珍珠。
    event.shaped('simcreative:authority_terminal', [
        ' Q ',
        'FTF',
        ' Q '
    ], {
        Q: QUARTZ_GLASS,
        F: 'ae2:fluix_pearl',
        T: 'ae2:terminal'
    })

    // 书龙与魔灵收容统一采用新生魔艺原版收容仪式与收容罐（ars_nouveau:mob_jar），
    // 奥术 ME 控制器（SpiritCensusMixin）与双奶龙核心（NailongControllerManager）均直接识别原版收容罐内的实体。

    // 双独立 1:1 体素奶龙多方块核心配方已上移至炼狱工作台（5×5，tier 2，见下方中后期/一级权能区段）

    // 空白权能单元：一颗下界之星 + 两颗福鲁伊克斯珍珠 + 两个逻辑处理器 + 四块石英玻璃。
    // 空白单元制作出来后，仍需通过奶豆核心学习/写入一种能力才会生效。
    event.shaped('simcreative:ability_unit', [
        'QPQ',
        'FNF',
        'QPQ'
    ], {
        Q: QUARTZ_GLASS,
        P: 'ae2:logic_processor',
        F: 'ae2:fluix_pearl',
        N: 'minecraft:nether_star'
    })

    // 五种创造资源单元：在原有 AE2 存储组件与外壳材料之外，按现代工业化真实电路等级递增加入
    // （I 模拟 LV / II 电子 MV / III 数字 HV / IV 量子 ×1 / V 量子 ×2）。
    // 它们各自独立合成，不做“前一级吃后一级”的升级链，方便按顺序收集。
    const MI_ANALOG = 'modern_industrialization:analog_circuit'
    const MI_ELECTRONIC = 'modern_industrialization:electronic_circuit'
    const MI_DIGITAL = 'modern_industrialization:digital_circuit'
    const MI_QUANTUM = 'modern_industrialization:quantum_circuit'

    event.shaped('simcreative:general_disk_1', [
        'QAQ',
        'GCG',
        'QGQ'
    ], {
        Q: QUARTZ_GLASS,
        A: MI_ANALOG,
        G: 'minecraft:gold_ingot',
        C: 'ae2:cell_component_1k'
    })

    event.shaped('simcreative:general_disk_2', [
        'QEQ',
        'LCL',
        'QLQ'
    ], {
        Q: QUARTZ_GLASS,
        E: MI_ELECTRONIC,
        L: 'ae2:logic_processor',
        C: 'ae2:cell_component_4k'
    })

    event.shaped('simcreative:general_disk_3', [
        'QDQ',
        'TCT',
        'QTQ'
    ], {
        Q: QUARTZ_GLASS,
        D: MI_DIGITAL,
        T: 'ae2:calculation_processor',
        C: 'ae2:cell_component_16k'
    })

    event.shaped('simcreative:general_disk_4', [
        'QXQ',
        'ECE',
        'QEQ'
    ], {
        Q: QUARTZ_GLASS,
        X: MI_QUANTUM,
        E: 'ae2:engineering_processor',
        C: 'ae2:cell_component_64k'
    })

    event.shaped('simcreative:general_disk_5', [
        'QXQ',
        'SCS',
        'QXQ'
    ], {
        Q: QUARTZ_GLASS,
        X: MI_QUANTUM,
        S: 'ae2:quantum_entangled_singularity',
        C: 'ae2:cell_component_256k'
    })

    // ─────────────────────────────────────────────────────────────
    // Re-Avaritia 四级工作台逐级升级链：
    // 把原版各工作台配方正中央的二重压缩工作台替换为上一级工作台：
    // 二重压缩 → 幽匿（3×3）→ 炼狱（5×5）→ 终末（7×7）→ 终焉（9×9）
    // ─────────────────────────────────────────────────────────────
    event.remove({ id: 'avaritia:nether_crafting_table' })
    event.remove({ id: 'avaritia:end_crafting_table' })
    event.remove({ id: 'avaritia:extreme_crafting_table' })

    const shapedTableTier = (tier, result, pattern, key) => {
        var jsonKey = {}
        Object.keys(key).forEach(symbol => {
            jsonKey[symbol] = { item: key[symbol] }
        })
        return event.custom({
            type: 'avaritia:shaped_table',
            tier: tier,
            pattern: pattern,
            key: jsonKey,
            result: { count: 1, id: result }
        })
    }

    // 双独立 1:1 体素奶龙多方块核心（炼狱工作台 5×5，tier 2，中后期 / 一级权能同期产物）
    const NAILONG_CTRL_BASE = Platform.isLoaded('arcanegrid') ? 'arcanegrid:controller' : 'ars_nouveau:arcane_core'
    const YELLOW_PEACH = Item.exists('cmnh:yellow_peach') ? 'cmnh:yellow_peach' : 'minecraft:yellow_concrete'
    const EGG_WHITE = Item.exists('cmnh:egg_white') ? 'cmnh:egg_white' : 'minecraft:smooth_sandstone'
    const BROWN_COCONUT = Item.exists('cmnh:brown_coconut') ? 'cmnh:brown_coconut' : 'minecraft:brown_terracotta'

    if (Item.exists('cmnh:chubby_nailong_controller')) {
        shapedTableTier(
            2,
            'cmnh:chubby_nailong_controller',
            [
                'YPBPY',
                'PDNDP',
                'BGCGB',
                'PETEP',
                'YWBWY'
            ],
            {
                Y: YELLOW_PEACH,
                W: EGG_WHITE,
                P: PCB,
                B: 'ars_nouveau:bookwyrm_charm',
                D: MI_ELECTRONIC,
                N: 'minecraft:nether_star',
                G: 'simcreative:general_disk_1',
                C: NAILONG_CTRL_BASE,
                E: 'mekanism:alloy_reinforced',
                T: 'botania:terrasteel_ingot'
            }
        ).id('cmnh:chubby_nailong_controller')
    }
    if (Item.exists('cmnh:muscular_nailong_controller')) {
        shapedTableTier(
            2,
            'cmnh:muscular_nailong_controller',
            [
                'YPBPY',
                'PDNDP',
                'BUCUB',
                'PATAP',
                'YKBKY'
            ],
            {
                Y: YELLOW_PEACH,
                K: BROWN_COCONUT,
                P: PCB,
                B: 'ars_nouveau:bookwyrm_charm',
                D: MI_DIGITAL,
                N: 'minecraft:nether_star',
                U: 'simcreative:ability_unit',
                C: NAILONG_CTRL_BASE,
                A: 'mekanism:alloy_atomic',
                T: 'botania:terrasteel_block'
            }
        ).id('cmnh:muscular_nailong_controller')
    }

    // 炼狱工作台（tier 1 幽匿工作台 3×3 合成）：中心换为幽匿工作台
    shapedTableTier(
        1,
        'avaritia:nether_crafting_table',
        [
            'cbc',
            'dad',
            'efe'
        ],
        {
            a: 'avaritia:sculk_crafting_table',
            b: 'minecraft:respawn_anchor',
            c: 'minecraft:wither_skeleton_skull',
            d: 'minecraft:netherrack',
            e: 'minecraft:netherite_ingot',
            f: 'minecraft:nether_star'
        }
    )

    // 终末工作台（tier 2 炼狱工作台 5×5 合成）：中心换为炼狱工作台
    shapedTableTier(
        2,
        'avaritia:end_crafting_table',
        [
            'bcccb',
            'dfifd',
            'dgagd',
            'dhjhd',
            'beeeb'
        ],
        {
            a: 'avaritia:nether_crafting_table',
            b: 'minecraft:end_crystal',
            c: 'minecraft:end_portal_frame',
            d: 'minecraft:obsidian',
            e: 'minecraft:dragon_breath',
            f: 'minecraft:purpur_pillar',
            g: 'minecraft:end_stone_bricks',
            h: 'minecraft:end_stone',
            i: 'minecraft:ender_eye',
            j: 'minecraft:ender_chest'
        }
    )

    // 终焉工作台（tier 3 终末工作台 7×7 合成）：中心换为终末工作台
    shapedTableTier(
        3,
        'avaritia:extreme_crafting_table',
        [
            'bccfccb',
            'cddgddc',
            'cdihidc',
            'cdiaidc',
            'cdjkjdc',
            'cdddddc',
            'beeeeeb'
        ],
        {
            a: 'avaritia:end_crafting_table',
            b: 'minecraft:lodestone',
            c: 'avaritia:diamond_lattice',
            d: 'avaritia:crystal_matrix_ingot',
            e: 'avaritia:crystal_matrix',
            f: 'minecraft:recovery_compass',
            g: 'minecraft:dragon_egg',
            h: 'minecraft:beacon',
            i: 'minecraft:reinforced_deepslate',
            j: 'minecraft:netherite_block',
            k: 'minecraft:heart_of_the_sea'
        }
    )

    // ─────────────────────────────────────────────────────────────
    // 无尽催化剂九线大汇流（终焉工作台 9×9 无序合成，单次产 3 枚，封堵无尽精华跳关捷径）
    // ─────────────────────────────────────────────────────────────
    event.remove({ id: 'avaritia:infinity_catalyst' })
    event.remove({ id: 'avaritia:infinity_catalyst_eternal' })
    event.remove({ id: 'avaritia_integration:essence/infinity_catalyst' })
    event.remove({ type: 'avaritia:infinity_catalyst' })
    event.remove({ output: 'avaritia:infinity_catalyst' })

    const catalystIngredients = [
        { item: 'minecraft:bedrock' },
        { item: 'avaritia:crystal_matrix_ingot' },
        { item: 'avaritia:neutron_ingot' },
        { item: 'avaritia:cosmic_meatballs' },
        { item: 'avaritia:ultimate_stew' },
        { item: 'avaritia:endest_pearl' },
        { item: 'avaritia:record_fragment' },
        { item: 'avaritia:eternal_singularity' },
        { item: 'modern_industrialization:quantum_circuit' },
        { item: 'mekanism:pellet_antimatter' },
        { item: 'avaritia_integration:neutron_control_circuit' },
        { item: 'oritech:machine_core_7' },
        { item: 'oritech:superconductor' },
        { item: 'avaritia_integration:extreme_crushing_wheel' },
        { item: 'botania:gaia_ingot' },
        { item: 'ars_nouveau:manipulation_essence' },
        { item: 'pneumaticcraft:aerial_interface' },
        { item: 'mysticalagradditions:insanium_ingot' }
    ]
    if (Platform.isLoaded('occultism')) {
        catalystIngredients.push({ item: 'occultism:iesnium_ingot' })
    }
    if (Platform.isLoaded('neovitae')) {
        catalystIngredients.push({ item: 'neovitae:ingot_hellforged' })
    }
    // 硬卡 4（终局冒险与秘术大汇流）：莱特兰奇迹锭 + V 阶神化词条容器 + 纯粹黑暗 + 灵灾恶念白镴 + 诡厄贤者之石 + 铁魔法炽金锭
    if (Item.exists('l2hostility:miracle_ingot')) {
        catalystIngredients.push({ item: 'l2hostility:miracle_ingot' })
    }
    if (Item.exists('l2artifacts:stat_container_5')) {
        catalystIngredients.push({ item: 'l2artifacts:stat_container_5' })
    }
    if (Item.exists('alexscaves:pure_darkness')) {
        catalystIngredients.push({ item: 'alexscaves:pure_darkness' })
    }
    if (Item.exists('malum:malignant_pewter_ingot')) {
        catalystIngredients.push({ item: 'malum:malignant_pewter_ingot' })
    }
    if (Item.exists('goety:philosophers_stone')) {
        catalystIngredients.push({ item: 'goety:philosophers_stone' })
    }
    if (Item.exists('irons_spellbooks:pyrium_ingot')) {
        catalystIngredients.push({ item: 'irons_spellbooks:pyrium_ingot' })
    }
    // 硬卡 4 增补（衍生秘术结晶）：灾变深渊升级法球 + 诡厄灾变原始精粹 + 诡厄铁魔法黯淡聚晶 + 异律石永堕灵魂符文
    if (Item.exists('cataclysm_spellbooks:abyssal_upgrade_orb')) {
        catalystIngredients.push({ item: 'cataclysm_spellbooks:abyssal_upgrade_orb' })
    }
    if (Item.exists('goety_cataclysm:primordial_essence')) {
        catalystIngredients.push({ item: 'goety_cataclysm:primordial_essence' })
    }
    if (Item.exists('goetyiron:tarnished_focus')) {
        catalystIngredients.push({ item: 'goetyiron:tarnished_focus' })
    }
    if (Item.exists('malstone:eternal_fallen_soul')) {
        catalystIngredients.push({ item: 'malstone:eternal_fallen_soul' })
    }

    event.custom({
        type: 'avaritia:shapeless_table',
        tier: 4,
        ingredients: catalystIngredients,
        result: {
            count: 3,
            id: 'avaritia:infinity_catalyst'
        }
    }).id('cmnh:infinity_catalyst_convergence')

    // ─────────────────────────────────────────────────────────────
    // 九张权能卡：按 OP 程度分为三大梯队，分别对应炼狱/终末/终焉工作台：
    //   第三梯队（炼狱工作台 5×5，tier 2，前期即可做）：御风、洞悉、无饥
    //   第二梯队（终末工作台 7×7，tier 3，中高阶）：踏虚、瞬掘、军械
    //   第一梯队（终焉工作台 9×9，tier 4，顶级 OP）：不朽、复苏、无垢
    // ─────────────────────────────────────────────────────────────
    const CARD_OUTPUTS = [
        'simcreative:module_flight',
        'simcreative:module_invulnerable',
        'simcreative:module_satiety',
        'simcreative:module_instant_mine',
        'simcreative:module_armament',
        'simcreative:module_purity',
        'simcreative:module_revival',
        'simcreative:module_insight',
        'simcreative:module_voidstep'
    ]
    CARD_OUTPUTS.forEach(cardId => event.remove({ output: cardId }))

    const cardTable = (result, pattern, key) => shapedTableTier(4, result, pattern, key)

    // 第三梯队（炼狱工作台 5×5，tier 2）：前期就能做，无需无尽催化剂与量子电路
    const tier3Pattern = [
        'DOEOD',
        'OTBTO',
        'TBNBT',
        'OTBTO',
        'DOFOD'
    ]
    const tier3Card = (result, theme, e, f) => shapedTableTier(2, result, tier3Pattern, {
        D: 'minecraft:diamond',
        O: 'minecraft:obsidian',
        B: 'minecraft:blaze_rod',
        N: 'minecraft:nether_star',
        T: theme,
        E: e,
        F: f
    })

    tier3Card('simcreative:module_flight', 'botania:rune_of_air', 'botania:flugel_tiara', 'pneumaticcraft:elytra_upgrade')
    tier3Card('simcreative:module_insight', 'ars_nouveau:source_gem', 'ars_nouveau:jar_of_light', 'pneumaticcraft:entity_tracker_upgrade')
    tier3Card('simcreative:module_satiety', 'create:blaze_cake', 'botania:alfglass_flask', 'botania:rune_of_gluttony')

    // 第二梯队（终末工作台 7×7，tier 3）：水晶矩阵 + 钻石晶格 + MI 量子电路 + 主题核心
    const tier2Pattern = [
        ' DCECD ',
        'DGTQTGD',
        'CTMXMTC',
        'CQXKXQC',
        'CTMXMTC',
        'DGTQTGD',
        ' DCFCD '
    ]
    const tier2Card = (result, theme, e, f, k) => shapedTableTier(3, result, tier2Pattern, {
        D: 'avaritia:diamond_lattice',
        C: 'avaritia:crystal_matrix_ingot',
        G: 'minecraft:netherite_ingot',
        M: 'minecraft:nether_star',
        X: 'ae2:engineering_processor',
        Q: MI_QUANTUM,
        T: theme,
        E: e,
        F: f,
        K: k
    })

    tier2Card(
        'simcreative:module_voidstep',
        Item.exists('goety_cataclysm:abyss_essence') ? 'goety_cataclysm:abyss_essence' : 'cataclysm:black_steel_ingot',
        'ae2:quantum_entangled_singularity',
        'ars_nouveau:void_jar',
        'mekanism:quantum_entangloporter'
    )

    tier2Card(
        'simcreative:module_instant_mine',
        'modern_industrialization:titanium_plate',
        'oritech:portable_laser',
        'botania:terra_shatterer',
        'mekanism:atomic_disassembler'
    )

    tier2Card(
        'simcreative:module_armament',
        'cataclysm:ancient_metal_ingot',
        Item.exists('cataclysm_spellbooks:technomancy_upgrade_orb') ? 'cataclysm_spellbooks:technomancy_upgrade_orb' : 'cataclysm:ignitium_ingot',
        'oritech:exo_chestplate',
        'ars_nouveau:enchanters_sword'
    )

    // 第一梯队（终焉工作台 9×9，tier 4）：无敌/免死/无垢三卡
    // 除正中心 1 枚无尽催化剂外不含任何其他无尽贪婪材料，整体大幅降本
    const tier1Pattern = [
        '   GPG   ',
        '  GOSOG  ',
        ' GOTFTOG ',
        'GSFDEDFSG',
        'POFEXEFOP',
        'GSFDEDFSG',
        ' GOTFTOG ',
        '  GOSOG  ',
        '   GPG   '
    ]
    const tier1Card = (result, theme, f, e) => shapedTableTier(4, result, tier1Pattern, {
        G: 'ae2:quartz_glass',
        O: 'minecraft:obsidian',
        S: 'modern_industrialization:steel_plate',
        P: 'ae2:engineering_processor',
        D: 'minecraft:diamond',
        X: 'avaritia:infinity_catalyst',
        T: theme,
        F: f,
        E: e
    })

    tier1Card('simcreative:module_invulnerable', 'mekanism:ingot_refined_obsidian', Item.exists('malstone:huge_soul') ? 'malstone:huge_soul' : 'minecraft:iron_block', 'minecraft:netherite_ingot')
    tier1Card('simcreative:module_revival', 'minecraft:totem_of_undying', 'botania:mana_pearl', Platform.isLoaded('neovitae') ? 'neovitae:tabula_aetherea' : 'minecraft:golden_apple')
    tier1Card('simcreative:module_purity', 'ars_nouveau:abjuration_essence', 'ars_nouveau:source_gem', 'botania:mana_diamond')

    // 终局：在 Re-Avaritia 9×9 终焉工作台（tier 4）满格锻造「通用创造单元」。
    // 核心：全部 9 张权能卡 + 4 个创造资源单元 V + 2 个创造权能单元，
    // 外加无尽锭 ×20、无尽催化剂 ×12、MI 量子电路 ×8、永恒无尽控制电路 ×2、水晶矩阵块 ×8、中子齿轮 ×8、
    // 量子纠缠奇点 ×4、奥术 ME 控制器 ×2、量子机器外壳 ×2，共 81 格满格终焉合成。
    event.remove({ output: 'simcreative:creative_unit' })
    const FINALE_CTRL = Platform.isLoaded('arcanegrid')
        ? 'arcanegrid:controller'
        : 'modern_industrialization:quantum_machine_casing'
    const INFINITY_CIRCUIT = Item.exists('avaritia_integration:infinity_control_circuit')
        ? 'avaritia_integration:infinity_control_circuit'
        : MI_QUANTUM
    cardTable(
        'simcreative:creative_unit',
        [
            'EYYCKCYYE',
            'YXGQYQGYX',
            'YG5XZX5GY',
            'CQXFISXQC',
            'WYUMAPUYW',
            'CQXRNVXQC',
            'YG5XZX5GY',
            'YXGQYQGYX',
            'EYYCKCYYE'
        ],
        {
            F: 'simcreative:module_flight',
            I: 'simcreative:module_invulnerable',
            S: 'simcreative:module_satiety',
            M: 'simcreative:module_instant_mine',
            A: 'simcreative:module_armament',
            P: 'simcreative:module_purity',
            R: 'simcreative:module_revival',
            N: 'simcreative:module_insight',
            V: 'simcreative:module_voidstep',
            '5': 'simcreative:general_disk_5',
            U: 'simcreative:ability_unit',
            Y: 'avaritia:infinity_ingot',
            X: 'avaritia:infinity_catalyst',
            C: 'avaritia:crystal_matrix',
            G: 'avaritia:neutron_gear',
            Q: MI_QUANTUM,
            Z: INFINITY_CIRCUIT,
            K: FINALE_CTRL,
            W: 'modern_industrialization:quantum_machine_casing',
            E: 'ae2:quantum_entangled_singularity'
        }
    )

    // 修复无尽 ME 存储组件中心被禁用的原版 ME 控制器，改为奥术 ME 控制器
    if (Item.exists('avaritia_integration:infinity_me_storage_component')) {
        event.remove({ id: 'avaritia_integration:infinity_me_storage_component' })
        event.remove({ output: 'avaritia_integration:infinity_me_storage_component' })
        cardTable(
            'avaritia_integration:infinity_me_storage_component',
            [
                '  rrrrr  ',
                ' vesssev ',
                'reafcfaer',
                'rsfxzxfsr',
                'rsczdzcsr',
                'rsfxzxfsr',
                'reafcfaer',
                ' vesssev ',
                '  rrrrr  '
            ],
            {
                a: 'ae2:ender_dust',
                c: 'ae2:singularity',
                d: FINALE_CTRL,
                e: 'avaritia:infinity_catalyst',
                f: 'ae2:cell_component_256k',
                r: 'avaritia:infinity_ingot',
                s: 'ae2:sky_dust',
                v: 'avaritia:neutron_gear',
                x: 'ae2:matter_ball',
                z: 'ae2:spatial_cell_component_128'
            }
        ).id('cmnh:infinity_me_storage_component')
    }
})
