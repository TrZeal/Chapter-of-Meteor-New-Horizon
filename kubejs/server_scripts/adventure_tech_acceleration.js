// KubeJS 7 / NeoForge 1.21.1
// 冒险 ↔ 科技高收益双向加速回路（不卡主线，全部为高性价比工业加速 / 战利品反哺 / 脸黑兜底）

ServerEvents.recipes(event => {
    // ──────────────────────────────────────────────────────────────────
    // 一、末地创世（End Remastered）防脸黑科技兜底配方（气动压力室 3.5 bar）
    // ──────────────────────────────────────────────────────────────────
    if (Platform.isLoaded('endrem') && Platform.isLoaded('pneumaticcraft')) {
        // 邪恶之眼（原需满级牧师交易）→ 压力室高压融合
        if (Item.exists('endrem:evil_eye')) {
            event.custom({
                type: 'pneumaticcraft:pressure_chamber',
                inputs: [
                    { count: 1, item: 'minecraft:ender_eye' },
                    { count: 2, item: 'minecraft:emerald_block' },
                    { count: 1, item: 'minecraft:totem_of_undying' },
                    { count: 2, item: 'pneumaticcraft:printed_circuit_board' }
                ],
                pressure: 3.5,
                results: [{ count: 1, id: 'endrem:evil_eye' }]
            }).id('cmnh:adv_tech/endrem_evil_eye_pressure')
        }
        // 神秘之眼（原需附魔台随机触发）→ 压力室高压融合
        if (Item.exists('endrem:cryptic_eye')) {
            event.custom({
                type: 'pneumaticcraft:pressure_chamber',
                inputs: [
                    { count: 1, item: 'minecraft:ender_eye' },
                    { count: 4, item: 'minecraft:lapis_block' },
                    { count: 2, item: 'ars_nouveau:source_gem_block' },
                    { count: 2, item: 'pneumaticcraft:printed_circuit_board' }
                ],
                pressure: 3.5,
                results: [{ count: 1, id: 'endrem:cryptic_eye' }]
            }).id('cmnh:adv_tech/endrem_cryptic_eye_pressure')
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 二、科技加速冒险（奥瑞铸造炉高效冶炼莱特兰神金 + MI 装配机古遗物材料升阶）
    // ──────────────────────────────────────────────────────────────────
    if (Platform.isLoaded('oritech') && Platform.isLoaded('l2complements')) {
        // 生命锭：1 生命精华 + 2 金锭 → 2 生命锭（翻倍高产）
        if (Item.exists('l2complements:totemic_gold_ingot') && Item.exists('l2complements:life_essence')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'l2complements:life_essence' },
                    { tag: 'c:ingots/gold' }
                ],
                results: [{ count: 2, id: 'l2complements:totemic_gold_ingot' }],
                time: 120
            }).id('cmnh:adv_tech/l2_totemic_gold_foundry')
        }
        // 海神锭：1 海洋之心 + 1 奥瑞坚金 → 2 海神锭
        if (Item.exists('l2complements:poseidite_ingot')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'minecraft:heart_of_the_sea' },
                    { item: 'oritech:adamant_ingot' }
                ],
                results: [{ count: 2, id: 'l2complements:poseidite_ingot' }],
                time: 140
            }).id('cmnh:adv_tech/l2_poseidite_foundry')
        }
        // 潜影锭：1 潜影壳 + 1 下界合金锭 → 2 潜影锭
        if (Item.exists('l2complements:shulkerate_ingot')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'minecraft:shulker_shell' },
                    { item: 'minecraft:netherite_ingot' }
                ],
                results: [{ count: 2, id: 'l2complements:shulkerate_ingot' }],
                time: 160
            }).id('cmnh:adv_tech/l2_shulkerate_foundry')
        }
        // 幽匿锭：1 回响碎片 + 1 奥瑞坚钢 → 2 幽匿锭
        if (Item.exists('l2complements:sculkium_ingot')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'minecraft:echo_shard' },
                    { item: 'oritech:duratium_ingot' }
                ],
                results: [{ count: 2, id: 'l2complements:sculkium_ingot' }],
                time: 180
            }).id('cmnh:adv_tech/l2_sculkium_foundry')
        }
    }

    // 古遗物经验 & 词条充能水晶跨阶升级（MI 装配机，4 个低阶 + 对应阶段电路 → 1 个高阶）
    if (Platform.isLoaded('modern_industrialization') && Platform.isLoaded('l2artifacts')) {
        var upgradeSteps = [
            { from: 1, to: 2, circuit: 'modern_industrialization:analog_circuit', eu: 8 },
            { from: 2, to: 3, circuit: 'modern_industrialization:electronic_circuit', eu: 16 },
            { from: 3, to: 4, circuit: 'modern_industrialization:digital_circuit', eu: 32 },
            { from: 4, to: 5, circuit: 'modern_industrialization:quantum_circuit', eu: 64 }
        ]
        upgradeSteps.forEach(step => {
            ['artifact_experience', 'boost_main', 'boost_sub'].forEach(kind => {
                var inId = `l2artifacts:${kind}_${step.from}`
                var outId = `l2artifacts:${kind}_${step.to}`
                if (Item.exists(inId) && Item.exists(outId)) {
                    event.custom({
                        type: 'modern_industrialization:assembler',
                        eu: step.eu,
                        duration: 160,
                        item_inputs: [
                            { item: inId, amount: 4 },
                            { item: step.circuit, amount: 1 }
                        ],
                        item_outputs: [{ item: outId, amount: 1 }]
                    }).id(`cmnh:adv_tech/l2_${kind}_${step.from}_to_${step.to}`)
                }
            })
        })
    }

    // ──────────────────────────────────────────────────────────────────
    // 三、冒险加速科技（毒化洞穴高倍核燃料 + 秘境/洞穴/Boss 掉落直出高性价比超频升级）
    // ──────────────────────────────────────────────────────────────────
    if (Platform.isLoaded('alexscaves')) {
        // 1 颗 Alex 毒化铀晶 → Mekanism 富集仓 4× 黄饼
        if (Platform.isLoaded('mekanism') && Item.exists('mekanism:yellow_cake_uranium')) {
            event.custom({
                type: 'mekanism:enriching',
                input: { count: 1, item: 'alexscaves:uranium' },
                output: { count: 4, id: 'mekanism:yellow_cake_uranium' }
            }).id('cmnh:adv_tech/alex_uranium_to_yellow_cake')
        }
        // 1 颗 Alex 毒化铀晶 + 2 铁板 → MI 装配机直出 2× 铀燃料棒（跳过漫长离心浓缩）
        if (Platform.isLoaded('modern_industrialization') && Item.exists('modern_industrialization:uranium_fuel_rod')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 32,
                duration: 200,
                item_inputs: [
                    { item: 'alexscaves:uranium', amount: 2 },
                    { item: 'modern_industrialization:steel_plate', amount: 4 }
                ],
                item_outputs: [{ item: 'modern_industrialization:uranium_fuel_rod', amount: 2 }]
            }).id('cmnh:adv_tech/alex_uranium_to_mi_fuel_rod')
        }
    }

    // 秘境古遗物经验 + 冒险首领/洞穴掉落 → MI 五阶超频升级 2× 高性价比捷径
    if (Platform.isLoaded('modern_industrialization') && Platform.isLoaded('l2artifacts')) {
        event.shaped('2x modern_industrialization:basic_upgrade', [
            'SES',
            'ACA',
            'SES'
        ], {
            S: 'modern_industrialization:steel_plate',
            E: 'l2artifacts:artifact_experience_1',
            A: 'modern_industrialization:analog_circuit',
            C: 'minecraft:redstone_block'
        }).id('cmnh:adv_tech/mi_basic_upgrade_shortcut')

        event.shaped('2x modern_industrialization:advanced_upgrade', [
            'AEA',
            'ICI',
            'AEA'
        ], {
            A: 'modern_industrialization:aluminum_plate',
            E: 'l2artifacts:artifact_experience_2',
            I: Item.exists('irons_spellbooks:arcane_ingot') ? 'irons_spellbooks:arcane_ingot' : 'modern_industrialization:electronic_circuit',
            C: 'modern_industrialization:electronic_circuit'
        }).id('cmnh:adv_tech/mi_advanced_upgrade_shortcut')

        event.shaped('2x modern_industrialization:turbo_upgrade', [
            'RER',
            'BCB',
            'RER'
        ], {
            R: Item.exists('alexscaves:scarlet_neodymium_ingot') ? 'alexscaves:scarlet_neodymium_ingot' : 'modern_industrialization:titanium_plate',
            B: Item.exists('alexscaves:azure_neodymium_ingot') ? 'alexscaves:azure_neodymium_ingot' : 'modern_industrialization:titanium_plate',
            E: 'l2artifacts:artifact_experience_3',
            C: 'modern_industrialization:digital_circuit'
        }).id('cmnh:adv_tech/mi_turbo_upgrade_shortcut')

        event.shaped('2x modern_industrialization:highly_advanced_upgrade', [
            'TET',
            'PCP',
            'TET'
        ], {
            T: Item.exists('alexscaves:tectonic_shard') ? 'alexscaves:tectonic_shard' : 'modern_industrialization:tungsten_plate',
            E: 'l2artifacts:artifact_experience_4',
            P: 'modern_industrialization:processing_unit',
            C: 'modern_industrialization:iridium_plate'
        }).id('cmnh:adv_tech/mi_highly_advanced_upgrade_shortcut')

        event.shaped('modern_industrialization:quantum_upgrade', [
            'QEQ',
            'MCM',
            'QEQ'
        ], {
            Q: 'modern_industrialization:quantum_circuit',
            E: 'l2artifacts:artifact_experience_5',
            M: Item.exists('l2hostility:chaos_ingot') ? 'l2hostility:chaos_ingot' : 'avaritia:crystal_matrix_ingot',
            C: 'oritech:superconductor'
        }).id('cmnh:adv_tech/mi_quantum_upgrade_shortcut')
    }

    // 秘境古遗物经验 → 奥瑞科技速度插件 & 效率插件 2× 捷径
    if (Platform.isLoaded('oritech') && Platform.isLoaded('l2artifacts')) {
        event.shaped('2x oritech:machine_speed_addon', [
            'BEB',
            'CMC',
            'BEB'
        ], {
            B: 'oritech:biosteel_ingot',
            E: 'l2artifacts:artifact_experience_2',
            C: 'oritech:magnetic_coil',
            M: 'oritech:motor'
        }).id('cmnh:adv_tech/oritech_speed_addon_shortcut')

        event.shaped('2x oritech:machine_efficiency_addon', [
            'BEB',
            'SMS',
            'BEB'
        ], {
            B: 'oritech:biosteel_ingot',
            E: 'l2artifacts:artifact_experience_2',
            S: 'ars_nouveau:source_gem',
            M: 'oritech:machine_core_2'
        }).id('cmnh:adv_tech/oritech_efficiency_addon_shortcut')
    }

    // ──────────────────────────────────────────────────────────────────
    // 四、灵灾（Malum）× 诡厄巫法（Goety）× 铁魔法（Iron's Spells）工业化高产加速
    // （首次经对应魔法仪式/探险获取样本后，可用奥瑞铸造炉/MI 装配机工业化翻倍冶炼）
    // ──────────────────────────────────────────────────────────────────
    if (Platform.isLoaded('oritech')) {
        // 灵灾 · 魂染钢锭（MI 钢锭 + 奥术精魂 → 2× 魂染钢锭）
        if (Item.exists('malum:soul_stained_steel_ingot') && Item.exists('malum:arcane_spirit')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'modern_industrialization:steel_ingot' },
                    { item: 'malum:arcane_spirit' }
                ],
                results: [{ count: 2, id: 'malum:soul_stained_steel_ingot' }],
                time: 100
            }).id('cmnh:adv_tech/malum_soul_steel_foundry')
        }
        // 灵灾 · 神圣金锭（金锭 + 神圣精魂 → 2× 神圣金锭）
        if (Item.exists('malum:hallowed_gold_ingot') && Item.exists('malum:sacred_spirit')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { tag: 'c:ingots/gold' },
                    { item: 'malum:sacred_spirit' }
                ],
                results: [{ count: 2, id: 'malum:hallowed_gold_ingot' }],
                time: 100
            }).id('cmnh:adv_tech/malum_hallowed_gold_foundry')
        }
        // 诡厄巫法 · 诅咒金属锭（MI 钢锭 + 灵质 → 2× 诅咒金属锭）
        if (Item.exists('goety:cursed_ingot') && Item.exists('goety:ectoplasm')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'modern_industrialization:steel_ingot' },
                    { item: 'goety:ectoplasm' }
                ],
                results: [{ count: 2, id: 'goety:cursed_ingot' }],
                time: 100
            }).id('cmnh:adv_tech/goety_cursed_ingot_foundry')
        }
        // 诡厄巫法 · 黑暗金属锭（诅咒金属锭 + 暗影精粹 → 2× 黑暗金属锭）
        if (Item.exists('goety:dark_ingot') && Item.exists('goety:shadow_essence')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'goety:cursed_ingot' },
                    { item: 'goety:shadow_essence' }
                ],
                results: [{ count: 2, id: 'goety:dark_ingot' }],
                time: 140
            }).id('cmnh:adv_tech/goety_dark_ingot_foundry')
        }
        // 铁魔法 · 奥术锭（金锭 + 奥术源质 → 2× 奥术锭）
        if (Item.exists('irons_spellbooks:arcane_ingot') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { tag: 'c:ingots/gold' },
                    { item: 'irons_spellbooks:arcane_essence' }
                ],
                results: [{ count: 2, id: 'irons_spellbooks:arcane_ingot' }],
                time: 100
            }).id('cmnh:adv_tech/irons_arcane_ingot_foundry')
        }
        // 铁魔法 · 炽金锭（下界合金锭 + 灰烬源质 → 2× 炽金锭）
        if (Item.exists('irons_spellbooks:pyrium_ingot') && Item.exists('irons_spellbooks:cinder_essence')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'minecraft:netherite_ingot' },
                    { item: 'irons_spellbooks:cinder_essence' }
                ],
                results: [{ count: 2, id: 'irons_spellbooks:pyrium_ingot' }],
                time: 160
            }).id('cmnh:adv_tech/irons_pyrium_ingot_foundry')
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 五、上游断链修复 + 衍生秘术 × 现代工业化/奥瑞科技/气动工艺双向加速回路
    // ──────────────────────────────────────────────────────────────────

    // 5.1 修复上游配方断链：
    // - 异律石「锋刀誓言符文」原引用 Malum 旧 ID rune_of_sacrificial_empowerment，补正为 1.8.2 的 rune_of_radial_empowerment
    if (Platform.isLoaded('malstone') && Platform.isLoaded('malum') && Item.exists('malstone:blade_dath') && Item.exists('malum:rune_of_radial_empowerment')) {
        event.custom({
            type: 'malum:runeworking',
            input: { count: 1, item: 'malum:rune_of_radial_empowerment' },
            secondaryInput: { count: 6, item: 'malum:malignant_pewter_ingot' },
            result: { count: 1, id: 'malstone:blade_dath' },
            soundType: 'malum:runic_workbench_shapes_void_rune'
        }).id('cmnh:adv_tech/malstone_blade_dath_fix')
    }

    // - 灾变：法术书「深渊术士护腿」锻造台配方原误产靴子，修正产出为深渊术士护腿
    if (Platform.isLoaded('cataclysm_spellbooks') && Item.exists('cataclysm_spellbooks:abyssal_warlock_leggings') && Item.exists('cataclysm_spellbooks:abyssal_rune')) {
        event.remove({ id: 'cataclysm_spellbooks:smithing/abyssal_warloock_leggings_smithing' })
        event.custom({
            type: 'minecraft:smithing_transform',
            template: { item: 'cataclysm_spellbooks:abyssal_rune' },
            base: { tag: 'irons_spellbooks:wizard_base_leggings' },
            addition: { item: 'irons_spellbooks:arcane_essence' },
            result: { count: 1, id: 'cataclysm_spellbooks:abyssal_warlock_leggings' }
        }).id('cmnh:adv_tech/cataclysm_abyssal_warlock_leggings_smithing_fix')
    }

    // 5.2 灵灾与铁魔法高阶金属工业翻倍冶炼（奥瑞铸造炉）
    if (Platform.isLoaded('oritech')) {
        // 恶念白镴锭：恶念之铅 + 魂染钢锭 → 2× 恶念白镴锭（服务量子框架与异律石高阶饰品）
        if (Item.exists('malum:malignant_pewter_ingot') && Item.exists('malum:malignant_lead') && Item.exists('malum:soul_stained_steel_ingot')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'malum:malignant_lead' },
                    { item: 'malum:soul_stained_steel_ingot' }
                ],
                results: [{ count: 2, id: 'malum:malignant_pewter_ingot' }],
                time: 160
            }).id('cmnh:adv_tech/malum_malignant_pewter_foundry')
        }
        // 秘银锭：秘银碎片 + 奥术锭 → 2× 秘银锭
        if (Item.exists('irons_spellbooks:mithril_ingot') && Item.exists('irons_spellbooks:mithril_scrap') && Item.exists('irons_spellbooks:arcane_ingot')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'irons_spellbooks:mithril_scrap' },
                    { item: 'irons_spellbooks:arcane_ingot' }
                ],
                results: [{ count: 2, id: 'irons_spellbooks:mithril_ingot' }],
                time: 140
            }).id('cmnh:adv_tech/irons_mithril_ingot_foundry')
        }
        // 远古琥珀：远古金属锭 + 骸龙骨 → 2× 远古琥珀（无需烧毁珍贵沙漠法术书）
        if (Item.exists('cataclysm_spellbooks:ancient_amber') && Item.exists('cataclysm:ancient_metal_ingot') && Item.exists('cataclysm:koboleton_bone')) {
            event.custom({
                type: 'oritech:foundry',
                ingredients: [
                    { item: 'cataclysm:ancient_metal_ingot' },
                    { item: 'cataclysm:koboleton_bone' }
                ],
                results: [{ count: 2, id: 'cataclysm_spellbooks:ancient_amber' }],
                time: 120
            }).id('cmnh:adv_tech/cataclysm_ancient_amber_foundry')
        }
    }

    // 5.3 灾变：法术书 · 机械秘术工业产线（MI 装配机 + 奥瑞装配器）
    if (Platform.isLoaded('cataclysm_spellbooks') && Platform.isLoaded('modern_industrialization')) {
        // 奥术齿轮高效产线：2× 奥术锭 + 2× 红石 + 1× 奥术源质 → 4× 奥术齿轮
        if (Item.exists('cataclysm_spellbooks:arcane_cog') && Item.exists('irons_spellbooks:arcane_ingot') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 16,
                duration: 120,
                item_inputs: [
                    { item: 'irons_spellbooks:arcane_ingot', amount: 2 },
                    { item: 'minecraft:redstone', amount: 2 },
                    { item: 'irons_spellbooks:arcane_essence', amount: 1 }
                ],
                item_outputs: [{ item: 'cataclysm_spellbooks:arcane_cog', amount: 4 }]
            }).id('cmnh:adv_tech/cataclysm_arcane_cog_assembler')
        }
        // 机械秘术符文工业折扣：1 空白符文 + 3 奥术齿轮 + 1 电子电路 → 1 机械秘术符文
        if (Item.exists('cataclysm_spellbooks:technomancy_rune') && Item.exists('cataclysm_spellbooks:arcane_cog') && Item.exists('irons_spellbooks:blank_rune')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 32,
                duration: 160,
                item_inputs: [
                    { item: 'irons_spellbooks:blank_rune', amount: 1 },
                    { item: 'cataclysm_spellbooks:arcane_cog', amount: 3 },
                    { item: 'modern_industrialization:electronic_circuit', amount: 1 }
                ],
                item_outputs: [{ item: 'cataclysm_spellbooks:technomancy_rune', amount: 1 }]
            }).id('cmnh:adv_tech/technomancy_rune_assembler')
        }
    }

    // 5.4 诡厄灾变 · 构装与精华工业量产
    if (Platform.isLoaded('goety_cataclysm')) {
        if (Platform.isLoaded('modern_industrialization')) {
            // 机械铁块工业压合：4 铁板 + 4 红石 + 1 诅咒金属锭 → 2 机械铁块（供器械加工厂）
            if (Item.exists('goety_cataclysm:mechanized_iron_block') && Item.exists('goety:cursed_ingot')) {
                event.custom({
                    type: 'modern_industrialization:assembler',
                    eu: 16,
                    duration: 120,
                    item_inputs: [
                        { item: 'modern_industrialization:iron_plate', amount: 4 },
                        { item: 'minecraft:redstone', amount: 4 },
                        { item: 'goety:cursed_ingot', amount: 1 }
                    ],
                    item_outputs: [{ item: 'goety_cataclysm:mechanized_iron_block', amount: 2 }]
                }).id('cmnh:adv_tech/goety_cataclysm_mechanized_iron_assembler')
            }
            // 镀层下界合金块省料压合：2 下界合金锭 + 2 烈焰棒 + 1 黑曜石 → 2 镀层下界合金块
            if (Item.exists('goety_cataclysm:netherite_plating')) {
                event.custom({
                    type: 'modern_industrialization:assembler',
                    eu: 32,
                    duration: 180,
                    item_inputs: [
                        { item: 'minecraft:netherite_ingot', amount: 2 },
                        { item: 'minecraft:blaze_rod', amount: 2 },
                        { item: 'minecraft:obsidian', amount: 1 }
                    ],
                    item_outputs: [{ item: 'goety_cataclysm:netherite_plating', amount: 2 }]
                }).id('cmnh:adv_tech/goety_cataclysm_netherite_plating_assembler')
            }
        }
        // 渊没精华气动高压增殖（3.5 bar）：1 渊没精华 + 2 哭泣黑曜石 + 2 黑曜石 → 3 渊没精华（净赚 2 份）
        if (Platform.isLoaded('pneumaticcraft') && Item.exists('goety_cataclysm:abyss_essence')) {
            event.custom({
                type: 'pneumaticcraft:pressure_chamber',
                inputs: [
                    { count: 1, item: 'goety_cataclysm:abyss_essence' },
                    { count: 2, item: 'minecraft:crying_obsidian' },
                    { count: 2, item: 'minecraft:obsidian' }
                ],
                pressure: 3.5,
                results: [{ count: 3, id: 'goety_cataclysm:abyss_essence' }]
            }).id('cmnh:adv_tech/goety_cataclysm_abyss_essence_pressure')
        }
    }

    // 5.5 诡厄巫法 / 诡厄敌意 × 铁魔法化学精炼（MI 化学反应釜）
    if (Platform.isLoaded('modern_industrialization') && Platform.isLoaded('irons_spellbooks')) {
        // 灵质 + 奥术源质 → 稀有墨水 ×2
        if (Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:rare_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'modern_industrialization:chemical_reactor',
                eu: 16,
                duration: 160,
                item_inputs: [
                    { item: 'goety:ectoplasm', amount: 4 },
                    { item: 'irons_spellbooks:arcane_essence', amount: 4 },
                    { item: 'minecraft:glass_bottle', amount: 2 }
                ],
                item_outputs: [{ item: 'irons_spellbooks:rare_ink', amount: 2 }]
            }).id('cmnh:adv_tech/goety_ectoplasm_to_rare_ink')
        }
        // 暗影精粹 + 奥术源质 → 史诗墨水 ×2
        if (Item.exists('goety:shadow_essence') && Item.exists('irons_spellbooks:epic_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'modern_industrialization:chemical_reactor',
                eu: 32,
                duration: 200,
                item_inputs: [
                    { item: 'goety:shadow_essence', amount: 2 },
                    { item: 'irons_spellbooks:arcane_essence', amount: 4 },
                    { item: 'minecraft:glass_bottle', amount: 2 }
                ],
                item_outputs: [{ item: 'irons_spellbooks:epic_ink', amount: 2 }]
            }).id('cmnh:adv_tech/goety_shadow_essence_to_epic_ink')
        }
        // 下界炽焰炼狱「冷却的岩浆块」+ 灵质 + 烈焰粉 → 4× 灰烬源质（提纯炼狱余烬）
        if (Item.exists('goetyhostility:cooled_magma_block') && Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:cinder_essence')) {
            event.custom({
                type: 'modern_industrialization:chemical_reactor',
                eu: 32,
                duration: 180,
                item_inputs: [
                    { item: 'goetyhostility:cooled_magma_block', amount: 4 },
                    { item: 'goety:ectoplasm', amount: 2 },
                    { item: 'minecraft:blaze_powder', amount: 2 }
                ],
                item_outputs: [{ item: 'irons_spellbooks:cinder_essence', amount: 4 }]
            }).id('cmnh:adv_tech/goetyhostility_magma_to_cinder_essence')
        }
    }

    // 5.6 衍生秘术反哺科技主线高收益跳产红利
    if (Platform.isLoaded('modern_industrialization')) {
        // 机械秘术反哺：奥术齿轮 ×2 + 电子电路板 + 奥瑞硅片 → 2× MV 电子电路（大幅简化 MV 电子产线）
        if (Item.exists('cataclysm_spellbooks:arcane_cog') && Item.exists('oritech:silicon_wafer')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 16,
                duration: 160,
                item_inputs: [
                    { item: 'cataclysm_spellbooks:arcane_cog', amount: 2 },
                    { item: 'modern_industrialization:electronic_circuit_board', amount: 1 },
                    { item: 'oritech:silicon_wafer', amount: 1 }
                ],
                item_outputs: [{ item: 'modern_industrialization:electronic_circuit', amount: 2 }]
            }).id('cmnh:adv_tech/arcane_cog_to_mi_electronic_circuit')
        }
        // 诡厄灾变反哺：原始精粹 + 钛板 ×4 + 数字电路 ×2 → 4× MI 涡轮超频升级
        if (Item.exists('goety_cataclysm:primordial_essence')) {
            event.custom({
                type: 'modern_industrialization:assembler',
                eu: 64,
                duration: 240,
                item_inputs: [
                    { item: 'goety_cataclysm:primordial_essence', amount: 1 },
                    { item: 'modern_industrialization:titanium_plate', amount: 4 },
                    { item: 'modern_industrialization:digital_circuit', amount: 2 }
                ],
                item_outputs: [{ item: 'modern_industrialization:turbo_upgrade', amount: 4 }]
            }).id('cmnh:adv_tech/primordial_essence_to_mi_turbo_upgrade')
        }
    }

    // 异律石反哺奥瑞高阶产线：魂钢构件 + 5 阶机器核心 + 坚钢锭 ×2 → 2× 奥瑞 6 阶机器核心
    if (Platform.isLoaded('oritech') && Item.exists('malstone:soul_steel_components') && Item.exists('oritech:machine_core_6')) {
        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'malstone:soul_steel_components' },
                { item: 'oritech:machine_core_5' },
                { item: 'oritech:duratium_ingot' },
                { item: 'oritech:duratium_ingot' }
            ],
            results: [{ id: 'oritech:machine_core_6', count: 2 }],
            time: 180
        }).id('cmnh:adv_tech/malstone_soul_steel_to_oritech_core6')
    }
})
