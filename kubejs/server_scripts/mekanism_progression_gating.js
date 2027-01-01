// 通用机械（Mekanism）前/后期分级解锁脚本（v0.2.0 七阶汇流版）
// 前期：实用小物件（纸箱、配置工具、复合工具护甲、私人箱桶、基础管道线缆）+ 小学毕业后解锁入门冶金灌注机
// 后期：打通奥术 ME 与高中石化/生物双线及七阶汇流后，逐级解锁钢质机壳、高级/精英/终极控制电路、数字型采矿机与核电反物质线

ServerEvents.recipes(function (event) {
    if (!Platform.isLoaded('mekanism')) return

    // ─────────────────────────────────────────────────────────────
    // A. 前期实用便利与入门冶金灌注机收口（对齐小学炼钢 + 精密构件）
    // ─────────────────────────────────────────────────────────────
    if (Item.exists('create:cardboard')) {
        event.shaped('mekanism:cardboard_box', ['CC', 'CC'], {
            C: 'create:cardboard'
        }).id('cmnh:mekanism/cardboard_box_from_create')
    }

    // 移除 Oritech 原子锻炉直出基础控制电路的跨模组绕过途径
    event.remove({ id: 'oritech:atomicforge/compat/mekanism/basic_control_circuit' })

    event.remove({ id: 'mekanism:metallurgic_infuser' })
    event.remove({ output: 'mekanism:metallurgic_infuser' })
    event.shaped('mekanism:metallurgic_infuser', [
        'IFI',
        'RCR',
        'OAO'
    ], {
        I: '#c:ingots/iron',
        F: 'minecraft:furnace',
        R: 'minecraft:redstone',
        C: 'tfmg:steel_casing',
        O: '#c:ingots/osmium',
        A: 'create:precision_mechanism'
    }).id('cmnh:mekanism/metallurgic_infuser')

    // ─────────────────────────────────────────────────────────────
    // B. 后期第一把锁（初中奥术 ME + 气动 PCB + 逻辑处理器 + 奥瑞坚金）：
    //    钢质机壳、高级控制电路与原版不吃钢机壳的正式机器/发电机
    // ─────────────────────────────────────────────────────────────
    var MEK_ARCANE_CABLE = Platform.isLoaded('arcanegrid')
        ? 'arcanegrid:arcane_smart_cable'
        : 'ae2:fluix_smart_cable'

    event.remove({ id: 'mekanism:steel_casing' })
    event.remove({ output: 'mekanism:steel_casing' })
    event.shaped('mekanism:steel_casing', [
        'PKP',
        'OCO',
        'ALA'
    ], {
        P: 'pneumaticcraft:printed_circuit_board',
        K: MEK_ARCANE_CABLE,
        O: '#c:ingots/osmium',
        C: 'tfmg:steel_casing',
        A: 'oritech:adamant_ingot',
        L: 'ae2:logic_processor'
    }).id('cmnh:mekanism/steel_casing')

    event.remove({ id: 'mekanism:control_circuit/advanced' })
    event.remove({ id: 'mekanism:control_circuit/infused_advanced' })
    event.remove({ id: 'oritech:atomicforge/compat/mekanism/advanced_control_circuit' })
    event.remove({ output: 'mekanism:advanced_control_circuit' })
    event.shaped('mekanism:advanced_control_circuit', [
        ' E ',
        'ABA',
        ' L '
    ], {
        E: 'pneumaticcraft:printed_circuit_board',
        A: 'mekanism:alloy_infused',
        B: 'mekanism:basic_control_circuit',
        L: 'ae2:logic_processor'
    }).id('cmnh:mekanism/advanced_control_circuit')

    event.remove({ id: 'mekanism:electrolytic_separator' })
    event.shaped('mekanism:electrolytic_separator', [
        'ICI',
        'A#A',
        'IXI'
    ], {
        I: '#c:ingots/iron',
        C: 'mekanism:advanced_control_circuit',
        A: '#mekanism:alloys/infused',
        '#': 'mekanism:electrolytic_core',
        X: 'mekanism:steel_casing'
    }).id('cmnh:mekanism/electrolytic_separator')

    event.remove({ id: 'mekanism:chemical_oxidizer' })
    event.custom({
        type: 'mekanism:mek_data',
        category: 'misc',
        pattern: [
            'ACA',
            'PXT',
            'ACA'
        ],
        key: {
            A: { tag: 'mekanism:alloys/infused' },
            C: { item: 'mekanism:advanced_control_circuit' },
            P: { tag: 'mekanism:personal_storage' },
            X: { item: 'mekanism:steel_casing' },
            T: { item: 'mekanism:basic_chemical_tank' }
        },
        result: {
            count: 1,
            id: 'mekanism:chemical_oxidizer'
        }
    }).id('cmnh:mekanism/chemical_oxidizer')

    event.remove({ id: 'mekanism:rotary_condensentrator' })
    event.custom({
        type: 'mekanism:mek_data',
        category: 'misc',
        pattern: [
            'GCG',
            'TXF',
            'GCG'
        ],
        key: {
            G: { tag: 'c:glass_blocks/cheap' },
            C: { item: 'mekanism:advanced_control_circuit' },
            T: { item: 'mekanism:basic_chemical_tank' },
            X: { item: 'mekanism:steel_casing' },
            F: { item: 'mekanism:basic_fluid_tank' }
        },
        result: {
            count: 1,
            id: 'mekanism:rotary_condensentrator'
        }
    }).id('cmnh:mekanism/rotary_condensentrator')

    if (Platform.isLoaded('mekanismgenerators')) {
        event.remove({ id: 'mekanismgenerators:generator/wind' })
        event.custom({
            type: 'mekanism:mek_data',
            category: 'misc',
            pattern: [
                ' O ',
                'OXO',
                'ECE'
            ],
            key: {
                O: { tag: 'c:ingots/osmium' },
                X: { item: 'mekanism:steel_casing' },
                E: { item: 'mekanism:energy_tablet' },
                C: { item: 'mekanism:advanced_control_circuit' }
            },
            result: {
                count: 1,
                id: 'mekanismgenerators:wind_generator'
            }
        }).id('cmnh:mekanismgenerators/wind_generator')

        event.remove({ id: 'mekanismgenerators:generator/solar' })
        event.shaped('mekanismgenerators:solar_generator', [
            'PPP',
            'AXA',
            'OEO'
        ], {
            P: 'mekanismgenerators:solar_panel',
            A: '#mekanism:alloys/infused',
            X: 'mekanism:steel_casing',
            O: '#c:ingots/osmium',
            E: 'mekanism:energy_tablet'
        }).id('cmnh:mekanismgenerators/solar_generator')

        event.remove({ id: 'mekanismgenerators:generator/bio' })
        event.shaped('mekanismgenerators:bio_generator', [
            'RAR',
            'BCB',
            'IXI'
        ], {
            R: 'minecraft:redstone',
            A: '#mekanism:alloys/infused',
            B: '#c:fuels/bio',
            C: 'mekanism:advanced_control_circuit',
            I: '#c:ingots/iron',
            X: 'mekanism:steel_casing'
        }).id('cmnh:mekanismgenerators/bio_generator')
    }

    // ─────────────────────────────────────────────────────────────
    // C. 后期第二把锁（高中中阶 · 奥瑞处理单元与坚钢时代）：
    //    精英控制电路与数字型采矿机
    // ─────────────────────────────────────────────────────────────
    event.remove({ id: 'mekanism:control_circuit/elite' })
    event.remove({ id: 'mekanism:control_circuit/infused_elite' })
    event.remove({ id: 'oritech:atomicforge/compat/mekanism/elite_control_circuit' })
    event.remove({ output: 'mekanism:elite_control_circuit' })
    event.shaped('mekanism:elite_control_circuit', [
        ' D ',
        'ABA',
        ' L '
    ], {
        D: 'oritech:processing_unit',
        A: 'mekanism:alloy_reinforced',
        B: 'mekanism:advanced_control_circuit',
        L: 'ae2:calculation_processor'
    }).id('cmnh:mekanism/elite_control_circuit')

    event.remove({ id: 'mekanism:digital_miner' })
    event.custom({
        type: 'mekanism:mek_data',
        category: 'misc',
        pattern: [
            'ACA',
            'PRP',
            'TXT'
        ],
        key: {
            A: { tag: 'mekanism:alloys/atomic' },
            C: { item: 'mekanism:elite_control_circuit' },
            P: { item: 'oritech:duratium_ingot' },
            R: { item: 'mekanism:robit' },
            T: { item: 'mekanism:teleportation_core' },
            X: { item: 'mekanism:steel_casing' }
        },
        result: {
            count: 1,
            id: 'mekanism:digital_miner'
        }
    }).id('cmnh:mekanism/digital_miner')

    // ─────────────────────────────────────────────────────────────
    // D. 后期第三把锁（高中终点 · 七阶汇流量子电路）：终极控制电路
    // ─────────────────────────────────────────────────────────────
    event.remove({ id: 'mekanism:control_circuit/ultimate' })
    event.remove({ id: 'mekanism:control_circuit/infused_ultimate' })
    event.remove({ id: 'oritech:atomicforge/compat/mekanism/ultimate_control_circuit' })
    event.remove({ output: 'mekanism:ultimate_control_circuit' })
    event.shaped('mekanism:ultimate_control_circuit', [
        ' Q ',
        'ABA',
        ' L '
    ], {
        Q: 'kubejs:quantum_circuit',
        A: 'mekanism:alloy_atomic',
        B: 'mekanism:elite_control_circuit',
        L: 'ae2:engineering_processor'
    }).id('cmnh:mekanism/ultimate_control_circuit')
})
