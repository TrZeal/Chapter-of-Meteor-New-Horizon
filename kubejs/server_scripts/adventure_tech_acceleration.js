// KubeJS 7 / NeoForge 1.21.1
// 冒险 ↔ 科技高收益双向加速回路（v0.2.0 2222 汇流主线版 · 零 MI 依赖 · 严禁静默降级）
// 原则：不卡主线、不跳过七阶核心，全部为高性价比工业加速 / 战利品反哺 / 脸黑兜底 / 上游断链修复。

ServerEvents.recipes(event => {
  var addOritechAssembler = (id, ingredients, resultId, resultCount, timeTicks) => {
    if (ingredients.length > 4) {
      throw new Error(`[adventure_tech_acceleration] Oritech assembler recipe ${id} exceeds 4 inputs`)
    }
    event.custom({
      type: 'oritech:assembler',
      ingredients: ingredients,
      results: [{ count: resultCount, id: resultId }],
      time: timeTicks,
    }).id(id)
  }

  var addOritechFoundry = (id, ingA, ingB, resultId, resultCount, timeTicks) => {
    event.custom({
      type: 'oritech:foundry',
      ingredients: [ingA, ingB],
      results: [{ count: resultCount, id: resultId }],
      time: timeTicks,
    }).id(id)
  }

  var addPressureChamber = (id, inputs, pressure, results) => {
    event.custom({
      type: 'pneumaticcraft:pressure_chamber',
      inputs: inputs,
      pressure: pressure,
      results: results,
    }).id(id)
  }

  var addCreateMixing = (id, ingredients, results, heatRequirement) => {
    var recipe = {
      type: 'create:mixing',
      ingredients: ingredients,
      results: results,
    }
    if (heatRequirement) {
      recipe.heat_requirement = heatRequirement
    }
    event.custom(recipe).id(id)
  }

  var addDissolutionChamber = (id, inputs, fluidId, fluidAmount, outputId, outputCount, processingTime) => {
    event.custom({
      type: 'industrialforegoing:dissolution_chamber',
      input: inputs,
      inputFluid: {
        amount: fluidAmount,
        fluid: fluidId,
      },
      output: {
        count: outputCount,
        id: outputId,
      },
      processingTime: processingTime,
    }).id(id)
  }

  // ──────────────────────────────────────────────────────────────────
  // 一、科技加速冒险（奥瑞铸造炉冶炼莱特兰神金 + 奥瑞装配机古遗物材料跨阶升级）
  // ──────────────────────────────────────────────────────────────────
  if (Platform.isLoaded('oritech') && Platform.isLoaded('l2complements')) {
    if (Item.exists('l2complements:totemic_gold_ingot') && Item.exists('l2complements:life_essence')) {
      addOritechFoundry(
        'cmnh:adv_tech/l2_totemic_gold_foundry',
        { item: 'l2complements:life_essence' },
        { tag: 'c:ingots/gold' },
        'l2complements:totemic_gold_ingot',
        2,
        120
      )
    }
    if (Item.exists('l2complements:poseidite_ingot')) {
      addOritechFoundry(
        'cmnh:adv_tech/l2_poseidite_foundry',
        { item: 'minecraft:heart_of_the_sea' },
        { item: 'oritech:adamant_ingot' },
        'l2complements:poseidite_ingot',
        2,
        140
      )
    }
    if (Item.exists('l2complements:shulkerate_ingot')) {
      addOritechFoundry(
        'cmnh:adv_tech/l2_shulkerate_foundry',
        { item: 'minecraft:shulker_shell' },
        { item: 'minecraft:netherite_ingot' },
        'l2complements:shulkerate_ingot',
        2,
        160
      )
    }
    if (Item.exists('l2complements:sculkium_ingot')) {
      addOritechFoundry(
        'cmnh:adv_tech/l2_sculkium_foundry',
        { item: 'minecraft:echo_shard' },
        { item: 'oritech:duratium_ingot' },
        'l2complements:sculkium_ingot',
        2,
        180
      )
    }
  }

  // 古遗物经验 & 词条充能水晶跨阶升阶（严格保留 2222 主线稿第 172 行四合一升阶口径：4 低阶 + 1 对应阶段电路 → 1 高阶）
  // 1→2 走机械动力搅拌盆（精密构件）；2→3 / 3→4 / 4→5 走气动压力室（PCB / 处理单元 / 高级计算引擎）
  // 注：KubeJS/Rhino 引擎中禁止在 if/for 块内声明 const（会触发 redeclaration of var 异常），此处统一使用 var + forEach
  if (Platform.isLoaded('l2artifacts')) {
    var l2UpgradeSteps = [
      { from: 1, to: 2, circuit: 'create:precision_mechanism', mode: 'mixing', pressure: 0 },
      { from: 2, to: 3, circuit: 'pneumaticcraft:printed_circuit_board', mode: 'pressure', pressure: 2.5 },
      { from: 3, to: 4, circuit: 'oritech:processing_unit', mode: 'pressure', pressure: 3.0 },
      { from: 4, to: 5, circuit: 'oritech:advanced_computing_engine', mode: 'pressure', pressure: 3.5 },
    ]
    var l2UpgradeKinds = ['artifact_experience', 'boost_main', 'boost_sub']
    l2UpgradeSteps.forEach(step => {
      l2UpgradeKinds.forEach(kind => {
        var inId = `l2artifacts:${kind}_${step.from}`
        var outId = `l2artifacts:${kind}_${step.to}`
        if (!Item.exists(inId) || !Item.exists(outId) || !Item.exists(step.circuit)) return
        if (step.mode === 'mixing' && Platform.isLoaded('create')) {
          addCreateMixing(
            `cmnh:adv_tech/l2_${kind}_${step.from}_to_${step.to}`,
            [
              { item: inId },
              { item: inId },
              { item: inId },
              { item: inId },
              { item: step.circuit },
            ],
            [{ id: outId, count: 1 }],
            'heated'
          )
        } else if (step.mode === 'pressure' && Platform.isLoaded('pneumaticcraft')) {
          addPressureChamber(
            `cmnh:adv_tech/l2_${kind}_${step.from}_to_${step.to}`,
            [
              { count: 4, item: inId },
              { count: 1, item: step.circuit },
            ],
            step.pressure,
            [{ count: 1, id: outId }]
          )
        }
      })
    })
  }

  // ──────────────────────────────────────────────────────────────────
  // 三、冒险加速科技（毒化洞穴高倍核燃料 + 秘境/洞穴/Boss 掉落直出工业升级捷径）
  // ──────────────────────────────────────────────────────────────────
  if (Platform.isLoaded('alexscaves') && Platform.isLoaded('mekanism') && Item.exists('mekanism:yellow_cake_uranium')) {
    // 1 颗 Alex 毒化铀晶 → Mekanism 富集仓 4× 黄饼
    event.custom({
      type: 'mekanism:enriching',
      input: { count: 1, item: 'alexscaves:uranium' },
      output: { count: 4, id: 'mekanism:yellow_cake_uranium' },
    }).id('cmnh:adv_tech/alex_uranium_to_yellow_cake')

    // 高压增殖替代原 MI 铀燃料棒捷径：2 颗毒化铀晶 + 萤石 + 烈焰粉 → 6× 黄饼铀
    if (Platform.isLoaded('pneumaticcraft')) {
      addPressureChamber(
        'cmnh:adv_tech/alex_uranium_pressure_yellow_cake',
        [
          { count: 2, item: 'alexscaves:uranium' },
          { count: 1, item: 'mekanism:fluorite_gem' },
          { count: 1, item: 'minecraft:blaze_powder' },
        ],
        3.0,
        [{ count: 6, id: 'mekanism:yellow_cake_uranium' }]
      )
    }
  }

  // 秘境古遗物经验 → 奥瑞科技速度插件 & 效率插件 2× 捷径
  if (Platform.isLoaded('oritech') && Platform.isLoaded('l2artifacts')) {
    event.shaped('2x oritech:machine_speed_addon', [
      'BEB',
      'CMC',
      'BEB',
    ], {
      B: 'oritech:biosteel_ingot',
      E: 'l2artifacts:artifact_experience_2',
      C: 'oritech:magnetic_coil',
      M: 'oritech:motor',
    }).id('cmnh:adv_tech/oritech_speed_addon_shortcut')

    event.shaped('2x oritech:machine_efficiency_addon', [
      'BEB',
      'SMS',
      'BEB',
    ], {
      B: 'oritech:biosteel_ingot',
      E: 'l2artifacts:artifact_experience_2',
      S: 'ars_nouveau:source_gem',
      M: 'oritech:machine_core_2',
    }).id('cmnh:adv_tech/oritech_efficiency_addon_shortcut')
  }

  // 秘境古遗物经验 + 洞穴/冒险掉落 → Mekanism 与气动工艺常规工业升级 2× 捷径（替代原 MI 五阶升级）
  if (Platform.isLoaded('l2artifacts')) {
    if (Platform.isLoaded('mekanism') && Platform.isLoaded('oritech')) {
      addOritechAssembler(
        'cmnh:adv_tech/mek_speed_upgrade_shortcut',
        [
          { item: 'l2artifacts:artifact_experience_2' },
          { item: 'mekanism:alloy_infused' },
          { item: 'minecraft:glass' },
          { tag: 'c:ingots/osmium' },
        ],
        'mekanism:upgrade_speed',
        2,
        120
      )
      addOritechAssembler(
        'cmnh:adv_tech/mek_energy_upgrade_shortcut',
        [
          { item: 'l2artifacts:artifact_experience_2' },
          { item: 'mekanism:alloy_infused' },
          { item: 'minecraft:glass' },
          { tag: 'c:ingots/gold' },
        ],
        'mekanism:upgrade_energy',
        2,
        120
      )
    }

    if (Platform.isLoaded('pneumaticcraft') && Item.exists('pneumaticcraft:speed_upgrade') && Item.exists('pneumaticcraft:upgrade_matrix')) {
      addPressureChamber(
        'cmnh:adv_tech/pnc_speed_upgrade_shortcut',
        [
          { count: 1, item: 'l2artifacts:artifact_experience_2' },
          { count: 2, item: 'pneumaticcraft:glycerol' },
          { count: 2, item: 'minecraft:sugar' },
          { count: 1, item: 'pneumaticcraft:upgrade_matrix' },
        ],
        2.5,
        [{ count: 2, id: 'pneumaticcraft:speed_upgrade' }]
      )
    }

    // 毒化/磁力洞穴铷磁锭 + 古遗物经验 → 2× 奥瑞处理单元（中后期芯片并行加速）
    if (Platform.isLoaded('oritech') && Platform.isLoaded('alexscaves')
      && Item.exists('alexscaves:scarlet_neodymium_ingot')
      && Item.exists('alexscaves:azure_neodymium_ingot')) {
      addOritechAssembler(
        'cmnh:adv_tech/neodymium_processing_unit_shortcut',
        [
          { item: 'alexscaves:scarlet_neodymium_ingot' },
          { item: 'alexscaves:azure_neodymium_ingot' },
          { item: 'l2artifacts:artifact_experience_3' },
          { item: 'pneumaticcraft:printed_circuit_board' },
        ],
        'oritech:processing_unit',
        2,
        160
      )
    }
  }

  // ──────────────────────────────────────────────────────────────────
  // 四、灵灾（Malum）× 诡厄巫法（Goety）× 铁魔法（Iron's Spells）工业化高产加速
  // （全部改用标准 #c:ingots/steel 标签，零 MI 依赖）
  // ──────────────────────────────────────────────────────────────────
  if (Platform.isLoaded('oritech')) {
    if (Item.exists('malum:soul_stained_steel_ingot') && Item.exists('malum:arcane_spirit')) {
      addOritechFoundry(
        'cmnh:adv_tech/malum_soul_steel_foundry',
        { tag: 'c:ingots/steel' },
        { item: 'malum:arcane_spirit' },
        'malum:soul_stained_steel_ingot',
        2,
        100
      )
    }
    if (Item.exists('malum:hallowed_gold_ingot') && Item.exists('malum:sacred_spirit')) {
      addOritechFoundry(
        'cmnh:adv_tech/malum_hallowed_gold_foundry',
        { tag: 'c:ingots/gold' },
        { item: 'malum:sacred_spirit' },
        'malum:hallowed_gold_ingot',
        2,
        100
      )
    }
    if (Item.exists('goety:cursed_ingot') && Item.exists('goety:ectoplasm')) {
      addOritechFoundry(
        'cmnh:adv_tech/goety_cursed_ingot_foundry',
        { tag: 'c:ingots/steel' },
        { item: 'goety:ectoplasm' },
        'goety:cursed_ingot',
        2,
        100
      )
    }
    if (Item.exists('goety:dark_ingot') && Item.exists('goety:shadow_essence')) {
      addOritechFoundry(
        'cmnh:adv_tech/goety_dark_ingot_foundry',
        { item: 'goety:cursed_ingot' },
        { item: 'goety:shadow_essence' },
        'goety:dark_ingot',
        2,
        140
      )
    }
    if (Item.exists('irons_spellbooks:arcane_ingot') && Item.exists('irons_spellbooks:arcane_essence')) {
      addOritechFoundry(
        'cmnh:adv_tech/irons_arcane_ingot_foundry',
        { tag: 'c:ingots/gold' },
        { item: 'irons_spellbooks:arcane_essence' },
        'irons_spellbooks:arcane_ingot',
        2,
        100
      )
    }
    if (Item.exists('irons_spellbooks:pyrium_ingot') && Item.exists('irons_spellbooks:cinder_essence')) {
      addOritechFoundry(
        'cmnh:adv_tech/irons_pyrium_ingot_foundry',
        { item: 'minecraft:netherite_ingot' },
        { item: 'irons_spellbooks:cinder_essence' },
        'irons_spellbooks:pyrium_ingot',
        2,
        160
      )
    }
  }

  // ──────────────────────────────────────────────────────────────────
  // 五、上游断链修复 + 衍生秘术 × 奥瑞科技 / 气动工艺 / 机械动力双向加速回路
  // ──────────────────────────────────────────────────────────────────

  // 5.1 修复上游配方断链（完整保留）：
  // - 异律石「锋刀誓言符文」原引用 Malum 旧 ID rune_of_sacrificial_empowerment，补正为 rune_of_radial_empowerment
  if (Platform.isLoaded('malstone') && Platform.isLoaded('malum')
    && Item.exists('malstone:blade_dath')
    && Item.exists('malum:rune_of_radial_empowerment')) {
    event.custom({
      type: 'malum:runeworking',
      input: { count: 1, item: 'malum:rune_of_radial_empowerment' },
      secondaryInput: { count: 6, item: 'malum:malignant_pewter_ingot' },
      result: { count: 1, id: 'malstone:blade_dath' },
      soundType: 'malum:runic_workbench_shapes_void_rune',
    }).id('cmnh:adv_tech/malstone_blade_dath_fix')
  }

  // - 灾变：法术书「深渊术士护腿」锻造台配方原误产靴子，修正产出为深渊术士护腿
  if (Platform.isLoaded('cataclysm_spellbooks')
    && Item.exists('cataclysm_spellbooks:abyssal_warlock_leggings')
    && Item.exists('cataclysm_spellbooks:abyssal_rune')) {
    event.remove({ id: 'cataclysm_spellbooks:smithing/abyssal_warloock_leggings_smithing' })
    event.custom({
      type: 'minecraft:smithing_transform',
      template: { item: 'cataclysm_spellbooks:abyssal_rune' },
      base: { tag: 'irons_spellbooks:wizard_base_leggings' },
      addition: { item: 'irons_spellbooks:arcane_essence' },
      result: { count: 1, id: 'cataclysm_spellbooks:abyssal_warlock_leggings' },
    }).id('cmnh:adv_tech/cataclysm_abyssal_warlock_leggings_smithing_fix')
  }

  // 5.2 灵灾与铁魔法高阶金属工业翻倍冶炼（奥瑞铸造炉）
  if (Platform.isLoaded('oritech')) {
    if (Item.exists('malum:malignant_pewter_ingot') && Item.exists('malum:malignant_lead') && Item.exists('malum:soul_stained_steel_ingot')) {
      addOritechFoundry(
        'cmnh:adv_tech/malum_malignant_pewter_foundry',
        { item: 'malum:malignant_lead' },
        { item: 'malum:soul_stained_steel_ingot' },
        'malum:malignant_pewter_ingot',
        2,
        160
      )
    }
    if (Item.exists('irons_spellbooks:mithril_ingot') && Item.exists('irons_spellbooks:mithril_scrap') && Item.exists('irons_spellbooks:arcane_ingot')) {
      addOritechFoundry(
        'cmnh:adv_tech/irons_mithril_ingot_foundry',
        { item: 'irons_spellbooks:mithril_scrap' },
        { item: 'irons_spellbooks:arcane_ingot' },
        'irons_spellbooks:mithril_ingot',
        2,
        140
      )
    }
    if (Item.exists('cataclysm_spellbooks:ancient_amber') && Item.exists('cataclysm:ancient_metal_ingot') && Item.exists('cataclysm:koboleton_bone')) {
      addOritechFoundry(
        'cmnh:adv_tech/cataclysm_ancient_amber_foundry',
        { item: 'cataclysm:ancient_metal_ingot' },
        { item: 'cataclysm:koboleton_bone' },
        'cataclysm_spellbooks:ancient_amber',
        2,
        120
      )
    }
  }

  // 5.3 灾变：法术书 · 机械秘术工业产线（迁移至奥瑞装配机）
  if (Platform.isLoaded('cataclysm_spellbooks') && Platform.isLoaded('oritech')) {
    if (Item.exists('cataclysm_spellbooks:arcane_cog')
      && Item.exists('irons_spellbooks:arcane_ingot')
      && Item.exists('irons_spellbooks:arcane_essence')) {
      addOritechAssembler(
        'cmnh:adv_tech/cataclysm_arcane_cog_assembler',
        [
          { item: 'irons_spellbooks:arcane_ingot' },
          { item: 'irons_spellbooks:arcane_ingot' },
          { item: 'minecraft:redstone' },
          { item: 'irons_spellbooks:arcane_essence' },
        ],
        'cataclysm_spellbooks:arcane_cog',
        4,
        120
      )
    }
    if (Item.exists('cataclysm_spellbooks:technomancy_rune')
      && Item.exists('cataclysm_spellbooks:arcane_cog')
      && Item.exists('irons_spellbooks:blank_rune')) {
      addOritechAssembler(
        'cmnh:adv_tech/technomancy_rune_assembler',
        [
          { item: 'irons_spellbooks:blank_rune' },
          { item: 'cataclysm_spellbooks:arcane_cog' },
          { item: 'cataclysm_spellbooks:arcane_cog' },
          { item: 'pneumaticcraft:printed_circuit_board' },
        ],
        'cataclysm_spellbooks:technomancy_rune',
        1,
        160
      )
    }
  }

  // 5.4 诡厄灾变 · 构装与精华工业量产（迁移至奥瑞装配机 + 气动压力室）
  if (Platform.isLoaded('goety_cataclysm')) {
    if (Platform.isLoaded('oritech')) {
      if (Item.exists('goety_cataclysm:mechanized_iron_block') && Item.exists('goety:cursed_ingot')) {
        addOritechAssembler(
          'cmnh:adv_tech/goety_cataclysm_mechanized_iron_assembler',
          [
            { item: 'create:iron_sheet' },
            { item: 'create:iron_sheet' },
            { item: 'minecraft:redstone_block' },
            { item: 'goety:cursed_ingot' },
          ],
          'goety_cataclysm:mechanized_iron_block',
          2,
          120
        )
      }
      if (Item.exists('goety_cataclysm:netherite_plating')) {
        addOritechAssembler(
          'cmnh:adv_tech/goety_cataclysm_netherite_plating_assembler',
          [
            { item: 'minecraft:netherite_ingot' },
            { item: 'minecraft:netherite_ingot' },
            { item: 'minecraft:blaze_rod' },
            { item: 'minecraft:obsidian' },
          ],
          'goety_cataclysm:netherite_plating',
          2,
          180
        )
      }
    }
    if (Platform.isLoaded('pneumaticcraft') && Item.exists('goety_cataclysm:abyss_essence')) {
      addPressureChamber(
        'cmnh:adv_tech/goety_cataclysm_abyss_essence_pressure',
        [
          { count: 1, item: 'goety_cataclysm:abyss_essence' },
          { count: 2, item: 'minecraft:crying_obsidian' },
          { count: 2, item: 'minecraft:obsidian' },
        ],
        3.5,
        [{ count: 3, id: 'goety_cataclysm:abyss_essence' }]
      )
    }
  }

  // 5.5 诡厄巫法 / 诡厄敌意 × 铁魔法精炼（机械动力加热搅拌盆基础线 + 工业先锋化学溶解室高产并行线）
  if (Platform.isLoaded('create') && Platform.isLoaded('irons_spellbooks')) {
    if (Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:rare_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
      addCreateMixing(
        'cmnh:adv_tech/goety_ectoplasm_to_rare_ink',
        [
          { item: 'goety:ectoplasm' },
          { item: 'goety:ectoplasm' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
        ],
        [{ id: 'irons_spellbooks:rare_ink', count: 2 }],
        'heated'
      )
    }
    if (Item.exists('goety:shadow_essence') && Item.exists('irons_spellbooks:epic_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
      addCreateMixing(
        'cmnh:adv_tech/goety_shadow_essence_to_epic_ink',
        [
          { item: 'goety:shadow_essence' },
          { item: 'goety:shadow_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
        ],
        [{ id: 'irons_spellbooks:epic_ink', count: 2 }],
        'heated'
      )
    }
    if (Item.exists('goetyhostility:cooled_magma_block') && Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:cinder_essence')) {
      addCreateMixing(
        'cmnh:adv_tech/goetyhostility_magma_to_cinder_essence',
        [
          { item: 'goetyhostility:cooled_magma_block' },
          { item: 'goetyhostility:cooled_magma_block' },
          { item: 'goety:ectoplasm' },
          { item: 'minecraft:blaze_powder' },
          { item: 'minecraft:blaze_powder' },
        ],
        [{ id: 'irons_spellbooks:cinder_essence', count: 4 }],
        'heated'
      )
    }
  }

  // 工业先锋化学溶解室（industrialforegoing:dissolution_chamber）液态精华高产并行线（Batch 0 实测格式校验）
  if (Platform.isLoaded('industrialforegoing') && Platform.isLoaded('irons_spellbooks')) {
    if (Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:rare_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
      addDissolutionChamber(
        'cmnh:adv_tech/goety_ectoplasm_to_rare_ink_dissolution',
        [
          { item: 'goety:ectoplasm' },
          { item: 'goety:ectoplasm' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
        ],
        'industrialforegoing:essence',
        250,
        'irons_spellbooks:rare_ink',
        3,
        160
      )
    }
    if (Item.exists('goety:shadow_essence') && Item.exists('irons_spellbooks:epic_ink') && Item.exists('irons_spellbooks:arcane_essence')) {
      addDissolutionChamber(
        'cmnh:adv_tech/goety_shadow_essence_to_epic_ink_dissolution',
        [
          { item: 'goety:shadow_essence' },
          { item: 'goety:shadow_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'irons_spellbooks:arcane_essence' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
          { item: 'minecraft:glass_bottle' },
        ],
        'industrialforegoing:essence',
        500,
        'irons_spellbooks:epic_ink',
        3,
        200
      )
    }
    if (Item.exists('goetyhostility:cooled_magma_block') && Item.exists('goety:ectoplasm') && Item.exists('irons_spellbooks:cinder_essence')) {
      addDissolutionChamber(
        'cmnh:adv_tech/goetyhostility_magma_to_cinder_essence_dissolution',
        [
          { item: 'goetyhostility:cooled_magma_block' },
          { item: 'goetyhostility:cooled_magma_block' },
          { item: 'goety:ectoplasm' },
          { item: 'goety:ectoplasm' },
          { item: 'minecraft:blaze_powder' },
          { item: 'minecraft:blaze_powder' },
        ],
        'industrialforegoing:essence',
        250,
        'irons_spellbooks:cinder_essence',
        6,
        180
      )
    }
  }

  // 5.6 衍生秘术反哺科技产线高收益加速（迁移至 Oritech 装配机，替代原 MI 电子电路/涡轮升级捷径）
  if (Platform.isLoaded('oritech')) {
    // 机械秘术反哺：奥术齿轮 ×2 + 气动 PCB + 奥瑞硅片 → 2× 奥瑞处理单元
    if (Item.exists('cataclysm_spellbooks:arcane_cog') && Item.exists('oritech:silicon_wafer')) {
      addOritechAssembler(
        'cmnh:adv_tech/arcane_cog_to_oritech_processing_unit',
        [
          { item: 'cataclysm_spellbooks:arcane_cog' },
          { item: 'cataclysm_spellbooks:arcane_cog' },
          { item: 'pneumaticcraft:printed_circuit_board' },
          { item: 'oritech:silicon_wafer' },
        ],
        'oritech:processing_unit',
        2,
        160
      )
    }
    // 诡厄灾变反哺：1× 奥瑞高级计算引擎（必须先经原子锻炉获取首件）+ 原始精粹 + 坚钢锭 + 处理单元 → 2× 奥瑞高级计算引擎（倍增加速，严禁绕过原子锻炉）
    if (Item.exists('goety_cataclysm:primordial_essence') && Item.exists('oritech:advanced_computing_engine')) {
      addOritechAssembler(
        'cmnh:adv_tech/primordial_essence_to_adv_computing',
        [
          { item: 'oritech:advanced_computing_engine' },
          { item: 'goety_cataclysm:primordial_essence' },
          { item: 'oritech:duratium_ingot' },
          { item: 'oritech:processing_unit' },
        ],
        'oritech:advanced_computing_engine',
        2,
        220
      )
    }
    // 异律石反哺奥瑞高阶产线：魂钢构件 + 5 阶机器核心 + 坚钢锭 ×2 → 2× 奥瑞 6 阶机器核心
    if (Item.exists('malstone:soul_steel_components') && Item.exists('oritech:machine_core_6')) {
      addOritechAssembler(
        'cmnh:adv_tech/malstone_soul_steel_to_oritech_core6',
        [
          { item: 'malstone:soul_steel_components' },
          { item: 'oritech:machine_core_5' },
          { item: 'oritech:duratium_ingot' },
          { item: 'oritech:duratium_ingot' },
        ],
        'oritech:machine_core_6',
        2,
        180
      )
    }
  }
})
