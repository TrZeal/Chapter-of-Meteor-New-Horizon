// 三大新秘术（灵灾/异律石、诡厄及其三附属、铁魔法及其两附属）跨模组原生秘术联动脚本
// 原则：全部使用各模组自身原生工作台/祭坛/魔力池/灵魂火/灌注室，无无限循环刷物、无武器塞机器、无单输入冲突

ServerEvents.recipes(function (event) {
    var hasMalum = Platform.isLoaded('malum')
    var hasGoety = Platform.isLoaded('goety')
    var hasIrons = Platform.isLoaded('irons_spellbooks')
    var hasCataclysm = Platform.isLoaded('cataclysm')
    var hasCataSpell = Platform.isLoaded('cataclysm_spellbooks')
    var hasArs = Platform.isLoaded('ars_nouveau')
    var hasBotania = Platform.isLoaded('botania')
    var hasOccultism = Platform.isLoaded('occultism')
    var hasNeoVitae = Platform.isLoaded('neovitae')
    var hasMowzie = Platform.isLoaded('mowziesmobs')
    var hasL2Comp = Platform.isLoaded('l2complements')

    // ──────────────────────────────────────────────────────────────────
    // 一、灵灾 (Malum) ↔ 诡厄巫法 (Goety)：「灵魂同源」双轨互通
    // ──────────────────────────────────────────────────────────────────
    if (hasMalum && hasGoety) {
        // 1.1 诡厄灵魂吸收器：将多余灵灾精魂与精制灵魂石直接化作诡厄灵魂能量
        var basicSpirits = [
            'sacred_spirit',
            'wicked_spirit',
            'aerial_spirit',
            'aqueous_spirit',
            'earthen_spirit',
            'infernal_spirit'
        ]
        basicSpirits.forEach(function (name) {
            var id = 'malum:' + name
            if (Item.exists(id)) {
                event.custom({
                    type: 'goety:soul_absorber_recipes',
                    ingredient: { item: id },
                    soulIncrease: 15,
                    cookingtime: 40
                }).id('cmnh:arcane_synergy/goety_soul_absorber_' + name)
            }
        })
        if (Item.exists('malum:arcane_spirit')) {
            event.custom({
                type: 'goety:soul_absorber_recipes',
                ingredient: { item: 'malum:arcane_spirit' },
                soulIncrease: 25,
                cookingtime: 40
            }).id('cmnh:arcane_synergy/goety_soul_absorber_arcane_spirit')
        }
        if (Item.exists('malum:eldritch_spirit')) {
            event.custom({
                type: 'goety:soul_absorber_recipes',
                ingredient: { item: 'malum:eldritch_spirit' },
                soulIncrease: 40,
                cookingtime: 50
            }).id('cmnh:arcane_synergy/goety_soul_absorber_eldritch_spirit')
        }
        if (Item.exists('malum:refined_soulstone')) {
            event.custom({
                type: 'goety:soul_absorber_recipes',
                ingredient: { item: 'malum:refined_soulstone' },
                soulIncrease: 20,
                cookingtime: 60
            }).id('cmnh:arcane_synergy/goety_soul_absorber_refined_soulstone')
        }

        // 1.2 诡厄诅咒注入器：灵灾魔材向诡厄耗材高效嬗变
        if (Item.exists('malum:blighted_gunk') && Item.exists('goety:ectoplasm')) {
            event.custom({
                type: 'goety:cursed_infuser_recipes',
                ingredient: { item: 'malum:blighted_gunk' },
                result: { id: 'goety:ectoplasm', count: 2 },
                cookingTime: 80
            }).id('cmnh:arcane_synergy/cursed_infuser_blighted_to_ectoplasm')
        }
        if (Item.exists('malum:soul_stained_steel_ingot') && Item.exists('goety:cursed_ingot')) {
            event.custom({
                type: 'goety:cursed_infuser_recipes',
                ingredient: { item: 'malum:soul_stained_steel_ingot' },
                result: { id: 'goety:cursed_ingot', count: 2 },
                cookingTime: 100
            }).id('cmnh:arcane_synergy/cursed_infuser_soul_steel_to_cursed_ingot')
        }
        if (Item.exists('malum:astral_weave') && Item.exists('goety:magic_fabric')) {
            event.custom({
                type: 'goety:cursed_infuser_recipes',
                ingredient: { item: 'malum:astral_weave' },
                result: { id: 'goety:magic_fabric', count: 2 },
                cookingTime: 80
            }).id('cmnh:arcane_synergy/cursed_infuser_astral_weave_to_magic_fabric')
        }

        // 1.3 灵灾精魂祭坛：精魂凝炼诡厄灵质与暗影精粹
        if (Item.exists('malum:hex_ash') && Item.exists('goety:ectoplasm')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 2, item: 'minecraft:soul_sand' },
                extraInputs: [{ count: 2, item: 'malum:hex_ash' }],
                spirits: [
                    { type: 'malum:wicked', count: 4 },
                    { type: 'malum:aqueous', count: 2 }
                ],
                result: { count: 3, id: 'goety:ectoplasm' }
            }).id('cmnh:arcane_synergy/spirit_infusion_goety_ectoplasm')
        }
        if (Item.exists('malum:null_slate') && Item.exists('goety:ectoplasm') && Item.exists('goety:shadow_essence')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 2, item: 'goety:ectoplasm' },
                extraInputs: [{ count: 2, item: 'malum:null_slate' }],
                spirits: [
                    { type: 'malum:eldritch', count: 4 },
                    { type: 'malum:wicked', count: 4 }
                ],
                result: { count: 2, id: 'goety:shadow_essence' }
            }).id('cmnh:arcane_synergy/spirit_infusion_goety_shadow_essence')
        }

        // 1.4 灵灾哭泣之井：诡厄材料虚空垂怜转化
        if (Item.exists('goety:ectoplasm') && Item.exists('malum:void_salts')) {
            event.custom({
                type: 'malum:void_favor',
                input: { item: 'goety:ectoplasm' },
                result: { count: 1, id: 'malum:void_salts' }
            }).id('cmnh:arcane_synergy/void_favor_ectoplasm_to_void_salts')
        }
        if (Item.exists('goety:cursed_metal_block') && Item.exists('goety:shadow_essence')) {
            event.custom({
                type: 'malum:void_favor',
                input: { item: 'goety:cursed_metal_block' },
                result: { count: 2, id: 'goety:shadow_essence' }
            }).id('cmnh:arcane_synergy/void_favor_cursed_block_to_shadow_essence')
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 二、灵灾 (Malum) ↔ 铁魔法 (Iron's Spells) / 灾变法术书：「精魂刻符」
    // ──────────────────────────────────────────────────────────────────
    if (hasMalum && hasIrons) {
        // 2.1 精魂祭坛直炼铁魔法核心耗材（彻底补齐空白符文与冰封之骨原生手搓路线）
        if (Item.exists('malum:tainted_rock') && Item.exists('malum:refined_soulstone') && Item.exists('irons_spellbooks:blank_rune')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 4, item: 'malum:tainted_rock' },
                extraInputs: [{ count: 2, item: 'malum:refined_soulstone' }],
                spirits: [
                    { type: 'malum:arcane', count: 6 },
                    { type: 'malum:earthen', count: 4 }
                ],
                result: { count: 2, id: 'irons_spellbooks:blank_rune' }
            }).id('cmnh:arcane_synergy/spirit_infusion_irons_blank_rune')
        }
        if (Item.exists('irons_spellbooks:frozen_bone')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 4, item: 'minecraft:bone' },
                extraInputs: [{ count: 2, item: 'minecraft:blue_ice' }],
                spirits: [
                    { type: 'malum:aqueous', count: 6 },
                    { type: 'malum:wicked', count: 4 }
                ],
                result: { count: 2, id: 'irons_spellbooks:frozen_bone' }
            }).id('cmnh:arcane_synergy/spirit_infusion_irons_frozen_bone')
        }
        if (Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 2, item: 'minecraft:amethyst_shard' },
                extraInputs: [{ count: 2, item: 'minecraft:lapis_lazuli' }],
                spirits: [{ type: 'malum:arcane', count: 4 }],
                result: { count: 4, id: 'irons_spellbooks:arcane_essence' }
            }).id('cmnh:arcane_synergy/spirit_infusion_irons_arcane_essence')
        }
        if (Item.exists('malum:hex_ash') && Item.exists('irons_spellbooks:cinder_essence')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 4, item: 'minecraft:blaze_powder' },
                extraInputs: [{ count: 2, item: 'malum:hex_ash' }],
                spirits: [{ type: 'malum:infernal', count: 8 }],
                result: { count: 2, id: 'irons_spellbooks:cinder_essence' }
            }).id('cmnh:arcane_synergy/spirit_infusion_irons_cinder_essence')
        }

        // 2.2 灵灾符文工作台：半价精雕灾变法术书两大高阶符文（4 辅料替代 8 辅料）
        if (hasCataSpell && hasCataclysm) {
            if (Item.exists('irons_spellbooks:blank_rune') && Item.exists('cataclysm:crystallized_coral') && Item.exists('cataclysm_spellbooks:abyssal_rune')) {
                event.custom({
                    type: 'malum:runeworking',
                    input: { count: 1, item: 'irons_spellbooks:blank_rune' },
                    secondaryInput: { count: 4, item: 'cataclysm:crystallized_coral' },
                    result: { count: 1, id: 'cataclysm_spellbooks:abyssal_rune' },
                    soundType: 'malum:runic_workbench_shapes_tainted_rune'
                }).id('cmnh:arcane_synergy/runeworking_cataclysm_abyssal_rune')
            }
            if (Item.exists('irons_spellbooks:blank_rune') && Item.exists('cataclysm_spellbooks:arcane_cog') && Item.exists('cataclysm_spellbooks:technomancy_rune')) {
                event.custom({
                    type: 'malum:runeworking',
                    input: { count: 1, item: 'irons_spellbooks:blank_rune' },
                    secondaryInput: { count: 4, item: 'cataclysm_spellbooks:arcane_cog' },
                    result: { count: 1, id: 'cataclysm_spellbooks:technomancy_rune' },
                    soundType: 'malum:runic_workbench_shapes_void_rune'
                }).id('cmnh:arcane_synergy/runeworking_cataclysm_technomancy_rune')
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 三、诡厄巫法 (Goety) ↔ 铁魔法 (Iron's Spells) & 灾变紫水晶祭坛
    // ──────────────────────────────────────────────────────────────────
    if (hasGoety && hasIrons) {
        // 3.1 诡厄死灵祭坛仪式：原生合成「黯淡王冠」，消除黯淡聚晶前置的纯刷怪看脸门槛
        if (Item.exists('irons_spellbooks:tarnished_helmet') && Item.exists('goety:cursed_ingot') && Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'goety:ritual',
                ritual_type: 'goety:craft',
                activation_item: { item: 'minecraft:iron_helmet' },
                craftType: 'necroturgy',
                soulCost: 15,
                duration: 15,
                ingredients: [
                    { item: 'goety:cursed_ingot' },
                    { item: 'goety:cursed_ingot' },
                    { item: 'goety:ectoplasm' },
                    { item: 'goety:ectoplasm' },
                    { item: 'irons_spellbooks:arcane_essence' },
                    { item: 'irons_spellbooks:arcane_essence' },
                    { item: 'minecraft:bone' },
                    { item: 'minecraft:bone' }
                ],
                result: { id: 'irons_spellbooks:tarnished_helmet' }
            }).id('cmnh:arcane_synergy/goety_ritual_tarnished_helmet')
        }

        // 3.2 诡厄诅咒注入器：铁魔法奥术布匹 → 2× 诡厄魔法织物
        if (Item.exists('irons_spellbooks:magic_cloth') && Item.exists('goety:magic_fabric')) {
            event.custom({
                type: 'goety:cursed_infuser_recipes',
                ingredient: { item: 'irons_spellbooks:magic_cloth' },
                result: { id: 'goety:magic_fabric', count: 2 },
                cookingTime: 80
            }).id('cmnh:arcane_synergy/cursed_infuser_magic_cloth_to_fabric')
        }

        // 3.3 诡厄死灵火盆：三脉融合秘术（灵灾精魂 + 诡厄灵火 + 铁魔法魔材）
        if (hasMalum) {
            if (Item.exists('irons_spellbooks:hogskin') && Item.exists('malum:eldritch_spirit') && Item.exists('irons_spellbooks:dragonskin')) {
                event.custom({
                    type: 'goety:brazier',
                    soulCost: 1200,
                    ingredients: [
                        { item: 'minecraft:dragon_breath' },
                        { item: 'irons_spellbooks:hogskin' },
                        { item: 'malum:eldritch_spirit' }
                    ],
                    result: { id: 'irons_spellbooks:dragonskin' }
                }).id('cmnh:arcane_synergy/goety_brazier_irons_dragonskin')
            }
            if (Item.exists('goety:ectoplasm') && Item.exists('malum:wicked_spirit') && Item.exists('irons_spellbooks:arcane_essence') && Item.exists('goety:shadow_essence')) {
                event.custom({
                    type: 'goety:brazier',
                    soulCost: 600,
                    ingredients: [
                        { item: 'goety:ectoplasm' },
                        { item: 'malum:wicked_spirit' },
                        { item: 'irons_spellbooks:arcane_essence' }
                    ],
                    result: { id: 'goety:shadow_essence' }
                }).id('cmnh:arcane_synergy/goety_brazier_shadow_essence')
            }
        }
    }

    // 3.4 灾变紫水晶祭坛赐福：圣洁净化与异派赐福转化
    if (hasCataclysm) {
        if (hasMalum && Item.exists('malum:blighted_gunk') && Item.exists('malum:sacred_spirit')) {
            event.custom({
                type: 'cataclysm:amethyst_bless',
                ingredient: { item: 'malum:blighted_gunk' },
                result: { id: 'malum:sacred_spirit' },
                time: 160
            }).id('cmnh:arcane_synergy/amethyst_bless_blight_to_sacred_spirit')
        }
        if (hasGoety && hasIrons && Item.exists('goety:shadow_essence') && Item.exists('irons_spellbooks:divine_soulshard')) {
            event.custom({
                type: 'cataclysm:amethyst_bless',
                ingredient: { item: 'goety:shadow_essence' },
                result: { id: 'irons_spellbooks:divine_soulshard' },
                time: 240
            }).id('cmnh:arcane_synergy/amethyst_bless_shadow_to_divine_soulshard')
        }
        if (hasArs && hasIrons && Item.exists('ars_nouveau:source_gem') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'cataclysm:amethyst_bless',
                ingredient: { item: 'ars_nouveau:source_gem' },
                result: { id: 'irons_spellbooks:arcane_essence' },
                time: 140
            }).id('cmnh:arcane_synergy/amethyst_bless_source_gem_to_arcane_essence')
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 四、三大新秘术 ↔ 四大经典魔法（命血术 / 新生魔艺 / 植物魔法 / 神秘学）
    // ──────────────────────────────────────────────────────────────────

    // 4.1 命血术（NeoVitae）↔ 灵灾血肉 & 铁魔法猩红学派
    if (hasNeoVitae) {
        if (hasMalum && Item.exists('malum:rotting_essence') && Item.exists('malum:living_flesh')) {
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 1500,
                craftSpeed: 10,
                drainSpeed: 10,
                input: { item: 'malum:rotting_essence' },
                minTier: 2,
                output: { count: 2, id: 'malum:living_flesh' }
            }).id('cmnh:arcane_synergy/blood_altar_rotting_to_living_flesh')
        }
        if (hasIrons && Item.exists('irons_spellbooks:arcane_essence') && Item.exists('irons_spellbooks:blood_vial')) {
            event.custom({
                type: 'neovitae:ara_vitae_recipe',
                bloodNeeded: 1000,
                craftSpeed: 10,
                drainSpeed: 10,
                input: { item: 'irons_spellbooks:arcane_essence' },
                minTier: 1,
                output: { count: 1, id: 'irons_spellbooks:blood_vial' }
            }).id('cmnh:arcane_synergy/blood_altar_arcane_to_blood_vial')
        }
        if (hasIrons && Item.exists('neovitae:raw_spiritus') && Item.exists('irons_spellbooks:blood_vial')) {
            event.custom({
                type: 'neovitae:alchemytable',
                input: [
                    { item: 'minecraft:glass_bottle' },
                    { item: 'neovitae:raw_spiritus' },
                    { item: 'minecraft:rotten_flesh' },
                    { item: 'minecraft:redstone' }
                ],
                output: { count: 2, id: 'irons_spellbooks:blood_vial' },
                syphon: 400,
                ticks: 80,
                upgradeLevel: 1
            }).id('cmnh:arcane_synergy/blood_alchemy_table_blood_vial')
        }
    }

    // 4.2 新生魔艺（Ars Nouveau）灌注室 ↔ 铁魔法奥术源质 & 灵灾奥术精魂
    if (hasArs) {
        if (hasMalum && hasIrons && Item.exists('malum:refined_soulstone') && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'ars_nouveau:imbuement',
                input: { tag: 'c:gems/source' },
                pedestalItems: [
                    { item: 'minecraft:amethyst_shard' },
                    { item: 'minecraft:lapis_lazuli' },
                    { item: 'malum:refined_soulstone' }
                ],
                output: { count: 4, id: 'irons_spellbooks:arcane_essence' },
                source: 1500
            }).id('cmnh:arcane_synergy/ars_imbuement_arcane_essence')
        }
        if (hasMalum && Item.exists('malum:refined_soulstone') && Item.exists('malum:arcane_spirit')) {
            event.custom({
                type: 'ars_nouveau:imbuement',
                input: { item: 'malum:refined_soulstone' },
                pedestalItems: [
                    { tag: 'c:gems/source' },
                    { tag: 'c:gems/source' }
                ],
                output: { count: 4, id: 'malum:arcane_spirit' },
                source: 1500
            }).id('cmnh:arcane_synergy/ars_imbuement_malum_arcane_spirit')
        }
    }

    // 4.3 植物魔法（Botania）魔力池召唤催化与炼金转化
    if (hasBotania) {
        if (hasMalum && Item.exists('malum:blighted_gunk')) {
            event.custom({
                type: 'botania:mana_infusion',
                catalyst: { type: 'botania:block', block: 'botania:conjuration_catalyst' },
                input: { item: 'malum:blighted_gunk' },
                mana: 3000,
                output: { count: 2, id: 'malum:blighted_gunk' }
            }).id('cmnh:arcane_synergy/botania_conjure_blighted_gunk')
        }
        if (hasGoety && Item.exists('goety:ectoplasm')) {
            event.custom({
                type: 'botania:mana_infusion',
                catalyst: { type: 'botania:block', block: 'botania:conjuration_catalyst' },
                input: { item: 'goety:ectoplasm' },
                mana: 3500,
                output: { count: 2, id: 'goety:ectoplasm' }
            }).id('cmnh:arcane_synergy/botania_conjure_ectoplasm')
        }
        if (hasIrons && Item.exists('irons_spellbooks:arcane_essence')) {
            event.custom({
                type: 'botania:mana_infusion',
                catalyst: { type: 'botania:block', block: 'botania:conjuration_catalyst' },
                input: { item: 'irons_spellbooks:arcane_essence' },
                mana: 3500,
                output: { count: 2, id: 'irons_spellbooks:arcane_essence' }
            }).id('cmnh:arcane_synergy/botania_conjure_arcane_essence')
        }
        if (hasIrons && hasGoety && Item.exists('irons_spellbooks:lightning_bottle') && Item.exists('goety:wind_core')) {
            event.custom({
                type: 'botania:mana_infusion',
                catalyst: { type: 'botania:block', block: 'botania:alchemy_catalyst' },
                input: { item: 'irons_spellbooks:lightning_bottle' },
                mana: 2000,
                output: { count: 1, id: 'goety:wind_core' }
            }).id('cmnh:arcane_synergy/botania_alchemy_lightning_to_wind_core')
        }
    }

    // 4.4 神秘学（Occultism）灵魂火 ↔ 灵灾灵魂石 & 诡厄玉石
    if (hasOccultism) {
        if (hasMalum && Item.exists('malum:raw_soulstone') && Item.exists('malum:refined_soulstone')) {
            event.custom({
                type: 'occultism:spirit_fire',
                ingredient: { item: 'malum:raw_soulstone' },
                result: { count: 2, id: 'malum:refined_soulstone' }
            }).id('cmnh:arcane_synergy/spirit_fire_double_refined_soulstone')
        }
        if (hasMalum && Item.exists('malum:hex_ash') && Item.exists('occultism:otherworld_ashes')) {
            event.custom({
                type: 'occultism:spirit_fire',
                ingredient: { item: 'malum:hex_ash' },
                result: { count: 2, id: 'occultism:otherworld_ashes' }
            }).id('cmnh:arcane_synergy/spirit_fire_hex_ash_to_otherworld_ashes')
        }
        if (hasGoety && Item.exists('goety:jade') && Item.exists('occultism:spirit_attuned_gem')) {
            event.custom({
                type: 'occultism:spirit_fire',
                ingredient: { item: 'goety:jade' },
                result: { count: 2, id: 'occultism:spirit_attuned_gem' }
            }).id('cmnh:arcane_synergy/spirit_fire_goety_jade_to_attuned_gem')
        }
    }

    // ──────────────────────────────────────────────────────────────────
    // 五、冒险奇兽战利品（莫西怪物 / 莱特兰附属）↔ 三大秘术原生转化
    // ──────────────────────────────────────────────────────────────────
    if (hasMowzie && hasMalum && hasIrons) {
        // 霜冻巨兽冰晶 + 空白符文 → 4× 寒冰符文
        if (Item.exists('mowziesmobs:ice_crystal') && Item.exists('irons_spellbooks:blank_rune') && Item.exists('irons_spellbooks:ice_rune')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 2, item: 'irons_spellbooks:blank_rune' },
                extraInputs: [{ count: 1, item: 'mowziesmobs:ice_crystal' }],
                spirits: [
                    { type: 'malum:aqueous', count: 8 },
                    { type: 'malum:arcane', count: 8 }
                ],
                result: { count: 4, id: 'irons_spellbooks:ice_rune' }
            }).id('cmnh:arcane_synergy/mowzie_ice_crystal_to_ice_rune')
        }
        // 娜迦毒牙 + 空白符文 → 2× 自然符文
        if (Item.exists('mowziesmobs:naga_fang') && Item.exists('irons_spellbooks:blank_rune') && Item.exists('irons_spellbooks:nature_rune')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 1, item: 'irons_spellbooks:blank_rune' },
                extraInputs: [{ count: 2, item: 'mowziesmobs:naga_fang' }],
                spirits: [
                    { type: 'malum:aerial', count: 6 },
                    { type: 'malum:wicked', count: 4 }
                ],
                result: { count: 2, id: 'irons_spellbooks:nature_rune' }
            }).id('cmnh:arcane_synergy/mowzie_naga_fang_to_nature_rune')
        }
    }

    if (hasL2Comp) {
        // 莱特兰灵魂火 → 诡厄灵魂吸收器（高额灵魂能量）
        if (hasGoety && Item.exists('l2complements:soul_flame')) {
            event.custom({
                type: 'goety:soul_absorber_recipes',
                ingredient: { item: 'l2complements:soul_flame' },
                soulIncrease: 80,
                cookingtime: 60
            }).id('cmnh:arcane_synergy/l2_soul_flame_soul_absorber')
        }
        // 莱特兰诅咒液滴 → 诡厄诅咒注入器 2× 暗影精粹
        if (hasGoety && Item.exists('l2complements:cursed_droplet') && Item.exists('goety:shadow_essence')) {
            event.custom({
                type: 'goety:cursed_infuser_recipes',
                ingredient: { item: 'l2complements:cursed_droplet' },
                result: { id: 'goety:shadow_essence', count: 2 },
                cookingTime: 100
            }).id('cmnh:arcane_synergy/l2_cursed_droplet_to_shadow_essence')
        }
        // 莱特兰坚冰 + 骨头 → 灵灾精魂祭坛 4× 冰封之骨
        if (hasMalum && hasIrons && Item.exists('l2complements:hard_ice') && Item.exists('irons_spellbooks:frozen_bone')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 4, item: 'minecraft:bone' },
                extraInputs: [{ count: 2, item: 'l2complements:hard_ice' }],
                spirits: [
                    { type: 'malum:aqueous', count: 4 },
                    { type: 'malum:wicked', count: 4 }
                ],
                result: { count: 4, id: 'irons_spellbooks:frozen_bone' }
            }).id('cmnh:arcane_synergy/l2_hard_ice_to_frozen_bone')
        }
        // 莱特兰风暴核心 / 烈阳薄膜 → 灵灾符文工作台直雕 2× 雷电/神圣符文
        if (hasMalum && hasIrons && Item.exists('irons_spellbooks:blank_rune')) {
            if (Item.exists('l2complements:storm_core') && Item.exists('irons_spellbooks:lightning_rune')) {
                event.custom({
                    type: 'malum:runeworking',
                    input: { count: 1, item: 'irons_spellbooks:blank_rune' },
                    secondaryInput: { count: 1, item: 'l2complements:storm_core' },
                    result: { count: 2, id: 'irons_spellbooks:lightning_rune' },
                    soundType: 'malum:runic_workbench_shapes_void_rune'
                }).id('cmnh:arcane_synergy/l2_storm_core_to_lightning_rune')
            }
            if (Item.exists('l2complements:sun_membrane') && Item.exists('irons_spellbooks:holy_rune')) {
                event.custom({
                    type: 'malum:runeworking',
                    input: { count: 1, item: 'irons_spellbooks:blank_rune' },
                    secondaryInput: { count: 1, item: 'l2complements:sun_membrane' },
                    result: { count: 2, id: 'irons_spellbooks:holy_rune' },
                    soundType: 'malum:runic_workbench_shapes_tainted_rune'
                }).id('cmnh:arcane_synergy/l2_sun_membrane_to_holy_rune')
            }
        }
    }
})
