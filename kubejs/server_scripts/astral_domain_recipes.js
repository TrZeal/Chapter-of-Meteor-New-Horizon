// 星穹秘境：秘境之门、五阶中前期亲民秘钥、中后期自动化秘境之门与秘境自动机器人
// 原则：I–V 阶秘钥造价严格止步于中期材料（最高不锈钢/电子电路/工程处理器/下界合金，不含任何后期材料）；
//      中后期（钛/坚钢/数字电路阶段）解锁「自动化秘境之门」与「秘境自动机器人」。
ServerEvents.recipes(event => {
    const GATE_CASING = Item.exists('modern_industrialization:steel_machine_casing')
        ? 'modern_industrialization:steel_machine_casing'
        : 'minecraft:polished_deepslate'
    const GATE_CORE = Item.exists('oritech:machine_core_1')
        ? 'oritech:machine_core_1'
        : 'minecraft:gold_block'

    // 秘境之门：前期蒸汽钢节点
    event.shaped('simcreative:domain_gate', [
        'DGD',
        'AEA',
        'DCD'
    ], {
        D: 'minecraft:polished_deepslate',
        G: GATE_CORE,
        A: 'minecraft:amethyst_block',
        E: 'minecraft:ender_eye',
        C: GATE_CASING
    }).id('cmnh:domain/domain_gate')

    // ── 五阶秘境秘钥（从前期平滑过渡至中期，最贵的 V 阶仅需中期材料） ──
    const BRONZE_PLATE = Item.exists('modern_industrialization:bronze_plate')
        ? 'modern_industrialization:bronze_plate'
        : 'minecraft:copper_ingot'
    const STEEL_PLATE = Item.exists('modern_industrialization:steel_plate')
        ? 'modern_industrialization:steel_plate'
        : 'minecraft:iron_ingot'
    const AL_PLATE = Item.exists('modern_industrialization:aluminum_plate')
        ? 'modern_industrialization:aluminum_plate'
        : 'minecraft:gold_ingot'
    const STAINLESS_PLATE = Item.exists('modern_industrialization:stainless_steel_plate')
        ? 'modern_industrialization:stainless_steel_plate'
        : 'minecraft:diamond'
    const ELECTRONIC_CIRCUIT = Item.exists('modern_industrialization:electronic_circuit')
        ? 'modern_industrialization:electronic_circuit'
        : 'minecraft:redstone_block'
    const ADAMANT = Item.exists('oritech:adamant_ingot')
        ? 'oritech:adamant_ingot'
        : 'minecraft:diamond'
    const BIOSTEEL = Item.exists('oritech:biosteel_ingot')
        ? 'oritech:biosteel_ingot'
        : 'minecraft:emerald'

    // I 阶 · 碎星秘钥（前期蒸汽青铜阶段）
    event.shaped('2x simcreative:domain_key_1', [
        ' A ',
        'BLB',
        ' B '
    ], {
        A: 'minecraft:amethyst_shard',
        B: BRONZE_PLATE,
        L: 'minecraft:lapis_lazuli'
    }).id('cmnh:domain/domain_key_1')

    // II 阶 · 秘银秘钥（前期蒸汽钢 + 魔源阶段）
    event.shaped('2x simcreative:domain_key_2', [
        ' S ',
        'PKP',
        ' G '
    ], {
        S: 'ars_nouveau:source_gem',
        P: STEEL_PLATE,
        K: 'simcreative:domain_key_1',
        G: 'minecraft:gold_ingot'
    }).id('cmnh:domain/domain_key_2')

    // III 阶 · 量子秘钥（初中电气 LV 铝 + 奥瑞坚金阶段）
    event.shaped('2x simcreative:domain_key_3', [
        ' F ',
        'AKA',
        ' D '
    ], {
        F: 'ae2:fluix_crystal',
        A: AL_PLATE,
        K: 'simcreative:domain_key_2',
        D: ADAMANT
    }).id('cmnh:domain/domain_key_3')

    // IV 阶 · 星穹秘钥（中期初 MV 气动 PCB + 奥瑞生物钢阶段）
    event.shaped('2x simcreative:domain_key_4', [
        ' C ',
        'PKP',
        ' B '
    ], {
        C: 'ae2:calculation_processor',
        P: 'pneumaticcraft:printed_circuit_board',
        K: 'simcreative:domain_key_3',
        B: BIOSTEEL
    }).id('cmnh:domain/domain_key_4')

    // V 阶 · 终焉秘钥（最高阶严格止步于中期：不锈钢 + 电子电路 + 工程处理器 + 下界合金，绝不含后期材料）
    event.shaped('2x simcreative:domain_key_5', [
        ' E ',
        'SKS',
        'CN '
    ], {
        E: 'ae2:engineering_processor',
        S: STAINLESS_PLATE,
        K: 'simcreative:domain_key_4',
        C: ELECTRONIC_CIRCUIT,
        N: 'minecraft:netherite_ingot'
    }).id('cmnh:domain/domain_key_5')

    // ── 科技线高产装配配方（投入同等主料，产出翻倍至 4 枚！） ──
    if (Platform.isLoaded('oritech')) {
        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'minecraft:amethyst_shard' },
                { item: BRONZE_PLATE },
                { item: BRONZE_PLATE },
                { item: 'minecraft:lapis_lazuli' }
            ],
            results: [{ id: 'simcreative:domain_key_1', count: 4 }],
            time: 100
        }).id('cmnh:domain/domain_key_1_oritech_asbl')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'ars_nouveau:source_gem' },
                { item: STEEL_PLATE },
                { item: 'simcreative:domain_key_1' },
                { item: 'minecraft:gold_ingot' }
            ],
            results: [{ id: 'simcreative:domain_key_2', count: 4 }],
            time: 120
        }).id('cmnh:domain/domain_key_2_oritech_asbl')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'ae2:fluix_crystal' },
                { item: AL_PLATE },
                { item: 'simcreative:domain_key_2' },
                { item: ADAMANT }
            ],
            results: [{ id: 'simcreative:domain_key_3', count: 4 }],
            time: 140
        }).id('cmnh:domain/domain_key_3_oritech_asbl')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'ae2:calculation_processor' },
                { item: 'pneumaticcraft:printed_circuit_board' },
                { item: 'simcreative:domain_key_3' },
                { item: BIOSTEEL }
            ],
            results: [{ id: 'simcreative:domain_key_4', count: 4 }],
            time: 160
        }).id('cmnh:domain/domain_key_4_oritech_asbl')
    }

    if (Platform.isLoaded('modern_industrialization')) {
        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 140,
            item_inputs: [
                { item: 'minecraft:amethyst_shard', amount: 1 },
                { item: BRONZE_PLATE, amount: 2 },
                { item: 'minecraft:lapis_lazuli', amount: 1 }
            ],
            item_outputs: [{ item: 'simcreative:domain_key_1', amount: 4 }]
        }).id('cmnh:domain/domain_key_1_mi_asbl')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 16,
            duration: 160,
            item_inputs: [
                { item: 'ars_nouveau:source_gem', amount: 1 },
                { item: STEEL_PLATE, amount: 2 },
                { item: 'simcreative:domain_key_1', amount: 1 },
                { item: 'minecraft:gold_ingot', amount: 1 }
            ],
            item_outputs: [{ item: 'simcreative:domain_key_2', amount: 4 }]
        }).id('cmnh:domain/domain_key_2_mi_asbl')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 24,
            duration: 180,
            item_inputs: [
                { item: 'ae2:fluix_crystal', amount: 1 },
                { item: AL_PLATE, amount: 2 },
                { item: 'simcreative:domain_key_2', amount: 1 },
                { item: ADAMANT, amount: 1 }
            ],
            item_outputs: [{ item: 'simcreative:domain_key_3', amount: 4 }]
        }).id('cmnh:domain/domain_key_3_mi_asbl')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 32,
            duration: 200,
            item_inputs: [
                { item: 'ae2:calculation_processor', amount: 1 },
                { item: 'pneumaticcraft:printed_circuit_board', amount: 2 },
                { item: 'simcreative:domain_key_3', amount: 1 },
                { item: BIOSTEEL, amount: 1 }
            ],
            item_outputs: [{ item: 'simcreative:domain_key_4', amount: 4 }]
        }).id('cmnh:domain/domain_key_4_mi_asbl')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 48,
            duration: 220,
            item_inputs: [
                { item: 'ae2:engineering_processor', amount: 1 },
                { item: STAINLESS_PLATE, amount: 2 },
                { item: ELECTRONIC_CIRCUIT, amount: 1 },
                { item: 'simcreative:domain_key_4', amount: 1 },
                { item: 'minecraft:netherite_ingot', amount: 1 }
            ],
            item_outputs: [{ item: 'simcreative:domain_key_5', amount: 4 }]
        }).id('cmnh:domain/domain_key_5_mi_asbl')
    }

    // ── 中后期自动化：自动化秘境之门 + 秘境自动机器人（HV/EV 钛与坚钢阶段即可造） ──
    const TI_PLATE = Item.exists('modern_industrialization:titanium_plate')
        ? 'modern_industrialization:titanium_plate'
        : STAINLESS_PLATE
    const DIGITAL_CIRCUIT = Item.exists('modern_industrialization:digital_circuit')
        ? 'modern_industrialization:digital_circuit'
        : ELECTRONIC_CIRCUIT
    const DURATIUM = Item.exists('oritech:duratium_ingot')
        ? 'oritech:duratium_ingot'
        : 'minecraft:netherite_ingot'
    const ROBOT_ARM = Item.exists('modern_industrialization:robot_arm')
        ? 'modern_industrialization:robot_arm'
        : 'minecraft:iron_block'
    const LARGE_MOTOR = Item.exists('modern_industrialization:large_motor')
        ? 'modern_industrialization:large_motor'
        : 'minecraft:redstone_block'
    const TECH_RUNE = Item.exists('cataclysm_spellbooks:technomancy_rune')
        ? 'cataclysm_spellbooks:technomancy_rune'
        : 'ae2:engineering_processor'
    const ARCANE_COG = Item.exists('cataclysm_spellbooks:arcane_cog')
        ? 'cataclysm_spellbooks:arcane_cog'
        : 'ae2:calculation_processor'
    const CORE_5 = Item.exists('oritech:machine_core_5')
        ? 'oritech:machine_core_5'
        : 'ae2:engineering_processor'

    if (Item.exists('simcreative:auto_domain_gate')) {
        event.shaped('simcreative:auto_domain_gate', [
            'DRD',
            'TGT',
            'CEC'
        ], {
            D: DURATIUM,
            R: TECH_RUNE,
            T: TI_PLATE,
            G: 'simcreative:domain_gate',
            C: DIGITAL_CIRCUIT,
            E: CORE_5
        }).id('cmnh:domain/auto_domain_gate')
    }

    if (Item.exists('simcreative:domain_bot')) {
        event.shaped('simcreative:domain_bot', [
            'TCT',
            'AMA',
            'DGD'
        ], {
            T: TI_PLATE,
            C: DIGITAL_CIRCUIT,
            A: ROBOT_ARM,
            M: LARGE_MOTOR,
            D: DURATIUM,
            G: ARCANE_COG
        }).id('cmnh:domain/domain_bot')

        // MI 装配机高效量产：同等主料直出 2 台秘境自动机器人
        if (Platform.isLoaded('modern_industrialization')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 64,
                duration: 240,
                item_inputs: [
                    { item: TI_PLATE, amount: 2 },
                    { item: DIGITAL_CIRCUIT, amount: 1 },
                    { item: ROBOT_ARM, amount: 2 },
                    { item: LARGE_MOTOR, amount: 1 },
                    { item: DURATIUM, amount: 2 },
                    { item: ARCANE_COG, amount: 1 }
                ],
                item_outputs: [{ item: 'simcreative:domain_bot', amount: 2 }]
            }).id('cmnh:domain/domain_bot_mi_asbl')
        }
    }

    // ── 兼容保留：秘境记忆芯片 + 星穹演武机 ──
    if (Item.exists('simcreative:domain_memory_chip')) {
        event.shaped('simcreative:domain_memory_chip', [
            'SAS',
            'GCG',
            'SAS'
        ], {
            S: STEEL_PLATE,
            A: 'minecraft:amethyst_shard',
            G: 'minecraft:gold_ingot',
            C: 'ae2:calculation_processor'
        }).id('cmnh:domain/domain_memory_chip')
    }

    if (Item.exists('simcreative:domain_simulator')) {
        var SIM_HULL = Item.exists('modern_industrialization:quantum_machine_hull')
            ? 'modern_industrialization:quantum_machine_hull'
            : GATE_CASING
        var SIM_ENGINE = Item.exists('oritech:advanced_computing_engine')
            ? 'oritech:advanced_computing_engine'
            : GATE_CORE
        var QUANTUM_CIRCUIT = Item.exists('modern_industrialization:quantum_circuit')
            ? 'modern_industrialization:quantum_circuit'
            : DIGITAL_CIRCUIT
        event.shaped('simcreative:domain_simulator', [
            'QEQ',
            'DHD',
            'RCR'
        ], {
            Q: QUANTUM_CIRCUIT,
            E: SIM_ENGINE,
            D: 'simcreative:domain_gate',
            H: SIM_HULL,
            R: TECH_RUNE,
            C: 'ae2:quantum_entangled_singularity'
        }).id('cmnh:domain/domain_simulator')
    }
})
