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

    // 关闭应用气动的逆向装配配方，确保神秘方块只能由外星唱片右键无瑕母岩获得。
    event.remove({ id: 'appliedpneumatics:assembly/not_so_mysterious_cube_to_mysterious_cube' })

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
    // 改用需要「魔源 + 魔力 + >4.5 bar 气压」三能驱动的奥术 ME 控制器与奥术线缆。
    // ─────────────────────────────────────────────────────────────
    if (Platform.isLoaded('arcanegrid') && Platform.isLoaded('botania')) {
        event.shaped('arcanegrid:controller', [
            'SPS',
            'MEM',
            'FGF'
        ], {
            S: 'ars_nouveau:source_gem',
            P: PCB,
            M: 'botania:manasteel_ingot',
            E: 'ae2:engineering_processor',
            F: 'ae2:fluix_crystal',
            G: QUARTZ_GLASS
        })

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

    // 权能端口：石英玻璃 + 铁 + AE 核心件。
    event.shaped('simcreative:authority_port', [
        'QIQ',
        'FCA',
        'QIQ'
    ], {
        Q: QUARTZ_GLASS,
        I: 'minecraft:iron_ingot',
        F: 'ae2:formation_core',
        C: 'ae2:calculation_processor',
        A: 'ae2:annihilation_core'
    })

    // 权能驱动器：以原版 ME 驱动器为中心，外加四块石英玻璃、四个逻辑处理器。
    event.shaped('simcreative:authority_drive', [
        'QLQ',
        'LDL',
        'QLQ'
    ], {
        Q: QUARTZ_GLASS,
        L: 'ae2:logic_processor',
        D: 'ae2:drive'
    })

    // 权能终端：以原版 ME 终端为中心，外加两块石英玻璃与两颗福鲁伊克斯珍珠。
    event.shaped('simcreative:authority_terminal', [
        ' Q ',
        'FTF',
        ' Q '
    ], {
        Q: QUARTZ_GLASS,
        F: 'ae2:fluix_pearl',
        T: 'ae2:terminal'
    })

    // 空白权能单元：一颗下界之星 + 两颗福鲁伊克斯珍珠 + 两个逻辑处理器 + 四块石英玻璃。
    // 空白单元制作出来后，仍需通过权能端口学习/写入一种能力才会生效。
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
        const jsonKey = {}
        Object.keys(key).forEach(symbol => {
            jsonKey[symbol] = { item: key[symbol] }
        })
        event.custom({
            type: 'avaritia:shaped_table',
            tier: tier,
            pattern: pattern,
            key: jsonKey,
            result: { count: 1, id: result }
        })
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

    tier3Card('simcreative:module_flight', 'minecraft:feather', 'minecraft:phantom_membrane', 'minecraft:firework_rocket')
    tier3Card('simcreative:module_insight', 'minecraft:glowstone', 'minecraft:ender_eye', 'minecraft:spyglass')
    tier3Card('simcreative:module_satiety', 'minecraft:golden_carrot', 'minecraft:golden_apple', 'minecraft:cake')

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
        'minecraft:ender_eye',
        'ae2:quantum_entangled_singularity',
        'ae2:singularity',
        'minecraft:netherite_boots'
    )

    tier2Card(
        'simcreative:module_instant_mine',
        'modern_industrialization:titanium_plate',
        'ae2:engineering_processor',
        'minecraft:beacon',
        'minecraft:netherite_pickaxe'
    )

    tier2Card(
        'simcreative:module_armament',
        'minecraft:netherite_ingot',
        'cataclysm:ignitium_ingot',
        'minecraft:trident',
        'minecraft:netherite_sword'
    )

    // 第一梯队（终焉工作台 9×9，tier 4）：最顶级的无敌/免死/无垢三卡
    // 完美八重对称（D4）八角星徽排版（69 格）：
    // 外圈水晶矩阵 + 钻石晶格 + 4 极 MI 量子电路 → 中圈中子锭 + 4 角中子齿轮 → 内圈主题环 → 核心 4 无尽锭 + 4 主题圣物拱卫无尽催化剂
    const tier1Pattern = [
        '  CCQCC  ',
        ' CDNNNDC ',
        'CDGTFTGDC',
        'CNTEIETNC',
        'QNFIXIFNQ',
        'CNTEIETNC',
        'CDGTFTGDC',
        ' CDNNNDC ',
        '  CCQCC  '
    ]
    const tier1Card = (result, theme, f, e) => shapedTableTier(4, result, tier1Pattern, {
        C: 'avaritia:crystal_matrix_ingot',
        D: 'avaritia:diamond_lattice',
        N: 'avaritia:neutron_ingot',
        G: 'avaritia:neutron_gear',
        Q: MI_QUANTUM,
        I: 'avaritia:infinity_ingot',
        X: 'avaritia:infinity_catalyst',
        T: theme,
        F: f,
        E: e
    })

    tier1Card('simcreative:module_invulnerable', 'minecraft:netherite_ingot', 'minecraft:nether_star', 'cataclysm:witherite_ingot')
    tier1Card('simcreative:module_revival', 'minecraft:golden_apple', 'minecraft:emerald_block', 'minecraft:totem_of_undying')
    tier1Card('simcreative:module_purity', 'minecraft:ghast_tear', 'minecraft:diamond_block', 'cataclysm:cursium_ingot')

    // 终局：在 Re-Avaritia 9×9 终焉工作台（tier 4）满格锻造「通用创造单元」。
    // 核心：全部 9 张权能卡 + 4 个创造资源单元 V + 2 个创造权能单元，
    // 外加无尽锭 ×20、无尽催化剂 ×12、MI 量子电路 ×10、水晶矩阵块 ×8、中子齿轮 ×8、
    // 量子纠缠奇点 ×4、奥术 ME 控制器 ×2、量子机器外壳 ×2，共 81 格满格终焉合成。
    event.remove({ output: 'simcreative:creative_unit' })
    const FINALE_CTRL = Platform.isLoaded('arcanegrid')
        ? 'arcanegrid:controller'
        : 'modern_industrialization:quantum_machine_casing'
    cardTable(
        'simcreative:creative_unit',
        [
            'EYYCKCYYE',
            'YXGQYQGYX',
            'YG5XQX5GY',
            'CQXFISXQC',
            'WYUMAPUYW',
            'CQXRNVXQC',
            'YG5XQX5GY',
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
            K: FINALE_CTRL,
            W: 'modern_industrialization:quantum_machine_casing',
            E: 'ae2:quantum_entangled_singularity'
        }
    )
})
