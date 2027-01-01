// ============================================================================
// CMNH v0.2.0 M2.4 W4 星界魔力聚合塔结构注册（cmnh:astral_mana_tower, 17×33×17）
//   结构校验、JEI 3D 预览、mbd2:mbd_gadgets 一键建造与四朝向旋转均由蓝图表
//   W4_SPEC 统一生成，仓口垫展示与匹配分离；后台由 SpaceMultiblockEngine + W4ProductionLedger 驱动。
// ============================================================================

(function () {
    var $ConcurrentHashMap = Java.loadClass('java.util.concurrent.ConcurrentHashMap')
    var $ArrayList = Java.loadClass('java.util.ArrayList')
    var $Integer = Java.loadClass('java.lang.Integer')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $Mbd2ShapeInfoBridge = Java.loadClass('com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge')

    var $MBDRegistries = Java.loadClass('com.lowdragmc.mbd2.api.registry.MBDRegistries')
    var $FactoryBlockPattern = Java.loadClass('com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern')
    var $Predicates = Java.loadClass('com.lowdragmc.mbd2.api.pattern.Predicates')

    var $MultiblockMachineDefinition = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition')
    var $ConfigBlockProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigBlockProperties')
    var $ConfigItemProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigItemProperties')
    var $ConfigMachineSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMachineSettings')
    var $ConfigRecipeLogicSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings')
    var $ConfigMultiblockSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMultiblockSettings')
    var $MachineState = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.MachineState')
    var $ItemRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability')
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
    var $InventorySlots = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots')
    var $StyleOrigin = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin')

    global.CMNH_M24_HOOKS = new $ConcurrentHashMap()

    var BAR_FRAME_BG = new $ColorRectTexture(0xCC0A0E12 | 0)
    var AUTH_BTN_BG = new $ColorRectTexture(0xCC1E3A5F | 0)
    var GTL_CHASSIS_BG = $SpriteTexture.of('ldlib2:textures/gui/background.png').setBorder(4)
    var GTL_BEZEL_BG = $SpriteTexture.of('ldlib2:textures/gui/background_inverse.png').setBorder(4)
    var GTL_TITLE_BAR_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_title_bar.png').setBorder(4)
    var GTL_DISPLAY_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_display.png').setBorder(0)
    var GTL_DISPLAY_SEP = new $ColorRectTexture(0x444A5D68 | 0)
    var ENERGY_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/energy_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)
    var PROGRESS_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/mana_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)
    var SOURCE_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/source_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)
    var MANA_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/mana_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)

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

    var W4_SPEC = {
    "modelId": "cmnh:block/astral_mana_tower",
    "activeModelId": "cmnh:block/astral_mana_tower_active",
    "title": "星界魔力聚合塔",
    "activeLight": 14,
    "tooltips": [
        "§b17×33×17 星界魔力聚合塔核心§r",
        "§7汇聚魔力、魔源与极压电力，驱动高阶三能浓缩产线§r"
    ],
    "code": "W4",
    "id": "cmnh:astral_mana_tower",
    "size": [
        17,
        33,
        17
    ],
    "controller": [
        8,
        0,
        16
    ],
    "palette": {
        "a": "create:brass_block",
        "b": "ars_nouveau:smooth_gilded_sourcestone_mosaic",
        "c": "ars_nouveau:source_gem_block",
        "d": "botania:polished_livingrock",
        "e": "botania:livingrock_bricks",
        "f": "botania:chiseled_livingrock_bricks",
        "g": "botania:mana_quartz_bricks",
        "h": "botania:sunny_quartz_bricks",
        "i": "create:polished_cut_veridium",
        "j": "create:polished_cut_ochrum",
        "C": "cmnh:astral_mana_tower",
        "P": "botania:livingrock_bricks"
    },
    "pad": {
        "shell": "botania:livingrock_bricks",
        "display": [
            "botania:livingrock_bricks"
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
            "cmnh:energy_input_hatch",
            "cmnh:mv_energy_input_hatch",
            "cmnh:hv_energy_input_hatch",
            "cmnh:ev_energy_input_hatch",
            "cmnh:source_input_hatch",
            "cmnh:mv_source_input_hatch",
            "cmnh:hv_source_input_hatch",
            "cmnh:ev_source_input_hatch",
            "cmnh:mana_input_hatch",
            "cmnh:mv_mana_input_hatch",
            "cmnh:hv_mana_input_hatch",
            "cmnh:ev_mana_input_hatch",
            "cmnh:input_assembly",
            "cmnh:mv_input_assembly",
            "cmnh:hv_input_assembly",
            "cmnh:ev_input_assembly"
        ]
    },
    "layers": [
        [
            "......PPPPP......",
            "....PPdiiidPP....",
            "...PdiiiiiiidP...",
            "..PiidddddddiiP..",
            ".PdidddddddddidP.",
            ".PidddddddddddiP.",
            "PdidddddddddddidP",
            "PiidddddddddddiiP",
            "PiidddddddddddiiP",
            "PiidddddddddddiiP",
            "PdidddddddddddidP",
            ".PidddddddddddiP.",
            ".PdidddddddddidP.",
            "..PiidddddddiiP..",
            "...PdiiiiiiidP...",
            "....PPdiiidPP....",
            "......PPCPP......"
        ],
        [
            ".................",
            ".................",
            "...e.eeeeeee.e...",
            "..edebbbbbbbede..",
            "...ebbeeeeebbe...",
            "..ebbeeeeeeebbe..",
            "..ebeeeeeeeeebe..",
            "..ebeeeeeeeeebe..",
            "..ebeeeeeeeeebe..",
            "..ebeeeeeeeeebe..",
            "..ebeeeeeeeeebe..",
            "..ebbeeeeeeebbe..",
            "...ebbeeeeebbe...",
            "..edebbbbbbbede..",
            "...e.eeeeeee.e...",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            "...d....i....d...",
            "..ddd...i...ddd..",
            "...d..ddidd..d...",
            ".....dddiddd.....",
            "....ddddidddd....",
            "....ddddddddd....",
            "..iiiiidddiiiii..",
            "....ddddddddd....",
            "....ddddidddd....",
            ".....dddiddd.....",
            "...d..ddidd..d...",
            "..ddd...i...ddd..",
            "...d....i....d...",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            "...e.........e...",
            "..ebe.......ebe..",
            "...e...fff...e...",
            "......fffff......",
            ".....f.iii.f.....",
            "....ffiiiiiff....",
            "....ffiiciiff....",
            "....ffiiiiiff....",
            ".....f.iii.f.....",
            "......fffff......",
            "...e...fff...e...",
            "..ebe.......ebe..",
            "...e.........e...",
            ".................",
            "................."
        ],
        [
            ".......jjj.......",
            "....jajibijaj....",
            "...dja.....ajd...",
            "..ddd.......ddd..",
            ".jjd.........djj.",
            ".aa.....i.....aa.",
            ".j....bbbbb....j.",
            "ji....b...b....ij",
            "jb...ib.A.bi...bj",
            "ji....b...b....ij",
            ".j....bbbbb....j.",
            ".aa.....i.....aa.",
            ".jjd.........djj.",
            "..ddd.......ddd..",
            "...dja.....ajd...",
            "....jajibijaj....",
            ".......jjj......."
        ],
        [
            ".................",
            "........g........",
            "...i.........i...",
            "..id.........di..",
            "......ddddd......",
            ".....dd.g.dd.....",
            "....dd.....dd....",
            "....d.......d....",
            ".g..dg..A..gd..g.",
            "....d.......d....",
            "....dd.....dd....",
            ".....dd.g.dd.....",
            "......ddddd......",
            "..id.........di..",
            "...i.........i...",
            "........g........",
            "................."
        ],
        [
            ".................",
            ".................",
            "...i.........i...",
            "..ibd.......dbi..",
            "...d.........d...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...d.........d...",
            "..ibd.......dbi..",
            "...i.........i...",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "...ii.......ii...",
            "...id.......di...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...id.......di...",
            "...ii.......ii...",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....g.......g....",
            "...gd.......dg...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...gd.......dg...",
            "....g.......g....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....i.......i....",
            "...id.......di...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...id.......di...",
            "....i.......i....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....i.......i....",
            "...idi.....idi...",
            "....db.....bd....",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            "....db.....bd....",
            "...idi.....idi...",
            "....i.......i....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            "........j........",
            ".....ajibija.....",
            "...jij.....jij...",
            "...ib.......bi...",
            "..aj.A.....A.ja..",
            "..j...A...A...j..",
            "..i...........i..",
            ".jb.....A.....bj.",
            "..i...........i..",
            "..j...A...A...j..",
            "..aj.A.....A.ja..",
            "...ib.......bi...",
            "...jij.....jij...",
            ".....ajibija.....",
            "........j........",
            "................."
        ],
        [
            ".................",
            ".................",
            "........g........",
            "....gd.....dg....",
            "...gddiiiiiddg...",
            "...ddii...iidd...",
            "....iiAAAAAii....",
            "....i.AAAAA.i....",
            "..g.i.AAAAA.i.g..",
            "....i.AAAAA.i....",
            "....iiAAAAAii....",
            "...ddii...iidd...",
            "...gddiiiiiddg...",
            "....gd.....dg....",
            "........g........",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".....d.....d.....",
            "....ij.....ji....",
            "...id.......di...",
            "..dj...AAA...jd..",
            "......AAAAA......",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            "......AAAAA......",
            "..dj...AAA...jd..",
            "...id.......di...",
            "....ij.....ji....",
            ".....d.....d.....",
            ".................",
            "................."
        ],
        [
            ".................",
            ".....d.....d.....",
            ".....a.....a.....",
            "....i.......i....",
            "...id.......di...",
            ".da...AAAAA...ad.",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".da...AAAAA...ad.",
            "...id.......di...",
            "....i.......i....",
            ".....a.....a.....",
            ".....d.....d.....",
            "................."
        ],
        [
            ".................",
            ".....d.....d.....",
            ".....a.....a.....",
            "....i.......i....",
            "...id.......di...",
            ".da...AAAAA...ad.",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".da...AAAAA...ad.",
            "...id.......di...",
            "....i.......i....",
            ".....a.....a.....",
            ".....d.....d.....",
            "................."
        ],
        [
            ".................",
            ".....d.....d.....",
            ".....a.....a.....",
            "....g.......g....",
            "...gd.......dg...",
            ".da...AAAAA...ad.",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".da...AAAAA...ad.",
            "...gd.......dg...",
            "....g.......g....",
            ".....a.....a.....",
            ".....d.....d.....",
            "................."
        ],
        [
            ".................",
            ".................",
            ".....d.....d.....",
            "....ij.....ji....",
            "...id.......di...",
            "..dj...AAA...jd..",
            "......AAAAA......",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            ".....AAAAAAA.....",
            "......AAAAA......",
            "..dj...AAA...jd..",
            "...id.......di...",
            "....ij.....ji....",
            ".....d.....d.....",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....id.....di....",
            "...iddiiiiiddi...",
            "...ddii...iidd...",
            "....ii.AAA.ii....",
            "....i.AAAAA.i....",
            "....i.AAAAA.i....",
            "....i.AAAAA.i....",
            "....ii.AAA.ii....",
            "...ddii...iidd...",
            "...iddiiiiiddi...",
            "....id.....di....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            "........j........",
            ".....ajibija.....",
            "...jij.....jij...",
            "...ib.......bi...",
            "..aj.........ja..",
            "..j...........j..",
            "..i...........i..",
            ".jb.....A.....bj.",
            "..i...........i..",
            "..j...........j..",
            "..aj.........ja..",
            "...ib.......bi...",
            "...jij.....jij...",
            ".....ajibija.....",
            "........j........",
            "................."
        ],
        [
            ".................",
            ".................",
            "........g........",
            "....g.......g....",
            "...gdd.....ddg...",
            "....d.......d....",
            ".................",
            ".................",
            "..g.....A.....g..",
            ".................",
            ".................",
            "....d.......d....",
            "...gdd.....ddg...",
            "....g.......g....",
            "........g........",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....i.......i....",
            "...id.......di...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...id.......di...",
            "....i.......i....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....i.......i....",
            "...id.......di...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...id.......di...",
            "....i.......i....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "....i.......i....",
            "...id.......di...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...id.......di...",
            "....i.......i....",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            "...g.........g...",
            "..gbi.......ibg..",
            "...ii.......ii...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...ii.......ii...",
            "..gbi.......ibg..",
            "...g.........g...",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            "...i.........i...",
            "..ide.......edi..",
            "...e.........e...",
            ".................",
            ".................",
            ".................",
            "........A........",
            ".................",
            ".................",
            ".................",
            "...e.........e...",
            "..ide.......edi..",
            "...i.........i...",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            "...i.........i...",
            "..idi..ddd..idi..",
            "....bdddddddb....",
            "....dd..g..dd....",
            "....d.......d....",
            "...dd.......dd...",
            "...ddg..A..gdd...",
            "...dd.......dd...",
            "....d.......d....",
            "....dd..g..dd....",
            "....bdddddddb....",
            "..idi..ddd..idi..",
            "...i.........i...",
            ".................",
            "................."
        ],
        [
            ".......jjj.......",
            "....jajibijaj....",
            "..jija.....ajij..",
            "..ib.........bi..",
            ".jj...........jj.",
            ".aa...........aa.",
            ".j.............j.",
            "ji.............ij",
            "jb......A......bj",
            "ji.............ij",
            ".j.............j.",
            ".aa...........aa.",
            ".jj...........jj.",
            "..ib.........bi..",
            "..jija.....ajij..",
            "....jajibijaj....",
            ".......jjj......."
        ],
        [
            ".................",
            "........g........",
            "...d.........d...",
            "..ddd.......ddd..",
            "...d.........d...",
            ".................",
            ".................",
            ".................",
            ".g......A......g.",
            ".................",
            ".................",
            ".................",
            "...d.........d...",
            "..ddd.......ddd..",
            "...d.........d...",
            "........g........",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            "...ii..ddd..ii...",
            "...ihdddddddhi...",
            "....dd.....dd....",
            "....d.......d....",
            "...dd.......dd...",
            "...dd...A...dd...",
            "...dd.......dd...",
            "....d.......d....",
            "....dd.....dd....",
            "...ihdddddddhi...",
            "...ii..ddd..ii...",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            ".................",
            "....b.......b....",
            ".....hd...dh.....",
            "......i...i......",
            ".................",
            "........A........",
            ".................",
            "......i...i......",
            ".....hd...dh.....",
            "....b.......b....",
            ".................",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            ".................",
            "....d.......d....",
            ".................",
            "......hd.dh......",
            ".......i.i.......",
            "........A........",
            ".......i.i.......",
            "......hd.dh......",
            ".................",
            "....d.......d....",
            ".................",
            ".................",
            ".................",
            "................."
        ],
        [
            ".................",
            ".................",
            ".................",
            ".................",
            ".................",
            ".................",
            ".................",
            ".......hdh.......",
            "........c........",
            ".......hdh.......",
            ".................",
            ".................",
            ".................",
            ".................",
            ".................",
            ".................",
            "................."
        ]
    ]
}

    function makeThinBarBlock(barId, lblId, barTex, defaultText) {
        var wrap = new $UIElement()
        wrap.layout(function (l) { l.width(154).gapAll(1) })
        var lbl = new $Label()
        lbl.setId(lblId)
        lbl.layout(function (l) { l.width(154).height(10) })
        lbl.lss('overflow', 'hidden', $StyleOrigin.INLINE)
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
            c.style(function (s) { s.background(barTex) })
        })
        bar.setRange(0, 1)
        bar.setProgress(0)
        bar.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        bar.layout(function (l) { l.width(154).height(6) })
        wrap.addChild(bar)
        return wrap
    }

    function makeW4ControllerUI(title) {
        var root = new $UIElement()
        root.setId('cmnh_w4_ctrl_ui')
        root.lss('align-items', 'center', $StyleOrigin.INLINE)
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var titleBar = new $UIElement()
        titleBar.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        titleBar.lss('align-items', 'center', $StyleOrigin.INLINE)
        titleBar.lss('justify-content', 'center', $StyleOrigin.INLINE)
        titleBar.layout(function (l) { l.width(172).height(16) })
        titleBar.style(function (s) { s.backgroundTexture(GTL_TITLE_BAR_BG) })
        var titleLbl = new $Label()
        titleLbl.layout(function (l) { l.height(11) })
        titleLbl.textStyle(function (s) {
            s.adaptiveWidth(true)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        titleLbl.setText($Component.literal('§f' + title))
        titleBar.addChild(titleLbl)
        root.addChild(titleBar)

        var bezel = new $UIElement()
        bezel.lss('align-items', 'center', $StyleOrigin.INLINE)
        bezel.layout(function (l) { l.width(172).paddingAll(3) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(166).paddingAll(5).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var statusLbl = new $Label()
        statusLbl.setId('space_status')
        statusLbl.layout(function (l) { l.width(154).height(11) })
        statusLbl.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        statusLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        statusLbl.setText($Component.literal('§c● 结构未成型'))
        display.addChild(statusLbl)

        // Authorization status + click button (no sample slot)
        var authRow = new $UIElement()
        authRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        authRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        authRow.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        authRow.layout(function (l) { l.width(154).height(14).gapAll(4) })

        var ownerLbl = new $Label()
        ownerLbl.setId('lbl_w4_owner')
        ownerLbl.layout(function (l) { l.width(96).height(12) })
        ownerLbl.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        ownerLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        ownerLbl.setText($Component.literal('§7归属 §e未授权'))
        authRow.addChild(ownerLbl)

        var authBtn = new $UIElement()
        authBtn.setId('cmnh_w4_authorize_btn')
        authBtn.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        authBtn.lss('align-items', 'center', $StyleOrigin.INLINE)
        authBtn.lss('justify-content', 'center', $StyleOrigin.INLINE)
        authBtn.layout(function (l) { l.width(54).height(13) })
        authBtn.style(function (s) { s.background(AUTH_BTN_BG) })
        var authBtnLbl = new $Label()
        authBtnLbl.layout(function (l) { l.height(11) })
        authBtnLbl.textStyle(function (s) {
            s.adaptiveWidth(true)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        authBtnLbl.setText($Component.literal('§a授权启动'))
        authBtn.addChild(authBtnLbl)
        authRow.addChild(authBtn)
        display.addChild(authRow)

        var sep = new $UIElement()
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        display.addChild(makeThinBarBlock('bar_space_progress', 'lbl_space_progress', PROGRESS_BAR_XP, '§b进度 §7待机'))
        display.addChild(makeThinBarBlock('bar_space_energy', 'lbl_space_energy', ENERGY_BAR_XP, '§a电 §f0§7/0 §70 FE/t'))
        display.addChild(makeThinBarBlock('bar_space_source', 'lbl_space_source', SOURCE_BAR_XP, '§d魔源 §f0 §7/ 0'))
        display.addChild(makeThinBarBlock('bar_space_mana', 'lbl_space_mana', MANA_BAR_XP, '§b魔力 §f0 §7/ 0'))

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

    function makeW4JeiCleanArrowBar(w, h) {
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

    function makeW4CenteredJeiLabel(id, text, w, h) {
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

    function makeW4JeiThinBarBlock(wrapId, barId, labelId, fillTex, defaultText, barWidth) {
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

    // W4 星界魔力聚合塔：2行输入(48) + note(10) + 3条能量(17*3) + gaps(8) = 117 <= 148 - 24 = 124
    function makeW4JeiRecipeUI() {
        var h = 148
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
        demoPanel.layout(function (l) { l.width(170).paddingAll(0).gapAll(6) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var inCol = new $UIElement()
        inCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        inCol.layout(function (l) { l.width(56).gapAll(1) })
        inCol.addChild(makeW4CenteredJeiLabel('lbl_jei_in_title', '§7原料', 56, 10))

        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(1) })
        for (var r = 0; r < 2; r++) {
            var rBox = new $UIElement()
            rBox.setId('space_in_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < 3; c++) {
                var idx = r * 3 + c
                var sIn = $ItemRecipeCap.CAP.createXEITemplate()
                sIn.setId('@item_import_' + idx)
                rBox.addChild(sIn)
            }
            inGrid.addChild(rBox)
        }
        inCol.addChild(inGrid)
        demoPanel.addChild(inCol)

        var arrowCol = new $UIElement()
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(18) })
        arrowCol.addChild(makeW4JeiCleanArrowBar(18, 14))
        demoPanel.addChild(arrowCol)

        var outCol = new $UIElement()
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(34).gapAll(1) })
        outCol.addChild(makeW4CenteredJeiLabel('lbl_jei_out_title', '§a产物', 34, 10))
        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        outCol.addChild(outSlot)
        outCol.addChild(makeW4CenteredJeiLabel('lbl_jei_time', '§730.0s', 34, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        display.addChild(makeW4CenteredJeiLabel('lbl_jei_note', '§d队员授权实产 · 计入四相归星', 170, 10))

        display.addChild(makeW4JeiThinBarBlock('wrap_jei_energy', 'bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f6.00M §7FE/t · 共 3.60B FE', 170))
        display.addChild(makeW4JeiThinBarBlock('wrap_jei_source', 'bar_jei_source', 'lbl_jei_source', SOURCE_BAR_XP, '§d魔源 §f24.0K §7Source', 170))
        display.addChild(makeW4JeiThinBarBlock('wrap_jei_mana', 'bar_jei_mana', 'lbl_jei_mana', MANA_BAR_XP, '§b魔力 §f480.0K §7Mana', 170))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    MBDRegistryEvents.recipeType(function (event) {
        var w4Rt = event.createRecipeType(rl(W4_SPEC.id))
        w4Rt.setUiTemplate(makeW4JeiRecipeUI())
        w4Rt.setUiSize($Size.of(194, 148))
    })

    MBDRegistryEvents.machine(function () {
        var spec = W4_SPEC
        var ctrlId = rl(spec.id)
        var idleModelRl = rl(spec.modelId)
        var activeModelRl = rl(spec.activeModelId)
        var aisleCount = spec.layers[0].length

        var rootState = $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(idleModelRl) })
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working
                            .renderer(function () { return new $IModelRenderer(activeModelRl) })
                            .lightLevel($Integer.valueOf(spec.activeLight))
                            .child('waiting')
                    })
                    .child('waiting')
                    .child('suspend')
            })
            .build()

        var def = $MultiblockMachineDefinition.builder()
            .id(ctrlId)
            .rootState(rootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(spec.tooltips)).build())
            .machineSettings(function () {
                return $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(makeW4ControllerUI(spec.title))
                    .build()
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
    })
})()
