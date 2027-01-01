// 神秘学（Occultism）× 命血术（Neo Vitae）× 奥术 ME × AE2 附属联动配方脚本

ServerEvents.recipes(function (event) {
    // 1. Applied Mekanistics 化学品元件外壳分期对齐（对齐中后期工业铝板）
    if (Platform.isLoaded('appmek')) {
        event.remove({ id: 'appmek:chemical_cell_housing' })
        event.shaped('appmek:chemical_cell_housing', [
            'QMQ',
            'M M',
            'AAA'
        ], {
            Q: 'ae2:quartz_glass',
            M: 'mekanism:alloy_infused',
            A: '#c:plates/aluminum'
        }).id('cmnh:appmek/chemical_cell_housing')
    }

    // Applied Botanics 创造魔力元件防御性移除，并修复 1.21.1 盖亚之魂 ID 变更导致的魔力元件外壳断链
    if (Platform.isLoaded('appbot')) {
        if (Item.exists('appbot:creative_mana_cell')) {
            event.remove({ output: 'appbot:creative_mana_cell' })
        }
        if (Platform.isLoaded('botania')) {
            event.remove({ id: 'appbot:mana_cell_housing' })
            event.shaped('appbot:mana_cell_housing', [
                'QSQ',
                'S S',
                'III'
            ], {
                Q: 'ae2:quartz_glass',
                S: 'botania:gaia_spirit',
                I: 'botania:manasteel_ingot'
            }).id('cmnh:appbot/mana_cell_housing')
        }
    }

    // Mystical Agradditions 盖亚之魂精华合成修复（botania:life_essence -> botania:gaia_spirit）
    if (Platform.isLoaded('mysticalagradditions') && Platform.isLoaded('botania') && Item.exists('mysticalagriculture:gaia_spirit_essence')) {
        event.shaped('3x botania:gaia_spirit', [
            'EEE',
            'EEE',
            'EEE'
        ], {
            E: 'mysticalagriculture:gaia_spirit_essence'
        }).id('cmnh:mysticalagradditions/essence_gaia_spirit')
    }

    // 2. 神秘学 × 新生魔艺：灵火魔源同调配方（魔源宝石块 → 2× 灵气调谐宝石）
    if (Platform.isLoaded('occultism') && Platform.isLoaded('ars_nouveau')) {
        event.custom({
            type: 'occultism:spirit_fire',
            ingredient: {
                item: 'ars_nouveau:source_gem_block'
            },
            result: {
                count: 2,
                id: 'occultism:spirit_attuned_gem'
            }
        }).id('cmnh:spirit_fire/spirit_attuned_gem_from_source_block')
    }

    // 3. 五脉高产奥术智能线缆批量配方（4× 福鲁伊克斯玻璃线缆 + 五脉基础核心 + 红石 → 12× 奥术智能线缆）
    if (
        Platform.isLoaded('arcanegrid') &&
        Platform.isLoaded('botania') &&
        Platform.isLoaded('occultism') &&
        Platform.isLoaded('neovitae')
    ) {
        event.shaped('12x arcanegrid:arcane_smart_cable', [
            'CSC',
            'MRV',
            'COC'
        ], {
            C: 'ae2:fluix_glass_cable',
            S: 'ars_nouveau:source_gem',
            M: 'botania:manasteel_ingot',
            R: 'minecraft:redstone',
            V: 'neovitae:tabula_rasa',
            O: 'occultism:spirit_attuned_gem'
        }).id('cmnh:arcanegrid/fivefold_smart_cable_batch')
    }

    // 4. Ars Énergistique / Applied Pneumatics / Applied Oritech 三大 AE2 附属分期与奥术星网联动对齐
    if (Platform.isLoaded('arseng') && Platform.isLoaded('ars_nouveau')) {
        event.shaped('arseng:source_cell_housing', [
            'QSQ',
            'S S',
            'AAA'
        ], {
            Q: 'ae2:quartz_glass',
            S: 'ars_nouveau:source_gem',
            A: '#c:plates/aluminum'
        }).id('cmnh:arseng/source_cell_housing_mv')
    }

    if (Platform.isLoaded('applied_oritech') && Platform.isLoaded('oritech') && Platform.isLoaded('arcanegrid')) {
        event.remove({ id: 'applied_oritech:me_dock' })
        event.shaped('applied_oritech:me_dock', [
            'PCP',
            'KEK',
            'LML'
        ], {
            P: 'oritech:plastic_sheet',
            C: 'oritech:processing_unit',
            K: 'arcanegrid:arcane_smart_cable',
            E: 'oritech:machine_extender',
            L: 'ae2:logic_processor',
            M: 'oritech:machine_core_3'
        }).id('cmnh:applied_oritech/me_dock')
    }

    if (Platform.isLoaded('appliedpneumatics') && Platform.isLoaded('pneumaticcraft') && Platform.isLoaded('arcanegrid')) {
        event.shaped('appliedpneumatics:me_pressure_interface_block', [
            'WTW',
            'KPK',
            'WEW'
        ], {
            W: 'pneumaticcraft:pressure_chamber_wall',
            T: 'pneumaticcraft:advanced_pressure_tube',
            K: 'arcanegrid:arcane_smart_cable',
            P: 'pneumaticcraft:printed_circuit_board',
            E: 'ae2:engineering_processor'
        }).id('cmnh:appliedpneumatics/me_pressure_interface_arcane')
    }

    // 5. 血魔法附属 Animus（血魂苏生）× 新生魔艺 × 钢铁重工联动补完
    if (Platform.isLoaded('animusnv') && Platform.isLoaded('neovitae')) {
        if (Platform.isLoaded('ars_nouveau') && Item.exists('animusnv:blood_infused_spellbook')) {
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 8000,
                craftSpeed: 20,
                drainSpeed: 20,
                input: { item: 'ars_nouveau:apprentice_spell_book' },
                minTier: 2,
                output: {
                    count: 1,
                    id: 'animusnv:blood_infused_spellbook'
                }
            }).id('cmnh:animusnv/blood_infused_spellbook_from_ars')
        }

        // 血染能源炉（LP 魂网直转 FE 电力）工业魔导互通配方
        if (Item.exists('animusnv:sanguine_dynamo')) {
            event.custom({
                type: 'neovitae:hellfire_forge',
                drain: 80.0,
                minDrain: 240.0,
                inputs: [
                    { item: 'neovitae:tabula_animata' },
                    { item: 'tfmg:steel_casing' },
                    { item: 'create:precision_mechanism' },
                    { item: 'minecraft:redstone_block' }
                ],
                output: { count: 1, id: 'animusnv:sanguine_dynamo' }
            }).id('cmnh:animusnv/sanguine_dynamo_industrial')
        }
    }

    // 6. 动力魔灵工程（Create: Occult Engineering）× 银铜合金 & 命血台桌燃素提纯联动
    if (Platform.isLoaded('occultengineering') && Platform.isLoaded('create') && Platform.isLoaded('occultism')) {
        event.custom({
            type: 'create:mixing',
            heat_requirement: 'heated',
            ingredients: [
                { tag: 'c:ingots/silver' },
                { tag: 'c:ingots/silver' },
                { tag: 'c:ingots/copper' },
                { item: 'occultism:otherworld_ashes' }
            ],
            results: [
                { id: 'occultengineering:sterling_silver_ingot', count: 3 }
            ]
        }).id('cmnh:occultengineering/mixing_sterling_silver')

        if (Platform.isLoaded('neovitae') && Item.exists('occultengineering:phlogiston')) {
            event.custom({
                type: 'neovitae:alchemytable',
                input: [
                    { item: 'occultism:otherworld_ashes' },
                    { item: 'minecraft:blaze_powder' },
                    { item: 'neovitae:sulfur' },
                    { item: 'ars_nouveau:source_gem' }
                ],
                output: { count: 4, id: 'occultengineering:phlogiston' },
                syphon: 600,
                ticks: 100,
                upgradeLevel: 2
            }).id('cmnh:occultengineering/alchemy_phlogiston')
        }
    }

    // 7. 奥瑞科技拓展（Oritech Things）× AE2 量子奇点 / 血魔法转位焦点 / 坚钢合金联动
    if (Platform.isLoaded('oritechthings') && Platform.isLoaded('oritech')) {
        if (Item.exists('oritechthings:addon_block_cross_dimensional') && Platform.isLoaded('neovitae')) {
            event.custom({
                type: 'oritech:assembler',
                ingredients: [
                    { item: 'oritech:machine_core_5' },
                    { item: 'oritech:superconductor' },
                    { item: 'ae2:quantum_entangled_singularity' },
                    { item: 'neovitae:teleposer_focus' }
                ],
                results: [
                    { id: 'oritechthings:addon_block_cross_dimensional', count: 1 }
                ],
                time: 240
            }).id('cmnh:oritechthings/cross_dimensional_teleposer')
        }

        if (Item.exists('oritechthings:accelerator_magnetic_field')) {
            event.custom({
                type: 'oritech:assembler',
                ingredients: [
                    { item: 'oritech:duratium_ingot' },
                    { item: 'oritech:superconductor' },
                    { item: 'mekanism:alloy_reinforced' },
                    { item: 'oritech:magnetic_coil' }
                ],
                results: [
                    { id: 'oritechthings:accelerator_magnetic_field', count: 2 }
                ],
                time: 180
            }).id('cmnh:oritechthings/accelerator_magnetic_field_duratium')
        }
    }

    // 8. 空中厕所（PoopSky）× 苍蝇冲击（Flyimpact）× 通用粪便（Mekanism Poop）× 万机星穹传送门大便闭环联动
    if (Platform.isLoaded('poopsky')) {
        if (Item.exists('poopsky:jinkela') && Platform.isLoaded('neovitae')) {
            event.shapeless('6x poopsky:jinkela', [
                'poopsky:shit',
                'neovitae:saltpeter',
                'mysticalagriculture:prudentium_essence'
            ]).id('cmnh:poopsky/jinkela_from_wanji_shit')
        }

        if (Platform.isLoaded('flyimpact') && Item.exists('flyimpact:iron_fly_barrel')) {
            event.shaped('flyimpact:iron_fly_barrel', [
                'PIP',
                'SFS',
                'PCP'
            ], {
                P: 'create:iron_sheet',
                I: 'poopsky:shit',
                S: 'flyimpact:copper_fly_barrel',
                F: 'create:andesite_alloy',
                C: 'create:cogwheel'
            }).id('cmnh:flyimpact/iron_fly_barrel_industrial')
        }

        if (Platform.isLoaded('mekanismpoop') && Item.exists('mekanismpoop:poop_ingot')) {
            event.recipes.cmnh.starfire_primitive_kiln()
                .duration(200)
                .inputItems('2x poopsky:shit')
                .inputItems('#c:ingots/osmium')
                .inputItems('#c:coal_coke')
                .outputItems('2x mekanismpoop:poop_ingot')
                .id('cmnh:mekanismpoop/kiln_poop_ingot')
        }

        // 修复 flyimpact 截胡龙息辣椒喂食导致红苍蝇无获取途径：
        // 1) 堆粪桶岩浆原生转化：普通苍蝇 -> 红苍蝇
        if (Item.exists('poopsky:fly')) {
            event.custom({
                type: 'poopsky:compooper',
                fluid_type: 'lava',
                input: {
                    id: 'poopsky:fly',
                    count: 1,
                    components: {
                        'poopsky:fly_type': 'normal'
                    }
                },
                output: {
                    id: 'poopsky:fly',
                    count: 1,
                    components: {
                        'poopsky:fly_type': 'red'
                    }
                }
            }).id('cmnh:poopsky/compooper_lava_fly_normal_to_red')
        }

        // 2) 繁育箱原生兜底：辣椒苍蝇 + 普通苍蝇 -> 红苍蝇（仅当 flyimpact 存在时注册）
        if (Platform.isLoaded('flyimpact') && Item.exists('poopsky:fly')) {
            event.custom({
                type: 'poopsky:breeding_chest',
                parent1: 'chili',
                parent2: 'normal',
                result: 'red',
                chance: 1.0
            }).id('cmnh:poopsky/breeding_chest_chili_normal_to_red')
        }
    }
})
