// ============================================================================
// CMNH v0.2.0 M2.3 六座轻中型多方块结构注册（D1 / L3 / T1 / L5 / W2 / D2）
//   - cmnh:relic_appraisal_table    (D1 遗物勘验台, 11×10×9, 16,384 FE/t)
//   - cmnh:peach_prefab_workshop    (L3 黄桃预制间, 13×8×7, 32,000 FE/t)
//   - cmnh:heavy_oil_press          (T1 重油压板车间, 9×9×9, 192,000 FE/t)
//   - cmnh:bookwyrm_print_house     (L5 书龙制版房, 13×11×11, 64,000 FE/t)
//   - cmnh:spirit_casting_altar     (W2 万魂熔铸祭坛, 23×23×23, 256,000 FE/t)
//   - cmnh:magnetic_precision_works (D2 磁轨精工坊, 19×15×25, 512,000 FE/t)
// 结构校验、JEI 3D 预览、mbd2:mbd_gadgets 一键建造与四朝向旋转均由蓝图表
// M23_MACHINES 统一生成，仓口垫展示与匹配分离；后台由 SpaceMultiblockEngine 驱动。
// ============================================================================

(function () {
    var $ConcurrentHashMap = Java.loadClass('java.util.concurrent.ConcurrentHashMap')
    var $ArrayList = Java.loadClass('java.util.ArrayList')
    var $Integer = Java.loadClass('java.lang.Integer')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $Mbd2ShapeInfoBridge = Java.loadClass('com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge')

    var $MBDRegistries = Java.loadClass('com.lowdragmc.mbd2.api.registry.MBDRegistries')
    var $IO = Java.loadClass('com.lowdragmc.mbd2.api.capability.recipe.IO')
    var $FactoryBlockPattern = Java.loadClass('com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern')
    var $Predicates = Java.loadClass('com.lowdragmc.mbd2.api.pattern.Predicates')

    var $MultiblockMachineDefinition = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition')
    var $ConfigBlockProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigBlockProperties')
    var $ConfigItemProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigItemProperties')
    var $ConfigMachineSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMachineSettings')
    var $ConfigRecipeLogicSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings')
    var $ConfigMultiblockSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMultiblockSettings')
    var $MachineState = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.MachineState')
    var $ItemSlotTraitDef = Java.loadClass('com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTraitDefinition')
    var $ItemRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability')
    var $FluidRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.FluidRecipeCapability')
    var $MBDSprites = Java.loadClass('com.lowdragmc.mbd2.common.gui.MBDSprites')

    var $IModelRenderer = Java.loadClass('com.lowdragmc.lowdraglib2.client.renderer.impl.IModelRenderer')
    var $Size = Java.loadClass('com.lowdragmc.lowdraglib2.math.Size')
    var $IGuiTexture = Java.loadClass('com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture')
    var $ColorRectTexture = Java.loadClass('com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture')
    var $SpriteTexture = Java.loadClass('com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture')
    var $WrapMode = Java.loadClass('com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture$WrapMode')
    var $UIElement = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.UIElement')
    var $UITemplate = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.UITemplate')
    var $ProgressBar = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar')
    var $Label = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.Label')
    var $Horizontal = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal')
    var $Vertical = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.data.Vertical')
    var $ItemSlot = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot')
    var $InventorySlots = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots')
    var $StyleOrigin = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin')

    global.CMNH_M23_HOOKS = new $ConcurrentHashMap()

    var BAR_FRAME_BG = new $ColorRectTexture(0xCC0A0E12 | 0)
    var GTL_CHASSIS_BG = $SpriteTexture.of('ldlib2:textures/gui/background.png').setBorder(4)
    var GTL_BEZEL_BG = $SpriteTexture.of('ldlib2:textures/gui/background_inverse.png').setBorder(4)
    var GTL_TITLE_BAR_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_title_bar.png').setBorder(4)
    var GTL_DISPLAY_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_display.png').setBorder(0)
    var GTL_DISPLAY_SEP = new $ColorRectTexture(0x444A5D68 | 0)
    var ENERGY_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/energy_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)
    var PROGRESS_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/mana_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)
    var SOURCE_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/source_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    function makeTooltipList(lines) {
        var list = new $ArrayList()
        for (var i = 0; i < lines.length; i++) {
            list.add($Component.literal(lines[i]))
        }
        return list
    }

    var M23_MACHINES = [
    {
        "modelId": "cmnh:block/relic_appraisal_table",
        "activeModelId": "cmnh:block/relic_appraisal_table_active",
        "title": "遗物勘验台",
        "catalystLabel": "§d勘验",
        "activeLight": 10,
        "hasSource": false,
        "hasSampleSlot": false,
        "tooltips": [
            "§b11×10×9 古遗物充能水晶主副词条互换台§r",
            "§7支持 II/III/IV 阶纯净充能水晶主副词条互换§r"
        ],
        "code": "D1",
        "id": "cmnh:relic_appraisal_table",
        "size": [
            11,
            10,
            9
        ],
        "controller": [
            5,
            0,
            8
        ],
        "palette": {
            "a": "create:brass_block",
            "b": "ars_nouveau:sourcestone_large_bricks",
            "c": "ars_nouveau:smooth_gilded_sourcestone_mosaic",
            "d": "ars_nouveau:archwood_planks",
            "e": "ars_nouveau:source_gem_block",
            "f": "botania:polished_livingrock",
            "g": "botania:livingrock_bricks",
            "h": "botania:chiseled_livingrock_bricks",
            "i": "botania:livingrock_slate",
            "j": "botania:pattern_framed_livingwood",
            "k": "irons_spellbooks:wisewood_bookshelf",
            "l": "create:polished_cut_ochrum",
            "C": "cmnh:relic_appraisal_table",
            "P": "botania:polished_livingrock"
        },
        "pad": {
            "shell": "botania:polished_livingrock",
            "display": [
                "botania:polished_livingrock"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "..PPPPPPP..",
                ".PdddbdddP.",
                "PdgbbbbbgdP",
                "PdgbgggbgdP",
                "PdbbgggbbdP",
                "PdgbgggbgdP",
                "PdgbbbbbgdP",
                ".PgggbgggP.",
                "..PPPCPPP.."
            ],
            [
                "...........",
                ".ikjkbkjki.",
                ".kj..l..jk.",
                ".kj.fff.jk.",
                "..jlffflj..",
                "....fff....",
                ".i...l...i.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".hkjkbkjkh.",
                ".k.......k.",
                ".k..iii..k.",
                "..h.ici.h..",
                "....iii....",
                ".h.......h.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".fjjjbjjjf.",
                ".k..AAA..k.",
                ".k.AAAAA.k.",
                "..aAAAAAa..",
                "...AAAAA...",
                ".f..AAA..f.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".fkjkekjkf.",
                ".k..AAA..k.",
                ".k.AAAAA.k.",
                "...AAAAA...",
                "...AAAAA...",
                ".f..AAA..f.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".ckjkbkjkc.",
                ".j..AAA..j.",
                ".j.AAAAA.j.",
                "...AAAAA...",
                "...AAAAA...",
                ".c..AAA..c.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".gjjjjjjjg.",
                ".g..AAA..g.",
                ".g.AAAAA.g.",
                ".g.AAAAA.g.",
                ".g.AAAAA.g.",
                ".gb.AAA.bg.",
                "...........",
                "..........."
            ],
            [
                "...........",
                ".lhf...fhl.",
                "...........",
                "...........",
                ".....A.....",
                "...........",
                ".lhf...fhl.",
                "...........",
                "..........."
            ],
            [
                "...........",
                "...hf.fh...",
                "...........",
                "...........",
                "...........",
                "...........",
                "...hhhhh...",
                "...........",
                "..........."
            ],
            [
                "...........",
                "....hhh....",
                "...........",
                "...........",
                "...........",
                "...........",
                "...........",
                "...........",
                "..........."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/peach_prefab_workshop",
        "activeModelId": "cmnh:block/peach_prefab_workshop_active",
        "title": "黄桃预制间",
        "catalystLabel": "§e预制",
        "activeLight": 10,
        "hasSource": false,
        "hasSampleSlot": false,
        "tooltips": [
            "§e13×8×7 奶龙建材五比四预制车间§r",
            "§7投入四份奶龙建材原料与水，批量预制五份成品§r"
        ],
        "code": "L3",
        "id": "cmnh:peach_prefab_workshop",
        "size": [
            13,
            8,
            7
        ],
        "controller": [
            6,
            0,
            6
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "immersiveengineering:sheetmetal_steel",
            "c": "immersiveengineering:sheetmetal_copper",
            "d": "create:industrial_iron_block",
            "e": "create:polished_cut_calcite",
            "f": "cmnh:yellow_peach",
            "g": "cmnh:egg_white",
            "h": "cmnh:milk_algae",
            "i": "create:polished_cut_ochrum",
            "j": "create:cut_andesite_bricks",
            "k": "create:polished_cut_andesite",
            "C": "cmnh:peach_prefab_workshop",
            "P": "create:polished_cut_andesite"
        },
        "pad": {
            "shell": "create:polished_cut_andesite",
            "display": [
                "create:polished_cut_andesite"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                ".PPPPPPPPPPP.",
                "PjjjjjjjjjjjP",
                "PjjjjjjjjjjjP",
                "PjjjjjjjjjjjP",
                "PjjjjjjjjjjjP",
                "PjjjjjjjjjjjP",
                ".PPPPPCPPPPP."
            ],
            [
                ".............",
                ".kk.e...e.kk.",
                "addddddddddda",
                "abbbbbbbbbbba",
                "addddddddddda",
                ".kk.e...e.kk.",
                "............."
            ],
            [
                ".............",
                ".iaec...ceai.",
                ".....AAA.....",
                ".....AAA.....",
                "AAAAAAAAAAAAA",
                ".ia.c...c.ai.",
                "............."
            ],
            [
                ".............",
                ".k.ee...ee.k.",
                ".....AAA.....",
                ".....AAA.....",
                ".....AAA.....",
                ".k..e...e..k.",
                "............."
            ],
            [
                ".............",
                ".ffffffffhff.",
                ".e.e.AAA.e.e.",
                ".e.e.AAA.e.e.",
                ".e.e.AAA.e.e.",
                ".fffffgffhff.",
                "............."
            ],
            [
                ".............",
                "....ggggf....",
                "....fdddf....",
                "....fdddf....",
                "....fdddf....",
                "....gghgf....",
                "............."
            ],
            [
                ".............",
                ".............",
                "....eeeee....",
                "....eeeee....",
                "....eeeee....",
                ".............",
                "............."
            ],
            [
                ".............",
                ".............",
                ".............",
                ".....hhh.....",
                ".............",
                ".............",
                "............."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/heavy_oil_press",
        "activeModelId": "cmnh:block/heavy_oil_press_active",
        "title": "重油压板车间",
        "catalystLabel": "§6样板",
        "activeLight": 11,
        "hasSource": false,
        "hasSampleSlot": true,
        "tooltips": [
            "§69×9×9 重型钢板批产车间§r",
            "§7钢锭配重油与 1 块留样重型钢板批产重型钢板与沥青§r"
        ],
        "code": "T1",
        "id": "cmnh:heavy_oil_press",
        "size": [
            9,
            9,
            9
        ],
        "controller": [
            4,
            0,
            8
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "ad_astra:steel_plating",
            "c": "ad_astra:marked_iron_pillar",
            "d": "oritech:iron_plating_block",
            "e": "immersiveengineering:sheetmetal_steel",
            "f": "immersiveengineering:sheetmetal_copper",
            "g": "immersiveengineering:sheetmetal_colored_cyan",
            "h": "immersiveengineering:coil_lv",
            "i": "create:industrial_iron_block",
            "C": "cmnh:heavy_oil_press",
            "P": "create:industrial_iron_block"
        },
        "pad": {
            "shell": "create:industrial_iron_block",
            "display": [
                "create:industrial_iron_block"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                ".PPPPPPP.",
                "PaaaaaaaP",
                "PaaaaaaaP",
                "PaaaaaaaP",
                "PaaaaaaaP",
                "PaaaaaaaP",
                "PaaaaaaaP",
                "PaaaaaaaP",
                ".PPPCPPP."
            ],
            [
                ".........",
                ".iii.....",
                ".iii.....",
                ".iii.....",
                ".....iii.",
                ".iii.iii.",
                ".iei.iii.",
                ".iii.....",
                "........."
            ],
            [
                ".........",
                "..g......",
                ".ggg.....",
                "..g......",
                "......g..",
                "..A..ggg.",
                ".bAb..g..",
                "..A......",
                "........."
            ],
            [
                ".........",
                "..f......",
                ".fff.....",
                "..h......",
                "......f..",
                "..A..fff.",
                ".cAc..h..",
                "..A......",
                "........."
            ],
            [
                ".........",
                "..f......",
                ".fff.....",
                "..f......",
                "..d...f..",
                ".ifi.fff.",
                ".iii..h..",
                ".iii.....",
                "........."
            ],
            [
                ".........",
                "..f......",
                ".fff.....",
                "..f......",
                ".....ggg.",
                ".....ggg.",
                ".....ggg.",
                ".........",
                "........."
            ],
            [
                ".........",
                "..f......",
                ".fffifi..",
                "..f...f..",
                "......f..",
                ".....ifi.",
                "......i..",
                ".........",
                "........."
            ],
            [
                ".........",
                ".ggg.....",
                ".ggg.....",
                ".ggg.....",
                ".........",
                ".........",
                ".........",
                ".........",
                "........."
            ],
            [
                ".........",
                "..i......",
                ".idi.....",
                "..i......",
                ".........",
                ".........",
                ".........",
                ".........",
                "........."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/bookwyrm_print_house",
        "activeModelId": "cmnh:block/bookwyrm_print_house_active",
        "title": "书龙制版房",
        "catalystLabel": "§d样版",
        "activeLight": 11,
        "hasSource": true,
        "hasSampleSlot": true,
        "tooltips": [
            "§d13×11×11 魔导印制件批量制版房§r",
            "§7配液态经验、魔源与 1 件留样魔导印制件批量扩产§r"
        ],
        "code": "L5",
        "id": "cmnh:bookwyrm_print_house",
        "size": [
            13,
            11,
            11
        ],
        "controller": [
            6,
            0,
            10
        ],
        "palette": {
            "a": "ars_nouveau:sourcestone_large_bricks",
            "b": "ars_nouveau:smooth_gilded_sourcestone_mosaic",
            "c": "ars_nouveau:archwood_planks",
            "d": "ars_nouveau:source_gem_block",
            "e": "botania:polished_livingrock",
            "f": "botania:chiseled_livingrock_bricks",
            "g": "botania:livingrock_slate",
            "h": "malum:runewood_boards",
            "i": "irons_spellbooks:wisewood_bookshelf",
            "j": "create:polished_cut_veridium",
            "k": "create:polished_cut_ochrum",
            "C": "cmnh:bookwyrm_print_house",
            "P": "malum:runewood_boards"
        },
        "pad": {
            "shell": "malum:runewood_boards",
            "display": [
                "malum:runewood_boards"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "..PPPPPPPPP..",
                ".PcbcccccbcP.",
                "PccbcccccbccP",
                "PccbcccccbccP",
                "PccbcccccbccP",
                "PccbcccccbccP",
                "PccbcccccbccP",
                "PccbcccccbccP",
                "PccbcccccbccP",
                ".PcbcccccbcP.",
                "..PPPPCPPPP.."
            ],
            [
                ".............",
                ".hfaaabaaafh.",
                ".h.........h.",
                ".h..eeeee..h.",
                ".h..eeeee..h.",
                ".hf.eeeee.fh.",
                ".h..eeeee..h.",
                ".h..eeeee..h.",
                ".h.........h.",
                ".hf.......fh.",
                "............."
            ],
            [
                ".............",
                ".haaiibiiaah.",
                ".i.........i.",
                ".i.........i.",
                ".i...ggg...i.",
                ".ha..gbg..ah.",
                ".i...ggg...i.",
                ".i.........i.",
                ".i.........i.",
                ".ha.......ah.",
                "............."
            ],
            [
                ".............",
                ".haaiibiiaah.",
                ".i.........i.",
                ".i...AAA...i.",
                ".i...AAA...i.",
                ".ha..AAA..ah.",
                ".i...AAA...i.",
                ".i...AAA...i.",
                ".i.........i.",
                ".ha.......ah.",
                "............."
            ],
            [
                ".............",
                ".beaaabaaaeb.",
                ".he.......eh.",
                ".he..AAA..eh.",
                ".he..AAA..eh.",
                ".be..AAA..eb.",
                ".he..AAA..eh.",
                ".he..AAA..eh.",
                ".he.......eh.",
                ".be.......eb.",
                "............."
            ],
            [
                ".............",
                ".haaiibiiaah.",
                ".i.........i.",
                ".i...AAA...i.",
                ".i...AAA...i.",
                ".ha..AAA..ah.",
                ".i...AAA...i.",
                ".i...AAA...i.",
                ".i.........i.",
                ".ha.......ah.",
                "............."
            ],
            [
                ".............",
                ".hdaiibiiadh.",
                ".i.........i.",
                ".i....b....i.",
                ".i....b....i.",
                ".hd..fbf..dh.",
                ".i....b....i.",
                ".i....b....i.",
                ".i.........i.",
                ".hd.......dh.",
                "............."
            ],
            [
                ".............",
                ".baaaabaaaab.",
                ".h.........h.",
                ".h.........h.",
                ".h.........h.",
                ".babbbbbbbab.",
                ".h.........h.",
                ".h.........h.",
                ".h.........h.",
                ".bab.....bab.",
                "............."
            ],
            [
                ".............",
                ".jeeb.b.beej.",
                ".j..b...b..j.",
                ".je.b...b.ej.",
                ".j..b...b..j.",
                ".jeeb...beej.",
                ".j..b...b..j.",
                ".je.b...b.ej.",
                ".j..b...b..j.",
                ".jeeb...beej.",
                "............."
            ],
            [
                ".............",
                "..k.hhbhh.k..",
                ".............",
                ".............",
                ".............",
                "..k.hhbhh.k..",
                ".............",
                ".............",
                ".............",
                "..k.hhbhh.k..",
                "............."
            ],
            [
                ".............",
                "..d.......d..",
                ".............",
                ".............",
                ".............",
                "..d.......d..",
                ".............",
                ".............",
                ".............",
                "..d.......d..",
                "............."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/spirit_casting_altar",
        "activeModelId": "cmnh:block/spirit_casting_altar_active",
        "title": "万魂熔铸祭坛",
        "catalystLabel": "§5样锭",
        "activeLight": 12,
        "hasSource": true,
        "hasSampleSlot": true,
        "tooltips": [
            "§523×23×23 恶念白镴锭批产熔铸祭坛§r",
            "§7汇聚恶念之铅、魂染钢锭、奥术精魂与魔源批产恶念白镴锭§r"
        ],
        "code": "W2",
        "id": "cmnh:spirit_casting_altar",
        "size": [
            23,
            23,
            23
        ],
        "controller": [
            11,
            0,
            22
        ],
        "palette": {
            "a": "ars_nouveau:smooth_gilded_sourcestone_mosaic",
            "b": "malum:polished_twisted_rock",
            "c": "malum:twisted_rock_tiles",
            "d": "malum:runic_twisted_rock_tiles",
            "e": "malum:block_of_blazing_quartz",
            "f": "create:polished_cut_veridium",
            "C": "cmnh:spirit_casting_altar",
            "P": "malum:twisted_rock_tiles"
        },
        "pad": {
            "shell": "malum:twisted_rock_tiles",
            "display": [
                "malum:twisted_rock_tiles"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "...........P...........",
                ".........PPdPP.........",
                "...PPPPPPdddddPPPPPP...",
                "..PbbbbddbbdbbddbbbbP..",
                "..PbbbbbbbbdbbbbbbbbP..",
                "..PbbbbbbbbdbbbbbbbbP..",
                "..PbbbbbbbbbbbbbbbbbP..",
                "..PdbbbbbbbbbbbbbbbdP..",
                "..PdbbbbbbbbbbbbbbbdP..",
                ".PdbbbbbbbbbbbbbbbbbdP.",
                ".PdbbbbbbbbbbbbbbbbbdP.",
                "PdddddbbbbbbbbbbbdddddP",
                ".PdbbbbbbbbbbbbbbbbbdP.",
                ".PdbbbbbbbbbbbbbbbbbdP.",
                "..PdbbbbbbbbbbbbbbbdP..",
                "..PdbbbbbbbbbbbbbbbdP..",
                "..PbbbbbbbbbbbbbbbbbP..",
                "..PbbbbbbbbdbbbbbbbbP..",
                "..PbbbbbbbbdbbbbbbbbP..",
                "..PbbbbddbbdbbddbbbbP..",
                "...PPPPPPdddddPPPPPP...",
                ".........PPdPP.........",
                "...........C..........."
            ],
            [
                ".......................",
                ".......................",
                "...ccc...........ccc...",
                "..ccccc.........ccccc..",
                "..ccccc.........ccccc..",
                "..ccccc..ddddd..ccccc..",
                "...ccc.dddcccddd.ccc...",
                "......ddcccccccdd......",
                "......dcccccccccd......",
                ".....ddcccccccccdd.....",
                ".....dcccccccccccd.....",
                ".....dcccccccccccd.....",
                ".....dcccccccccccd.....",
                ".....ddcccccccccdd.....",
                "......dcccccccccd......",
                "......ddcccccccdd......",
                "...ccc.dddcccddd.ccc...",
                "..ccccc..ddddd..ccccc..",
                "..ccccc.........ccccc..",
                "..ccccc.........ccccc..",
                "...ccc...........ccc...",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                "...ddd...........ddd...",
                "..ddddd.........ddddd..",
                "..ddddd.........ddddd..",
                "..ddddd.........ddddd..",
                "...ddd...........ddd...",
                ".........aaaaa.........",
                "........abbbbba........",
                ".......abbbbbbba.......",
                ".......abbbbbbba.......",
                ".......abbbbbbba.......",
                ".......abbbbbbba.......",
                ".......abbbbbbba.......",
                "........abbbbba........",
                ".........aaaaa.........",
                "...ddd...........ddd...",
                "..ddddd.........ddddd..",
                "..ddddd.........ddddd..",
                "..ddddd.........ddddd..",
                "...ddd...........ddd...",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbb...........bbf...",
                "...bbb...........bbb...",
                ".......................",
                ".........ddddd.........",
                "........ddddddd........",
                ".......ddd...ddd.......",
                ".......dd.....dd.......",
                ".......dd.....dd.......",
                ".......dd.....dd.......",
                ".......ddd...ddd.......",
                "........ddddddd........",
                ".........ddddd.........",
                ".......................",
                "...bbb...........bbb...",
                "...fbb...........bbf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbb...........bbf...",
                "...bbb...........bbb...",
                ".......................",
                ".........ccccc.........",
                "........cc...cc........",
                ".......cc.....cc.......",
                ".......c.......c.......",
                ".......c.......c.......",
                ".......c.......c.......",
                ".......cc.....cc.......",
                "........cc...cc........",
                ".........ccccc.........",
                ".......................",
                "...bbb...........bbb...",
                "...fbb...........bbf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...cac...........cac...",
                "...acc...........cca...",
                "...ccc...........ccc...",
                ".......................",
                ".........ddfdd.........",
                "........d.....d........",
                ".......d.......d.......",
                ".......d.......d.......",
                ".......f.......f.......",
                ".......d.......d.......",
                ".......d.......d.......",
                "........d.....d........",
                ".........ddfdd.........",
                ".......................",
                "...ccc...........ccc...",
                "...acc...........cca...",
                "...cac...........cac...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                "...dad...........dad...",
                "..ddfdd.fffafff.ddfdd..",
                "..afddddd.....dddddfa..",
                "..dddad.........daddd..",
                "...ddd...........ddd...",
                "...........a...........",
                ".......................",
                "..........AAA..........",
                ".........AAAAA.........",
                ".......a.AAAAA.a.......",
                ".........AAAAA.........",
                "..........AAA..........",
                ".......................",
                "...........a...........",
                "...ddd...........ddd...",
                "..dddad.........daddd..",
                "..afddd.........dddfa..",
                "..ddfdd.aaaaaaa.ddfdd..",
                "...dad...........dad...",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbbfff.....fffbbf...",
                "...bbff.........ffbb...",
                ".....d...........d.....",
                "...........e...........",
                ".........AAAAA.........",
                "........AAAAAAA........",
                "........AAAAAAA........",
                ".......eAAAAAAAe.......",
                "........AAAAAAA........",
                "........AAAAAAA........",
                ".........AAAAA.........",
                "...........e...........",
                ".......................",
                "...bbaa.........aabb...",
                "...fbbaaa.....aaabbf...",
                "...bfb..ddddddd..bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...faa...........aaf...",
                "...bba...........abb...",
                "....ff...........ff....",
                "....d....AAAAA....d....",
                "........AAAAAAA........",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                "........AAAAAAA........",
                ".........AAAAA.........",
                "....aa...........aa....",
                "...bbdd.........ddbb...",
                "...faa...........aaf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bab...........bab...",
                "...abb...........bba...",
                "...bba...........abb...",
                "..........AAA..........",
                "....f...AAAAAAA...f....",
                "...ff..AAAAAAAAA..ff...",
                "...d...AAAAAAAAA...d...",
                "......AAAAAAAAAAA......",
                "......AAAAAAAAAAA......",
                "......AAAAAAAAAAA......",
                ".......AAAAAAAAA.......",
                "...aa..AAAAAAAAA..aa...",
                "....a...AAAAAAA...a....",
                "....dd....AAA....dd....",
                "...bba...........abb...",
                "...abb...........bba...",
                "...bab...........bab...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbb...........bbf...",
                "...bbd...........dbb...",
                "......A..AAAAA..A......",
                "........AAAAAAA........",
                ".......AAAAAAAAA.......",
                "...f..AAAAAAAAAAA..f...",
                "...f..AAAAAAAAAAA..f...",
                "...d..AAAAAAAAAAA..d...",
                "...a..AAAAAAAAAAA..a...",
                "...a..AAAAAAAAAAA..a...",
                "...dd..AAAAAAAAA..dd...",
                "........AAAAAAA........",
                "......A..AAAAA..A......",
                "...bbd...........dbb...",
                "...fbb...........bbf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbb...........bbf...",
                "...bbd...........dbb...",
                "......A..AAAAA..A......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                "......AAAAAAAAAAA......",
                "......AAAAAAAAAAA......",
                "...a..AAAAAAAAAAA..a...",
                "...d..AAAAAAAAAAA..d...",
                "......AAAAAAAAAAA......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                "......A..AAAAA..A......",
                "...bbd...........dbb...",
                "...fbb...........bbf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...fbb...........bbf...",
                "...bba...........abb...",
                ".........AAAAA.........",
                "........AAAAAAA........",
                ".......AAAAAAAAA.......",
                "...a..AAAAAAAAAAA..a...",
                "...a..AAAAAAAAAAA..a...",
                "...d..AAAAAAAAAAA..d...",
                "...f..AAAAAAAAAAA..f...",
                "...f..AAAAAAAAAAA..f...",
                "...dd..AAAAAAAAA..dd...",
                "........AAAAAAA........",
                ".........AAAAA.........",
                "...bba...........abb...",
                "...fbb...........bbf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bab...........bab...",
                "...abb...........bba...",
                "...bbd...........dbb...",
                "..........AAA..........",
                "....a...AAAAAAA...a....",
                "...aa..AAAAAAAAA..aa...",
                "...d...AAAAAAAAA...d...",
                "......AAAAAAAAAAA......",
                "......AAAAAAAAAAA......",
                "......AAAAAAAAAAA......",
                ".......AAAAAAAAA.......",
                "...ff..AAAAAAAAA..ff...",
                "....f...AAAAAAA...f....",
                "....dd....AAA....dd....",
                "...bbd...........dbb...",
                "...abb...........bba...",
                "...bab...........bab...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...bfb...........bfb...",
                "...faa...........aaf...",
                "...bba...........abb...",
                "....aa...........aa....",
                "....d....AAAAA....d....",
                "........AAAAAAA........",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                ".......AAAAAAAAA.......",
                "........AAAAAAA........",
                ".........AAAAA.........",
                "....ff...........ff....",
                "...bbdd.........ddbb...",
                "...faa...........aaf...",
                "...bfb...........bfb...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                "...ccc...........ccc...",
                "..ccfcc.........ccfcc..",
                "..cfccaaa.....aaaccfc..",
                "..cccaa.........aaccc..",
                "...ccd...........dcc...",
                ".......................",
                ".........AAAAA.........",
                "........AAAAAAA........",
                "........AAAAAAA........",
                "........AAAAAAA........",
                "........AAAAAAA........",
                "........AAAAAAA........",
                ".........AAAAA.........",
                ".......................",
                "...ccc...........ccc...",
                "..cccff.........ffccc..",
                "..cfccfff.....fffccfc..",
                "..ccfcc.ddddddd.ccfcc..",
                "...ccc...........ccc...",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                "...dad...........dad...",
                "..ddfdd.aaaaaaa.ddfdd..",
                "..afddddd.....dddddfa..",
                "..ddddd.........ddddd..",
                "...ddd...........ddd...",
                ".......................",
                ".......................",
                "..........AAA..........",
                ".........AAAAA.........",
                ".........AAAAA.........",
                ".........AAAAA.........",
                "..........AAA..........",
                ".......................",
                ".......................",
                "...ddd...........ddd...",
                "..ddddd.........ddddd..",
                "..afddd.........dddfa..",
                "..ddfdd.fffafff.ddfdd..",
                "...dad...........dad...",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "...cac...........cac...",
                "...acc...........cca...",
                "...ccdd.........ddcc...",
                "......a.........a......",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "......a.........a......",
                "...ccdd.........ddcc...",
                "...acc...........cca...",
                "...cac...........cac...",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "....f.............f....",
                "...fbb...........bbf...",
                "....b.............b....",
                "......dd.......dd......",
                ".......a.......a.......",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......a.......a.......",
                "......dd.......dd......",
                "....b.............b....",
                "...fbb...........bbf...",
                "....f.............f....",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "....d.............d....",
                "...ddd...........ddd...",
                "....d.............d....",
                ".......................",
                ".......dd.....dd.......",
                "........a.....a........",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "........a.....a........",
                ".......dd.....dd.......",
                ".......................",
                "....d.............d....",
                "...ddd...........ddd...",
                "....d.............d....",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                "....b.............b....",
                "...bbb...........bbb...",
                "....b.............b....",
                ".......................",
                ".......................",
                "........ddddddd........",
                "........dd...dd........",
                "........d.....d........",
                "........d.....d........",
                "........d.....d........",
                "........dd...dd........",
                "........ddddddd........",
                ".......................",
                ".......................",
                "....b.............b....",
                "...bbb...........bbb...",
                "....b.............b....",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "....a.............a....",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".........aaaaa.........",
                ".........a...a.........",
                ".........a...a.........",
                ".........a...a.........",
                ".........aaaaa.........",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "....a.............a....",
                ".......................",
                ".......................",
                ".......................",
                "......................."
            ],
            [
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "....e.............e....",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                ".......................",
                "....e.............e....",
                ".......................",
                ".......................",
                ".......................",
                "......................."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/magnetic_precision_works",
        "activeModelId": "cmnh:block/magnetic_precision_works_active",
        "title": "磁轨精工坊",
        "catalystLabel": "§b样件",
        "activeLight": 12,
        "hasSource": false,
        "hasSampleSlot": true,
        "tooltips": [
            "§b19×15×25 奥瑞处理单元精密批产工坊§r",
            "§7红蓝磁锭、三级遗物经验、电路板配润滑油批产处理单元§r"
        ],
        "code": "D2",
        "id": "cmnh:magnetic_precision_works",
        "size": [
            19,
            15,
            25
        ],
        "controller": [
            9,
            0,
            24
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "ad_astra:steel_plating",
            "c": "ad_astra:glowing_iron_pillar",
            "d": "oritech:iron_plating_block",
            "e": "immersiveengineering:sheetmetal_steel",
            "f": "immersiveengineering:sheetmetal_colored_blue",
            "g": "immersiveengineering:sheetmetal_colored_cyan",
            "h": "immersiveengineering:coil_lv",
            "i": "create:industrial_iron_block",
            "j": "create:polished_cut_deepslate",
            "k": "immersiveengineering:sheetmetal_colored_red",
            "C": "cmnh:magnetic_precision_works",
            "P": "create:industrial_iron_block"
        },
        "pad": {
            "shell": "create:industrial_iron_block",
            "display": [
                "create:industrial_iron_block"
            ],
            "allow": [
                "cmnh:item_input_hatch",
                "cmnh:mv_item_input_hatch",
                "cmnh:hv_item_input_hatch",
                "cmnh:ev_item_input_hatch",
                "cmnh:item_output_hatch",
                "cmnh:mv_item_output_hatch",
                "cmnh:hv_item_output_hatch",
                "cmnh:ev_item_output_hatch",
                "cmnh:fluid_input_hatch",
                "cmnh:mv_fluid_input_hatch",
                "cmnh:hv_fluid_input_hatch",
                "cmnh:ev_fluid_input_hatch",
                "cmnh:energy_input_hatch",
                "cmnh:mv_energy_input_hatch",
                "cmnh:hv_energy_input_hatch",
                "cmnh:ev_energy_input_hatch",
                "cmnh:source_input_hatch",
                "cmnh:mv_source_input_hatch",
                "cmnh:hv_source_input_hatch",
                "cmnh:ev_source_input_hatch",
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "......PPPPPPP......",
                "..PPPPjjjjjjjPPPP..",
                ".PjjjjjjjjjjjjjjjP.",
                "PjjjjjjjjjjjjjjjjjP",
                "Pj....jjjjjjj....jP",
                "Pj....jjjjjjj....jP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "Pj....jjjjjjj....jP",
                "Pj....jjjjjjj....jP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "Pj....jjjjjjj....jP",
                "Pj....jjjjjjj....jP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "PjjjjjjjjjjjjjjjjjP",
                "Pj....jjjjjjj....jP",
                "Pj....jjjjjjj....jP",
                "PjjjjjjjjjjjjjjjjjP",
                ".PjjjjjjjjjjjjjjjP.",
                "..PPPPjjjjjjjPPPP..",
                "......PPPCPPP......"
            ],
            [
                "...................",
                "...i..bbbbbbb..i...",
                ".ibb..bbbbbbb..bbi.",
                "...i..bbbbbbb..i...",
                "...a..bbbbbbb..a...",
                "...a..bbbbbbb..a...",
                "...i..bbbbbbb..i...",
                ".ibb..bbbbbbb..bbi.",
                "...i..bbbbbbb..i...",
                "...a..bbbbbbb..a...",
                "...a..bbbbbbb..a...",
                "...i..bbbbbbb..i...",
                ".ibb..bbbbbbb..bbi.",
                "...i..bbbbbbb..i...",
                "...a..bbbbbbb..a...",
                "...a..bbbbbbb..a...",
                "...i..bbbbbbb..i...",
                ".ibb..bbbbbbb..bbi.",
                "...i..bbbbbbb..i...",
                "...a..bbbbbbb..a...",
                "...a..bbbbbbb..a...",
                "...i..bbbbbbb..i...",
                ".ibb..bbbbbbb..bbi.",
                "...i..bbbbbbb..i...",
                "..................."
            ],
            [
                "...................",
                "..iihkikeeefifgii..",
                ".iibhkikeeefifgbii.",
                "..iihkikeeefifgii..",
                "...a..ikeeefi..a...",
                "...a..ikeeefi..a...",
                "..iihkikeeefifgii..",
                ".iibhkikeeefifgbii.",
                "..iihkikeeefifgii..",
                "...a..ikeeefi..a...",
                "...a..ikeeefi..a...",
                "..iihkikeeefifgii..",
                ".iibhkikeeefifgbii.",
                "..iihkikeeefifgii..",
                "...a..ikeeefi..a...",
                "...a..ikeeefi..a...",
                "..iihkikeeefifgii..",
                ".iibhkikeeefifgbii.",
                "..iihkikeeefifgii..",
                "...a..ikeeefi..a...",
                "...a..ikeeefi..a...",
                "..iihkikeeefifgii..",
                ".iibhkikeeefifgbii.",
                "..iihkikeeefifgii..",
                "..................."
            ],
            [
                "...................",
                "..ii.k.AAAAA.f.ii..",
                ".iib.kkAAAAAff.bii.",
                "..ii.k.AAAAA.f.ii..",
                "...k...AAAAA...f...",
                "...k...AAAAA...f...",
                "..ii.k.AAAAA.f.ii..",
                ".iib.kkAAAAAff.bii.",
                "..ii.k.AAAAA.f.ii..",
                "...k...AAAAA...f...",
                "...k...AAAAA...f...",
                "..ii.k.AAAAA.f.ii..",
                ".iib.kkAAAAAff.bii.",
                "..ii.k.AAAAA.f.ii..",
                "...k...AAAAA...f...",
                "...k...AAAAA...f...",
                "..ii.k.AAAAA.f.ii..",
                ".iib.kkAAAAAff.bii.",
                "..ii.k.AAAAA.f.ii..",
                "...k...AAAAA...f...",
                "...k...AAAAA...f...",
                "..ii.k.AAAAA.f.ii..",
                ".iib.kkAAAAAff.bii.",
                "..ii.k.AAAAA.f.ii..",
                "..................."
            ],
            [
                "...................",
                "...i.k.AAAAA.f.i...",
                ".idbekcAAAAAcfebdi.",
                "...i.k.AAAAA.f.i...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...i.k.AAAAA.f.i...",
                ".idb.kcAAAAAcf.bdi.",
                "...i.k.AAAAA.f.i...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...i.k.AAAAA.f.i...",
                ".idb.kcAAAAAcf.bdi.",
                "...i.k.AAAAA.f.i...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...i.k.AAAAA.f.i...",
                ".idb.kcAAAAAcf.bdi.",
                "...i.k.AAAAA.f.i...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...i.k.AAAAA.f.i...",
                ".idbekcAAAAAcfebdi.",
                "...i.k.AAAAA.f.i...",
                "..................."
            ],
            [
                "...................",
                "...aak.AAAAA.faa...",
                "..diickAAAAAfciid..",
                "...kkk.AAAAA.fff...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...ihk.AAAAA.fgi...",
                "..dbhkkAAAAAffgbd..",
                "...ihk.AAAAA.fgi...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...ihk.AAAAA.fgi...",
                "..dbhkkAAAAAffgbd..",
                "...ihk.AAAAA.fgi...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...ihk.AAAAA.fgi...",
                "..dbhkkAAAAAffgbd..",
                "...ihk.AAAAA.fgi...",
                ".......AAAAA.......",
                ".......AAAAA.......",
                "...aak.AAAAA.faa...",
                "..diickAAAAAfciid..",
                "...kkk.AAAAA.fff...",
                "..................."
            ],
            [
                "...................",
                "....aa.......aa....",
                "....iie.....eii....",
                "....kk.......ff....",
                "...................",
                "...................",
                "...i...........i...",
                "..dbe.........ebd..",
                "...i...........i...",
                "...................",
                "...................",
                "...i...........i...",
                "..db...........bd..",
                "...i...........i...",
                "...................",
                "...................",
                "...i...........i...",
                "..dbe.........ebd..",
                "...i...........i...",
                "...................",
                "...................",
                "....aa.......aa....",
                "....iie.....eii....",
                "....kk.......ff....",
                "..................."
            ],
            [
                "...................",
                ".....aa.....aa.....",
                "...b.iic.c.cii.b...",
                "...b.kk.....ff.b...",
                "...b...........b...",
                "...b...........b...",
                "...aa.........aa...",
                "..diic.......ciid..",
                "...kk.........ff...",
                "...b...........b...",
                "...b...........b...",
                "...i...........i...",
                "..db...........bd..",
                "...i...........i...",
                "...b...........b...",
                "...b...........b...",
                "...aa.........aa...",
                "..diic.......ciid..",
                "...kk.........ff...",
                "...b...........b...",
                "...b...........b...",
                "...b.aa.....aa.b...",
                "...b.iic.c.cii.b...",
                ".....kk.....ff.....",
                "..................."
            ],
            [
                "...................",
                "......aa...aa......",
                "......iiedeii......",
                "......kk...ff......",
                "...................",
                "...................",
                "....aa.......aa....",
                "....iie.....eii....",
                "....kk.......ff....",
                "...................",
                "...................",
                "...i...........i...",
                "..dbe.........ebd..",
                "...i...........i...",
                "...................",
                "...................",
                "....aa.......aa....",
                "....iie.....eii....",
                "....kk.......ff....",
                "...................",
                "...................",
                "......aa...aa......",
                "......iiedeii......",
                "......kk...ff......",
                "..................."
            ],
            [
                "...................",
                ".......aa.aa.......",
                ".......iidii.......",
                ".......kk.ff.......",
                "...................",
                "...................",
                ".....aa.....aa.....",
                ".....iic.c.cii.....",
                ".....kk.....ff.....",
                "...................",
                "...................",
                "...aa.........aa...",
                "..diic.......ciid..",
                "...kk.........ff...",
                "...................",
                "...................",
                ".....aa.....aa.....",
                ".....iic.c.cii.....",
                ".....kk.....ff.....",
                "...................",
                "...................",
                ".......aa.aa.......",
                ".......iidii.......",
                ".......kk.ff.......",
                "..................."
            ],
            [
                "...................",
                "........iii........",
                "........iii........",
                "........iii........",
                "...................",
                "...................",
                "......aa...aa......",
                "......iiedeii......",
                "......kk...ff......",
                "...................",
                "...................",
                "....aa.......aa....",
                "....iie.....eii....",
                "....kk.......ff....",
                "...................",
                "...................",
                "......aa...aa......",
                "......iiedeii......",
                "......kk...ff......",
                "...................",
                "...................",
                "........iii........",
                "........iii........",
                "........iii........",
                "..................."
            ],
            [
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                ".......aa.aa.......",
                ".......iidii.......",
                ".......kk.ff.......",
                "...................",
                "...................",
                ".....aa.....aa.....",
                ".....iic.c.cii.....",
                ".....kk.....ff.....",
                "...................",
                "...................",
                ".......aa.aa.......",
                ".......iidii.......",
                ".......kk.ff.......",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "..................."
            ],
            [
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "........iii........",
                "........iii........",
                "........iii........",
                "...................",
                "...................",
                "......aa...aa......",
                "......iiedeii......",
                "......kk...ff......",
                "...................",
                "...................",
                "........iii........",
                "........iii........",
                "........iii........",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "..................."
            ],
            [
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                ".......aa.aa.......",
                ".......iidii.......",
                ".......kk.ff.......",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "..................."
            ],
            [
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "........iii........",
                "........iii........",
                "........iii........",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "...................",
                "..................."
            ]
        ]
    }
]

    function makeFactoryControllerUI(titleText, catalystLabel, catalystTrait, hasSource, hasSampleSlot) {
        var catPrefix = catalystTrait ? catalystTrait.uiId() : null
        var root = new $UIElement()
        root.setId('m23_factory_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var tab = new $UIElement()
        tab.setId('cmnh_title_tab')
        tab.lss('position', 'absolute', $StyleOrigin.INLINE)
        tab.lss('left', '16', $StyleOrigin.INLINE)
        tab.lss('top', '-14', $StyleOrigin.INLINE)
        tab.lss('width', '152', $StyleOrigin.INLINE)
        tab.lss('height', '17', $StyleOrigin.INLINE)
        tab.lss('padding-top', '3', $StyleOrigin.INLINE)
        tab.lss('padding-bottom', '2', $StyleOrigin.INLINE)
        tab.lss('padding-left', '6', $StyleOrigin.INLINE)
        tab.lss('padding-right', '6', $StyleOrigin.INLINE)
        tab.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        tab.lss('align-items', 'center', $StyleOrigin.INLINE)
        tab.lss('justify-content', 'center', $StyleOrigin.INLINE)
        tab.lss('gap', '4', $StyleOrigin.INLINE)
        tab.style(function (s) { s.backgroundTexture(GTL_TITLE_BAR_BG) })

        var icon = new $UIElement()
        icon.setId('cmnh_title_icon')
        icon.layout(function (l) { l.width(11).height(11) })
        icon.lss('flex-shrink', '0', $StyleOrigin.INLINE)
        tab.addChild(icon)

        var title = new $Label()
        title.setId('@machine_name')
        title.layout(function (l) { l.height(11) })
        title.textStyle(function (s) {
            s.adaptiveWidth(true)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        title.setText($Component.literal(titleText))
        tab.addChild(title)
        root.addChild(tab)

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(172).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(164).paddingAll(5).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var statusLbl = new $Label()
        statusLbl.setId('space_status')
        statusLbl.layout(function (l) { l.width(154).height(11) })
        statusLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        statusLbl.setText($Component.literal('§c● 结构未成型'))
        display.addChild(statusLbl)

        var workRow = new $UIElement()
        workRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        workRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        workRow.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        workRow.layout(function (l) { l.width(154).gapAll(6) })

        var progWidth = hasSampleSlot ? 114 : 154
        if (hasSampleSlot && catPrefix) {
            var catCol = new $UIElement()
            catCol.lss('align-items', 'center', $StyleOrigin.INLINE)
            catCol.layout(function (l) { l.width(34).gapAll(1) })
            var catLbl = new $Label()
            catLbl.layout(function (l) { l.width(34).height(10) })
            catLbl.textStyle(function (s) {
                s.textAlignHorizontal($Horizontal.CENTER)
                s.textAlignVertical($Vertical.CENTER)
            })
            catLbl.setText($Component.literal(catalystLabel))
            catCol.addChild(catLbl)
            var catSlot = new $ItemSlot()
            catSlot.setId(catPrefix + '_0')
            catCol.addChild(catSlot)
            workRow.addChild(catCol)
        }

        var progCol = new $UIElement()
        progCol.layout(function (l) { l.width(progWidth).gapAll(2) })
        if (!hasSampleSlot) {
            var feedHint = new $Label()
            feedHint.layout(function (l) { l.width(154).height(10) })
            feedHint.textStyle(function (s) {
                s.adaptiveWidth(false)
                s.textAlignHorizontal($Horizontal.LEFT)
                s.textAlignVertical($Vertical.CENTER)
            })
            feedHint.setText($Component.literal('§7投料：从物品输入仓放入'))
            progCol.addChild(feedHint)
        }
        var progLbl = new $Label()
        progLbl.setId('lbl_space_progress')
        progLbl.layout(function (l) { l.width(progWidth).height(10) })
        progLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        progLbl.setText($Component.literal('§b进度 §f0%'))
        progCol.addChild(progLbl)

        var progBar = new $ProgressBar()
        progBar.setId('bar_space_progress')
        progBar.barContainer(function (c) {
            c.style(function (s) { s.background(BAR_FRAME_BG) })
            c.layout(function (l) { l.paddingAll(0) })
            c.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        })
        progBar.bar(function (c) {
            c.layout(function (l) { l.paddingAll(0) })
            c.style(function (s) { s.background(PROGRESS_BAR_XP) })
        })
        progBar.setRange(0, 1)
        progBar.setProgress(0)
        progBar.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        progBar.layout(function (l) { l.width(progWidth).height(7) })
        progCol.addChild(progBar)
        workRow.addChild(progCol)
        display.addChild(workRow)

        var sep = new $UIElement()
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        var feWrap = new $UIElement()
        feWrap.layout(function (l) { l.width(154).gapAll(1) })
        var feLbl = new $Label()
        feLbl.setId('lbl_space_energy')
        feLbl.layout(function (l) { l.width(154).height(10) })
        feLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        feLbl.setText($Component.literal('§a电 §f0§7/0 §70 FE/t'))
        feWrap.addChild(feLbl)

        var feBar = new $ProgressBar()
        feBar.setId('bar_space_energy')
        feBar.barContainer(function (c) {
            c.style(function (s) { s.background(BAR_FRAME_BG) })
            c.layout(function (l) { l.paddingAll(0) })
            c.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        })
        feBar.bar(function (c) {
            c.layout(function (l) { l.paddingAll(0) })
            c.style(function (s) { s.background(ENERGY_BAR_XP) })
        })
        feBar.setRange(0, 1)
        feBar.setProgress(0)
        feBar.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        feBar.layout(function (l) { l.width(154).height(7) })
        feWrap.addChild(feBar)
        display.addChild(feWrap)

        if (hasSource) {
            var srcWrap = new $UIElement()
            srcWrap.layout(function (l) { l.width(154).gapAll(1) })
            var srcLbl = new $Label()
            srcLbl.setId('lbl_space_source')
            srcLbl.setText($Component.literal('§d魔源 §f0 §7/ 0'))
            srcWrap.addChild(srcLbl)

            var srcBar = new $ProgressBar()
            srcBar.setId('bar_space_source')
            srcBar.barContainer(function (c) {
                c.style(function (s) { s.background(BAR_FRAME_BG) })
                c.layout(function (l) { l.paddingAll(0) })
                c.lss('overflow', 'hidden', $StyleOrigin.INLINE)
            })
            srcBar.bar(function (c) {
                c.layout(function (l) { l.paddingAll(0) })
                c.style(function (s) { s.background(SOURCE_BAR_XP) })
            })
            srcBar.setRange(0, 1)
            srcBar.setProgress(0)
            srcBar.label(function (l) {
                l.setText($Component.literal(''))
                l.lss('display', 'none', $StyleOrigin.INLINE)
            })
            srcBar.layout(function (l) { l.width(154).height(6) })
            srcWrap.addChild(srcBar)
            display.addChild(srcWrap)
        }

        bezel.addChild(display)
        root.addChild(bezel)

        var invCard = new $UIElement()
        invCard.setId('cmnh_inv_card')
        invCard.lss('align-items', 'center', $StyleOrigin.INLINE)
        invCard.layout(function (l) { l.width(172).paddingAll(0) })
        invCard.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        invCard.addChild(new $InventorySlots())
        root.addChild(invCard)

        return $UITemplate.of(root)
    }

    function buildBlueprintPattern(spec) {
        var layers = spec.layers
        var H = layers.length
        var D = layers[0].length
        var W = layers[0][0].length
        var usedChars = {}
        var pat = $FactoryBlockPattern.start()
        for (var z = 0; z < D; z++) {
            var aisle = []
            for (var y = 0; y < H; y++) {
                var srcRow = layers[y][z]
                var outChars = []
                for (var x = 0; x < W; x++) {
                    var c = srcRow.charAt(x)
                    if (c === '.') {
                        outChars.push(' ')
                    } else {
                        outChars.push(c)
                        usedChars[c] = true
                    }
                }
                aisle.push(outChars.join(''))
            }
            pat.aisle(aisle)
        }
        pat.where('C', $Predicates.controller($Mbd2ShapeInfoBridge.strictBlock(spec.id)))
        if (usedChars['A']) {
            pat.where('A', $Predicates.air())
        }
        if (usedChars['P']) {
            var padBlocks = []
            var padTags = []
            var rawAllow = spec.pad.allow || []
            for (var ai = 0; ai < rawAllow.length; ai++) {
                var aid = rawAllow[ai]
                if (spec.limitedPadBlock && aid === spec.limitedPadBlock) continue
                if (aid.charAt(0) === '#') padTags.push(aid)
                else padBlocks.push(aid)
            }
            var pExtra = spec.padExtra || []
            for (var ei = 0; ei < pExtra.length; ei++) {
                var eid = pExtra[ei]
                if (eid.charAt(0) === '#') padTags.push(eid)
                else padBlocks.push(eid)
            }
            pat.where('P', $Mbd2ShapeInfoBridge.padPredicate(
                spec.pad.shell,
                padBlocks,
                padTags,
                spec.limitedPadBlock || null,
                spec.limitedPadMax || 0
            ))
        }
        var palKeys = Object.keys(spec.palette)
        for (var j = 0; j < palKeys.length; j++) {
            var sym = palKeys[j]
            if (sym === 'C' || sym === 'P' || sym === 'A') continue
            if (!usedChars[sym]) continue
            var extra = spec.symbolVariants ? spec.symbolVariants[sym] : null
            if (extra && extra.length > 0) {
                var vBlocks = []
                var vTags = []
                for (var vi = 0; vi < extra.length; vi++) {
                    var vid = extra[vi]
                    if (vid.charAt(0) === '#') vTags.push(vid)
                    else vBlocks.push(vid)
                }
                pat.where(sym, $Mbd2ShapeInfoBridge.matchWithDisplay(spec.palette[sym], vBlocks, vTags))
            } else {
                pat.where(sym, $Mbd2ShapeInfoBridge.strictBlock(spec.palette[sym]))
            }
        }
        return pat.build()
    }

    function registerFactoryMultiblock(spec) {
        var ctrlId = rl(spec.id)
        var idleModelRl = rl(spec.modelId)
        var activeModelRl = rl(spec.activeModelId)
        var activeLight = spec.activeLight || 10
        var aisleCount = spec.layers[0].length

        var rootState = $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(idleModelRl) })
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working
                            .renderer(function () { return new $IModelRenderer(activeModelRl) })
                            .lightLevel($Integer.valueOf(activeLight))
                            .child('waiting')
                    })
                    .child('waiting')
                    .child('suspend')
            })
            .build()

        var hasSampleSlot = !!spec.hasSampleSlot
        var catalystTrait = null
        if (hasSampleSlot) {
            catalystTrait = new $ItemSlotTraitDef()
            catalystTrait.setName('catalyst_slot')
            catalystTrait.setSlotSize(1)
            catalystTrait.setSlotLimit(1)
            catalystTrait.setDropItems(true)
            catalystTrait.setGuiIO($IO.BOTH)
            catalystTrait.setRecipeHandlerIO($IO.NONE)
            catalystTrait.getCapabilityIO().setAllIO($IO.NONE)
        }

        var uiTpl = makeFactoryControllerUI(spec.title, spec.catalystLabel, catalystTrait, spec.hasSource, hasSampleSlot)
        var def = $MultiblockMachineDefinition.builder()
            .id(ctrlId)
            .rootState(rootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(spec.tooltips)).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(uiTpl)
                    .build()
                if (catalystTrait != null) {
                    settings.addTraitDefinition(catalystTrait)
                }
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                .enable(false)
                .recipeType(ctrlId)
                .build())
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
            })
            .build()

        var cachedPattern = null
        function getPattern() {
            if (cachedPattern != null) return cachedPattern
            cachedPattern = buildBlueprintPattern(spec)
            return cachedPattern
        }
        def.blockPatternFactory(getPattern)
        def.shapeInfoFactory($Mbd2ShapeInfoBridge.singlePreviewFactory(getPattern, aisleCount))
        $MBDRegistries.MACHINE_DEFINITIONS.register(ctrlId, def)
        return def
    }

    function makeJeiCleanArrowBar(w, h) {
        var prog = new $ProgressBar()
        prog.setId('@progress_bar')
        prog.layout(function (l) { l.width(w).height(h) })
        prog.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        prog.barContainer(function (c) {
            c.layout(function (l) { l.paddingAll(0) })
            c.style(function (s) { s.background($MBDSprites.ARROW_BG) })
        })
        prog.bar(function (c) {
            c.style(function (s) { s.background($IGuiTexture.EMPTY) })
            c.lss('overflow', 'hidden', $StyleOrigin.INLINE)
            var fill = new $UIElement()
            fill.layout(function (l) { l.width(w).height(h) })
            fill.lss('flex-shrink', '0', $StyleOrigin.INLINE)
            fill.style(function (s) { s.background($MBDSprites.ARROW_BAR) })
            c.addChild(fill)
        })
        return prog
    }

    function makeCenteredJeiLabel(id, text, w, h) {
        var lbl = new $Label()
        if (id) lbl.setId(id)
        lbl.layout(function (l) { l.width(w).height(h || 10) })
        lbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        lbl.setText($Component.literal(text))
        return lbl
    }

    function lockJeiFluidSlot(flSlot) {
        flSlot.layout(function (l) { l.width(18).height(18) })
        flSlot.lss('width', '18', $StyleOrigin.INLINE)
        flSlot.lss('height', '18', $StyleOrigin.INLINE)
        flSlot.lss('min-width', '18', $StyleOrigin.INLINE)
        flSlot.lss('max-width', '18', $StyleOrigin.INLINE)
        flSlot.lss('min-height', '18', $StyleOrigin.INLINE)
        flSlot.lss('max-height', '18', $StyleOrigin.INLINE)
        flSlot.lss('flex-shrink', '0', $StyleOrigin.INLINE)
        return flSlot
    }

    function makeJeiThinBarBlock(wrapId, barId, labelId, fillTex, defaultText, barWidth) {
        var w = barWidth || 170
        var wrap = new $UIElement()
        wrap.setId(wrapId)
        wrap.layout(function (l) { l.width(w).gapAll(1) })

        var lbl = new $Label()
        lbl.setId(labelId)
        lbl.layout(function (l) { l.width(w).height(9) })
        lbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        lbl.setText($Component.literal(defaultText))
        wrap.addChild(lbl)

        var bar = new $ProgressBar()
        bar.setId(barId)
        bar.barContainer(function (c) {
            c.style(function (s) { s.background(BAR_FRAME_BG) })
            c.layout(function (l) { l.paddingAll(0) })
            c.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        })
        bar.bar(function (c) {
            c.layout(function (l) { l.paddingAll(0) })
            c.style(function (s) { s.background(fillTex) })
        })
        bar.setRange(0, 1)
        bar.setProgress(1)
        bar.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        bar.layout(function (l) { l.width(w).height(7) })
        wrap.addChild(bar)
        return wrap
    }

    function makeFactoryJeiRecipeUI(opts) {
        var h = opts.height || 84
        var hasCatalyst = !!opts.hasCatalyst
        var hasFluid = !!opts.hasFluid
        var hasSource = !!opts.hasSource
        var hasNote = !!opts.hasNote
        var inCols = opts.inCols || 2
        var inRows = opts.inRows || 1
        var outCols = opts.outCols || 1
        var rowGap = opts.rowGap || 4
        var inColW = Math.max(24, inCols * 18 + Math.max(0, inCols - 1))
        var outColW = Math.max(34, outCols * 18 + Math.max(0, outCols - 1))

        var root = new $UIElement()
        root.setId('recipe_ui')
        root.layout(function (l) { l.width(194).height(h).paddingAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(186).height(h - 8).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(178).height(h - 16).paddingAll(4).gapAll(2) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var demoPanel = new $UIElement()
        demoPanel.setId('altar_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.lss('justify-content', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(170).paddingAll(0).gapAll(rowGap) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        if (hasCatalyst) {
            var catCol = new $UIElement()
            catCol.setId('space_catalyst_col')
            catCol.lss('align-items', 'center', $StyleOrigin.INLINE)
            catCol.layout(function (l) { l.width(24).gapAll(1) })
            catCol.addChild(makeCenteredJeiLabel('lbl_jei_catalyst', opts.catalystTitle || '§6留样', 24, 10))
            var catSlot = $ItemRecipeCap.CAP.createXEITemplate()
            catSlot.setId('@item_import_0')
            catCol.addChild(catSlot)
            demoPanel.addChild(catCol)
        }

        var inCol = new $UIElement()
        inCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        inCol.layout(function (l) { l.width(inColW).gapAll(1) })
        inCol.addChild(makeCenteredJeiLabel('lbl_jei_in_title', '§7原料', inColW, 10))

        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(1) })
        var baseIdx = hasCatalyst ? 1 : 0
        for (var r = 0; r < inRows; r++) {
            var rBox = new $UIElement()
            rBox.setId('space_in_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < inCols; c++) {
                var idx = baseIdx + r * inCols + c
                var sIn = $ItemRecipeCap.CAP.createXEITemplate()
                sIn.setId('@item_import_' + idx)
                rBox.addChild(sIn)
            }
            inGrid.addChild(rBox)
        }
        inCol.addChild(inGrid)
        demoPanel.addChild(inCol)

        if (hasFluid) {
            var flCol = new $UIElement()
            flCol.setId('space_fluid_col')
            flCol.lss('align-items', 'center', $StyleOrigin.INLINE)
            flCol.layout(function (l) { l.width(22).gapAll(1) })
            flCol.addChild(makeCenteredJeiLabel('lbl_jei_fluid_title', '§b流体', 22, 10))
            var flSlot = lockJeiFluidSlot($FluidRecipeCap.CAP.createXEITemplate())
            flSlot.setId('@fluid_import_0')
            flCol.addChild(flSlot)
            demoPanel.addChild(flCol)
        }

        var arrowCol = new $UIElement()
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(18) })
        arrowCol.addChild(makeJeiCleanArrowBar(18, 14))
        demoPanel.addChild(arrowCol)

        var outCol = new $UIElement()
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(outColW).gapAll(1) })
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_out_title', '§a产物', outColW, 10))
        var outRow = new $UIElement()
        outRow.setId('space_out_row')
        outRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        outRow.layout(function (l) { l.gapAll(1) })
        for (var o = 0; o < outCols; o++) {
            var sOut = $ItemRecipeCap.CAP.createXEITemplate()
            sOut.setId('@item_export_' + o)
            outRow.addChild(sOut)
        }
        outCol.addChild(outRow)
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_time', '§78.0s', outColW, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        if (hasNote) {
            display.addChild(makeCenteredJeiLabel('lbl_jei_note', opts.defaultNote || '', 170, 10))
        }

        display.addChild(makeJeiThinBarBlock('wrap_jei_energy', 'bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f0 §7FE/t', 170))
        if (hasSource) {
            display.addChild(makeJeiThinBarBlock('wrap_jei_source', 'bar_jei_source', 'lbl_jei_source', SOURCE_BAR_XP, '§d魔源 §f0 §7Source', 170))
        }

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    MBDRegistryEvents.recipeType(function (event) {
        // D1 遗物勘验台：1行输入 + note(10) + 1条能量 = 40 + 2 + 10 + 2 + 17 = 71 <= 96 - 24 = 72
        var d1Rt = event.createRecipeType(rl('cmnh:relic_appraisal_table'))
        d1Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 96, hasCatalyst: false, hasFluid: false, hasSource: false, hasNote: true,
            defaultNote: '§7主副词条水晶互换', inCols: 3, inRows: 1, outCols: 1, rowGap: 4
        }))
        d1Rt.setUiSize($Size.of(194, 96))

        // L3 黄桃预制间：1行输入 + 1条能量 = 40 + 2 + 17 = 59 <= 84 - 24 = 60
        var l3Rt = event.createRecipeType(rl('cmnh:peach_prefab_workshop'))
        l3Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 84, hasCatalyst: false, hasFluid: true, hasSource: false, hasNote: false,
            inCols: 2, inRows: 1, outCols: 3, rowGap: 3
        }))
        l3Rt.setUiSize($Size.of(194, 84))

        // T1 重油压板车间：1行输入 + 1条能量 = 40 + 2 + 17 = 59 <= 84 - 24 = 60
        var t1Rt = event.createRecipeType(rl('cmnh:heavy_oil_press'))
        t1Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 84, hasCatalyst: true, catalystTitle: '§6留样', hasFluid: true, hasSource: false, hasNote: false,
            inCols: 1, inRows: 1, outCols: 2, rowGap: 4
        }))
        t1Rt.setUiSize($Size.of(194, 84))

        // L5 书龙制版房：1行3列输入(24+56+22+18+34+16=170) + 2条能量 = 40 + 2 + 17 + 2 + 17 = 78 <= 104 - 24 = 80
        var l5Rt = event.createRecipeType(rl('cmnh:bookwyrm_print_house'))
        l5Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 104, hasCatalyst: true, catalystTitle: '§6留样', hasFluid: true, hasSource: true, hasNote: false,
            inCols: 3, inRows: 1, outCols: 1, rowGap: 4
        }))
        l5Rt.setUiSize($Size.of(194, 104))

        // W2 万魂熔铸祭坛：1行输入 + 2条能量 = 40 + 2 + 17 + 2 + 17 = 78 <= 104 - 24 = 80
        var w2Rt = event.createRecipeType(rl('cmnh:spirit_casting_altar'))
        w2Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 104, hasCatalyst: true, catalystTitle: '§6留样', hasFluid: false, hasSource: true, hasNote: false,
            inCols: 3, inRows: 1, outCols: 1, rowGap: 4
        }))
        w2Rt.setUiSize($Size.of(194, 104))

        // D2 磁轨精工坊：2行输入(48) + 1条能量(17) + gap(2) = 67 <= 96 - 24 = 72
        var d2Rt = event.createRecipeType(rl('cmnh:magnetic_precision_works'))
        d2Rt.setUiTemplate(makeFactoryJeiRecipeUI({
            height: 96, hasCatalyst: true, catalystTitle: '§6留样', hasFluid: true, hasSource: false, hasNote: false,
            inCols: 2, inRows: 2, outCols: 1, rowGap: 4
        }))
        d2Rt.setUiSize($Size.of(194, 96))
    })

    MBDRegistryEvents.machine(function () {
        for (var i = 0; i < M23_MACHINES.length; i++) {
            registerFactoryMultiblock(M23_MACHINES[i])
        }
    })
})()
