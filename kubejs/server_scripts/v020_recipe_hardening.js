// ============================================================================
// CMNH v0.2.0 08 方案超模机器加贵与配方收紧统一服务端脚本（支持 /reload）
//   - 覆盖 08-配方加贵逐项表.json 全部 120 条非 space_multiblocks 加贵项
//     （001-004、006-018、021-123，含 070 裂变控制棒组件与 071 聚变控制器）
//   - 另 3 条（005 M3 星帆织造厂批次、019 弹射器、020 接收器）原位维护于 space_multiblocks.js
//   - 严守原则：
//       1) 绝不按 output 粗暴全删，严格按 exact id 校验原方存在后定点移除并同名重建；
//       2) 保留原生 neoforge:conditions / sophisticatedcore:item_enabled 语义（原方未加载则跳过，绝不强行复活禁用方）；
//       3) 完整保留原生序列化器类型与组件（enderio:shaped_entity_storage、mekanism:mek_data、titanium:augments 等）；
//       4) 全文件严格遵守 KubeJS 7 Rhino 安全（仅使用 var 与 .forEach，零 const / let）。
// ============================================================================

(function () {
    ServerEvents.recipes(function (event) {
        var HARDENING_ENTRIES = [
            // #001 [S] dysoncubeproject:solar_sail (dysoncubeproject:solar_sail)
            {
              "num": "001",
              "grade": "S",
              "id": "dysoncubeproject:solar_sail",
              "target": "dysoncubeproject:solar_sail",
              "reqMods": [
                "ad_astra",
                "create",
                "dysoncubeproject",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "ad_astra:photovoltaic_etrium_cell",
                "create:copper_sheet",
                "dysoncubeproject:solar_sail",
                "industrialforegoing:plastic",
                "minecraft:glass",
                "minecraft:lapis_lazuli"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "G": {
                    "item": "minecraft:glass"
                  },
                  "C": {
                    "item": "create:copper_sheet"
                  },
                  "P": {
                    "item": "industrialforegoing:plastic"
                  },
                  "V": {
                    "item": "ad_astra:photovoltaic_etrium_cell"
                  },
                  "L": {
                    "item": "minecraft:lapis_lazuli"
                  }
                },
                "pattern": [
                  "GCG",
                  "PVP",
                  "LCL"
                ],
                "result": {
                  "id": "dysoncubeproject:solar_sail",
                  "count": 2
                }
              }
            },
            // #002 [S] dysoncubeproject:beam (dysoncubeproject:beam)
            {
              "num": "002",
              "grade": "S",
              "id": "dysoncubeproject:beam",
              "target": "dysoncubeproject:beam",
              "reqMods": [
                "ad_astra",
                "dysoncubeproject",
                "immersiveengineering",
                "tfmg"
              ],
              "forbidMods": [],
              "reqItems": [
                "ad_astra:ostrum_plate",
                "dysoncubeproject:beam",
                "immersiveengineering:component_steel",
                "minecraft:iron_bars",
                "tfmg:heavy_plate"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "H": {
                    "item": "tfmg:heavy_plate"
                  },
                  "O": {
                    "item": "ad_astra:ostrum_plate"
                  },
                  "B": {
                    "item": "minecraft:iron_bars"
                  },
                  "C": {
                    "item": "immersiveengineering:component_steel"
                  }
                },
                "pattern": [
                  "HOH",
                  "BCB",
                  "HOH"
                ],
                "result": {
                  "id": "dysoncubeproject:beam",
                  "count": 2
                }
              }
            },
            // #003 [S] dysoncubeproject:solar_sail_package (dysoncubeproject:solar_sail_package)
            {
              "num": "003",
              "grade": "S",
              "id": "dysoncubeproject:solar_sail_package",
              "target": "dysoncubeproject:solar_sail_package",
              "reqMods": [
                "dysoncubeproject",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "dysoncubeproject:solar_sail",
                "dysoncubeproject:solar_sail_package",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "G": {
                    "item": "dysoncubeproject:solar_sail"
                  },
                  "I": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "GGG",
                  "GIG",
                  "GGG"
                ],
                "result": {
                  "count": 1,
                  "id": "dysoncubeproject:solar_sail_package"
                }
              }
            },
            // #004 [S] dysoncubeproject:beam_package (dysoncubeproject:beam_package)
            {
              "num": "004",
              "grade": "S",
              "id": "dysoncubeproject:beam_package",
              "target": "dysoncubeproject:beam_package",
              "reqMods": [
                "dysoncubeproject",
                "tfmg"
              ],
              "forbidMods": [],
              "reqItems": [
                "dysoncubeproject:beam",
                "dysoncubeproject:beam_package",
                "tfmg:steel_mechanism"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "G": {
                    "item": "dysoncubeproject:beam"
                  },
                  "I": {
                    "item": "tfmg:steel_mechanism"
                  }
                },
                "pattern": [
                  " G ",
                  "GIG",
                  " G "
                ],
                "result": {
                  "count": 1,
                  "id": "dysoncubeproject:beam_package"
                }
              }
            },
            // #006 [S] industrialforegoing:mycelial_reactor (industrialforegoing:dissolution_chamber/mycelial_reactor)
            {
              "num": "006",
              "grade": "S",
              "id": "industrialforegoing:dissolution_chamber/mycelial_reactor",
              "target": "industrialforegoing:mycelial_reactor",
              "reqMods": [
                "industrialforegoing",
                "kubejs",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:machine_frame_supreme",
                "industrialforegoing:mycelial_reactor",
                "kubejs:quantum_circuit",
                "minecraft:nether_star",
                "minecraft:netherite_ingot",
                "oritech:superconductor"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "kubejs:quantum_circuit"
                  },
                  {
                    "item": "industrialforegoing:machine_frame_supreme"
                  },
                  {
                    "item": "kubejs:quantum_circuit"
                  },
                  {
                    "item": "minecraft:netherite_ingot"
                  },
                  {
                    "item": "minecraft:netherite_ingot"
                  },
                  {
                    "item": "oritech:superconductor"
                  },
                  {
                    "item": "minecraft:nether_star"
                  },
                  {
                    "item": "oritech:superconductor"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:ether_gas"
                },
                "output": {
                  "count": 1,
                  "id": "industrialforegoing:mycelial_reactor"
                },
                "processingTime": 1200
              }
            },
            // #007 [S] industrialforegoing:laser_drill (industrialforegoing:laser_drill)
            {
              "num": "007",
              "grade": "S",
              "id": "industrialforegoing:laser_drill",
              "target": "industrialforegoing:laser_drill",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:laser_drill",
                "industrialforegoing:machine_frame_advanced",
                "minecraft:piston",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "item": "minecraft:piston"
                  },
                  "f": {
                    "tag": "c:gears/diamond"
                  },
                  "g": {
                    "tag": "c:gears/gold"
                  },
                  "m": {
                    "item": "industrialforegoing:machine_frame_advanced"
                  },
                  "p": {
                    "tag": "c:plastics"
                  },
                  "r": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "pfp",
                  "bmb",
                  "grg"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:laser_drill"
                }
              }
            },
            // #008 [S] industrialforegoing:simulated_hydroponic_bed (industrialforegoing:simulated_hydroponic_bed)
            {
              "num": "008",
              "grade": "S",
              "id": "industrialforegoing:simulated_hydroponic_bed",
              "target": "industrialforegoing:simulated_hydroponic_bed",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:fertilizer",
                "industrialforegoing:hydroponic_bed",
                "industrialforegoing:hydroponic_simulation_processor",
                "industrialforegoing:simulated_hydroponic_bed",
                "minecraft:iron_hoe",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "industrialforegoing:fertilizer"
                  },
                  "D": {
                    "item": "industrialforegoing:hydroponic_simulation_processor"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "S": {
                    "item": "minecraft:iron_hoe"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  },
                  "Y": {
                    "item": "industrialforegoing:hydroponic_bed"
                  }
                },
                "pattern": [
                  "PDP",
                  "YBS",
                  "GZG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:simulated_hydroponic_bed"
                }
              }
            },
            // #009 [S] immersiveengineering:cloche (immersiveengineering:crafting/cloche)
            {
              "num": "009",
              "grade": "S",
              "id": "immersiveengineering:crafting/cloche",
              "target": "immersiveengineering:cloche",
              "reqMods": [
                "create",
                "immersiveengineering",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "immersiveengineering:basic_engineering",
                "immersiveengineering:cloche",
                "immersiveengineering:light_bulb",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "c": {
                    "item": "create:precision_mechanism"
                  },
                  "e": {
                    "item": "immersiveengineering:light_bulb"
                  },
                  "g": {
                    "tag": "c:glass_blocks"
                  },
                  "w": {
                    "item": "immersiveengineering:basic_engineering"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "Y": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "geg",
                  "gcg",
                  "ZwY"
                ],
                "result": {
                  "count": 1,
                  "id": "immersiveengineering:cloche"
                }
              }
            },
            // #010 [S] actuallyadditions:lens_of_the_miner (actuallyadditions:lens_of_the_miner)
            {
              "num": "010",
              "grade": "S",
              "id": "actuallyadditions:lens_of_the_miner",
              "target": "actuallyadditions:lens_of_the_miner",
              "reqMods": [
                "actuallyadditions",
                "ae2",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:black_quartz",
                "actuallyadditions:lens",
                "actuallyadditions:lens_of_the_miner",
                "ae2:engineering_processor",
                "oritech:machine_core_4"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "actuallyadditions:black_quartz"
                  },
                  "C": {
                    "item": "ae2:engineering_processor"
                  },
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "E": {
                    "tag": "c:gems/emerald"
                  },
                  "G": {
                    "tag": "c:ingots/gold"
                  },
                  "I": {
                    "item": "oritech:machine_core_4"
                  },
                  "L": {
                    "item": "actuallyadditions:lens"
                  },
                  "P": {
                    "tag": "c:gems/lapis"
                  },
                  "Q": {
                    "tag": "c:gems/quartz"
                  }
                },
                "pattern": [
                  "DGI",
                  "CLB",
                  "QPE"
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:lens_of_the_miner"
                }
              }
            },
            // #011 [S] oritech:quarry_addon (oritech:crafting/addon/quarry)
            {
              "num": "011",
              "grade": "S",
              "id": "oritech:crafting/addon/quarry",
              "target": "oritech:quarry_addon",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:diamond_pickaxe",
                "oritech:machine_core_5",
                "oritech:motor",
                "oritech:quarry_addon"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "minecraft:diamond_pickaxe"
                  },
                  "f": {
                    "tag": "c:plates/plastic"
                  },
                  "s": {
                    "item": "oritech:motor"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:quarry_addon"
                }
              }
            },
            // #012 [S] occultism:dimensional_mineshaft (occultism:ritual/craft_dimensional_mineshaft)
            {
              "num": "012",
              "grade": "S",
              "id": "occultism:ritual/craft_dimensional_mineshaft",
              "target": "occultism:dimensional_mineshaft",
              "reqMods": [
                "botania",
                "occultism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "occultism:book_of_binding_bound_djinni",
                "occultism:dimensional_mineshaft",
                "occultism:otherrock",
                "occultism:otherstone",
                "occultism:ritual_dummy/craft_dimensional_mineshaft",
                "occultism:spirit_attuned_crystal",
                "oritech:machine_core_4"
              ],
              "recipe": {
                "type": "occultism:ritual",
                "activation_item": {
                  "item": "occultism:book_of_binding_bound_djinni"
                },
                "duration": 150,
                "ingredients": [
                  {
                    "item": "oritech:machine_core_4"
                  },
                  {
                    "item": "botania:mana_diamond"
                  },
                  {
                    "type": "neoforge:compound",
                    "children": [
                      {
                        "item": "occultism:otherstone"
                      },
                      {
                        "item": "occultism:otherrock"
                      }
                    ]
                  },
                  {
                    "type": "neoforge:compound",
                    "children": [
                      {
                        "item": "occultism:otherstone"
                      },
                      {
                        "item": "occultism:otherrock"
                      }
                    ]
                  },
                  {
                    "tag": "c:ingots/gold"
                  },
                  {
                    "tag": "c:storage_blocks/iesnium"
                  },
                  {
                    "item": "occultism:spirit_attuned_crystal"
                  }
                ],
                "pentacle_id": "occultism:craft_djinni",
                "result": {
                  "count": 1,
                  "id": "occultism:dimensional_mineshaft"
                },
                "ritual_dummy": {
                  "count": 1,
                  "id": "occultism:ritual_dummy/craft_dimensional_mineshaft"
                },
                "ritual_type": "occultism:craft"
              }
            },
            // #013 [S] industrialforegoing:mob_duplicator (industrialforegoing:mob_duplicator)
            {
              "num": "013",
              "grade": "S",
              "id": "industrialforegoing:mob_duplicator",
              "target": "industrialforegoing:mob_duplicator",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:mob_duplicator",
                "minecraft:emerald",
                "minecraft:magma_cream",
                "minecraft:nether_wart",
                "oritech:machine_core_6"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "minecraft:magma_cream"
                  },
                  "E": {
                    "item": "minecraft:emerald"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "R": {
                    "item": "oritech:machine_core_6"
                  },
                  "W": {
                    "item": "minecraft:nether_wart"
                  }
                },
                "pattern": [
                  "PWP",
                  "CMC",
                  "ERE"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:mob_duplicator"
                }
              }
            },
            // #014 [S] enderio:powered_spawner (enderio:powered_spawner)
            {
              "num": "014",
              "grade": "S",
              "id": "enderio:powered_spawner",
              "target": "enderio:powered_spawner",
              "reqMods": [
                "enderio",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:broken_spawner",
                "enderio:ensouled_chassis",
                "enderio:powered_spawner",
                "enderio:z_logic_controller",
                "oritech:machine_core_6"
              ],
              "recipe": {
                "type": "enderio:shaped_entity_storage",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "enderio:broken_spawner"
                  },
                  "C": {
                    "item": "enderio:ensouled_chassis"
                  },
                  "I": {
                    "tag": "c:ingots/soularium"
                  },
                  "V": {
                    "tag": "c:gems/vibrant_crystal"
                  },
                  "Z": {
                    "item": "enderio:z_logic_controller"
                  },
                  "Y": {
                    "item": "oritech:machine_core_6"
                  }
                },
                "pattern": [
                  "YBI",
                  "ICI",
                  "VZV"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:powered_spawner"
                }
              }
            },
            // #015 [S] create_enchantment_industry:printer (create_enchantment_industry:crafting/printer)
            {
              "num": "015",
              "grade": "S",
              "id": "create_enchantment_industry:crafting/printer",
              "target": "create_enchantment_industry:printer",
              "reqMods": [
                "create",
                "create_enchantment_industry",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "create:spout",
                "create_enchantment_industry:printer",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "-": {
                    "item": "create:precision_mechanism"
                  },
                  "=": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "o": {
                    "item": "create:spout"
                  }
                },
                "pattern": [
                  "-",
                  "o",
                  "="
                ],
                "result": {
                  "count": 1,
                  "id": "create_enchantment_industry:printer"
                }
              }
            },
            // #016 [S] industrialforegoing:range_addon_tier_11 (industrialforegoing:dissolution_chamber/range_addon_tier_11)
            {
              "num": "016",
              "grade": "S",
              "id": "industrialforegoing:dissolution_chamber/range_addon_tier_11",
              "target": "industrialforegoing:range_addon_tier_11",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:range_addon_tier_10",
                "industrialforegoing:range_addon_tier_11",
                "minecraft:emerald",
                "minecraft:glass_pane",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "industrialforegoing:range_addon_tier_10"
                  },
                  {
                    "item": "oritech:machine_core_5"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:emerald"
                  },
                  {
                    "item": "minecraft:emerald"
                  },
                  {
                    "item": "minecraft:emerald"
                  },
                  {
                    "item": "minecraft:emerald"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:latex"
                },
                "output": {
                  "components": {
                    "titanium:augments": {
                      "Range": 11.0
                    }
                  },
                  "count": 1,
                  "id": "industrialforegoing:range_addon_tier_11"
                },
                "processingTime": 200
              }
            },
            // #017 [S] oritech:machine_yield_addon (oritech:crafting/addon/yield)
            {
              "num": "017",
              "grade": "S",
              "id": "oritech:crafting/addon/yield",
              "target": "oritech:machine_yield_addon",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:enderic_lens",
                "oritech:machine_core_4",
                "oritech:machine_yield_addon"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:enderic_lens"
                  },
                  "f": {
                    "tag": "c:plates/plastic"
                  },
                  "s": {
                    "tag": "c:ingots/electrum"
                  },
                  "Z": {
                    "item": "oritech:machine_core_4"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:machine_yield_addon"
                }
              }
            },
            // #018 [S] oritechthings:addon_block_cross_dimensional (oritechthings:assembler/addon_block_cross_dimensional)
            {
              "num": "018",
              "grade": "S",
              "id": "oritechthings:assembler/addon_block_cross_dimensional",
              "target": "oritechthings:addon_block_cross_dimensional",
              "reqMods": [
                "oritech",
                "oritechthings"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:advanced_computing_engine",
                "oritech:heisenberg_compensator",
                "oritech:machine_core_5",
                "oritech:superconductor",
                "oritechthings:addon_block_cross_dimensional"
              ],
              "recipe": {
                "type": "oritech:assembler",
                "fluidInputAmount": 0,
                "fluidInputVariant": "minecraft:empty",
                "fluidOutputAmount": 0,
                "fluidOutputVariant": "minecraft:empty",
                "ingredients": [
                  {
                    "item": "oritech:machine_core_5"
                  },
                  {
                    "item": "oritech:heisenberg_compensator"
                  },
                  {
                    "item": "oritech:advanced_computing_engine"
                  },
                  {
                    "item": "oritech:superconductor"
                  }
                ],
                "results": [
                  {
                    "count": 1,
                    "id": "oritechthings:addon_block_cross_dimensional"
                  }
                ],
                "time": 200
              }
            },
            // #021 [A] mekanismgenerators:gas_burning_generator (mekanismgenerators:generator/gas_burning)
            {
              "num": "021",
              "grade": "A",
              "id": "mekanismgenerators:generator/gas_burning",
              "target": "mekanismgenerators:gas_burning_generator",
              "reqMods": [
                "mekanism",
                "mekanismgenerators",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanism:electrolytic_core",
                "mekanism:steel_casing",
                "mekanismgenerators:gas_burning_generator",
                "oritech:machine_core_4"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "tag": "mekanism:alloys/infused"
                  },
                  "C": {
                    "item": "mekanism:electrolytic_core"
                  },
                  "O": {
                    "tag": "c:ingots/osmium"
                  },
                  "X": {
                    "item": "mekanism:steel_casing"
                  },
                  "Z": {
                    "item": "oritech:machine_core_4"
                  }
                },
                "pattern": [
                  "OZO",
                  "XCX",
                  "OAO"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanismgenerators:gas_burning_generator"
                }
              }
            },
            // #022 [A] mekanismgenerators:rotational_complex (mekanismgenerators:rotational_complex)
            {
              "num": "022",
              "grade": "A",
              "id": "mekanismgenerators:rotational_complex",
              "target": "mekanismgenerators:rotational_complex",
              "reqMods": [
                "mekanismgenerators",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanismgenerators:rotational_complex",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "tag": "mekanism:alloys/infused"
                  },
                  "C": {
                    "tag": "c:circuits/advanced"
                  },
                  "S": {
                    "tag": "c:ingots/steel"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "SAS",
                  "CZC",
                  "SAS"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanismgenerators:rotational_complex"
                }
              }
            },
            // #023 [A] oritech:fuel_generator_block (oritech:crafting/fuelgen)
            {
              "num": "023",
              "grade": "A",
              "id": "oritech:crafting/fuelgen",
              "target": "oritech:fuel_generator_block",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:basic_generator_block",
                "oritech:enderic_lens",
                "oritech:fuel_generator_block",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:enderic_lens"
                  },
                  "f": {
                    "tag": "c:ingots/steel"
                  },
                  "s": {
                    "item": "oritech:basic_generator_block"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:fuel_generator_block"
                }
              }
            },
            // #024 [A] industrialforegoing:hydroponic_bed (industrialforegoing:hydroponic_bed)
            {
              "num": "024",
              "grade": "A",
              "id": "industrialforegoing:hydroponic_bed",
              "target": "industrialforegoing:hydroponic_bed",
              "reqMods": [
                "industrialforegoing",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:fertilizer",
                "industrialforegoing:hydroponic_bed",
                "minecraft:dirt",
                "minecraft:iron_hoe",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "industrialforegoing:fertilizer"
                  },
                  "D": {
                    "item": "minecraft:dirt"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/simple"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "S": {
                    "item": "minecraft:iron_hoe"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "PDP",
                  "ZBS",
                  "GMG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:hydroponic_bed"
                }
              }
            },
            // #025 [A] actuallyadditions:vertical_digger (actuallyadditions:vertical_digger)
            {
              "num": "025",
              "grade": "A",
              "id": "actuallyadditions:vertical_digger",
              "target": "actuallyadditions:vertical_digger",
              "reqMods": [
                "actuallyadditions",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:empowered_void_crystal",
                "actuallyadditions:iron_casing",
                "actuallyadditions:vertical_digger",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "actuallyadditions:empowered_void_crystal"
                  },
                  "D": {
                    "tag": "actuallyadditions:drills"
                  },
                  "I": {
                    "item": "actuallyadditions:iron_casing"
                  },
                  "R": {
                    "tag": "c:storage_blocks/redstone"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "IZI",
                  "RCR",
                  "IDI"
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:vertical_digger"
                }
              }
            },
            // #026 [A] oritech:destroyer_block (oritech:crafting/destroyer)
            {
              "num": "026",
              "grade": "A",
              "id": "oritech:crafting/destroyer",
              "target": "oritech:destroyer_block",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:destroyer_block",
                "oritech:laser_arm_block",
                "oritech:machine_core_4",
                "oritech:motor",
                "oritech:pulverizer_block"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:pulverizer_block"
                  },
                  "f": {
                    "item": "oritech:motor"
                  },
                  "m": {
                    "item": "oritech:motor"
                  },
                  "s": {
                    "item": "oritech:laser_arm_block"
                  },
                  "Z": {
                    "item": "oritech:machine_core_4"
                  }
                },
                "pattern": [
                  "fsf",
                  "mcm",
                  "bZb"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:destroyer_block"
                }
              }
            },
            // #027 [A] oritech:deep_drill_block (oritech:crafting/deepdrill)
            {
              "num": "027",
              "grade": "A",
              "id": "oritech:crafting/deepdrill",
              "target": "oritech:deep_drill_block",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:deep_drill_block",
                "oritech:duratium_ingot",
                "oritech:heisenberg_compensator",
                "oritech:machine_core_6",
                "oritech:motor",
                "oritech:overcharged_crystal"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:heisenberg_compensator"
                  },
                  "f": {
                    "item": "oritech:duratium_ingot"
                  },
                  "m": {
                    "item": "oritech:motor"
                  },
                  "s": {
                    "item": "oritech:overcharged_crystal"
                  },
                  "Z": {
                    "item": "oritech:machine_core_6"
                  }
                },
                "pattern": [
                  "fsf",
                  "mcm",
                  "bZb"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:deep_drill_block"
                }
              }
            },
            // #028 [A] alexscaves:quarry (alexscaves:magnetic_quarry)
            {
              "num": "028",
              "grade": "A",
              "id": "alexscaves:magnetic_quarry",
              "target": "alexscaves:quarry",
              "reqMods": [
                "alexscaves",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "alexscaves:azure_neodymium_ingot",
                "alexscaves:heart_of_iron",
                "alexscaves:quarry",
                "alexscaves:scrap_metal_plate",
                "oritech:machine_core_4"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "ZDS",
                  "NHN",
                  "SDS"
                ],
                "key": {
                  "N": {
                    "item": "alexscaves:azure_neodymium_ingot"
                  },
                  "S": {
                    "item": "alexscaves:scrap_metal_plate"
                  },
                  "D": {
                    "tag": "alexscaves:gems/diamond"
                  },
                  "H": {
                    "item": "alexscaves:heart_of_iron"
                  },
                  "Z": {
                    "item": "oritech:machine_core_4"
                  }
                },
                "result": {
                  "id": "alexscaves:quarry",
                  "count": 1
                }
              }
            },
            // #029 [A] botania:orechid (botania:petal_apothecary/orechid)
            {
              "num": "029",
              "grade": "A",
              "id": "botania:petal_apothecary/orechid",
              "target": "botania:orechid",
              "reqMods": [
                "botania"
              ],
              "forbidMods": [
                "gardenofglass"
              ],
              "reqItems": [
                "botania:mana_diamond",
                "botania:orechid",
                "botania:redstone_root",
                "botania:rune_of_greed",
                "botania:rune_of_pride",
                "botania:terrasteel_ingot"
              ],
              "recipe": {
                "type": "botania:petal_apothecary",
                "ingredients": [
                  {
                    "item": "botania:mana_diamond"
                  },
                  {
                    "tag": "botania:petals/gray"
                  },
                  {
                    "item": "botania:terrasteel_ingot"
                  },
                  {
                    "tag": "botania:petals/green"
                  },
                  {
                    "tag": "botania:petals/red"
                  },
                  {
                    "item": "botania:rune_of_pride"
                  },
                  {
                    "item": "botania:rune_of_greed"
                  },
                  {
                    "item": "botania:redstone_root"
                  },
                  {
                    "tag": "c:dusts/pixie"
                  }
                ],
                "output": {
                  "count": 1,
                  "id": "botania:orechid"
                },
                "reagent": {
                  "tag": "botania:seed_apothecary_reagent"
                }
              }
            },
            // #030 [A] botania:orechid_ignem (botania:petal_apothecary/orechid_ignem)
            {
              "num": "030",
              "grade": "A",
              "id": "botania:petal_apothecary/orechid_ignem",
              "target": "botania:orechid_ignem",
              "reqMods": [
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "botania:orechid_ignem",
                "botania:redstone_root",
                "botania:rune_of_greed",
                "botania:rune_of_pride",
                "botania:terrasteel_ingot"
              ],
              "recipe": {
                "type": "botania:petal_apothecary",
                "ingredients": [
                  {
                    "item": "botania:mana_diamond"
                  },
                  {
                    "tag": "botania:petals/red"
                  },
                  {
                    "item": "botania:terrasteel_ingot"
                  },
                  {
                    "tag": "botania:petals/white"
                  },
                  {
                    "tag": "botania:petals/pink"
                  },
                  {
                    "item": "botania:rune_of_pride"
                  },
                  {
                    "item": "botania:rune_of_greed"
                  },
                  {
                    "item": "botania:redstone_root"
                  },
                  {
                    "tag": "c:dusts/pixie"
                  }
                ],
                "output": {
                  "count": 1,
                  "id": "botania:orechid_ignem"
                },
                "reagent": {
                  "tag": "botania:seed_apothecary_reagent"
                }
              }
            },
            // #031 [A] mysticalagriculture:tertium_growth_accelerator (mysticalagriculture:tertium_growth_accelerator)
            {
              "num": "031",
              "grade": "A",
              "id": "mysticalagriculture:tertium_growth_accelerator",
              "target": "mysticalagriculture:tertium_growth_accelerator",
              "reqMods": [
                "botania",
                "mysticalagriculture"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:manasteel_ingot",
                "mysticalagriculture:tertium_essence",
                "mysticalagriculture:tertium_gemstone",
                "mysticalagriculture:tertium_growth_accelerator"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "EZE",
                  "SDS",
                  "EYE"
                ],
                "key": {
                  "E": {
                    "item": "mysticalagriculture:tertium_essence"
                  },
                  "S": {
                    "tag": "c:stones"
                  },
                  "D": {
                    "item": "mysticalagriculture:tertium_gemstone"
                  },
                  "Z": {
                    "item": "botania:manasteel_ingot"
                  },
                  "Y": {
                    "item": "botania:manasteel_ingot"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:tertium_growth_accelerator",
                  "count": 3
                }
              }
            },
            // #032 [A] mysticalagriculture:imperium_growth_accelerator (mysticalagriculture:imperium_growth_accelerator)
            {
              "num": "032",
              "grade": "A",
              "id": "mysticalagriculture:imperium_growth_accelerator",
              "target": "mysticalagriculture:imperium_growth_accelerator",
              "reqMods": [
                "botania",
                "mysticalagriculture"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:manasteel_ingot",
                "mysticalagriculture:imperium_essence",
                "mysticalagriculture:imperium_gemstone",
                "mysticalagriculture:imperium_growth_accelerator"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "EZE",
                  "SDS",
                  "EYE"
                ],
                "key": {
                  "E": {
                    "item": "mysticalagriculture:imperium_essence"
                  },
                  "S": {
                    "tag": "c:stones"
                  },
                  "D": {
                    "item": "mysticalagriculture:imperium_gemstone"
                  },
                  "Z": {
                    "item": "botania:manasteel_ingot"
                  },
                  "Y": {
                    "item": "botania:manasteel_ingot"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:imperium_growth_accelerator",
                  "count": 3
                }
              }
            },
            // #033 [A] mysticalagriculture:supremium_growth_accelerator (mysticalagriculture:supremium_growth_accelerator)
            {
              "num": "033",
              "grade": "A",
              "id": "mysticalagriculture:supremium_growth_accelerator",
              "target": "mysticalagriculture:supremium_growth_accelerator",
              "reqMods": [
                "botania",
                "mysticalagriculture"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:manasteel_ingot",
                "mysticalagriculture:supremium_essence",
                "mysticalagriculture:supremium_gemstone",
                "mysticalagriculture:supremium_growth_accelerator"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "EZE",
                  "SDS",
                  "EYE"
                ],
                "key": {
                  "E": {
                    "item": "mysticalagriculture:supremium_essence"
                  },
                  "S": {
                    "tag": "c:stones"
                  },
                  "D": {
                    "item": "mysticalagriculture:supremium_gemstone"
                  },
                  "Z": {
                    "item": "botania:manasteel_ingot"
                  },
                  "Y": {
                    "item": "botania:manasteel_ingot"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:supremium_growth_accelerator",
                  "count": 3
                }
              }
            },
            // #034 [A] industrialforegoing:mob_crusher (industrialforegoing:mob_crusher)
            {
              "num": "034",
              "grade": "A",
              "id": "industrialforegoing:mob_crusher",
              "target": "industrialforegoing:mob_crusher",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:mob_crusher",
                "minecraft:book",
                "minecraft:iron_sword",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:book"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "R": {
                    "item": "oritech:processing_unit"
                  },
                  "S": {
                    "item": "minecraft:iron_sword"
                  }
                },
                "pattern": [
                  "PSP",
                  "BMB",
                  "GRG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:mob_crusher"
                }
              }
            },
            // #035 [A] industrialforegoing:stasis_chamber (industrialforegoing:stasis_chamber)
            {
              "num": "035",
              "grade": "A",
              "id": "industrialforegoing:stasis_chamber",
              "target": "industrialforegoing:stasis_chamber",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:stasis_chamber",
                "minecraft:ghast_tear",
                "minecraft:piston",
                "minecraft:soul_sand",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "g": {
                    "item": "minecraft:ghast_tear"
                  },
                  "i": {
                    "tag": "c:gears/gold"
                  },
                  "m": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "p": {
                    "item": "minecraft:piston"
                  },
                  "s": {
                    "item": "minecraft:soul_sand"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "sZs",
                  "gmg",
                  "ipi"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:stasis_chamber"
                }
              }
            },
            // #036 [A] oritech:spawner_controller_block (oritech:crafting/spawner)
            {
              "num": "036",
              "grade": "A",
              "id": "oritech:crafting/spawner",
              "target": "oritech:spawner_controller_block",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:respawn_anchor",
                "oritech:enchantment_catalyst_block",
                "oritech:machine_core_6",
                "oritech:spawner_cage_block",
                "oritech:spawner_controller_block"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "c": {
                    "item": "minecraft:respawn_anchor"
                  },
                  "p": {
                    "item": "oritech:spawner_cage_block"
                  },
                  "s": {
                    "item": "oritech:enchantment_catalyst_block"
                  },
                  "Z": {
                    "item": "oritech:machine_core_6"
                  }
                },
                "pattern": [
                  "pZp",
                  "scs",
                  "ppp"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:spawner_controller_block"
                }
              }
            },
            // #037 [A] pneumaticcraft:spawner_agitator (pneumaticcraft:spawner_agitator)
            {
              "num": "037",
              "grade": "A",
              "id": "pneumaticcraft:spawner_agitator",
              "target": "pneumaticcraft:spawner_agitator",
              "reqMods": [
                "create",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "minecraft:ghast_tear",
                "pneumaticcraft:printed_circuit_board",
                "pneumaticcraft:spawner_agitator"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "G": {
                    "item": "minecraft:ghast_tear"
                  },
                  "I": {
                    "tag": "c:ingots/compressed_iron"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "Y": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "IZI",
                  "IGI",
                  "IYI"
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:spawner_agitator"
                }
              }
            },
            // #038 [A] pneumaticcraft:pressurized_spawner (pneumaticcraft:pressurized_spawner)
            {
              "num": "038",
              "grade": "A",
              "id": "pneumaticcraft:pressurized_spawner",
              "target": "pneumaticcraft:pressurized_spawner",
              "reqMods": [
                "oritech",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:machine_core_5",
                "pneumaticcraft:advanced_pressure_tube",
                "pneumaticcraft:empty_spawner",
                "pneumaticcraft:pressurized_spawner"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "E": {
                    "item": "pneumaticcraft:empty_spawner"
                  },
                  "I": {
                    "tag": "c:ingots/compressed_iron"
                  },
                  "T": {
                    "item": "pneumaticcraft:advanced_pressure_tube"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "ZTI",
                  "TET",
                  "ITI"
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:pressurized_spawner"
                }
              }
            },
            // #039 [A] industrialforegoing:enchantment_extractor (industrialforegoing:enchantment_extractor)
            {
              "num": "039",
              "grade": "A",
              "id": "industrialforegoing:enchantment_extractor",
              "target": "industrialforegoing:enchantment_extractor",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:enchantment_extractor",
                "minecraft:book",
                "minecraft:diamond",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:book"
                  },
                  "D": {
                    "item": "minecraft:diamond"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "PZP",
                  "BMB",
                  "DGD"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:enchantment_extractor"
                }
              }
            },
            // #040 [A] industrialforegoing:enchantment_applicator (industrialforegoing:enchantment_applicator)
            {
              "num": "040",
              "grade": "A",
              "id": "industrialforegoing:enchantment_applicator",
              "target": "industrialforegoing:enchantment_applicator",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:enchantment_applicator",
                "minecraft:anvil",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:anvil"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "PZP",
                  "BMB",
                  "GBG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:enchantment_applicator"
                }
              }
            },
            // #041 [A] industrialforegoing:enchantment_factory (industrialforegoing:enchantment_factory)
            {
              "num": "041",
              "grade": "A",
              "id": "industrialforegoing:enchantment_factory",
              "target": "industrialforegoing:enchantment_factory",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:enchantment_factory",
                "minecraft:book",
                "minecraft:diamond",
                "minecraft:obsidian",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:book"
                  },
                  "D": {
                    "item": "minecraft:diamond"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "O": {
                    "item": "minecraft:obsidian"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "PBP",
                  "DMD",
                  "OZO"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:enchantment_factory"
                }
              }
            },
            // #042 [A] enderio:enchanter (enderio:enchanter)
            {
              "num": "042",
              "grade": "A",
              "id": "enderio:enchanter",
              "target": "enderio:enchanter",
              "reqMods": [
                "botania",
                "enderio"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "enderio:enchanter",
                "minecraft:book",
                "minecraft:lectern"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:book"
                  },
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "I": {
                    "tag": "c:ingots/dark_steel"
                  },
                  "L": {
                    "item": "minecraft:lectern"
                  },
                  "Z": {
                    "item": "botania:mana_diamond"
                  }
                },
                "pattern": [
                  " B ",
                  "DLD",
                  "IZI"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:enchanter"
                }
              }
            },
            // #043 [A] apotheosis:reforging_table (apotheosis:reforging_table)
            {
              "num": "043",
              "grade": "A",
              "id": "apotheosis:reforging_table",
              "target": "apotheosis:reforging_table",
              "reqMods": [
                "apotheosis",
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "apotheosis:arcane_sands",
                "apotheosis:reforging_table",
                "apotheosis:simple_reforging_table",
                "botania:terrasteel_ingot",
                "minecraft:nether_bricks"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "group": "apotheosis",
                "key": {
                  "A": {
                    "item": "apotheosis:arcane_sands"
                  },
                  "I": {
                    "tag": "c:ingots/netherite"
                  },
                  "N": {
                    "item": "minecraft:nether_bricks"
                  },
                  "S": {
                    "item": "apotheosis:simple_reforging_table"
                  },
                  "Z": {
                    "item": "botania:terrasteel_ingot"
                  }
                },
                "pattern": [
                  " I ",
                  "ASA",
                  "NZN"
                ],
                "result": {
                  "count": 1,
                  "id": "apotheosis:reforging_table"
                }
              }
            },
            // #044 [A] industrialforegoing:infinity_backpack (industrialforegoing:infinity_backpack)
            {
              "num": "044",
              "grade": "A",
              "id": "industrialforegoing:infinity_backpack",
              "target": "industrialforegoing:infinity_backpack",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:infinity_backpack",
                "minecraft:bucket",
                "minecraft:ender_pearl",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:bucket"
                  },
                  "C": {
                    "tag": "c:chests/wooden"
                  },
                  "D": {
                    "tag": "c:gears/diamond"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "P": {
                    "item": "minecraft:ender_pearl"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "CDC",
                  "BPB",
                  "GZG"
                ],
                "result": {
                  "components": {
                    "industrialforegoing:infinity_can_charge": true,
                    "industrialforegoing:infinity_item_power": 0,
                    "industrialforegoing:infinity_item_selected_tier": "poor",
                    "industrialforegoing:infinity_item_special": false
                  },
                  "count": 1,
                  "id": "industrialforegoing:infinity_backpack"
                }
              }
            },
            // #045 [A] industrialforegoing:processing_addon_tier_2 (industrialforegoing:dissolution_chamber/processing_addon_tier_2)
            {
              "num": "045",
              "grade": "A",
              "id": "industrialforegoing:dissolution_chamber/processing_addon_tier_2",
              "target": "industrialforegoing:processing_addon_tier_2",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:processing_addon_tier_1",
                "industrialforegoing:processing_addon_tier_2",
                "minecraft:crafting_table",
                "minecraft:furnace",
                "minecraft:glass_pane",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "industrialforegoing:processing_addon_tier_1"
                  },
                  {
                    "item": "oritech:processing_unit"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "item": "minecraft:furnace"
                  },
                  {
                    "item": "minecraft:crafting_table"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:latex"
                },
                "output": {
                  "components": {
                    "titanium:augments": {
                      "Processing": 3.0
                    }
                  },
                  "count": 1,
                  "id": "industrialforegoing:processing_addon_tier_2"
                },
                "processingTime": 200
              }
            },
            // #046 [A] industrialforegoing:speed_addon_tier_2 (industrialforegoing:dissolution_chamber/speed_addon_tier_2)
            {
              "num": "046",
              "grade": "A",
              "id": "industrialforegoing:dissolution_chamber/speed_addon_tier_2",
              "target": "industrialforegoing:speed_addon_tier_2",
              "reqMods": [
                "ae2",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:engineering_processor",
                "industrialforegoing:speed_addon_tier_1",
                "industrialforegoing:speed_addon_tier_2",
                "minecraft:glass_pane",
                "minecraft:sugar"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "industrialforegoing:speed_addon_tier_1"
                  },
                  {
                    "item": "ae2:engineering_processor"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "item": "minecraft:sugar"
                  },
                  {
                    "item": "minecraft:sugar"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:latex"
                },
                "output": {
                  "components": {
                    "titanium:augments": {
                      "Speed": 3.0
                    }
                  },
                  "count": 1,
                  "id": "industrialforegoing:speed_addon_tier_2"
                },
                "processingTime": 200
              }
            },
            // #047 [A] industrialforegoing:efficiency_addon_tier_2 (industrialforegoing:dissolution_chamber/efficiency_addon_tier_2)
            {
              "num": "047",
              "grade": "A",
              "id": "industrialforegoing:dissolution_chamber/efficiency_addon_tier_2",
              "target": "industrialforegoing:efficiency_addon_tier_2",
              "reqMods": [
                "ae2",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:calculation_processor",
                "industrialforegoing:efficiency_addon_tier_1",
                "industrialforegoing:efficiency_addon_tier_2",
                "minecraft:blaze_rod",
                "minecraft:glass_pane"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "industrialforegoing:efficiency_addon_tier_1"
                  },
                  {
                    "item": "ae2:calculation_processor"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "tag": "c:gears/diamond"
                  },
                  {
                    "item": "minecraft:blaze_rod"
                  },
                  {
                    "item": "minecraft:blaze_rod"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:latex"
                },
                "output": {
                  "components": {
                    "titanium:augments": {
                      "Efficiency": 0.8
                    }
                  },
                  "count": 1,
                  "id": "industrialforegoing:efficiency_addon_tier_2"
                },
                "processingTime": 200
              }
            },
            // #048 [A] industrialforegoing:range_addon_tier_10 (industrialforegoing:dissolution_chamber/range_addon_tier_10)
            {
              "num": "048",
              "grade": "A",
              "id": "industrialforegoing:dissolution_chamber/range_addon_tier_10",
              "target": "industrialforegoing:range_addon_tier_10",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:range_addon_tier_10",
                "industrialforegoing:range_addon_tier_9",
                "minecraft:glass_pane",
                "minecraft:popped_chorus_fruit",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "industrialforegoing:dissolution_chamber",
                "input": [
                  {
                    "item": "industrialforegoing:range_addon_tier_9"
                  },
                  {
                    "item": "oritech:processing_unit"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:glass_pane"
                  },
                  {
                    "item": "minecraft:popped_chorus_fruit"
                  },
                  {
                    "item": "minecraft:popped_chorus_fruit"
                  },
                  {
                    "item": "minecraft:popped_chorus_fruit"
                  },
                  {
                    "item": "minecraft:popped_chorus_fruit"
                  }
                ],
                "inputFluid": {
                  "amount": 1000,
                  "fluid": "industrialforegoing:latex"
                },
                "output": {
                  "components": {
                    "titanium:augments": {
                      "Range": 10.0
                    }
                  },
                  "count": 1,
                  "id": "industrialforegoing:range_addon_tier_10"
                },
                "processingTime": 200
              }
            },
            // #049 [A] oritech:machine_processing_addon (oritech:crafting/addon/processing)
            {
              "num": "049",
              "grade": "A",
              "id": "oritech:crafting/addon/processing",
              "target": "oritech:machine_processing_addon",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:flux_gate",
                "oritech:machine_processing_addon",
                "oritech:motor",
                "oritech:processing_unit",
                "oritech:super_ai_chip"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:flux_gate"
                  },
                  "f": {
                    "item": "oritech:motor"
                  },
                  "m": {
                    "item": "oritech:super_ai_chip"
                  },
                  "s": {
                    "tag": "c:ingots/platinum"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "fsf",
                  "mcm",
                  "bZb"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:machine_processing_addon"
                }
              }
            },
            // #050 [A] oritech:machine_processing_addon (oritech:crafting/addon/processingalt)
            {
              "num": "050",
              "grade": "A",
              "id": "oritech:crafting/addon/processingalt",
              "target": "oritech:machine_processing_addon",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:comparator",
                "oritech:machine_processing_addon",
                "oritech:motor",
                "oritech:processing_unit",
                "oritech:unholy_intelligence"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "minecraft:comparator"
                  },
                  "f": {
                    "item": "oritech:motor"
                  },
                  "m": {
                    "item": "oritech:unholy_intelligence"
                  },
                  "s": {
                    "tag": "c:ingots/electrum"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "fsf",
                  "mcm",
                  "bZb"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:machine_processing_addon"
                }
              }
            },
            // #051 [A] oritechthings:addon_block_processing_tier_7 (oritechthings:atomicforge/addon_block_processing_tier_7)
            {
              "num": "051",
              "grade": "A",
              "id": "oritechthings:atomicforge/addon_block_processing_tier_7",
              "target": "oritechthings:addon_block_processing_tier_7",
              "reqMods": [
                "oritech",
                "oritechthings"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:machine_core_5",
                "oritech:machine_processing_addon",
                "oritechthings:addon_block_processing_tier_6",
                "oritechthings:addon_block_processing_tier_7"
              ],
              "recipe": {
                "type": "oritech:atomic_forge",
                "fluidInputAmount": 0,
                "fluidInputVariant": "minecraft:empty",
                "fluidOutputAmount": 0,
                "fluidOutputVariant": "minecraft:empty",
                "ingredients": [
                  {
                    "item": "oritechthings:addon_block_processing_tier_6"
                  },
                  {
                    "item": "oritech:machine_processing_addon"
                  },
                  {
                    "item": "oritech:machine_core_5"
                  }
                ],
                "results": [
                  {
                    "count": 1,
                    "id": "oritechthings:addon_block_processing_tier_7"
                  }
                ],
                "time": 350
              }
            },
            // #052 [A] oritechthings:addon_block_speed_tier_7 (oritechthings:atomicforge/addon_block_speed_tier_7)
            {
              "num": "052",
              "grade": "A",
              "id": "oritechthings:atomicforge/addon_block_speed_tier_7",
              "target": "oritechthings:addon_block_speed_tier_7",
              "reqMods": [
                "oritech",
                "oritechthings"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:machine_core_5",
                "oritech:machine_speed_addon",
                "oritechthings:addon_block_speed_tier_6",
                "oritechthings:addon_block_speed_tier_7"
              ],
              "recipe": {
                "type": "oritech:atomic_forge",
                "fluidInputAmount": 0,
                "fluidInputVariant": "minecraft:empty",
                "fluidOutputAmount": 0,
                "fluidOutputVariant": "minecraft:empty",
                "ingredients": [
                  {
                    "item": "oritechthings:addon_block_speed_tier_6"
                  },
                  {
                    "item": "oritech:machine_speed_addon"
                  },
                  {
                    "item": "oritech:machine_core_5"
                  }
                ],
                "results": [
                  {
                    "count": 1,
                    "id": "oritechthings:addon_block_speed_tier_7"
                  }
                ],
                "time": 350
              }
            },
            // #053 [A] oritechthings:addon_block_efficiency_tier_7 (oritechthings:atomicforge/addon_block_efficiency_tier_7)
            {
              "num": "053",
              "grade": "A",
              "id": "oritechthings:atomicforge/addon_block_efficiency_tier_7",
              "target": "oritechthings:addon_block_efficiency_tier_7",
              "reqMods": [
                "oritech",
                "oritechthings"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:machine_core_5",
                "oritech:machine_efficiency_addon",
                "oritechthings:addon_block_efficiency_tier_6",
                "oritechthings:addon_block_efficiency_tier_7"
              ],
              "recipe": {
                "type": "oritech:atomic_forge",
                "fluidInputAmount": 0,
                "fluidInputVariant": "minecraft:empty",
                "fluidOutputAmount": 0,
                "fluidOutputVariant": "minecraft:empty",
                "ingredients": [
                  {
                    "item": "oritechthings:addon_block_efficiency_tier_6"
                  },
                  {
                    "item": "oritech:machine_efficiency_addon"
                  },
                  {
                    "item": "oritech:machine_core_5"
                  }
                ],
                "results": [
                  {
                    "count": 1,
                    "id": "oritechthings:addon_block_efficiency_tier_7"
                  }
                ],
                "time": 350
              }
            },
            // #054 [A] ae2:quantum_link (ae2:network/blocks/quantum_link)
            {
              "num": "054",
              "grade": "A",
              "id": "ae2:network/blocks/quantum_link",
              "target": "ae2:quantum_link",
              "reqMods": [
                "ae2",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:fluix_pearl",
                "ae2:quantum_link",
                "ae2:quartz_glass",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "a": {
                    "item": "ae2:quartz_glass"
                  },
                  "b": {
                    "item": "ae2:fluix_pearl"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "aba",
                  "bZb",
                  "aba"
                ],
                "result": {
                  "count": 1,
                  "id": "ae2:quantum_link"
                }
              }
            },
            // #055 [A] mekanism:teleporter (mekanism:teleporter)
            {
              "num": "055",
              "grade": "A",
              "id": "mekanism:teleporter",
              "target": "mekanism:teleporter",
              "reqMods": [
                "mekanism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanism:steel_casing",
                "mekanism:teleportation_core",
                "mekanism:teleporter",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "c:circuits/basic"
                  },
                  "T": {
                    "item": "mekanism:teleportation_core"
                  },
                  "X": {
                    "item": "mekanism:steel_casing"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  },
                  "Y": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "ZXC",
                  "XTX",
                  "CXY"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanism:teleporter"
                }
              }
            },
            // #056 [A] mekanism:portable_teleporter (mekanism:portable_teleporter)
            {
              "num": "056",
              "grade": "A",
              "id": "mekanism:portable_teleporter",
              "target": "mekanism:portable_teleporter",
              "reqMods": [
                "mekanism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanism:energy_tablet",
                "mekanism:portable_teleporter",
                "mekanism:teleportation_core",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "mekanism:mek_data",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "oritech:processing_unit"
                  },
                  "E": {
                    "item": "mekanism:energy_tablet"
                  },
                  "T": {
                    "item": "mekanism:teleportation_core"
                  }
                },
                "pattern": [
                  " E ",
                  "CTC",
                  " E "
                ],
                "result": {
                  "count": 1,
                  "id": "mekanism:portable_teleporter"
                }
              }
            },
            // #057 [A] mekanism:upgrade_anchor (mekanism:upgrade/anchor)
            {
              "num": "057",
              "grade": "A",
              "id": "mekanism:upgrade/anchor",
              "target": "mekanism:upgrade_anchor",
              "reqMods": [
                "mekanism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanism:upgrade_anchor",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "#": {
                    "tag": "c:dusts/diamond"
                  },
                  "A": {
                    "tag": "mekanism:alloys/infused"
                  },
                  "G": {
                    "tag": "c:glass_blocks/cheap"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  " Z ",
                  "A#A",
                  " G "
                ],
                "result": {
                  "count": 1,
                  "id": "mekanism:upgrade_anchor"
                }
              }
            },
            // #058 [A] actuallyadditions:phantom_itemface (actuallyadditions:phantom_itemface)
            {
              "num": "058",
              "grade": "A",
              "id": "actuallyadditions:phantom_itemface",
              "target": "actuallyadditions:phantom_itemface",
              "reqMods": [
                "actuallyadditions",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:advanced_coil",
                "actuallyadditions:ender_casing",
                "actuallyadditions:phantom_itemface",
                "minecraft:phantom_membrane",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "item": "actuallyadditions:advanced_coil"
                  },
                  "C": {
                    "tag": "c:chests/wooden"
                  },
                  "E": {
                    "item": "actuallyadditions:ender_casing"
                  },
                  "M": {
                    "item": "minecraft:phantom_membrane"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "Y": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "ZCY",
                  "MEM",
                  " A "
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:phantom_itemface"
                }
              }
            },
            // #059 [A] enderio:travel_anchor (enderio:travel_anchor)
            {
              "num": "059",
              "grade": "A",
              "id": "enderio:travel_anchor",
              "target": "enderio:travel_anchor",
              "reqMods": [
                "enderio",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:conduit_binder",
                "enderio:travel_anchor",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "enderio:conduit_binder"
                  },
                  "C": {
                    "tag": "c:gems/pulsating_crystal"
                  },
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "IZI",
                  "BCB",
                  "IBI"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:travel_anchor"
                }
              }
            },
            // #060 [A] enderio:staff_of_travelling (enderio:staff_of_travelling)
            {
              "num": "060",
              "grade": "A",
              "id": "enderio:staff_of_travelling",
              "target": "enderio:staff_of_travelling",
              "reqMods": [
                "botania",
                "enderio"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_pearl",
                "enderio:staff_of_travelling"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "equipment",
                "key": {
                  "C": {
                    "tag": "c:gems/ender_crystal"
                  },
                  "I": {
                    "tag": "c:ingots/dark_steel"
                  },
                  "Z": {
                    "item": "botania:mana_pearl"
                  }
                },
                "pattern": [
                  "  C",
                  " I ",
                  "Z  "
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:staff_of_travelling"
                }
              }
            },
            // #061 [A] occultism:stable_wormhole (occultism:ritual/craft_stable_wormhole)
            {
              "num": "061",
              "grade": "A",
              "id": "occultism:ritual/craft_stable_wormhole",
              "target": "occultism:stable_wormhole",
              "reqMods": [
                "botania",
                "occultism"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "botania:mana_pearl",
                "occultism:book_of_binding_bound_foliot",
                "occultism:otherstone_frame",
                "occultism:ritual_dummy/craft_stable_wormhole",
                "occultism:stable_wormhole"
              ],
              "recipe": {
                "type": "occultism:ritual",
                "activation_item": {
                  "item": "occultism:book_of_binding_bound_foliot"
                },
                "duration": 60,
                "ingredients": [
                  {
                    "item": "occultism:otherstone_frame"
                  },
                  {
                    "tag": "c:ender_pearls"
                  },
                  {
                    "item": "botania:mana_pearl"
                  },
                  {
                    "item": "botania:mana_diamond"
                  },
                  {
                    "tag": "c:ingots/gold"
                  },
                  {
                    "tag": "c:ingots/gold"
                  }
                ],
                "pentacle_id": "occultism:craft_foliot",
                "result": {
                  "count": 1,
                  "id": "occultism:stable_wormhole"
                },
                "ritual_dummy": {
                  "count": 1,
                  "id": "occultism:ritual_dummy/craft_stable_wormhole"
                },
                "ritual_type": "occultism:craft"
              }
            },
            // #062 [A] occultism:stable_wormhole_dark (occultism:ritual/craft_stable_wormhole_dark)
            {
              "num": "062",
              "grade": "A",
              "id": "occultism:ritual/craft_stable_wormhole_dark",
              "target": "occultism:stable_wormhole_dark",
              "reqMods": [
                "botania",
                "occultism"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "botania:mana_pearl",
                "occultism:book_of_binding_bound_foliot",
                "occultism:otherrock_frame",
                "occultism:ritual_dummy/craft_stable_wormhole_dark",
                "occultism:stable_wormhole_dark"
              ],
              "recipe": {
                "type": "occultism:ritual",
                "activation_item": {
                  "item": "occultism:book_of_binding_bound_foliot"
                },
                "duration": 60,
                "ingredients": [
                  {
                    "item": "occultism:otherrock_frame"
                  },
                  {
                    "tag": "c:ender_pearls"
                  },
                  {
                    "item": "botania:mana_pearl"
                  },
                  {
                    "item": "botania:mana_diamond"
                  },
                  {
                    "tag": "c:ingots/gold"
                  },
                  {
                    "tag": "c:ingots/gold"
                  }
                ],
                "pentacle_id": "occultism:craft_foliot",
                "result": {
                  "count": 1,
                  "id": "occultism:stable_wormhole_dark"
                },
                "ritual_dummy": {
                  "count": 1,
                  "id": "occultism:ritual_dummy/craft_stable_wormhole_dark"
                },
                "ritual_type": "occultism:craft"
              }
            },
            // #063 [A] ars_nouveau:ritual_flight (ars_nouveau:ritual_flight)
            {
              "num": "063",
              "grade": "A",
              "id": "ars_nouveau:ritual_flight",
              "target": "ars_nouveau:ritual_flight",
              "reqMods": [
                "ars_nouveau",
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "ars_nouveau:purple_archwood_log",
                "ars_nouveau:ritual_flight",
                "ars_nouveau:wilden_wing",
                "botania:mana_diamond",
                "minecraft:ender_pearl"
              ],
              "recipe": {
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "ingredients": [
                  {
                    "item": "ars_nouveau:purple_archwood_log"
                  },
                  {
                    "item": "ars_nouveau:wilden_wing"
                  },
                  {
                    "item": "ars_nouveau:wilden_wing"
                  },
                  {
                    "item": "ars_nouveau:wilden_wing"
                  },
                  {
                    "tag": "c:gems/diamond"
                  },
                  {
                    "tag": "c:gems/diamond"
                  },
                  {
                    "item": "minecraft:ender_pearl"
                  },
                  {
                    "item": "botania:mana_diamond"
                  }
                ],
                "result": {
                  "count": 1,
                  "id": "ars_nouveau:ritual_flight"
                }
              }
            },
            // #064 [A] ars_nouveau:ritual_burrowing (ars_nouveau:ritual_burrowing)
            {
              "num": "064",
              "grade": "A",
              "id": "ars_nouveau:ritual_burrowing",
              "target": "ars_nouveau:ritual_burrowing",
              "reqMods": [
                "ars_nouveau",
                "create"
              ],
              "forbidMods": [],
              "reqItems": [
                "ars_nouveau:green_archwood_log",
                "ars_nouveau:ritual_burrowing",
                "create:precision_mechanism",
                "minecraft:iron_pickaxe"
              ],
              "recipe": {
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "ingredients": [
                  {
                    "item": "ars_nouveau:green_archwood_log"
                  },
                  {
                    "item": "minecraft:iron_pickaxe"
                  },
                  {
                    "tag": "c:storage_blocks/coal"
                  },
                  {
                    "item": "create:precision_mechanism"
                  }
                ],
                "result": {
                  "count": 1,
                  "id": "ars_nouveau:ritual_burrowing"
                }
              }
            },
            // #065 [A] ars_nouveau:stable_warp_scroll (ars_nouveau:stable_warp_scroll)
            {
              "num": "065",
              "grade": "A",
              "id": "ars_nouveau:stable_warp_scroll",
              "target": "ars_nouveau:stable_warp_scroll",
              "reqMods": [
                "ars_nouveau",
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "ars_nouveau:stable_warp_scroll",
                "ars_nouveau:warp_scroll",
                "botania:mana_pearl",
                "minecraft:blaze_powder"
              ],
              "recipe": {
                "type": "ars_nouveau:enchanting_apparatus",
                "keepNbtOfReagent": true,
                "pedestalItems": [
                  {
                    "item": "botania:mana_pearl"
                  },
                  {
                    "item": "minecraft:blaze_powder"
                  },
                  {
                    "item": "minecraft:blaze_powder"
                  },
                  {
                    "item": "minecraft:blaze_powder"
                  },
                  {
                    "tag": "c:ender_pearls"
                  },
                  {
                    "tag": "c:ender_pearls"
                  }
                ],
                "reagent": {
                  "item": "ars_nouveau:warp_scroll"
                },
                "result": {
                  "count": 1,
                  "id": "ars_nouveau:stable_warp_scroll"
                },
                "sourceCost": 2000
              }
            },
            // #066 [B] industrialforegoing:mycelial_netherstar (industrialforegoing:mycelial_netherstar)
            {
              "num": "066",
              "grade": "B",
              "id": "industrialforegoing:mycelial_netherstar",
              "target": "industrialforegoing:mycelial_netherstar",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:mycelial_netherstar",
                "minecraft:nether_star",
                "minecraft:redstone",
                "minecraft:wither_skeleton_skull",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:wither_skeleton_skull"
                  },
                  "C": {
                    "item": "minecraft:nether_star"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/supreme"
                  },
                  "R": {
                    "item": "minecraft:redstone"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "BBB",
                  "BCB",
                  "ZMR"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:mycelial_netherstar"
                }
              }
            },
            // #067 [B] industrialforegoing:mycelial_halitosis (industrialforegoing:mycelial_halitosis)
            {
              "num": "067",
              "grade": "B",
              "id": "industrialforegoing:mycelial_halitosis",
              "target": "industrialforegoing:mycelial_halitosis",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:mycelial_halitosis",
                "minecraft:end_rod",
                "minecraft:purpur_block",
                "minecraft:redstone",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:purpur_block"
                  },
                  "C": {
                    "item": "minecraft:end_rod"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/supreme"
                  },
                  "R": {
                    "item": "minecraft:redstone"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "BBB",
                  "BCB",
                  "ZMR"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:mycelial_halitosis"
                }
              }
            },
            // #068 [B] industrialforegoing:mycelial_meatallurgic (industrialforegoing:mycelial_meatallurgic)
            {
              "num": "068",
              "grade": "B",
              "id": "industrialforegoing:mycelial_meatallurgic",
              "target": "industrialforegoing:mycelial_meatallurgic",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:meat_bucket",
                "industrialforegoing:mycelial_meatallurgic",
                "minecraft:redstone",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "tag": "c:ingots"
                  },
                  "C": {
                    "item": "industrialforegoing:meat_bucket"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/supreme"
                  },
                  "R": {
                    "item": "minecraft:redstone"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "BBB",
                  "BCB",
                  "ZMR"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:mycelial_meatallurgic"
                }
              }
            },
            // #069 [B] mekanismgenerators:advanced_solar_generator (mekanismgenerators:generator/advanced_solar)
            {
              "num": "069",
              "grade": "B",
              "id": "mekanismgenerators:generator/advanced_solar",
              "target": "mekanismgenerators:advanced_solar_generator",
              "reqMods": [
                "mekanismgenerators",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanismgenerators:advanced_solar_generator",
                "mekanismgenerators:solar_generator",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "tag": "mekanism:alloys/infused"
                  },
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "P": {
                    "item": "mekanismgenerators:solar_generator"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "PAP",
                  "PAP",
                  "IZI"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanismgenerators:advanced_solar_generator"
                }
              }
            },
            // #070 [B] mekanismgenerators:control_rod_assembly (mekanismgenerators:fission_reactor/control_rod_assembly)
            {
              "num": "070",
              "grade": "B",
              "id": "mekanismgenerators:fission_reactor/control_rod_assembly",
              "target": "mekanismgenerators:control_rod_assembly",
              "reqMods": [
                "mekanismgenerators",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanismgenerators:control_rod_assembly",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "c:circuits/elite"
                  },
                  "I": {
                    "tag": "c:ingots/lead"
                  },
                  "S": {
                    "tag": "c:ingots/steel"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "ICI",
                  "SZS",
                  "SIS"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanismgenerators:control_rod_assembly"
                }
              }
            },
            // #071 [B] mekanismgenerators:fusion_reactor_controller (mekanismgenerators:reactor/controller)
            {
              "num": "071",
              "grade": "B",
              "id": "mekanismgenerators:reactor/controller",
              "target": "mekanismgenerators:fusion_reactor_controller",
              "reqMods": [
                "kubejs",
                "mekanism",
                "mekanismgenerators"
              ],
              "forbidMods": [],
              "reqItems": [
                "kubejs:quantum_casing",
                "mekanism:basic_chemical_tank",
                "mekanismgenerators:fusion_reactor_controller",
                "mekanismgenerators:fusion_reactor_frame"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "c:circuits/ultimate"
                  },
                  "F": {
                    "item": "mekanismgenerators:fusion_reactor_frame"
                  },
                  "G": {
                    "item": "kubejs:quantum_casing"
                  },
                  "T": {
                    "item": "mekanism:basic_chemical_tank"
                  }
                },
                "pattern": [
                  "CGC",
                  "FTF",
                  "FFF"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanismgenerators:fusion_reactor_controller"
                }
              }
            },
            // #072 [B] oritech:big_solar_panel_block (oritech:crafting/solar)
            {
              "num": "072",
              "grade": "B",
              "id": "oritech:crafting/solar",
              "target": "oritech:big_solar_panel_block",
              "reqMods": [
                "oritech",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:advanced_battery",
                "oritech:basic_generator_block",
                "oritech:big_solar_panel_block",
                "oritech:flux_gate",
                "oritech:fluxite",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "item": "oritech:basic_generator_block"
                  },
                  "c": {
                    "item": "oritech:advanced_battery"
                  },
                  "f": {
                    "item": "oritech:fluxite"
                  },
                  "s": {
                    "item": "oritech:flux_gate"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:big_solar_panel_block"
                }
              }
            },
            // #073 [B] oritech:bio_generator_block (oritech:crafting/biogen)
            {
              "num": "073",
              "grade": "B",
              "id": "oritech:crafting/biogen",
              "target": "oritech:bio_generator_block",
              "reqMods": [
                "oritech",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:basic_generator_block",
                "oritech:bio_generator_block",
                "oritech:biosteel_ingot",
                "oritech:flux_gate",
                "oritech:magnetic_coil",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "item": "oritech:basic_generator_block"
                  },
                  "c": {
                    "item": "oritech:flux_gate"
                  },
                  "f": {
                    "item": "oritech:biosteel_ingot"
                  },
                  "s": {
                    "item": "oritech:magnetic_coil"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:bio_generator_block"
                }
              }
            },
            // #074 [B] enderio:energetic_photovoltaic_module (enderio:energetic_photovoltaic_module)
            {
              "num": "074",
              "grade": "B",
              "id": "enderio:energetic_photovoltaic_module",
              "target": "enderio:energetic_photovoltaic_module",
              "reqMods": [
                "create",
                "enderio"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:electron_tube",
                "enderio:basic_capacitor",
                "enderio:energetic_photovoltaic_module",
                "enderio:photovoltaic_plate"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "enderio:basic_capacitor"
                  },
                  "D": {
                    "item": "create:electron_tube"
                  },
                  "E": {
                    "tag": "c:ingots/gold"
                  },
                  "F": {
                    "tag": "c:glass_blocks"
                  },
                  "P": {
                    "item": "enderio:photovoltaic_plate"
                  }
                },
                "pattern": [
                  "EFE",
                  "PPP",
                  "CDC"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:energetic_photovoltaic_module"
                }
              }
            },
            // #075 [B] enderio:pulsating_photovoltaic_module (enderio:pulsating_photovoltaic_module)
            {
              "num": "075",
              "grade": "B",
              "id": "enderio:pulsating_photovoltaic_module",
              "target": "enderio:pulsating_photovoltaic_module",
              "reqMods": [
                "enderio",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:double_layer_capacitor",
                "enderio:energetic_photovoltaic_module",
                "enderio:photovoltaic_plate",
                "enderio:pulsating_photovoltaic_module",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "enderio:double_layer_capacitor"
                  },
                  "D": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "F": {
                    "tag": "c:glass_blocks/enlighted_fused_quartz"
                  },
                  "I": {
                    "tag": "c:ingots/pulsating_alloy"
                  },
                  "P": {
                    "item": "enderio:photovoltaic_plate"
                  },
                  "S": {
                    "item": "enderio:energetic_photovoltaic_module"
                  }
                },
                "pattern": [
                  "IFI",
                  "PDP",
                  "CSC"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:pulsating_photovoltaic_module"
                }
              }
            },
            // #076 [B] enderio:vibrant_photovoltaic_module (enderio:vibrant_photovoltaic_module)
            {
              "num": "076",
              "grade": "B",
              "id": "enderio:vibrant_photovoltaic_module",
              "target": "enderio:vibrant_photovoltaic_module",
              "reqMods": [
                "enderio",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:octadic_capacitor",
                "enderio:photovoltaic_plate",
                "enderio:pulsating_photovoltaic_module",
                "enderio:vibrant_photovoltaic_module",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "enderio:octadic_capacitor"
                  },
                  "F": {
                    "tag": "c:glass_blocks/dark_fused_quartz"
                  },
                  "G": {
                    "item": "oritech:processing_unit"
                  },
                  "I": {
                    "tag": "c:ingots/vibrant_alloy"
                  },
                  "P": {
                    "item": "enderio:photovoltaic_plate"
                  },
                  "S": {
                    "item": "enderio:pulsating_photovoltaic_module"
                  }
                },
                "pattern": [
                  "IFI",
                  "PGP",
                  "CSC"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:vibrant_photovoltaic_module"
                }
              }
            },
            // #077 [B] actuallyadditions:heat_collector (actuallyadditions:heat_collector)
            {
              "num": "077",
              "grade": "B",
              "id": "actuallyadditions:heat_collector",
              "target": "actuallyadditions:heat_collector",
              "reqMods": [
                "actuallyadditions",
                "create"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:advanced_coil",
                "actuallyadditions:enori_crystal",
                "actuallyadditions:heat_collector",
                "actuallyadditions:iron_casing",
                "create:precision_mechanism",
                "minecraft:iron_bars"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "item": "actuallyadditions:advanced_coil"
                  },
                  "C": {
                    "item": "actuallyadditions:iron_casing"
                  },
                  "E": {
                    "item": "actuallyadditions:enori_crystal"
                  },
                  "I": {
                    "item": "minecraft:iron_bars"
                  },
                  "R": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "IRI",
                  "AEA",
                  "ICI"
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:heat_collector"
                }
              }
            },
            // #078 [B] immersiveengineering:thermoelectric_generator (immersiveengineering:crafting/thermoelectric_generator)
            {
              "num": "078",
              "grade": "B",
              "id": "immersiveengineering:crafting/thermoelectric_generator",
              "target": "immersiveengineering:thermoelectric_generator",
              "reqMods": [
                "create",
                "immersiveengineering"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "immersiveengineering:coil_lv",
                "immersiveengineering:thermoelectric_generator"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "e": {
                    "tag": "c:plates/constantan"
                  },
                  "i": {
                    "tag": "c:ingots/steel"
                  },
                  "l": {
                    "item": "immersiveengineering:coil_lv"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "iZi",
                  "ele",
                  "eee"
                ],
                "result": {
                  "count": 1,
                  "id": "immersiveengineering:thermoelectric_generator"
                }
              }
            },
            // #079 [B] pneumaticcraft:solar_compressor (pneumaticcraft:solar_compressor)
            {
              "num": "079",
              "grade": "B",
              "id": "pneumaticcraft:solar_compressor",
              "target": "pneumaticcraft:solar_compressor",
              "reqMods": [
                "create",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "pneumaticcraft:advanced_pressure_tube",
                "pneumaticcraft:compressed_iron_block",
                "pneumaticcraft:printed_circuit_board",
                "pneumaticcraft:solar_cell",
                "pneumaticcraft:solar_compressor"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "pneumaticcraft:compressed_iron_block"
                  },
                  "G": {
                    "item": "create:precision_mechanism"
                  },
                  "P": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "T": {
                    "item": "pneumaticcraft:advanced_pressure_tube"
                  },
                  "W": {
                    "item": "pneumaticcraft:solar_cell"
                  }
                },
                "pattern": [
                  "WWW",
                  "PGP",
                  "TBT"
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:solar_compressor"
                }
              }
            },
            // #080 [B] ad_astra:solar_panel (ad_astra:solar_panel)
            {
              "num": "080",
              "grade": "B",
              "id": "ad_astra:solar_panel",
              "target": "ad_astra:solar_panel",
              "reqMods": [
                "ad_astra",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "ad_astra:photovoltaic_etrium_cell",
                "ad_astra:solar_panel",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "#": {
                    "tag": "ad_astra:desh_plates"
                  },
                  "P": {
                    "item": "ad_astra:photovoltaic_etrium_cell"
                  },
                  "S": {
                    "tag": "ad_astra:steel_plates"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "PPP",
                  "Z#S",
                  "###"
                ],
                "result": {
                  "count": 1,
                  "id": "ad_astra:solar_panel"
                }
              }
            },
            // #081 [B] tfmg:turbine_engine (tfmg:crafting/materials/turbine_engine)
            {
              "num": "081",
              "grade": "B",
              "id": "tfmg:crafting/materials/turbine_engine",
              "target": "tfmg:turbine_engine",
              "reqMods": [
                "pneumaticcraft",
                "tfmg"
              ],
              "forbidMods": [],
              "reqItems": [
                "pneumaticcraft:printed_circuit_board",
                "tfmg:aluminum_pipe",
                "tfmg:heavy_machinery_casing",
                "tfmg:turbine_engine"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "H": {
                    "item": "tfmg:heavy_machinery_casing"
                  },
                  "O": {
                    "tag": "c:plates/steel"
                  },
                  "P": {
                    "item": "tfmg:aluminum_pipe"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "OZO",
                  "PHP",
                  "OOO"
                ],
                "result": {
                  "count": 2,
                  "id": "tfmg:turbine_engine"
                }
              }
            },
            // #082 [B] industrialforegoing:material_stonework_factory (industrialforegoing:material_stonework_factory)
            {
              "num": "082",
              "grade": "B",
              "id": "industrialforegoing:material_stonework_factory",
              "target": "industrialforegoing:material_stonework_factory",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:material_stonework_factory",
                "industrialforegoing:pink_slime",
                "minecraft:crafting_table",
                "minecraft:diamond_pickaxe",
                "minecraft:furnace",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "a": {
                    "tag": "c:gears/gold"
                  },
                  "b": {
                    "item": "industrialforegoing:pink_slime"
                  },
                  "c": {
                    "item": "minecraft:crafting_table"
                  },
                  "f": {
                    "item": "minecraft:furnace"
                  },
                  "g": {
                    "item": "minecraft:diamond_pickaxe"
                  },
                  "m": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "p": {
                    "tag": "c:plastics"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "pcp",
                  "gmf",
                  "Zba"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:material_stonework_factory"
                }
              }
            },
            // #083 [B] industrialforegoing:plant_gatherer (industrialforegoing:plant_gatherer)
            {
              "num": "083",
              "grade": "B",
              "id": "industrialforegoing:plant_gatherer",
              "target": "industrialforegoing:plant_gatherer",
              "reqMods": [
                "create",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "industrialforegoing:plant_gatherer",
                "minecraft:iron_axe",
                "minecraft:iron_hoe"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "item": "minecraft:iron_axe"
                  },
                  "G": {
                    "tag": "c:gears/gold"
                  },
                  "H": {
                    "item": "minecraft:iron_hoe"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/pity"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "R": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "PHP",
                  "AMA",
                  "GRG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:plant_gatherer"
                }
              }
            },
            // #084 [B] industrialforegoing:plant_sower (industrialforegoing:plant_sower)
            {
              "num": "084",
              "grade": "B",
              "id": "industrialforegoing:plant_sower",
              "target": "industrialforegoing:plant_sower",
              "reqMods": [
                "create",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "industrialforegoing:plant_sower",
                "minecraft:flower_pot",
                "minecraft:piston"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:flower_pot"
                  },
                  "G": {
                    "tag": "c:gears/iron"
                  },
                  "L": {
                    "item": "minecraft:piston"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/pity"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "R": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "PBP",
                  "LML",
                  "GRG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:plant_sower"
                }
              }
            },
            // #085 [B] industrialforegoing:plant_fertilizer (industrialforegoing:plant_fertilizer)
            {
              "num": "085",
              "grade": "B",
              "id": "industrialforegoing:plant_fertilizer",
              "target": "industrialforegoing:plant_fertilizer",
              "reqMods": [
                "create",
                "industrialforegoing"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "industrialforegoing:plant_fertilizer",
                "minecraft:glass_bottle",
                "minecraft:leather"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "B": {
                    "item": "minecraft:glass_bottle"
                  },
                  "G": {
                    "tag": "c:gears/iron"
                  },
                  "L": {
                    "item": "minecraft:leather"
                  },
                  "M": {
                    "tag": "industrialforegoing:machine_frame/simple"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "R": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "PBP",
                  "LML",
                  "GRG"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:plant_fertilizer"
                }
              }
            },
            // #086 [B] industrialforegoing:marine_fisher (industrialforegoing:marine_fisher)
            {
              "num": "086",
              "grade": "B",
              "id": "industrialforegoing:marine_fisher",
              "target": "industrialforegoing:marine_fisher",
              "reqMods": [
                "industrialforegoing",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:marine_fisher",
                "minecraft:bucket",
                "minecraft:fishing_rod",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "item": "minecraft:bucket"
                  },
                  "f": {
                    "item": "minecraft:fishing_rod"
                  },
                  "g": {
                    "tag": "c:gears/iron"
                  },
                  "m": {
                    "tag": "industrialforegoing:machine_frame/simple"
                  },
                  "p": {
                    "tag": "c:plastics"
                  },
                  "r": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "pfp",
                  "bmb",
                  "grg"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:marine_fisher"
                }
              }
            },
            // #087 [B] actuallyadditions:farmer (actuallyadditions:farmer)
            {
              "num": "087",
              "grade": "B",
              "id": "actuallyadditions:farmer",
              "target": "actuallyadditions:farmer",
              "reqMods": [
                "actuallyadditions",
                "create"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:enori_crystal_block",
                "actuallyadditions:farmer",
                "actuallyadditions:iron_casing",
                "create:precision_mechanism"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "actuallyadditions:iron_casing"
                  },
                  "I": {
                    "item": "actuallyadditions:enori_crystal_block"
                  },
                  "S": {
                    "tag": "c:seeds"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "IZI",
                  "SCS",
                  "ISI"
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:farmer"
                }
              }
            },
            // #088 [B] oritech:fertilizer_block (oritech:crafting/fertilizer)
            {
              "num": "088",
              "grade": "B",
              "id": "oritech:crafting/fertilizer",
              "target": "oritech:fertilizer_block",
              "reqMods": [
                "create",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "oritech:fertilizer_block",
                "oritech:motor",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:processing_unit"
                  },
                  "f": {
                    "tag": "c:ingots/copper"
                  },
                  "m": {
                    "tag": "c:silicon"
                  },
                  "s": {
                    "item": "oritech:motor"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "fZf",
                  "mcm",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:fertilizer_block"
                }
              }
            },
            // #089 [B] occultism:miner_djinni_ores (occultism:ritual/craft_miner_djinni_ores)
            {
              "num": "089",
              "grade": "B",
              "id": "occultism:ritual/craft_miner_djinni_ores",
              "target": "occultism:miner_djinni_ores",
              "reqMods": [
                "ae2",
                "occultism"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:engineering_processor",
                "occultism:book_of_binding_bound_djinni",
                "occultism:iesnium_pickaxe",
                "occultism:miner_djinni_ores",
                "occultism:miner_foliot_unspecialized",
                "occultism:ritual_dummy/craft_miner_djinni_ores",
                "occultism:spirit_attuned_crystal"
              ],
              "recipe": {
                "type": "occultism:ritual",
                "activation_item": {
                  "item": "occultism:book_of_binding_bound_djinni"
                },
                "duration": 150,
                "ingredients": [
                  {
                    "item": "occultism:miner_foliot_unspecialized"
                  },
                  {
                    "item": "occultism:iesnium_pickaxe"
                  },
                  {
                    "tag": "c:ingots/gold"
                  },
                  {
                    "item": "ae2:engineering_processor"
                  },
                  {
                    "item": "occultism:spirit_attuned_crystal"
                  }
                ],
                "pentacle_id": "occultism:craft_djinni",
                "result": {
                  "count": 1,
                  "id": "occultism:miner_djinni_ores"
                },
                "ritual_dummy": {
                  "count": 1,
                  "id": "occultism:ritual_dummy/craft_miner_djinni_ores"
                },
                "ritual_type": "occultism:craft_miner_spirit"
              }
            },
            // #090 [B] occultism:miner_afrit_deeps (occultism:ritual/craft_miner_afrit_deeps)
            {
              "num": "090",
              "grade": "B",
              "id": "occultism:ritual/craft_miner_afrit_deeps",
              "target": "occultism:miner_afrit_deeps",
              "reqMods": [
                "occultism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:echo_shard",
                "occultism:afrit_essence",
                "occultism:book_of_binding_bound_afrit",
                "occultism:iesnium_pickaxe",
                "occultism:miner_afrit_deeps",
                "occultism:miner_djinni_ores",
                "occultism:ritual_dummy/craft_miner_afrit_deeps",
                "occultism:spirit_attuned_crystal",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "occultism:ritual",
                "activation_item": {
                  "item": "occultism:book_of_binding_bound_afrit"
                },
                "duration": 300,
                "ingredients": [
                  {
                    "item": "occultism:miner_djinni_ores"
                  },
                  {
                    "item": "occultism:iesnium_pickaxe"
                  },
                  {
                    "item": "occultism:spirit_attuned_crystal"
                  },
                  {
                    "item": "occultism:afrit_essence"
                  },
                  {
                    "item": "minecraft:echo_shard"
                  },
                  {
                    "item": "oritech:processing_unit"
                  }
                ],
                "pentacle_id": "occultism:craft_afrit",
                "result": {
                  "count": 1,
                  "id": "occultism:miner_afrit_deeps"
                },
                "ritual_dummy": {
                  "count": 1,
                  "id": "occultism:ritual_dummy/craft_miner_afrit_deeps"
                },
                "ritual_type": "occultism:craft_miner_spirit"
              }
            },
            // #091 [B] mysticalagriculture:harvester (mysticalagriculture:harvester)
            {
              "num": "091",
              "grade": "B",
              "id": "mysticalagriculture:harvester",
              "target": "mysticalagriculture:harvester",
              "reqMods": [
                "create",
                "mysticalagriculture"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "mysticalagriculture:harvester",
                "mysticalagriculture:machine_frame",
                "mysticalagriculture:soulium_ingot"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "ZSI",
                  "HBH",
                  "ISI"
                ],
                "key": {
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "S": {
                    "item": "mysticalagriculture:soulium_ingot"
                  },
                  "H": {
                    "tag": "mysticalagriculture:diamond_scythes"
                  },
                  "B": {
                    "item": "mysticalagriculture:machine_frame"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:harvester"
                }
              }
            },
            // #092 [B] mysticalagriculture:master_infusion_crystal (mysticalagriculture:master_infusion_crystal)
            {
              "num": "092",
              "grade": "B",
              "id": "mysticalagriculture:master_infusion_crystal",
              "target": "mysticalagriculture:master_infusion_crystal",
              "reqMods": [
                "botania",
                "mysticalagriculture"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "mysticalagriculture:master_infusion_crystal",
                "mysticalagriculture:prosperity_shard",
                "mysticalagriculture:supremium_essence",
                "mysticalagriculture:supremium_gemstone"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "%Z%",
                  "#X#",
                  "%Y%"
                ],
                "key": {
                  "#": {
                    "item": "mysticalagriculture:prosperity_shard"
                  },
                  "%": {
                    "item": "mysticalagriculture:supremium_essence"
                  },
                  "X": {
                    "item": "mysticalagriculture:supremium_gemstone"
                  },
                  "Z": {
                    "item": "botania:mana_diamond"
                  },
                  "Y": {
                    "item": "botania:mana_diamond"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:master_infusion_crystal"
                }
              }
            },
            // #093 [B] industrialforegoing:wither_builder (industrialforegoing:wither_builder)
            {
              "num": "093",
              "grade": "B",
              "id": "industrialforegoing:wither_builder",
              "target": "industrialforegoing:wither_builder",
              "reqMods": [
                "industrialforegoing",
                "kubejs"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:wither_builder",
                "kubejs:quantum_circuit",
                "minecraft:nether_star",
                "minecraft:soul_sand",
                "minecraft:wither_skeleton_skull"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "industrialforegoing:machine_frame/supreme"
                  },
                  "N": {
                    "item": "minecraft:nether_star"
                  },
                  "P": {
                    "tag": "c:plastics"
                  },
                  "S": {
                    "item": "minecraft:soul_sand"
                  },
                  "W": {
                    "item": "minecraft:wither_skeleton_skull"
                  },
                  "Z": {
                    "item": "kubejs:quantum_circuit"
                  }
                },
                "pattern": [
                  "PNP",
                  "WCW",
                  "SZS"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:wither_builder"
                }
              }
            },
            // #094 [B] mysticalagriculture:soulium_spawner (mysticalagriculture:soulium_spawner)
            {
              "num": "094",
              "grade": "B",
              "id": "mysticalagriculture:soulium_spawner",
              "target": "mysticalagriculture:soulium_spawner",
              "reqMods": [
                "mysticalagriculture",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:wither_skeleton_skull",
                "mysticalagriculture:machine_frame",
                "mysticalagriculture:soulium_ingot",
                "mysticalagriculture:soulium_spawner",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "ZSI",
                  "WBW",
                  "ISI"
                ],
                "key": {
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "S": {
                    "item": "mysticalagriculture:soulium_ingot"
                  },
                  "W": {
                    "item": "minecraft:wither_skeleton_skull"
                  },
                  "B": {
                    "item": "mysticalagriculture:machine_frame"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "result": {
                  "id": "mysticalagriculture:soulium_spawner"
                }
              }
            },
            // #095 [B] oritech:enchanter_block (oritech:crafting/enchanter)
            {
              "num": "095",
              "grade": "B",
              "id": "oritech:crafting/enchanter",
              "target": "oritech:enchanter_block",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:book",
                "oritech:duratium_ingot",
                "oritech:enchanter_block",
                "oritech:enchantment_catalyst_block",
                "oritech:energite_ingot",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "item": "oritech:duratium_ingot"
                  },
                  "c": {
                    "item": "oritech:enchantment_catalyst_block"
                  },
                  "f": {
                    "item": "minecraft:book"
                  },
                  "s": {
                    "item": "oritech:energite_ingot"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "fZf",
                  "fcf",
                  "sbs"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:enchanter_block"
                }
              }
            },
            // #096 [B] apotheosis:simple_reforging_table (apotheosis:simple_reforging_table)
            {
              "num": "096",
              "grade": "B",
              "id": "apotheosis:simple_reforging_table",
              "target": "apotheosis:simple_reforging_table",
              "reqMods": [
                "apotheosis",
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "apotheosis:gem_dust",
                "apotheosis:simple_reforging_table",
                "botania:mana_diamond",
                "minecraft:enchanting_table",
                "minecraft:smooth_stone"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "group": "apotheosis",
                "key": {
                  "E": {
                    "item": "minecraft:enchanting_table"
                  },
                  "G": {
                    "item": "apotheosis:gem_dust"
                  },
                  "I": {
                    "item": "botania:mana_diamond"
                  },
                  "S": {
                    "item": "minecraft:smooth_stone"
                  }
                },
                "pattern": [
                  " I ",
                  "GEG",
                  "SSS"
                ],
                "result": {
                  "count": 1,
                  "id": "apotheosis:simple_reforging_table"
                }
              }
            },
            // #097 [B] apotheosis:gem_cutting_table (apotheosis:gem_cutting_table)
            {
              "num": "097",
              "grade": "B",
              "id": "apotheosis:gem_cutting_table",
              "target": "apotheosis:gem_cutting_table",
              "reqMods": [
                "apotheosis",
                "create"
              ],
              "forbidMods": [],
              "reqItems": [
                "apotheosis:gem_cutting_table",
                "apotheosis:gem_dust",
                "create:precision_mechanism",
                "minecraft:shears",
                "minecraft:smooth_stone"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "group": "apotheosis",
                "key": {
                  "G": {
                    "item": "apotheosis:gem_dust"
                  },
                  "H": {
                    "item": "minecraft:shears"
                  },
                  "P": {
                    "tag": "minecraft:planks"
                  },
                  "S": {
                    "item": "minecraft:smooth_stone"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "SHS",
                  "PGP",
                  "PZP"
                ],
                "result": {
                  "count": 1,
                  "id": "apotheosis:gem_cutting_table"
                }
              }
            },
            // #098 [B] create_enchantment_industry:gem_cutter (create_enchantment_industry:crafting/gem_cutter)
            {
              "num": "098",
              "grade": "B",
              "id": "create_enchantment_industry:crafting/gem_cutter",
              "target": "create_enchantment_industry:gem_cutter",
              "reqMods": [
                "apotheosis",
                "create",
                "create_enchantment_industry"
              ],
              "forbidMods": [],
              "reqItems": [
                "apotheosis:gem_dust",
                "create:brass_ingot",
                "create:precision_mechanism",
                "create_enchantment_industry:gem_cutter",
                "minecraft:amethyst_shard"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "S": {
                    "item": "apotheosis:gem_dust"
                  },
                  "o": {
                    "item": "create:brass_ingot"
                  },
                  "x": {
                    "item": "minecraft:amethyst_shard"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "xZx",
                  "oSo",
                  "xxx"
                ],
                "result": {
                  "count": 1,
                  "id": "create_enchantment_industry:gem_cutter"
                }
              }
            },
            // #099 [B] industrialforegoing:infinity_charger (industrialforegoing:infinity_charger)
            {
              "num": "099",
              "grade": "B",
              "id": "industrialforegoing:infinity_charger",
              "target": "industrialforegoing:infinity_charger",
              "reqMods": [
                "industrialforegoing",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "industrialforegoing:infinity_charger",
                "minecraft:redstone_block",
                "minecraft:repeater",
                "oritech:machine_core_5"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "c": {
                    "tag": "c:gears/diamond"
                  },
                  "m": {
                    "tag": "industrialforegoing:machine_frame/advanced"
                  },
                  "o": {
                    "item": "minecraft:redstone_block"
                  },
                  "p": {
                    "tag": "c:plastics"
                  },
                  "r": {
                    "item": "minecraft:repeater"
                  },
                  "Z": {
                    "item": "oritech:machine_core_5"
                  }
                },
                "pattern": [
                  "pZp",
                  "rcr",
                  "omo"
                ],
                "result": {
                  "count": 1,
                  "id": "industrialforegoing:infinity_charger"
                }
              }
            },
            // #100 [B] oritech:machine_ultimate_addon (oritech:crafting/addon/ultimate)
            {
              "num": "100",
              "grade": "B",
              "id": "oritech:crafting/addon/ultimate",
              "target": "oritech:machine_ultimate_addon",
              "reqMods": [
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "oritech:heisenberg_compensator",
                "oritech:machine_core_6",
                "oritech:machine_efficiency_addon",
                "oritech:machine_speed_addon",
                "oritech:machine_ultimate_addon",
                "oritech:overcharged_crystal"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "b": {
                    "tag": "oritech:plating"
                  },
                  "c": {
                    "item": "oritech:machine_speed_addon"
                  },
                  "f": {
                    "item": "oritech:overcharged_crystal"
                  },
                  "m": {
                    "item": "oritech:heisenberg_compensator"
                  },
                  "s": {
                    "item": "oritech:machine_efficiency_addon"
                  },
                  "Z": {
                    "item": "oritech:machine_core_6"
                  }
                },
                "pattern": [
                  "fsf",
                  "mcm",
                  "bZb"
                ],
                "result": {
                  "count": 1,
                  "id": "oritech:machine_ultimate_addon"
                }
              }
            },
            // #101 [B] ae2:quantum_ring (ae2:network/blocks/quantum_ring)
            {
              "num": "101",
              "grade": "B",
              "id": "ae2:network/blocks/quantum_ring",
              "target": "ae2:quantum_ring",
              "reqMods": [
                "ae2",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:energy_cell",
                "ae2:engineering_processor",
                "ae2:logic_processor",
                "ae2:quantum_ring",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "a": {
                    "tag": "c:ingots/iron"
                  },
                  "b": {
                    "item": "ae2:logic_processor"
                  },
                  "c": {
                    "item": "ae2:engineering_processor"
                  },
                  "d": {
                    "item": "ae2:energy_cell"
                  },
                  "e": {
                    "tag": "ae2:smart_dense_cable"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "Zba",
                  "cde",
                  "aba"
                ],
                "result": {
                  "count": 1,
                  "id": "ae2:quantum_ring"
                }
              }
            },
            // #102 [B] ae2:wireless_receiver (ae2:network/wireless_part)
            {
              "num": "102",
              "grade": "B",
              "id": "ae2:network/wireless_part",
              "target": "ae2:wireless_receiver",
              "reqMods": [
                "ae2",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "ae2:fluix_pearl",
                "ae2:quartz_fiber",
                "ae2:wireless_receiver",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "a": {
                    "item": "ae2:fluix_pearl"
                  },
                  "b": {
                    "tag": "c:ingots/iron"
                  },
                  "c": {
                    "item": "ae2:quartz_fiber"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  " a ",
                  "bcb",
                  " Z "
                ],
                "result": {
                  "count": 1,
                  "id": "ae2:wireless_receiver"
                }
              }
            },
            // #103 [B] mekanism:quantum_entangloporter (mekanism:quantum_entangloporter)
            {
              "num": "103",
              "grade": "B",
              "id": "mekanism:quantum_entangloporter",
              "target": "mekanism:quantum_entangloporter",
              "reqMods": [
                "mekanism",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "mekanism:quantum_entangloporter",
                "mekanism:teleportation_core",
                "oritech:superconductor"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "tag": "mekanism:alloys/atomic"
                  },
                  "C": {
                    "tag": "c:circuits/ultimate"
                  },
                  "I": {
                    "tag": "c:ingots/refined_obsidian"
                  },
                  "T": {
                    "item": "mekanism:teleportation_core"
                  },
                  "Z": {
                    "item": "oritech:superconductor"
                  }
                },
                "pattern": [
                  "ZCI",
                  "ATA",
                  "ICI"
                ],
                "result": {
                  "count": 1,
                  "id": "mekanism:quantum_entangloporter"
                }
              }
            },
            // #104 [B] pneumaticcraft:chunkloader_upgrade (pneumaticcraft:chunkloader_upgrade)
            {
              "num": "104",
              "grade": "B",
              "id": "pneumaticcraft:chunkloader_upgrade",
              "target": "pneumaticcraft:chunkloader_upgrade",
              "reqMods": [
                "oritech",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:ender_eye",
                "oritech:processing_unit",
                "pneumaticcraft:chunkloader_upgrade",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  },
                  "E": {
                    "item": "minecraft:ender_eye"
                  },
                  "L": {
                    "tag": "pneumaticcraft:upgrade_components"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "LCL",
                  "EZE",
                  "LCL"
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:chunkloader_upgrade"
                }
              }
            },
            // #105 [B] actuallyadditions:phantom_booster (actuallyadditions:phantom_booster)
            {
              "num": "105",
              "grade": "B",
              "id": "actuallyadditions:phantom_booster",
              "target": "actuallyadditions:phantom_booster",
              "reqMods": [
                "actuallyadditions",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:diamatine_crystal",
                "actuallyadditions:ender_casing",
                "actuallyadditions:phantom_booster",
                "actuallyadditions:restonia_crystal",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "item": "actuallyadditions:ender_casing"
                  },
                  "D": {
                    "item": "actuallyadditions:diamatine_crystal"
                  },
                  "R": {
                    "item": "actuallyadditions:restonia_crystal"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "ZDR",
                  "DCD",
                  "RDR"
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:phantom_booster"
                }
              }
            },
            // #106 [B] actuallyadditions:laser_relay_extreme (actuallyadditions:laser_relay_extreme)
            {
              "num": "106",
              "grade": "B",
              "id": "actuallyadditions:laser_relay_extreme",
              "target": "actuallyadditions:laser_relay_extreme",
              "reqMods": [
                "actuallyadditions",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "actuallyadditions:empowered_diamatine_crystal",
                "actuallyadditions:laser_relay_advanced",
                "actuallyadditions:laser_relay_extreme",
                "actuallyadditions:restonia_crystal",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "I": {
                    "item": "actuallyadditions:empowered_diamatine_crystal"
                  },
                  "R": {
                    "item": "actuallyadditions:laser_relay_advanced"
                  },
                  "X": {
                    "item": "actuallyadditions:restonia_crystal"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  " I ",
                  "ZRX",
                  " I "
                ],
                "result": {
                  "count": 1,
                  "id": "actuallyadditions:laser_relay_extreme"
                }
              }
            },
            // #107 [B] enderio:wireless_charger (enderio:wireless_charger)
            {
              "num": "107",
              "grade": "B",
              "id": "enderio:wireless_charger",
              "target": "enderio:wireless_charger",
              "reqMods": [
                "enderio",
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:ender_resonator",
                "enderio:void_chassis",
                "enderio:wireless_charger",
                "pneumaticcraft:printed_circuit_board"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "c:ingots/conductive_alloy"
                  },
                  "E": {
                    "item": "enderio:ender_resonator"
                  },
                  "V": {
                    "item": "enderio:void_chassis"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "CZC",
                  "CVC",
                  "CEC"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:wireless_charger"
                }
              }
            },
            // #108 [B] enderio:wireless_charger_antenna_advanced (enderio:wireless_charger_antenna_advanced)
            {
              "num": "108",
              "grade": "B",
              "id": "enderio:wireless_charger_antenna_advanced",
              "target": "enderio:wireless_charger_antenna_advanced",
              "reqMods": [
                "enderio",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "enderio:sentient_ender",
                "enderio:wireless_charger_antenna_advanced",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "C": {
                    "tag": "c:ingots/conductive_alloy"
                  },
                  "E": {
                    "item": "enderio:sentient_ender"
                  },
                  "S": {
                    "tag": "c:ingots/vibrant_alloy"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  " S ",
                  " S ",
                  "ZEC"
                ],
                "result": {
                  "count": 1,
                  "id": "enderio:wireless_charger_antenna_advanced"
                }
              }
            },
            // #109 [B] neovitae:teleposer (neovitae:teleposer)
            {
              "num": "109",
              "grade": "B",
              "id": "neovitae:teleposer",
              "target": "neovitae:teleposer",
              "reqMods": [
                "botania",
                "neovitae"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_pearl",
                "neovitae:blood_pearl",
                "neovitae:teleposer",
                "neovitae:teleposer_focus"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "e": {
                    "item": "neovitae:blood_pearl"
                  },
                  "g": {
                    "tag": "c:ingots/gold"
                  },
                  "t": {
                    "item": "neovitae:teleposer_focus"
                  },
                  "Z": {
                    "item": "botania:mana_pearl"
                  },
                  "Y": {
                    "item": "botania:mana_pearl"
                  }
                },
                "pattern": [
                  "gZg",
                  "ete",
                  "gYg"
                ],
                "result": {
                  "count": 1,
                  "id": "neovitae:teleposer"
                }
              }
            },
            // #110 [B] ad_astra:cryo_freezer (ad_astra:cryo_freezer)
            {
              "num": "110",
              "grade": "B",
              "id": "ad_astra:cryo_freezer",
              "target": "ad_astra:cryo_freezer",
              "reqMods": [
                "ad_astra",
                "oritech"
              ],
              "forbidMods": [],
              "reqItems": [
                "ad_astra:cryo_freezer",
                "ad_astra:large_gas_tank",
                "minecraft:blue_ice",
                "oritech:processing_unit"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "#": {
                    "tag": "ad_astra:ostrum_plates"
                  },
                  "G": {
                    "item": "ad_astra:large_gas_tank"
                  },
                  "I": {
                    "item": "minecraft:blue_ice"
                  },
                  "Z": {
                    "item": "oritech:processing_unit"
                  }
                },
                "pattern": [
                  "#Z#",
                  "IGI",
                  "###"
                ],
                "result": {
                  "count": 1,
                  "id": "ad_astra:cryo_freezer"
                }
              }
            },
            // #111 [B] torchmaster:megatorch (torchmaster:megatorch)
            {
              "num": "111",
              "grade": "B",
              "id": "torchmaster:megatorch",
              "target": "torchmaster:megatorch",
              "reqMods": [
                "create",
                "torchmaster"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "minecraft:torch",
                "torchmaster:megatorch"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "TTT",
                  "DZD",
                  "GLG"
                ],
                "key": {
                  "T": {
                    "item": "minecraft:torch"
                  },
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "G": {
                    "tag": "c:storage_blocks/gold"
                  },
                  "L": {
                    "tag": "minecraft:logs"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "result": {
                  "id": "torchmaster:megatorch"
                }
              }
            },
            // #112 [B] sophisticatedstorage:advanced_magnet_upgrade (sophisticatedstorage:advanced_magnet_upgrade)
            {
              "num": "112",
              "grade": "B",
              "id": "sophisticatedstorage:advanced_magnet_upgrade",
              "target": "sophisticatedstorage:advanced_magnet_upgrade",
              "reqMods": [
                "create",
                "sophisticatedstorage"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "sophisticatedstorage:advanced_magnet_upgrade",
                "sophisticatedstorage:advanced_pickup_upgrade"
              ],
              "recipe": {
                "type": "sophisticatedcore:upgrade_next_tier",
                "category": "misc",
                "key": {
                  "E": {
                    "tag": "c:ender_pearls"
                  },
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "L": {
                    "tag": "c:gems/lapis"
                  },
                  "P": {
                    "item": "sophisticatedstorage:advanced_pickup_upgrade"
                  },
                  "R": {
                    "tag": "c:dusts/redstone"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "EZE",
                  "IPI",
                  "R L"
                ],
                "result": {
                  "count": 1,
                  "id": "sophisticatedstorage:advanced_magnet_upgrade"
                }
              }
            },
            // #113 [B] sophisticatedstorage:advanced_magnet_upgrade (sophisticatedstorage:advanced_magnet_upgrade_from_basic)
            {
              "num": "113",
              "grade": "B",
              "id": "sophisticatedstorage:advanced_magnet_upgrade_from_basic",
              "target": "sophisticatedstorage:advanced_magnet_upgrade",
              "reqMods": [
                "create",
                "sophisticatedstorage"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "sophisticatedstorage:advanced_magnet_upgrade",
                "sophisticatedstorage:magnet_upgrade"
              ],
              "recipe": {
                "type": "sophisticatedcore:upgrade_next_tier",
                "category": "misc",
                "key": {
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "G": {
                    "tag": "c:ingots/gold"
                  },
                  "M": {
                    "item": "sophisticatedstorage:magnet_upgrade"
                  },
                  "R": {
                    "tag": "c:dusts/redstone"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  " D ",
                  "GMG",
                  "RZR"
                ],
                "result": {
                  "count": 1,
                  "id": "sophisticatedstorage:advanced_magnet_upgrade"
                }
              }
            },
            // #114 [B] sophisticatedbackpacks:advanced_magnet_upgrade (sophisticatedbackpacks:advanced_magnet_upgrade)
            {
              "num": "114",
              "grade": "B",
              "id": "sophisticatedbackpacks:advanced_magnet_upgrade",
              "target": "sophisticatedbackpacks:advanced_magnet_upgrade",
              "reqMods": [
                "create",
                "sophisticatedbackpacks"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "sophisticatedbackpacks:advanced_magnet_upgrade",
                "sophisticatedbackpacks:advanced_pickup_upgrade"
              ],
              "recipe": {
                "type": "sophisticatedcore:upgrade_next_tier",
                "category": "misc",
                "key": {
                  "E": {
                    "tag": "c:ender_pearls"
                  },
                  "I": {
                    "tag": "c:ingots/iron"
                  },
                  "L": {
                    "tag": "c:gems/lapis"
                  },
                  "P": {
                    "item": "sophisticatedbackpacks:advanced_pickup_upgrade"
                  },
                  "R": {
                    "tag": "c:dusts/redstone"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  "EZE",
                  "IPI",
                  "R L"
                ],
                "result": {
                  "count": 1,
                  "id": "sophisticatedbackpacks:advanced_magnet_upgrade"
                }
              }
            },
            // #115 [B] sophisticatedbackpacks:advanced_magnet_upgrade (sophisticatedbackpacks:advanced_magnet_upgrade_from_basic)
            {
              "num": "115",
              "grade": "B",
              "id": "sophisticatedbackpacks:advanced_magnet_upgrade_from_basic",
              "target": "sophisticatedbackpacks:advanced_magnet_upgrade",
              "reqMods": [
                "create",
                "sophisticatedbackpacks"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "sophisticatedbackpacks:advanced_magnet_upgrade",
                "sophisticatedbackpacks:magnet_upgrade"
              ],
              "recipe": {
                "type": "sophisticatedcore:upgrade_next_tier",
                "category": "misc",
                "key": {
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "G": {
                    "tag": "c:ingots/gold"
                  },
                  "M": {
                    "item": "sophisticatedbackpacks:magnet_upgrade"
                  },
                  "R": {
                    "tag": "c:dusts/redstone"
                  },
                  "Z": {
                    "item": "create:precision_mechanism"
                  }
                },
                "pattern": [
                  " D ",
                  "GMG",
                  "RZR"
                ],
                "result": {
                  "count": 1,
                  "id": "sophisticatedbackpacks:advanced_magnet_upgrade"
                }
              }
            },
            // #116 [B] ars_nouveau:ritual_warping (ars_nouveau:ritual_warping)
            {
              "num": "116",
              "grade": "B",
              "id": "ars_nouveau:ritual_warping",
              "target": "ars_nouveau:ritual_warping",
              "reqMods": [
                "ars_nouveau",
                "botania"
              ],
              "forbidMods": [],
              "reqItems": [
                "ars_nouveau:purple_archwood_log",
                "ars_nouveau:ritual_warping",
                "ars_nouveau:warp_scroll",
                "botania:mana_pearl"
              ],
              "recipe": {
                "type": "minecraft:crafting_shapeless",
                "category": "misc",
                "ingredients": [
                  {
                    "item": "ars_nouveau:purple_archwood_log"
                  },
                  {
                    "item": "ars_nouveau:warp_scroll"
                  },
                  {
                    "item": "botania:mana_pearl"
                  }
                ],
                "result": {
                  "count": 1,
                  "id": "ars_nouveau:ritual_warping"
                }
              }
            },
            // #117 [B] malum:accelerating_inlay (malum:spirit_infusion/accelerating_inlay)
            {
              "num": "117",
              "grade": "B",
              "id": "malum:spirit_infusion/accelerating_inlay",
              "target": "malum:accelerating_inlay",
              "reqMods": [
                "malum"
              ],
              "forbidMods": [],
              "reqItems": [
                "malum:accelerating_inlay",
                "malum:alchemical_calx",
                "malum:astral_weave",
                "malum:refined_soulstone"
              ],
              "recipe": {
                "type": "malum:spirit_infusion",
                "extraInputs": [
                  {
                    "count": 4,
                    "item": "malum:astral_weave"
                  },
                  {
                    "count": 4,
                    "item": "malum:refined_soulstone"
                  }
                ],
                "input": {
                  "count": 4,
                  "item": "malum:alchemical_calx"
                },
                "result": {
                  "count": 1,
                  "id": "malum:accelerating_inlay"
                },
                "spirits": [
                  {
                    "type": "malum:aerial",
                    "count": 8
                  },
                  {
                    "type": "malum:arcane",
                    "count": 4
                  }
                ]
              }
            },
            // #118 [B] goety:soul_absorber (goety:soul_absorber)
            {
              "num": "118",
              "grade": "B",
              "id": "goety:soul_absorber",
              "target": "goety:soul_absorber",
              "reqMods": [
                "create",
                "goety"
              ],
              "forbidMods": [],
              "reqItems": [
                "create:precision_mechanism",
                "goety:cursed_infuser",
                "goety:cursed_ingot",
                "goety:hunger_core",
                "goety:shade_bricks",
                "goety:soul_absorber"
              ],
              "recipe": {
                "type": "goety:ritual",
                "ritual_type": "goety:craft",
                "activation_item": {
                  "item": "goety:cursed_infuser"
                },
                "craftType": "forge",
                "soulCost": 4,
                "duration": 20,
                "ingredients": [
                  {
                    "item": "goety:shade_bricks"
                  },
                  {
                    "item": "goety:cursed_ingot"
                  },
                  {
                    "item": "create:precision_mechanism"
                  },
                  {
                    "item": "goety:hunger_core"
                  }
                ],
                "result": {
                  "id": "goety:soul_absorber"
                }
              }
            },
            // #119 [B] irons_spellbooks:arcane_anvil (irons_spellbooks:arcane_anvil)
            {
              "num": "119",
              "grade": "B",
              "id": "irons_spellbooks:arcane_anvil",
              "target": "irons_spellbooks:arcane_anvil",
              "reqMods": [
                "botania",
                "irons_spellbooks"
              ],
              "forbidMods": [],
              "reqItems": [
                "botania:mana_diamond",
                "irons_spellbooks:arcane_anvil",
                "minecraft:amethyst_block",
                "minecraft:anvil",
                "minecraft:polished_deepslate"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "A": {
                    "item": "minecraft:amethyst_block"
                  },
                  "D": {
                    "tag": "c:gems/diamond"
                  },
                  "S": {
                    "item": "minecraft:polished_deepslate"
                  },
                  "V": {
                    "item": "minecraft:anvil"
                  },
                  "Z": {
                    "item": "botania:mana_diamond"
                  }
                },
                "pattern": [
                  "AZA",
                  " D ",
                  "SVS"
                ],
                "result": {
                  "count": 1,
                  "id": "irons_spellbooks:arcane_anvil"
                }
              }
            },
            // #120 [B] irons_spellbooks:upgrade_orb (goetyiron:upgrade_orb)
            {
              "num": "120",
              "grade": "B",
              "id": "goetyiron:upgrade_orb",
              "target": "irons_spellbooks:upgrade_orb",
              "reqMods": [
                "goetyiron",
                "irons_spellbooks"
              ],
              "forbidMods": [],
              "reqItems": [
                "irons_spellbooks:divine_soulshard",
                "irons_spellbooks:eldritch_manuscript",
                "irons_spellbooks:mithril_weave",
                "irons_spellbooks:upgrade_orb"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "pattern": [
                  "ABA",
                  "BCB",
                  "ABA"
                ],
                "key": {
                  "A": {
                    "item": "irons_spellbooks:eldritch_manuscript"
                  },
                  "B": {
                    "item": "irons_spellbooks:divine_soulshard"
                  },
                  "C": {
                    "item": "irons_spellbooks:mithril_weave"
                  }
                },
                "result": {
                  "id": "irons_spellbooks:upgrade_orb",
                  "count": 8
                }
              }
            },
            // #121 [B] pneumaticcraft:harvesting_drone (pneumaticcraft:harvesting_drone)
            {
              "num": "121",
              "grade": "B",
              "id": "pneumaticcraft:harvesting_drone",
              "target": "pneumaticcraft:harvesting_drone",
              "reqMods": [
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "pneumaticcraft:harvesting_drone",
                "pneumaticcraft:printed_circuit_board",
                "pneumaticcraft:turbine_rotor"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "R": {
                    "item": "pneumaticcraft:turbine_rotor"
                  },
                  "S": {
                    "tag": "c:crops"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "ZR ",
                  "RSR",
                  " R "
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:harvesting_drone"
                }
              }
            },
            // #122 [B] pneumaticcraft:collector_drone (pneumaticcraft:collector_drone)
            {
              "num": "122",
              "grade": "B",
              "id": "pneumaticcraft:collector_drone",
              "target": "pneumaticcraft:collector_drone",
              "reqMods": [
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:hopper",
                "pneumaticcraft:collector_drone",
                "pneumaticcraft:printed_circuit_board",
                "pneumaticcraft:turbine_rotor"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "R": {
                    "item": "pneumaticcraft:turbine_rotor"
                  },
                  "S": {
                    "item": "minecraft:hopper"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "ZR ",
                  "RSR",
                  " R "
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:collector_drone"
                }
              }
            },
            // #123 [B] pneumaticcraft:guard_drone (pneumaticcraft:guard_drone)
            {
              "num": "123",
              "grade": "B",
              "id": "pneumaticcraft:guard_drone",
              "target": "pneumaticcraft:guard_drone",
              "reqMods": [
                "pneumaticcraft"
              ],
              "forbidMods": [],
              "reqItems": [
                "minecraft:iron_sword",
                "pneumaticcraft:guard_drone",
                "pneumaticcraft:printed_circuit_board",
                "pneumaticcraft:turbine_rotor"
              ],
              "recipe": {
                "type": "minecraft:crafting_shaped",
                "category": "misc",
                "key": {
                  "R": {
                    "item": "pneumaticcraft:turbine_rotor"
                  },
                  "S": {
                    "item": "minecraft:iron_sword"
                  },
                  "Z": {
                    "item": "pneumaticcraft:printed_circuit_board"
                  }
                },
                "pattern": [
                  "ZR ",
                  "RSR",
                  " R "
                ],
                "result": {
                  "count": 1,
                  "id": "pneumaticcraft:guard_drone"
                }
              }
            }
        ]

        var appliedCount = 0
        var skippedCount = 0

        HARDENING_ENTRIES.forEach(function (entry) {
            var ok = true
            entry.reqMods.forEach(function (modId) {
                if (ok && !Platform.isLoaded(modId)) ok = false
            })
            entry.forbidMods.forEach(function (modId) {
                if (ok && Platform.isLoaded(modId)) ok = false
            })
            entry.reqItems.forEach(function (itemId) {
                if (ok && !Item.exists(itemId)) ok = false
            })
            if (!ok) {
                skippedCount++
                return
            }
            if (event.countRecipes({ id: entry.id }) <= 0) {
                skippedCount++
                return
            }
            event.remove({ id: entry.id })
            event.custom(entry.recipe).id(entry.id)
            appliedCount++
        })

        console.info('[CMNH 08 Recipe Hardening] applied=' + appliedCount + ', skipped=' + skippedCount + ', total=' + HARDENING_ENTRIES.length)
    })
})()
