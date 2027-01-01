// ============================================================================
// CMNH v0.2.0 首批四座星际/恒星 MBD2 多方块结构注册（L1 / L2 / M3 / G1）
//   - cmnh:deep_space_listening_station (15×12×15, 深空监听站, 4,096 FE/t)
//   - cmnh:moon_rabbit_pounding_table   (7×10×7, 月兔捣矿台, 16,384 FE/t)
//   - cmnh:solar_sail_weaving_mill      (13×7×9, 星帆织造厂, 1,000,000 FE/t)
//   - cmnh:starfire_stellar_furnace     (25×21×25, 星火恒星炉, 16,000,000 FE/t)
// 结构校验、JEI 3D 预览、mbd2:mbd_gadgets 一键建造与四朝向旋转均由蓝图表
// SPACE_MACHINES 统一生成，仓口垫展示与匹配分离；后台由 SpaceMultiblockEngine 驱动。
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

    global.CMNH_SPACE_HOOKS = new $ConcurrentHashMap()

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

    function makeSpaceMachineControllerUI(titleText, catalystLabel, catalystTrait) {
        var catPrefix = catalystTrait.uiId()
        var root = new $UIElement()
        root.setId('space_machine_ui')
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

        // 可复用样版/星图/镜片槽 + 批次进度条
        var workRow = new $UIElement()
        workRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        workRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        workRow.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        workRow.layout(function (l) { l.width(154).gapAll(6) })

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

        var progCol = new $UIElement()
        progCol.layout(function (l) { l.width(114).gapAll(2) })
        var progLbl = new $Label()
        progLbl.setId('lbl_space_progress')
        progLbl.layout(function (l) { l.width(114).height(10) })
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
        progBar.layout(function (l) { l.width(114).height(7) })
        progCol.addChild(progBar)
        workRow.addChild(progCol)
        display.addChild(workRow)

        var sep = new $UIElement()
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        // 汇集能源仓 FE 细条
        var feWrap = new $UIElement()
        feWrap.layout(function (l) { l.width(154).gapAll(1) })
        var feLbl = new $Label()
        feLbl.setId('lbl_space_energy')
        feLbl.setText($Component.literal('§a电力 §f0 §7/ 0 FE'))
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

    function registerSpaceMultiblock(opts) {
        var ctrlId = rl(opts.id)
        var idleModelRl = rl(opts.modelId)
        var activeModelRl = rl(opts.activeModelId)
        var activeLight = opts.activeLight || 10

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

        var catalystTrait = new $ItemSlotTraitDef()
        catalystTrait.setName('catalyst_slot')
        catalystTrait.setSlotSize(1)
        catalystTrait.setSlotLimit(1)
        catalystTrait.setDropItems(true)
        catalystTrait.setGuiIO($IO.BOTH)
        catalystTrait.setRecipeHandlerIO($IO.NONE)
        catalystTrait.getCapabilityIO().setAllIO($IO.NONE)

        var uiTpl = makeSpaceMachineControllerUI(opts.title, opts.catalystLabel, catalystTrait)
        var def = $MultiblockMachineDefinition.builder()
            .id(ctrlId)
            .rootState(rootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(opts.tooltips)).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(uiTpl)
                    .build()
                settings.addTraitDefinition(catalystTrait)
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
            cachedPattern = opts.buildPattern()
            return cachedPattern
        }
        def.blockPatternFactory(getPattern)
        def.shapeInfoFactory($Mbd2ShapeInfoBridge.singlePreviewFactory(getPattern, opts.aisleCount))
        $MBDRegistries.MACHINE_DEFINITIONS.register(ctrlId, def)
        return def
    }


    var SPACE_MACHINES = [
    {
        "modelId": "cmnh:block/deep_space_listening_station",
        "activeModelId": "cmnh:block/deep_space_listening_station_active",
        "title": "深空监听站",
        "catalystLabel": "§b星图",
        "activeLight": 11,
        "tooltips": [
            "§b15×12×15 深空信号解码与星图标定站§r",
            "§7用于定位月球坐标、刻制导航片与校准博士电路§r"
        ],
        "code": "L1",
        "id": "cmnh:deep_space_listening_station",
        "size": [
            15,
            12,
            15
        ],
        "controller": [
            7,
            0,
            14
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "ad_astra:glowing_iron_pillar",
            "c": "ad_astra:iron_pillar",
            "d": "immersiveengineering:sheetmetal_iron",
            "e": "create:industrial_iron_block",
            "f": "create:brass_block",
            "g": "create:polished_cut_calcite",
            "h": "create:polished_cut_andesite",
            "i": "create:small_calcite_bricks",
            "C": "cmnh:deep_space_listening_station",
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
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "...............",
                "...............",
                "..PPPPPPPPPPP..",
                "..PceehhheecP..",
                "..PechhhhhceP..",
                "..PehchhhcheP..",
                "..PhhhchchhhP..",
                "..PhhhhhhhhhP..",
                "..PhhhchchhhP..",
                "..PehchhhcheP..",
                "..PechhhhhceP..",
                "..PceaaaaaecP..",
                "..PPPaaaaaPPP..",
                ".....PaaaP.....",
                ".....PPCPP....."
            ],
            [
                "...............",
                "...............",
                "...a.......a...",
                "..aaa.d.d.aaa..",
                "...a.aaaaa.a...",
                "....aeeeeea....",
                "...daeeeeead...",
                "....aeeeeea....",
                "...daeeeeead...",
                "....aeeeeea....",
                "...a.aaaaa.a...",
                "..aaaad.daaaa..",
                "...a.a...a.a...",
                ".....d...d.....",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                "...b..e.e..b...",
                "....ee...ee....",
                "...............",
                "...e..ccc..e...",
                "......ccc......",
                "...e..ccc..e...",
                "...............",
                "....ee...ee....",
                "...b..e.e..b...",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                "...ee.....ee...",
                "...............",
                ".......a.......",
                "......aaa......",
                ".....aaaaa.....",
                "......aaa......",
                ".......a.......",
                "...............",
                "...ee.....ee...",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                "...ee.....ee...",
                "....aagggaa....",
                ".....ggggg.....",
                "....ggggggg....",
                "....gggfggg....",
                "....ggggggg....",
                ".....ggggg.....",
                "....aagggaa....",
                "...ee.....ee...",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "......gig......",
                "....gggiggg....",
                "...giggiggig...",
                "...ggi...igg...",
                "..ggg.....ggg..",
                "..iii..A..iii..",
                "..ggg.....ggg..",
                "...ggi...igg...",
                "...giggiggig...",
                "....gggiggg....",
                "......gig......",
                "...............",
                "..............."
            ],
            [
                ".......e.......",
                "......geg......",
                "....gggeggg....",
                "...igg...ggi...",
                "..gg.......gg..",
                "..gg.......gg..",
                ".gg...AAA...gg.",
                "eee...AAA...eee",
                ".gg...AAA...gg.",
                "..gg.......gg..",
                "..gg.......gg..",
                "...igg...ggi...",
                "....gggeggg....",
                "......geg......",
                ".......e......."
            ],
            [
                "......ddd......",
                "....dggeggd....",
                "..dgg..e..ggd..",
                "..gi.......ig..",
                ".dg.........gd.",
                ".g.....A.....g.",
                "dg....AAA....gd",
                "dee..AAAAA..eed",
                "dg....AAA....gd",
                ".g.....A.....g.",
                ".dg.........gd.",
                "..gi.......ig..",
                "..dgg.....ggd..",
                "....dggiggd....",
                "......ddd......"
            ],
            [
                "...............",
                "...............",
                ".......e.......",
                ".......e.......",
                "...............",
                ".......A.......",
                "......AAA......",
                "..ee.AAAAA.ee..",
                "......AAA......",
                ".......A.......",
                "...............",
                "...............",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                ".......d.......",
                ".......d.......",
                "...............",
                "......AAA......",
                "...dd.AAA.dd...",
                "......AAA......",
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                "...............",
                ".......e.......",
                ".......e.......",
                "...............",
                "....ee.d.ee....",
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                "..............."
            ],
            [
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                ".......e.......",
                ".......e.......",
                ".....eefee.....",
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                "...............",
                "..............."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/moon_rabbit_pounding_table",
        "activeModelId": "cmnh:block/moon_rabbit_pounding_table_active",
        "title": "月兔捣矿台",
        "catalystLabel": "§e样石",
        "activeLight": 10,
        "tooltips": [
            "§f7×10×7 星际矿石淘洗捣矿台§r",
            "§7按星球维度将星际岩石与矿沙捣洗提炼为对应粗矿与特产§r"
        ],
        "code": "L2",
        "id": "cmnh:moon_rabbit_pounding_table",
        "size": [
            7,
            10,
            7
        ],
        "controller": [
            3,
            0,
            6
        ],
        "palette": {
            "a": "ad_astra:moon_stone_bricks",
            "b": "ad_astra:polished_moon_stone",
            "c": "create:polished_cut_calcite",
            "d": "create:polished_cut_ochrum",
            "e": "create:small_calcite_bricks",
            "C": "cmnh:moon_rabbit_pounding_table",
            "P": "ad_astra:moon_stone_bricks"
        },
        "pad": {
            "shell": "ad_astra:moon_stone_bricks",
            "display": [
                "ad_astra:moon_stone_bricks"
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
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "..PPP..",
                ".PbbbP.",
                "PbbbbbP",
                "PbbbbbP",
                "PbbbbbP",
                ".PbbbP.",
                "..PCP.."
            ],
            [
                ".ccccc.",
                ".ccccc.",
                ".ccccc.",
                ".e.a.e.",
                ".abbba.",
                "..aba..",
                "......."
            ],
            [
                ".ccccc.",
                ".ccccc.",
                ".ccccc.",
                ".e...e.",
                ".c.A.c.",
                "...A...",
                "......."
            ],
            [
                ".ccccc.",
                ".ccccc.",
                ".dcdcd.",
                "..c.c..",
                "..cAc..",
                "..eAe..",
                "......."
            ],
            [
                ".ccccc.",
                ".ccccc.",
                ".cbcbc.",
                ".......",
                "...A...",
                "...A...",
                "......."
            ],
            [
                "..ccc..",
                ".ccccc.",
                ".ccccc.",
                ".......",
                "...A...",
                "...A...",
                "......."
            ],
            [
                ".......",
                "..c.c..",
                "..c.c..",
                ".......",
                ".......",
                ".......",
                "......."
            ],
            [
                ".......",
                ".cc.cc.",
                ".d...d.",
                ".......",
                ".......",
                ".......",
                "......."
            ],
            [
                ".......",
                ".cc.cc.",
                ".d...d.",
                ".......",
                ".......",
                ".......",
                "......."
            ],
            [
                ".......",
                ".c...c.",
                ".......",
                ".......",
                ".......",
                ".......",
                "......."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/solar_sail_weaving_mill",
        "activeModelId": "cmnh:block/solar_sail_weaving_mill_active",
        "title": "星帆织造厂",
        "catalystLabel": "§6镜片",
        "activeLight": 12,
        "tooltips": [
            "§b13×7×9 批量织造太阳帆包与支撑梁包§r",
            "§7置入水星集光镜可使单批工时由 100 刻缩短至 80 刻§r"
        ],
        "code": "M3",
        "id": "cmnh:solar_sail_weaving_mill",
        "size": [
            13,
            7,
            9
        ],
        "controller": [
            6,
            0,
            8
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "ad_astra:steel_plating",
            "c": "ad_astra:glowing_iron_pillar",
            "d": "ad_astra:desh_plating",
            "e": "oritech:iron_plating_block",
            "f": "oritech:nickel_plating_block",
            "g": "immersiveengineering:sheetmetal_colored_blue",
            "h": "immersiveengineering:sheetmetal_colored_light_blue",
            "i": "create:industrial_iron_block",
            "C": "cmnh:solar_sail_weaving_mill",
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
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                ".PPPPPPPPPPP.",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                "PaaaaaaaaaaaP",
                ".PPPPPCPPPPP."
            ],
            [
                ".............",
                ".i.i.....i.i.",
                ".gbbbbbbbbbg.",
                ".g.........g.",
                ".g.........g.",
                ".g.........g.",
                ".gbbbbebbbbg.",
                ".i.i.....i.i.",
                "............."
            ],
            [
                ".............",
                ".f.d.....d.f.",
                ".gghgghgghgg.",
                ".gghgghgghgg.",
                ".ghhhhhhhhhg.",
                ".gghgghgghgg.",
                ".gghgghgghgg.",
                ".f.d.....d.f.",
                "............."
            ],
            [
                ".............",
                ".i.d.....d.i.",
                ".hAAAAAAAAAh.",
                ".hAAAAAAAAAh.",
                ".hAAAAAAAAAh.",
                ".hAAAAAAAAAh.",
                ".hAAAAAAAAAh.",
                ".i.d.....d.i.",
                "............."
            ],
            [
                ".............",
                "...c.....c...",
                "..AA.....AA..",
                "..AA.....AA..",
                "..AA.....AA..",
                "..AA.....AA..",
                "..AA.....AA..",
                "...c.....c...",
                "............."
            ],
            [
                ".............",
                "...i.....i...",
                "...d.....d...",
                "...d.....d...",
                "...i.....i...",
                "...d.....d...",
                "...d.....d...",
                "...i.....i...",
                "............."
            ],
            [
                ".............",
                ".............",
                ".............",
                "...i.....i...",
                "...i.....i...",
                "...i.....i...",
                ".............",
                ".............",
                "............."
            ]
        ]
    },
    {
        "modelId": "cmnh:block/starfire_stellar_furnace",
        "activeModelId": "cmnh:block/starfire_stellar_furnace_active",
        "title": "星火恒星炉",
        "catalystLabel": "§6点火",
        "activeLight": 15,
        "tooltips": [
            "§625×21×25 高功率恒星冶炼巨构§r",
            "§7需并联多座巨型能量输入仓，最高 20M FE/t 驱动终局恒星产线§r"
        ],
        "code": "G1",
        "id": "cmnh:starfire_stellar_furnace",
        "size": [
            25,
            21,
            25
        ],
        "controller": [
            12,
            0,
            24
        ],
        "palette": {
            "a": "ad_astra:iron_plating",
            "b": "ad_astra:steel_plating",
            "c": "ad_astra:glowing_iron_pillar",
            "d": "immersiveengineering:sheetmetal_colored_cyan",
            "e": "immersiveengineering:coil_hv",
            "f": "create:industrial_iron_block",
            "g": "create:polished_cut_deepslate",
            "h": "mekanism:induction_casing",
            "C": "cmnh:starfire_stellar_furnace",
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
                "cmnh:input_assembly",
                "cmnh:mv_input_assembly",
                "cmnh:hv_input_assembly",
                "cmnh:ev_input_assembly"
            ]
        },
        "layers": [
            [
                "...........PPP...........",
                ".......PPPPaaaPPPP.......",
                "......PaaaaafaaaaaP......",
                "....PPaaaaggfggaaaaPP....",
                "...Paaaa...gfg...aaaaP...",
                "...Paag....gfg....gaaP...",
                "..Paaggg...dfd...gggaaP..",
                ".Paaa.ggd..gfg..dgg.aaaP.",
                ".Paa...ddgggggggdd...aaP.",
                ".Paa....ggbbbbbgg....aaP.",
                ".Pag....gbbgggbbg....gaP.",
                "PaagggdggbgggggbggdgggaaP",
                "PaffffffgbgggggbgffffffaP",
                "PaagggdggbgggggbggdgggaaP",
                ".Pag....gbbgggbbg....gaP.",
                ".Paa....ggbbbbbgg....aaP.",
                ".Paa...ddgggggggdd...aaP.",
                ".Paaa.ggd..gfg..dgg.aaaP.",
                "..Paaggg...dfd...gggaaP..",
                "...Paag....gfg....gaaP...",
                "...Paaaa...gfg...aaaaP...",
                "....PPaaaaggfggaaaaPP....",
                "......PaaaaafaaaaaP......",
                ".......PPPPaaaPPPP.......",
                "...........PCP..........."
            ],
            [
                ".........................",
                ".........fffffff.........",
                ".......ffg.....gff.......",
                "....fff...........fff....",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "..f.fff...........fff.f..",
                "..f.......bbbbb.......f..",
                ".fg......bbbbbbb......gf.",
                ".f......bbbbbbbbb......f.",
                ".f......bbbbbbbbb......f.",
                ".f......bbbbbbbbb......f.",
                ".f......bbbbbbbbb......f.",
                ".f......bbbbbbbbb......f.",
                ".fg......bbbbbbb......gf.",
                "..f.......bbbbb.......f..",
                "..f.fff...........fff.f..",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "....fff...........fff....",
                ".......ffg.....gff.......",
                ".........fffffff.........",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........g.....g.........",
                "....bbb...........bbb....",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "....bbb...........bbb....",
                "..........fffff..........",
                "..g......ff...ff......g..",
                "........ff.....ff........",
                "........f.......f........",
                "........f.......f........",
                "........f.......f........",
                "........ff.....ff........",
                "..g......ff...ff......g..",
                "..........fffff..........",
                "....bbb...........bbb....",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "....bbb...........bbb....",
                ".........g.....g.........",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........d.....d.........",
                "....ddd...........ddd....",
                "...dfdfd.........dfdfd...",
                "...ddfdd.........ddfdd...",
                "...dfdfd.........dfdfd...",
                "....ddd...........ddd....",
                "...........ddd...........",
                "..d.......ddddd.......d..",
                ".........d.....d.........",
                "........dd.....dd........",
                "........dd.....dd........",
                "........dd.....dd........",
                ".........d.....d.........",
                "..d.......ddddd.......d..",
                "...........ddd...........",
                "....ddd...........ddd....",
                "...dfdfd.........dfdfd...",
                "...ddfdd.........ddfdd...",
                "...dfdfd.........dfdfd...",
                "....ddd...........ddd....",
                ".........d.....d.........",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........c.....c.........",
                ".........................",
                "....fff...........fff....",
                "....fff...........fff....",
                "....fff...........fff....",
                ".........................",
                ".........................",
                "..c...................c..",
                "............A............",
                "...........AAA...........",
                "..........AAAAA..........",
                "...........AAA...........",
                "............A............",
                "..c...................c..",
                ".........................",
                ".........................",
                "....fff...........fff....",
                "....fff...........fff....",
                "....fff...........fff....",
                ".........................",
                ".........c.....c.........",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                "...........bbb...........",
                "........bfbbbbbfb........",
                "....bebbb.......bbbeb....",
                "...bbbbb.........bbbbb...",
                "...ebbbb.........bbbbe...",
                "...bbbbb.........bbbbb...",
                "...bbbb...........bbbb...",
                "..bb........A........bb..",
                "..f.......AAAAA.......f..",
                "..b......AAAAAAA......b..",
                ".bb......AAAAAAA......bb.",
                ".bb.....AAAAAAAAA.....bb.",
                ".bb......AAAAAAA......bb.",
                "..b......AAAAAAA......b..",
                "..f.......AAAAA.......f..",
                "..bb........A........bb..",
                "...bbbb...........bbbb...",
                "...bbbbb.........bbbbb...",
                "...ebbbb.........bbbbe...",
                "...bbbbb.........bbbbb...",
                "....bebbb.......bbbeb....",
                "........bfbbbbbfb........",
                "...........bbb...........",
                "........................."
            ],
            [
                ".........................",
                "...........ddd...........",
                "........ddddddddd........",
                "....bbbdd.......ddbbb....",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "...dbbb.....A.....bbbd...",
                "..dd.....AAAAAAA.....dd..",
                "..d.....AAAAAAAAA.....d..",
                "..d.....AAAAAAAAA.....d..",
                ".dd.....AAAAAAAAA.....dd.",
                ".dd....AAAAAAAAAAA....dd.",
                ".dd.....AAAAAAAAA.....dd.",
                "..d.....AAAAAAAAA.....d..",
                "..d.....AAAAAAAAA.....d..",
                "..dd.....AAAAAAA.....dd..",
                "...dbbb.....A.....bbbd...",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "...bbbbb.........bbbbb...",
                "....bbbdd.......ddbbb....",
                "........ddddddddd........",
                "...........ddd...........",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                "......ff.........ff......",
                "....ghf...........fhg....",
                "....hff...........ffh....",
                "...ffff...........ffff...",
                "...f......AAAAA......f...",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                "...f......AAAAA......f...",
                "...ffff...........ffff...",
                "....hff...........ffh....",
                "....ghf...........fhg....",
                "......ff.........ff......",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb.....A.....bbb....",
                ".........AAAAAAA.........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "......AAAAAAAAAAAAA......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                ".........AAAAAAA.........",
                "....bbb.....A.....bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb....AAA....bbb....",
                ".........AAAAAAA.........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                ".........AAAAAAA.........",
                "....bbb....AAA....bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb...AAAAA...bbb....",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "....bbb...AAAAA...bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb....AAA....bbb....",
                ".........AAAAAAA.........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                "......AAAAAAAAAAAAA......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                ".........AAAAAAA.........",
                "....bbb....AAA....bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb.....A.....bbb....",
                ".........AAAAAAA.........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "......AAAAAAAAAAAAA......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                ".........AAAAAAA.........",
                "....bbb.....A.....bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....gcb...........bcg....",
                "....c.b...........b.c....",
                "....bbb...........bbb....",
                "..........AAAAA..........",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                "..........AAAAA..........",
                "....bbb...........bbb....",
                "....c.b...........b.c....",
                "....gcb...........bcg....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                "......ff.........ff......",
                "....ghf...........fhg....",
                "....hff...........ffh....",
                "...ffff...........ffff...",
                "...f........A........f...",
                ".........AAAAAAA.........",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                ".......AAAAAAAAAAA.......",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                "........AAAAAAAAA........",
                ".........AAAAAAA.........",
                "...f........A........f...",
                "...ffff...........ffff...",
                "....hff...........ffh....",
                "....ghf...........fhg....",
                "......ff.........ff......",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                "...........ddd...........",
                "........ddddddddd........",
                "....bebdd.......ddbeb....",
                "...bbbbb.........bbbbb...",
                "...ebbbb.........bbbbe...",
                "...bbbbb.........bbbbb...",
                "...dbbb...........bbbd...",
                "..dd........A........dd..",
                "..d.......AAAAA.......d..",
                "..d......AAAAAAA......d..",
                ".dd......AAAAAAA......dd.",
                ".dd.....AAAAAAAAA.....dd.",
                ".dd......AAAAAAA......dd.",
                "..d......AAAAAAA......d..",
                "..d.......AAAAA.......d..",
                "..dd........A........dd..",
                "...dbbb...........bbbd...",
                "...bbbbb.........bbbbb...",
                "...ebbbb.........bbbbe...",
                "...bbbbb.........bbbbb...",
                "....bebdd.......ddbeb....",
                "........ddddddddd........",
                "...........ddd...........",
                "........................."
            ],
            [
                ".........................",
                "...........bbb...........",
                "........bfbbbbbfb........",
                "....fffbb.......bbfff....",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "...bfff...........fffb...",
                "..bb.................bb..",
                "..f...................f..",
                "..b.........A.........b..",
                ".bb........AAA........bb.",
                ".bb.......AAAAA.......bb.",
                ".bb........AAA........bb.",
                "..b.........A.........b..",
                "..f...................f..",
                "..bb.................bb..",
                "...bfff...........fffb...",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "...fffff.........fffff...",
                "....fffbb.......bbfff....",
                "........bfbbbbbfb........",
                "...........bbb...........",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....fdf...........fdf....",
                "....dfd...........dfd....",
                "....fdf...........fdf....",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "....fdf...........fdf....",
                "....dfd...........dfd....",
                "....fdf...........fdf....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....f.............f.....",
                "....fff...........fff....",
                ".....f.............f.....",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....f.............f.....",
                "....fff...........fff....",
                ".....f.............f.....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....g.............g.....",
                "....gfg...........gfg....",
                ".....g.............g.....",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....g.............g.....",
                "....gfg...........gfg....",
                ".....g.............g.....",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ],
            [
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....c.............c.....",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                ".....c.............c.....",
                ".........................",
                ".........................",
                ".........................",
                ".........................",
                "........................."
            ]
        ]
    }
]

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

    function makeSpaceJeiRecipeUI(opts) {
        var h = opts.height || 84
        var hasCatalyst = !!opts.hasCatalyst
        var hasFluid = !!opts.hasFluid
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
            catCol.addChild(makeCenteredJeiLabel('lbl_jei_catalyst', opts.catalystTitle || '§6催化', 24, 10))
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
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_time', '§710.0s', outColW, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        if (hasNote) {
            display.addChild(makeCenteredJeiLabel('lbl_jei_note', opts.defaultNote || '', 170, 10))
        }

        display.addChild(makeJeiThinBarBlock('wrap_jei_energy', 'bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f0 §7FE/t', 170))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    // G1 星火恒星炉：4行矩阵(75) + gap(2) + 中行(40) + gap(2) + 电力条(17) = 136 <= 160 - 22 = 138
    function makeStellarFurnaceJeiRecipeUI() {
        var h = 160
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
        display.layout(function (l) { l.width(178).height(h - 16).paddingAll(3).gapAll(2) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        // 上半区：8 列 × 4 行 = 32 格紧凑输入矩阵（@item_import_1..32，未用空槽自动隐藏）
        var inGrid = new $UIElement()
        inGrid.setId('g1_in_grid')
        inGrid.layout(function (l) { l.gapAll(1) })
        for (var r = 0; r < 4; r++) {
            var rBox = new $UIElement()
            rBox.setId('space_in_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < 8; c++) {
                var idx = 1 + r * 8 + c
                var sIn = $ItemRecipeCap.CAP.createXEITemplate()
                sIn.setId('@item_import_' + idx)
                rBox.addChild(sIn)
            }
            inGrid.addChild(rBox)
        }
        display.addChild(inGrid)

        // 中部行：点火催化样本 + 低温燃料 + 干净进度箭头 + 产出与耗时（24 + 6 + 22 + 6 + 18 + 6 + 34 = 116 <= 170）
        var demoPanel = new $UIElement()
        demoPanel.setId('altar_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.lss('justify-content', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(170).paddingAll(0).gapAll(6) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var catCol = new $UIElement()
        catCol.setId('space_catalyst_col')
        catCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        catCol.layout(function (l) { l.width(24).gapAll(1) })
        catCol.addChild(makeCenteredJeiLabel('lbl_jei_catalyst', '§6催化', 24, 10))
        var catSlot = $ItemRecipeCap.CAP.createXEITemplate()
        catSlot.setId('@item_import_0')
        catCol.addChild(catSlot)
        demoPanel.addChild(catCol)

        var flCol = new $UIElement()
        flCol.setId('space_fluid_col')
        flCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        flCol.layout(function (l) { l.width(22).gapAll(1) })
        flCol.addChild(makeCenteredJeiLabel('lbl_jei_fluid_title', '§b流体', 22, 10))
        var flSlot = lockJeiFluidSlot($FluidRecipeCap.CAP.createXEITemplate())
        flSlot.setId('@fluid_import_0')
        flCol.addChild(flSlot)
        demoPanel.addChild(flCol)

        var arrowCol = new $UIElement()
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(18) })
        arrowCol.addChild(makeJeiCleanArrowBar(18, 14))
        demoPanel.addChild(arrowCol)

        var outCol = new $UIElement()
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(34).gapAll(1) })
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_out_title', '§a产物', 34, 10))
        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        outCol.addChild(outSlot)
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_time', '§760.0s', 34, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        // 底部：绿色电力细条
        display.addChild(makeJeiThinBarBlock('wrap_jei_energy', 'bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f16.00M §7FE/t · 共 19.20B FE', 170))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    MBDRegistryEvents.recipeType(function (event) {
        // L1 深空监听站：1行输入 + 1条能量 = 40 + 2 + 17 = 59 <= 84 - 24 = 60
        var l1Rt = event.createRecipeType(rl('cmnh:deep_space_listening_station'))
        l1Rt.setUiTemplate(makeSpaceJeiRecipeUI({
            height: 84, hasCatalyst: true, catalystTitle: '§6催化', hasFluid: false, hasNote: false,
            inCols: 2, inRows: 1, outCols: 1, rowGap: 4
        }))
        l1Rt.setUiSize($Size.of(194, 84))

        // L2 月兔捣矿台：1行输入 + note(10) + 1条能量 = 40 + 2 + 10 + 2 + 17 = 71 <= 96 - 24 = 72
        var l2Rt = event.createRecipeType(rl('cmnh:moon_rabbit_pounding_table'))
        l2Rt.setUiTemplate(makeSpaceJeiRecipeUI({
            height: 96, hasCatalyst: false, hasFluid: true, hasNote: true,
            defaultNote: '§b按星球维度限定', inCols: 2, inRows: 1, outCols: 2, rowGap: 4
        }))
        l2Rt.setUiSize($Size.of(194, 96))

        // M3 星帆织造厂：2行输入(48) + note(10) + 1条能量(17) + gaps(4) = 79 <= 106 - 24 = 82
        var m3Rt = event.createRecipeType(rl('cmnh:solar_sail_weaving_mill'))
        m3Rt.setUiTemplate(makeSpaceJeiRecipeUI({
            height: 106, hasCatalyst: false, hasFluid: true, hasNote: true,
            defaultNote: '§e置入水星集光镜提速至 4.0s', inCols: 4, inRows: 2, outCols: 2, rowGap: 3
        }))
        m3Rt.setUiSize($Size.of(194, 106))

        // G1 星火恒星炉：194×160
        var g1Rt = event.createRecipeType(rl('cmnh:starfire_stellar_furnace'))
        g1Rt.setUiTemplate(makeStellarFurnaceJeiRecipeUI())
        g1Rt.setUiSize($Size.of(194, 160))
    })

    MBDRegistryEvents.machine(function () {
        for (var i = 0; i < SPACE_MACHINES.length; i++) {
            (function (spec) {
                registerSpaceMultiblock({
                    id: spec.id,
                    modelId: spec.modelId,
                    activeModelId: spec.activeModelId,
                    title: spec.title,
                    catalystLabel: spec.catalystLabel,
                    activeLight: spec.activeLight,
                    aisleCount: spec.layers[0].length,
                    tooltips: spec.tooltips,
                    buildPattern: function () {
                        return buildBlueprintPattern(spec)
                    }
                })
            })(SPACE_MACHINES[i])
        }
    })
})()
