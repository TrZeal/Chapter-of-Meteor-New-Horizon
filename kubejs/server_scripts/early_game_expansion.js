// 前期开荒路线综合玩法与配方脚本（v0.2.0 去 MI · 四路炼钢任选版，支持 /reload 热重载）
// 涵盖：
//   1. 前期自制 MBD2 双小型多方块：星火原始窑 (cmnh:starfire_primitive_kiln) 与微光育苗箱 (cmnh:glimmer_nursery) 配方及铜灯联动
//   2. 星隙裂口 (cmnh:astral_frame + kubejs:astral_igniter → cmnh:astral_rift_portal) 与万机星穹传送门专属投掷嬗变
//   3. 四路早期炼钢任选（星火原始窑 / 魔艺灌注 / 血祭坛 / 余烬压印台 / 沉浸高炉原生）与机械动力前期互通
//   4. 空中厕所 (PoopSky) × 奶娃打工人饰品与沼气燃料砖

(function () {
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $Direction = Java.loadClass('net.minecraft.core.Direction')
    var $BlockStateProperties = Java.loadClass('net.minecraft.world.level.block.state.properties.BlockStateProperties')
    var $MobEffectInstance = Java.loadClass('net.minecraft.world.effect.MobEffectInstance')
    var $MobEffects = Java.loadClass('net.minecraft.world.effect.MobEffects')
    var $SoundEvents = Java.loadClass('net.minecraft.sounds.SoundEvents')
    var $SoundSource = Java.loadClass('net.minecraft.sounds.SoundSource')
    var $ParticleTypes = Java.loadClass('net.minecraft.core.particles.ParticleTypes')
    var $MBDMultiblockMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine')
    var $CuriosApi = Platform.isLoaded('curios')
        ? Java.loadClass('top.theillusivec4.curios.api.CuriosApi')
        : null

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    // ═══════════════════════════════════════════════════════════════
    // 零、Curios 原生护符栏标签与焦炭通用标签绑定（支持 /reload 热重载）
    // ═══════════════════════════════════════════════════════════════
    ServerEvents.tags('item', function (event) {
        event.add('curios:charm', 'kubejs:naiwa_worker_figurine')
        if (Item.exists('tfmg:coal_coke')) {
            event.add('c:coal_coke', 'tfmg:coal_coke')
        }
        if (Item.exists('immersiveengineering:coal_coke')) {
            event.add('c:coal_coke', 'immersiveengineering:coal_coke')
        }
    })

    // ═══════════════════════════════════════════════════════════════
    // 一、全量合成、机器加工、四路炼钢与星隙嬗变配方
    // ═══════════════════════════════════════════════════════════════
    ServerEvents.recipes(function (event) {
        // ── 1. 前期新方块、新工具与两座前期 MBD2 控制器配方 ──
        // 星火原始窑控制器：安山合金 + 齿轮 + 铜板 + 高炉 + 红砖块 + 营火
        event.shaped('cmnh:starfire_primitive_kiln', [
            'AGA',
            'PFP',
            'BHB'
        ], {
            A: 'create:andesite_alloy',
            G: 'create:cogwheel',
            P: 'create:copper_sheet',
            F: 'minecraft:blast_furnace',
            B: 'minecraft:bricks',
            H: 'minecraft:campfire'
        }).id('cmnh:early/starfire_primitive_kiln')

        // 微光育苗箱控制器：植物魔法活木 + 神秘农业下级精华/下级耕地 + 安山合金 + 铜灯/玻璃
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

        // 星隙门框（每次合成 2 块）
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

        // 星火引隙针
        event.shaped('kubejs:astral_igniter', [
            ' CS',
            'RGC',
            'A  '
        ], {
            S: 'ars_nouveau:source_gem',
            C: 'mysticalagriculture:prosperity_shard',
            G: '#c:plates/gold',
            R: 'create:brass_ingot',
            A: 'create:andesite_alloy'
        }).id('cmnh:early/astral_igniter')

        if (Item.exists('simcreative:postdoc_certificate')) {
            event.remove({ output: 'simcreative:postdoc_certificate' })
        }

        // 通用钢机壳（tfmg:steel_casing）早期直造配方：4× 钢锭 + 1× 安山机壳 + 4× 铜板 → 1× 钢机壳
        // 让不走 TFMG 石化线的玩家在小学与初中同样可顺畅制作气动压力管、Mek 冶金灌注机与多方块仓口
        if (Item.exists('tfmg:steel_casing')) {
            event.shaped('tfmg:steel_casing', [
                'SCS',
                'CAC',
                'SCS'
            ], {
                S: '#c:ingots/steel',
                C: 'create:copper_sheet',
                A: 'create:andesite_casing'
            }).id('cmnh:early/tfmg_steel_casing_direct')
        }

        // 万机星穹锚点（每次合成 2 块，合两次凑齐四角）
        event.shaped('2x curvy_magic:wanji_portal_anchor', [
            'PGP',
            'LSL',
            'PCP'
        ], {
            P: '#c:plates/gold',
            G: 'create:cogwheel',
            L: 'botania:livingrock',
            S: 'ars_nouveau:source_gem',
            C: 'create:andesite_casing'
        }).id('cmnh:early/wanji_portal_anchor')

        if (Platform.isLoaded('poopsky')) {
            // 发酵沼气燃料砖（热值 6400t/块）：粪便 + 干粪块 + 焦炭 + 下级精华 → 4 块
            event.shaped('4x kubejs:fermented_poop_briquette', [
                'PDP',
                'ECE',
                'PDP'
            ], {
                P: 'poopsky:poop',
                D: 'poopsky:dried_poop_block',
                E: 'mysticalagriculture:inferium_essence',
                C: '#c:coal_coke'
            }).id('cmnh:early/fermented_poop_briquette')

            // 打工人奶娃手办（Curios 护符饰品）
            event.shaped('kubejs:naiwa_worker_figurine', [
                'GDG',
                'MPS',
                'ECE'
            ], {
                G: 'minecraft:gold_block',
                D: 'botania:mana_diamond',
                M: 'ars_nouveau:source_gem_block',
                P: 'poopsky:shit',
                S: Item.exists('embers:dawnstone_ingot') ? 'embers:dawnstone_ingot' : 'create:brass_ingot',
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
                S: Item.exists('embers:dawnstone_ingot') ? 'embers:dawnstone_ingot' : 'create:brass_ingot',
                E: 'mysticalagriculture:prudentium_essence',
                C: 'create:precision_mechanism'
            }).id('cmnh:early/naiwa_figurine_clean')
        }

        // ── 2. 星火原始窑 (cmnh:starfire_primitive_kiln) 早期减负焖烧配方 ──
        function kiln() {
            return event.recipes.cmnh.starfire_primitive_kiln()
        }

        var COKE_OUT = Item.exists('tfmg:coal_coke') ? 'tfmg:coal_coke' : 'immersiveengineering:coal_coke'
        var SULFUR_OUT = Item.exists('mekanism:dust_sulfur') ? 'mekanism:dust_sulfur' : 'immersiveengineering:dust_sulfur'
        var STEEL_OUT = Item.exists('oritech:steel_ingot') ? 'oritech:steel_ingot' : 'mekanism:ingot_steel'
        var BRONZE_OUT = Item.exists('mekanism:ingot_bronze') ? 'mekanism:ingot_bronze' : 'mekanism:ingot_osmium'
        var RAW_TIN = Item.exists('mekanism:raw_tin') ? 'mekanism:raw_tin' : 'minecraft:raw_iron'
        var BELT_OUT = Item.exists('create:belt_connector') ? 'create:belt_connector' : 'minecraft:dried_kelp'
        var CAMINITE_BRICK = Item.exists('embers:caminite_brick') ? 'embers:caminite_brick' : 'minecraft:brick'

        // 并联快烧焦炭（4 煤 + 1 炭火 → 4 焦炭 + 50% 硫粉，10 秒一炉）
        kiln()
            .duration(200)
            .inputItems('4x minecraft:coal')
            .inputItems('#minecraft:coals')
            .outputItems('4x ' + COKE_OUT)
            .chance(0.5, function (b) { b.outputItems(SULFUR_OUT) })
            .id('cmnh:kiln/fast_coke')

        // 原木干馏（8 原木 + 1 炭火 → 10 木炭 + 2 焦炭）
        kiln()
            .duration(200)
            .inputItems('8x #minecraft:logs')
            .inputItems('#minecraft:coals')
            .outputItems('10x minecraft:charcoal')
            .outputItems('2x ' + COKE_OUT)
            .id('cmnh:kiln/log_pyrolysis')

        // 铜锡直炼青铜
        kiln()
            .duration(160)
            .inputItems('3x #c:ingots/copper')
            .inputItems('#c:ingots/tin')
            .inputItems('#minecraft:coals')
            .outputItems('4x ' + BRONZE_OUT)
            .id('cmnh:kiln/direct_bronze_from_ingots')

        kiln()
            .duration(180)
            .inputItems('3x minecraft:raw_copper')
            .inputItems(RAW_TIN)
            .inputItems('2x #minecraft:coals')
            .outputItems('4x ' + BRONZE_OUT)
            .id('cmnh:kiln/direct_bronze_from_raw')

        // 铜锌合炼黄铜
        if (Platform.isLoaded('create')) {
            kiln()
                .duration(160)
                .inputItems('2x #c:ingots/copper')
                .inputItems('2x #c:ingots/zinc')
                .inputItems('#c:coal_coke')
                .outputItems('4x create:brass_ingot')
                .id('cmnh:kiln/early_brass_ingot')
        }

        // 粘土+红砖直烧卡米尼特砖（辅助余烬前期起步）
        kiln()
            .duration(160)
            .inputItems('4x minecraft:clay_ball')
            .inputItems('4x minecraft:brick')
            .inputItems('#minecraft:coals')
            .outputItems('4x ' + CAMINITE_BRICK)
            .id('cmnh:kiln/direct_caminite_brick')

        // 炼钢路线 A（星火原始窑）：2 铁锭 + 2 焦炭 → 2 钢锭
        kiln()
            .duration(300)
            .inputItems('2x #c:ingots/iron')
            .inputItems('2x #c:coal_coke')
            .outputItems('2x ' + STEEL_OUT)
            .id('cmnh:kiln/early_carburized_steel')

        // 海带/粘液压制早期绝缘传动带（不产出工业先锋干橡胶，保留乳胶→干橡胶→塑料原生工业链）
        kiln()
            .duration(160)
            .inputItems('4x minecraft:kelp')
            .inputItems('#minecraft:coals')
            .outputItems('2x ' + BELT_OUT)
            .id('cmnh:kiln/kelp_belt_connector')

        kiln()
            .duration(140)
            .inputItems('2x minecraft:slime_ball')
            .inputItems('#minecraft:coals')
            .outputItems('3x ' + BELT_OUT)
            .id('cmnh:kiln/slime_belt_connector')

        // 石英砂快烧玻璃
        kiln()
            .duration(120)
            .inputItems('8x #minecraft:smelts_to_glass')
            .inputItems('#minecraft:coals')
            .outputItems('8x minecraft:glass')
            .chance(0.5, function (b) { b.outputItems('2x minecraft:quartz') })
            .id('cmnh:kiln/fast_glass')

        // 沼气燃料砖批量焖制
        if (Platform.isLoaded('poopsky')) {
            kiln()
                .duration(160)
                .inputItems('4x poopsky:dried_poop_block')
                .inputItems('2x #c:coal_coke')
                .inputItems('#c:dusts/sulfur')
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
            var passive = nursery()
                .duration(400)
                .priority(0)
                .chance(0.0, function (b) { b.inputItems(seedId) })
            for (var i = 0; i < baseOutputs.length; i++) {
                passive.outputItems(baseOutputs[i])
            }
            passive.id('cmnh:nursery/passive_' + key)

            var boneBoost = nursery()
                .duration(100)
                .priority(10)
                .chance(0.0, function (b) { b.inputItems(seedId) })
                .inputItems('minecraft:bone_meal')
            for (var j = 0; j < boostOutputs.length; j++) {
                boneBoost.outputItems(boostOutputs[j])
            }
            boneBoost.id('cmnh:nursery/bonemeal_' + key)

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

        // ── 4. 星隙裂口 (PortalTransform) 专属前期投掷嬗变配方 ──
        if (Platform.isLoaded('portaltransform') && event.recipes.portaltransform) {
            var itemTransform = event.recipes.portaltransform.item_transform
            var ASTRAL_DIMS = ['minecraft:overworld', 'cmnh:astral_rift']

            // ① 煤炭 → 焦炭（50% 副产硫粉）
            itemTransform('minecraft:coal', COKE_OUT)
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of(SULFUR_OUT, 0.5, 1, 1)])

            // ② 粘土球 → 卡米尼特砖
            itemTransform('minecraft:clay_ball', CAMINITE_BRICK)
                .dimensions(ASTRAL_DIMS)

            // ③ 海带 → 早期绝缘传动带（不绕过工业先锋乳胶产线）
            itemTransform('minecraft:kelp', BELT_OUT)
                .dimensions(ASTRAL_DIMS)

            // ④ 紫水晶碎片 → 魔源宝石（35% 副产活化水晶碎片）
            itemTransform('minecraft:amethyst_shard', 'ars_nouveau:source_gem')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('mysticalagriculture:prosperity_shard', 0.35, 1, 1)])

            // ⑤ 青金石 → 下级精华（50% 额外副产 1~2 份下级精华）
            itemTransform('minecraft:lapis_lazuli', 'mysticalagriculture:inferium_essence')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('mysticalagriculture:inferium_essence', 0.5, 1, 2)])

            // ⑥ 粗铜 → 2× 铜粉
            if (Item.exists('mekanism:dust_copper')) {
                itemTransform('minecraft:raw_copper', 'mekanism:dust_copper')
                    .dimensions(ASTRAL_DIMS)
                    .byproducts([Byproduct.of('mekanism:dust_copper', 1.0, 1, 1)])
            }

            // ⑦ 粗锡 → 2× 锡粉
            if (Item.exists('mekanism:raw_tin') && Item.exists('mekanism:dust_tin')) {
                itemTransform('mekanism:raw_tin', 'mekanism:dust_tin')
                    .dimensions(ASTRAL_DIMS)
                    .byproducts([Byproduct.of('mekanism:dust_tin', 1.0, 1, 1)])
            }

            // ⑧ 腐肉 → 皮革（25% 副产粘液球）
            itemTransform('minecraft:rotten_flesh', 'minecraft:leather')
                .dimensions(ASTRAL_DIMS)
                .byproducts([Byproduct.of('minecraft:slime_ball', 0.25, 1, 1)])

            // ⑨ 下界石英 → 血魔法原生灵质（25% 副产魔源宝石）
            if (Platform.isLoaded('neovitae')) {
                itemTransform('minecraft:quartz', 'neovitae:raw_spiritus')
                    .dimensions(ASTRAL_DIMS)
                    .byproducts([Byproduct.of('ars_nouveau:source_gem', 0.25, 1, 1)])
            }

            // ── 万机星穹传送门 (9宽×4高 四角光幕) 专属投掷配方 ──
            var WANJI_DIMS = ['minecraft:overworld', 'cmnh:wanji_starlight_portal']

            if (Item.exists('simcreative:creative_unit') && Item.exists('simcreative:postdoc_certificate')) {
                itemTransform('simcreative:creative_unit', 'simcreative:postdoc_certificate')
                    .dimensions(WANJI_DIMS)
            }

            if (Platform.isLoaded('poopsky')) {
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

        // ── 5. 机械动力前期加工互通（压板、石磨碎粉、切线、冷法海带橡胶） ──
        if (Platform.isLoaded('create')) {
            // (a) 动力冲压机压制钢板与铝板
            if (Item.exists('immersiveengineering:plate_steel')) {
                event.custom({
                    type: 'create:pressing',
                    ingredients: [{ tag: 'c:ingots/steel' }],
                    results: [{ id: 'immersiveengineering:plate_steel' }]
                }).id('cmnh:create_early/pressing_steel_plate')
            }
            if (Item.exists('immersiveengineering:plate_aluminum')) {
                event.custom({
                    type: 'create:pressing',
                    ingredients: [{ tag: 'c:ingots/aluminum' }],
                    results: [{ id: 'immersiveengineering:plate_aluminum' }]
                }).id('cmnh:create_early/pressing_aluminum_plate')
            }

            // (b) 石磨磨制煤粉、焦炭粉、金属粉与粗矿增产
            var millSpecs = []
            if (Item.exists('mekanism:dust_coal')) {
                millSpecs.push(['coal_dust', { item: 'minecraft:coal' }, [{ id: 'mekanism:dust_coal', count: 1 }]])
            }
            if (Item.exists('tfmg:coal_coke_dust')) {
                millSpecs.push(['coke_dust', { tag: 'c:coal_coke' }, [{ id: 'tfmg:coal_coke_dust', count: 1 }]])
            }
            if (Item.exists('mekanism:dust_copper')) {
                millSpecs.push(['copper_dust', { tag: 'c:ingots/copper' }, [{ id: 'mekanism:dust_copper', count: 1 }]])
                millSpecs.push(['raw_copper_crush', { item: 'minecraft:raw_copper' }, [
                    { id: 'mekanism:dust_copper', count: 1 },
                    { id: 'mekanism:dust_copper', count: 1, chance: 0.75 }
                ]])
            }
            if (Item.exists('mekanism:dust_tin')) {
                millSpecs.push(['tin_dust', { tag: 'c:ingots/tin' }, [{ id: 'mekanism:dust_tin', count: 1 }]])
                if (Item.exists('mekanism:raw_tin')) {
                    millSpecs.push(['raw_tin_crush', { item: 'mekanism:raw_tin' }, [
                        { id: 'mekanism:dust_tin', count: 1 },
                        { id: 'mekanism:dust_tin', count: 1, chance: 0.75 }
                    ]])
                }
            }
            if (Item.exists('mekanism:dust_iron')) {
                millSpecs.push(['iron_dust', { tag: 'c:ingots/iron' }, [{ id: 'mekanism:dust_iron', count: 1 }]])
            }
            for (var ms = 0; ms < millSpecs.length; ms++) {
                event.custom({
                    type: 'create:milling',
                    ingredients: [millSpecs[ms][1]],
                    processing_time: 80,
                    results: millSpecs[ms][2]
                }).id('cmnh:create_early/milling_' + millSpecs[ms][0])
            }

            // (c) 动力锯裁切铜线与钢杆
            if (Item.exists('immersiveengineering:wire_copper')) {
                event.custom({
                    type: 'create:cutting',
                    ingredients: [{ tag: 'c:plates/copper' }],
                    processing_time: 80,
                    results: [{ id: 'immersiveengineering:wire_copper', count: 2 }]
                }).id('cmnh:create_early/cutting_copper_wire')
            }
            if (Item.exists('immersiveengineering:stick_steel')) {
                event.custom({
                    type: 'create:cutting',
                    ingredients: [{ tag: 'c:ingots/steel' }],
                    processing_time: 80,
                    results: [{ id: 'immersiveengineering:stick_steel', count: 2 }]
                }).id('cmnh:create_early/cutting_steel_rod')
            }

            // (d) 动力搅拌：青铜粉、加热直熔青铜锭、水车冷法海带制干橡胶
            if (Item.exists('mekanism:dust_bronze')) {
                event.custom({
                    type: 'create:mixing',
                    ingredients: [
                        { tag: 'c:dusts/copper' },
                        { tag: 'c:dusts/copper' },
                        { tag: 'c:dusts/copper' },
                        { tag: 'c:dusts/tin' }
                    ],
                    results: [{ id: 'mekanism:dust_bronze', count: 4 }]
                }).id('cmnh:create_early/mixing_bronze_dust')
            }

            event.custom({
                type: 'create:mixing',
                heat_requirement: 'heated',
                ingredients: [
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/copper' },
                    { tag: 'c:ingots/tin' }
                ],
                results: [{ id: BRONZE_OUT, count: 4 }]
            }).id('cmnh:create_early/heated_mixing_bronze_ingot')

            event.custom({
                type: 'create:mixing',
                ingredients: [
                    { item: 'minecraft:kelp' },
                    { item: 'minecraft:kelp' },
                    { tag: 'c:dusts/coal' },
                    { type: 'neoforge:single', amount: 250, fluid: 'minecraft:water' }
                ],
                results: [{ id: BELT_OUT, count: 2 }]
            }).id('cmnh:create_early/mixing_kelp_belt_connector')
        }

        // ── 6. 四路炼钢（余烬压印台 + 魔艺灌注 + 血祭坛 + 原始窑 + 沉浸高炉原生）与植魔白雏菊 ──
        if (Platform.isLoaded('embers') && Item.exists('embers:ingot_stamp')) {
            // 炼钢路线 D（余烬原生压印台，不依赖机械动力压板机压曙光石砧）：
            // 180 mB 熔融铁（2 铁锭）+ 1 焦炭 + 铸锭模具 → 2 钢锭（等价 4 铁 + 2 焦炭 → 4 钢）
            event.custom({
                type: 'embers:stamping',
                fluid: {
                    amount: 180,
                    tag: 'c:molten_iron'
                },
                input: {
                    tag: 'c:coal_coke'
                },
                stamp: {
                    item: 'embers:ingot_stamp'
                },
                output: {
                    id: STEEL_OUT,
                    count: 2
                }
            }).id('cmnh:embers_early/stamping_steel_ingot')
        }

        if (Platform.isLoaded('botania')) {
            // 白雏菊点化红砖块 → 卡米尼特砖块
            if (Item.exists('embers:caminite_bricks')) {
                event.custom({
                    type: 'botania:pure_daisy',
                    input: {
                        type: 'botania:block',
                        block: 'minecraft:bricks'
                    },
                    output: {
                        type: 'botania:state',
                        state: { Name: 'embers:caminite_bricks' }
                    },
                    time: 150
                }).id('cmnh:botania_early/pure_daisy_caminite_bricks')
            }

            // 白雏菊点化煤炭块 → 焦炭块
            if (Item.exists('tfmg:coal_coke_block')) {
                event.custom({
                    type: 'botania:pure_daisy',
                    input: {
                        type: 'botania:block',
                        block: 'minecraft:coal_block'
                    },
                    output: {
                        type: 'botania:state',
                        state: { Name: 'tfmg:coal_coke_block' }
                    },
                    time: 150
                }).id('cmnh:botania_early/pure_daisy_coke_block')
            }
        }

        if (Platform.isLoaded('ars_nouveau')) {
            // 炼钢路线 B（新生魔艺灌注室）：铁块 + 3 基座焦炭 + 500 魔源 → 6 钢锭
            event.custom({
                type: 'ars_nouveau:imbuement',
                input: { item: 'minecraft:iron_block' },
                output: { id: STEEL_OUT, count: 6 },
                pedestalItems: [
                    { tag: 'c:coal_coke' },
                    { tag: 'c:coal_coke' },
                    { tag: 'c:coal_coke' }
                ],
                source: 500
            }).id('cmnh:ars_early/imbuement_early_steel')
        }

        if (Platform.isLoaded('neovitae')) {
            // 炼钢路线 C（0 级命血祭坛）：铁块 + 1,500 LP → 6 钢锭
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 1500,
                craftSpeed: 15,
                drainSpeed: 10,
                input: { item: 'minecraft:iron_block' },
                minTier: 0,
                output: { count: 6, id: STEEL_OUT }
            }).id('cmnh:neovitae_early/altar_blood_steel')

            if (Item.exists('embers:caminite_bricks')) {
                event.custom({
                    type: 'neovitae:ara_vitae_recipe',
                    bloodNeeded: 400,
                    craftSpeed: 10,
                    drainSpeed: 10,
                    input: { item: 'minecraft:bricks' },
                    minTier: 0,
                    output: { count: 2, id: 'embers:caminite_bricks' }
                }).id('cmnh:neovitae_early/altar_caminite_bricks')
            }
        }
    })

    // ═══════════════════════════════════════════════════════════════
    // 二、星隙光幕嬗变音效与粒子反馈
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
                var rlObj = machine.getRecipeLogic()
                working = rlObj != null && rlObj.isWorking()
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
        '§e奶娃上岗：§f已坐镇护符栏！只要产线不断，打工人永不眠！',
        '§e奶娃沉思：§f急迫、迅捷加管饱，今天又是高效搓产线的一天！',
        '§e奶娃沉思：§f炼钢有四条路，挑最顺手的一条跑通就够了！',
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
