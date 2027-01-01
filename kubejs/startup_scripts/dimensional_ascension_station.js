// ============================================================================
// CMNH v0.2.0 维度飞升基站 MBD2 多方块注册与 JEI 配方页
//   - 主控：cmnh:dimensional_ascension_station
//   - 结构：直读内嵌冻结蓝图 AscensionGeometry.getBlueprint()
//       * 内台 17×6×34 / 完整体 45×18×48 双阶段 3D 预览
//       * c 支持 8 态切制铜变体，P 支持 27 处仓口位（4 阶 × 3 类能量仓）
//       * L 发射台仅在中心格要求 1 件 ad_astra:launch_pad，外环 8 格放行以兼容 mbd2:mbd_gadgets
//   - 运行时逻辑与两阶段校验由 Java AscensionStationService 接管
// ============================================================================

(function () {
    var $ArrayList = Java.loadClass('java.util.ArrayList')
    var $Integer = Java.loadClass('java.lang.Integer')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $Mbd2ShapeInfoBridge = Java.loadClass('com.cmnh.curvymagic.bridge.Mbd2ShapeInfoBridge')
    var $AscensionGeometry = Java.loadClass('com.cmnh.curvymagic.ascension.AscensionGeometry')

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
    var $StyleOrigin = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin')

    var STATION_ID = 'cmnh:dimensional_ascension_station'
    var EYE_RECIPE_TYPE_ID = 'cmnh:dimensional_ascension_eye'
    var IDLE_MODEL = 'cmnh:block/dimensional_ascension_station'
    var ACTIVE_MODEL = 'cmnh:block/dimensional_ascension_station_active'

    var BAR_FRAME_BG = new $ColorRectTexture(0xCC0A0E12 | 0)
    var GTL_CHASSIS_BG = $SpriteTexture.of('ldlib2:textures/gui/background.png').setBorder(4)
    var GTL_BEZEL_BG = $SpriteTexture.of('ldlib2:textures/gui/background_inverse.png').setBorder(4)
    var GTL_DISPLAY_BG = $SpriteTexture.of('curvy_magic:textures/gui/gtl_display.png').setBorder(0)
    var ENERGY_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/energy_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)
    var MANA_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/mana_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)
    var SOURCE_BAR_XP = $SpriteTexture.of('cmnh:textures/gui/source_bar_xp.png').setBorder(0).setWrapMode($WrapMode.REPEAT)

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    function charToStr(ch) {
        if (typeof ch === 'number') return String.fromCharCode(ch)
        return String(ch)
    }

    function javaSetToJsArray(jSet) {
        var out = []
        if (!jSet) return out
        var it = jSet.iterator()
        while (it.hasNext()) {
            out.push(String(it.next()))
        }
        return out
    }

    function makeTooltipList(lines) {
        var list = new $ArrayList()
        for (var i = 0; i < lines.length; i++) {
            list.add($Component.literal(lines[i]))
        }
        return list
    }

    function buildStagePattern(bp, stageBp) {
        var W = Number(stageBp.sizeX())
        var H = Number(stageBp.sizeY())
        var D = Number(stageBp.sizeZ())
        var ox = Number(stageBp.originX())
        var oy = Number(stageBp.originY())
        var oz = Number(stageBp.originZ())

        var grid = []
        for (var z = 0; z < D; z++) {
            var ySlice = []
            for (var y = 0; y < H; y++) {
                var xRow = []
                for (var x = 0; x < W; x++) {
                    xRow.push(' ')
                }
                ySlice.push(xRow)
            }
            grid.push(ySlice)
        }

        var usedChars = {}

        var airList = stageBp.forcedAirVoxels()
        for (var ai = 0; ai < airList.size(); ai++) {
            var av = airList.get(ai)
            var ax = Number(av.lx()) + ox
            var ay = Number(av.ly()) + oy
            var az = Number(av.lz()) + oz
            if (az >= 0 && az < D && ay >= 0 && ay < H && ax >= 0 && ax < W) {
                grid[az][ay][ax] = 'A'
                usedChars['A'] = true
            }
        }

        var solidList = stageBp.solidVoxels()
        for (var si = 0; si < solidList.size(); si++) {
            var sv = solidList.get(si)
            var lx = Number(sv.lx())
            var ly = Number(sv.ly())
            var lz = Number(sv.lz())
            var gx = lx + ox
            var gy = ly + oy
            var gz = lz + oz
            if (gz < 0 || gz >= D || gy < 0 || gy >= H || gx < 0 || gx >= W) continue
            var sym = charToStr(sv.symbol())
            // ad_astra:launch_pad 放置单件后自动展开 3×3，仅中心格标记为 L，外环 8 格保持通配以兼容 mbd2:mbd_gadgets
            if (sym === 'L') {
                if (lx === 0 && ly === 3 && lz === 0) {
                    grid[gz][gy][gx] = 'L'
                    usedChars['L'] = true
                }
                continue
            }
            grid[gz][gy][gx] = sym
            usedChars[sym] = true
        }

        var pat = $FactoryBlockPattern.start()
        for (var pz = 0; pz < D; pz++) {
            var aisle = []
            for (var py = 0; py < H; py++) {
                aisle.push(grid[pz][py].join(''))
            }
            pat.aisle(aisle)
        }

        pat.where(' ', $Predicates.any())
        pat.where('C', $Predicates.controller($Mbd2ShapeInfoBridge.strictBlock(STATION_ID)))
        if (usedChars['A']) {
            pat.where('A', $Predicates.air())
        }
        if (usedChars['P']) {
            var hatchBlocks = javaSetToJsArray(bp.allowedHatches())
            pat.where('P', $Mbd2ShapeInfoBridge.padPredicate(
                'minecraft:polished_deepslate',
                hatchBlocks,
                [],
                null,
                0
            ))
        }
        if (usedChars['c']) {
            var copperBlocks = javaSetToJsArray(bp.cutCopperVariants())
            pat.where('c', $Mbd2ShapeInfoBridge.matchWithDisplay(
                'minecraft:cut_copper',
                copperBlocks,
                []
            ))
        }

        var palEntries = bp.palette().entrySet().iterator()
        while (palEntries.hasNext()) {
            var entry = palEntries.next()
            var pSym = charToStr(entry.getKey())
            var pBlk = String(entry.getValue())
            if (pSym === 'C' || pSym === 'P' || pSym === 'A' || pSym === 'c' || pSym === ' ') continue
            if (!usedChars[pSym]) continue
            pat.where(pSym, $Mbd2ShapeInfoBridge.strictBlock(pBlk))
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

    // 分类 1：维度基站 · 前坛制眼（194×96，7 枚维度之眼，无三能消耗）
    // 水平：24 + 3 + 76 + 3 + 18 + 3 + 34 = 161 <= 170
    // 垂直：demoPanel(48) + gap(2) + note(10) = 60 <= 96 - 24 = 72
    function makeAscensionEyeJeiRecipeUI() {
        var h = 96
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
        display.lss('justify-content', 'center', $StyleOrigin.INLINE)
        display.layout(function (l) { l.width(178).height(h - 16).paddingAll(4).gapAll(2) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var demoPanel = new $UIElement()
        demoPanel.setId('altar_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.lss('justify-content', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(170).paddingAll(0).gapAll(3) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        var centerCol = new $UIElement()
        centerCol.setId('space_catalyst_col')
        centerCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        centerCol.layout(function (l) { l.width(24).gapAll(1) })
        centerCol.addChild(makeCenteredJeiLabel('lbl_altar_center', '§6中心', 24, 10))
        var centerFrame = new $UIElement()
        centerFrame.setId('altar_center_frame')
        centerFrame.layout(function (l) { l.paddingAll(0) })
        centerFrame.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        var centerSlot = $ItemRecipeCap.CAP.createXEITemplate()
        centerSlot.setId('@item_import_0')
        centerFrame.addChild(centerSlot)
        centerCol.addChild(centerFrame)
        demoPanel.addChild(centerCol)

        var inCol = new $UIElement()
        inCol.setId('space_in_col')
        inCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        inCol.layout(function (l) { l.width(76).gapAll(1) })
        inCol.addChild(makeCenteredJeiLabel('lbl_altar_ring', '§7前坛基座', 76, 10))

        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(1) })
        for (var r = 0; r < 2; r++) {
            var rBox = new $UIElement()
            rBox.setId('space_in_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < 4; c++) {
                var idx = 1 + r * 4 + c
                var sIn = $ItemRecipeCap.CAP.createXEITemplate()
                sIn.setId('@item_import_' + idx)
                rBox.addChild(sIn)
            }
            inGrid.addChild(rBox)
        }
        inCol.addChild(inGrid)
        demoPanel.addChild(inCol)

        var arrowCol = new $UIElement()
        arrowCol.setId('space_arrow_col')
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(18) })
        arrowCol.addChild(makeJeiCleanArrowBar(18, 14))
        demoPanel.addChild(arrowCol)

        var outCol = new $UIElement()
        outCol.setId('space_out_col')
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(34).gapAll(1) })
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_out_title', '§a产物', 34, 10))
        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        outCol.addChild(outSlot)
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_time', '§75.0s', 34, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)
        display.addChild(makeCenteredJeiLabel('lbl_jei_note', '§7内台前坛 · 8 基座', 170, 10))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    // 分类 2：维度基站 · 裂隙航线（194×146，7 条维度航线 + 2 条血魔法前坛，均消耗三能）
    // 血魔法前坛水平：24 + 3 + 76 + 3 + 18 + 3 + 34 = 161 <= 170；垂直：48 + 2 + 10 + 2 + 17*3 + 4 = 117 <= 122
    // 维度航线水平：42 + 3 + 118 = 163 <= 170；垂直：29 + 2 + 17*3 + 4 = 86 <= 122
    function makeAscensionJeiRecipeUI() {
        var h = 146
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
        display.layout(function (l) { l.width(178).height(h - 16).paddingAll(3).gapAll(1) })
        display.style(function (s) { s.backgroundTexture(GTL_DISPLAY_BG) })

        var demoPanel = new $UIElement()
        demoPanel.setId('altar_jei_demo_panel')
        demoPanel.lss('flex-direction', 'row', $StyleOrigin.INLINE)
        demoPanel.lss('align-items', 'center', $StyleOrigin.INLINE)
        demoPanel.lss('justify-content', 'center', $StyleOrigin.INLINE)
        demoPanel.layout(function (l) { l.width(170).paddingAll(0).gapAll(3) })
        demoPanel.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })

        // 中心主料或维度之眼槽位
        var centerCol = new $UIElement()
        centerCol.setId('space_catalyst_col')
        centerCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        centerCol.layout(function (l) { l.width(24).gapAll(1) })
        centerCol.addChild(makeCenteredJeiLabel('lbl_jei_catalyst', '§6中心', 24, 10))
        var centerFrame = new $UIElement()
        centerFrame.setId('altar_center_frame')
        centerFrame.layout(function (l) { l.paddingAll(0) })
        centerFrame.style(function (s) { s.backgroundTexture($IGuiTexture.EMPTY) })
        var centerSlot = $ItemRecipeCap.CAP.createXEITemplate()
        centerSlot.setId('@item_import_0')
        centerFrame.addChild(centerSlot)
        centerCol.addChild(centerFrame)
        demoPanel.addChild(centerCol)

        // 航线信息面板（仅 route_* 展示，bm_* 隐藏）
        var routeInfoCol = new $UIElement()
        routeInfoCol.setId('space_route_info_col')
        routeInfoCol.lss('display', 'none', $StyleOrigin.INLINE)
        routeInfoCol.layout(function (l) { l.width(118).gapAll(2) })
        var routeTargetLbl = new $Label()
        routeTargetLbl.setId('lbl_route_target')
        routeTargetLbl.layout(function (l) { l.width(118).height(11) })
        routeTargetLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        routeTargetLbl.setText($Component.literal('§6目标：下界'))
        routeInfoCol.addChild(routeTargetLbl)
        var routeReqLbl = new $Label()
        routeReqLbl.setId('lbl_route_req')
        routeReqLbl.layout(function (l) { l.width(118).height(11) })
        routeReqLbl.textStyle(function (s) {
            s.adaptiveWidth(false)
            s.textAlignHorizontal($Horizontal.LEFT)
            s.textAlignVertical($Vertical.CENTER)
        })
        routeReqLbl.setText($Component.literal('§7内台 · 1阶火箭'))
        routeInfoCol.addChild(routeReqLbl)
        demoPanel.addChild(routeInfoCol)

        // 前坛 8 基座辅料 4×2 网格（仅 bm_* 展示）
        var inCol = new $UIElement()
        inCol.setId('space_in_col')
        inCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        inCol.layout(function (l) { l.width(76).gapAll(1) })
        inCol.addChild(makeCenteredJeiLabel('lbl_altar_ring', '§7前坛基座', 76, 10))

        var inGrid = new $UIElement()
        inGrid.layout(function (l) { l.gapAll(1) })
        for (var r = 0; r < 2; r++) {
            var rBox = new $UIElement()
            rBox.setId('space_in_row_' + r)
            rBox.lss('flex-direction', 'row', $StyleOrigin.INLINE)
            rBox.layout(function (l) { l.gapAll(1) })
            for (var c = 0; c < 4; c++) {
                var idx = 1 + r * 4 + c
                var sIn = $ItemRecipeCap.CAP.createXEITemplate()
                sIn.setId('@item_import_' + idx)
                rBox.addChild(sIn)
            }
            inGrid.addChild(rBox)
        }
        inCol.addChild(inGrid)
        demoPanel.addChild(inCol)

        // 干净进度箭头（无文字；route_* 整列隐藏）
        var arrowCol = new $UIElement()
        arrowCol.setId('space_arrow_col')
        arrowCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        arrowCol.layout(function (l) { l.width(18) })
        arrowCol.addChild(makeJeiCleanArrowBar(18, 14))
        demoPanel.addChild(arrowCol)

        // 产物槽位与耗时（仅 bm_* 展示）
        var outCol = new $UIElement()
        outCol.setId('space_out_col')
        outCol.lss('align-items', 'center', $StyleOrigin.INLINE)
        outCol.layout(function (l) { l.width(34).gapAll(1) })
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_out_title', '§a产物', 34, 10))
        var outSlot = $ItemRecipeCap.CAP.createXEITemplate()
        outSlot.setId('@item_export_0')
        outCol.addChild(outSlot)
        outCol.addChild(makeCenteredJeiLabel('lbl_jei_time', '§710.0s', 34, 10))
        demoPanel.addChild(outCol)

        display.addChild(demoPanel)

        display.addChild(makeCenteredJeiLabel('lbl_jei_note', '§c内台前坛 · 中心不消耗', 170, 10))
        var note2 = makeCenteredJeiLabel('lbl_jei_note_2', '§d护盾魔源 I-IV 100/1.8K/4.8K/16K', 170, 10)
        note2.lss('display', 'none', $StyleOrigin.INLINE)
        display.addChild(note2)

        display.addChild(makeJeiThinBarBlock('wrap_jei_energy', 'bar_jei_energy', 'lbl_jei_energy', ENERGY_BAR_XP, '§a电力 §f0 §7FE', 170))
        display.addChild(makeJeiThinBarBlock('wrap_jei_mana', 'bar_jei_mana', 'lbl_jei_mana', MANA_BAR_XP, '§b魔力 §f0 §7Mana', 170))
        display.addChild(makeJeiThinBarBlock('wrap_jei_source', 'bar_jei_source', 'lbl_jei_source', SOURCE_BAR_XP, '§d魔源 §f0 §7Source', 170))

        bezel.addChild(display)
        root.addChild(bezel)
        return $UITemplate.of(root)
    }

    MBDRegistryEvents.recipeType(function (event) {
        var eyeRt = event.createRecipeType(rl(EYE_RECIPE_TYPE_ID))
        eyeRt.setUiTemplate(makeAscensionEyeJeiRecipeUI())
        eyeRt.setUiSize($Size.of(194, 96))
        $Mbd2ShapeInfoBridge.configureRecipeTypeIcon(eyeRt, 'cmnh:eye_the_nether')

        var rt = event.createRecipeType(rl(STATION_ID))
        rt.setUiTemplate(makeAscensionJeiRecipeUI())
        rt.setUiSize($Size.of(194, 146))
    })

    MBDRegistryEvents.machine(function () {
        var ctrlId = rl(STATION_ID)
        var idleModelRl = rl(IDLE_MODEL)
        var activeModelRl = rl(ACTIVE_MODEL)

        var tooltips = [
            '§b内台 17×6×34 · 完整体 45×18×48§r',
            '§7承接前坛制眼、三能汇聚与跨维裂隙发射§r',
            '§7发射井底中心仅需 1 座发射台，外环 8 格自动展开§r'
        ]

        var rootState = $MachineState.baseBuilder()
            .renderer(function () { return new $IModelRenderer(idleModelRl) })
            .lightLevel($Integer.valueOf(0))
            .child('formed', function (formed) {
                formed
                    .child('working', function (working) {
                        working
                            .renderer(function () { return new $IModelRenderer(activeModelRl) })
                            .lightLevel($Integer.valueOf(12))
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
            .itemProperties($ConfigItemProperties.builder().itemTooltips(makeTooltipList(tooltips)).build())
            .machineSettings(function () {
                return $ConfigMachineSettings.builder()
                    .hasUI(false)
                    .build()
            })
            .recipeLogicSettings($Mbd2ShapeInfoBridge.createDisabledRecipeLogicSettings(ctrlId, rl(EYE_RECIPE_TYPE_ID)))
            .multiblockSettings(function () {
                return $ConfigMultiblockSettings.builder().showUIOnlyFormed(false).build()
            })
            .build()

        var cachedInnerPattern = null
        var cachedOuterPattern = null

        function getInnerPattern() {
            if (cachedInnerPattern != null) return cachedInnerPattern
            var bp = $AscensionGeometry.getBlueprint()
            cachedInnerPattern = buildStagePattern(bp, bp.inner())
            return cachedInnerPattern
        }

        function getOuterPattern() {
            if (cachedOuterPattern != null) return cachedOuterPattern
            var bp = $AscensionGeometry.getBlueprint()
            cachedOuterPattern = buildStagePattern(bp, bp.outer())
            return cachedOuterPattern
        }

        var bpMeta = $AscensionGeometry.getBlueprint()
        var innerAisles = Number(bpMeta.inner().sizeZ())
        var outerAisles = Number(bpMeta.outer().sizeZ())

        def.blockPatternFactory(getInnerPattern)
        def.shapeInfoFactory($Mbd2ShapeInfoBridge.dualPreviewFactory(getInnerPattern, innerAisles, getOuterPattern, outerAisles))

        $MBDRegistries.MACHINE_DEFINITIONS.register(ctrlId, def)
    })
})()
