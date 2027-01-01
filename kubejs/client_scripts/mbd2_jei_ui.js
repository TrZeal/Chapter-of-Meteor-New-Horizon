// MBD2 JEI 配方界面客户端实时绑定（统一复用温室控制器 5px 无分段细条视觉语言）
// 涵盖：
//   - cmnh:starlight_greenhouse（魔源 / 魔力 / 电力 / 水源 4 层 5px 细条 + 文本耕土阶位徽章 + 耗时）
//   - cmnh:starlight_infusion_altar（魔源 / 魔力 2 层 5px 细条 + 自动隐藏多余空槽/空行 + 耗时）
//   - cmnh:starlight_awakening_altar（魔源 / 魔力 2 层 5px 细条 + 自动隐藏多余空槽/空行 + 耗时）

(function () {
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')

    var $ItemRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability')
    var $FluidRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.FluidRecipeCapability')
    var $FERecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability')
    var $SourceRecipeCap = Java.loadClass('com.lowdragmc.mbd2.integration.arsnouveau.ArsSourceRecipeCapability')
    var $BlockCondition = Java.loadClass('com.lowdragmc.mbd2.common.recipe.BlockCondition')

    var $Label = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.Label')
    var $ProgressBar = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar')
    var $StyleOrigin = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.style.StyleOrigin')
    var $CmnhModernUITheme = Java.loadClass('com.cmnh.curvymagic.client.CmnhModernUITheme')

    var SOIL_BLOCK_TIER = {
        'minecraft:dirt': 0,
        'minecraft:farmland': 0,
        'mysticalagriculture:inferium_farmland': 1,
        'mysticalagriculture:prudentium_farmland': 2,
        'mysticalagriculture:tertium_farmland': 3,
        'mysticalagriculture:imperium_farmland': 4,
        'mysticalagriculture:supremium_farmland': 5,
        'mysticalagradditions:insanium_farmland': 6
    }

    var SOIL_BADGE_BY_TIER = [
        '§a小型+温室 §7· 0阶+耕地',
        '§a小型+温室 §7· §a1阶+耕地',
        '§a小型+温室 §7· §22阶+耕地',
        '§b中型+温室 §7· §63阶+耕地',
        '§b中型+温室 §7· §b4阶+耕地',
        '§d大型温室 §7· §c5阶+耕地',
        '§d大型温室 §7· §56阶耕地'
    ]

    function fmtNum(n) {
        var v = Math.max(0, Math.floor(Number(n) || 0))
        if (v >= 1000000000) return (v / 1000000000).toFixed(2) + 'B'
        if (v >= 1000000) return (v / 1000000).toFixed(2) + 'M'
        if (v >= 10000) return (v / 1000).toFixed(1) + 'K'
        return String(v)
    }

    function setLabelText(ui, id, text) {
        ui.selectId(id, $Label).forEach(function (lbl) {
            lbl.setText($Component.literal(text))
        })
    }

    function setThinBarFilled(ui, barId, filled) {
        ui.selectId(barId, $ProgressBar).forEach(function (bar) {
            bar.setProgress(filled ? 1.0 : 0.0)
            bar.setRange(0, 1)
        })
    }

    function readSourceInput(recipe) {
        var total = 0
        try {
            var list = recipe.inputs ? recipe.inputs.get($SourceRecipeCap.CAP) : null
            if (list) {
                for (var i = 0; i < list.size(); i++) {
                    total += Number($SourceRecipeCap.CAP.of(list.get(i).content) || 0)
                }
            }
        } catch (err) {
            // ignore
        }
        return total
    }

    function readEnergyInput(recipe) {
        var total = 0
        var perTick = false
        try {
            var list = recipe.inputs ? recipe.inputs.get($FERecipeCap.CAP) : null
            if (list) {
                for (var i = 0; i < list.size(); i++) {
                    var c = list.get(i)
                    total += Number($FERecipeCap.CAP.of(c.content) || 0)
                    if (c.perTick) perTick = true
                }
            }
            if (total === 0 && recipe.tickInputs) {
                var tList = recipe.tickInputs.get($FERecipeCap.CAP)
                if (tList) {
                    for (var j = 0; j < tList.size(); j++) {
                        total += Number($FERecipeCap.CAP.of(tList.get(j).content) || 0)
                        perTick = true
                    }
                }
            }
        } catch (err) {
            // ignore
        }
        return { amount: total, perTick: perTick }
    }

    function readFluidInput(recipe, expectedFluidId) {
        var total = 0
        try {
            var list = recipe.inputs ? recipe.inputs.get($FluidRecipeCap.CAP) : null
            if (list) {
                for (var i = 0; i < list.size(); i++) {
                    var ing = $FluidRecipeCap.CAP.of(list.get(i).content)
                    if (!ing) continue
                    var fluids = ing.getFluids()
                    if (!fluids || fluids.length === 0) continue
                    var fs = fluids[0]
                    if (!fs || fs.isEmpty()) continue
                    var fid = String($BuiltInRegistries.FLUID.getKey(fs.getFluid()))
                    if (fid === expectedFluidId) {
                        total += Number(fs.getAmount())
                    }
                }
            }
        } catch (err) {
            // ignore
        }
        return total
    }

    function readItemInputCount(recipe) {
        try {
            var list = recipe.inputs ? recipe.inputs.get($ItemRecipeCap.CAP) : null
            return list ? Number(list.size()) : 0
        } catch (err) {
            return 0
        }
    }

    function readItemOutputCount(recipe) {
        try {
            var list = recipe.outputs ? recipe.outputs.get($ItemRecipeCap.CAP) : null
            return list ? Number(list.size()) : 0
        } catch (err) {
            return 0
        }
    }

    function readOuterItemTotalCount(recipe) {
        var total = 0
        try {
            var list = recipe.inputs ? recipe.inputs.get($ItemRecipeCap.CAP) : null
            if (list && list.size() > 1) {
                for (var i = 1; i < list.size(); i++) {
                    var sized = $ItemRecipeCap.CAP.of(list.get(i).content)
                    if (sized) {
                        total += Number(sized.count() || 1)
                    } else {
                        total += 1
                    }
                }
            }
        } catch (err) {
            // ignore
        }
        return total
    }

    function readRecipeSeedTier(recipe) {
        try {
            var conds = recipe.conditions
            if (!conds || conds.isEmpty()) return -1
            var minTier = 99
            for (var i = 0; i < conds.size(); i++) {
                var cond = conds.get(i)
                if (!(cond instanceof $BlockCondition)) continue
                if (typeof cond.getMaxCount === 'function' && Number(cond.getMaxCount()) <= 0) continue
                var blocks = cond.getBlocks()
                if (!blocks || blocks.length === 0) continue
                for (var j = 0; j < blocks.length; j++) {
                    var bid = String($BuiltInRegistries.BLOCK.getKey(blocks[j]))
                    var t = SOIL_BLOCK_TIER[bid]
                    if (t !== undefined && t < minTier) {
                        minTier = t
                    }
                }
            }
            if (minTier >= 0 && minTier <= 6) {
                return minTier
            }
        } catch (err) {
            // ignore
        }
        return -1
    }

    function formatDurationSec(recipe) {
        var ticks = Math.max(1, Number(recipe.duration || 20))
        return (ticks / 20.0).toFixed(1) + 's'
    }

    // 1. 小型星穹温室 JEI 配方页
    MBDRecipeTypeEvents.onRecipeUI('cmnh:starlight_greenhouse', function (wrapper) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            var ui = ev.ui
            var recipe = ev.recipe

            var src = readSourceInput(recipe)
            var mana = readFluidInput(recipe, 'curvy_magic:mana')
            var fe = readEnergyInput(recipe)
            var water = readFluidInput(recipe, 'minecraft:water')
            var seedTier = readRecipeSeedTier(recipe)

            setLabelText(ui, '@condition', (seedTier >= 0 && seedTier <= 6) ? SOIL_BADGE_BY_TIER[seedTier] : '§b耕土要求')
            setLabelText(ui, 'lbl_jei_time', '§7耗时 ' + formatDurationSec(recipe))

            setLabelText(ui, 'lbl_jei_source', '§d魔源 §f' + fmtNum(src) + ' §7Source')
            setThinBarFilled(ui, 'bar_jei_source', src > 0)

            setLabelText(ui, 'lbl_jei_mana', '§b魔力 §f' + fmtNum(mana) + ' §7Mana')
            setThinBarFilled(ui, 'bar_jei_mana', mana > 0)

            setLabelText(ui, 'lbl_jei_energy', '§a电力 §f' + fmtNum(fe.amount) + (fe.perTick ? ' §7FE/t' : ' §7FE'))
            setThinBarFilled(ui, 'bar_jei_energy', fe.amount > 0)

            setLabelText(ui, 'lbl_jei_water', '§9水源 §f' + fmtNum(water) + ' §7mB')
            setThinBarFilled(ui, 'bar_jei_water', water > 0)

            $CmnhModernUITheme.applyToRecipeUI('cmnh:starlight_greenhouse', ui)
        } catch (err) {
            console.error('[CMNH MBD2 Greenhouse JEI UI] ' + err)
        }
    })

    // 2. 星穹注魔祭坛 & 星穹觉醒祭坛 JEI 配方页
    function bindAltarJeiUI(wrapper, isAwakening) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            var ui = ev.ui
            var recipe = ev.recipe

            var src = readSourceInput(recipe)
            var mana = readFluidInput(recipe, 'curvy_magic:mana')
            var itemCount = readItemInputCount(recipe)
            var totalOuterCount = readOuterItemTotalCount(recipe)

            // 自动隐藏未使用的外围空槽（4 列 × 2 行 = 8 格）与整行空行
            for (var idx = 1; idx <= 8; idx++) {
                if (idx >= itemCount) {
                    ui.selectId('@item_import_' + idx).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }
            for (var r = 0; r < 2; r++) {
                var rowStart = 1 + r * 4
                if (rowStart >= itemCount) {
                    ui.selectId('altar_row_' + r).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }

            if (isAwakening) {
                setLabelText(ui, 'lbl_jei_outer_title', '§6觉醒基座')
            } else if (totalOuterCount > 8) {
                setLabelText(ui, 'lbl_jei_outer_title', '§d双环基座')
            } else {
                setLabelText(ui, 'lbl_jei_outer_title', '§7注魔基座')
            }

            setLabelText(ui, 'lbl_jei_time', '§7' + formatDurationSec(recipe))

            setLabelText(ui, 'lbl_jei_source', '§d魔源 §f' + fmtNum(src) + ' §7Source')
            setThinBarFilled(ui, 'bar_jei_source', src > 0)

            setLabelText(ui, 'lbl_jei_mana', '§b魔力 §f' + fmtNum(mana) + ' §7Mana')
            setThinBarFilled(ui, 'bar_jei_mana', mana > 0)

            $CmnhModernUITheme.applyToRecipeUI(
                isAwakening ? 'cmnh:starlight_awakening_altar' : 'cmnh:starlight_infusion_altar',
                ui
            )
        } catch (err) {
            console.error('[CMNH MBD2 Altar JEI UI] ' + err)
        }
    }

    MBDRecipeTypeEvents.onRecipeUI('cmnh:starlight_infusion_altar', function (wrapper) {
        bindAltarJeiUI(wrapper, false)
    })

    MBDRecipeTypeEvents.onRecipeUI('cmnh:starlight_awakening_altar', function (wrapper) {
        bindAltarJeiUI(wrapper, true)
    })

    // 3. 星火原始窑 & 微光育苗箱 JEI 配方页
    MBDRecipeTypeEvents.onRecipeUI('cmnh:starfire_primitive_kiln', function (wrapper) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            setLabelText(ev.ui, 'lbl_jei_time', '§6星火焖烧 §7· 耗时 ' + formatDurationSec(ev.recipe))
            $CmnhModernUITheme.applyToRecipeUI('cmnh:starfire_primitive_kiln', ev.ui)
        } catch (err) {
            console.error('[CMNH MBD2 Primitive Kiln JEI UI] ' + err)
        }
    })

    MBDRecipeTypeEvents.onRecipeUI('cmnh:glimmer_nursery', function (wrapper) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            var inCount = readItemInputCount(ev.recipe)
            var modeBadge = inCount > 1 ? '§e有机催熟暴产' : '§a母种零消耗常驻'
            setLabelText(ev.ui, 'lbl_jei_time', modeBadge + ' §7· 耗时 ' + formatDurationSec(ev.recipe))
            $CmnhModernUITheme.applyToRecipeUI('cmnh:glimmer_nursery', ev.ui)
        } catch (err) {
            console.error('[CMNH MBD2 Glimmer Nursery JEI UI] ' + err)
        }
    })

    var ASCENSION_EYE_NOTES = {
        'cmnh:ascension_jei/eye_the_nether': '§7内台前坛 · 8 基座',
        'cmnh:ascension_jei/eye_the_end': '§7内台前坛 · 8 基座',
        'cmnh:ascension_jei/eye_moon': '§b完整体前坛 · 中心不消耗',
        'cmnh:ascension_jei/eye_mars': '§7完整体前坛 · 8 基座',
        'cmnh:ascension_jei/eye_venus': '§7完整体前坛 · 8 基座',
        'cmnh:ascension_jei/eye_mercury': '§7完整体前坛 · 8 基座',
        'cmnh:ascension_jei/eye_glacio': '§7完整体前坛 · 8 基座'
    }

    var ASCENSION_BM_NOTES = {
        'cmnh:ascension_jei/bm_weak_tau': '§c内台前坛 · 中心不消耗',
        'cmnh:ascension_jei/bm_raw_demonite': '§4内台前坛 · 需 4 阶血祭坛'
    }

    var ASCENSION_ROUTE_INFO = {
        'cmnh:ascension_jei/route_the_nether': { target: '§6目标：下界', req: '§7内台 · 1阶火箭' },
        'cmnh:ascension_jei/route_the_end': { target: '§d目标：末地', req: '§7内台 · 1阶火箭' },
        'cmnh:ascension_jei/route_moon': { target: '§b目标：月球', req: '§7完整体 · 1阶火箭' },
        'cmnh:ascension_jei/route_mars': { target: '§c目标：火星', req: '§7完整体 · 2阶火箭' },
        'cmnh:ascension_jei/route_venus': { target: '§6目标：金星', req: '§7完整体 · 3阶火箭' },
        'cmnh:ascension_jei/route_mercury': { target: '§a目标：水星', req: '§7完整体 · 3阶火箭' },
        'cmnh:ascension_jei/route_glacio': { target: '§9目标：霜原星', req: '§7完整体 · 4阶火箭' }
    }

    function setDisplayVisible(ui, id, visible) {
        ui.selectId(id).forEach(function (el) {
            el.lss('display', visible ? 'flex' : 'none', $StyleOrigin.INLINE)
        })
    }

    // 维度基站分类 1：前坛制眼（7 枚维度之眼）
    MBDRecipeTypeEvents.onRecipeUI('cmnh:dimensional_ascension_eye', function (wrapper) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            var ui = ev.ui
            var recipe = ev.recipe
            var rid = recipe.id ? String(recipe.id) : ''

            var inCount = readItemInputCount(recipe)
            for (var idx = 1; idx <= 8; idx++) {
                if (idx >= inCount) {
                    ui.selectId('@item_import_' + idx).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }
            for (var r = 0; r < 2; r++) {
                if (1 + r * 4 >= inCount) {
                    ui.selectId('space_in_row_' + r).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }

            setLabelText(ui, 'lbl_jei_time', '§7' + formatDurationSec(recipe))
            setLabelText(ui, 'lbl_jei_note', ASCENSION_EYE_NOTES[rid] || '§7内台前坛 · 8 基座')
            $CmnhModernUITheme.applyToRecipeUI('cmnh:dimensional_ascension_eye', ui)
        } catch (err) {
            console.error('[CMNH MBD2 Ascension Eye JEI UI] ' + err)
        }
    })

    var SPACE_RECIPE_NOTES = {
        'cmnh:jei_l2/moon_rabbit_desh_pounding': '§b仅限月球维度',
        'cmnh:jei_l2/moon_cheese_ice_pounding': '§b仅限月球维度',
        'cmnh:jei_l2/mars_ostrum_pounding': '§c仅限火星维度',
        'cmnh:jei_l2/venus_calorite_pounding': '§6仅限金星维度',
        'cmnh:jei_l2/mercury_heavy_metal_pounding': '§a仅限水星维度',
        'cmnh:jei_l2/glacio_cryo_pounding': '§9仅限霜原星维度',
        'cmnh:jei_m3/magic_field_shield_1': '§e集光镜提速至 4s · 首格留样',
        'cmnh:jei_m3/magic_field_shield_2': '§e集光镜提速至 4s · 首格留样',
        'cmnh:jei_m3/magic_field_shield_3': '§e集光镜提速至 4s · 首格留样',
        'cmnh:jei_m3/magic_field_shield_4': '§e集光镜提速至 4s · 首格留样',
        'cmnh:jei_factory/w4/stardust': '§d队员授权实产 · 计入四相归星',
        'cmnh:jei_factory/w4/gaia_ingot': '§6首格留样不消耗 · 三能汇流',
        'cmnh:jei_factory/w4/manipulation_essence': '§6首格留样不消耗 · 三能汇流',
        'cmnh:jei_factory/w4/awakened_supremium_ingot': '§6首格留样不消耗 · 三能汇流',
        'cmnh:jei_factory/w4/insanium_ingot': '§6首格留样不消耗 · 三能汇流',
        'cmnh:jei_factory/w4/quantum_casing_converge': '§6首格留样不消耗 · 三能汇流'
    }

    // 4. v0.2.0 生产多方块与维度飞升基站原生 MBD2 JEI 配方页
    function bindSpaceJeiUI(wrapper, cfg) {
        try {
            var ev = wrapper.event
            if (!ev || !ev.ui || !ev.recipe) return
            var ui = ev.ui
            var recipe = ev.recipe

            var inCount = readItemInputCount(recipe)
            var outCount = readItemOutputCount(recipe)
            var fe = readEnergyInput(recipe)
            var src = readSourceInput(recipe)
            var mana = readFluidInput(recipe, 'curvy_magic:mana')
            var ticks = Math.max(1, Number(recipe.duration || 20))

            var startIdx = cfg.hasCatalyst ? 1 : 0
            var totalInSlots = cfg.inCols * cfg.inRows
            for (var s = 0; s < totalInSlots; s++) {
                var idx = startIdx + s
                if (idx >= inCount) {
                    ui.selectId('@item_import_' + idx).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }
            for (var r = 0; r < cfg.inRows; r++) {
                var rowStart = startIdx + r * cfg.inCols
                if (rowStart >= inCount) {
                    ui.selectId('space_in_row_' + r).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }
            for (var o = 0; o < cfg.outCols; o++) {
                if (o >= outCount) {
                    ui.selectId('@item_export_' + o).forEach(function (el) {
                        el.lss('display', 'none', $StyleOrigin.INLINE)
                    })
                }
            }

            var hideDuration = false
            if (cfg.isAscension) {
                var rid = recipe.id ? String(recipe.id) : ''
                var routeInfo = ASCENSION_ROUTE_INFO[rid]
                var isRouteRecipe = !!routeInfo || rid.indexOf('cmnh:ascension_jei/route_') === 0
                if (isRouteRecipe) {
                    hideDuration = true
                    setDisplayVisible(ui, 'space_in_col', false)
                    setDisplayVisible(ui, 'space_arrow_col', false)
                    setDisplayVisible(ui, '@progress_bar', false)
                    setDisplayVisible(ui, 'space_out_col', false)
                    setDisplayVisible(ui, 'lbl_jei_note', true)
                    setDisplayVisible(ui, 'lbl_jei_note_2', true)
                    setDisplayVisible(ui, 'space_route_info_col', true)
                    ui.selectId('space_catalyst_col').forEach(function (el) {
                        el.lss('width', '42', $StyleOrigin.INLINE)
                    })
                    ui.selectId('lbl_jei_catalyst').forEach(function (el) {
                        el.lss('width', '42', $StyleOrigin.INLINE)
                    })
                    ui.selectId('cmnh_gtl_display').forEach(function (el) {
                        el.lss('justify-content', 'center', $StyleOrigin.INLINE)
                    })
                    setLabelText(ui, 'lbl_jei_catalyst', '§b维度之眼')
                    setLabelText(ui, 'lbl_route_target', routeInfo ? routeInfo.target : '§6目标：未知')
                    setLabelText(ui, 'lbl_route_req', routeInfo ? routeInfo.req : '§7完整体')
                    setLabelText(ui, 'lbl_jei_note', '§7单程见下 · 每分维持1份')
                    setLabelText(ui, 'lbl_jei_note_2', '§d护盾魔源 I-IV 100/1.8K/4.8K/16K')
                } else {
                    setDisplayVisible(ui, 'space_route_info_col', false)
                    setDisplayVisible(ui, 'space_in_col', true)
                    setDisplayVisible(ui, 'space_arrow_col', true)
                    setDisplayVisible(ui, '@progress_bar', true)
                    setDisplayVisible(ui, 'space_out_col', true)
                    setDisplayVisible(ui, 'lbl_jei_note', true)
                    setDisplayVisible(ui, 'lbl_jei_note_2', false)
                    ui.selectId('space_catalyst_col').forEach(function (el) {
                        el.lss('width', '24', $StyleOrigin.INLINE)
                    })
                    ui.selectId('lbl_jei_catalyst').forEach(function (el) {
                        el.lss('width', '24', $StyleOrigin.INLINE)
                    })
                    setLabelText(ui, 'lbl_jei_catalyst', '§6中心')
                    setLabelText(ui, 'lbl_jei_note', ASCENSION_BM_NOTES[rid] || '§c内台前坛 · 中心不消耗')
                }
            }

            if (!hideDuration) {
                setLabelText(ui, 'lbl_jei_time', '§7' + formatDurationSec(recipe))
            }

            if (fe.perTick) {
                var totalFe = fe.amount * ticks
                if (cfg.isAscension) {
                    setLabelText(ui, 'lbl_jei_energy', '§a电力 §f' + fmtNum(totalFe) + ' §7FE')
                } else {
                    setLabelText(ui, 'lbl_jei_energy', '§a电力 §f' + fmtNum(fe.amount) + ' §7FE/t · 共 ' + fmtNum(totalFe) + ' FE')
                }
            } else {
                setLabelText(ui, 'lbl_jei_energy', '§a电力 §f' + fmtNum(fe.amount) + ' §7FE')
            }
            setThinBarFilled(ui, 'bar_jei_energy', fe.amount > 0)

            if (cfg.hasSource) {
                setLabelText(ui, 'lbl_jei_source', '§d魔源 §f' + fmtNum(src) + ' §7Source')
                setThinBarFilled(ui, 'bar_jei_source', src > 0)
            }
            if (cfg.hasMana) {
                setLabelText(ui, 'lbl_jei_mana', '§b魔力 §f' + fmtNum(mana) + ' §7Mana')
                setThinBarFilled(ui, 'bar_jei_mana', mana > 0)
            }
            var recipeRid = recipe.id ? String(recipe.id) : ''
            var noteText = SPACE_RECIPE_NOTES[recipeRid] || cfg.note
            if (noteText && !cfg.isAscension) {
                setLabelText(ui, 'lbl_jei_note', noteText)
            }

            $CmnhModernUITheme.applyToRecipeUI(cfg.id, ui)
        } catch (err) {
            console.error('[CMNH MBD2 Space JEI UI ' + cfg.id + '] ' + err)
        }
    }

    var SPACE_JEI_CONFIGS = [
        { id: 'cmnh:deep_space_listening_station', hasCatalyst: true, inCols: 2, inRows: 1, outCols: 1, hasSource: false, hasMana: false, note: null },
        { id: 'cmnh:moon_rabbit_pounding_table', hasCatalyst: false, inCols: 2, inRows: 1, outCols: 2, hasSource: false, hasMana: false, note: '§b按星球维度限定' },
        { id: 'cmnh:solar_sail_weaving_mill', hasCatalyst: false, inCols: 4, inRows: 2, outCols: 2, hasSource: false, hasMana: false, note: '§e置入水星集光镜提速至 4.0s' },
        { id: 'cmnh:starfire_stellar_furnace', hasCatalyst: true, inCols: 8, inRows: 4, outCols: 1, hasSource: false, hasMana: false, note: null },
        { id: 'cmnh:relic_appraisal_table', hasCatalyst: false, inCols: 3, inRows: 1, outCols: 1, hasSource: false, hasMana: false, note: '§7主副词条水晶互换' },
        { id: 'cmnh:peach_prefab_workshop', hasCatalyst: false, inCols: 2, inRows: 1, outCols: 3, hasSource: false, hasMana: false, note: null },
        { id: 'cmnh:heavy_oil_press', hasCatalyst: true, inCols: 1, inRows: 1, outCols: 2, hasSource: false, hasMana: false, note: null },
        { id: 'cmnh:bookwyrm_print_house', hasCatalyst: true, inCols: 3, inRows: 1, outCols: 1, hasSource: true, hasMana: false, note: null },
        { id: 'cmnh:spirit_casting_altar', hasCatalyst: true, inCols: 3, inRows: 1, outCols: 1, hasSource: true, hasMana: false, note: null },
        { id: 'cmnh:magnetic_precision_works', hasCatalyst: true, inCols: 2, inRows: 2, outCols: 1, hasSource: false, hasMana: false, note: null },
        { id: 'cmnh:astral_mana_tower', hasCatalyst: false, inCols: 3, inRows: 2, outCols: 1, hasSource: true, hasMana: true, note: '§6首格留样不消耗 · 三能汇流' },
        { id: 'cmnh:dimensional_ascension_station', hasCatalyst: true, inCols: 4, inRows: 2, outCols: 1, hasSource: true, hasMana: true, note: null, isAscension: true }
    ]

    for (var si = 0; si < SPACE_JEI_CONFIGS.length; si++) {
        (function (cfg) {
            MBDRecipeTypeEvents.onRecipeUI(cfg.id, function (wrapper) {
                bindSpaceJeiUI(wrapper, cfg)
            })
        })(SPACE_JEI_CONFIGS[si])
    }
})()
