// MBD2（Multiblocked2 21.1.3）全量自定义多方块与仓口注册
// 包含：
//   - 物品：星穹祭坛半成品 (kubejs:starlight_altar_core)
//   - 6 个 MBD2 多方块仓口：物品输入/输出、流体输入、能量输入、原生魔源输入、自制星穹魔力输入仓 (cmnh:*_hatch)
//   - 3 个 MBD2 配方类型 + JEI 界面模板：小型星穹温室、星穹注魔祭坛、星穹觉醒祭坛
//   - 3 座 MBD2 多方块主机：
//       1) 小型星穹温室 (cmnh:starlight_greenhouse, 5×4×5, 4线程并行, 自定义三层条 UI: 魔源条-魔力条-电力条, 耕土阶位+铜灯氧化机制)
//       2) 星穹注魔祭坛 (cmnh:starlight_infusion_altar, 15×6×15, 中心+8座注魔基座实景摆料, 魔源仓+魔力输入仓)
//       3) 星穹觉醒祭坛 (cmnh:starlight_awakening_altar, 15×6×15, 中心+4觉醒基座+4精华容器实景摆料, 魔源仓+魔力输入仓)

(function () {
    var $ConcurrentHashMap = Java.loadClass('java.util.concurrent.ConcurrentHashMap')
    var $ArrayList = Java.loadClass('java.util.ArrayList')
    var $Integer = Java.loadClass('java.lang.Integer')
    var $Vector3f = Java.loadClass('org.joml.Vector3f')
    var $Mbd2ShapeInfoBridge = Java.loadClass('com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge')
    var $Mbd2HatchRendererBridge = Java.loadClass('com.cmnh.curvymagic.bridge.Mbd2HatchRendererBridge')
    var $GreenhousePlantingManager = Java.loadClass('com.cmnh.curvymagic.bridge.GreenhousePlantingManager')
    var $Mbd2SideConfigUI = Java.loadClass('com.cmnh.curvymagic.sideconfig.Mbd2SideConfigUI')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $Fluids = Java.loadClass('net.minecraft.world.level.material.Fluids')
    var $Block = Java.loadClass('net.minecraft.world.level.block.Block')
    var $Shapes = Java.loadClass('net.minecraft.world.phys.shapes.Shapes')
    var $BooleanOp = Java.loadClass('net.minecraft.world.phys.shapes.BooleanOp')
    var $Fluid = Java.loadClass('net.minecraft.world.level.material.Fluid')
    var $FluidStack = Java.loadClass('net.neoforged.neoforge.fluids.FluidStack')
    var $ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
    var $Float = Java.loadClass('java.lang.Float')

    var $MBDRegistries = Java.loadClass('com.lowdragmc.mbd2.api.registry.MBDRegistries')
    var $IO = Java.loadClass('com.lowdragmc.mbd2.api.capability.recipe.IO')
    var $FactoryBlockPattern = Java.loadClass('com.lowdragmc.mbd2.api.pattern.FactoryBlockPattern')
    var $Predicates = Java.loadClass('com.lowdragmc.mbd2.api.pattern.Predicates')
    var $TraceabilityPredicate = Java.loadClass('com.lowdragmc.mbd2.api.pattern.TraceabilityPredicate')
    var $PredicateTags = Java.loadClass('com.lowdragmc.mbd2.api.pattern.predicates.PredicateTags')

    var $MBDMachineDefinition = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.MBDMachineDefinition')
    var $MultiblockMachineDefinition = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.MultiblockMachineDefinition')
    var $ConfigBlockProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigBlockProperties')
    var $ConfigItemProperties = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigItemProperties')
    var $ConfigMachineSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMachineSettings')
    var $ConfigRecipeLogicSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigRecipeLogicSettings')
    var $ConfigPartSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigPartSettings')
    var $ConfigMultiblockSettings = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.ConfigMultiblockSettings')
    var $StateMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.StateMachine')
    var $MachineState = Java.loadClass('com.lowdragmc.mbd2.common.machine.definition.config.MachineState')

    var $ItemSlotTraitDef = Java.loadClass('com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTraitDefinition')
    var $FluidTankTraitDef = Java.loadClass('com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTraitDefinition')
    var $FETraitDef = Java.loadClass('com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTraitDefinition')
    var $SourceTraitDef = Java.loadClass('com.lowdragmc.mbd2.integration.arsnouveau.trait.SourceStorageCapabilityTraitDefinition')
    var $PNCAirTraitDef = Java.loadClass('com.lowdragmc.mbd2.integration.pneumaticcraft.trait.pressure.PNCPressureAirHandlerTraitDefinition')
    var $IUIProviderTrait = Java.loadClass('com.lowdragmc.mbd2.common.trait.IUIProviderTrait')

    var $ItemRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability')
    var $FluidRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.FluidRecipeCapability')
    var $FERecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability')
    var $SourceRecipeCap = Java.loadClass('com.lowdragmc.mbd2.integration.arsnouveau.ArsSourceRecipeCapability')
    var $MBDSprites = Java.loadClass('com.lowdragmc.mbd2.common.gui.MBDSprites')

    var $IModelRenderer = Java.loadClass('com.lowdragmc.lowdraglib2.client.renderer.impl.IModelRenderer')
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
    var $TextWrap = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap')
    var $ItemSlot = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot')
    var $FluidSlot = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot')
    var $InventorySlots = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots')
    var $Sprites = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.styletemplate.Sprites')
    var $StyleOrigin = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin')
    var $Size = Java.loadClass('com.lowdragmc.lowdraglib2.math.Size')

    // 共享给 server_scripts（只调用 .put/.remove，不重新赋值 global）
    global.CMNH_ALTAR_TRIGGERS = new $ConcurrentHashMap()
    global.CMNH_PLANTING_TRAIT_REF = new $ConcurrentHashMap()

    // 保留全部四阶流体仓、四阶魔力仓、种植仓与双奶龙核心的 Trait 引用，待 postInit 全部流体/物品注册完毕后设置过滤器
    var fluidInTraitRefs = []
    var manaInTraitRefs = []
    var plantingTraitRef = null
    var chubbyManaTraitRef = null
    var muscularManaTraitRef = null
    var chubbyUnitsTraitRef = null
    var muscularUnitsTraitRef = null
    var chubbyBindTraitRef = null
    var muscularBindTraitRef = null
    var naidouInputsTraitRef = null
    var naidouCatalystTraitRef = null
    var naidouUnitsTraitRef = null

    var BAR_FRAME_BG = new $ColorRectTexture(0xCC0A0E12 | 0)
    var GTL_CHASSIS_BG = $SpriteTexture.of('ldlib2:textures/gui/background.png').setBorder(4)
    var GTL_BEZEL_BG = $SpriteTexture.of('ldlib2:textures/gui/background_inverse.png').setBorder(4)
    var GTL_TITLE_BAR_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_title_bar.png').setBorder(4)
    var GTL_DISPLAY_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_display.png').setBorder(0)
    var GTL_DISPLAY_SEP = new $ColorRectTexture(0x444A5D68 | 0)
    var XP_BAR_BG = $SpriteTexture.of('cmnh:textures/gui/xp_bar_bg.png')
    var SOURCE_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/source_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)
    var MANA_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/mana_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)
    var ENERGY_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/energy_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)
    var WATER_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/water_bar_xp.png')
        .setBorder(0)
        .setWrapMode($WrapMode.REPEAT)

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    function getBlock(id) {
        return $BuiltInRegistries.BLOCK.get(rl(id))
    }

    function blockArray(ids) {
        // KubeJS Rhino bridges JS arrays to Java varargs parameters.
        // Do not use java.lang.reflect.Array here: lowercase `java` is not bound in MBD callbacks.
        var arr = []
        for (var i = 0; i < ids.length; i++) {
            arr.push(getBlock(ids[i]))
        }
        return arr
    }

    function blocksPred(ids) {
        return $Predicates.blocks(blockArray(ids))
    }

    function tagPred(tagId) {
        var arr = [rl(tagId)]
        return new $TraceabilityPredicate(new $PredicateTags(arr))
    }

    function fluidPred(fluid) {
        var arr = [fluid]
        return $Predicates.fluids(arr)
    }

    function makeTooltipList(lines) {
        var list = new $ArrayList()
        for (var i = 0; i < lines.length; i++) {
            list.add($Component.literal(lines[i]))
        }
        return list
    }

    // GTL 顶部凸出式无缝金属铭牌栏（底部 3px 覆盖主框顶边，与主框融为一体成型金属板）
    function makeGtlTitleTab(titleText, leftOffset) {
        var tab = new $UIElement()
        tab.setId('cmnh_title_tab')
        tab.lss('position', 'absolute', $StyleOrigin.INLINE)
        tab.lss('left', String(leftOffset || '16'), $StyleOrigin.INLINE)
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

        return tab
    }

    // GTL 双层反斜切凹框 + 45° 斜反光深色玻璃终端屏（默认外 172px → 内 164px，净宽 154px；9 列宽仓外 178px → 内 172px，净宽 164px）
    function makeGtlDisplayFrame(bezelWidth, bezelPad, dispPad, dispGap) {
        var bw = bezelWidth || 172
        var bp = (bezelPad !== undefined && bezelPad !== null) ? bezelPad : 4
        var dp = (dispPad !== undefined && dispPad !== null) ? dispPad : 5
        var dg = (dispGap !== undefined && dispGap !== null) ? dispGap : 3

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(bw).paddingAll(bp) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(bw - 2 * bp).paddingAll(dp).gapAll(dg) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        bezel.addChild(display)
        return { bezel: bezel, display: display }
    }

    // 经验条式细条（高 7px 暗屏仪表槽，padding=0 满铺蠕动填充，文字置于细条上方避免遮挡）
    function makeThinBarBlock(barId, labelId, fillTex, defaultText, barWidth, initialProgress) {
        var w = barWidth || 154
        var initVal = (initialProgress !== undefined && initialProgress !== null) ? initialProgress : 0
        var wrap = new $UIElement()
        wrap.layout(function (l) { l.width(w).gapAll(1) })

        var lbl = new $Label()
        lbl.setId(labelId)
        lbl.setText($Component.literal(defaultText))
        wrap.addChild(lbl)

        var bar = new $ProgressBar()
        bar.setId(barId)
        // MBD/LDLib hands ProgressBar child elements back through its fluent callbacks;
        // JS field reads are not method-bearing wrappers in KubeJS Rhino.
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
        bar.setProgress(initVal)
        bar.label(function (l) {
            l.setText($Component.literal(''))
            l.lss('display', 'none', $StyleOrigin.INLINE)
        })
        bar.layout(function (l) { l.width(w).height(7) })
        wrap.addChild(bar)

        return wrap
    }

    // GTL 机身下半部直嵌平铺玩家背包（默认 172px 宽、零内边距、无套娃托盘，直接平铺于 #C6C6C6 金属机身）
    function makeInventoryCard(cardWidth) {
        var invCard = new $UIElement()
        invCard.setId('cmnh_inv_card')
        invCard.lss('align-items', 'center', $StyleOrigin.INLINE)
        invCard.layout(function (l) { l.width(cardWidth || 172).paddingAll(0) })
        invCard.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        invCard.addChild(new $InventorySlots())
        return invCard
    }

    function makeTraitUI(traits, withInventory) {
        var root = new $UIElement()
        root.setId('trait_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })
        for (var i = 0; i < traits.length; i++) {
            var t = traits[i]
            if (t instanceof $IUIProviderTrait) {
                var box = new $UIElement()
                box.setId(t.getName())
                t.createTraitUITemplate(box)
                root.addChild(box)
            }
        }
        if (withInventory) {
            root.addChild(makeInventoryCard())
        }
        return $UITemplate.of(root)
    }

    // 多阶物品输入/输出仓统一 GTL 界面（LV 3×3 九格紧凑暗槽，MV 9×3 / HV 9×6 / EV 9×9 标准 9 列大容量暗槽）
    function makeItemHatchUI(traitDef, uiId, titleText, hintText, cols, rows) {
        var cCount = cols || 3
        var rCount = rows || 3
        var isWide = cCount > 3
        var prefix = traitDef.uiId()
        var root = new $UIElement()
        root.setId(uiId)
        if (isWide) {
            root.layout(function (l) { l.width(190).paddingLeft(6).paddingRight(6).paddingTop(4).paddingBottom(4).gapAll(3) })
        } else {
            root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        }
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText, isWide ? '19' : '16'))

        var frame = isWide ? makeGtlDisplayFrame(178, 3, 4, 2) : makeGtlDisplayFrame()
        var display = frame.display

        var gridPanel = new $UIElement()
        gridPanel.setId(uiId + '_panel')
        gridPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        if (isWide) {
            gridPanel.layout(function (l) { l.width(164).paddingAll(0).gapAll(0) })
        } else {
            gridPanel.layout(function (l) { l.width(154).paddingAll(3).gapAll(2) })
        }
        gridPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var slotGap = isWide ? 0 : 2
        for (var r = 0; r < rCount; r++) {
            var row = new $UIElement()
            row.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            row.layout(function (l) { l.gapAll(slotGap) })
            for (var c = 0; c < cCount; c++) {
                var slot = new $ItemSlot()
                slot.setId(prefix + '_' + (r * cCount + c))
                row.addChild(slot)
            }
            gridPanel.addChild(row)
        }
        display.addChild(gridPanel)

        var hint = new $Label()
        hint.setId(uiId + '_hint')
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal(hintText))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard(isWide ? 178 : 172))
        $Mbd2SideConfigUI.installHatchSideTab(root)
        return $UITemplate.of(root)
    }

    // 自适应 1:1 俯视方形星穹种植仓 GTL 左右双栏界面（左栏自适应 5×5 / 7×7 / 9×9 满耕地槽位，右栏状态提示 + 玩家背包，总宽 366px、总高 ≤ 198px 适配高缩放）
    function makePlantingHatchUI(traitDef) {
        var prefix = traitDef.uiId()
        var root = new $UIElement()
        root.setId('planting_hatch_ui')
        root.layout(function (l) { l.width(366).paddingLeft(5).paddingRight(5).paddingTop(5).paddingBottom(5).gapAll(0) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab('星穹种植仓', '16'))

        var bodyRow = new $UIElement()
        bodyRow.setId('planting_body_row')
        bodyRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        bodyRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        bodyRow.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        bodyRow.layout(function (l) { l.width(356).gapAll(4) })
        bodyRow.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        // 左栏：174×174px 暗屏区，居中承载 5×5 / 7×7 / 9×9 种植格或未成型/锁定提示
        var leftFrame = makeGtlDisplayFrame(174, 3, 3, 0)
        var display = leftFrame.display
        display.lss('justify-content', 'center', $StyleOrigin.INLINE)
        display.lss('min-height', '168', $StyleOrigin.INLINE)

        var unformedBox = new $UIElement()
        unformedBox.setId('planting_unformed_box')
        unformedBox.lss('align-items', 'center', $StyleOrigin.INLINE)
        unformedBox.lss('justify-content', 'center', $StyleOrigin.INLINE)
        unformedBox.layout(function (l) { l.width(162).paddingTop(6).paddingBottom(6) })
        unformedBox.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        var unformedLbl = new $Label()
        unformedLbl.setId('planting_unformed_lbl')
        unformedLbl.layout(function (l) { l.width(160).height(26) })
        unformedLbl.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
            s.textWrap($TextWrap.WRAP)
        })
        unformedLbl.setText($Component.literal('§7未接入成型的星穹温室'))
        unformedBox.addChild(unformedLbl)
        display.addChild(unformedBox)

        var discPanel = new $UIElement()
        discPanel.setId('planting_disc_panel')
        discPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        discPanel.layout(function (l) { l.width(162).paddingAll(0).gapAll(0) })
        discPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        for (var gy = -4; gy <= 4; gy++) {
            var row = new $UIElement()
            row.setId('planting_row_' + (gy + 4))
            row.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            row.lss('justify-content', 'center', $StyleOrigin.INLINE)
            row.lss('align-items', 'center', $StyleOrigin.INLINE)
            row.layout(function (l) { l.gapAll(0) })
            for (var gx = -4; gx <= 4; gx++) {
                var slotIdx = Number($GreenhousePlantingManager.slotIndexAt(gx, gy))
                if (slotIdx >= 0) {
                    var slot = new $ItemSlot()
                    slot.setId(prefix + '_' + slotIdx)
                    row.addChild(slot)
                }
            }
            discPanel.addChild(row)
        }
        display.addChild(discPanel)
        bodyRow.addChild(leftFrame.bezel)

        // 右栏：上方状态提示暗屏小卡 + 下方玩家 9×4 背包
        var rightCol = new $UIElement()
        rightCol.setId('planting_right_col')
        rightCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        rightCol.lss('justify-content', 'center', $StyleOrigin.INLINE)
        rightCol.layout(function (l) { l.width(178).gapAll(6) })
        rightCol.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var statusFrame = makeGtlDisplayFrame(178, 3, 4, 0)
        statusFrame.display.lss('justify-content', 'center', $StyleOrigin.INLINE)
        var hint = new $Label()
        hint.setId('planting_hatch_ui_hint')
        hint.layout(function (l) { l.width(164).height(24) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
            s.textWrap($TextWrap.WRAP)
        })
        hint.setText($Component.literal('§e装入星穹温室成型后自动展开槽位'))
        statusFrame.display.addChild(hint)
        rightCol.addChild(statusFrame.bezel)

        rightCol.addChild(makeInventoryCard(178))
        bodyRow.addChild(rightCol)

        root.addChild(bodyRow)
        $Mbd2SideConfigUI.installHatchSideTab(root)
        return $UITemplate.of(root)
    }

    // 多阶流体输入仓统一 GTL 界面（顶部凸出铭牌 + 金属机身 + 暗屏内 154px 可点击蠕动流体条 + 直嵌背包）
    function makeFluidHatchUI(titleText, defaultBarText) {
        var root = new $UIElement()
        root.setId('fluid_hatch_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText || '星穹流体输入仓'))

        var frame = makeGtlDisplayFrame()
        var display = frame.display

        var clickZone = new $UIElement()
        clickZone.setId('fluid_bar_click_zone')
        clickZone.layout(function (l) { l.width(154).paddingAll(0) })
        clickZone.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        clickZone.addChild(makeThinBarBlock(
            'bar_fluid_hatch', 'lbl_fluid_hatch', WATER_BAR_XP,
            defaultBarText || '§9水源 §f0 mB §7/ 32 B', 154
        ))
        display.addChild(clickZone)

        var hint = new $Label()
        hint.setId('fluid_hatch_ui_hint')
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal('§7手持容器点击流体条可注入或取出流体'))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        $Mbd2SideConfigUI.installHatchSideTab(root)
        return $UITemplate.of(root)
    }

    // 通用单条细能源仓 GTL 界面（顶部凸出铭牌 + 金属机身 + 暗屏内 154px 蠕动细条 + 提示 + 直嵌背包）
    function makeSingleBarHatchUI(uiId, titleText, barId, labelId, fillTex, defaultText, hintText) {
        var root = new $UIElement()
        root.setId(uiId)
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText))

        var frame = makeGtlDisplayFrame()
        var display = frame.display

        display.addChild(makeThinBarBlock(barId, labelId, fillTex, defaultText, 154))

        var hint = new $Label()
        hint.setId(uiId + '_hint')
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal(hintText))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        $Mbd2SideConfigUI.installHatchSideTab(root)
        return $UITemplate.of(root)
    }

    // 四阶五合一星穹输入总成 GTL 界面（双列四条蠕动仪表：魔源/魔力/电力/可点击水源 + 多格物品输入暗槽 + 六面方向抽屉）
    function makeInputAssemblyUI(itemTraitDef, titleText, cols, rows, srcShort, manaShort, feShort, fluidShort) {
        var cCount = cols || 3
        var rCount = rows || 3
        var isWideGrid = cCount > 3
        var prefix = itemTraitDef.uiId()

        var root = new $UIElement()
        root.setId('input_assembly_ui')
        root.layout(function (l) { l.width(190).paddingLeft(6).paddingRight(6).paddingTop(4).paddingBottom(4).gapAll(3) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText, '19'))

        var frame = makeGtlDisplayFrame(178, 3, 4, 2)
        var display = frame.display

        var barsGrid = new $UIElement()
        barsGrid.layout(function (l) { l.width(164).gapAll(2) })
        barsGrid.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var barRow1 = new $UIElement()
        barRow1.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        barRow1.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        barRow1.layout(function (l) { l.width(164) })
        barRow1.addChild(makeThinBarBlock('bar_source_hatch', 'lbl_source_hatch', SOURCE_BAR_XP, '§d魔源 §f0§7/' + srcShort, 79))
        barRow1.addChild(makeThinBarBlock('bar_mana_hatch', 'lbl_mana_hatch', MANA_BAR_XP, '§b魔力 §f0§7/' + manaShort, 79))
        barsGrid.addChild(barRow1)

        var barRow2 = new $UIElement()
        barRow2.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        barRow2.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        barRow2.layout(function (l) { l.width(164) })
        barRow2.addChild(makeThinBarBlock('bar_energy_hatch', 'lbl_energy_hatch', ENERGY_BAR_XP, '§a电力 §f0§7/' + feShort, 79))

        var clickZone = new $UIElement()
        clickZone.setId('fluid_bar_click_zone')
        clickZone.layout(function (l) { l.width(79).paddingAll(0) })
        clickZone.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        clickZone.addChild(makeThinBarBlock('bar_fluid_hatch', 'lbl_fluid_hatch', WATER_BAR_XP, '§9水源 §f0§7/' + fluidShort, 79))
        barRow2.addChild(clickZone)
        barsGrid.addChild(barRow2)
        display.addChild(barsGrid)

        var sep = new $UIElement()
        sep.layout(function (l) { l.width(162).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        var gridPanel = new $UIElement()
        gridPanel.setId('input_assembly_grid')
        gridPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        gridPanel.layout(function (l) { l.width(164).paddingAll(0).gapAll(isWideGrid ? 0 : 2) })
        gridPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var slotGap = isWideGrid ? 0 : 2
        for (var r = 0; r < rCount; r++) {
            var row = new $UIElement()
            row.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            row.layout(function (l) { l.gapAll(slotGap) })
            for (var c = 0; c < cCount; c++) {
                var slot = new $ItemSlot()
                slot.setId(prefix + '_' + (r * cCount + c))
                row.addChild(slot)
            }
            gridPanel.addChild(row)
        }
        display.addChild(gridPanel)

        var hint = new $Label()
        hint.setId('input_assembly_ui_hint')
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal('§7五合一输入总成 · 点击水源条可存取流体'))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard(178))
        $Mbd2SideConfigUI.installHatchSideTab(root)
        return $UITemplate.of(root)
    }

    // 小/中/大型星穹温室 GTL 多方块控制器统一界面（顶部凸出铭牌 + 银灰机身 + 反斜切压框 45° 反光暗屏 + 直嵌背包）
    function makeGreenhouseControllerUI(titleText) {
        var root = new $UIElement()
        root.setId('greenhouse_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText || '小型星穹温室'))

        var frame = makeGtlDisplayFrame()
        var display = frame.display

        // 顶行状态栏（154px 完整居中展示耕土阶位 / 加速 / 并行 / 铜灯状态）
        var statusRow = new $UIElement()
        statusRow.setId('gh_title_row')
        statusRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        statusRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        statusRow.lss('justify-content', 'center', $StyleOrigin.INLINE)
        statusRow.layout(function (l) { l.width(154) })

        var status = new $Label()
        status.setId('gh_status')
        status.layout(function (l) { l.width(154).height(11) })
        status.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        status.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        status.setText($Component.literal('§7耕土阶位：检测中…'))
        statusRow.addChild(status)
        display.addChild(statusRow)

        // 实时配方制作演示行（直接融入深色玻璃屏，不套娃卡片）
        var demoPanel = new $UIElement()
        demoPanel.setId('gh_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(154).paddingAll(2).gapAll(5) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var demoIn = new $ItemSlot()
        demoIn.setId('demo_in')
        demoPanel.addChild(demoIn)

        demoPanel.addChild(makeCleanArrowBar(22, 16))

        var demoOut = new $ItemSlot()
        demoOut.setId('demo_out')
        demoPanel.addChild(demoOut)

        var demoInfo = new $Label()
        demoInfo.setId('demo_info')
        demoInfo.lss('flex-grow', '1', $StyleOrigin.INLINE)
        demoInfo.lss('flex-shrink', '1', $StyleOrigin.INLINE)
        demoInfo.layout(function (l) { l.height(11) })
        demoInfo.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        demoInfo.textStyle(function (s) {
            s.textAlignVertical($Vertical.CENTER)
        })
        demoInfo.setText($Component.literal('§7待机'))
        demoPanel.addChild(demoInfo)

        display.addChild(demoPanel)

        // 1px 暗屏分隔线
        var sep = new $UIElement()
        sep.setId('gh_display_sep')
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        // 四层动态蠕动资源细条（宽 154px，高 7px）：魔源紫 → 魔力青蓝 → 电力绿 → 水源湛蓝
        display.addChild(makeThinBarBlock('bar_source', 'lbl_source', SOURCE_BAR_XP, '§d魔源 §f0 §7/ 0 Source', 154))
        display.addChild(makeThinBarBlock('bar_mana', 'lbl_mana', MANA_BAR_XP, '§b魔力 §f0 §7/ 0 Mana', 154))
        display.addChild(makeThinBarBlock('bar_energy', 'lbl_energy', ENERGY_BAR_XP, '§a电力 §f0 §7/ 0 FE', 154))
        display.addChild(makeThinBarBlock('bar_water', 'lbl_water', WATER_BAR_XP, '§9水源 §f0 §7/ 0 mB', 154))

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        return $UITemplate.of(root)
    }

    // 双独立 1:1 奶龙多方块核心 GTL 控制器界面（顶部凸出铭牌 + 暗屏状态/创造目录入口/三层蠕动条/书龙数/单元格+绑定卡 + 直嵌背包）
    function makeNailongControllerUI(uiId, titleText, isChubby, unitTraitDef, bindTraitDef) {
        var unitPrefix = unitTraitDef.uiId()
        var bindPrefix = bindTraitDef.uiId()
        var slotCount = isChubby ? 10 : 9

        var root = new $UIElement()
        root.setId(uiId)
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab(titleText))

        var frame = makeGtlDisplayFrame()
        var display = frame.display
        display.layout(function (l) { l.width(164).paddingAll(5).gapAll(2) })

        var status = new $Label()
        status.setId('nailong_status')
        status.layout(function (l) { l.width(154).height(11) })
        status.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        status.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        status.setText($Component.literal('§c● 奶龙结构未成型'))
        display.addChild(status)

        if (isChubby) {
            var catBtn = new $UIElement()
            catBtn.setId('cmnh_nailong_open_catalog')
            catBtn.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            catBtn.lss('align-items', 'center', $StyleOrigin.INLINE)
            catBtn.lss('justify-content', 'center', $StyleOrigin.INLINE)
            catBtn.layout(function (l) { l.width(154).height(14) })
            var catLbl = new $Label()
            catLbl.layout(function (l) { l.height(11) })
            catLbl.textStyle(function (s) {
                s.adaptiveWidth(true)
                s.textAlignHorizontal($Horizontal.CENTER)
                s.textAlignVertical($Vertical.CENTER)
            })
            catLbl.setText($Component.literal('§a打开创造目录'))
            catBtn.addChild(catLbl)
            display.addChild(catBtn)
        }

        display.addChild(makeThinBarBlock('bar_nailong_source', 'lbl_nailong_source', SOURCE_BAR_XP, '§d魔源 §f0 §7/ 20.0K Source', 154))
        display.addChild(makeThinBarBlock('bar_nailong_mana', 'lbl_nailong_mana', MANA_BAR_XP, '§b魔力 §f0 §7/ 200.0K Mana', 154))
        display.addChild(makeThinBarBlock('bar_nailong_air', 'lbl_nailong_air', ENERGY_BAR_XP, '§a气压 §f0.00 §7/ >4.50 bar', 154))
        display.addChild(makeThinBarBlock('bar_nailong_energy', 'lbl_nailong_energy', ENERGY_BAR_XP, isChubby ? '§e电力 §f0 §7/ 1.60G FE' : '§e电力 §f0 §7/ 360.00M FE', 154))

        var bwLbl = new $Label()
        bwLbl.setId('nailong_bookwyrm')
        bwLbl.layout(function (l) { l.width(154).height(11) })
        bwLbl.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        bwLbl.setText($Component.literal('§c书龙驻留：0 / 2'))
        display.addChild(bwLbl)

        var sep = new $UIElement()
        sep.setId('nailong_display_sep')
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        var slotsRow = new $UIElement()
        slotsRow.setId('nailong_slots_row')
        slotsRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        slotsRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        slotsRow.lss('justify-content', 'space-between', $StyleOrigin.INLINE)
        slotsRow.layout(function (l) { l.width(154) })
        slotsRow.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var unitCol = new $UIElement()
        unitCol.layout(function (l) { l.gapAll(2) })
        var unitHdr = new $Label()
        unitHdr.layout(function (l) { l.height(10) })
        unitHdr.setText($Component.literal(isChubby ? '§b资源单元' : '§d权能单元'))
        unitCol.addChild(unitHdr)

        var row0 = new $UIElement()
        row0.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        row0.layout(function (l) { l.gapAll(2) })
        for (var i0 = 0; i0 < 5; i0++) {
            var s0 = new $ItemSlot()
            s0.setId(unitPrefix + '_' + i0)
            row0.addChild(s0)
        }
        unitCol.addChild(row0)

        var row1 = new $UIElement()
        row1.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        row1.layout(function (l) { l.gapAll(2) })
        for (var i1 = 5; i1 < slotCount; i1++) {
            var s1 = new $ItemSlot()
            s1.setId(unitPrefix + '_' + i1)
            row1.addChild(s1)
        }
        unitCol.addChild(row1)
        slotsRow.addChild(unitCol)

        var bindCol = new $UIElement()
        bindCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        bindCol.layout(function (l) { l.width(42).gapAll(2) })
        var bindHdr = new $Label()
        bindHdr.layout(function (l) { l.width(42).height(10) })
        bindHdr.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        bindHdr.setText($Component.literal('§e绑定卡'))
        bindCol.addChild(bindHdr)
        var bindSlot = new $ItemSlot()
        bindSlot.setId(bindPrefix + '_0')
        bindCol.addChild(bindSlot)
        slotsRow.addChild(bindCol)

        display.addChild(slotsRow)
        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        return $UITemplate.of(root)
    }

    function makeNaidouControllerUI(inTrait, catTrait, unitTrait) {
        var inPfx = inTrait.uiId()
        var catPfx = catTrait.uiId()
        var unitPfx = unitTrait.uiId()
        var root = new $UIElement()
        root.setId('naidou_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab('奶豆核心', '16'))

        var frame = makeGtlDisplayFrame()
        var display = frame.display
        display.layout(function (l) { l.width(164).paddingAll(5).gapAll(3) })

        var status = new $Label()
        status.setId('naidou_status')
        status.layout(function (l) { l.width(154).height(11) })
        status.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        status.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        status.setText($Component.literal('§c● 奶豆结构未成型'))
        display.addChild(status)

        var sumLbl = new $Label()
        sumLbl.setId('naidou_summary')
        sumLbl.layout(function (l) { l.width(154).height(11) })
        sumLbl.lss('overflow', 'hidden', $StyleOrigin.INLINE)
        sumLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        sumLbl.setText($Component.literal('§7学习 §e0 §8| §7待激活 §60 §8| §7已激活 §a0'))
        display.addChild(sumLbl)

        var progBtn = new $UIElement()
        progBtn.setId('cmnh_naidou_summary_btn')
        progBtn.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        progBtn.lss('align-items', 'center', $StyleOrigin.INLINE)
        progBtn.lss('justify-content', 'center', $StyleOrigin.INLINE)
        progBtn.layout(function (l) { l.width(154).height(14) })
        var progLbl = new $Label()
        progLbl.layout(function (l) { l.height(11) })
        progLbl.textStyle(function (s) {
            s.adaptiveWidth(true)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        progLbl.setText($Component.literal('§a查看学习与激活进度'))
        progBtn.addChild(progLbl)
        display.addChild(progBtn)

        var sep = new $UIElement()
        sep.setId('naidou_display_sep')
        sep.layout(function (l) { l.width(154).height(1) })
        sep.style(function (s) { s.backgroundTexture(GTL_DISPLAY_SEP) })
        display.addChild(sep)

        var slotsRow = new $UIElement()
        slotsRow.setId('naidou_slots_row')
        slotsRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        slotsRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        slotsRow.lss('justify-content', 'center', $StyleOrigin.INLINE)
        slotsRow.layout(function (l) { l.width(154).paddingTop(2).paddingBottom(2).gapAll(8) })
        slotsRow.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var inCol = new $UIElement()
        inCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        inCol.layout(function (l) { l.width(62).gapAll(3) })
        var inHdr = new $Label()
        inHdr.setId('naidou_in_hdr')
        inHdr.layout(function (l) { l.width(62).height(11) })
        inHdr.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        inHdr.setText($Component.literal('§e样本与卡槽'))
        inCol.addChild(inHdr)
        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(2) })
        for (var ir = 0; ir < 3; ir++) {
            var irBox = new $UIElement()
            irBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            irBox.layout(function (l) { l.gapAll(2) })
            for (var ic = 0; ic < 3; ic++) {
                var sIn = new $ItemSlot()
                sIn.setId(inPfx + '_' + (ir * 3 + ic))
                irBox.addChild(sIn)
            }
            inGrid.addChild(irBox)
        }
        inCol.addChild(inGrid)
        slotsRow.addChild(inCol)

        var arrowCol = new $UIElement()
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(22).gapAll(3) })
        var arrowSpacer = new $UIElement()
        arrowSpacer.layout(function (l) { l.width(22).height(11) })
        arrowCol.addChild(arrowSpacer)
        var arrowBox = new $UIElement()
        arrowBox.lss('flex-direction', 'column', $StyleOrigin.INLINE)
        arrowBox.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowBox.lss('justify-content', 'flex-start', $StyleOrigin.INLINE)
        arrowBox.layout(function (l) { l.width(22).height(58).paddingTop(1).gapAll(2) })
        var sCat = new $ItemSlot()
        sCat.setId(catPfx + '_0')
        arrowBox.addChild(sCat)
        arrowBox.addChild(makeCleanArrowBar(20, 16))
        arrowCol.addChild(arrowBox)
        slotsRow.addChild(arrowCol)

        var unitCol = new $UIElement()
        unitCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        unitCol.layout(function (l) { l.width(52).gapAll(3) })
        var unitHdr = new $Label()
        unitHdr.setId('naidou_unit_hdr')
        unitHdr.layout(function (l) { l.width(52).height(11) })
        unitHdr.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        unitHdr.setText($Component.literal('§b创造单元槽'))
        unitCol.addChild(unitHdr)
        var unitBox = new $UIElement()
        unitBox.lss('align-items', 'center', $StyleOrigin.INLINE)
        unitBox.lss('justify-content', 'center', $StyleOrigin.INLINE)
        unitBox.layout(function (l) { l.width(52).height(58) })
        var sUnit = new $ItemSlot()
        sUnit.setId(unitPfx + '_0')
        unitBox.addChild(sUnit)
        unitCol.addChild(unitBox)
        slotsRow.addChild(unitCol)

        display.addChild(slotsRow)
        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        return $UITemplate.of(root)
    }

    // 干净的像素级裁切进度箭头（外层 bar 设 overflow:hidden，内层定宽元素承接 ARROW_BAR，从左向右精准裁切、绝不横向挤压双箭头）
    function makeCleanArrowBar(w, h) {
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

    // 为 JEI 构建小型星穹温室 GTL 配方页（184×134 金属外框 → 176×126 反斜切凹框 → 168×118 反光暗屏，净宽 158px）
    function makeGreenhouseRecipeUI() {
        var root = new $UIElement()
        root.setId('recipe_ui')
        root.layout(function (l) { l.width(184).height(134).paddingAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(176).height(126).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.layout(function (l) { l.width(168).height(118).paddingAll(5).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        // 顶部演示行（直接融入深色玻璃屏，净宽 158px）
        var demoPanel = new $UIElement()
        demoPanel.setId('gh_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(158).paddingAll(1).gapAll(3) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var seedSlot = $ItemRecipeCap.CAP.createXEITemplate()
        seedSlot.setId('@item_import_0')
        demoPanel.addChild(seedSlot)

        demoPanel.addChild(makeCleanArrowBar(20, 16))

        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        demoPanel.addChild(outSlot)

        var infoCol = new $UIElement()
        infoCol.layout(function (l) { l.gapAll(1) })

        var condLbl = new $Label()
        condLbl.setId('@condition')
        condLbl.setText($Component.literal('§b耕土要求'))
        infoCol.addChild(condLbl)

        var timeLbl = new $Label()
        timeLbl.setId('lbl_jei_time')
        timeLbl.setText($Component.literal('§7耗时 30.0s'))
        infoCol.addChild(timeLbl)

        demoPanel.addChild(infoCol)
        display.addChild(demoPanel)

        // 下方 4 层 7px 蠕动细条（宽 158px）
        display.addChild(makeThinBarBlock('bar_jei_source', 'lbl_jei_source', SOURCE_BAR_XP, '§d魔源 §f0 Source', 158, 1))
        display.addChild(makeThinBarBlock('bar_jei_mana', 'lbl_jei_mana', MANA_BAR_XP, '§b魔力 §f0 Mana', 158, 1))
        display.addChild(makeThinBarBlock('bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f0 FE/t', 158, 1))
        display.addChild(makeThinBarBlock('bar_jei_water', 'lbl_jei_water', WATER_BAR_XP, '§9水源 §f0 mB', 158, 1))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    // 为 JEI 构建祭坛仪式 GTL 配方页（194×116 金属外框 → 186×108 反斜切凹框 → 178×100 反光暗屏，净宽 170px）
    function makeAltarRecipeUI(isAwakening) {
        var root = new $UIElement()
        root.setId('recipe_ui')
        root.layout(function (l) { l.width(194).height(116).paddingAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(186).height(108).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.layout(function (l) { l.width(178).height(100).paddingAll(4).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var demoPanel = new $UIElement()
        demoPanel.setId('altar_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(170).paddingAll(1).gapAll(4) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        // 左列：祭坛顶部主料（@item_import_0），暗屏槽叠加暖金细内框区分
        var centerCol = new $UIElement()
        centerCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        centerCol.layout(function (l) { l.width(24).gapAll(1) })

        var centerTitle = new $Label()
        centerTitle.setText($Component.literal('§6主料'))
        centerCol.addChild(centerTitle)

        var centerFrame = new $UIElement()
        centerFrame.setId('altar_center_frame')
        centerFrame.layout(function (l) { l.paddingAll(0) })
        centerFrame.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        var centerSlot = $ItemRecipeCap.CAP.createXEITemplate()
        centerSlot.setId('@item_import_0')
        centerFrame.addChild(centerSlot)
        centerCol.addChild(centerFrame)
        demoPanel.addChild(centerCol)

        // 中列：合并后的外围基座辅料（4 列 × 2 行 = 8 格，宽 75px ≤ 76px，@item_import_1..8，未使用空槽自动隐藏）
        var outerCol = new $UIElement()
        outerCol.layout(function (l) { l.width(76).gapAll(1) })

        var outerTitle = new $Label()
        outerTitle.setId('lbl_jei_outer_title')
        outerTitle.setText($Component.literal(isAwakening ? '§6觉醒基座' : '§7注魔基座'))
        outerCol.addChild(outerTitle)

        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(1) })
        for (var r = 0; r < 2; r++) {
            var rBox = new $UIElement()
            rBox.setId('altar_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < 4; c++) {
                var idx = 1 + r * 4 + c
                var slot = $ItemRecipeCap.CAP.createXEITemplate()
                slot.setId('@item_import_' + idx)
                rBox.addChild(slot)
            }
            inGrid.addChild(rBox)
        }
        outerCol.addChild(inGrid)
        demoPanel.addChild(outerCol)

        // 干净的进度箭头（无默认 Label）
        demoPanel.addChild(makeCleanArrowBar(18, 14))

        // 右列：产出成品槽 + 耗时小字
        var outCol = new $UIElement()
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(32).gapAll(1) })

        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        outCol.addChild(outSlot)

        var timeLbl = new $Label()
        timeLbl.setId('lbl_jei_time')
        timeLbl.setText($Component.literal('§74.0s'))
        outCol.addChild(timeLbl)
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        // 下方 2 层 7px 蠕动细条（与屏内等宽 170px）
        display.addChild(makeThinBarBlock('bar_jei_source', 'lbl_jei_source', SOURCE_BAR_XP, '§d魔源 §f0 Source', 170, 1))
        display.addChild(makeThinBarBlock('bar_jei_mana', 'lbl_jei_mana', MANA_BAR_XP, '§b魔力 §f0 Mana', 170, 1))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    // 为星火原始窑与微光育苗箱构建 GTL 主控内置工作台界面（免仓口直放直取，支持漏斗/溜槽自动化）
    function makePrimitiveKilnControllerUI(inTrait, outTrait) {
        var inPfx = inTrait.uiId()
        var outPfx = outTrait.uiId()
        var root = new $UIElement()
        root.setId('primitive_kiln_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab('星火原始窑', '16'))

        var frame = makeGtlDisplayFrame()
        var display = frame.display

        var workRow = new $UIElement()
        workRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        workRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        workRow.lss('justify-content', 'center', $StyleOrigin.INLINE)
        workRow.layout(function (l) { l.width(154).paddingTop(5).paddingBottom(4).gapAll(8) })
        workRow.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var inGroup = new $UIElement()
        inGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        inGroup.layout(function (l) { l.gapAll(2) })
        for (var i = 0; i < 3; i++) {
            var sIn = new $ItemSlot()
            sIn.setId(inPfx + '_' + i)
            inGroup.addChild(sIn)
        }
        workRow.addChild(inGroup)

        workRow.addChild(makeCleanArrowBar(22, 16))

        var outGroup = new $UIElement()
        outGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        outGroup.layout(function (l) { l.gapAll(2) })
        for (var o = 0; o < 2; o++) {
            var sOut = new $ItemSlot()
            sOut.setId(outPfx + '_' + o)
            outGroup.addChild(sOut)
        }
        workRow.addChild(outGroup)

        display.addChild(workRow)

        var hint = new $Label()
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal('§7并列焖烧 · 支持漏斗与溜槽直连主控'))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        return $UITemplate.of(root)
    }

    function makeGlimmerNurseryControllerUI(inTrait, outTrait) {
        var inPfx = inTrait.uiId()
        var outPfx = outTrait.uiId()
        var root = new $UIElement()
        root.setId('glimmer_nursery_ui')
        root.layout(function (l) { l.width(184).paddingAll(6).gapAll(5) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        root.addChild(makeGtlTitleTab('微光育苗箱', '16'))

        var frame = makeGtlDisplayFrame()
        var display = frame.display

        var workRow = new $UIElement()
        workRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        workRow.lss('align-items', 'center', $StyleOrigin.INLINE)
        workRow.lss('justify-content', 'center', $StyleOrigin.INLINE)
        workRow.layout(function (l) { l.width(154).paddingTop(3).paddingBottom(2).gapAll(10) })
        workRow.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var inGroup = new $UIElement()
        inGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        inGroup.layout(function (l) { l.gapAll(3) })
        for (var i = 0; i < 2; i++) {
            var sIn = new $ItemSlot()
            sIn.setId(inPfx + '_' + i)
            inGroup.addChild(sIn)
        }
        workRow.addChild(inGroup)

        workRow.addChild(makeCleanArrowBar(22, 16))

        var outGrid = new $UIElement()
        outGrid.layout(function (l) { l.gapAll(2) })
        for (var r = 0; r < 2; r++) {
            var oRow = new $UIElement()
            oRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            oRow.layout(function (l) { l.gapAll(2) })
            for (var c = 0; c < 2; c++) {
                var sOut = new $ItemSlot()
                sOut.setId(outPfx + '_' + (r * 2 + c))
                oRow.addChild(sOut)
            }
            outGrid.addChild(oRow)
        }
        workRow.addChild(outGrid)

        display.addChild(workRow)

        var hint = new $Label()
        hint.layout(function (l) { l.width(154).height(11) })
        hint.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        hint.setText($Component.literal('§a母种零消耗 §7· 投骨粉或粪肥四倍速催熟'))
        display.addChild(hint)

        root.addChild(frame.bezel)
        root.addChild(makeInventoryCard())
        return $UITemplate.of(root)
    }

    function makePrimitiveKilnRecipeUI() {
        var root = new $UIElement()
        root.setId('recipe_ui')
        root.layout(function (l) { l.width(176).height(68).paddingAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(168).height(60).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(160).height(52).paddingAll(4).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var row = new $UIElement()
        row.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        row.lss('align-items', 'center', $StyleOrigin.INLINE)
        row.lss('justify-content', 'center', $StyleOrigin.INLINE)
        row.layout(function (l) { l.width(152).gapAll(6) })

        var inGroup = new $UIElement()
        inGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        inGroup.layout(function (l) { l.gapAll(2) })
        for (var i = 0; i < 3; i++) {
            var sIn = $ItemRecipeCap.CAP.createXEITemplate()
            sIn.setId('@item_import_' + i)
            inGroup.addChild(sIn)
        }
        row.addChild(inGroup)

        row.addChild(makeCleanArrowBar(20, 16))

        var outGroup = new $UIElement()
        outGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        outGroup.layout(function (l) { l.gapAll(2) })
        for (var o = 0; o < 2; o++) {
            var sOut = $ItemRecipeCap.CAP.createXEITemplate()
            sOut.setId('@item_export_' + o)
            outGroup.addChild(sOut)
        }
        row.addChild(outGroup)
        display.addChild(row)

        var timeLbl = new $Label()
        timeLbl.setId('lbl_jei_time')
        timeLbl.layout(function (l) { l.width(152).height(11) })
        timeLbl.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        timeLbl.setText($Component.literal('§7星火焖烧 · 耗时 8.0s'))
        display.addChild(timeLbl)

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    function makeGlimmerNurseryRecipeUI() {
        var root = new $UIElement()
        root.setId('recipe_ui')
        root.layout(function (l) { l.width(176).height(84).paddingAll(4) })
        root.style(function (s) { s.backgroundTexture(GTL_CHASSIS_BG) })

        var bezel = new $UIElement()
        bezel.setId('cmnh_gtl_bezel')
        bezel.layout(function (l) { l.width(168).height(76).paddingAll(4) })
        bezel.style(function (s) { s.backgroundTexture(GTL_BEZEL_BG) })

        var display = new $UIElement()
        display.setId('cmnh_gtl_display')
        display.lss('align-items', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(160).height(68).paddingAll(4).gapAll(3) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var row = new $UIElement()
        row.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        row.lss('align-items', 'center', $StyleOrigin.INLINE)
        row.lss('justify-content', 'center', $StyleOrigin.INLINE)
        row.layout(function (l) { l.width(152).gapAll(8) })

        var inGroup = new $UIElement()
        inGroup.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        inGroup.layout(function (l) { l.gapAll(3) })
        for (var i = 0; i < 2; i++) {
            var sIn = $ItemRecipeCap.CAP.createXEITemplate()
            sIn.setId('@item_import_' + i)
            inGroup.addChild(sIn)
        }
        row.addChild(inGroup)

        row.addChild(makeCleanArrowBar(20, 16))

        var outGrid = new $UIElement()
        outGrid.layout(function (l) { l.gapAll(2) })
        for (var r = 0; r < 2; r++) {
            var oRow = new $UIElement()
            oRow.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            oRow.layout(function (l) { l.gapAll(2) })
            for (var c = 0; c < 2; c++) {
                var sOut = $ItemRecipeCap.CAP.createXEITemplate()
                sOut.setId('@item_export_' + (r * 2 + c))
                oRow.addChild(sOut)
            }
            outGrid.addChild(oRow)
        }
        row.addChild(outGrid)
        display.addChild(row)

        var timeLbl = new $Label()
        timeLbl.setId('lbl_jei_time')
        timeLbl.layout(function (l) { l.width(152).height(11) })
        timeLbl.textStyle(function (s) {
            s.textAlignHorizontal($Horizontal.CENTER)
            s.textAlignVertical($Vertical.CENTER)
        })
        timeLbl.setText($Component.literal('§a微光常驻培育 §7· 耗时 20.0s'))
        display.addChild(timeLbl)

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    // 1. 注册「星穹祭坛半成品」物品
    StartupEvents.registry('item', function (event) {
        event.create('starlight_altar_core')
            .displayName('星穹祭坛半成品')
            .rarity('epic')
            .maxStackSize(16)
            .tooltip('§d星穹祭坛核心组件，用于装配注魔与觉醒祭坛')
    })

    // 2. 注册 3 个 MBD2 配方类型
    MBDRegistryEvents.recipeType(function (event) {
        var ghRt = event.createRecipeType(rl('cmnh:starlight_greenhouse'))
        ghRt.setUiTemplate(makeGreenhouseRecipeUI())
        ghRt.setUiSize($Size.of(184, 134))

        var infRt = event.createRecipeType(rl('cmnh:starlight_infusion_altar'))
        infRt.setUiTemplate(makeAltarRecipeUI(false))
        infRt.setUiSize($Size.of(194, 116))

        var awkRt = event.createRecipeType(rl('cmnh:starlight_awakening_altar'))
        awkRt.setUiTemplate(makeAltarRecipeUI(true))
        awkRt.setUiSize($Size.of(194, 116))

        var kilnRt = event.createRecipeType(rl('cmnh:starfire_primitive_kiln'))
        kilnRt.setUiTemplate(makePrimitiveKilnRecipeUI())
        kilnRt.setUiSize($Size.of(176, 68))

        var nurseryRt = event.createRecipeType(rl('cmnh:glimmer_nursery'))
        nurseryRt.setUiTemplate(makeGlimmerNurseryRecipeUI())
        nurseryRt.setUiSize($Size.of(176, 84))
    })

    // 通用半球形穹顶星穹温室体素生成函数（6 连通严丝合缝，y=0 外圈 P 任意换仓、内部整片满铺 D 耕地无中心水格，y=1 正面 3×2 门框中置主控 C，顶点 L 铜灯，子午线 F 拱肋，四象限 G 玻璃）
    function buildGreenhouseDomeAisles(R, T) {
        function inside(dx, y, dz) {
            return y >= 0 && (dx * dx + y * y + dz * dz <= T)
        }
        function isShell(dx, y, dz) {
            if (!inside(dx, y, dz)) return false
            return !inside(dx + 1, y, dz)
                || !inside(dx - 1, y, dz)
                || !inside(dx, y + 1, dz)
                || !inside(dx, y, dz + 1)
                || !inside(dx, y, dz - 1)
        }
        var aisles = []
        for (var z = 0; z <= 2 * R; z++) {
            var dz = z - R
            var rows = []
            for (var y = 0; y <= R; y++) {
                var chars = []
                for (var x = 0; x <= 2 * R; x++) {
                    var dx = x - R
                    var ch = ' '
                    if (!inside(dx, y, dz)) {
                        ch = ' '
                    } else if (y === 0) {
                        if (isShell(dx, y, dz)) ch = 'P'
                        else ch = 'D'
                    } else {
                        if (!isShell(dx, y, dz)) ch = ' '
                        else if (y === 1 && dz === R && dx === 0) ch = 'C'
                        else if (y === 1 && dz === R && Math.abs(dx) === 1) ch = 'P'
                        else if (dx === 0 && dz === 0 && y === R) ch = 'L'
                        else if (dx === 0 || dz === 0) ch = 'F'
                        else ch = 'G'
                    }
                    chars.push(ch)
                }
                rows[y] = chars.join('')
            }
            aisles.push(rows)
        }
        return aisles
    }

    // 构造 15×6×15 三层 360° 完全对称圆形祭坛切片（z=0..14；祭坛本体 C 在顶层正中央 dx=0,dz=0,y=3；底层外围 38<=r^2<=53 全圈均可任意替换仓口）
    function buildAltarAisles(isAwakening) {
        var aisles = []
        for (var z = 0; z < 15; z++) {
            var dz = z - 7
            var rows = []
            for (var y = 0; y < 6; y++) {
                var chars = []
                for (var x = 0; x < 15; x++) {
                    var dx = x - 7
                    var r2 = dx * dx + dz * dz
                    var adx = Math.abs(dx)
                    var adz = Math.abs(dz)
                    var ch = ' '
                    if (y === 0) {
                        if (r2 <= 53) {
                            if (r2 >= 38) ch = (dx === 0 || dz === 0 || adx === adz) ? 'M' : 'A'
                            else ch = 'L'
                        }
                    } else if (y === 1) {
                        if (adx === 4 && adz === 4) ch = 'W'
                        else if ((adx === 6 && dz === 0) || (dx === 0 && adz === 6) || (adx === 5 && adz === 5)) ch = 'D'
                        else if (r2 <= 26) ch = r2 >= 18 ? ((dx === 0 || dz === 0 || adx === adz) ? 'K' : 'B') : 'R'
                    } else if (y === 2) {
                        if (adx === 4 && adz === 4) ch = 'W'
                        else if ((adx === 4 && dz === 0) || (dx === 0 && adz === 4)) ch = isAwakening ? 'V' : 'D'
                        else if (adx === 3 && adz === 3) ch = 'D'
                        else if (r2 <= 10) {
                            if (dx === 0 && dz === 0) ch = 'P'
                            else if ((dx === 0 || dz === 0) && r2 <= 4) ch = 'G'
                            else ch = 'T'
                        }
                    } else if (y === 3) {
                        if (dx === 0 && dz === 0) ch = 'C'
                        else if (adx === 4 && adz === 4) ch = 'W'
                    } else if (y === 4) {
                        if (adx === 4 && adz === 4) ch = 'E'
                    } else if (y === 5) {
                        if (adx === 4 && adz === 4) ch = 'Y'
                    }
                    chars.push(ch)
                }
                rows[y] = chars.join('')
            }
            aisles.push(rows)
        }
        return aisles
    }

    // 为 JEI 多方块 3D 预览生成强类型 Java MultiblockShapeInfo[]（由 CurvyMagic 桥接，绕开 KubeJS 类过滤器与 Rhino 泛型数组擦除问题）
    function makeShapeInfoFactory(getPatternFn, aisleCount) {
        return $Mbd2ShapeInfoBridge.singlePreviewFactory(getPatternFn, aisleCount)
    }

    // 祭坛本体顶部中心主物品槽（1 格上限 1，支持漏斗/管道自动化 + 顶部悬浮旋转渲染）
    function makeAltarCenterItemTrait() {
        var trait = new $ItemSlotTraitDef()
        trait.setName('center_item')
        trait.setSlotSize(1)
        trait.setSlotLimit(1)
        trait.setDropItems(true)
        trait.setRecipeHandlerIO($IO.NONE)
        trait.getCapabilityIO().setAllIO($IO.BOTH)
        var fr = trait.getItemRendererSettings()
        fr.setEnable(true)
        fr.setPosition(new $Vector3f(0.5, 1.28, 0.5))
        fr.setScale(new $Vector3f(0.75, 0.75, 0.75))
        fr.setSpin(1.0)
        fr.setRenderStack(false)
        fr.setRotateOrientation(false)
        return trait
    }

    var ALTAR_SHAPE = null
    function getAltarShape() {
        if (ALTAR_SHAPE != null) return ALTAR_SHAPE
        var s = $Block.box(0, 0, 0, 16, 6, 16)
        s = $Shapes.join(s, $Block.box(2, 6, 2, 14, 10, 14), $BooleanOp.OR)
        s = $Shapes.join(s, $Block.box(4, 10, 4, 12, 12, 12), $BooleanOp.OR)
        s = $Shapes.join(s, $Block.box(1, 12, 1, 15, 15, 15), $BooleanOp.OR)
        ALTAR_SHAPE = s.optimize()
        return ALTAR_SHAPE
    }

    function createAltarRootState(modelIdStr) {
        var modelRl = rl(modelIdStr)
        return $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(modelRl) })
            .shape(getAltarShape())
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working.child('waiting')
                    })
                    .child('suspend')
            })
            .build()
    }

    function registerPartMachine(idStr, modelIdStr, overlayModelIdStr, tooltips, traitList, customUiTemplate) {
        var id = rl(idStr)
        var rootState = $StateMachine.createSingleDefault(
            function () { return $MachineState.baseBuilder() },
            $Mbd2HatchRendererBridge.create(modelIdStr, overlayModelIdStr)
        )
        var def = $MBDMachineDefinition.builder()
            .id(id)
            .rootState(rootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(tooltips)).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(customUiTemplate || makeTraitUI(traitList, true))
                    .build()
                for (var i = 0; i < traitList.length; i++) {
                    settings.addTraitDefinition(traitList[i])
                }
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder().enable(false).build())
            .partSettings(function () {
                return $ConfigPartSettings.builder().enable(true).build()
            })
            .build()
        $MBDRegistries.MACHINE_DEFINITIONS.register(id, def)
        return def
    }

    // 3. 注册 6 个通用 MBD2 仓口 + 3 座 MBD2 多方块主机
    MBDRegistryEvents.machine(function () {
        // ── A. 四阶（小型 / 中型 / 大型 / 巨型）星穹输入输出仓口、五合一星穹输入总成 + 1:1 自适应星穹种植仓 ──
        var HATCH_TIERS = [
            { prefix: '',    titlePre: '小型', itemCols: 3, itemRows: 3, itemSlots: 9,  asmCols: 3, asmRows: 3, asmSlots: 9,  fluidCap: 32000,   fluidTxt: '32 B',    fluidShort: '32B',   feCap: 1000000,  feRate: 65536,   feTxt: '1.00M FE',  feShort: '1M',   srcCap: 20000,   srcTxt: '20.0K Source', srcShort: '20K',   manaCap: 200000,   manaTxt: '200.0K Mana', manaShort: '200K' },
            { prefix: 'mv_', titlePre: '中型', itemCols: 9, itemRows: 3, itemSlots: 27, asmCols: 9, asmRows: 2, asmSlots: 18, fluidCap: 128000,  fluidTxt: '128 B',   fluidShort: '128B',  feCap: 4000000,  feRate: 262144,  feTxt: '4.00M FE',  feShort: '4M',   srcCap: 80000,   srcTxt: '80.0K Source', srcShort: '80K',   manaCap: 800000,   manaTxt: '800.0K Mana', manaShort: '800K' },
            { prefix: 'hv_', titlePre: '大型', itemCols: 9, itemRows: 6, itemSlots: 54, asmCols: 9, asmRows: 3, asmSlots: 27, fluidCap: 512000,  fluidTxt: '512 B',   fluidShort: '512B',  feCap: 16000000, feRate: 1048576, feTxt: '16.00M FE', feShort: '16M',  srcCap: 320000,  srcTxt: '320.0K Source', srcShort: '320K', manaCap: 3200000,  manaTxt: '3.20M Mana',  manaShort: '3.2M' },
            { prefix: 'ev_', titlePre: '巨型', itemCols: 9, itemRows: 9, itemSlots: 81, asmCols: 9, asmRows: 4, asmSlots: 36, fluidCap: 2048000, fluidTxt: '2,048 B', fluidShort: '2048B', feCap: 64000000, feRate: 4194304, feTxt: '64.00M FE', feShort: '64M',  srcCap: 1280000, srcTxt: '1.28M Source', srcShort: '1.28M', manaCap: 12800000, manaTxt: '12.80M Mana', manaShort: '12.8M' }
        ]

        var ALL_GREENHOUSE_IO_HATCH_IDS = []
        var ALL_ALTAR_MAGIC_HATCH_IDS = []
        var ALL_NURSERY_HATCH_IDS = []

        for (var hti = 0; hti < HATCH_TIERS.length; hti++) {
            var ht = HATCH_TIERS[hti]
            var pfx = ht.prefix
            var tPre = ht.titlePre

            var itemInId = 'cmnh:' + pfx + 'item_input_hatch'
            ALL_NURSERY_HATCH_IDS.push(itemInId)
            var itemInTrait = new $ItemSlotTraitDef()
            itemInTrait.setName('item_in')
            itemInTrait.setSlotSize(ht.itemSlots)
            itemInTrait.setRecipeHandlerIO($IO.IN)
            itemInTrait.getCapabilityIO().setAllIO($IO.IN)
            registerPartMachine(
                itemInId,
                'cmnh:block/' + pfx + 'item_input_hatch',
                'cmnh:block/overlay/' + pfx + 'item_input_cube',
                ['§7星穹多方块物品输入接口，内置 ' + ht.itemSlots + ' 格缓存§r'],
                [itemInTrait],
                makeItemHatchUI(itemInTrait, 'item_in_hatch_ui', tPre + '星穹物品输入仓', '§7多方块物品输入缓存 · ' + ht.itemSlots + ' 格', ht.itemCols, ht.itemRows)
            )

            var itemOutId = 'cmnh:' + pfx + 'item_output_hatch'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(itemOutId)
            ALL_NURSERY_HATCH_IDS.push(itemOutId)
            var itemOutTrait = new $ItemSlotTraitDef()
            itemOutTrait.setName('item_out')
            itemOutTrait.setSlotSize(ht.itemSlots)
            itemOutTrait.setRecipeHandlerIO($IO.OUT)
            itemOutTrait.getCapabilityIO().setAllIO($IO.OUT)
            registerPartMachine(
                itemOutId,
                'cmnh:block/' + pfx + 'item_output_hatch',
                'cmnh:block/overlay/' + pfx + 'item_output_cube',
                ['§7星穹多方块物品输出接口，内置 ' + ht.itemSlots + ' 格缓存§r'],
                [itemOutTrait],
                makeItemHatchUI(itemOutTrait, 'item_out_hatch_ui', tPre + '星穹物品输出仓', '§7多方块物品输出缓存 · ' + ht.itemSlots + ' 格', ht.itemCols, ht.itemRows)
            )

            var fluidInId = 'cmnh:' + pfx + 'fluid_input_hatch'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(fluidInId)
            var fluidInTrait = new $FluidTankTraitDef()
            fluidInTrait.setName('fluid_in')
            fluidInTrait.setTankSize(1)
            fluidInTrait.setCapacity(ht.fluidCap)
            fluidInTrait.setRecipeHandlerIO($IO.IN)
            fluidInTrait.getCapabilityIO().setAllIO($IO.IN)
            fluidInTraitRefs.push(fluidInTrait)
            registerPartMachine(
                fluidInId,
                'cmnh:block/' + pfx + 'fluid_input_hatch',
                'cmnh:block/overlay/' + pfx + 'fluid_input_cube',
                ['§7星穹多方块流体输入接口，容量 ' + ht.fluidTxt + '§r'],
                [fluidInTrait],
                makeFluidHatchUI(tPre + '星穹流体输入仓', '§9水源 §f0 mB §7/ ' + ht.fluidTxt)
            )

            var energyInId = 'cmnh:' + pfx + 'energy_input_hatch'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(energyInId)
            var energyInTrait = new $FETraitDef()
            energyInTrait.setName('energy_in')
            energyInTrait.setCapacity(ht.feCap)
            energyInTrait.setMaxReceive(ht.feRate)
            energyInTrait.setMaxExtract(ht.feRate)
            energyInTrait.setRecipeHandlerIO($IO.IN)
            energyInTrait.getCapabilityIO().setAllIO($IO.IN)
            registerPartMachine(
                energyInId,
                'cmnh:block/' + pfx + 'energy_input_hatch',
                'cmnh:block/overlay/' + pfx + 'energy_input_cube',
                ['§7星穹多方块能量输入接口，容量 ' + ht.feTxt + '§r'],
                [energyInTrait],
                makeSingleBarHatchUI(
                    'energy_hatch_ui', tPre + '星穹能量输入仓',
                    'bar_energy_hatch', 'lbl_energy_hatch', ENERGY_BAR_XP,
                    '§a电力 §f0 §7/ ' + ht.feTxt,
                    '§7接入任意 FE 能源线缆供电'
                )
            )

            var sourceInId = 'cmnh:' + pfx + 'source_input_hatch'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(sourceInId)
            ALL_ALTAR_MAGIC_HATCH_IDS.push(sourceInId)
            var sourceInTrait = new $SourceTraitDef()
            sourceInTrait.setName('source_in')
            sourceInTrait.setCapacity(ht.srcCap)
            sourceInTrait.setMaxReceive(ht.srcCap)
            sourceInTrait.setMaxExtract(ht.srcCap)
            sourceInTrait.setExposeToDevices(true)
            sourceInTrait.setRecipeHandlerIO($IO.IN)
            sourceInTrait.getCapabilityIO().setAllIO($IO.IN)
            registerPartMachine(
                sourceInId,
                'cmnh:block/' + pfx + 'source_input_hatch',
                'cmnh:block/overlay/' + pfx + 'source_input_cube',
                ['§7星穹多方块魔源输入接口，容量 ' + ht.srcTxt + '§r'],
                [sourceInTrait],
                makeSingleBarHatchUI(
                    'source_hatch_ui', tPre + '星穹魔源输入仓',
                    'bar_source_hatch', 'lbl_source_hatch', SOURCE_BAR_XP,
                    '§d魔源 §f0 §7/ ' + ht.srcTxt,
                    '§7支持魔源中转器、魔源罐与魔源管道'
                )
            )

            var manaInId = 'cmnh:' + pfx + 'mana_input_hatch'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(manaInId)
            ALL_ALTAR_MAGIC_HATCH_IDS.push(manaInId)
            var manaInTrait = new $FluidTankTraitDef()
            manaInTrait.setName('mana_in')
            manaInTrait.setTankSize(1)
            manaInTrait.setCapacity(ht.manaCap)
            manaInTrait.setRecipeHandlerIO($IO.IN)
            manaInTrait.getCapabilityIO().setAllIO($IO.IN)
            manaInTraitRefs.push(manaInTrait)
            registerPartMachine(
                manaInId,
                'cmnh:block/' + pfx + 'mana_input_hatch',
                'cmnh:block/overlay/' + pfx + 'mana_input_cube',
                ['§7星穹多方块魔力输入接口，容量 ' + ht.manaTxt + '§r'],
                [manaInTrait],
                makeSingleBarHatchUI(
                    'mana_hatch_ui', tPre + '星穹魔力输入仓',
                    'bar_mana_hatch', 'lbl_mana_hatch', MANA_BAR_XP,
                    '§b魔力 §f0 §7/ ' + ht.manaTxt,
                    '§7支持魔力发射器直充与弯曲魔力管道'
                )
            )

            var inputAsmId = 'cmnh:' + pfx + 'input_assembly'
            ALL_GREENHOUSE_IO_HATCH_IDS.push(inputAsmId)
            ALL_ALTAR_MAGIC_HATCH_IDS.push(inputAsmId)
            ALL_NURSERY_HATCH_IDS.push(inputAsmId)

            var asmItemTrait = new $ItemSlotTraitDef()
            asmItemTrait.setName('item_in')
            asmItemTrait.setSlotSize(ht.asmSlots)
            asmItemTrait.setRecipeHandlerIO($IO.IN)
            asmItemTrait.getCapabilityIO().setAllIO($IO.IN)

            var asmFluidTrait = new $FluidTankTraitDef()
            asmFluidTrait.setName('fluid_in')
            asmFluidTrait.setTankSize(1)
            asmFluidTrait.setCapacity(ht.fluidCap)
            asmFluidTrait.setRecipeHandlerIO($IO.IN)
            asmFluidTrait.getCapabilityIO().setAllIO($IO.IN)
            fluidInTraitRefs.push(asmFluidTrait)

            var asmEnergyTrait = new $FETraitDef()
            asmEnergyTrait.setName('energy_in')
            asmEnergyTrait.setCapacity(ht.feCap)
            asmEnergyTrait.setMaxReceive(ht.feRate)
            asmEnergyTrait.setMaxExtract(ht.feRate)
            asmEnergyTrait.setRecipeHandlerIO($IO.IN)
            asmEnergyTrait.getCapabilityIO().setAllIO($IO.IN)

            var asmSourceTrait = new $SourceTraitDef()
            asmSourceTrait.setName('source_in')
            asmSourceTrait.setCapacity(ht.srcCap)
            asmSourceTrait.setMaxReceive(ht.srcCap)
            asmSourceTrait.setMaxExtract(ht.srcCap)
            asmSourceTrait.setExposeToDevices(true)
            asmSourceTrait.setRecipeHandlerIO($IO.IN)
            asmSourceTrait.getCapabilityIO().setAllIO($IO.IN)

            var asmManaTrait = new $FluidTankTraitDef()
            asmManaTrait.setName('mana_in')
            asmManaTrait.setTankSize(1)
            asmManaTrait.setCapacity(ht.manaCap)
            asmManaTrait.setRecipeHandlerIO($IO.IN)
            asmManaTrait.getCapabilityIO().setAllIO($IO.IN)
            manaInTraitRefs.push(asmManaTrait)

            registerPartMachine(
                inputAsmId,
                'cmnh:block/' + pfx + 'input_assembly',
                'cmnh:block/overlay/' + pfx + 'input_assembly_cube',
                [
                    '§b五合一星穹多方块复合输入总成§r',
                    '§7单格集成物品 ' + ht.asmSlots + ' 格 · 流体 ' + ht.fluidTxt + ' · 电力 ' + ht.feTxt + '§r',
                    '§7同步内置魔源 ' + ht.srcTxt + ' · 魔力 ' + ht.manaTxt + '，支持同格多管与 ME 总线直连§r'
                ],
                [asmItemTrait, asmFluidTrait, asmEnergyTrait, asmSourceTrait, asmManaTrait],
                makeInputAssemblyUI(
                    asmItemTrait, tPre + '星穹输入总成',
                    ht.asmCols, ht.asmRows,
                    ht.srcShort, ht.manaShort, ht.feShort, ht.fluidShort
                )
            )
        }

        var plantingTrait = new $ItemSlotTraitDef()
        plantingTrait.setName('seed_in')
        plantingTrait.setSlotSize(81)
        plantingTrait.setSlotLimit(1)
        // MBD2 21.1.3 ItemHandlerWrapper 反向语义：allowSameItems=false 才允许不同槽位放入同一种子
        plantingTrait.setAllowSameItems(false)
        plantingTrait.setRecipeHandlerIO($IO.IN)
        plantingTrait.getCapabilityIO().setAllIO($IO.IN)
        plantingTraitRef = plantingTrait
        global.CMNH_PLANTING_TRAIT_REF.put('trait', plantingTrait)
        registerPartMachine('cmnh:planting_hatch', 'cmnh:block/planting_hatch', 'cmnh:block/overlay/planting_cube', [
            '§a星穹温室自适应 1:1 俯视方形种子仓§r',
            '§7自动按所连温室满耕地规模展开 25 / 49 / 81 格，每座温室限装 1 个§r'
        ], [plantingTrait], makePlantingHatchUI(plantingTrait))

        // ── B. 小 / 中 / 大三级方形满耕地星穹温室（H1/H2/H3，与 K1/N1 共享蓝图构建器） ──
        var CMNH_MBD2_BLUEPRINTS = {
        "H1": {
                "modelId": "cmnh:block/starlight_greenhouse",
                "activeModelId": "cmnh:block/starlight_greenhouse_active",
                "level": 1,
                "title": "小型星穹温室",
                "tooltips": [
                        "§a25 格方形满耕地小型灵植温室控制器§r",
                        "§7可培育 1~2 阶灵植与基础作物，按种植仓摆种格数并行产出§r"
                ],
                "code": "H1",
                "id": "cmnh:starlight_greenhouse",
                "size": [
                        7,
                        4,
                        7
                ],
                "controller": [
                        3,
                        1,
                        6
                ],
                "palette": {
                        "g": "create:framed_glass",
                        "d": "minecraft:farmland",
                        "l": "minecraft:copper_bulb",
                        "P": "create:polished_cut_andesite",
                        "C": "cmnh:starlight_greenhouse",
                        "b": "create:polished_cut_andesite"
                },
                "pad": {
                        "shell": "create:polished_cut_andesite",
                        "display": [
                                "create:polished_cut_andesite"
                        ],
                        "allow": [
                                "cmnh:item_output_hatch",
                                "cmnh:fluid_input_hatch",
                                "cmnh:energy_input_hatch",
                                "cmnh:source_input_hatch",
                                "cmnh:mana_input_hatch",
                                "cmnh:input_assembly",
                                "cmnh:mv_item_output_hatch",
                                "cmnh:mv_fluid_input_hatch",
                                "cmnh:mv_energy_input_hatch",
                                "cmnh:mv_source_input_hatch",
                                "cmnh:mv_mana_input_hatch",
                                "cmnh:mv_input_assembly",
                                "cmnh:hv_item_output_hatch",
                                "cmnh:hv_fluid_input_hatch",
                                "cmnh:hv_energy_input_hatch",
                                "cmnh:hv_source_input_hatch",
                                "cmnh:hv_mana_input_hatch",
                                "cmnh:hv_input_assembly",
                                "cmnh:ev_item_output_hatch",
                                "cmnh:ev_fluid_input_hatch",
                                "cmnh:ev_energy_input_hatch",
                                "cmnh:ev_source_input_hatch",
                                "cmnh:ev_mana_input_hatch",
                                "cmnh:ev_input_assembly",
                                "cmnh:planting_hatch"
                        ]
                },
                "padExtra": [
                        "tfmg:steel_casing"
                ],
                "symbolVariants": {
                        "d": [
                                "minecraft:farmland",
                                "mysticalagriculture:inferium_farmland",
                                "mysticalagriculture:prudentium_farmland",
                                "mysticalagriculture:tertium_farmland",
                                "mysticalagriculture:imperium_farmland",
                                "mysticalagriculture:supremium_farmland",
                                "mysticalagradditions:insanium_farmland"
                        ],
                        "g": [
                                "#c:glass_blocks"
                        ],
                        "l": [
                                "minecraft:copper_bulb",
                                "minecraft:exposed_copper_bulb",
                                "minecraft:weathered_copper_bulb",
                                "minecraft:oxidized_copper_bulb"
                        ]
                },
                "limitedPadBlock": "cmnh:planting_hatch",
                "limitedPadMax": 1,
                "layers": [
                        [
                                "PPPPPPP",
                                "PdddddP",
                                "PdddddP",
                                "PdddddP",
                                "PdddddP",
                                "PdddddP",
                                "PPPPPPP"
                        ],
                        [
                                "bgggggb",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "bgbCbgb"
                        ],
                        [
                                "bgggggb",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "g.....g",
                                "bgggggb"
                        ],
                        [
                                "bbbbbbb",
                                "bgggggb",
                                "bgggggb",
                                "bgglggb",
                                "bgggggb",
                                "bgggggb",
                                "bbbbbbb"
                        ]
                ]
        },
        "H2": {
                "modelId": "cmnh:block/medium_starlight_greenhouse",
                "activeModelId": "cmnh:block/medium_starlight_greenhouse_active",
                "level": 2,
                "title": "中型星穹温室",
                "tooltips": [
                        "§b49 格方形满耕地中型灵植温室控制器§r",
                        "§7解锁 3~4 阶灵植，1~2 阶单格提高一倍并行§r"
                ],
                "code": "H2",
                "id": "cmnh:medium_starlight_greenhouse",
                "size": [
                        9,
                        5,
                        9
                ],
                "controller": [
                        4,
                        1,
                        8
                ],
                "palette": {
                        "g": "create:framed_glass",
                        "d": "minecraft:farmland",
                        "l": "minecraft:copper_bulb",
                        "P": "create:industrial_iron_block",
                        "C": "cmnh:medium_starlight_greenhouse",
                        "b": "create:industrial_iron_block"
                },
                "pad": {
                        "shell": "create:industrial_iron_block",
                        "display": [
                                "create:industrial_iron_block"
                        ],
                        "allow": [
                                "cmnh:item_output_hatch",
                                "cmnh:fluid_input_hatch",
                                "cmnh:energy_input_hatch",
                                "cmnh:source_input_hatch",
                                "cmnh:mana_input_hatch",
                                "cmnh:input_assembly",
                                "cmnh:mv_item_output_hatch",
                                "cmnh:mv_fluid_input_hatch",
                                "cmnh:mv_energy_input_hatch",
                                "cmnh:mv_source_input_hatch",
                                "cmnh:mv_mana_input_hatch",
                                "cmnh:mv_input_assembly",
                                "cmnh:hv_item_output_hatch",
                                "cmnh:hv_fluid_input_hatch",
                                "cmnh:hv_energy_input_hatch",
                                "cmnh:hv_source_input_hatch",
                                "cmnh:hv_mana_input_hatch",
                                "cmnh:hv_input_assembly",
                                "cmnh:ev_item_output_hatch",
                                "cmnh:ev_fluid_input_hatch",
                                "cmnh:ev_energy_input_hatch",
                                "cmnh:ev_source_input_hatch",
                                "cmnh:ev_mana_input_hatch",
                                "cmnh:ev_input_assembly",
                                "cmnh:planting_hatch"
                        ]
                },
                "padExtra": [
                        "tfmg:heavy_machinery_casing"
                ],
                "symbolVariants": {
                        "d": [
                                "minecraft:farmland",
                                "mysticalagriculture:inferium_farmland",
                                "mysticalagriculture:prudentium_farmland",
                                "mysticalagriculture:tertium_farmland",
                                "mysticalagriculture:imperium_farmland",
                                "mysticalagriculture:supremium_farmland",
                                "mysticalagradditions:insanium_farmland"
                        ],
                        "g": [
                                "#c:glass_blocks"
                        ],
                        "l": [
                                "minecraft:copper_bulb",
                                "minecraft:exposed_copper_bulb",
                                "minecraft:weathered_copper_bulb",
                                "minecraft:oxidized_copper_bulb"
                        ]
                },
                "limitedPadBlock": "cmnh:planting_hatch",
                "limitedPadMax": 1,
                "layers": [
                        [
                                "PPPPPPPPP",
                                "PdddddddP",
                                "PdddddddP",
                                "PdddddddP",
                                "PdddddddP",
                                "PdddddddP",
                                "PdddddddP",
                                "PdddddddP",
                                "PPPPPPPPP"
                        ],
                        [
                                "bgggggggb",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "bggbCbggb"
                        ],
                        [
                                "bgggggggb",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "bgggggggb"
                        ],
                        [
                                "bgggggggb",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "g.......g",
                                "bgggggggb"
                        ],
                        [
                                "bbbbbbbbb",
                                "bgggggggb",
                                "bgggggggb",
                                "bgggggggb",
                                "bggglgggb",
                                "bgggggggb",
                                "bgggggggb",
                                "bgggggggb",
                                "bbbbbbbbb"
                        ]
                ]
        },
        "H3": {
                "modelId": "cmnh:block/large_starlight_greenhouse",
                "activeModelId": "cmnh:block/large_starlight_greenhouse_active",
                "level": 3,
                "title": "大型星穹温室",
                "tooltips": [
                        "§d81 格方形满耕地大型灵植温室控制器§r",
                        "§7解锁 5~6 阶灵植，1~2 阶单格提高两倍并行，3~4 阶提高一倍并行§r"
                ],
                "code": "H3",
                "id": "cmnh:large_starlight_greenhouse",
                "size": [
                        11,
                        6,
                        11
                ],
                "controller": [
                        5,
                        1,
                        10
                ],
                "palette": {
                        "g": "create:framed_glass",
                        "d": "minecraft:farmland",
                        "l": "minecraft:copper_bulb",
                        "P": "create:polished_cut_calcite",
                        "C": "cmnh:large_starlight_greenhouse",
                        "b": "create:polished_cut_calcite"
                },
                "pad": {
                        "shell": "create:polished_cut_calcite",
                        "display": [
                                "create:polished_cut_calcite"
                        ],
                        "allow": [
                                "cmnh:item_output_hatch",
                                "cmnh:fluid_input_hatch",
                                "cmnh:energy_input_hatch",
                                "cmnh:source_input_hatch",
                                "cmnh:mana_input_hatch",
                                "cmnh:input_assembly",
                                "cmnh:mv_item_output_hatch",
                                "cmnh:mv_fluid_input_hatch",
                                "cmnh:mv_energy_input_hatch",
                                "cmnh:mv_source_input_hatch",
                                "cmnh:mv_mana_input_hatch",
                                "cmnh:mv_input_assembly",
                                "cmnh:hv_item_output_hatch",
                                "cmnh:hv_fluid_input_hatch",
                                "cmnh:hv_energy_input_hatch",
                                "cmnh:hv_source_input_hatch",
                                "cmnh:hv_mana_input_hatch",
                                "cmnh:hv_input_assembly",
                                "cmnh:ev_item_output_hatch",
                                "cmnh:ev_fluid_input_hatch",
                                "cmnh:ev_energy_input_hatch",
                                "cmnh:ev_source_input_hatch",
                                "cmnh:ev_mana_input_hatch",
                                "cmnh:ev_input_assembly",
                                "cmnh:planting_hatch"
                        ]
                },
                "padExtra": [
                        "mekanism:steel_casing"
                ],
                "symbolVariants": {
                        "d": [
                                "minecraft:farmland",
                                "mysticalagriculture:inferium_farmland",
                                "mysticalagriculture:prudentium_farmland",
                                "mysticalagriculture:tertium_farmland",
                                "mysticalagriculture:imperium_farmland",
                                "mysticalagriculture:supremium_farmland",
                                "mysticalagradditions:insanium_farmland"
                        ],
                        "g": [
                                "#c:glass_blocks"
                        ],
                        "l": [
                                "minecraft:copper_bulb",
                                "minecraft:exposed_copper_bulb",
                                "minecraft:weathered_copper_bulb",
                                "minecraft:oxidized_copper_bulb"
                        ]
                },
                "limitedPadBlock": "cmnh:planting_hatch",
                "limitedPadMax": 1,
                "layers": [
                        [
                                "PPPPPPPPPPP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PdddddddddP",
                                "PPPPPPPPPPP"
                        ],
                        [
                                "bgggggggggb",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "bgggbCbgggb"
                        ],
                        [
                                "bgggggggggb",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "bgggggggggb"
                        ],
                        [
                                "bgggggggggb",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "bgggggggggb"
                        ],
                        [
                                "bgggggggggb",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "g.........g",
                                "bgggggggggb"
                        ],
                        [
                                "bbbbbbbbbbb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bgggglggggb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bgggggggggb",
                                "bbbbbbbbbbb"
                        ]
                ]
        },
        "K1": {
                "code": "K1",
                "id": "cmnh:starfire_primitive_kiln",
                "size": [
                        3,
                        3,
                        3
                ],
                "controller": [
                        1,
                        1,
                        2
                ],
                "palette": {
                        "g": "minecraft:glass",
                        "f": "minecraft:campfire",
                        "P": "create:cut_granite_bricks",
                        "C": "cmnh:starfire_primitive_kiln",
                        "b": "create:cut_granite_bricks"
                },
                "pad": {
                        "shell": "create:cut_granite_bricks",
                        "display": [
                                "create:cut_granite_bricks"
                        ],
                        "allow": [
                                "cmnh:item_input_hatch",
                                "cmnh:item_output_hatch"
                        ]
                },
                "padExtra": [
                        "minecraft:bricks",
                        "minecraft:deepslate_bricks"
                ],
                "symbolVariants": {
                        "g": [
                                "minecraft:glass",
                                "#c:glass_blocks",
                                "minecraft:bricks",
                                "minecraft:deepslate_bricks"
                        ],
                        "f": [
                                "minecraft:campfire",
                                "minecraft:soul_campfire",
                                "minecraft:magma_block"
                        ],
                        "b": [
                                "minecraft:bricks",
                                "minecraft:deepslate_bricks"
                        ]
                },
                "layers": [
                        [
                                "PPP",
                                "PbP",
                                "PPP"
                        ],
                        [
                                "bbb",
                                "gfg",
                                "bCb"
                        ],
                        [
                                "bbb",
                                "bAb",
                                "bbb"
                        ]
                ]
        },
        "N1": {
                "code": "N1",
                "id": "cmnh:glimmer_nursery",
                "size": [
                        3,
                        3,
                        3
                ],
                "controller": [
                        1,
                        1,
                        2
                ],
                "palette": {
                        "g": "minecraft:glass",
                        "d": "minecraft:dirt",
                        "l": "minecraft:copper_bulb",
                        "P": "minecraft:oak_planks",
                        "C": "cmnh:glimmer_nursery",
                        "b": "minecraft:oak_planks"
                },
                "pad": {
                        "shell": "minecraft:oak_planks",
                        "display": [
                                "minecraft:oak_planks"
                        ],
                        "allow": [
                                "cmnh:item_input_hatch",
                                "cmnh:item_output_hatch",
                                "cmnh:input_assembly",
                                "cmnh:mv_item_input_hatch",
                                "cmnh:mv_item_output_hatch",
                                "cmnh:mv_input_assembly",
                                "cmnh:hv_item_input_hatch",
                                "cmnh:hv_item_output_hatch",
                                "cmnh:hv_input_assembly",
                                "cmnh:ev_item_input_hatch",
                                "cmnh:ev_item_output_hatch",
                                "cmnh:ev_input_assembly"
                        ]
                },
                "padExtra": [
                        "#minecraft:planks",
                        "#minecraft:logs"
                ],
                "symbolVariants": {
                        "d": [
                                "minecraft:dirt",
                                "minecraft:grass_block",
                                "minecraft:moss_block",
                                "minecraft:farmland"
                        ],
                        "g": [
                                "#c:glass_blocks"
                        ],
                        "l": [
                                "minecraft:copper_bulb",
                                "minecraft:exposed_copper_bulb",
                                "minecraft:weathered_copper_bulb",
                                "minecraft:oxidized_copper_bulb"
                        ],
                        "b": [
                                "#minecraft:planks",
                                "#minecraft:logs"
                        ]
                },
                "layers": [
                        [
                                "PPP",
                                "PdP",
                                "PPP"
                        ],
                        [
                                "bgb",
                                "gAg",
                                "bCb"
                        ],
                        [
                                "ggg",
                                "glg",
                                "ggg"
                        ]
                ]
        }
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

        function registerGreenhouseMultiblock(opts) {
            var ctrlId = rl(opts.id)
            var idleModelRl = rl(opts.modelId)
            var activeModelRl = rl(opts.activeModelId)
            var rootState = $MachineState.baseBuilder()
                .renderer(function () { return new $IModelRenderer(idleModelRl) })
                .child('formed', function (formed) {
                    formed
                        .child('working', function (working) {
                            working
                                .renderer(function () { return new $IModelRenderer(activeModelRl) })
                                .child('waiting')
                        })
                        .child('suspend')
                })
                .build()
            var def = $MultiblockMachineDefinition.builder()
                .id(ctrlId)
                .rootState(rootState)
                .blockProperties($ConfigBlockProperties.builder().build())
                .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(opts.tooltips)).build())
                .machineSettings(function () {
                    return $ConfigMachineSettings.builder()
                        .machineLevel(opts.level)
                        .hasUI(true)
                        .uiTemplate(makeGreenhouseControllerUI(opts.title))
                        .build()
                })
                .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                    .enable(false)
                    .recipeType(rl('cmnh:starlight_greenhouse'))
                    .build())
                .multiblockSettings(function () {
                    return $ConfigMultiblockSettings.builder().showUIOnlyFormed(true).build()
                })
                .build()

            var cachedPattern = null
            function getPattern() {
                if (cachedPattern != null) return cachedPattern
                cachedPattern = buildBlueprintPattern(opts)
                return cachedPattern
            }
            def.blockPatternFactory(getPattern)
            def.shapeInfoFactory(makeShapeInfoFactory(getPattern, opts.layers[0].length))
            $MBDRegistries.MACHINE_DEFINITIONS.register(ctrlId, def)
            return def
        }

        registerGreenhouseMultiblock(CMNH_MBD2_BLUEPRINTS.H1)
        registerGreenhouseMultiblock(CMNH_MBD2_BLUEPRINTS.H2)
        registerGreenhouseMultiblock(CMNH_MBD2_BLUEPRINTS.H3)

        // ── C. 星穹注魔祭坛 (15×6×15 三层 360° 完全对称圆形，祭坛本体在顶层正中央放取主料，底层外围全圈随意替换魔源/魔力仓) ──
        var infId = rl('cmnh:starlight_infusion_altar')
        var infRoot = createAltarRootState('cmnh:block/starlight_infusion_altar')
        var infDef = $MultiblockMachineDefinition.builder()
            .id(infId)
            .rootState(infRoot)
            .blockProperties($ConfigBlockProperties.builder().canOcclude(false).build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList([
                '§d星穹多方块注魔仪式核心控制器§r',
                '§7右键放取主物品，以法杖、潜行空手或红石启动仪式§r'
            ])).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder().hasUI(false).build()
                settings.addTraitDefinition(makeAltarCenterItemTrait())
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                .enable(false)
                .recipeType(rl('cmnh:starlight_infusion_altar'))
                .build())
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
            })
            .build()

        var infCachedPattern = null
        function getInfPattern() {
            if (infCachedPattern != null) return infCachedPattern
            var outerNormal = blocksPred(['ars_nouveau:sourcestone'].concat(ALL_ALTAR_MAGIC_HATCH_IDS))
            var outerMosaic = blocksPred(['ars_nouveau:sourcestone_mosaic'].concat(ALL_ALTAR_MAGIC_HATCH_IDS))

            var pat = $FactoryBlockPattern.start()
            var aisles = buildAltarAisles(false)
            for (var i = 0; i < aisles.length; i++) {
                pat.aisle(aisles[i])
            }
            infCachedPattern = pat
                .where('C', $Predicates.controller(blocksPred(['cmnh:starlight_infusion_altar'])))
                .where('A', outerNormal)
                .where('M', outerMosaic)
                .where('L', blocksPred(['botania:livingrock']))
                .where('B', blocksPred(['botania:livingrock_bricks']))
                .where('K', blocksPred(['botania:chiseled_livingrock_bricks']))
                .where('R', blocksPred(['ars_nouveau:sourcestone_small_bricks']))
                .where('T', blocksPred(['botania:livingrock']))
                .where('G', blocksPred(['ars_nouveau:source_gem_block']))
                .where('P', blocksPred(['mysticalagriculture:prosperity_block']))
                .where('D', blocksPred(['mysticalagriculture:infusion_pedestal']))
                .where('W', blocksPred(['botania:livingwood_log']))
                .where('E', blocksPred(['botania:glimmering_livingwood_log']))
                .where('Y', blocksPred(['botania:mana_pylon']))
                .build()
            return infCachedPattern
        }
        infDef.blockPatternFactory(getInfPattern)
        infDef.shapeInfoFactory(makeShapeInfoFactory(getInfPattern, 15))
        $MBDRegistries.MACHINE_DEFINITIONS.register(infId, infDef)

        // ── D. 星穹觉醒祭坛 (15×6×15 三层 360° 完全对称镀金圆形，祭坛本体在顶层正中央放取主料，底层外围全圈随意替换魔源/魔力仓) ──
        var awkId = rl('cmnh:starlight_awakening_altar')
        var awkRoot = createAltarRootState('cmnh:block/starlight_awakening_altar')
        var awkDef = $MultiblockMachineDefinition.builder()
            .id(awkId)
            .rootState(awkRoot)
            .blockProperties($ConfigBlockProperties.builder().canOcclude(false).build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList([
                '§6星穹多方块高阶觉醒仪式核心控制器§r',
                '§7右键放取主物品，以法杖、潜行空手或红石启动仪式§r'
            ])).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder().hasUI(false).build()
                settings.addTraitDefinition(makeAltarCenterItemTrait())
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                .enable(false)
                .recipeType(rl('cmnh:starlight_awakening_altar'))
                .build())
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
            })
            .build()

        var awkCachedPattern = null
        function getAwkPattern() {
            if (awkCachedPattern != null) return awkCachedPattern
            var outerNormal = blocksPred(['ars_nouveau:gilded_sourcestone_large_bricks'].concat(ALL_ALTAR_MAGIC_HATCH_IDS))
            var outerMosaic = blocksPred(['ars_nouveau:gilded_sourcestone_mosaic'].concat(ALL_ALTAR_MAGIC_HATCH_IDS))

            var pat = $FactoryBlockPattern.start()
            var aisles = buildAltarAisles(true)
            for (var i = 0; i < aisles.length; i++) {
                pat.aisle(aisles[i])
            }
            awkCachedPattern = pat
                .where('C', $Predicates.controller(blocksPred(['cmnh:starlight_awakening_altar'])))
                .where('A', outerNormal)
                .where('M', outerMosaic)
                .where('L', blocksPred(['mysticalagriculture:soulstone_bricks']))
                .where('B', blocksPred(['botania:shimmerrock']))
                .where('K', blocksPred(['ars_nouveau:gilded_sourcestone_mosaic']))
                .where('R', blocksPred(['ars_nouveau:gilded_sourcestone_small_bricks']))
                .where('T', blocksPred(['botania:shimmerrock']))
                .where('G', blocksPred(['ars_nouveau:source_gem_block']))
                .where('P', blocksPred(['botania:terrasteel_block']))
                .where('V', blocksPred(['mysticalagriculture:essence_vessel']))
                .where('D', blocksPred(['mysticalagriculture:awakening_pedestal']))
                .where('W', blocksPred(['botania:dreamwood_log']))
                .where('E', blocksPred(['botania:glimmering_dreamwood_log']))
                .where('Y', blocksPred(['botania:natura_pylon']))
                .build()
            return awkCachedPattern
        }
        awkDef.blockPatternFactory(getAwkPattern)
        awkDef.shapeInfoFactory(makeShapeInfoFactory(getAwkPattern, 15))
        $MBDRegistries.MACHINE_DEFINITIONS.register(awkId, awkDef)

        // ── E. 双独立 1:1 体素奶龙多方块核心（圆墩墩奶龙核心：资源单元；肌肉奶龙核心：权能单元） ──
        var NAILONG_CHUBBY_AISLES = [["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","           YYYYYYYYY            ","           YYYYYYYYY            ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","          YYYYS SYYYY           ","         YYYYYYSYYYYYY          ","         YYYYYYYYYYYYY          ","         YYYYYYYYYYYYY          ","         YYY       YYY          ","         YYYY     YYYY          ","         YYYYYYYYYYYYY          ","         YYYYYYYYYYYYY          ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","             YYYYY              ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","           YYS   SYY            ","          YYYS   SYYY           ","         YYYYYS SYYYYY          ","        YYY         YYY         ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","          YYYY   YYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","            YS   SY             ","          YYYS   SYYY           ","         YYY       YYY          ","        YYY         YYY         ","        YY           YY         ","       YY             YY        ","       YY             YY        ","       YY             YY        ","       YY             YY        ","        Y             Y         ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","         YYYY     YYYY          ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","             YYYYY              ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","           YYS   SYY            ","         YYYYS   SYYYY          ","        YYYYY     YYYYY         ","       YYYY         YYYY        ","       YYY           YYY        ","       YY             YY        ","       YY             YY        ","       Y               Y        ","       Y               Y        ","       YY             YY        ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","         YYYY     YYYY          ","         YYYYY   YYYYY          ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","           YYYYYYYYY            ","         YYYYS   SYYYY          ","       YYYYY       YYYYY        ","       YYY           YYY        ","      YYY             YYY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","       YY             YY        ","       YY             YY        ","       YY             YY        ","       YYY           YYY        ","        YY           YY         ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","         YYYY     YYYY          ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","           YYYYYYYYY            ","        YYYYYYYYYYYYYYY         ","       YYYYY       YYYYY        ","      YYYY           YYYY       ","      YY               YY       ","     YYY               YYY      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","      Y                 Y       ","      Y                 Y       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","       YY             YY        ","       YY             YY        ","       YY             YY        ","       YYY           YYY        ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","         YYYY     YYYY          ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","            YYYYYYY             ","        YYYYYYYYYYYYYYY         ","       YYYYYYYYYYYYYYYYY        ","      YYY             YYY       ","     YYY               YYY      ","     YY                 YY      ","     YY                 YY      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","      Y                 Y       ","      Y                 Y       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","      YY               YY       ","       YY             YY        ","       YY             YY        ","       YYY           YYY        ","        YY           YY         ","        YYY         YYY         ","         YYY       YYY          ","          YYY     YYY           ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","             YYYYY              ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","         YYYYYYYYYYYYY          ","       YYYYYY     YYYYYY        ","      YYYYYYYYYYYYYYYYYYY       ","     YYY               YYY      ","     YY                 YY      ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","      Y                 Y       ","      Y                 Y       ","      YY               YY       ","      YY               YY       ","       Y               Y        ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YYY         YYY         ","         YY         YY          ","         YYY       YYY          ","          YYYY   YYYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","         YYYYYY YYYYYYY         ","       YYYYYYYYYYYYYYYYY        ","      YYYY           YYYY       ","     YYYYYYYYYYYYYYYYYYYYY      ","     YY                 YY      ","    YY                   YY     ","    YY                   YY     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     YY                 YY      ","     YY                 YY      ","      Y                 Y       ","      Y                 Y       ","      YY               YY       ","      YY               YY       ","       Y               Y        ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YY           YY         ","         YY         YY          ","         YYY       YYY          ","          YYY     YYY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                ","                                "],["        YYYYY      YYYYY        ","        YYYYY      YYYYY        ","       YYYYYYY    YYYYYYY       ","       YYYYYYYY YYYYYYYYY       ","      YYYY    YYY     YYY       ","     YYY               YYY      ","     YYYYYYYYYYYYYYYYYYYYY      ","    YY                   YY     ","    YY                   YY     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","     YY                 YY      ","      YY               YYY      ","      YY               YY       ","       Y               Y        ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YY           YY         ","         YY         YY          ","         YYY       YYY          ","          YYY     YYY           ","          YYYYYYYYYYY           ","            YYYYYYY             ","                                ","                                ","                                ","                                ","                                "],["       YYYYYY     YYYYYYY       ","       YY   YY    YY   YY       ","      YYY   YY   YYY   YY       ","      YY     YY YYY     Y       ","      YY      YYY       YY      ","     YY                 YY      ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    YY                   YY     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   YY     ","    YYY                  YY     ","    YYY                 YYY     ","     YYY               YYYY     ","      YY               YY       ","       Y               Y        ","       YY             YY        ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         YY         YY          ","         YY         YY          ","         YYYY     YYYY          ","          YYYYYYYYYYY           ","            YYYYYYY             ","                                ","                                ","                                ","                                "],["       YYYYYY     YYYYYYY       ","       Y    YY    Y     Y       ","      YY     YY  YY     YY      ","      Y      YY YY      YY      ","     YY       YYY       YY      ","     YY                  Y      ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    Y                     Y     ","    Y                     Y     ","   YY                     YY    ","   YY                     YY    ","   YY                     YY    ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   YY     ","    YY                   YYY    ","   YYY                   YYY    ","   YYY                    YY    ","   YYY                    YY    ","   YYYY                 YYYY    ","     YYY               YYY      ","      YY               YY       ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         Y           Y          ","         YY         YY          ","         YYYY     YYYY          ","          YYYYYYYYYYY           ","            YYYYYYY             ","                                ","                                ","                                "],["      YYYYYYY    YYYYYYYY       ","      YY    YY   YY     Y       ","      YY     YY  YY     YY      ","      Y       Y YY       Y      ","     YY       YYY        Y      ","     Y                   YY     ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    Y                     Y     ","    Y                     Y     ","   YY                     YY    ","   Y                       Y    ","   YY          C          YY    ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","     Y                   Y      ","     Y                   Y      ","     Y                   YYYY   ","  YYYY                   YYYY   ","  YYYY                    YYYY  ","  YYY                      YY   ","  YY                       YY   ","  YY                       YY   ","   YYY                   YYY    ","    YYY                 YYY     ","      YY               YY       ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         Y           Y          ","         YY         YY          ","          YYY     YYY           ","           YYYYYYYYY            ","              YYY               ","                                ","                                "],["      YYYYYYY    YYYYYYYY       ","      Y     YY   Y      Y       ","      Y      YY  Y      YY      ","      Y       Y YY       Y      ","     YY       YYY        Y      ","     Y                   YY     ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    Y                     Y     ","    Y                     Y     ","   YY                     YY    ","   YY                     YY    ","   YY                     YY    ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","     Y                   YYYYY  "," YYYYY                   YYYYY  "," YYYYY                      YYY "," YY                         YY  "," YY                         YY  "," YY                         YY  ","  YY                       YY   ","   YY                     YY    ","   YYYY                 YYY     ","      YY               YY       ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         YY         YY          ","         YYY       YYY          ","          YYYYY YYYYY           ","           YYYYYYYYY            ","                                ","                                "],["      YYYYYYY    YYYYYYYY       ","      Y     YY   Y      Y       ","      Y      YY  Y      YY      ","      Y       Y YY       Y      ","     YY       YYY        Y      ","     Y                   YY     ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    Y                     Y     ","    Y                     Y     ","   YY                     YY    ","   YY                     YY    ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","  Y  Y                   Y YYY  "," YYYYY                   YYYYYY ","YYYYYY                       YY ","YY                           YY ","YY                           YY "," Y                           Y  "," YY                         YY  ","  YY                      YYY   ","   YYY                  YYYY    ","    YYYY               YYYY     ","      YY               YY       ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         YY         YY          ","          YY       YY           ","           YYYYYYYYY            ","            YYYYYYY             ","                                "],["      YYYYYYY    YYYYYYYY       ","      YY    YY   YY     Y       ","      YY     YY  YY     YY      ","      YY     YY YYY     YY      ","     YY       YYY       YY      ","     YY                  Y      ","    YYYYYYYYYYYYYYYYYYYYYYY     ","    YY                    Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      ","  Y  Y                   Y YYY  "," YYYYY                   YYYYYY ","YYYYYY                   YYY YY ","YY                            Y ","Y                             Y ","YY                           YY ","YY                          YYY "," YY                        YYY  ","  YYY                   YYYYY   ","   YYYY                YYYY     ","     YYY               YY       ","       YY             YY        ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","         YY         YY          ","         YYY       YYY          ","          YYY     YYY           ","           YYYYYYYYY            ","              YYY               "],["      WWWWWWW    WWWWWWWW       ","      WWW   WW   WWW   WW       ","       YY   YY    YY   YY       ","      YYY   YYY YYYY   YY       ","      YY      YYY      YYY      ","     YY                 YY      ","     YYYYYYYYYYYYYYYYYYYYYY     ","    YY                   YY     ","    YY                   YY     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    Y                     Y     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      "," YY  Y                   Y YYYY ","YYYYYY                   YYYYYY ","YYYYYY                   YYY YYY","YY                            YY","Y                             YY","Y                             YY","YY                           YY ","YYY                        YYYY "," YYYYYY                 YYYYY   ","  YYYYYY               YYYYY    ","    YYYY               YY       ","      YYY             YY        ","       YY             YY        ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","         Y           Y          ","         YY         YY          ","          YY       YY           ","           YYYY YYYY            ","             YYYYY              "],["      WWWWWWW    WWWWWWWW       ","      WWWWWWWW   WWWWWWWW       ","        YYYYY      YYYYY        ","       YYYYYYYY YYYYYYYY        ","      YYYYY   YYY   YYYYY       ","      YY               YYY      ","     YYYYYYYYYYYYYYYYYYYYY      ","     YY                 YY      ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","    YY                   YY     ","     Y                   Y      "," YY  Y                  YY  YYY "," YYYYY                  YY YYYYY","YYYYYY                  WYYY  YY","Y                       YYY   YY","Y                       YYY    Y","Y                       YYY   YY","Y   YYY                 YYY  YY ","YYY YYYY               YYYYYYYY "," YYYYYYY               YYYYYYY  ","  YYYYYY               YYYYY    ","      YYY             YYY       ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        YY           YY         ","        Y             Y         ","        Y             Y         ","        Y             Y         ","        YY           YY         ","         Y           Y          ","         YY         YY          ","          YY       YY           ","           YYYYYYYYY            ","             YYYYY              "],["       WWWWWW     WWWWWWW       ","       WWWWWWW    WWWWWWW       ","                                ","          YYYYY YYYYY           ","       YYYYYYYYYYYYYYYYY        ","      YYYY           YYYY       ","      YYYYYYYYYYYYYYYYYYY       ","     YY                 YY      ","     YY                 YY      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     Y                   Y      ","     YY                 YY      ","     YY                 WY      "," YYY YY                 WY YYYY "," YYYYYY                 W YYY YY","YY                      W YY   Y","Y                      WY Y    Y","Y   YYYY               WY Y   YY","Y   YYYY               YY YY YYY","YYYYYYYY               YY YYYYY ","YYYYY YY               YY YYYY  ","  YYY  YY             YY        ","       YY             YY        ","       YY             YY        ","        YY           YY         ","        YY           YY         ","        YY           YY         ","         Y           Y          ","         Y           Y          ","         Y           Y          ","        YY           YY         ","        YY           YY         ","        Y             Y         ","        YY           YY         ","        YY           YY         ","         YY         YY          ","         YY         YY          ","          YYY     YYY           ","           YYYYYYYYY            ","               Y                "],["       WWWWWW     WWWWWWW       ","       WWWWWWW    WWWWWWW       ","                                ","                                ","         YYYYYYYYYYYYY          ","       YYYYYWW   WWWYYYY        ","      YYYYYYYYYYYYYYYYYYY       ","      YYY             WYY       ","     YYY               WYY      ","     YY                 YY      ","     YY                 WY      ","     YY                 WY      ","     YY                 WY      ","     YY                 WY      ","      YW                W  YYY  "," YYYY YW                W YYYYY "," Y YYYYW               WW YY  YY","YY   YYW               WW Y    Y","Y    YYY               WY YY  YY","Y   YYYY              WW  YY YYY","YYY Y  Y              WY  YYYYY ","YYYYY  YY             YY   YYY  ","  YY   YY             YY        ","       YYY           YYY        ","        YY           YY         ","        YY           YY         ","        YYY         YYY         ","         YY         YY          ","         YYY       YYY          ","         YYY       YYY          ","         YYY       YYY          ","         YYY       YYY          ","         YY         YY          ","        YY           YY         ","        YY           YY         ","        YY           YY         ","         Y           Y          ","         YY         YY          ","          YY       YY           ","          YYYYY YYYYY           ","            YYYYYYY             ","                                "],["                                ","       WWWWWW     WWWWWW        ","                                ","                                ","             YYYYY              ","         YYYWWWWWWWWYY          ","        YYYWWYYYYYWWWYY         ","       YYW           WWY        ","      YYW             WWY       ","      YY               WY       ","      YW               WW       ","      YW               WW       ","      YW               WW       ","      YW               WW  Y    ","      YWW               WYYYYY  "," YYYY  WW               WYYY YY "," Y YYY WW             WWWYY   YY","YY   Y WW             WW YY   YY","Y    YYYW            WWW  YY YYY","YY  YYYYW            WWW   YYYY ","YYY YYYY             WW    YYY  ","  YYYYYYY            YY         ","        Y           YYY         ","        YY          YYY         ","         Y         YYY          ","         Y         YYY          ","         YY       YYYY          ","          YYYY   YYYY           ","          YYYYYYYYYYY           ","           YYYYYYYYY            ","           YYYYYYYYY            ","          YYYYYYYYYYY           ","         YYY       YYY          ","         YY         YY          ","         Y           Y          ","         Y           Y          ","         YY         YY          ","         YYY       YYY          ","          YYYY   YYYY           ","          YYYYYYYYYY            ","              YYY               ","                                "],["                                ","                                ","                                ","                                ","                                ","            WWWWWWW             ","         YYWWWWWWWWWWY          ","        YWWWWWWWWWWWWWW         ","       YWWW         WWWW        ","       YWW           WWW        ","       WWW           WWW        ","       WW             WW        ","       WW             WW        ","       WW             WWWYYYY   ","       WWW              YYYYYY  "," YYY    WW                   YY "," YYYYY  WWW         WWWWYY    Y ","YY  YY  WWW         WWW  YY  YYY","YY   YY WWW         WWW   YYYYY ","YYY   YYWWWW       WWW     YYY  "," YY    YYWWW       WWW          ","  YYYYYYYYYWW     WWWY          ","    YYYYYYYYW     WWYY          ","     YYYYYYYY    YYYY           ","       YYYYYYYYYYYYYY           ","        YY  YYYYYYYY            ","         YY YYYYYYYY            ","          YYYYYYYYY             ","             YYYYY              ","               Y                ","             YYYYY              ","           YYYYYYYYY            ","          YYYYYYYYYYY           ","         YY         YY          ","         YY         YY          ","         YY         YY          ","         YYY       YYY          ","          YYYY   YYYY           ","          YYYYYYYYYYY           ","             YYYYY              ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","          WWWWWWWWWWW           ","         WWWWWWWWWWWWW          ","         WWWWW   WWWWW          ","        WWWW       WWWW         ","        WWWW       WWWW         ","        WWW         WWW         ","      BBWWW         WWWYYYYYY   ","      BBWWWWW               YY  ","      B  WWWW     WWWW       YY "," YYYY    WWWWW   WWWWWWYYY   YY "," YYYYY    WWWWWWWWWWW   YYYYYYY "," YY  YY   WWWWWWWWWWW     YYYY  "," YY   YY  WWWWWWWWWWW           ","  YY   YY  WWWWWWWWW            ","  YYY   YY WWWWWWWWW            ","   YYY   Y  WWWWWWW             ","     YYY YY YYYYYYY             ","      YYY YYYYYYYY              ","       YYY YY                   ","        YYY Y                   ","         YYYY                   ","          YBB                   ","           BBB                  ","           BBB                  ","           YYYYYYYY             ","          YYYYYYYYYYY           ","         YYY       YYY          ","         YY         YY          ","          YY       YY           ","          GYYY   YYYG           ","          GKGYYYYYYYG           ","          GGGYYYYYGGG           ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","             WWWWW              ","           WWWWWWWWW            ","           WWWWWWWWW            ","          WWWWWWWWWWW           ","          WWWWWWWWWWW  YYY      ","      BBBBB         YYYYYYYYY   ","     BBBBBBBW              YYY  ","      BBB   WWWWWWWYYY      YY  ","            WWWWWWW  YYYY  YYY  ","  YYYY       WWWWW      YYYYYY  ","  YYYYY                    Y    ","  YY  YY                        ","  YY   YY                       ","   YY   YY                      ","    YY   YY                     ","     YY  YY                     ","      YY  YY                    ","       YY  YY                   ","        YY YY                   ","         YYYY                   ","          YBB                   ","           BBBB                 ","           BBBB                 ","           BBBBB                ","           BYYYYYYYY            ","          YYYYKKKKYYY           ","          YYYYYYYYYYY           ","          YYYYYYYYYYY           ","          GGGYYYYYGGG           ","          GKGYYYYYGKG           ","          GGG     GGG           ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","        BBBBYYYYYYYYYYYYYY      ","      BBBBBYYYYYYYYYYYYYYYYY    ","      BBBBBBY             YYY   ","       BBBBBYYYYYYYYYY     YY   ","                 YYYYYYYYYYYY   ","                       YYYYY    ","   YYYY                         ","   YYYYY                        ","   YYYYYY                       ","   YYYYYYY                      ","    YYY YY                      ","     YYY YY                     ","      YYYYYY                    ","       YYYYY                    ","        YYYYY                   ","         YYYY                   ","                                ","           BBB                  ","           BBBB                 ","            BBB                 ","           B                    ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","        BBBBYYYYYYYYYYYYY       ","       BBBBBYYYYYYYYYYYYYYY     ","       BBBBBYYYYYYYYYYYYYYYY    ","        BBBYYYYYYY      YYYY    ","            YYYYYYYYYYYYYYYY    ","                                ","                                ","                                ","    YYY                         ","     YYYY                       ","     YYYYY                      ","      YYYY                      ","       YYY                      ","        YYY                     ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","        BBBYYYYYYYYYYYYYYY      ","          BYYYYYYYYYYYYYYY      ","            YYYYYYYYYYYYY       ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "],["                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","           YYYYYYYYYYYYY        ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                ","                                "]]
        var NAILONG_MUSCULAR_AISLES = [["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","           YYYY   YYYY            ","          YYYYY   YYYYY           ","          YYYYY   YYYYY           ","          YYYYY   YYYYY           ","                                  ","           YYYY   YYYY            ","              Y   Y               ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","           YYYY   YYYY            ","         YYYYYY   YYYYYY          ","         YYYYYYY YYYYYYY          ","        YYYY  YY YY  YYYY         ","        YYY   YY YY   YYY         ","        YYYYYYYY YYYYYYYY         ","               Y Y                ","         YYYYYYY YYYYYYY          ","           YYYYY YYYYY            ","            YYY   YYY             ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","              Y   Y               ","          YYYYY   YYYYY           ","        YYYYYYYY YYYYYYYY         ","        YYYY  YY YY  YYYY         ","        YY    YYYYY    YY         ","       YYY     YYY     YYY        ","       YY      YYY      YY        ","        YYYYYYYYYYYYYYYYY         ","          YYYYYYYYYYYYY           ","        YYYYYYYYYYYYYYYYY         ","         YYYY YYYYY YYYY          ","           YYYYY YYYYY            ","            YYYY YYYY             ","              YY YY               ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","           YYYY   YYYY            ","             YYY YYY              ","        YYYYYYYY YYYYYYYY         ","        YYY   YYYYY   YYY         ","        Y      YYY      Y         ","      YYY      YYY      YYY       ","      YYY               YYY       ","      YYY               YYY       ","      Y YYY           YYY Y       ","        YYY           YYY         ","        YYY           YYY         ","        YYYY   YYY   YYYY         ","          YYY  YYY  YYY           ","           YYYYYYYYYYY            ","             YYY YYY              ","             YYY YYY              ","               Y Y                ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","            YYS   SYY             ","          YYYYS   SYYYY           ","         YYYYYYS SYYYYYY          ","         YYYYYYYSYYYYYYY          ","        YYYYYY YYY YYYYYY         ","      YYY      YYY      YYY       ","      YYY               YYY       ","      YYY               YYY       ","      Y                   Y       ","      YYY               YYY       ","      YYY               YYY       ","      YYY               YYY       ","        Y               Y         ","        YYY           YYY         ","         YYY         YYY          ","          YYYY YYY YYYY           ","           YYY YYY YYY            ","             YYYYYYY              ","             YYYYYYY              ","              YYYYY               ","                Y                 ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","             YS   SY              ","           YYYS   SYYY            ","          YYYYS   SYYYY           ","         YYYY       YYYY          ","        YYY    S S    YYY         ","        YY     YSY     YY         ","      YYYY             YYYY       ","      YYY               YYY       ","      Y                   Y       ","     YY                   YY      ","     YY                   YY      ","      Y                   Y       ","     YY                   YY      ","    YYYYY               YYYYY     ","    YYYYY               YYYYY     ","     YY YY             YY YY      ","      Y YYY           YYY Y       ","        YYYY         YYYY         ","        YYYYYY     YYYYYY         ","         YYYYY     YYYYY          ","           YYYY   YYYY            ","             YYYYYYY              ","             YYYYYYY              ","              YYYYY               ","                                  ","                                  ","                                  ","                                  ","                                  "],["         BBB         BBB          ","         BBB         BBB          ","                      B           ","                                  ","                                  ","         YYY         YYY          ","         YYY        YYYY          ","         YYY         YY           ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","           YYYYYYYYYYY            ","           YYYYYYYYYYY            ","             YYYYYYY              ","            YYYYYYYYY             ","           YYYYYYYYYYY            ","          YYYYS   SYYYY           ","         YYYYY     YYYYY          ","        YYYY         YYYY         ","        YYY           YYY         ","       YYY             YYY        ","      YYY               YYY       ","      YYY               YYY       ","      Y                   Y       ","     YY                   YY      ","     YY                   YY      ","   YYYY                   YYYY    ","  YYYYY                   YYYYY   ","  YYYYY                   YYYYY   ","  YYYY                     YYYY   ","  YYYYYYY               YYYYYYY   ","   YYYY Y               Y YYYY    ","    YYY Y               Y YYY     ","      Y Y               Y Y       ","        YY             YY         ","         YYYY       YYYY          ","           YYY     YYY            ","            YY     YY             ","            YYY   YYY             ","            YYYYYYYYY             ","             YYYYYYY              ","                                  ","                                  ","                                  ","                                  "],["        BBBBB       BBBBB         ","        BBBBB       BBBBB         ","        BBBB        BBBBB         ","        BBBB        BBBB          ","        BBBBB       BBBBB         ","        YYYYY       YYYYY         ","        YY YY      YYYYYY         ","        YYYYY       YYYY          ","         YYYY       YYYY          ","         YYY        YYY           ","          YY         YY           ","         YYYY       YYY           ","         YYYY       YYYY          ","         YYYYYYYYYYYYYYY          ","        YYYYYYYYYYYYYYYY          ","        YYYYYYYYYYYYYYYY          ","         YYYYY     YYYYY          ","           YYY     YYY            ","          YYYY     YYYY           ","          YYYYYYYYYYYYY           ","         YYY         YYY          ","        YYY           YYY         ","        YY             YY         ","       YY               YY        ","       YY               YY        ","      YY                 YY       ","      Y                   Y       ","     YY                   YY      ","     YY                   YY      ","  YYYY                     YYYY   "," YYYYY                     YYYYY  "," YYY                         YYY  "," YY                           YY  "," YY                           YY  "," YYY  YYY               YYY  YYY  ","  YYY YYY               YYY YYY   ","   YYYYYY               YYYYYY    ","     YYYY               YYYY      ","       YYYYY         YYYYY        ","         YYYY       YYYY          ","           YY       YY            ","            Y       Y             ","            Y       Y             ","            YY     YY             ","            YYYYYYYYY             ","             YYYYYYY              ","                                  ","                                  ","                                  "],["       BBBBBB      BBBBBBB        ","       BB  BB      BB   BB        ","       BB  BB       B  BB         ","        B  BB       B  BB         ","        B  BB       B  BB         ","        Y   Y      YY   Y         ","       YY   YY     YY  YY         ","        YY  YY     YY  YY         ","        YY YY      YY YYY         ","        YYYYY      YYYYY          ","        YYYYY      YYYYY          ","        YYYYYY     YYYYYY         ","        YY  YY    YYY YYY         ","        YY  YYYYYYYYY  YY         ","       YYY             YY         ","        YY             YY         ","        YYYY         YYYY         ","          YY         YY           ","         YYY         YYY          ","         YYYYYYYYYYYYYYY          ","        YYY           YYY         ","        YY             YY         ","       YY               YY        ","       YY               YY        ","      YY                 YY       ","      YY                 YY       ","      Y                   Y       ","     YY                   YY Y    ","  YYYY                     YYYYY  "," YYYYY                     YYYYY  ","YYY                           YYY ","YY                             YY ","YY                             YY ","YY                             YY "," YY                           YY  "," YYY                         YYY  ","  YYYYYYYYY           YYYYYYYYY   ","     YYYYYYY         YYYYYYY      ","        YYYYY       YYYYY         ","           YY       YY            ","           YY       YY            ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            YY     YY             ","            YYYYYYYYY             ","             YYYYYYY              ","               YYY                ","               YYY                "],["       BBBBBB      BBBBBBB        ","       B    B      BB   BB        ","       BB   B       B   B         ","        B   B       B   B         ","        B   B      BB   B         ","        Y   Y      YY   Y         ","       YY   YY     Y    Y         ","        Y   YY     Y    Y         ","        Y   YY     Y   YY         ","        Y   Y      Y   YY         ","        Y   YY     Y   YY         ","        Y   YY    YY   YY         ","       YY    YY   YY    Y         ","       YY    YYYYYY     YY        ","       YY               YY        ","       YY               Y         ","        YYY           YYY         ","         YY           YY          ","         YY           YY          ","         YYYYYYYYYYYYYYY          ","        YY             YY         ","        Y               Y         ","       YY               YY        ","       Y                 Y        ","      YY                 YY       ","      Y                   Y  Y    ","  YYY Y                   Y YYYY  "," YYYYYY                   YYYYYY  "," YYYYY                     YYYYYY ","YYY                            YY ","YY                             YY ","Y                               Y ","Y                               Y ","YY                             YY ","YY                             YY "," YY   YYYY             YYYY   YY  ","  YYYYYYYYYY         YYYYYYYYYY   ","          YYY       YYY           ","           YY       YY            ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            YY     YY             ","            YYYY YYYY             ","             YYY YYY              ","              YYYYY               "],["       BBBBBB      BBBBBBB        ","       BB   B      BB   BB        ","       BB   B       B   B         ","        B   B       B   B         ","        B   B      BB   B         ","        Y   Y      YY   Y         ","       YY   YY     Y    Y         ","       YY    Y     Y    Y         ","        Y   YY     Y    Y         ","        Y   YY     Y    Y         ","        Y   YY     Y    Y         ","       YY    Y    YY    Y         ","       YY    YY   Y     YY        ","       Y      YYYYY     YY        ","       Y                YY        ","       YY               YY        ","       YYY             YY         ","         Y             Y          ","         Y             Y          ","        YYYYYYYYYYYYYYYYY         ","        YY             YY         ","        Y               Y         ","       YY               YY        ","       Y                 Y        ","      YY                 YY  YY   ","  YYY Y                   Y YYYY  "," YYYYYY                   YYYYYYY ","YYY YYY                   YYY  YY ","YY                             YY ","YY                              Y ","Y                               Y ","Y                               Y ","Y                               Y ","Y                               Y ","YY                             YY "," YY  YYYYYY           YYYYYY  YY  ","  YYYYY  YYY         YYY  YYYYY   ","           YY       YY            ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            Y       Y             ","            YY     YY             ","             YY   YY              ","              YYYYY               "],["       BBBBBB      BBBBBBB        ","       BBB BB      BBB BBB        ","        BB BB       BB BB         ","        BB BB       BB BB         ","        BB BB       BB BB         ","        Y  YY      YY  YY         ","       YY   YY     YY   Y         ","        Y   YY     YY   Y         ","        Y   YY     Y    Y         ","        Y   YY     Y    Y         ","        Y   YY     Y    Y         ","       YY    YY   YY    Y         ","       Y     YY   Y     YY        ","       Y      YYYYY      Y        ","       Y                 Y        ","       Y                YY        ","       YYY             YY         ","         Y             Y          ","         Y             Y          ","        YYYYYYYYYYYYYYYYY         ","        Y               Y         ","        Y               Y         ","       YY               YY        ","       Y                 Y  YYY   ","  YYYYYY                 YYYYYYY  "," YYYYYY                   YYYYYYY ","YYY YYY                   YYY  YY ","YY                              Y ","Y                               Y ","Y                               Y ","Y                               Y ","Y                               Y ","Y                               Y ","YY                             YY ","YY    YYY               YYY    YY "," YYYYYYYYYY           YYYYYYYYYY  ","  YYYY    YY         YY    YYYY   ","           YY       YY            ","            YY     YY             ","            YY     YY             ","            YY     YY             ","            Y       Y             ","           YY       YY            ","           YY       YY            ","           YY       YY            ","           YY       YY            ","            YY     YY             ","            YYY   YYY             ","             YYYYYYY              "],["        BBBBB       BBBBB         ","        BBBBB       BBBBB         ","         BBB         BBB          ","         BBB         BBB          ","        BBBB        BBBB          ","        YYYYY       YYYYY         ","        YYYYY       YYYYY         ","        YY YY      YYYYYY         ","        YY  Y      YY  YY         ","        Y   Y      YY  YY         ","        Y   YY     Y   YY         ","       YY    YY   YY    Y         ","       Y     YY   Y     YY        ","       Y      YYYYY      Y        ","       Y                 Y        ","       Y                YY        ","       YYY             YY         ","         Y             Y          ","         Y             Y          ","        YYYYYYYYYYYYYYYYY         ","        YY             YY         ","        Y               Y         ","    Y  YY               YY  YYYY  ","  YYYY Y                 Y YYYYY  "," YYYYYYY                 YYYY YYY ","YYY                            YY ","YY                              Y ","Y                               YY","Y                               YY","Y                               Y ","Y                               Y ","Y                               Y ","YY                             YY ","YY                             YY "," YY  YYYYY             YYYYY  YY  "," YYYYYY YYYY         YYYY YYYYYY  ","   YY     YYY       YYY     YY    ","           YYY     YYY            ","            YYY   YYY             ","             YY   YY              ","            YYY   YYY             ","           YY       YY            ","           YY       YY            ","           Y         Y            ","           Y         Y            ","           YY       YY            ","            Y       Y             ","            YYY   YYY             ","             YYYYYYY              "],["        B B B       B B B         ","        B B B       B B B         ","                                  ","                                  ","                                  ","                                  ","         YYY         YY           ","         YYYY       YYYY          ","        YYYYY       YYYY          ","        YYYYY      YYYYY          ","        YY YYY     YY YYY         ","       YYY  YY    YYY  YY         ","       YY    YY   YY    YY        ","       Y     YYYYYY     YY        ","       Y                YY        ","       YY               YY        ","       YYY             YY         ","         Y             Y          ","         Y             Y          ","         YYYYYYYYYYYYYYY          ","        YY             YY         ","        YY             YY    YY   ","   YYY YY               YY YYYYY  "," YYYYYYYY               YY YY  Y  "," YY  YYY                 YYY   YY ","YY                              Y ","Y                               Y ","Y                               Y ","YY                             YY ","YY                             YY ","YY                             YY ","YY                             YY ","YYY                           YYY "," YYYYYYYY               YYYYYYYY  "," YYYYYYYYYY           YYYYYYYYYY  ","  YYYY   YYYY       YYYY   YYYY   ","           YYYY   YYYY            ","            YYYYYYYYY             ","             YYYYYYY              ","              YYYYY               ","            YYYYYYYYY             ","           YY       YY            ","           Y         Y            ","           Y         Y            ","           Y         Y            ","           YY       YY            ","            YY     YY             ","            YYYYYYYYY             ","              YYYYY               "],["          B           B           ","          B           B           ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","          YY         YY           ","         YYY        YYY           ","         YYYY       YYYY          ","        YYYYYY     YYYYYY         ","       YYY  YY    YYY  YY         ","       YY    YYWWWYY   YY         ","       YY               Y         ","       YY              YY         ","        YYY           YYY         ","         YY           YY          ","         YY           YY          ","         YYYYYYYYYYYYYYY          ","         YY           YY          ","        YY             YY   YYY   ","   YYYY YY             YY YYYYYY  "," YYY YYYYY             YYYYY   Y  "," Y              C        YYY   YY ","YY                              Y ","YY                             YY ","YY                             YY ","YYY                           YYY "," YYY                         YYY  "," YYY                     YYY YYY  "," YYYYYYY                 YYYYYYY  "," YYYYYYY                YYYYYYYY  ","  YYYYYYY              YYYYYYYY   ","   YY   YYYY         YYYY   YY    ","          YYY YYYYYYYYY           ","            YYYYYYYYY             ","              YYYYY               ","                                  ","                                  ","            YYYYYYYYY             ","           YY       YY            ","           YY       YY            ","           Y         Y            ","           YY       YY            ","           YY       YY            ","            YYY   YYY             ","             YYYYYYY              ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","         YYYY       YYYY          ","        YYYYYY     YYYYY          ","        YYYYYYYWWWYYYYYYY         ","        YYY YYYWWWWYY YYY         ","        YYY    WWW    YYY         ","        YYYYYYWWWWWYYYYY          ","          YYYYWWWWWWYYY           ","          YYYWWWWWWWYYY           ","          YYYYYWWWYYWYY           ","         YYY   WWW   YYY          ","         YYY   YYY   YYY   YYYY   ","   YYYY  YYY         YYY  YYY YY  "," YYY  YYYYY           YYYYY    Y  "," Y      YYY              Y     YY "," Y      YWW           YYYY     YY "," YY     YWW           YYYYYY  YYY "," YYY    YWW           YYYYYYYYYY  "," YYYY                 YYYYYYYYYY  ","  YYYYYY              YYYYYYYYY   ","   YYYYY              YYYYYYYY    ","   YYYYY                YY YYY    ","       Y                YY        ","       YY              YY         ","        YYYY  YYYYYYYYYY          ","           YY YYYYYYYY            ","            YBB                   ","            BBB                   ","            BBB                   ","            BBB                   ","            YYYYYYYYY             ","            YYYYYYYYY             ","           YYYBBBBY YY            ","           YYYYYYYY YY            ","           GYY     YYG            ","           GKYYYYYYYKG            ","           GGGYYYYYGGG            ","              YYYYY               ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","          YYY       YYY           ","          YYYYYW WWYYYY           ","         YYYYYWW WWYYYY           ","          YYYYWW WWYYYY           ","            Y       Y             ","            YWWW WWWY             ","           YYWWW WWWWY            ","           YYWWW WWWWY            ","           YYWWWWWWWWY    YYYYY   ","   YYYYBB YYYYYY YYYYYY  YYY YYY  "," YYY  YBB YYYYY       YYYYY   YY  "," YY     Y YYYYYY        YY     YY "," YY     Y WWWWWWWWWWWWYYYY    YY  "," YY     Y WWWWWWWWWWWWY  YYYYYYY  ","  YY    YWWWWWWWWWWWWWY    YYYY   ","   YY    WWWWWWWWWWWWWY   YYY     ","    YYYY WWWWWWWWWWWWWY    Y      ","       Y  WWWWWWWWWWYYYYY         ","       Y       WWW     YYY        ","       Y                YY        ","       YY     YYYY     YYY        ","        YYYY  YYYYYYYYYYY         ","          YYY Y     Y             ","           YY B                   ","            B BB                  ","            B BB                  ","            BBBB                  ","            BBBBBYYY              ","            BYYYYYYYY             ","            YYKKKKYYY             ","            YYYYYYYYY             ","           GGGYYYYYGGG            ","           GAGYYYYYGAG            ","           GGG     GGG            ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","       BB      WWW       YYYYY    ","   YYYBBBBB   YYYYYYYYYYYYY YYY   ","  YYYYY BBBB YYYYYYYYYYYYY   YYY  "," YYY    BB   YYYYYYYYYYY      YY  "," YY     Y      WWWWYYYYYYY   YYY  ","  YY    Y               YYYYYYY   ","  YY    YY                 Y      ","   YY    Y                        ","    YYYY YY                       ","     YYY  YWWWWW WWWYYYY          ","       Y   WWWWWWWYYYYYYY         ","       YY     YYYYY   YYYY        ","       YYY   YYYYYYYYYYYY         ","        YYY  YY  YYYYYYY          ","          YY YY                   ","           YYBB                   ","            BBBB                  ","            BBBB                  ","            BBBB                  ","             BBBB                 ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","       BBBBB         YYYYYYYY     ","      BBBBBBBBYYYYYYYYYYYY YYY    ","   YYYBB BBBBY              YYY   ","  YYYYYYBBBBBY               YY   ","  YYY  YY   YY  YYYYYYYYY   YYY   ","  YY   YYY       YYYYYYYYYYYYY    ","   YY   YY                        ","   YY    YY                       ","    YY   YYY                      ","     YYY  YY                      ","      YY   YWWW   YYYYY           ","       YY   YYY  YYYYYYY          ","        YY  YYY   YYYYYY          ","         YY YY                    ","          YYYY                    ","           YYY                    ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","        BBBBBBYYYYYYYYYYYYYY      ","       BBB BBBYYYYYYYY    YYY     ","       BBB                  YY    ","    YYYYBBBBY               YY    ","   YYYYY  BBYYYYYY         YYY    ","   YYYYYYY  YYYYYYYYYYYYYYYYY     ","   YY   YY                        ","    YY   YY                       ","    YY    YY                      ","     YY   YY                      ","      YY   YY                     ","       YY  YY                     ","        YYYYY                     ","         YYYYY                    ","          YYY                     ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","         BBBBBYYYYYYYYYYYYY       ","        BBBBBBYYYYYYYYYYYYYYY     ","        BBB                YY     ","         BBB               YY     ","     YY    YY             YYY     ","    YYYYY   YYYYYYYYYYYYYYYY      ","    YYYYYY                        ","    YYY YYY                       ","     YYYYYY                       ","     YYYYYYY                      ","      YYYYYY                      ","       YYYYYY                     ","        YYYYY                     ","          YY                      ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","         BBBBYYYYYYYYYYYYYYY      ","         BBBYYYYYYYYYYYYYYYY      ","          BYY            YYY      ","           YYYYYYY YYYYYYYYY      ","            YYYYYYYYYYYYYYY       ","      YYY                         ","     YYYY                         ","      YYYY                        ","       YYYY                       ","        YYY                       ","         YY                       ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","           YYYYYYYYYYYYYYYY       ","           YYYYYYYYYYYYYYYY       ","            YYYYYYYYYYYYYY        ","                 YYY              ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "],["                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                YYYY              ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  ","                                  "]]

        function registerNailongMultiblock(opts) {
            var ctrlId = rl(opts.id)
            var rootState = $StateMachine.createMultiblockDefault(
                function () { return $MachineState.baseBuilder().lightLevel($Integer.valueOf(15)) },
                function () { return new $IModelRenderer(rl(opts.modelId)) }
            )

            var srcTrait = new $SourceTraitDef()
            srcTrait.setName('source_in')
            srcTrait.setCapacity(20000)
            srcTrait.setMaxReceive(20000)
            srcTrait.setMaxExtract(20000)
            srcTrait.setExposeToDevices(true)
            srcTrait.setRecipeHandlerIO($IO.NONE)
            srcTrait.getCapabilityIO().setAllIO($IO.IN)

            var manaTrait = new $FluidTankTraitDef()
            manaTrait.setName('mana_in')
            manaTrait.setTankSize(1)
            manaTrait.setCapacity(200000)
            manaTrait.setRecipeHandlerIO($IO.NONE)
            manaTrait.getCapabilityIO().setAllIO($IO.IN)

            var airTrait = new $PNCAirTraitDef()
            airTrait.setName('air_in')
            airTrait.setVolume(5000)
            airTrait.setDangerPressure($Float.valueOf(5.0))
            airTrait.setCriticalPressure($Float.valueOf(7.0))
            airTrait.setMaxPressure($Float.valueOf(7.0))
            airTrait.setRecipeHandlerIO($IO.NONE)
            airTrait.getCapabilityIO().setAllIO($IO.BOTH)

            var energyTrait = new $FETraitDef()
            energyTrait.setName('energy_in')
            energyTrait.setCapacity(opts.isChubby ? 1600000000 : 360000000)
            energyTrait.setMaxReceive(opts.isChubby ? 64000000 : 16000000)
            energyTrait.setMaxExtract(opts.isChubby ? 64000000 : 16000000)
            energyTrait.setRecipeHandlerIO($IO.NONE)
            energyTrait.getCapabilityIO().setAllIO($IO.IN)

            var unitTrait = new $ItemSlotTraitDef()
            unitTrait.setName('unit_slots')
            unitTrait.setSlotSize(opts.isChubby ? 10 : 9)
            unitTrait.setSlotLimit(1)
            unitTrait.setDropItems(true)
            unitTrait.setGuiIO($IO.BOTH)
            unitTrait.setRecipeHandlerIO($IO.NONE)
            unitTrait.getCapabilityIO().setAllIO($IO.NONE)
            unitTrait.getItemFilterSettings().setEnable(true)
            unitTrait.getItemFilterSettings().setWhitelist(true)
            unitTrait.getItemFilterSettings().setMatchComponent(false)

            var bindTrait = new $ItemSlotTraitDef()
            bindTrait.setName('bind_slot')
            bindTrait.setSlotSize(1)
            bindTrait.setSlotLimit(1)
            bindTrait.setDropItems(true)
            bindTrait.setGuiIO($IO.BOTH)
            bindTrait.setRecipeHandlerIO($IO.NONE)
            bindTrait.getCapabilityIO().setAllIO($IO.NONE)
            bindTrait.getItemFilterSettings().setEnable(true)
            bindTrait.getItemFilterSettings().setWhitelist(true)
            bindTrait.getItemFilterSettings().setMatchComponent(false)

            if (opts.isChubby) {
                chubbyManaTraitRef = manaTrait
                chubbyUnitsTraitRef = unitTrait
                chubbyBindTraitRef = bindTrait
            } else {
                muscularManaTraitRef = manaTrait
                muscularUnitsTraitRef = unitTrait
                muscularBindTraitRef = bindTrait
            }

            var uiTpl = makeNailongControllerUI(opts.uiId, opts.title, opts.isChubby, unitTrait, bindTrait)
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
                    settings.addTraitDefinition(srcTrait)
                    settings.addTraitDefinition(manaTrait)
                    settings.addTraitDefinition(airTrait)
                    settings.addTraitDefinition(energyTrait)
                    settings.addTraitDefinition(unitTrait)
                    settings.addTraitDefinition(bindTrait)
                    return settings
                })
                .recipeLogicSettings($ConfigRecipeLogicSettings.builder().enable(false).build())
                .multiblockSettings(function () {
                    return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
                })
                .build()

            var cachedPattern = null
            function getPattern() {
                if (cachedPattern != null) return cachedPattern
                var pat = $FactoryBlockPattern.start()
                var aisles = opts.aisles
                for (var i = 0; i < aisles.length; i++) {
                    pat.aisle(aisles[i])
                }
                pat.where('C', $Predicates.controller(blocksPred([opts.id])))
                var palKeys = Object.keys(opts.palette)
                for (var pk = 0; pk < palKeys.length; pk++) {
                    var sym = palKeys[pk]
                    pat.where(sym, blocksPred([opts.palette[sym]]))
                }
                cachedPattern = pat.build()
                return cachedPattern
            }
            def.blockPatternFactory(getPattern)
            def.shapeInfoFactory(makeShapeInfoFactory(getPattern, opts.aisles.length))
            $MBDRegistries.MACHINE_DEFINITIONS.register(ctrlId, def)
            return def
        }

        registerNailongMultiblock({
            id: 'cmnh:chubby_nailong_controller',
            modelId: 'cmnh:block/chubby_nailong_controller',
            uiId: 'chubby_nailong_ui',
            title: '圆墩墩奶龙核心',
            isChubby: true,
            palette: {
                Y: 'cmnh:yellow_peach',
                S: 'cmnh:egg_yolk',
                W: 'cmnh:egg_white',
                G: 'cmnh:milk_algae',
                K: 'cmnh:longan_pit',
                B: 'cmnh:flavor_gradient_gloves'
            },
            aisles: NAILONG_CHUBBY_AISLES,
            tooltips: [
                '§e圆墩墩奶龙多方块核心控制器§r',
                '§7承载创造资源单元与通用创造单元§r'
            ]
        })

        registerNailongMultiblock({
            id: 'cmnh:muscular_nailong_controller',
            modelId: 'cmnh:block/muscular_nailong_controller',
            uiId: 'muscular_nailong_ui',
            title: '肌肉奶龙核心',
            isChubby: false,
            palette: {
                Y: 'cmnh:yellow_peach',
                S: 'cmnh:egg_yolk',
                W: 'cmnh:egg_white',
                G: 'cmnh:milk_algae',
                K: 'cmnh:longan_pit',
                B: 'cmnh:brown_coconut',
                A: 'cmnh:flavor_gradient_gloves'
            },
            aisles: NAILONG_MUSCULAR_AISLES,
            tooltips: [
                '§d肌肉奶龙多方块核心控制器§r',
                '§7承载创造权能单元§r'
            ]
        })

        // ── E2. 奶豆多方块核心（29×27×21，替代单方块权能端口，成型即自动亮起并负责样本学习、激活与权能卡写入） ──
        var NAIDOU_AISLES = [["                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","            S   S            ","           YSSSSSY           ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","           YYYYYYY           ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","                             ","                             ","           YS   SY           ","          YYS   SYY          ","          YYSSSSSYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","          YYYYYYYYY          ","           YYYYYYY           ","            YYYYY            ","                             ","                             ","                             ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","                             ","           YS   SY           ","          YYS   SYY          ","         YYYS   SYYY         ","        YYYY     YYYY        ","        YYYY     YYYY        ","        YYYY     YYYY        ","       YYYYY     YYYYY       ","       YYYYY     YYYYY       ","       YYYYY     YYYYY       ","        YYYYYYYYYYYYY        ","        YYYYYYYYYYYYY        ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","         YYYYYYYYYYY         ","          YYYYYYYYY          ","           YYYYYYY           ","            YYYYY            ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","          SSSSSSSSS          ","         YYYS   SYYY         ","        YYYYS   SYYYY        ","       YYYY       YYYY       ","       YYYY       YYYY       ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","       YYYY       YYYY       ","       YYYYY     YYYYY       ","        YYYYYYYYYYYYY        ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","          YYYYYYYYY          ","           YYYYYYY           ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","           SSSSSSS           ","         SSSSSSSSSSS         ","       YYYYYS   SYYYYY       ","      YYYYY       YYYYY      ","      YYYY         YYYY      ","     YYYY           YYYY     ","     YYYY           YYYY     ","     YYYY           YYYY     ","     YYY             YYY     ","     YYY             YYY     ","     YYY             YYY     ","     YYYY           YYYY     ","     YYYY           YYYY     ","      YYY           YYY      ","      YYYY         YYYY      ","      YYYY         YYYY      ","       YYYY       YYYY       ","       YYYYY     YYYYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","           YYYYYYY           ","                             ","                             "],["                             ","                             ","                             ","            SSSSS            ","         SSSSSSSSSSS         ","       SSSYYYYYYYYYSSS       ","      YYYYY       YYYYY      ","     YYYY           YYYY     ","     YYY             YYY     ","    YYYY             YYYY    ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","     YYY             YYY     ","      YYY           YYY      ","      YYY           YYY      ","       YYY         YYY       ","       YYYY       YYYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","           YYYYYYY           ","                             "],["                             ","                             ","                             ","          SSSSSSSSS          ","        SSSSSSSSSSSSS        ","       SSYYYYYYYYYYYSS       ","      YYY           YYY      ","     YYY             YYY     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","   YYY                 YYY   ","   YYY                 YYY   ","   YYY                 YYY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","     YYY             YYY     ","      YYY           YYY      ","       YY           YY       ","       YYYY       YYYY       ","        YYYYYYYYYYYYY        ","          YYYYYYYYY          ","             YYY             "],["                             ","                             ","                             ","         SSSSSSSSSSS         ","       SSSSSSSSSSSSSSS       ","      SSYYYYYYYYYYYYYSS      ","     YYY             YYY     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","   YY                   YY   ","   YY                   YY   ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","      YYY           YYY      ","       YYY         YYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","           YYYYYYY           "],["       YYYY       YYYY       ","       YYYY       YYYY       ","       SSSS       SSSS       ","       SSSSSSSSSSSSSSS       ","       SSSSSSSSSSSSSSS       ","     SSYYYYWWWWWWWYYYYSS     ","     YYY             YYY     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","  YYY                   YYY  ","  YY                     YY  ","  YY                     YY  ","  YYY                   YYY  ","  YYY                   YYY  ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","      YY             YY      ","      YYYY         YYYY      ","       YYYYYYYYYYYYYYY       ","         YYYYYYYYYYY         ","           YYYYYYY           "],["       YYYY       YYYY       ","       YYYY       YYYY       ","       SSSS       SSSS       ","       SSSSSSSSSSSSSSS       ","       SSSSSSSSSSSSSSSS      ","     SSYYYYWWWWWWWYYYYSS     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","  YYY                   YYY  ","  YY                     YY  ","  YY                     YY  ","  YY                     YY  ","  YYY                   YYY  ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YY                 YY    ","    YYY               YYY    ","     YYY             YYY     ","      YY             YY      ","      YYY           YYY      ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYY        ","          YYYYYYYYY          "],["       YYYY       YYYY       ","       YYYY       YYYY       ","       SSSS       SSSS       ","       SSSSSSSSSSSSSSS       ","       SSSSSSSSSSSSSSSS      ","     SSYYYYWWWWWWWYYYYSS     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","  YYY                   YYY  ","  YY                     YY  ","  YY                     YY  ","  YY                     YY  ","  YYY                   YYY  ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YY                 YY    ","    YYY               YYY    ","     YYY             YYY     ","      YY             YY      ","      YYY           YYY      ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYY        ","          YYYYYYYYY          "],["       YYYY       YYYY       ","       YYYY       YYYY       ","       SSSS       SSSS       ","       SSSSSSSSSSSSSSS       ","       SSSSSSSSSSSSSSSS      ","     SSYYYYWWWWWWWYYYYSS     ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","YYY YY                 YY YYY","YYYYY         C         YYYYY","YYYY                     YYYY","YYYY                     YYYY"," YYY                     YYY ","  YYY                   YYY  ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YY                 YY    ","    YYY               YYY    ","     YYY             YYY     ","      YY             YY      ","      YYYY         YYYY      ","       YYYYYYYYYYYYYYY       ","         YYYYYYYYYYY         ","           YYYYYYY           "],["        YY         YY        ","        YY         YY        ","                             ","        SSSSSSSSSSSSS        ","       SSSSSSSSSSSSSSSS      ","     SSYYYYWWWWWWWYYYYSS     ","    YYY               YYY    ","    YY                 YY    "," YY YY                 YY YY ","YYY YY                 YY YYY","YYYYY                   YYYYY","YYYY                     YYYY","YYYY                     YYYY"," YYY                     YYY "," YYYY                   YYYY ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","      YYY           YYY      ","       YYY         YYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","           YYYYYYY           "],["                             ","                             ","                             ","         SSSSSSSSSSS         ","       SSSSSSSSSSSSSSS       ","      SYYYYWWWWWWWYYYYS      ","     YYY             YYY     ","    YYY               YYY    "," YY YY                 YY YY ","YYY YY                 YY YYY","YYYYY                   YYYYY","YYYYY                   YYYYY","YYYYY                   YYYYY"," YYYY                   YYYY "," YYYY                   YYYY ","   YY                   YY   ","   YY                   YY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","     YYY             YYY     ","      YY             YY      ","      YYY           YYY      ","       YYYY       YYYY       ","        YYYYYYYYYYYYY        ","          YYYYYYYYY          ","            YYYYY            "],["                             ","                             ","                             ","          SSSSSSSSS          ","       SSSSSSSSSSSSSSS       ","      SYYYYWWWWWWWYYYYS      ","     YYY             YYY     ","    YYY               YYY    "," YY YY                 YY YY ","YYY YY                 YY YYY","YYYYY                   YYYYY","YYYYY                   YYYYY","YYYYY                   YYYYY"," YYYY                   YYYY ","   YY                   YY   ","   YYY                 YYY   ","   YYY                 YYY   ","    YY                 YY    ","    YYY               YYY    ","     YY               YY     ","     YYY             YYY     ","      YYY           YYY      ","       YYYY       YYYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","           YYYYYYY           ","                             "],["                             ","                             ","                             ","           SSSSSSS           ","        SSYYYYYYYYYSS        ","       YYYYYYYYYYYYYYY       ","     YYYY           YYYY     ","     YYY             YYY     ","    YYY               YYY    "," YY YY                 YY YY "," YY YY                 YY YY "," YYYY                   YYYY "," YYYY                   YYYY ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","    YYY               YYY    ","    YYY               YYY    ","     YYY             YYY     ","     YYY             YYY     ","      YYYY         YYYY      ","       YYYY       YYYY       ","        YYYYYYYYYYYYY        ","         YYYYYYYYYYY         ","          YYYYYYYYY          ","             YYY             ","                             "],["                             ","                             ","                             ","                             ","         SYYYYYYYYYS         ","       YYYYYYYYYYYYYYY       ","      YYYYY       YYYYY      ","     YYYY           YYYY     ","    YYY               YYY    ","    YYY               YYY    ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","    YY                 YY    ","    YYY               YYY    ","    YYY               YYY    ","     YYY             YYY     ","     YYY             YYY     ","      YYY           YYY      ","      YYYYY       YYYYY      ","       YYYYYY   YYYYYY       ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYY        ","           YYYYYYY           ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","           YYYYYYY           ","         YYYYYYYYYYY         ","       YYYYYYYYYYYYYYY       ","      YYYYY       YYYYY      ","     YYYY           YYYY     ","     YYY             YYY     ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","    YYY               YYY    ","     YYY             YYY     ","     YYY             YYY     ","     YYYY           YYYY     ","      YYYY         YYYY      ","       YYYYYY   YYYYYY       ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYY        ","        YYYYYYYYYYYYY        ","        GGGYYYYYYY           ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","           YYYYYYY           ","        YYYYYYYYYYYYY        ","       YYYYYYYYYYYYYYY       ","      YYYYY       YYYYY      ","      YYY           YYY      ","     YYYY           YYYY     ","     YYYY           YYYY     ","     YYYY           YYYY     ","     YYYY           YYYY     ","      YYYY         YYYY      ","      YYYYY       YYYYY      ","       YYYYYY   YYYYYY       ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYG        ","        YYYYYYYYYYYYG        ","        GYYGYYYYYGKYG        ","        GGGG YYY GGGG        ","                             ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","                             ","           YYWYWYY           ","         YYYYYYYYYYY         ","       YYYYYYYYYYYYYYY       ","       YYYYYYYYY YYYYY       ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYY       YYYYY      ","      YYYYYY     YYYYYY      ","       YYYYYYYYYYYYYYY       ","       YYYYYYYYYYYYYYY       ","        YYYYYYYYYYYYY        ","         YYYBBBBBYYY         ","        GGGGYYYYYGGGG        ","        GKKG YYY GKKG        ","        GKKG     GKKG        ","        GGGG     GGGG        ","                             ","                             ","                             ","                             ","                             "],["                             ","                             ","                             ","                             ","                             ","                             ","                             ","           WWWWWWW           ","         YWWWWWWWWWY         ","        YYWWWWWWWWWYY        ","        YWWWWWWWWWWWY        ","        YYWWWWWWWWWYY        ","        YYWWWWWWWWWYY        ","        YYWWWWWWWWWYY        ","         YYWWWWWWWYY         ","          YYYYYYYYY          ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             ","                             "]]
        ;(function () {
            var naidouId = rl('cmnh:naidou_controller')
            var naidouModelRl = rl('cmnh:block/naidou_controller')
            var naidouRootState = $MachineState.baseBuilder()
                .renderer(function () { return new $IModelRenderer(naidouModelRl) })
                .lightLevel($Integer.valueOf(0))
                .child('formed', function (formed) {
                    formed
                        .lightLevel($Integer.valueOf(15))
                        .child('working', function (working) {
                            working
                                .lightLevel($Integer.valueOf(15))
                                .child('waiting')
                        })
                        .child('suspend')
                })
                .build()

            var portInTrait = new $ItemSlotTraitDef()
            portInTrait.setName('port_inputs')
            portInTrait.setSlotSize(9)
            portInTrait.setSlotLimit(64)
            portInTrait.setDropItems(true)
            portInTrait.setGuiIO($IO.BOTH)
            portInTrait.setRecipeHandlerIO($IO.NONE)
            portInTrait.getCapabilityIO().setAllIO($IO.BOTH)
            portInTrait.getItemFilterSettings().setEnable(true)
            portInTrait.getItemFilterSettings().setWhitelist(false)
            portInTrait.getItemFilterSettings().setMatchComponent(false)
            naidouInputsTraitRef = portInTrait

            var portCatalystTrait = new $ItemSlotTraitDef()
            portCatalystTrait.setName('port_catalyst')
            portCatalystTrait.setSlotSize(1)
            portCatalystTrait.setSlotLimit(64)
            portCatalystTrait.setDropItems(true)
            portCatalystTrait.setGuiIO($IO.BOTH)
            portCatalystTrait.setRecipeHandlerIO($IO.NONE)
            portCatalystTrait.getCapabilityIO().setAllIO($IO.BOTH)
            portCatalystTrait.getItemFilterSettings().setEnable(true)
            portCatalystTrait.getItemFilterSettings().setWhitelist(true)
            portCatalystTrait.getItemFilterSettings().setMatchComponent(false)
            naidouCatalystTraitRef = portCatalystTrait

            var portUnitTrait = new $ItemSlotTraitDef()
            portUnitTrait.setName('port_units')
            portUnitTrait.setSlotSize(1)
            portUnitTrait.setSlotLimit(1)
            portUnitTrait.setDropItems(true)
            portUnitTrait.setGuiIO($IO.BOTH)
            portUnitTrait.setRecipeHandlerIO($IO.NONE)
            portUnitTrait.getCapabilityIO().setAllIO($IO.NONE)
            portUnitTrait.getItemFilterSettings().setEnable(true)
            portUnitTrait.getItemFilterSettings().setWhitelist(true)
            portUnitTrait.getItemFilterSettings().setMatchComponent(false)
            naidouUnitsTraitRef = portUnitTrait

            var naidouUiTpl = makeNaidouControllerUI(portInTrait, portCatalystTrait, portUnitTrait)
            var naidouDef = $MultiblockMachineDefinition.builder()
                .id(naidouId)
                .rootState(naidouRootState)
                .blockProperties($ConfigBlockProperties.builder().build())
                .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList([
                    '§e奶豆多方块核心控制器§r',
                    '§7投入物品样本学习激活创造资源单元，或将权能卡写入创造权能单元§r'
                ])).build())
                .machineSettings(function () {
                    var settings = $ConfigMachineSettings.builder()
                        .hasUI(true)
                        .uiTemplate(naidouUiTpl)
                        .build()
                    settings.addTraitDefinition(portInTrait)
                    settings.addTraitDefinition(portCatalystTrait)
                    settings.addTraitDefinition(portUnitTrait)
                    return settings
                })
                .recipeLogicSettings($ConfigRecipeLogicSettings.builder().enable(false).build())
                .multiblockSettings(function () {
                    return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
                })
                .build()

            var naidouCachedPattern = null
            var naidouPalette = {
                Y: 'cmnh:yellow_peach',
                S: 'cmnh:egg_yolk',
                W: 'cmnh:egg_white',
                G: 'cmnh:milk_algae',
                K: 'cmnh:longan_pit',
                B: 'cmnh:brown_coconut'
            }
            function getNaidouPattern() {
                if (naidouCachedPattern != null) return naidouCachedPattern
                var pat = $FactoryBlockPattern.start()
                for (var i = 0; i < NAIDOU_AISLES.length; i++) {
                    pat.aisle(NAIDOU_AISLES[i])
                }
                pat.where('C', $Predicates.controller(blocksPred(['cmnh:naidou_controller'])))
                var palKeys = Object.keys(naidouPalette)
                for (var pk = 0; pk < palKeys.length; pk++) {
                    var sym = palKeys[pk]
                    pat.where(sym, blocksPred([naidouPalette[sym]]))
                }
                naidouCachedPattern = pat.build()
                return naidouCachedPattern
            }
            naidouDef.blockPatternFactory(getNaidouPattern)
            naidouDef.shapeInfoFactory(makeShapeInfoFactory(getNaidouPattern, NAIDOU_AISLES.length))
            $MBDRegistries.MACHINE_DEFINITIONS.register(naidouId, naidouDef)
        })()

        // ── E. 前期开荒双小型多方块：星火原始窑 (3×3×3) 与微光育苗箱 (3×3×3) ──
        var kilnId = rl('cmnh:starfire_primitive_kiln')
        var kilnIdleRl = rl('cmnh:block/starfire_primitive_kiln')
        var kilnActiveRl = rl('cmnh:block/starfire_primitive_kiln_active')
        var kilnRootState = $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(kilnIdleRl) })
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working
                            .renderer(function () { return new $IModelRenderer(kilnActiveRl) })
                            .lightLevel($Integer.valueOf(13))
                            .child('waiting')
                    })
                    .child('suspend')
            })
            .build()

        var kilnInTrait = new $ItemSlotTraitDef()
        kilnInTrait.setName('kiln_in')
        kilnInTrait.setSlotSize(3)
        kilnInTrait.setDropItems(true)
        kilnInTrait.setGuiIO($IO.BOTH)
        kilnInTrait.setRecipeHandlerIO($IO.IN)
        kilnInTrait.getCapabilityIO().setAllIO($IO.IN)

        var kilnOutTrait = new $ItemSlotTraitDef()
        kilnOutTrait.setName('kiln_out')
        kilnOutTrait.setSlotSize(2)
        kilnOutTrait.setDropItems(true)
        kilnOutTrait.setGuiIO($IO.OUT)
        kilnOutTrait.setRecipeHandlerIO($IO.OUT)
        kilnOutTrait.getCapabilityIO().setAllIO($IO.OUT)

        var kilnUiTpl = makePrimitiveKilnControllerUI(kilnInTrait, kilnOutTrait)
        var kilnDef = $MultiblockMachineDefinition.builder()
            .id(kilnId)
            .rootState(kilnRootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList([
                '§63×3×3 早期并列焖烧冶炼窑主控§r',
                '§7免仓口直放直取，烧制焦炭、青铜与应急钢锭§r'
            ])).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(kilnUiTpl)
                    .build()
                settings.addTraitDefinition(kilnInTrait)
                settings.addTraitDefinition(kilnOutTrait)
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                .enable(true)
                .recipeType(rl('cmnh:starfire_primitive_kiln'))
                .build())
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(true).build()
            })
            .build()

        var kilnCachedPattern = null
        function getKilnPattern() {
            if (kilnCachedPattern != null) return kilnCachedPattern
            kilnCachedPattern = buildBlueprintPattern(CMNH_MBD2_BLUEPRINTS.K1)
            return kilnCachedPattern
        }
        kilnDef.blockPatternFactory(getKilnPattern)
        kilnDef.shapeInfoFactory(makeShapeInfoFactory(getKilnPattern, 3))
        $MBDRegistries.MACHINE_DEFINITIONS.register(kilnId, kilnDef)

        var nurseryId = rl('cmnh:glimmer_nursery')
        var nurseryIdleRl = rl('cmnh:block/glimmer_nursery')
        var nurseryActiveRl = rl('cmnh:block/glimmer_nursery_active')
        var nurseryRootState = $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(nurseryIdleRl) })
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working
                            .renderer(function () { return new $IModelRenderer(nurseryActiveRl) })
                            .lightLevel($Integer.valueOf(12))
                            .child('waiting')
                    })
                    .child('suspend')
            })
            .build()

        var nurseryInTrait = new $ItemSlotTraitDef()
        nurseryInTrait.setName('nursery_in')
        nurseryInTrait.setSlotSize(2)
        nurseryInTrait.setDropItems(true)
        nurseryInTrait.setGuiIO($IO.BOTH)
        nurseryInTrait.setRecipeHandlerIO($IO.IN)
        nurseryInTrait.getCapabilityIO().setAllIO($IO.IN)

        var nurseryOutTrait = new $ItemSlotTraitDef()
        nurseryOutTrait.setName('nursery_out')
        nurseryOutTrait.setSlotSize(4)
        nurseryOutTrait.setDropItems(true)
        nurseryOutTrait.setGuiIO($IO.OUT)
        nurseryOutTrait.setRecipeHandlerIO($IO.OUT)
        nurseryOutTrait.getCapabilityIO().setAllIO($IO.OUT)

        var nurseryUiTpl = makeGlimmerNurseryControllerUI(nurseryInTrait, nurseryOutTrait)
        var nurseryDef = $MultiblockMachineDefinition.builder()
            .id(nurseryId)
            .rootState(nurseryRootState)
            .blockProperties($ConfigBlockProperties.builder().build())
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList([
                '§a3×3×3 零耗能微光生态育苗箱主控§r',
                '§7放入 1 颗树苗或作物母种永久免耗能培育，投骨粉或粪肥四倍速暴产§r'
            ])).build())
            .machineSettings(function () {
                var settings = $ConfigMachineSettings.builder()
                    .hasUI(true)
                    .uiTemplate(nurseryUiTpl)
                    .build()
                settings.addTraitDefinition(nurseryInTrait)
                settings.addTraitDefinition(nurseryOutTrait)
                return settings
            })
            .recipeLogicSettings($ConfigRecipeLogicSettings.builder()
                .enable(true)
                .recipeType(rl('cmnh:glimmer_nursery'))
                .build())
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(true).build()
            })
            .build()

        var nurseryCachedPattern = null
        function getNurseryPattern() {
            if (nurseryCachedPattern != null) return nurseryCachedPattern
            nurseryCachedPattern = buildBlueprintPattern(CMNH_MBD2_BLUEPRINTS.N1)
            return nurseryCachedPattern
        }
        nurseryDef.blockPatternFactory(getNurseryPattern)
        nurseryDef.shapeInfoFactory(makeShapeInfoFactory(getNurseryPattern, 3))
        $MBDRegistries.MACHINE_DEFINITIONS.register(nurseryId, nurseryDef)
    })

    // 4. 所有模组流体与物品注册完成后，设置魔力/普通流体过滤器与双奶龙核心槽位白名单
    StartupEvents.postInit(function () {
        try {
            var manaRl = rl('curvy_magic:mana')
            var srcRl = rl('curvy_magic:source')
            if ($BuiltInRegistries.FLUID.containsKey(manaRl)) {
                var manaFluid = $BuiltInRegistries.FLUID.get(manaRl)
                var manaTargets = manaInTraitRefs.concat([chubbyManaTraitRef, muscularManaTraitRef])
                for (var mi = 0; mi < manaTargets.length; mi++) {
                    if (!manaTargets[mi]) continue
                    var mf = manaTargets[mi].getFluidFilterSettings()
                    mf.setEnable(true)
                    mf.setWhitelist(true)
                    mf.getFilterFluids().clear()
                    mf.getFilterFluids().add(new $FluidStack(manaFluid, 1000))
                }
                for (var fi = 0; fi < fluidInTraitRefs.length; fi++) {
                    var ff = fluidInTraitRefs[fi].getFluidFilterSettings()
                    ff.setEnable(true)
                    ff.setWhitelist(false)
                    ff.getFilterFluids().clear()
                    ff.getFilterFluids().add(new $FluidStack(manaFluid, 1000))
                    if ($BuiltInRegistries.FLUID.containsKey(srcRl)) {
                        ff.getFilterFluids().add(new $FluidStack($BuiltInRegistries.FLUID.get(srcRl), 1000))
                    }
                }
            }

            var populateItemWhitelist = function (traitRef, itemIds) {
                if (!traitRef) return
                var f = traitRef.getItemFilterSettings()
                f.setEnable(true)
                f.setWhitelist(true)
                f.setMatchComponent(false)
                f.getFilterItems().clear()
                for (var i = 0; i < itemIds.length; i++) {
                    var itemRl = rl(itemIds[i])
                    if ($BuiltInRegistries.ITEM.containsKey(itemRl)) {
                        f.getFilterItems().add(new $ItemStack($BuiltInRegistries.ITEM.get(itemRl)))
                    }
                }
            }

            populateItemWhitelist(chubbyUnitsTraitRef, [
                'simcreative:general_disk_1',
                'simcreative:general_disk_2',
                'simcreative:general_disk_3',
                'simcreative:general_disk_4',
                'simcreative:general_disk_5',
                'simcreative:creative_unit'
            ])
            populateItemWhitelist(muscularUnitsTraitRef, [
                'simcreative:ability_unit'
            ])
            populateItemWhitelist(chubbyBindTraitRef, [
                'simcreative:binding_card'
            ])
            populateItemWhitelist(muscularBindTraitRef, [
                'simcreative:binding_card'
            ])
            var populateItemBlacklist = function (traitRef, itemIds) {
                if (!traitRef) return
                var f = traitRef.getItemFilterSettings()
                f.setEnable(true)
                f.setWhitelist(false)
                f.setMatchComponent(false)
                f.getFilterItems().clear()
                for (var i = 0; i < itemIds.length; i++) {
                    var itemRl = rl(itemIds[i])
                    if ($BuiltInRegistries.ITEM.containsKey(itemRl)) {
                        f.getFilterItems().add(new $ItemStack($BuiltInRegistries.ITEM.get(itemRl)))
                    }
                }
            }

            populateItemBlacklist(naidouInputsTraitRef, [
                'avaritia:infinity_catalyst'
            ])
            populateItemWhitelist(naidouCatalystTraitRef, [
                'avaritia:infinity_catalyst'
            ])
            populateItemWhitelist(naidouUnitsTraitRef, [
                'simcreative:general_disk_1',
                'simcreative:general_disk_2',
                'simcreative:general_disk_3',
                'simcreative:general_disk_4',
                'simcreative:general_disk_5',
                'simcreative:ability_unit'
            ])

            if (plantingTraitRef) {
                var seedWhitelist = [
                    'minecraft:wheat_seeds',
                    'minecraft:carrot',
                    'minecraft:potato',
                    'minecraft:beetroot_seeds',
                    'minecraft:melon_seeds',
                    'minecraft:pumpkin_seeds',
                    'minecraft:sugar_cane',
                    'minecraft:bamboo',
                    'minecraft:cactus',
                    'minecraft:sweet_berries',
                    'minecraft:glow_berries',
                    'minecraft:nether_wart',
                    'minecraft:cocoa_beans',
                    'minecraft:kelp',
                    'minecraft:oak_sapling',
                    'minecraft:spruce_sapling',
                    'minecraft:birch_sapling',
                    'minecraft:jungle_sapling',
                    'minecraft:acacia_sapling',
                    'minecraft:dark_oak_sapling',
                    'minecraft:cherry_sapling',
                    'ars_nouveau:sourceberry_bush',
                    'ars_nouveau:blue_archwood_sapling',
                    'ars_nouveau:red_archwood_sapling',
                    'ars_nouveau:green_archwood_sapling',
                    'ars_nouveau:purple_archwood_sapling',
                    'occultism:datura_seeds',
                    'animusnv:blood_sapling',
                    'neovitae:weak_tau',
                    'neovitae:strong_tau'
                ]
                try {
                    var $CropReg = Java.loadClass('com.blakebr0.mysticalagriculture.registry.CropRegistry')
                    $CropReg.getInstance().getCrops().forEach(function (crop) {
                        if (!crop || !crop.isEnabled()) return
                        var seedObj = crop.getSeedsItem()
                        if (!seedObj) return
                        var sid = String($BuiltInRegistries.ITEM.getKey(seedObj))
                        if (sid && sid !== 'minecraft:air') {
                            seedWhitelist.push(sid)
                        }
                    })
                } catch (cropErr) {
                    console.warn('[CMNH MBD2 PostInit Planting Whitelist] ' + cropErr)
                }
                populateItemWhitelist(plantingTraitRef, seedWhitelist)
            }
        } catch (err) {
            console.error('[CMNH MBD2 PostInit Filter] ' + err)
        }
    })
})()
