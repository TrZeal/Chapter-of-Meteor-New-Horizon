// KubeJS 7 / NeoForge 1.21.1
// MI ↔ 奥瑞科技（Oritech）六阶双向硬共生工业体系
// 严格 DAG 无环设计：MI 蒸汽钢 → 奥瑞起步 → MI LV 铝 → 奥瑞中阶 → MI MV 不锈钢 → 奥瑞高阶 → MI HV/EV → 奥瑞终阶 → MI 量子
// 同时移除奥瑞工作台捷径与双方重复单机（MI 蒸汽涡轮三件套 + 奥瑞电炉/碎片锻造机），强制双模组交替推进

(function () {
    if (!Platform.isLoaded('modern_industrialization') || !Platform.isLoaded('oritech')) return

    ServerEvents.recipes(function (event) {
        // ──────────────────────────────────────────────────────────────────
        // 0. 堵死绕路捷径 + 禁用重复低阶机器（分工：MI 主管精密加工/冶金，奥瑞主管供电/合金/高能）
        // ──────────────────────────────────────────────────────────────────
        var REMOVED_SHORTCUTS = [
            'oritech:crafting/alloy/steel',
            'oritech:foundry/alloy/steel',
            'oritech:crafting/alloy/adamant',
            'oritech:crafting/alloy/electrum',
            // 禁用 MI 三阶单机蒸汽涡轮（MI 电气时代强制接入奥瑞发电网，支持 1 EU = 10 FE 直供）
            'modern_industrialization:electric_age/machine/lv_steam_turbine_asbl',
            'modern_industrialization:assembler_generated/electric_age/machine/lv_steam_turbine',
            'modern_industrialization:electric_age/machine/mv_steam_turbine_asbl',
            'modern_industrialization:assembler_generated/electric_age/machine/mv_steam_turbine',
            'modern_industrialization:electric_age/machine/hv_steam_turbine_asbl',
            'modern_industrialization:assembler_generated/electric_age/machine/hv_steam_turbine'
        ]
        REMOVED_SHORTCUTS.forEach(function (rid) {
            event.remove({ id: rid })
        })

        var BANNED_OVERLAP_MACHINES = [
            'modern_industrialization:lv_steam_turbine',
            'modern_industrialization:mv_steam_turbine',
            'modern_industrialization:hv_steam_turbine',
            'oritech:powered_furnace_block',
            'oritech:fragment_forge_block'
        ]
        BANNED_OVERLAP_MACHINES.forEach(function (outId) {
            if (Item.exists(outId)) {
                event.remove({ output: outId })
            }
        })

        // ──────────────────────────────────────────────────────────────────
        // Stage 1: MI 蒸汽钢时代 → 解锁奥瑞起步（没玩 MI 造不出奥瑞基础核心、线圈、马达与机器）
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:machine_core_1' })
        event.shaped('oritech:machine_core_1', [
            'PSP',
            'GCG',
            'PSP'
        ], {
            P: 'modern_industrialization:steel_plate',
            S: '#minecraft:planks',
            G: 'modern_industrialization:bronze_gear',
            C: 'modern_industrialization:bronze_machine_casing'
        }).id('cmnh:mi_oritech/machine_core_1')

        event.remove({ output: 'oritech:magnetic_coil' })
        event.shaped('2x oritech:magnetic_coil', [
            'WNW',
            'NRN',
            'WNW'
        ], {
            W: 'modern_industrialization:copper_wire',
            N: '#c:ingots/nickel',
            R: 'modern_industrialization:steel_rod'
        }).id('cmnh:mi_oritech/magnetic_coil_craft')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'modern_industrialization:steel_rod' },
                { tag: 'c:ingots/nickel' },
                { tag: 'c:ingots/nickel' },
                { item: 'modern_industrialization:copper_wire' }
            ],
            results: [{ id: 'oritech:magnetic_coil', count: 6 }],
            time: 100
        }).id('cmnh:mi_oritech/magnetic_coil_assembler')

        event.remove({ output: 'oritech:motor' })
        event.shaped('oritech:motor', [
            'RCR',
            'SNS',
            'RCR'
        ], {
            R: 'modern_industrialization:steel_ring',
            C: 'oritech:magnetic_coil',
            S: 'modern_industrialization:steel_rod',
            N: '#c:ingots/nickel'
        }).id('cmnh:mi_oritech/motor_craft')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'modern_industrialization:steel_rod' },
                { item: 'modern_industrialization:steel_ring' },
                { item: 'oritech:magnetic_coil' },
                { item: 'oritech:magnetic_coil' }
            ],
            results: [{ id: 'oritech:motor', count: 2 }],
            time: 120
        }).id('cmnh:mi_oritech/motor_assembler')

        event.remove({ output: 'oritech:basic_generator_block' })
        event.shaped('oritech:basic_generator_block', [
            'PWP',
            'MCM',
            'PFP'
        ], {
            P: 'modern_industrialization:steel_plate',
            W: 'modern_industrialization:copper_wire',
            M: 'oritech:motor',
            C: 'modern_industrialization:steel_machine_casing',
            F: 'minecraft:blast_furnace'
        }).id('cmnh:mi_oritech/basic_generator_block')

        event.remove({ output: 'oritech:foundry_block' })
        event.shaped('oritech:foundry_block', [
            'BMB',
            'GCG',
            'BFB'
        ], {
            B: 'modern_industrialization:bronze_plate',
            M: 'oritech:motor',
            G: 'modern_industrialization:steel_plate',
            C: 'modern_industrialization:steel_machine_casing',
            F: 'minecraft:cauldron'
        }).id('cmnh:mi_oritech/foundry_block')

        event.remove({ output: 'oritech:assembler_block' })
        event.shaped('oritech:assembler_block', [
            'AMA',
            'KCK',
            'PBP'
        ], {
            A: 'oritech:adamant_ingot',
            M: 'oritech:motor',
            K: 'modern_industrialization:analog_circuit',
            C: 'modern_industrialization:steel_machine_casing',
            P: 'modern_industrialization:steel_plate',
            B: 'minecraft:crafter'
        }).id('cmnh:mi_oritech/assembler_block')

        // ──────────────────────────────────────────────────────────────────
        // Stage 2: 奥瑞起步（铸造坚金 + 奥瑞马达 + 2阶核心 + 奥瑞装配器）→ 解锁 MI LV 电气时代
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'modern_industrialization:basic_machine_hull' })
        event.shaped('modern_industrialization:basic_machine_hull', [
            'AMA',
            'TCT',
            'KMK'
        ], {
            A: 'oritech:adamant_ingot',
            M: 'oritech:motor',
            T: 'modern_industrialization:tin_cable',
            C: 'modern_industrialization:steel_machine_casing',
            K: 'modern_industrialization:analog_circuit'
        }).id('cmnh:mi_oritech/basic_machine_hull_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:steel_machine_casing', amount: 1 },
                { item: 'modern_industrialization:analog_circuit', amount: 2 },
                { item: 'modern_industrialization:tin_cable', amount: 2 },
                { item: 'oritech:adamant_ingot', amount: 2 },
                { item: 'oritech:motor', amount: 2 }
            ],
            item_outputs: [{ item: 'modern_industrialization:basic_machine_hull', amount: 1 }]
        }).id('cmnh:mi_oritech/basic_machine_hull_asbl')

        // 硬卡 1（小学→初中 · 迈入 LV 电气时代，贪婪整合包式语义自然冶金融合）：
        // 电力高炉炉体融合灵灾「魂染钢锭」、诡厄巫法「诅咒金属锭」与 I 阶星穹秘境「古遗物经验-常见级」，
        // 工作台与 MI 装配机保持一致的材料语义，绝不把兵器硬塞进工业炉体。
        event.remove({ output: 'modern_industrialization:electric_blast_furnace' })
        var ebfSoulSteel = Item.exists('malum:soul_stained_steel_ingot') ? 'malum:soul_stained_steel_ingot' : 'oritech:adamant_ingot'
        var ebfCursedIngot = Item.exists('goety:cursed_ingot') ? 'goety:cursed_ingot' : 'minecraft:blast_furnace'
        var ebfArtExp1 = Item.exists('l2artifacts:artifact_experience_1') ? 'l2artifacts:artifact_experience_1' : 'minecraft:blast_furnace'
        event.shaped('modern_industrialization:electric_blast_furnace', [
            'CSC',
            'AHK',
            'CEC'
        ], {
            C: 'modern_industrialization:cupronickel_wire_magnetic',
            S: ebfSoulSteel,
            A: ebfCursedIngot,
            H: 'modern_industrialization:basic_machine_hull',
            K: 'oritech:machine_core_2',
            E: ebfArtExp1
        }).id('cmnh:mi_oritech/electric_blast_furnace_craft')

        var ebfAsblInputs = [
            { item: 'modern_industrialization:basic_machine_hull', amount: 1 },
            { item: 'modern_industrialization:cupronickel_wire_magnetic', amount: 4 },
            { item: 'oritech:adamant_ingot', amount: 2 },
            { item: 'oritech:machine_core_2', amount: 2 }
        ]
        if (Item.exists('malum:soul_stained_steel_ingot')) {
            ebfAsblInputs.push({ item: 'malum:soul_stained_steel_ingot', amount: 2 })
        }
        if (Item.exists('goety:cursed_ingot')) {
            ebfAsblInputs.push({ item: 'goety:cursed_ingot', amount: 2 })
        }
        if (Item.exists('l2artifacts:artifact_experience_1')) {
            ebfAsblInputs.push({ item: 'l2artifacts:artifact_experience_1', amount: 2 })
        }
        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: ebfAsblInputs,
            item_outputs: [{ item: 'modern_industrialization:electric_blast_furnace', amount: 1 }]
        }).id('cmnh:mi_oritech/electric_blast_furnace_asbl')

        event.remove({ output: 'modern_industrialization:assembler' })
        event.shaped('modern_industrialization:assembler', [
            'RAR',
            'OHO',
            'CKC'
        ], {
            R: 'modern_industrialization:robot_arm',
            A: 'modern_industrialization:analog_circuit',
            O: 'oritech:assembler_block',
            H: 'modern_industrialization:basic_machine_hull',
            C: 'modern_industrialization:conveyor',
            K: 'oritech:motor'
        }).id('cmnh:mi_oritech/mi_assembler_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:basic_machine_hull', amount: 1 },
                { item: 'modern_industrialization:robot_arm', amount: 2 },
                { item: 'modern_industrialization:conveyor', amount: 2 },
                { item: 'modern_industrialization:analog_circuit', amount: 2 },
                { item: 'oritech:assembler_block', amount: 1 }
            ],
            item_outputs: [{ item: 'modern_industrialization:assembler', amount: 1 }]
        }).id('cmnh:mi_oritech/mi_assembler_asbl')

        // ──────────────────────────────────────────────────────────────────
        // Stage 3: MI 电高炉炼铝 → 解锁奥瑞中阶（3阶核心、离心机、激光臂、奥瑞处理单元）
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:machine_core_3' })
        event.shaped('oritech:machine_core_3', [
            'ACA',
            'KRK',
            'ACA'
        ], {
            A: 'modern_industrialization:aluminum_plate',
            C: 'oritech:carbon_fibre_strands',
            K: 'modern_industrialization:analog_circuit',
            R: 'minecraft:redstone_block'
        }).id('cmnh:mi_oritech/machine_core_3')

        event.remove({ id: 'oritech:assembler/processingunit' })
        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { tag: 'c:plates/plastic' },
                { tag: 'c:carbon_fibre' },
                { tag: 'c:ingots/electrum' },
                { item: 'modern_industrialization:analog_circuit' }
            ],
            results: [{ id: 'oritech:processing_unit', count: 1 }],
            time: 140
        }).id('cmnh:mi_oritech/oritech_processing_unit')

        event.remove({ output: 'oritech:centrifuge_block' })
        event.shaped('oritech:centrifuge_block', [
            'AKA',
            'MUM',
            'AGA'
        ], {
            A: 'modern_industrialization:aluminum_plate',
            K: 'modern_industrialization:analog_circuit',
            M: 'oritech:motor',
            U: 'modern_industrialization:basic_machine_hull',
            G: 'minecraft:glass_bottle'
        }).id('cmnh:mi_oritech/centrifuge_block')

        event.remove({ output: 'oritech:laser_arm_block' })
        event.shaped('oritech:laser_arm_block', [
            'AEA',
            'CLM',
            'AHA'
        ], {
            A: 'modern_industrialization:aluminum_plate',
            E: '#c:ingots/electrum',
            C: 'oritech:carbon_fibre_strands',
            L: 'oritech:enderic_lens',
            M: 'oritech:motor',
            H: 'modern_industrialization:basic_machine_hull'
        }).id('cmnh:mi_oritech/laser_arm_block')

        // ──────────────────────────────────────────────────────────────────
        // Stage 4: 奥瑞中阶（通量晶体 + 硅片 + 奥瑞处理单元 + 3阶核心）→ 解锁 MI MV 高级时代
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'modern_industrialization:electronic_circuit' })
        event.shaped('modern_industrialization:electronic_circuit', [
            'ACA',
            'PBP',
            'TST'
        ], {
            A: 'modern_industrialization:analog_circuit',
            C: 'modern_industrialization:capacitor',
            P: 'oritech:processing_unit',
            B: 'modern_industrialization:electronic_circuit_board',
            T: 'modern_industrialization:transistor',
            S: 'oritech:silicon_wafer'
        }).id('cmnh:mi_oritech/electronic_circuit_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 16,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:electronic_circuit_board', amount: 1 },
                { item: 'modern_industrialization:analog_circuit', amount: 2 },
                { item: 'modern_industrialization:diode', amount: 2 },
                { item: 'modern_industrialization:transistor', amount: 2 },
                { item: 'oritech:processing_unit', amount: 1 },
                { item: 'oritech:silicon_wafer', amount: 1 }
            ],
            item_outputs: [{ item: 'modern_industrialization:electronic_circuit', amount: 1 }]
        }).id('cmnh:mi_oritech/electronic_circuit_asbl')

        event.remove({ output: 'modern_industrialization:advanced_machine_hull' })
        event.shaped('modern_industrialization:advanced_machine_hull', [
            'FKF',
            'ECE',
            'PBP'
        ], {
            F: 'oritech:fluxite',
            K: 'oritech:machine_core_3',
            E: 'modern_industrialization:electronic_circuit',
            C: 'modern_industrialization:advanced_machine_casing',
            P: 'modern_industrialization:electrum_cable',
            B: 'modern_industrialization:silicon_battery'
        }).id('cmnh:mi_oritech/advanced_machine_hull_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 16,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:advanced_machine_casing', amount: 1 },
                { item: 'modern_industrialization:electronic_circuit', amount: 2 },
                { item: 'modern_industrialization:electrum_cable', amount: 2 },
                { item: 'modern_industrialization:silicon_battery', amount: 1 },
                { item: 'oritech:fluxite', amount: 2 },
                { item: 'oritech:machine_core_3', amount: 2 }
            ],
            item_outputs: [{ item: 'modern_industrialization:advanced_machine_hull', amount: 1 }]
        }).id('cmnh:mi_oritech/advanced_machine_hull_asbl')

        // ──────────────────────────────────────────────────────────────────
        // Stage 5: MI MV/HV（不锈钢 / 数字电路 / 钛）↔ 奥瑞高阶（原子锻炉 / 坚钢 / 5阶核心 / 核反应堆）
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:atomic_forge_block' })
        event.shaped('oritech:atomic_forge_block', [
            'DFD',
            'ECE',
            'SRS'
        ], {
            D: 'oritech:duratium_ingot',
            F: 'oritech:flux_gate',
            E: 'modern_industrialization:electronic_circuit',
            C: 'modern_industrialization:clean_stainless_steel_machine_casing',
            S: 'oritech:enderic_compound',
            R: 'modern_industrialization:advanced_machine_hull'
        }).id('cmnh:mi_oritech/atomic_forge_block')

        event.remove({ output: 'oritech:machine_core_5' })
        event.shaped('oritech:machine_core_5', [
            'SAS',
            'DCD',
            'SAS'
        ], {
            S: 'modern_industrialization:stainless_steel_plate',
            A: 'oritech:adamant_ingot',
            D: 'modern_industrialization:digital_circuit',
            C: 'oritech:advanced_computing_engine'
        }).id('cmnh:mi_oritech/machine_core_5')

        event.remove({ output: 'modern_industrialization:turbo_machine_hull' })
        event.shaped('modern_industrialization:turbo_machine_hull', [
            'DFD',
            'ECE',
            'PBP'
        ], {
            D: 'oritech:duratium_ingot',
            F: 'oritech:flux_gate',
            E: 'modern_industrialization:digital_circuit',
            C: 'modern_industrialization:turbo_machine_casing',
            P: 'modern_industrialization:aluminum_cable',
            B: 'modern_industrialization:sodium_battery'
        }).id('cmnh:mi_oritech/turbo_machine_hull_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 32,
            duration: 240,
            item_inputs: [
                { item: 'modern_industrialization:turbo_machine_casing', amount: 1 },
                { item: 'modern_industrialization:digital_circuit', amount: 2 },
                { item: 'modern_industrialization:aluminum_cable', amount: 2 },
                { item: 'modern_industrialization:sodium_battery', amount: 1 },
                { item: 'oritech:duratium_ingot', amount: 2 },
                { item: 'oritech:flux_gate', amount: 2 }
            ],
            item_outputs: [{ item: 'modern_industrialization:turbo_machine_hull', amount: 1 }]
        }).id('cmnh:mi_oritech/turbo_machine_hull_asbl')

        // 硬卡 3A（高中 · 核反应堆控制器）：接入 Alex 的洞穴毒化铀晶 + 诡厄巫法黑暗金属锭（防辐射装甲）+ III 阶星穹秘境古遗物经验
        event.remove({ output: 'oritech:reactor_controller' })
        event.shaped('oritech:reactor_controller', [
            'UKG',
            'DHD',
            'EFE'
        ], {
            U: Item.exists('alexscaves:uranium') ? 'alexscaves:uranium' : 'modern_industrialization:titanium_plate',
            G: Item.exists('goety:dark_ingot') ? 'goety:dark_ingot' : 'modern_industrialization:titanium_plate',
            K: 'oritech:machine_core_5',
            D: 'modern_industrialization:digital_circuit',
            H: 'modern_industrialization:turbo_machine_hull',
            E: Item.exists('l2artifacts:artifact_experience_3') ? 'l2artifacts:artifact_experience_3' : 'modern_industrialization:titanium_plate',
            F: 'oritech:flux_gate'
        }).id('cmnh:mi_oritech/reactor_controller')

        // ──────────────────────────────────────────────────────────────────
        // Stage 6: 奥瑞终阶（充能合金 / 超导体 / 普罗米修斯锭 / 7阶核心）↔ MI EV 与量子时代
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'modern_industrialization:highly_advanced_machine_hull' })
        event.shaped('modern_industrialization:highly_advanced_machine_hull', [
            'ESE',
            'UCU',
            'PBP'
        ], {
            E: 'oritech:energite_ingot',
            S: 'oritech:superconductor',
            U: 'modern_industrialization:processing_unit',
            C: 'modern_industrialization:highly_advanced_machine_casing',
            P: 'modern_industrialization:annealed_copper_cable',
            B: 'modern_industrialization:cadmium_battery'
        }).id('cmnh:mi_oritech/highly_advanced_machine_hull_craft')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 64,
            duration: 280,
            item_inputs: [
                { item: 'modern_industrialization:highly_advanced_machine_casing', amount: 1 },
                { item: 'modern_industrialization:processing_unit', amount: 2 },
                { item: 'modern_industrialization:annealed_copper_cable', amount: 2 },
                { item: 'modern_industrialization:cadmium_battery', amount: 1 },
                { item: 'oritech:energite_ingot', amount: 2 },
                { item: 'oritech:superconductor', amount: 2 }
            ],
            item_outputs: [{ item: 'modern_industrialization:highly_advanced_machine_hull', amount: 1 }]
        }).id('cmnh:mi_oritech/highly_advanced_machine_hull_asbl')

        event.remove({ output: 'oritech:machine_core_7' })
        event.shaped('oritech:machine_core_7', [
            'IPI',
            'USU',
            'IPI'
        ], {
            I: 'modern_industrialization:iridium_plate',
            P: 'oritech:prometheum_ingot',
            U: 'modern_industrialization:processing_unit',
            S: 'oritech:superconductor'
        }).id('cmnh:mi_oritech/machine_core_7')

        // 硬卡 3B（高中→大学 · 迈入 MI 量子机械）：接入原始洞穴「地质碎片」+ 铁魔法「秘银锭」+ 灵灾「恶念白镴锭」+ IV 阶「古遗物经验-传奇级」
        // 注：MI 量子电路本身不依赖量子机械框架，因此与终焉秘钥（V 阶）严格无环
        event.remove({ output: 'modern_industrialization:quantum_machine_hull' })
        var qHasTectonic = Item.exists('alexscaves:tectonic_shard')
        var qHasMithril = Item.exists('irons_spellbooks:mithril_ingot')
        var qHasPewter = Item.exists('malum:malignant_pewter_ingot')
        var qHasArtExp4 = Item.exists('l2artifacts:artifact_experience_4')
        event.shaped('modern_industrialization:quantum_machine_hull', [
            'TKM',
            'QCQ',
            'PBE'
        ], {
            T: qHasTectonic ? 'alexscaves:tectonic_shard' : 'oritech:prometheum_ingot',
            K: 'oritech:machine_core_7',
            M: qHasMithril ? 'irons_spellbooks:mithril_ingot' : 'oritech:prometheum_ingot',
            Q: 'modern_industrialization:quantum_circuit',
            C: 'modern_industrialization:quantum_machine_casing',
            P: qHasPewter ? 'malum:malignant_pewter_ingot' : 'modern_industrialization:superconductor_cable',
            B: 'modern_industrialization:plutonium_battery',
            E: qHasArtExp4 ? 'l2artifacts:artifact_experience_4' : 'modern_industrialization:superconductor_cable'
        }).id('cmnh:mi_oritech/quantum_machine_hull_craft')

        var qHullAsblInputs = [
            { item: 'modern_industrialization:quantum_machine_casing', amount: 1 },
            { item: 'modern_industrialization:quantum_circuit', amount: 2 },
            { item: 'modern_industrialization:superconductor_cable', amount: 2 },
            { item: 'modern_industrialization:plutonium_battery', amount: 1 },
            { item: 'oritech:prometheum_ingot', amount: 2 },
            { item: 'oritech:machine_core_7', amount: 2 }
        ]
        if (qHasTectonic) qHullAsblInputs.push({ item: 'alexscaves:tectonic_shard', amount: 1 })
        if (qHasMithril) qHullAsblInputs.push({ item: 'irons_spellbooks:mithril_ingot', amount: 2 })
        if (qHasPewter) qHullAsblInputs.push({ item: 'malum:malignant_pewter_ingot', amount: 2 })
        if (qHasArtExp4) qHullAsblInputs.push({ item: 'l2artifacts:artifact_experience_4', amount: 2 })
        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 128,
            duration: 320,
            item_inputs: qHullAsblInputs,
            item_outputs: [{ item: 'modern_industrialization:quantum_machine_hull', amount: 1 }]
        }).id('cmnh:mi_oritech/quantum_machine_hull_asbl')
    })
})()
