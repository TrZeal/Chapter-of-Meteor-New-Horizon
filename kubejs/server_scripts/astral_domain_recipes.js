// 星穹秘境核心方块、五阶秘钥与自动化刷本配方（v0.2.0 2222 汇流主线版）
// 设计原则（v0.2.0 主线稿 §04「冒险与秘境不能成为死路」）：
// 1. 全面对齐 2222 汇流工业体系，且严禁静默降级为原版铁/金/钻。
// 2. 秘境之门在初钢/青铜期即可落地；I-V 阶手动秘钥最贵严格不超过中期材料（绝不卡七阶核心/量子机壳/反物质/V阶副本专属掉落）。
// 3. 手搓秘钥稳定产出 2 张；Oritech 装配机（I-IV 阶）与气动压力室（V 阶 5 输入）提供 4 张高产批量产线。
// 4. 演武机已正式对齐全包统一量子锚点 kubejs:quantum_circuit 与 kubejs:quantum_casing。

ServerEvents.recipes(event => {
  var DOMAIN_OUTPUTS = [
    'simcreative:domain_gate',
    'simcreative:auto_domain_gate',
    'simcreative:domain_bot',
    'simcreative:domain_memory_chip',
    'simcreative:domain_simulator',
    'simcreative:domain_key_1',
    'simcreative:domain_key_2',
    'simcreative:domain_key_3',
    'simcreative:domain_key_4',
    'simcreative:domain_key_5',
  ]
  DOMAIN_OUTPUTS.forEach(out => {
    event.remove({ output: out })
  })

  // 辅助：规范 Oritech 装配机配方（原生 4 输入槽，绝不强行塞入第 5 格）
  var addOritechAssembler = (id, ingredients, resultId, resultCount, timeTicks) => {
    if (ingredients.length > 4) {
      throw new Error(`[astral_domain_recipes] Oritech assembler recipe ${id} exceeds 4 inputs`)
    }
    event.custom({
      type: 'oritech:assembler',
      ingredients: ingredients,
      results: [{ count: resultCount, id: resultId }],
      time: timeTicks,
    }).id(id)
  }

  // 辅助：气动压力室批量合成（支持 >= 5 种原料的高产自动化）
  var addPressureChamber = (id, inputs, pressure, results) => {
    event.custom({
      type: 'pneumaticcraft:pressure_chamber',
      inputs: inputs,
      pressure: pressure,
      results: results,
    }).id(id)
  }

  // =========================================================================
  // 1. 秘境之门（初钢期可造，接入 Batch 0 实测确认的 TFMG 钢制机壳 tfmg:steel_casing）
  // =========================================================================
  event.shaped('simcreative:domain_gate', [
    'QSQ',
    'ACA',
    'TBT',
  ], {
    Q: 'minecraft:quartz_block',
    S: '#c:ingots/steel',
    A: 'minecraft:amethyst_block',
    C: 'oritech:machine_core_1',
    T: 'tfmg:steel_casing',
    B: 'create:brass_casing',
  }).id('cmnh:domain_gate')

  // =========================================================================
  // 2. 五阶星穹秘钥 · 手动有序合成（每轮 2 张，最贵不超过中期材料）
  // =========================================================================

  // I 阶 · 青铜初探秘钥（青铜 + 紫水晶 + 青金石）
  event.shaped(Item.of('simcreative:domain_key_1', 2), [
    ' B ',
    'LAL',
    ' I ',
  ], {
    B: '#c:ingots/bronze',
    L: 'minecraft:lapis_lazuli',
    A: 'minecraft:amethyst_shard',
    I: 'minecraft:iron_ingot',
  }).id('cmnh:domain_key_1_hand')

  // II 阶 · 初钢奥术秘钥（钢锭 + 魔源宝石 + I 阶秘钥 + 金锭）
  event.shaped(Item.of('simcreative:domain_key_2', 2), [
    ' S ',
    'GKG',
    ' M ',
  ], {
    S: '#c:ingots/steel',
    G: 'ars_nouveau:source_gem',
    K: 'simcreative:domain_key_1',
    M: 'minecraft:gold_ingot',
  }).id('cmnh:domain_key_2_hand')

  // III 阶 · 精金福鲁伊克斯秘钥（Oritech 精金 + 铜板 + 福鲁伊克斯水晶 + II 阶秘钥）
  event.shaped(Item.of('simcreative:domain_key_3', 2), [
    ' A ',
    'CKC',
    ' F ',
  ], {
    A: 'oritech:adamant_ingot',
    C: 'create:copper_sheet',
    K: 'simcreative:domain_key_2',
    F: 'ae2:fluix_crystal',
  }).id('cmnh:domain_key_3_hand')

  // IV 阶 · 气压生化秘钥（气动 PCB + 生化钢 + AE2 运算处理器 + III 阶秘钥）
  event.shaped(Item.of('simcreative:domain_key_4', 2), [
    ' B ',
    'PKP',
    ' C ',
  ], {
    B: 'oritech:biosteel_ingot',
    P: 'pneumaticcraft:printed_circuit_board',
    K: 'simcreative:domain_key_3',
    C: 'ae2:calculation_processor',
  }).id('cmnh:domain_key_4_hand')

  // V 阶 · 终焉秘钥（生化钢 + 气动 PCB + AE2 工程处理器 + 下界合金 + IV 阶秘钥）
  // 严格遵守 2222 红线：不含七阶核心、量子机壳、反物质或 V 阶副本掉落物
  event.shaped(Item.of('simcreative:domain_key_5', 2), [
    'BPB',
    'EKE',
    'BNB',
  ], {
    B: 'oritech:biosteel_ingot',
    P: 'pneumaticcraft:printed_circuit_board',
    E: 'ae2:engineering_processor',
    K: 'simcreative:domain_key_4',
    N: 'minecraft:netherite_ingot',
  }).id('cmnh:domain_key_5_hand')

  // =========================================================================
  // 3. 五阶星穹秘钥 · 工业批量高产产线（每轮 4 张）
  //    I-IV 阶：Oritech 装配机（4 输入）；V 阶：气动压力室（5 输入）
  // =========================================================================
  addOritechAssembler(
    'cmnh:domain_key_1_assembler',
    [
      { tag: 'c:ingots/bronze' },
      { item: 'minecraft:amethyst_shard' },
      { item: 'minecraft:lapis_lazuli' },
      { item: 'create:copper_sheet' },
    ],
    'simcreative:domain_key_1',
    4,
    100
  )

  addOritechAssembler(
    'cmnh:domain_key_2_assembler',
    [
      { tag: 'c:ingots/steel' },
      { item: 'ars_nouveau:source_gem' },
      { item: 'simcreative:domain_key_1' },
      { item: 'create:brass_sheet' },
    ],
    'simcreative:domain_key_2',
    4,
    120
  )

  addOritechAssembler(
    'cmnh:domain_key_3_assembler',
    [
      { item: 'oritech:adamant_ingot' },
      { item: 'create:copper_sheet' },
      { item: 'ae2:fluix_crystal' },
      { item: 'simcreative:domain_key_2' },
    ],
    'simcreative:domain_key_3',
    4,
    150
  )

  addOritechAssembler(
    'cmnh:domain_key_4_assembler',
    [
      { item: 'oritech:biosteel_ingot' },
      { item: 'pneumaticcraft:printed_circuit_board' },
      { item: 'ae2:calculation_processor' },
      { item: 'simcreative:domain_key_3' },
    ],
    'simcreative:domain_key_4',
    4,
    180
  )

  addPressureChamber(
    'cmnh:domain_key_5_pressure_chamber',
    [
      { count: 2, item: 'oritech:biosteel_ingot' },
      { count: 1, item: 'pneumaticcraft:printed_circuit_board' },
      { count: 1, item: 'ae2:engineering_processor' },
      { count: 1, item: 'minecraft:netherite_ingot' },
      { count: 2, item: 'simcreative:domain_key_4' },
    ],
    3.0,
    [{ count: 4, id: 'simcreative:domain_key_5' }]
  )

  // =========================================================================
  // 4. 自动化秘境之门 & 秘境自动机器人（中后期自动化刷本）
  // =========================================================================
  event.shaped('simcreative:auto_domain_gate', [
    'DUD',
    'AGA',
    'DCD',
  ], {
    D: 'oritech:duratium_ingot',
    U: 'oritech:processing_unit',
    A: 'create:mechanical_arm',
    G: 'simcreative:domain_gate',
    C: 'oritech:machine_core_5',
  }).id('cmnh:auto_domain_gate')

  event.shaped('simcreative:domain_bot', [
    'DUD',
    'MTR',
    'CSW',
  ], {
    D: 'oritech:duratium_ingot',
    U: 'oritech:processing_unit',
    M: 'oritech:motor',
    T: 'cataclysm_spellbooks:technomancy_rune',
    R: 'cataclysm_spellbooks:arcane_cog',
    C: 'oritech:machine_core_4',
    S: 'minecraft:netherite_sword',
    W: 'create:mechanical_arm',
  }).id('cmnh:domain_bot_hand')

  // 压力室量产秘境自动机器人（每次产出 2 台，显著降低后期多门部署成本）
  addPressureChamber(
    'cmnh:domain_bot_pressure_chamber',
    [
      { count: 2, item: 'oritech:duratium_ingot' },
      { count: 1, item: 'oritech:processing_unit' },
      { count: 1, item: 'oritech:motor' },
      { count: 1, item: 'cataclysm_spellbooks:technomancy_rune' },
      { count: 1, item: 'cataclysm_spellbooks:arcane_cog' },
      { count: 1, item: 'oritech:machine_core_4' },
    ],
    3.5,
    [{ count: 2, id: 'simcreative:domain_bot' }]
  )

  // =========================================================================
  // 5. 秘境记忆芯片 & 星穹演武机（离线无实体刷本自动化，对齐全包统一量子锚点）
  // =========================================================================
  event.shaped('simcreative:domain_memory_chip', [
    'SAS',
    'GCG',
    'SAS',
  ], {
    S: '#c:ingots/steel',
    A: 'minecraft:amethyst_shard',
    G: 'minecraft:gold_ingot',
    C: 'ae2:calculation_processor',
  }).id('cmnh:domain_memory_chip')

  event.shaped('simcreative:domain_simulator', [
    'ECE',
    'QGQ',
    'TMT',
  ], {
    E: 'kubejs:quantum_circuit',
    C: 'kubejs:quantum_casing',
    Q: 'ae2:quantum_entangled_singularity',
    G: 'simcreative:auto_domain_gate',
    T: 'cataclysm_spellbooks:technomancy_rune',
    M: 'oritech:machine_core_7',
  }).id('cmnh:domain_simulator')
})
