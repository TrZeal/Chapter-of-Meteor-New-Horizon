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
})()
