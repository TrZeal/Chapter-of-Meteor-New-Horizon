// KubeJS 7 / NeoForge 1.21.1
// v0.2.0 2222 七阶汇流工业主线 + 魔导印制件 + 跨阶段旁路收口
// 严格 DAG 无环结构：
//   小学：四路炼钢任选 + 余烬曙光石 → 奥瑞一阶核心（全员共同里程碑）
//   初中：六路准备五项维持 + 气动 PCB + 末影接口电容/导管（禁用 ME 导管旁路）→ 奥术 ME
//   高中：三阶/四阶 → 五/六阶石化（TFMG）与生物（工业先锋）任选单线独立起步
//        → 七阶核心汇流交付（石化石脑油 + 生物高级框架 + 末影八倍电容 + 星际导航晶圆）
//        → 量子电路（×4，不逐批消耗魔导印制件）+ 魔导印制矩阵（AA 强化钻石水晶 + 液态经验）→ 量子机壳

(function () {
    if (!Platform.isLoaded('oritech')) return

    ServerEvents.recipes(function (event) {
        // ──────────────────────────────────────────────────────────────────
        // 0. 跨阶段跳关旁路收口（保留合法自动化，只封堵直接越阶捷径）
        // ──────────────────────────────────────────────────────────────────
        ;[
            'oritech:crafting/alloy/steel',
            'oritech:mixing/compat/create/steel',
            'oritech:compat/enderio/alloy/steel',
            'oritech:crafting/alloy/adamant',
            'oritech:crafting/alloy/electrum',
            // 禁用末影接口 AE2 ME 导管，避免跳过奥术 ME 线缆体系（保留普通物品/流体/能量/红石/Mek 导管）
            'enderio:ae_glass_cable',
            'enderio:ae_covered_cable',
            'enderio:ae_covered_dense_cable'
        ].forEach(function (rid) {
            event.remove({ id: rid })
        })

        // 奥瑞熔炼炉炼钢改为消耗焦炭，避免绕过炼焦工艺
        event.remove({ id: 'oritech:foundry/alloy/steel' })
        event.custom({
            type: 'oritech:foundry',
            ingredients: [
                { tag: 'c:ingots/iron' },
                { tag: 'c:coal_coke' }
            ],
            results: [{ id: 'oritech:steel_ingot', count: 1 }],
            time: 40
        }).id('cmnh:v020/foundry_steel_coke')

        // 收紧 Ad Astra 电子高炉（原版仅吃铁板+红石即可直出钢锭），改为钢时代后制作
        if (Platform.isLoaded('ad_astra') && Item.exists('ad_astra:etrionic_blast_furnace')) {
            event.remove({ id: 'ad_astra:etrionic_blast_furnace' })
            event.shaped('ad_astra:etrionic_blast_furnace', [
                'SPS',
                'RCR',
                'SFS'
            ], {
                S: '#c:plates/steel',
                P: 'create:precision_mechanism',
                R: 'minecraft:redstone_block',
                C: 'tfmg:steel_casing',
                F: 'minecraft:blast_furnace'
            }).id('cmnh:v020/ad_astra_etrionic_blast_furnace')
        }

        // 收紧工业先锋矿物/流体激光底座至奥瑞五阶后，防止高中早期直接空手拉后期矿
        if (Platform.isLoaded('industrialforegoing')) {
            if (Item.exists('industrialforegoing:ore_laser_base')) {
                event.remove({ id: 'industrialforegoing:ore_laser_base' })
                event.shaped('industrialforegoing:ore_laser_base', [
                    'PCP',
                    'KMK',
                    'DRD'
                ], {
                    P: 'industrialforegoing:plastic',
                    C: 'oritech:machine_core_5',
                    K: 'enderio:double_layer_capacitor',
                    M: 'industrialforegoing:machine_frame_advanced',
                    D: 'minecraft:diamond_pickaxe',
                    R: 'minecraft:redstone_block'
                }).id('cmnh:v020/if_ore_laser_base')
            }
            if (Item.exists('industrialforegoing:fluid_laser_base')) {
                event.remove({ id: 'industrialforegoing:fluid_laser_base' })
                event.shaped('industrialforegoing:fluid_laser_base', [
                    'PCP',
                    'BMB',
                    'KDK'
                ], {
                    P: 'industrialforegoing:plastic',
                    C: 'oritech:machine_core_5',
                    B: 'minecraft:bucket',
                    M: 'industrialforegoing:machine_frame_advanced',
                    K: 'enderio:double_layer_capacitor',
                    D: 'minecraft:diamond'
                }).id('cmnh:v020/if_fluid_laser_base')
            }
        }

        // ──────────────────────────────────────────────────────────────────
        // 1. 小学共同里程碑：四路炼钢 + 余烬曙光石 → 奥瑞一阶核心与起步机器
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:machine_core_1' })
        event.shaped('oritech:machine_core_1', [
            'SDS',
            'ABA',
            'SDS'
        ], {
            S: '#c:ingots/steel',
            D: Item.exists('embers:dawnstone_ingot') ? 'embers:dawnstone_ingot' : 'create:brass_ingot',
            A: 'create:andesite_alloy',
            B: 'create:brass_casing'
        }).id('cmnh:v020/oritech_machine_core_1')

        event.remove({ output: 'oritech:magnetic_coil' })
        event.shaped('2x oritech:magnetic_coil', [
            'WNW',
            'NRN',
            'WNW'
        ], {
            W: 'immersiveengineering:wire_copper',
            N: '#c:ingots/nickel',
            R: 'immersiveengineering:stick_steel'
        }).id('cmnh:v020/magnetic_coil_craft')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'immersiveengineering:stick_steel' },
                { tag: 'c:ingots/nickel' },
                { tag: 'c:ingots/nickel' },
                { item: 'immersiveengineering:wire_copper' }
            ],
            results: [{ id: 'oritech:magnetic_coil', count: 6 }],
            time: 100
        }).id('cmnh:v020/magnetic_coil_assembler')

        event.remove({ output: 'oritech:motor' })
        event.shaped('oritech:motor', [
            'PCP',
            'SNS',
            'PCP'
        ], {
            P: '#c:plates/steel',
            C: 'oritech:magnetic_coil',
            S: 'immersiveengineering:stick_steel',
            N: '#c:ingots/nickel'
        }).id('cmnh:v020/motor_craft')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'immersiveengineering:stick_steel' },
                { tag: 'c:plates/steel' },
                { item: 'oritech:magnetic_coil' },
                { item: 'oritech:magnetic_coil' }
            ],
            results: [{ id: 'oritech:motor', count: 2 }],
            time: 120
        }).id('cmnh:v020/motor_assembler')

        event.remove({ output: 'oritech:basic_generator_block' })
        event.shaped('oritech:basic_generator_block', [
            'PWP',
            'MCM',
            'PFP'
        ], {
            P: '#c:plates/steel',
            W: 'immersiveengineering:wire_copper',
            M: 'oritech:motor',
            C: 'tfmg:steel_casing',
            F: 'minecraft:blast_furnace'
        }).id('cmnh:v020/basic_generator_block')

        event.remove({ output: 'oritech:foundry_block' })
        event.shaped('oritech:foundry_block', [
            'BMB',
            'GCG',
            'BFB'
        ], {
            B: 'create:brass_sheet',
            M: 'oritech:motor',
            G: '#c:plates/steel',
            C: 'tfmg:steel_casing',
            F: 'minecraft:cauldron'
        }).id('cmnh:v020/foundry_block')

        event.remove({ output: 'oritech:assembler_block' })
        event.shaped('oritech:assembler_block', [
            'AMA',
            'KCK',
            'PBP'
        ], {
            A: 'oritech:adamant_ingot',
            M: 'oritech:motor',
            K: 'create:precision_mechanism',
            C: 'tfmg:steel_casing',
            P: '#c:plates/steel',
            B: 'minecraft:crafter'
        }).id('cmnh:v020/assembler_block')

        // 二阶机器核心：移除铜/铁围青金石的早钢前跳阶直出，严格衔接一阶核心 + 坚金/琥珀金 + 精密构件
        event.remove({ id: 'oritech:crafting/core2' })
        event.remove({ id: 'oritech:crafting/core2alt' })
        event.remove({ output: 'oritech:machine_core_2' })
        event.shaped('oritech:machine_core_2', [
            'EAE',
            'PCP',
            'EAE'
        ], {
            E: '#c:ingots/electrum',
            A: 'oritech:adamant_ingot',
            P: 'create:precision_mechanism',
            C: 'oritech:machine_core_1'
        }).id('cmnh:v020/oritech_machine_core_2')

        // ──────────────────────────────────────────────────────────────────
        // 2. 高中前半：奥瑞三阶 / 四阶（气动 PCB + 末影接口合金 + 奥术 ME 实物前置 + 原子锻炉）
        // ──────────────────────────────────────────────────────────────────
        var ARCANE_CABLE = Platform.isLoaded('arcanegrid')
            ? 'arcanegrid:arcane_smart_cable'
            : 'ae2:fluix_smart_cable'

        event.remove({ output: 'oritech:machine_core_3' })
        event.shaped('oritech:machine_core_3', [
            'ACA',
            'KPK',
            'ACA'
        ], {
            A: 'oritech:adamant_ingot',
            C: 'oritech:machine_core_2',
            K: 'pneumaticcraft:printed_circuit_board',
            P: 'create:precision_mechanism'
        }).id('cmnh:v020/oritech_machine_core_3')

        // 四阶机器核心：移除镀层直出跳阶，严格承接三阶核心 + 气动 PCB + 末影充能合金 + AE 运算处理器 + 奥术智能线缆
        event.remove({ id: 'oritech:crafting/core4' })
        event.remove({ output: 'oritech:machine_core_4' })
        event.shaped('oritech:machine_core_4', [
            'EKE',
            'PCP',
            'ADA'
        ], {
            E: 'enderio:energetic_alloy_ingot',
            K: ARCANE_CABLE,
            P: 'pneumaticcraft:printed_circuit_board',
            C: 'oritech:machine_core_3',
            A: 'ae2:calculation_processor',
            D: 'oritech:enderic_compound'
        }).id('cmnh:v020/oritech_machine_core_4')

        event.remove({ id: 'oritech:assembler/processingunit' })
        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { tag: 'c:plates/plastic' },
                { tag: 'c:carbon_fibre' },
                { tag: 'c:ingots/electrum' },
                { item: 'pneumaticcraft:printed_circuit_board' }
            ],
            results: [{ id: 'oritech:processing_unit', count: 1 }],
            time: 140
        }).id('cmnh:v020/oritech_processing_unit')

        event.remove({ output: 'oritech:centrifuge_block' })
        event.shaped('oritech:centrifuge_block', [
            'AKA',
            'MUM',
            'AGA'
        ], {
            A: '#c:plates/aluminum',
            K: 'create:precision_mechanism',
            M: 'oritech:motor',
            U: 'tfmg:steel_casing',
            G: 'minecraft:glass_bottle'
        }).id('cmnh:v020/centrifuge_block')

        event.remove({ output: 'oritech:laser_arm_block' })
        event.shaped('oritech:laser_arm_block', [
            'AEA',
            'CLM',
            'AHA'
        ], {
            A: '#c:plates/aluminum',
            E: '#c:ingots/electrum',
            C: 'oritech:carbon_fibre_strands',
            L: 'oritech:enderic_lens',
            M: 'oritech:motor',
            H: 'tfmg:heavy_machinery_casing'
        }).id('cmnh:v020/laser_arm_block')

        // 原子锻炉（四阶关键设备，包含奥术 ME 实件，严格不反向依赖五阶核心或坚钢，确保四阶可建）
        event.remove({ output: 'oritech:atomic_forge_block' })
        event.shaped('oritech:atomic_forge_block', [
            'EFE',
            'PCP',
            'KSK'
        ], {
            E: 'enderio:energetic_alloy_ingot',
            F: 'oritech:flux_gate',
            P: 'pneumaticcraft:printed_circuit_board',
            C: 'tfmg:heavy_machinery_casing',
            K: ARCANE_CABLE,
            S: 'ae2:engineering_processor'
        }).id('cmnh:v020/atomic_forge_block')

        // ──────────────────────────────────────────────────────────────────
        // 3. 高中五阶双线独立起步（石化 TFMG vs 生物 工业先锋，二选一互不卡死）
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:machine_core_5' })

        // 路线 A（石化线 · 机械动力加热搅拌）：不吃任何工业先锋材料
        if (Platform.isLoaded('tfmg')) {
            event.custom({
                type: 'create:mixing',
                heat_requirement: 'heated',
                ingredients: [
                    { item: 'oritech:machine_core_4' },
                    { item: 'oritech:advanced_computing_engine' },
                    { item: 'oritech:adamant_ingot' },
                    { item: 'oritech:adamant_ingot' },
                    { item: 'oritech:processing_unit' },
                    { item: 'oritech:processing_unit' },
                    { item: 'tfmg:steel_mechanism' },
                    { type: 'neoforge:single', amount: 50, fluid: 'tfmg:naphtha' }
                ],
                results: [{ id: 'oritech:machine_core_5', count: 1 }]
            }).id('cmnh:v020/machine_core_5_petrochemical')
        }

        // 路线 B（生物工业线 · 工作台装配）：与石化线完全对称的共同成本，不吃任何 TFMG 石脑油或石油副产物
        if (Platform.isLoaded('industrialforegoing')) {
            event.shaped('oritech:machine_core_5', [
                ' PA',
                'CFM',
                'AP '
            ], {
                A: 'oritech:adamant_ingot',
                P: 'oritech:processing_unit',
                C: 'oritech:machine_core_4',
                F: 'industrialforegoing:machine_frame_advanced',
                M: 'oritech:advanced_computing_engine'
            }).id('cmnh:v020/machine_core_5_bioindustrial')
        }

        // 奥瑞核反应堆控制器（高中中后段，衔接灵魂绑定器之后的末影水晶 + 冒险硬卡材料）
        event.remove({ output: 'oritech:reactor_controller' })
        event.shaped('oritech:reactor_controller', [
            'UKG',
            'CHC',
            'EFE'
        ], {
            U: Item.exists('alexscaves:uranium') ? 'alexscaves:uranium' : 'oritech:duratium_ingot',
            G: Item.exists('goety:dark_ingot') ? 'goety:dark_ingot' : 'oritech:duratium_ingot',
            K: 'oritech:machine_core_5',
            C: 'enderio:ender_crystal',
            H: 'mekanism:steel_casing',
            E: Item.exists('l2artifacts:artifact_experience_3') ? 'l2artifacts:artifact_experience_3' : 'oritech:processing_unit',
            F: 'oritech:flux_gate'
        }).id('cmnh:v020/reactor_controller')

        // ──────────────────────────────────────────────────────────────────
        // 4. 高中六阶：移除跳过五阶的原生 core6 直出，改为由任意五阶核心升阶 + 魂染钢 2× 增产旁路
        // ──────────────────────────────────────────────────────────────────
        event.remove({ id: 'oritech:crafting/core6' })
        event.shaped('oritech:machine_core_6', [
            'DDD',
            'DCD',
            'DKD'
        ], {
            D: 'oritech:duratium_ingot',
            C: 'oritech:machine_core_5',
            K: 'oritech:dubios_container'
        }).id('cmnh:v020/oritech_machine_core_6')

        if (Item.exists('malum:soul_stained_steel_ingot')) {
            event.shaped('2x oritech:machine_core_6', [
                'DSD',
                'CMC',
                'DSD'
            ], {
                D: 'oritech:duratium_ingot',
                S: 'malum:soul_stained_steel_ingot',
                C: 'oritech:machine_core_5',
                M: 'enderio:double_layer_capacitor'
            }).id('cmnh:v020/machine_core_6_soul_bonus')
        }

        // ──────────────────────────────────────────────────────────────────
        // 5. 高中终点七阶汇流（强制汇流石化石脑油 + 工业先锋高级框架 + 末影八倍电容 + 航天星际导航片）
        // ──────────────────────────────────────────────────────────────────
        event.remove({ output: 'oritech:machine_core_7' })
        if (Platform.isLoaded('industrialforegoing') && Platform.isLoaded('tfmg')) {
            event.custom({
                type: 'industrialforegoing:dissolution_chamber',
                input: [
                    { item: 'oritech:machine_core_6' },
                    { item: 'oritech:prometheum_ingot' },
                    { item: 'oritech:superconductor' },
                    { item: 'enderio:octadic_capacitor' },
                    { item: 'industrialforegoing:machine_frame_advanced' },
                    { item: 'kubejs:stellar_navigation_wafer' }
                ],
                inputFluid: {
                    amount: 100,
                    fluid: 'tfmg:naphtha'
                },
                output: {
                    count: 1,
                    id: 'oritech:machine_core_7'
                },
                processingTime: 300
            }).id('cmnh:v020/machine_core_7_convergence')
        }

        // ──────────────────────────────────────────────────────────────────
        // 6. 魔导印制件（AA 强化钻石水晶 + 附魔工业液态经验）与全包统一量子电路/量子机壳
        // ──────────────────────────────────────────────────────────────────
        // 魔导印制件（4×）：不强制在奥术 ME 前搭建，主要用于量子机壳与高级计算引擎翻倍增产旁路
        if (
            Item.exists('kubejs:arcane_printed_matrix') &&
            Item.exists('actuallyadditions:empowered_diamatine_crystal')
        ) {
            event.custom({
                type: 'create:mixing',
                heat_requirement: 'heated',
                ingredients: [
                    { item: 'oritech:processing_unit' },
                    { item: 'actuallyadditions:empowered_diamatine_crystal' },
                    { type: 'neoforge:single', amount: 270, fluid: 'create_enchantment_industry:experience' }
                ],
                results: [{ id: 'kubejs:arcane_printed_matrix', count: 4 }]
            }).id('cmnh:v020/arcane_printed_matrix')

            // 魔导高产旁路（严格要求先由原子锻炉产出首件高级计算引擎，绝不绕过原子锻炉）：
            // 1× 高级计算引擎 + 1× 魔导印制件 + 2× 处理单元 + 2× 振金合金 + 2× 通量晶体 → 2× 高级计算引擎
            event.shaped('2x oritech:advanced_computing_engine', [
                'VAV',
                'PEP',
                'F F'
            ], {
                V: 'enderio:vibrant_alloy_ingot',
                A: 'kubejs:arcane_printed_matrix',
                P: 'oritech:processing_unit',
                E: 'oritech:advanced_computing_engine',
                F: 'oritech:fluxite'
            }).id('cmnh:v020/advanced_computing_engine_arcane_bonus')
        }

        // 全包统一量子电路（4×）：七阶核心 ×1 + 八倍电容 ×1 + AE2 工程处理器 ×2 + 超导体 ×1（不逐批消耗魔导印制件）
        if (Item.exists('kubejs:quantum_circuit')) {
            event.shaped('4x kubejs:quantum_circuit', [
                ' E ',
                'KCS',
                ' E '
            ], {
                E: 'ae2:engineering_processor',
                K: 'oritech:machine_core_7',
                C: 'enderio:octadic_capacitor',
                S: 'oritech:superconductor'
            }).id('cmnh:v020/quantum_circuit')
        }

        // 全包统一量子机壳（1×）：接入魔导印制矩阵、七阶核心、量子电路与四脉冒险硬卡材料
        if (Item.exists('kubejs:quantum_casing')) {
            event.shaped('kubejs:quantum_casing', [
                'TKM',
                'QCQ',
                'PAE'
            ], {
                T: Item.exists('alexscaves:tectonic_shard') ? 'alexscaves:tectonic_shard' : 'oritech:prometheum_ingot',
                K: 'oritech:machine_core_7',
                M: Item.exists('irons_spellbooks:mithril_ingot') ? 'irons_spellbooks:mithril_ingot' : 'oritech:prometheum_ingot',
                Q: 'kubejs:quantum_circuit',
                C: 'mekanism:induction_casing',
                P: Item.exists('malum:malignant_pewter_ingot') ? 'malum:malignant_pewter_ingot' : 'oritech:superconductor',
                A: 'kubejs:arcane_printed_matrix',
                E: Item.exists('l2artifacts:artifact_experience_4') ? 'l2artifacts:artifact_experience_4' : 'oritech:superconductor'
            }).id('cmnh:v020/quantum_casing')
        }
    })
})()
