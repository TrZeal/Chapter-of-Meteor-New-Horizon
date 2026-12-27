// 前期五大开荒路线综合玩法与配方脚本（支持 /reload 热重载）
// 涵盖：
//   1. 前期自制 MBD2 双小型多方块：星火原始窑 (cmnh:starfire_primitive_kiln) 与微光育苗箱 (cmnh:glimmer_nursery) 配方及铜灯联动
//   2. 星隙裂口 (cmnh:astral_frame + kubejs:astral_igniter → cmnh:astral_rift_portal) 点火/消散与 PortalTransform 专属投掷嬗变
//   3. 机械动力 × 现代工业化 (MI) 蒸汽期深度互通：冲压板/弯曲板、石磨出粉、动力锯切杆线、搅拌合金与冷法海带橡胶、序列装配高产 LV 模拟电路
//   4. 五脉魔法早期破冰反哺工业：植物魔法白雏菊点化耐火砖块与焦炭块、新生魔艺灌注室奥术渗碳炼钢
//   5. 空中厕所 (PoopSky) × 奶娃打工人抽象副线：高热值发酵沼气燃料砖与打工人奶娃手办随身急迫/迅捷激励

(function () {
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $ResourceKey = Java.loadClass('net.minecraft.resources.ResourceKey')
    var $Registries = Java.loadClass('net.minecraft.core.registries.Registries')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')
    var $Direction = Java.loadClass('net.minecraft.core.Direction')
    var $BlockStateProperties = Java.loadClass('net.minecraft.world.level.block.state.properties.BlockStateProperties')
    var $CommonHooks = Java.loadClass('net.neoforged.neoforge.common.CommonHooks')
    var $ItemEntity = Java.loadClass('net.minecraft.world.entity.item.ItemEntity')
    var $AABB = Java.loadClass('net.minecraft.world.phys.AABB')
    var $MobEffectInstance = Java.loadClass('net.minecraft.world.effect.MobEffectInstance')
    var $MobEffects = Java.loadClass('net.minecraft.world.effect.MobEffects')
    var $SoundEvents = Java.loadClass('net.minecraft.sounds.SoundEvents')
    var $SoundSource = Java.loadClass('net.minecraft.sounds.SoundSource')
    var $ParticleTypes = Java.loadClass('net.minecraft.core.particles.ParticleTypes')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $MBDMultiblockMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine')
    var $CuriosApi = Platform.isLoaded('curios')
        ? Java.loadClass('top.theillusivec4.curios.api.CuriosApi')
        : null

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    // ═══════════════════════════════════════════════════════════════
    // 零、Curios 原生护符栏标签绑定（支持 /reload 热重载）
    // ═══════════════════════════════════════════════════════════════
    ServerEvents.tags('item', function (event) {
        event.add('curios:charm', 'kubejs:naiwa_worker_figurine')
    })

    // ═══════════════════════════════════════════════════════════════
    // 一、全量合成、机器加工、跨模组互通与星隙嬗变配方
    // ═══════════════════════════════════════════════════════════════
    ServerEvents.recipes(function (event) {
        // ── 1. 前期新方块、新工具与两座前期 MBD2 控制器模组联动合成配方 ──
        // 星火原始窑控制器：机械动力安山合金 + MI 铜齿轮/青铜板/耐火粘土砖块 + 高炉/营火
        event.shaped('cmnh:starfire_primitive_kiln', [
            'AGA',
            'PFP',
            'BHB'
        ], {
            A: 'create:andesite_alloy',
            G: '#c:gears/copper',
            P: '#c:plates/bronze',
            F: 'minecraft:blast_furnace',
            B: 'modern_industrialization:fire_clay_bricks',
            H: 'minecraft:campfire'
        }).id('cmnh:early/starfire_primitive_kiln')

        // 微光育苗箱控制器：植物魔法活木 + 神秘农业下级精华/下级耕地 + 机械动力安山合金 + 铜灯/玻璃
        event.shaped('cmnh:glimmer_nursery', [
            'GLG',
            'WEW',
            'ASA'
        ], {
            G: '#c:glass_blocks',
            L: 'minecraft:copper_bulb',
            W: 'botania:livingwood_log',
            E: 'mysticalagriculture:inferium_essence',
            A: 'create:andesite_alloy',
            S: 'mysticalagriculture:inferium_farmland'
        }).id('cmnh:early/glimmer_nursery')

        // 星隙门框（每次合成 2 块）：新生魔艺魔源石/魔源宝石 + 植物魔法活石 + 神秘农业活化水晶碎片 + 金板
        event.shaped('2x cmnh:astral_frame', [
            'SPS',
            'CAC',
            'SLS'
        ], {
            S: 'ars_nouveau:sourcestone',
            P: '#c:plates/gold',
            C: 'mysticalagriculture:prosperity_shard',
            A: 'ars_nouveau:source_gem',
            L: 'botania:livingrock'
        }).id('cmnh:early/astral_frame')

        // 星火引隙针：魔源宝石 + 活化水晶碎片 + 金板 + MI 青铜杆 + 安山合金
        event.shaped('kubejs:astral_igniter', [
            ' CS',
            'RGC',
            'A  '
        ], {
            S: 'ars_nouveau:source_gem',
            C: 'mysticalagriculture:prosperity_shard',
            G: '#c:plates/gold',
            R: '#c:rods/bronze',
            A: 'create:andesite_alloy'
        }).id('cmnh:early/astral_igniter')

        if (Item.exists('simcreative:postdoc_certificate')) {
            event.remove({ output: 'simcreative:postdoc_certificate' })
        }

        // ── 1b. 青铜 → 钢铁 → LV 电力主线科技+魔法硬联动与前期产线锁死 ──
        var REMOVED_EARLY_MI_SHORTCUTS = [
            // 锁死 MI 原生耐火粘土粉手搓与蒸汽搅拌（前期走白雏菊/星火原始窑/星隙光幕，电动组装机解锁纯电产线）
            'modern_industrialization:materials/fire_clay_dust',
            'modern_industrialization:materials/mixer/fire_clay_dust',
            'modern_industrialization:materials/fire_clay/smelting/dust_to_ingot_smelting',
            'modern_industrialization:materials/fire_clay/smelting/dust_to_ingot_blasting',
            // 锁死早期合成油直混橡胶捷径（前期走机械动力冷法搅拌/星火原始窑/星隙光幕，保留石化橡胶与电动组装机产线）
            'modern_industrialization:materials/mixer/oil_to_rubber_sheet',
            // 锁死青铜机器外壳、蒸汽高炉、钢机器外壳的纯 MI 单机配方
            'modern_industrialization:steam_age/bronze/machine_casing_asbl',
            'modern_industrialization:assembler_generated/steam_age/bronze/machine_casing',
            'modern_industrialization:steam_age/fireclay/steam_blast_furnace',
            'modern_industrialization:steam_age/fireclay/packer/packer_steam_blast_furnace',
            'modern_industrialization:steam_age/steel/machine_casing_asbl',
            'modern_industrialization:assembler_generated/steam_age/steel/machine_casing',
            // 锁死模拟电路板与 LV 模拟电路工作台手搓（前期走机械动力机械手与序列装配，电动组装机解锁电动产线）
            'modern_industrialization:electric_age/circuit/craft/lv_circuit_board_asbl',
            'modern_industrialization:electric_age/circuit/craft/lv_circuit_asbl',
            'modern_industrialization:assembler_generated/electric_age/circuit/craft/lv_circuit',
            // 锁死 LV 基础机器机壳纯 MI 配方（绑定气动工艺压缩铁）
            'modern_industrialization:electric_age/hull/lv_machine_hull_asbl',
            'modern_industrialization:assembler_generated/electric_age/hull/lv_machine_hull'
        ]
        for (var rmi = 0; rmi < REMOVED_EARLY_MI_SHORTCUTS.length; rmi++) {
            event.remove({ id: REMOVED_EARLY_MI_SHORTCUTS[rmi] })
        }

        // 耐火粘土砖块 1→4 拆解为单块耐火粘土砖（方便白雏菊点化整块后随时拆散使用）
        event.shapeless('4x modern_industrialization:fire_clay_brick', [
            'modern_industrialization:fire_clay_bricks'
        ]).id('cmnh:hard_link/unpack_fire_clay_bricks')

        // ① 青铜机器外壳：4× 青铜板 + 1× 安山机壳 + 2× 齿轮 + 2× 青铜杆（机械动力 × MI 青铜结构联动）
        event.shaped('modern_industrialization:bronze_machine_casing', [
            'PCP',
            'RAR',
            'PCP'
        ], {
            P: '#c:plates/bronze',
            C: 'create:cogwheel',
            R: '#c:rods/bronze',
            A: 'create:andesite_casing'
        }).id('cmnh:hard_link/bronze_machine_casing')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 160,
            item_inputs: [
                { tag: 'c:plates/bronze', amount: 4 },
                { item: 'create:andesite_casing', amount: 1 },
                { item: 'create:cogwheel', amount: 2 },
                { tag: 'c:rods/bronze', amount: 2 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:bronze_machine_casing', amount: 1 }
            ]
        }).id('cmnh:hard_link/assembler_bronze_machine_casing')

        // ② 蒸汽高炉主控：4× 耐火粘土砖块 + 1× 青铜弯曲板 + 2× 机械动力铜制流体管道 + 1× 高炉 + 1× 机械动力铜机壳
        event.shaped('modern_industrialization:steam_blast_furnace', [
            'BCB',
            'PFP',
            'BKB'
        ], {
            B: 'modern_industrialization:fire_clay_bricks',
            C: 'modern_industrialization:bronze_curved_plate',
            P: 'create:fluid_pipe',
            F: 'minecraft:blast_furnace',
            K: 'create:copper_casing'
        }).id('cmnh:hard_link/steam_blast_furnace')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:fire_clay_bricks', amount: 4 },
                { item: 'modern_industrialization:bronze_curved_plate', amount: 1 },
                { item: 'create:fluid_pipe', amount: 2 },
                { item: 'minecraft:blast_furnace', amount: 1 },
                { item: 'create:copper_casing', amount: 1 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:steam_blast_furnace', amount: 1 }
            ]
        }).id('cmnh:hard_link/assembler_steam_blast_furnace')

        // ③ 钢机器外壳：4× 钢板 + 1× 钢齿轮 + 2× 黄铜板 + 1× 黄铜机壳 + 1× 钢弯曲板（机械动力黄铜精密机壳 × MI 钢铁重工）
        event.shaped('modern_industrialization:steel_machine_casing', [
            'PGP',
            'BHB',
            'PCP'
        ], {
            P: '#c:plates/steel',
            G: '#c:gears/steel',
            B: '#c:plates/brass',
            H: 'create:brass_casing',
            C: 'modern_industrialization:steel_curved_plate'
        }).id('cmnh:hard_link/steel_machine_casing')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 160,
            item_inputs: [
                { tag: 'c:plates/steel', amount: 4 },
                { tag: 'c:gears/steel', amount: 1 },
                { tag: 'c:plates/brass', amount: 2 },
                { item: 'create:brass_casing', amount: 1 },
                { item: 'modern_industrialization:steel_curved_plate', amount: 1 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:steel_machine_casing', amount: 1 }
            ]
        }).id('cmnh:hard_link/assembler_steel_machine_casing')

        // ④ LV 基础机器机壳：2× 气动工艺压缩铁锭 + 1× 模拟电路 + 2× 红石电池 + 1× 钢机器外壳 + 3× 锡线缆
        event.shaped('modern_industrialization:basic_machine_hull', [
            'PAP',
            'BCB',
            'ttt'
        ], {
            P: '#c:ingots/compressed_iron',
            A: 'modern_industrialization:analog_circuit',
            B: 'modern_industrialization:redstone_battery',
            C: 'modern_industrialization:steel_machine_casing',
            t: 'modern_industrialization:tin_cable'
        }).id('cmnh:hard_link/basic_machine_hull')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:analog_circuit', amount: 1 },
                { tag: 'c:ingots/compressed_iron', amount: 2 },
                { item: 'modern_industrialization:redstone_battery', amount: 2 },
                { item: 'modern_industrialization:steel_machine_casing', amount: 1 },
                { item: 'modern_industrialization:tin_cable', amount: 3 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:basic_machine_hull', amount: 1 }
            ]
        }).id('cmnh:hard_link/assembler_basic_machine_hull')

        // ⑤ 解锁 MI 电动组装机（8 EU/t）后开放的纯电批量产线：模拟电路、耐火粘土砖块与合成油橡胶片
        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 200,
            item_inputs: [
                { item: 'modern_industrialization:analog_circuit_board', amount: 1 },
                { item: 'create:electron_tube', amount: 1 },
                { item: 'modern_industrialization:inductor', amount: 1 },
                { item: 'modern_industrialization:resistor', amount: 2 },
                { item: 'modern_industrialization:capacitor', amount: 2 },
                { item: 'modern_industrialization:copper_wire', amount: 3 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:analog_circuit', amount: 2 }
            ]
        }).id('cmnh:hard_link/assembler_lv_circuit')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 100,
            item_inputs: [
                { item: 'minecraft:clay_ball', amount: 4 },
                { item: 'minecraft:brick', amount: 4 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:fire_clay_bricks', amount: 1 }
            ]
        }).id('cmnh:hard_link/assembler_fire_clay_bricks')

        event.custom({
            type: 'modern_industrialization:assembler',
            eu: 8,
            duration: 100,
            item_inputs: [
                { item: 'minecraft:paper', amount: 1 }
            ],
            fluid_inputs: [
                { fluid: 'modern_industrialization:synthetic_oil', amount: 100 }
            ],
            item_outputs: [
                { item: 'modern_industrialization:rubber_sheet', amount: 2 }
            ]
        }).id('cmnh:hard_link/assembler_oil_rubber_sheet')

        // 万机星穹锚点（每次合成 2 块，合两次凑齐四角）：金板 + MI 青铜齿轮 + 植物魔法活石 + 魔源宝石 + 机械动力安山机壳
        event.shaped('2x curvy_magic:wanji_portal_anchor', [
            'PGP',
            'LSL',
            'PCP'
        ], {
            P: '#c:plates/gold',
            G: '#c:gears/bronze',
            L: 'botania:livingrock',
            S: 'ars_nouveau:source_gem',
            C: 'create:andesite_casing'
        }).id('cmnh:early/wanji_portal_anchor')

        if (Platform.isLoaded('poopsky')) {
            // 发酵沼气燃料砖（热值 6400t/块）：粪便 + 干粪块 + MI 焦炭 + 下级精华 → 4 块
            event.shaped('4x kubejs:fermented_poop_briquette', [
                'PDP',
                'ECE',
                'PDP'
            ], {
                P: 'poopsky:poop',
                D: 'poopsky:dried_poop_block',
                E: 'mysticalagriculture:inferium_essence',
                C: 'modern_industrialization:coke'
            }).id('cmnh:early/fermented_poop_briquette')

            // 打工人奶娃手办（Curios 毕业级蒸汽过渡护符）：
            // 2× 金块 + 魔力钻石 + 魔源宝石块 + 万机星穹传送门大便 + MI LV 模拟电路 + 2× 初级精华 + 机械动力精密构件
            event.shaped('kubejs:naiwa_worker_figurine', [
                'GDG',
                'MPS',
                'ECE'
            ], {
                G: 'minecraft:gold_block',
                D: 'botania:mana_diamond',
                M: 'ars_nouveau:source_gem_block',
                P: 'poopsky:shit',
                S: 'modern_industrialization:analog_circuit',
                E: 'mysticalagriculture:prudentium_essence',
                C: 'create:precision_mechanism'
            }).id('cmnh:early/naiwa_figurine_poop')
        } else {
            event.shaped('kubejs:naiwa_worker_figurine', [
                'GDG',
                'MAS',
                'ECE'
            ], {
                G: 'minecraft:gold_block',
                D: 'botania:mana_diamond',
                M: 'ars_nouveau:source_gem_block',
                A: 'minecraft:golden_apple',
                S: 'modern_industrialization:analog_circuit',
                E: 'mysticalagriculture:prudentium_essence',
                C: 'create:precision_mechanism'
            }).id('cmnh:early/naiwa_figurine_clean')
        }

        // ── 2. 星火原始窑 (cmnh:starfire_primitive_kiln) 早期减负焖烧配方 ──
        function kiln() {
            return event.recipes.cmnh.starfire_primitive_kiln()
        }

        // 并联快烧焦炭（4 煤 + 1 炭火 → 4 焦炭 + 1 硫粉，10 秒一炉）
        kiln()
            .duration(200)
            .inputItems('4x minecraft:coal')
            .inputItems('#minecraft:coals')
            .outputItems('4x modern_industrialization:coke')
            .chance(0.5, function (b) { b.outputItems('modern_industrialization:sulfur_dust') })
            .id('cmnh:kiln/fast_coke')

        // 原木干馏（8 原木 + 1 炭火 → 10 木炭 + 2 焦炭，10 秒一炉）
        kiln()
            .duration(200)
            .inputItems('8x #minecraft:logs')
            .inputItems('#minecraft:coals')
            .outputItems('10x minecraft:charcoal')
            .outputItems('2x modern_industrialization:coke')
            .id('cmnh:kiln/log_pyrolysis')

        // 铜锡直炼青铜（免敲粉直出 4 块青铜锭，8 秒一炉）
        kiln()
            .duration(160)
            .inputItems('3x #c:ingots/copper')
            .inputItems('#c:ingots/tin')
            .inputItems('#minecraft:coals')
            .outputItems('4x modern_industrialization:bronze_ingot')
            .id('cmnh:kiln/direct_bronze_from_ingots')

        kiln()
            .duration(180)
            .inputItems('3x minecraft:raw_copper')
            .inputItems('modern_industrialization:raw_tin')
            .inputItems('2x #minecraft:coals')
            .outputItems('4x modern_industrialization:bronze_ingot')
            .id('cmnh:kiln/direct_bronze_from_raw')

        // 铜锌合炼黄铜（2 铜锭 + 2 锌锭 + 1 焦炭 → 4 黄铜锭，方便前期稳定造出机械手推进序列装配）
        if (Platform.isLoaded('create')) {
            kiln()
                .duration(160)
                .inputItems('2x #c:ingots/copper')
                .inputItems('2x #c:ingots/zinc')
                .inputItems('modern_industrialization:coke')
                .outputItems('4x create:brass_ingot')
                .id('cmnh:kiln/early_brass_ingot')
        }

        // 粘土+红砖直烧耐火粘土砖（免敲砖粉，8 秒 4 块）
        kiln()
            .duration(160)
            .inputItems('4x minecraft:clay_ball')
            .inputItems('4x minecraft:brick')
            .inputItems('#minecraft:coals')
            .outputItems('4x modern_industrialization:fire_clay_brick')
            .id('cmnh:kiln/direct_fire_clay_brick')

        // 早期渗碳应急炼钢（2 铁锭 + 2 焦炭 → 2 钢锭，15 秒出首批钢）
        kiln()
            .duration(300)
            .inputItems('2x #c:ingots/iron')
            .inputItems('2x modern_industrialization:coke')
            .outputItems('2x modern_industrialization:steel_ingot')
            .id('cmnh:kiln/early_carburized_steel')

        // 海带/粘液硫化橡胶（4 海带 + 1 炭火 → 4 橡胶片，或 2 粘液球 + 1 炭火 → 6 橡胶片）
        kiln()
            .duration(160)
            .inputItems('4x minecraft:kelp')
            .inputItems('#minecraft:coals')
            .outputItems('4x modern_industrialization:rubber_sheet')
            .id('cmnh:kiln/kelp_rubber_sheet')

        kiln()
            .duration(140)
            .inputItems('2x minecraft:slime_ball')
            .inputItems('#minecraft:coals')
            .outputItems('6x modern_industrialization:rubber_sheet')
            .id('cmnh:kiln/slime_rubber_sheet')

        // 石英砂快烧玻璃（8 沙子 + 1 炭火 → 8 玻璃 + 50% 石英）
        kiln()
            .duration(120)
            .inputItems('8x #minecraft:smelts_to_glass')
            .inputItems('#minecraft:coals')
            .outputItems('8x minecraft:glass')
            .chance(0.5, function (b) { b.outputItems('2x minecraft:quartz') })
            .id('cmnh:kiln/fast_glass')

        // 沼气燃料砖批量焖制（星火原始窑高产配方）
        if (Platform.isLoaded('poopsky')) {
            kiln()
                .duration(160)
                .inputItems('4x poopsky:dried_poop_block')
                .inputItems('2x modern_industrialization:coke')
                .inputItems('modern_industrialization:sulfur_dust')
                .outputItems('6x kubejs:fermented_poop_briquette')
                .id('cmnh:kiln/fermented_poop_briquette_batch')
        }

        // ── 3. 微光育苗箱 (cmnh:glimmer_nursery) 零耗能常驻 + 有机肥四倍速暴产配方 ──
        function nursery() {
            return event.recipes.cmnh.glimmer_nursery()
        }
        var hasPoop = Platform.isLoaded('poopsky')

        function addNurseryCrop(key, seedId, baseOutputs, boostOutputs) {
            if (!Item.exists(seedId)) return
            // 常驻零消耗档（20 秒一轮，母种 chance 0 永久保留）
            var passive = nursery()
                .duration(400)
                .priority(0)
                .chance(0.0, function (b) { b.inputItems(seedId) })
            for (var i = 0; i < baseOutputs.length; i++) {
                passive.outputItems(baseOutputs[i])
            }
            passive.id('cmnh:nursery/passive_' + key)

            // 骨粉催熟档（5 秒一轮，高产）
            var boneBoost = nursery()
                .duration(100)
                .priority(10)
                .chance(0.0, function (b) { b.inputItems(seedId) })
                .inputItems('minecraft:bone_meal')
            for (var j = 0; j < boostOutputs.length; j++) {
                boneBoost.outputItems(boostOutputs[j])
            }
            boneBoost.id('cmnh:nursery/bonemeal_' + key)

            // 空中厕所粪肥催熟档（5 秒一轮，高产）
            if (hasPoop) {
                var poopBoost = nursery()
                    .duration(100)
                    .priority(10)
                    .chance(0.0, function (b) { b.inputItems(seedId) })
                    .inputItems('poopsky:poop')
                for (var k = 0; k < boostOutputs.length; k++) {
                    poopBoost.outputItems(boostOutputs[k])
                }
                poopBoost.id('cmnh:nursery/poop_' + key)

                if (Item.exists('poopsky:jinkela')) {
                    var jinkelaBoost = nursery()
                        .duration(40)
                        .priority(20)
                        .chance(0.0, function (b) { b.inputItems(seedId) })
                        .inputItems('poopsky:jinkela')
                    for (var jk = 0; jk < boostOutputs.length; jk++) {
                        jinkelaBoost.outputItems(boostOutputs[jk])
                    }
                    jinkelaBoost.id('cmnh:nursery/jinkela_' + key)
                }
            }
        }

        addNurseryCrop('oak', 'minecraft:oak_sapling',
            ['4x minecraft:oak_log', '1x minecraft:oak_sapling', '2x minecraft:stick', '1x minecraft:apple'],
            ['12x minecraft:oak_log', '2x minecraft:oak_sapling', '4x minecraft:stick', '3x minecraft:apple']
        )
        addNurseryCrop('spruce', 'minecraft:spruce_sapling',
            ['4x minecraft:spruce_log', '1x minecraft:spruce_sapling', '2x minecraft:stick'],
            ['12x minecraft:spruce_log', '2x minecraft:spruce_sapling', '4x minecraft:stick']
        )
        addNurseryCrop('birch', 'minecraft:birch_sapling',
            ['4x minecraft:birch_log', '1x minecraft:birch_sapling', '2x minecraft:stick'],
            ['12x minecraft:birch_log', '2x minecraft:birch_sapling', '4x minecraft:stick']
        )
        addNurseryCrop('cherry', 'minecraft:cherry_sapling',
            ['4x minecraft:cherry_log', '1x minecraft:cherry_sapling', '2x minecraft:pink_petals'],
            ['12x minecraft:cherry_log', '2x minecraft:cherry_sapling', '4x minecraft:pink_petals']
        )
        addNurseryCrop('dark_oak', 'minecraft:dark_oak_sapling',
            ['4x minecraft:dark_oak_log', '1x minecraft:dark_oak_sapling', '1x minecraft:apple'],
            ['12x minecraft:dark_oak_log', '2x minecraft:dark_oak_sapling', '3x minecraft:apple']
        )
        addNurseryCrop('wheat', 'minecraft:wheat_seeds',
            ['3x minecraft:wheat', '1x minecraft:wheat_seeds'],
            ['9x minecraft:wheat', '3x minecraft:wheat_seeds']
        )
        addNurseryCrop('carrot', 'minecraft:carrot',
            ['4x minecraft:carrot'],
            ['12x minecraft:carrot']
        )
        addNurseryCrop('potato', 'minecraft:potato',
            ['4x minecraft:potato'],
            ['12x minecraft:potato']
        )
        addNurseryCrop('sugar_cane', 'minecraft:sugar_cane',
            ['4x minecraft:sugar_cane'],
            ['12x minecraft:sugar_cane']
        )
        addNurseryCrop('bamboo', 'minecraft:bamboo',
            ['6x minecraft:bamboo'],
            ['16x minecraft:bamboo']
        )
        addNurseryCrop('kelp', 'minecraft:kelp',
            ['6x minecraft:kelp'],
            ['16x minecraft:kelp']
        )
        addNurseryCrop('cactus', 'minecraft:cactus',
            ['4x minecraft:cactus'],
            ['12x minecraft:cactus']
        )
        addNurseryCrop('sweet_berries', 'minecraft:sweet_berries',
            ['4x minecraft:sweet_berries'],
            ['12x minecraft:sweet_berries']
        )
        addNurseryCrop('flax_or_string', 'minecraft:dandelion',
            ['2x minecraft:yellow_dye', '1x minecraft:string'],
            ['6x minecraft:yellow_dye', '3x minecraft:string']
        )
        if (Platform.isLoaded('ars_nouveau')) {
            addNurseryCrop('sourceberry', 'ars_nouveau:sourceberry_bush',
                ['3x ars_nouveau:sourceberry_bush'],
                ['9x ars_nouveau:sourceberry_bush']
            )
            addNurseryCrop('purple_archwood', 'ars_nouveau:purple_archwood_sapling',
                ['4x ars_nouveau:purple_archwood_log', '1x ars_nouveau:purple_archwood_sapling'],
                ['12x ars_nouveau:purple_archwood_log', '2x ars_nouveau:purple_archwood_sapling']
            )
        }
        if (Platform.isLoaded('occultism')) {
            addNurseryCrop('datura', 'occultism:datura_seeds',
                ['2x occultism:datura', '1x occultism:datura_seeds'],
                ['6x occultism:datura', '2x occultism:datura_seeds']
            )
        }
        if (Platform.isLoaded('animusnv')) {
            addNurseryCrop('blood_sapling', 'animusnv:blood_sapling',
                ['4x animusnv:blood_wood', '1x animusnv:blood_sapling', '1x animusnv:blood_apple'],
                ['12x animusnv:blood_wood', '2x animusnv:blood_sapling', '3x animusnv:blood_apple']
            )
        }
        if (Platform.isLoaded('neovitae')) {
            addNurseryCrop('weak_tau', 'neovitae:weak_tau',
                ['2x neovitae:weak_tau'],
                ['5x neovitae:weak_tau']
            )
        }

        // ── 4. 星隙裂口 (PortalTransform) 8 条专属前期投掷嬗变配方 ──
        if (Platform.isLoaded('portaltransform') && event.recipes.portaltransform) {
            var itemTransform = event.recipes.portaltransform.item_transform
            var ASTRAL_DIMS = ['minecraft:overworld', 'cmnh:astral_rift']

            // ① 煤炭 → 焦炭（50% 副产硫粉）
            itemTransform('minecraft:coal', 'modern_industrialization:coke')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('modern_industrialization:sulfur_dust', 0.5, 1, 1)])

            // ② 粘土球 → 耐火粘土砖
            itemTransform('minecraft:clay_ball', 'modern_industrialization:fire_clay_brick')
                .dimensions(ASTRAL_DIMS)

            // ③ 海带 → 橡胶片
            itemTransform('minecraft:kelp', 'modern_industrialization:rubber_sheet')
                .dimensions(ASTRAL_DIMS)

            // ④ 紫水晶碎片 → 魔源宝石（35% 副产活化水晶碎片）
            itemTransform('minecraft:amethyst_shard', 'ars_nouveau:source_gem')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('mysticalagriculture:prosperity_shard', 0.35, 1, 1)])

            // ⑤ 青金石 → 下级精华（50% 额外副产 1~2 份下级精华）
            itemTransform('minecraft:lapis_lazuli', 'mysticalagriculture:inferium_essence')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('mysticalagriculture:inferium_essence', 0.5, 1, 2)])

            // ⑥ 粗铜 → 2× 铜粉（星隙双倍碎矿）
            itemTransform('minecraft:raw_copper', 'modern_industrialization:copper_dust')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('modern_industrialization:copper_dust', 1.0, 1, 1)])

            // ⑦ 粗锡 → 2× 锡粉（星隙双倍碎矿）
            itemTransform('modern_industrialization:raw_tin', 'modern_industrialization:tin_dust')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('modern_industrialization:tin_dust', 1.0, 1, 1)])

            // ⑧ 腐肉 → 皮革（25% 副产粘液球，方便早期做精妙背包）
            itemTransform('minecraft:rotten_flesh', 'minecraft:leather')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('minecraft:slime_ball', 0.25, 1, 1)])

            // ⑨ 下界石英 → 血魔法原生灵质（25% 副产魔源宝石，打通早期血魔法恶魔灵质破冰）
            if (Platform.isLoaded('neovitae')) {
                itemTransform('minecraft:quartz', 'neovitae:raw_spiritus')
                    .dimensions(ASTRAL_DIMS)
                    .byproducts([Byproduct.of('ars_nouveau:source_gem', 0.25, 1, 1)])
            }

            // ── 万机星穹传送门 (9宽×4高 四角光幕) 专属投掷配方：金银钻绿 1:1 换大便 + 通用创造单元换博士后证书 ──
            var WANJI_DIMS = ['minecraft:overworld', 'cmnh:wanji_starlight_portal']

            if (Item.exists('simcreative:creative_unit') && Item.exists('simcreative:postdoc_certificate')) {
                itemTransform('simcreative:creative_unit', 'simcreative:postdoc_certificate')
                    .dimensions(WANJI_DIMS)
            }

            if (Platform.isLoaded('poopsky')) {
                // 银锭 / 金锭 / 绿宝石 / 钻石 → 全部 1:1 变成大便 (poopsky:shit)
                itemTransform('#c:ingots/silver', 'poopsky:shit')
                    .dimensions(WANJI_DIMS)

                itemTransform('minecraft:gold_ingot', 'poopsky:shit')
                    .dimensions(WANJI_DIMS)

                itemTransform('minecraft:emerald', 'poopsky:shit')
                    .dimensions(WANJI_DIMS)

                itemTransform('minecraft:diamond', 'poopsky:shit')
                    .dimensions(WANJI_DIMS)
            }
        }

        // ── 5. 机械动力 × 现代工业化 (MI) 蒸汽期深度互通 ──
        if (Platform.isLoaded('create')) {
            // 机械动力铁板/铜板/金板 1:1 互转 MI 铁板/铜板/金板，方便直接点亮主线任务
            event.shapeless('modern_industrialization:iron_plate', ['create:iron_sheet']).id('cmnh:create_mi/iron_sheet_to_mi')
            event.shapeless('modern_industrialization:copper_plate', ['create:copper_sheet']).id('cmnh:create_mi/copper_sheet_to_mi')
            event.shapeless('modern_industrialization:gold_plate', ['create:golden_sheet']).id('cmnh:create_mi/golden_sheet_to_mi')

            // (a) 动力冲压机压制锡板、青铜板与钢板
            var pressPlates = [
                ['tin', 'c:ingots/tin', 'modern_industrialization:tin_plate'],
                ['bronze', 'c:ingots/bronze', 'modern_industrialization:bronze_plate'],
                ['steel', 'c:ingots/steel', 'modern_industrialization:steel_plate']
            ]
            for (var pp = 0; pp < pressPlates.length; pp++) {
                event.custom({
                    type: 'create:pressing',
                    ingredients: [{ tag: pressPlates[pp][1] }],
                    results: [{ id: pressPlates[pp][2] }]
                }).id('cmnh:create_mi/pressing_' + pressPlates[pp][0] + '_plate')
            }

            // (b) 机械手握铁锤无损压弯板材（不消耗铁锤，也不会与普通冲压冲突）
            var curvedSpecs = [
                ['copper', 'c:plates/copper', 'modern_industrialization:copper_curved_plate'],
                ['tin', 'c:plates/tin', 'modern_industrialization:tin_curved_plate'],
                ['bronze', 'c:plates/bronze', 'modern_industrialization:bronze_curved_plate'],
                ['gold', 'c:plates/gold', 'modern_industrialization:gold_curved_plate'],
                ['steel', 'c:plates/steel', 'modern_industrialization:steel_curved_plate']
            ]
            for (var cp = 0; cp < curvedSpecs.length; cp++) {
                event.custom({
                    type: 'create:deploying',
                    ingredients: [
                        { tag: curvedSpecs[cp][1] },
                        { item: 'modern_industrialization:iron_hammer' }
                    ],
                    keep_held_item: true,
                    results: [{ id: curvedSpecs[cp][2] }]
                }).id('cmnh:create_mi/deploy_curved_' + curvedSpecs[cp][0])
            }

            // (b2) 机械手贴合模拟电路板（1 张铜板 + 1 张橡胶片 → 1 块模拟电路板，作为前期电路板主力产线）
            event.custom({
                type: 'create:deploying',
                ingredients: [
                    { tag: 'c:plates/copper' },
                    { item: 'modern_industrialization:rubber_sheet' }
                ],
                results: [{ id: 'modern_industrialization:analog_circuit_board' }]
            }).id('cmnh:create_mi/deploy_analog_circuit_board')

            // (c) 石磨磨制 MI 砖粉、煤粉、焦炭粉、金属粉与粗锡增产
            var millSpecs = [
                ['brick_dust', { item: 'minecraft:brick' }, [{ id: 'modern_industrialization:brick_dust', count: 1 }]],
                ['coal_dust', { item: 'minecraft:coal' }, [{ id: 'modern_industrialization:coal_dust', count: 1 }]],
                ['coke_dust', { item: 'modern_industrialization:coke' }, [{ id: 'modern_industrialization:coke_dust', count: 1 }]],
                ['copper_dust', { tag: 'c:ingots/copper' }, [{ id: 'modern_industrialization:copper_dust', count: 1 }]],
                ['tin_dust', { tag: 'c:ingots/tin' }, [{ id: 'modern_industrialization:tin_dust', count: 1 }]],
                ['iron_dust', { tag: 'c:ingots/iron' }, [{ id: 'modern_industrialization:iron_dust', count: 1 }]],
                ['raw_tin_crush', { item: 'modern_industrialization:raw_tin' }, [
                    { id: 'modern_industrialization:tin_dust', count: 1 },
                    { id: 'modern_industrialization:tin_dust', count: 1, chance: 0.75 }
                ]],
                ['raw_copper_crush', { item: 'minecraft:raw_copper' }, [
                    { id: 'modern_industrialization:copper_dust', count: 1 },
                    { id: 'modern_industrialization:copper_dust', count: 1, chance: 0.75 }
                ]]
            ]
            for (var ms = 0; ms < millSpecs.length; ms++) {
                event.custom({
                    type: 'create:milling',
                    ingredients: [millSpecs[ms][1]],
                    processing_time: 80,
                    results: millSpecs[ms][2]
                }).id('cmnh:create_mi/milling_' + millSpecs[ms][0])
            }

            // (d) 动力锯无损切杆与裁切铜线/锡线
            var cutSpecs = [
                ['copper_rod', { tag: 'c:ingots/copper' }, 'modern_industrialization:copper_rod', 2],
                ['tin_rod', { tag: 'c:ingots/tin' }, 'modern_industrialization:tin_rod', 2],
                ['iron_rod', { tag: 'c:ingots/iron' }, 'modern_industrialization:iron_rod', 2],
                ['bronze_rod', { tag: 'c:ingots/bronze' }, 'modern_industrialization:bronze_rod', 2],
                ['gold_rod', { tag: 'c:ingots/gold' }, 'modern_industrialization:gold_rod', 2],
                ['steel_rod', { tag: 'c:ingots/steel' }, 'modern_industrialization:steel_rod', 2],
                ['copper_wire', { tag: 'c:plates/copper' }, 'modern_industrialization:copper_wire', 2],
                ['tin_wire', { tag: 'c:plates/tin' }, 'modern_industrialization:tin_wire', 2]
            ]
            for (var cs = 0; cs < cutSpecs.length; cs++) {
                event.custom({
                    type: 'create:cutting',
                    ingredients: [cutSpecs[cs][1]],
                    processing_time: 80,
                    results: [{ id: cutSpecs[cs][2], count: cutSpecs[cs][3] }]
                }).id('cmnh:create_mi/cutting_' + cutSpecs[cs][0])
            }

            // (e) 动力搅拌：免工作台调配青铜粉、未烧炼钢粉、加热直熔青铜锭、水车冷法海带制橡胶片
            event.custom({
                type: 'create:mixing',
                ingredients: [
                    { tag: 'c:dusts/copper' },
                    { tag: 'c:dusts/copper' },
                    { tag: 'c:dusts/copper' },
                    { tag: 'c:dusts/tin' }
                ],
                results: [{ id: 'modern_industrialization:bronze_dust', count: 4 }]
            }).id('cmnh:create_mi/mixing_bronze_dust')

            event.custom({
                type: 'create:mixing',
                heat_requirement: 'heated',
                ingredients: [
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/tin' }
                ],
                results: [{ id: 'modern_industrialization:bronze_ingot', count: 4 }]
            }).id('cmnh:create_mi/heated_mixing_bronze_ingot')

            event.custom({
                type: 'create:mixing',
                ingredients: [
                    { tag: 'c:dusts/iron' },
                    { tag: 'c:dusts/iron' },
                    { tag: 'c:dusts/iron' },
                    { item: 'modern_industrialization:coke_dust' }
                ],
                results: [{ id: 'modern_industrialization:uncooked_steel_dust', count: 2 }]
            }).id('cmnh:create_mi/mixing_uncooked_steel_dust')

            event.custom({
                type: 'create:mixing',
                ingredients: [
                    { item: 'minecraft:kelp' },
                    { item: 'minecraft:kelp' },
                    { tag: 'c:dusts/coal' },
                    { type: 'neoforge:single', amount: 250, fluid: 'minecraft:water' }
                ],
                results: [{ id: 'modern_industrialization:rubber_sheet', count: 4 }]
            }).id('cmnh:create_mi/mixing_kelp_rubber')

            // (f) 机械动力序列装配高产 LV 模拟电路（一轮直出 2 块模拟电路，免手搓繁琐电阻电容电感）
            // 使用独立过渡半成品（热重载尚未重启时回退为 create:incomplete_precision_mechanism），杜绝置物台同 ID 循环吞料
            var transitionalAnalog = Item.exists('kubejs:incomplete_analog_circuit')
                ? 'kubejs:incomplete_analog_circuit'
                : 'create:incomplete_precision_mechanism'
            event.custom({
                type: 'create:sequenced_assembly',
                ingredient: { item: 'modern_industrialization:analog_circuit_board' },
                transitional_item: { id: transitionalAnalog },
                loops: 1,
                sequence: [
                    {
                        type: 'create:deploying',
                        ingredients: [
                            { item: transitionalAnalog },
                            { item: 'create:electron_tube' }
                        ],
                        results: [{ id: transitionalAnalog }]
                    },
                    {
                        type: 'create:deploying',
                        ingredients: [
                            { item: transitionalAnalog },
                            { item: 'modern_industrialization:copper_wire' }
                        ],
                        results: [{ id: transitionalAnalog }]
                    },
                    {
                        type: 'create:deploying',
                        ingredients: [
                            { item: transitionalAnalog },
                            { item: 'minecraft:redstone' }
                        ],
                        results: [{ id: transitionalAnalog }]
                    },
                    {
                        type: 'create:pressing',
                        ingredients: [{ item: transitionalAnalog }],
                        results: [{ id: transitionalAnalog }]
                    }
                ],
                results: [
                    { id: 'modern_industrialization:analog_circuit', count: 2 }
                ]
            }).id('cmnh:create_mi/sequenced_analog_circuit')
        }

        // ── 6. 五脉魔法早期破冰反哺工业配方 ──
        if (Platform.isLoaded('botania')) {
            // 白雏菊点化红砖块 → 耐火粘土砖块（一圈 8 块直接搞定蒸汽高炉砖体）
            event.custom({
                type: 'botania:pure_daisy',
                input: {
                    type: 'botania:block',
                    block: 'minecraft:bricks'
                },
                output: {
                    type: 'botania:state',
                    state: { Name: 'modern_industrialization:fire_clay_bricks' }
                },
                time: 150
            }).id('cmnh:botania_mi/pure_daisy_fire_clay_bricks')

            // 白雏菊点化煤炭块 → 焦炭块（1 块拆 9 个焦炭）
            event.custom({
                type: 'botania:pure_daisy',
                input: {
                    type: 'botania:block',
                    block: 'minecraft:coal_block'
                },
                output: {
                    type: 'botania:state',
                    state: { Name: 'modern_industrialization:coke_block' }
                },
                time: 150
            }).id('cmnh:botania_mi/pure_daisy_coke_block')
        }

        if (Platform.isLoaded('ars_nouveau')) {
            // 新生魔艺灌注室早期奥术渗碳钢（铁块 + 3 基座焦炭 + 500 魔源 → 6 块钢锭）
            event.custom({
                type: 'ars_nouveau:imbuement',
                input: { item: 'minecraft:iron_block' },
                output: { id: 'modern_industrialization:steel_ingot', count: 6 },
                pedestalItems: [
                    { item: 'modern_industrialization:coke' },
                    { item: 'modern_industrialization:coke' },
                    { item: 'modern_industrialization:coke' }
                ],
                source: 500
            }).id('cmnh:ars_mi/imbuement_early_steel')

            // 新生魔艺灌注室压合模拟电路板（铜板 + 2 基座橡胶片 + 100 魔源 → 2 块模拟电路板）
            event.custom({
                type: 'ars_nouveau:imbuement',
                input: { tag: 'c:plates/copper' },
                output: { id: 'modern_industrialization:analog_circuit_board', count: 2 },
                pedestalItems: [
                    { item: 'modern_industrialization:rubber_sheet' },
                    { item: 'modern_industrialization:rubber_sheet' }
                ],
                source: 100
            }).id('cmnh:ars_mi/imbuement_analog_circuit_board')
        }

        // 血魔法（Neo Vitae）命血祭坛早期反哺工业路线（与植魔白雏菊、魔艺灌注并列的血炼破冰分支）
        if (Platform.isLoaded('neovitae')) {
            // 0级命血祭坛血淬渗碳炼钢（铁块 + 1,500 LP → 6 块钢锭）
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 1500,
                craftSpeed: 15,
                drainSpeed: 10,
                input: { item: 'minecraft:iron_block' },
                minTier: 0,
                output: { count: 6, id: 'modern_industrialization:steel_ingot' }
            }).id('cmnh:neovitae_mi/altar_blood_steel')

            // 0级命血祭坛凝结耐火粘土砖块（红砖块 + 400 LP → 2 块耐火粘土砖块）
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 400,
                craftSpeed: 10,
                drainSpeed: 10,
                input: { item: 'minecraft:bricks' },
                minTier: 0,
                output: { count: 2, id: 'modern_industrialization:fire_clay_bricks' }
            }).id('cmnh:neovitae_mi/altar_fire_clay_bricks')

            // 1级命血台桌催化蚀刻模拟电路板（铜板 ×2 + 橡胶片 ×2 + 红石 → 3 块模拟电路板）
            event.custom({
                type: 'neovitae:alchemytable',
                input: [
                    { tag: 'c:plates/copper' },
                    { tag: 'c:plates/copper' },
                    { item: 'modern_industrialization:rubber_sheet' },
                    { item: 'modern_industrialization:rubber_sheet' },
                    { item: 'minecraft:redstone' }
                ],
                output: { count: 3, id: 'modern_industrialization:analog_circuit_board' },
                syphon: 400,
                ticks: 80,
                upgradeLevel: 1
            }).id('cmnh:neovitae_mi/alchemy_analog_circuit_board')
        }
    })

    // ═══════════════════════════════════════════════════════════════
    // 二、星隙光幕（由 CurvyMagic AstralRiftManager 原生管理无碰撞框纯光幕）嬗变音效与粒子反馈
    // ═══════════════════════════════════════════════════════════════
    if (Platform.isLoaded('portaltransform') && typeof PortalTransformEvents !== 'undefined') {
        PortalTransformEvents.itemTransformed(function (event) {
            try {
                if (!event || !event.level || !event.targetDimension) return
                var targetId = String(event.targetDimension.location())
                var pos = event.position
                if (targetId === 'cmnh:astral_rift') {
                    event.level.playSound(null, pos.x(), pos.y(), pos.z(), $SoundEvents.AMETHYST_BLOCK_CHIME, $SoundSource.BLOCKS, 0.9, 1.35)
                    event.level.sendParticles($ParticleTypes.END_ROD, pos.x(), pos.y() + 0.25, pos.z(), 10, 0.25, 0.25, 0.25, 0.03)
                } else if (targetId === 'cmnh:wanji_starlight_portal') {
                    var resId = (event.result && !event.result.isEmpty()) ? String(event.result.id) : ''
                    if (resId === 'simcreative:postdoc_certificate') {
                        event.level.playSound(null, pos.x(), pos.y(), pos.z(), $SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, $SoundSource.BLOCKS, 1.0, 1.0)
                        event.level.sendParticles($ParticleTypes.END_ROD, pos.x(), pos.y() + 0.4, pos.z(), 42, 0.6, 0.6, 0.6, 0.06)
                    } else {
                        event.level.playSound(null, pos.x(), pos.y(), pos.z(), $SoundEvents.SLIME_SQUISH, $SoundSource.BLOCKS, 1.0, 0.95)
                        event.level.playSound(null, pos.x(), pos.y(), pos.z(), $SoundEvents.AMETHYST_BLOCK_CHIME, $SoundSource.BLOCKS, 0.8, 1.25)
                        event.level.sendParticles($ParticleTypes.HAPPY_VILLAGER, pos.x(), pos.y() + 0.25, pos.z(), 12, 0.35, 0.35, 0.35, 0.03)
                    }
                }
            } catch (err) {
                // ignore
            }
        })
    }

    // ═══════════════════════════════════════════════════════════════
    // 三、微光育苗箱顶部铜灯运行自动亮灭联动
    // ═══════════════════════════════════════════════════════════════
    MBDMachineEvents.onTick('cmnh:glimmer_nursery', function (wrapper) {
        try {
            var machine = wrapper.event.machine
            if (!machine || !(machine instanceof $MBDMultiblockMachine)) return
            var level = machine.getLevel()
            if (!level || level.isClientSide()) return
            if (Number(level.getLevelData().getGameTime()) % 10 !== 0) return

            var front = machine.getFrontFacing().orElse($Direction.NORTH)
            var bulbPos = machine.getPos().relative(front.getOpposite()).above(1)
            if (!level.isLoaded(bulbPos)) return
            var bs = level.getBlockState(bulbPos)
            if (!bs.hasProperty($BlockStateProperties.LIT)) return

            var working = false
            if (machine.isFormed()) {
                var rl = machine.getRecipeLogic()
                working = rl != null && rl.isWorking()
            }
            if (Boolean(bs.getValue($BlockStateProperties.LIT)) !== Boolean(working)) {
                level.setBlock(bulbPos, bs.setValue($BlockStateProperties.LIT, Boolean(working)), 3)
            }
        } catch (err) {
            // ignore
        }
    })

    // ═══════════════════════════════════════════════════════════════
    // 四、打工人奶娃手办 Curios 饰品护符常驻增益与右键快捷穿戴
    // ═══════════════════════════════════════════════════════════════
    var NAIWA_QUOTES = [
        '§e奶娃上岗：§f已坐镇护符栏！只要蒸汽不断，打工人永不眠！',
        '§e奶娃沉思：§f急迫、迅捷加管饱，今天又是高效搓产线的一天！',
        '§e奶娃沉思：§f别死磕锻压台手敲了，快去搭水车和原始窑逃课！',
        '§e奶娃沉思：§f把粘土和海带丢进星隙光幕，四舍五入就是白捡！',
        '§e奶娃沉思：§f等熬出双奶龙巨构，咱们就彻底财富自由了！'
    ]

    function isNaiwaCurioEquipped(player, figurineItem) {
        if (!$CuriosApi || !player || !figurineItem) return false
        try {
            var opt = $CuriosApi.getCuriosInventory(player)
            if (!opt || !opt.isPresent()) return false
            return Boolean(opt.get().isEquipped(figurineItem))
        } catch (err) {
            return false
        }
    }

    function tryAutoEquipNaiwaCurio(player, stack) {
        if (!$CuriosApi || !player || !stack || stack.isEmpty()) return false
        try {
            var opt = $CuriosApi.getCuriosInventory(player)
            if (!opt || !opt.isPresent()) return false
            var curiosMap = opt.get().getCurios()
            if (!curiosMap) return false
            var slotTypes = ['charm', 'curio']
            for (var ti = 0; ti < slotTypes.length; ti++) {
                var sh = curiosMap.get(slotTypes[ti])
                if (!sh) continue
                var stacks = sh.getStacks()
                if (!stacks) continue
                var count = stacks.getSlots()
                for (var s = 0; s < count; s++) {
                    if (stacks.getStackInSlot(s).isEmpty()) {
                        var single = stack.copy()
                        single.setCount(1)
                        stacks.setStackInSlot(s, single)
                        if (!player.isCreative()) {
                            stack.shrink(1)
                        }
                        return true
                    }
                }
            }
        } catch (err) {
            // ignore
        }
        return false
    }

    var naiwaCurioTick = 0
    LevelEvents.tick(function (event) {
        var level = event.level
        if (!level || level.isClientSide() || !$CuriosApi) return
        naiwaCurioTick = (naiwaCurioTick + 1) % 180
        if (naiwaCurioTick % 36 !== 0) return

        var figurineItem = $BuiltInRegistries.ITEM.get(rl('kubejs:naiwa_worker_figurine'))
        if (!figurineItem) return

        var players = (typeof level.players === 'function') ? level.players() : level.players
        if (!players) return

        var feedCycle = (naiwaCurioTick === 0)
        for (var i = 0; i < players.size(); i++) {
            var pl = players.get(i)
            if (!pl || !pl.isAlive() || pl.isSpectator()) continue
            if (!isNaiwaCurioEquipped(pl, figurineItem)) continue

            pl.addEffect(new $MobEffectInstance($MobEffects.DIG_SPEED, 320, 0, true, false, true))
            pl.addEffect(new $MobEffectInstance($MobEffects.MOVEMENT_SPEED, 320, 0, true, false, true))
            if (feedCycle) {
                try {
                    var food = pl.getFoodData()
                    if (food && food.needsFood()) {
                        food.eat(2, 0.6)
                    }
                } catch (foodErr) {
                    // ignore
                }
            }
        }
    })

    ItemEvents.rightClicked('kubejs:naiwa_worker_figurine', function (event) {
        if (!event.server) return
        var player = event.player
        var item = event.item
        var level = event.level
        if (!player || !item || item.isEmpty() || !level) return

        var figurineItem = item.getItem()
        if (isNaiwaCurioEquipped(player, figurineItem)) {
            player.setStatusMessage('§e奶娃提醒：§f你的护符栏里已经戴着一只打工人奶娃手办啦！')
            event.cancel()
            return
        }

        if (tryAutoEquipNaiwaCurio(player, item)) {
            player.addEffect(new $MobEffectInstance($MobEffects.DIG_SPEED, 320, 0, true, false, true))
            player.addEffect(new $MobEffectInstance($MobEffects.MOVEMENT_SPEED, 320, 0, true, false, true))
            try {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), $SoundEvents.AMETHYST_BLOCK_CHIME, $SoundSource.PLAYERS, 1.0, 1.35)
                level.sendParticles($ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.1, player.getZ(), 10, 0.35, 0.35, 0.35, 0.02)
            } catch (fxErr) {
                // ignore
            }
            var idx = Math.floor(Math.random() * NAIWA_QUOTES.length)
            player.setStatusMessage(NAIWA_QUOTES[idx])
            event.cancel()
        } else {
            player.setStatusMessage('§e奶娃提醒：§f护符栏已满，请在饰品栏腾出一个护符槽位佩戴')
            event.cancel()
        }
    })
})()
