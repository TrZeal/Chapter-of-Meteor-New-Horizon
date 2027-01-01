// ============================================================================
// CMNH v0.2.0 M2.4 W4 星界魔力聚合塔运行时与魔法工业配方脚本
//   - UI 实时同步 + 原生 Jade 联动（支持 FE / 魔源 / 魔力 / 授权归属显示）
//   - W4 主控合成（ABA / DCD / ABA）与授权运行时工序 cmnh:factory/w4/stardust
//   - 魔法工业原生配方：Malum 精魂祭坛制四相星砂 & Oritech 装配器高级计算引擎增产
// ============================================================================

(function () {
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $Float = Java.loadClass('java.lang.Float')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $SizedFluidIngredient = Java.loadClass('net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient')
    var $IMachine = Java.loadClass('com.lowdragmc.mbd2.api.machine.IMachine')
    var $MBDMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.MBDMachine')
    var $ProgressBar = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar')
    var $Label = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.Label')
    var $DataBindingBuilder = Java.loadClass('com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder')
    var $SupplierDataSource = Java.loadClass('com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource')

    var $SpaceEngine = null
    var $KjsJadeBridge = null
    try {
        $SpaceEngine = Java.loadClass('com.cmnh.curvymagic.space.SpaceMultiblockEngine')
    } catch (e) {
        $SpaceEngine = null
    }
    try {
        $KjsJadeBridge = Java.loadClass('com.cmnh.curvymagic.jade.KjsJadeBridge')
    } catch (e) {
        $KjsJadeBridge = null
    }

    var W4_ID = 'cmnh:astral_mana_tower'

    var JADE_COLOR_ENERGY = 0xFF28A745
    var JADE_COLOR_PROGRESS = 0xFF10B981
    var JADE_COLOR_SOURCE = 0xFFA855F7
    var JADE_COLOR_MANA = 0xFF38BDF8
    var JADE_COLOR_WARN = 0xFFD97706
    var JADE_COLOR_MISSING = 0xFF4B5563

    function fmtNum(n) {
        var v = Math.max(0, Math.floor(Number(n) || 0))
        if (v >= 1000000000) return (v / 1000000000).toFixed(1) + 'G'
        if (v >= 1000000) return (v / 1000000).toFixed(1) + 'M'
        if (v >= 1000) return Math.round(v / 1000) + 'K'
        return String(v)
    }

    function bindLabelText(lbl, supplierFn) {
        lbl.bindDataSource($SupplierDataSource.of(supplierFn))
    }

    function readStatus(machine) {
        if (!$SpaceEngine || !machine) return null
        try {
            return $SpaceEngine.getStatus(machine)
        } catch (err) {
            return null
        }
    }

    function trimOwnerName(name, maxPx) {
        var out = ''
        var px = 0
        for (var i = 0; i < name.length; i++) {
            var ch = name.charAt(i)
            var w = name.charCodeAt(i) < 128 ? 6 : 10
            if (px + w > maxPx) break
            out += ch
            px += w
        }
        return out
    }

    function ownerLineForStatus(st) {
        if (!st) return '§7归属 §e未授权'
        var key = st.authOwnerKey() ? String(st.authOwnerKey()) : ''
        var name = st.authOwnerName() ? String(st.authOwnerName()) : ''
        if (!key) return '§7归属 §e未授权'
        var isTeam = key.indexOf('team:') === 0
        var shortName = trimOwnerName(name, 66)
        return (isTeam ? '§d队伍 §f' : '§b单人 §f') + (shortName || '已授权')
    }

    function statusLineForCode(st) {
        if (!st || !st.formed()) return '§c● 结构未成型'
        var code = Number(st.statusCode())
        if (code === Number($SpaceEngine.STATUS_LOCK_BROKEN)) {
            return st.hasPendingRefunds() ? '§c● 退料待核 · 请联系管理员' : '§c● 暂停异常 · 请联系管理员'
        }
        if (code === Number($SpaceEngine.STATUS_RUNNING)) return '§a● 运行中'
        if (code === Number($SpaceEngine.STATUS_AWAITING_AUTH)) return '§e● 等待队员授权启动'
        if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) return '§e● 供电不足 · 已暂停保进度'
        if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) return '§e● 输出仓空间不足 · 待取料'
        if (code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED)) return '§e● 退料待归还 · 请腾出仓位'
        if (code === Number($SpaceEngine.STATUS_WRONG_DIM)) return '§c● 维度不符'
        return '§7● 已成型 · 待机'
    }

    MBDMachineEvents.onUI(W4_ID, function (wrapper) {
        try {
            var machine = wrapper.event.machine
            var ui = wrapper.event.ui
            if (!machine || !ui) return

            ui.selectId('space_status', $Label).forEach(function (lbl) {
                var refs = { text: '§c● 结构未成型' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    return statusLineForCode(readStatus(machine))
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })

            ui.selectId('lbl_w4_owner', $Label).forEach(function (lbl) {
                var refs = { text: '§7归属 §e未授权' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    return ownerLineForStatus(readStatus(machine))
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })

            ui.selectId('bar_space_progress', $ProgressBar).forEach(function (bar) {
                bar.bind($DataBindingBuilder.floatValS2C(function () {
                    var st = readStatus(machine)
                    if (!st || !st.formed()) return $Float.valueOf(0.0)
                    return $Float.valueOf(Number(st.displayProgressRatio()))
                }).build())
            })

            ui.selectId('lbl_space_progress', $Label).forEach(function (lbl) {
                var refs = { text: '§b进度 §7待机' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    var st = readStatus(machine)
                    var hasJob = st && st.formed()
                        && ((st.activeRecipeId() && String(st.activeRecipeId()).length > 0) || Number(st.progressTicks()) > 0)
                    if (!hasJob) {
                        return '§b进度 §7待机'
                    }
                    var dur = Math.max(1, Number(st.durationTicks()))
                    var prog = Math.max(0, Number(st.progressTicks()))
                    var pct = Number(st.displayProgressPercent())
                    var curS = Math.min(Math.floor(prog / 20), Math.max(1, Math.round(dur / 20)))
                    var totS = Math.max(1, Math.round(dur / 20))
                    return '§b进度 §f' + pct + '% §7' + curS + '/' + totS + 's'
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })

            ui.selectId('bar_space_energy', $ProgressBar).forEach(function (bar) {
                bar.bind($DataBindingBuilder.floatValS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.energyMax()) <= 0) return $Float.valueOf(0.0)
                    return $Float.valueOf(Math.min(1.0, Number(st.energyCur()) / Number(st.energyMax())))
                }).build())
            })

            ui.selectId('lbl_space_energy', $Label).forEach(function (lbl) {
                var refs = { text: '§a电 §f0§7/0 §70 FE/t' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.energyMax()) <= 0) return '§7电：未接能量输入仓'
                    var code = Number(st.statusCode())
                    var rate = Number(st.fePerTick())
                    var base = '§a电 §f' + fmtNum(st.energyCur()) + '§7/' + fmtNum(st.energyMax())
                    if (code === Number($SpaceEngine.STATUS_RUNNING) && rate > 0) {
                        return base + ' §e-' + fmtNum(rate) + '/t'
                    }
                    return base + ' §70 FE/t'
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })

            ui.selectId('bar_space_source', $ProgressBar).forEach(function (bar) {
                bar.bind($DataBindingBuilder.floatValS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.sourceMax()) <= 0) return $Float.valueOf(0.0)
                    return $Float.valueOf(Math.min(1.0, Number(st.sourceCur()) / Number(st.sourceMax())))
                }).build())
            })

            ui.selectId('lbl_space_source', $Label).forEach(function (lbl) {
                var refs = { text: '§d魔源 §f0 §7/ 0' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.sourceMax()) <= 0) return '§7魔源：未安装魔源输入仓'
                    return '§d魔源 §f' + fmtNum(st.sourceCur()) + ' §7/ ' + fmtNum(st.sourceMax())
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })

            ui.selectId('bar_space_mana', $ProgressBar).forEach(function (bar) {
                bar.bind($DataBindingBuilder.floatValS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.manaMax()) <= 0) return $Float.valueOf(0.0)
                    return $Float.valueOf(Math.min(1.0, Number(st.manaCur()) / Number(st.manaMax())))
                }).build())
            })

            ui.selectId('lbl_space_mana', $Label).forEach(function (lbl) {
                var refs = { text: '§b魔力 §f0 §7/ 0' }
                var sync = $DataBindingBuilder.stringS2C(function () {
                    var st = readStatus(machine)
                    if (!st || Number(st.manaMax()) <= 0) return '§7魔力：未安装魔力输入仓'
                    return '§b魔力 §f' + fmtNum(st.manaCur()) + ' §7/ ' + fmtNum(st.manaMax())
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(sync.getSyncValue())
                bindLabelText(lbl, function () { return $Component.literal(refs.text) })
            })
        } catch (err) {
            console.error('[CMNH M24 W4 UI] ' + err)
        }
    })

    function getMachineFromBE(be) {
        if (!be) return null
        try {
            var opt = $IMachine.ofMachine(be)
            if (opt && opt.isPresent() && opt.get() instanceof $MBDMachine) return opt.get()
        } catch (err) {
            // ignore
        }
        return null
    }

    function registerW4JadeProvider() {
        if (!$KjsJadeBridge || !$SpaceEngine) return
        $KjsJadeBridge.registerBlock(W4_ID, function (accessor, builder) {
            var machine = getMachineFromBE(accessor.getBlockEntity())
            var st = readStatus(machine)
            if (!st || !st.formed()) {
                builder.text('§7结构：§c未成型')
                return
            }
            var code = Number(st.statusCode())
            var badge = '§7待机'
            if (code === Number($SpaceEngine.STATUS_LOCK_BROKEN)) {
                badge = st.hasPendingRefunds() ? '§c退料待核 · 请联系管理员' : '§c暂停异常 · 请联系管理员'
            } else if (code === Number($SpaceEngine.STATUS_RUNNING)) {
                badge = '§a运行中'
            } else if (code === Number($SpaceEngine.STATUS_AWAITING_AUTH)) {
                badge = '§e等待队员授权启动'
            } else if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) {
                badge = '§e供电不足 · 暂停保进度'
            } else if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) {
                badge = '§e输出仓空间不足'
            } else if (code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED)) {
                badge = '§e退料待归还'
            } else if (code === Number($SpaceEngine.STATUS_WRONG_DIM)) {
                badge = '§c维度不符'
            }
            builder.text('§7结构：§a已成型 §8｜ ' + badge)
            builder.text(ownerLineForStatus(st))

            var eMax = Number(st.energyMax())
            if (eMax > 0) {
                var feTxt = '电力 ' + fmtNum(st.energyCur()) + ' / ' + fmtNum(eMax) + ' FE'
                if (code === Number($SpaceEngine.STATUS_RUNNING) && Number(st.fePerTick()) > 0) {
                    feTxt += ' · -' + fmtNum(st.fePerTick()) + '/t'
                } else {
                    feTxt += ' · 0 FE/t'
                }
                builder.bar(Number(st.energyCur()) / eMax, JADE_COLOR_ENERGY, feTxt)
            } else {
                builder.bar(0, JADE_COLOR_MISSING, '§7电力：未安装能量输入仓')
            }

            var sMax = Number(st.sourceMax())
            if (sMax > 0) {
                builder.bar(Number(st.sourceCur()) / sMax, JADE_COLOR_SOURCE,
                    '魔源 ' + fmtNum(st.sourceCur()) + ' / ' + fmtNum(sMax))
            } else {
                builder.bar(0, JADE_COLOR_MISSING, '§7魔源：未安装魔源输入仓')
            }

            var mMax = Number(st.manaMax())
            if (mMax > 0) {
                builder.bar(Number(st.manaCur()) / mMax, JADE_COLOR_MANA,
                    '魔力 ' + fmtNum(st.manaCur()) + ' / ' + fmtNum(mMax))
            } else {
                builder.bar(0, JADE_COLOR_MISSING, '§7魔力：未安装魔力输入仓')
            }

            var hasActiveJob = (st.activeRecipeId() && String(st.activeRecipeId()).length > 0) || Number(st.progressTicks()) > 0
            if (hasActiveJob && (code === Number($SpaceEngine.STATUS_RUNNING)
                || code === Number($SpaceEngine.STATUS_POWER_PAUSED)
                || code === Number($SpaceEngine.STATUS_OUTPUT_FULL)
                || code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED))) {
                var pct = Number(st.displayProgressPercent())
                var ratio = Number(st.displayProgressRatio())
                var barColor = code === Number($SpaceEngine.STATUS_RUNNING) ? JADE_COLOR_PROGRESS : JADE_COLOR_WARN
                builder.bar(ratio, barColor, '进度 ' + pct + '%')
            }
        })
    }

    if (global.CMNH_M24_HOOKS) {
        global.CMNH_M24_HOOKS.put('registerJade', registerW4JadeProvider)
    }
    registerW4JadeProvider()

    // =========================================================================
    // W4 主控合成、Malum 精魂祭坛制四相星砂、Oritech 装配器高级计算引擎增产
    // =========================================================================
    ServerEvents.recipes(function (event) {
        // 1. W4 星界魔力聚合塔主控（严格 ABA / DCD / ABA）
        if (Item.exists(W4_ID)) {
            event.shaped(W4_ID, [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'mekanism:induction_casing',
                B: 'kubejs:quantum_circuit',
                C: 'kubejs:quantum_casing',
                D: 'oritech:superconductor'
            }).id('cmnh:factory/controller_astral_mana_tower')
        }

        // 2. 普通 Malum 精魂祭坛配方：4 份基础魔导材料 → 1 枚四相星砂（不触发 W4 实产记录）
        if (Item.exists('kubejs:four_phase_stardust')
            && Item.exists('ars_nouveau:source_gem')
            && Item.exists('malum:refined_soulstone')
            && Item.exists('ars_nouveau:magebloom')
            && Item.exists('botania:mana_powder')) {
            event.custom({
                type: 'malum:spirit_infusion',
                input: { count: 1, item: 'ars_nouveau:source_gem' },
                extraInputs: [
                    { count: 1, item: 'malum:refined_soulstone' },
                    { count: 2, item: 'ars_nouveau:magebloom' },
                    { count: 2, item: 'botania:mana_powder' }
                ],
                spirits: [
                    { type: 'malum:arcane', count: 1 }
                ],
                result: { count: 1, id: 'kubejs:four_phase_stardust' }
            }).id('cmnh:magic_industry/four_phase_stardust_infusion')
        }

        // 3. 奥瑞装配器高级计算引擎增产：1 原引擎 + 1 四相星砂 + 1 处理单元 + 1 坚钢锭 → 2 高级计算引擎（净增 1 枚，绝不产生首件）
        if (Item.exists('kubejs:four_phase_stardust')
            && Item.exists('oritech:advanced_computing_engine')
            && Item.exists('oritech:processing_unit')
            && Item.exists('oritech:duratium_ingot')) {
            event.custom({
                type: 'oritech:assembler',
                ingredients: [
                    { item: 'oritech:advanced_computing_engine' },
                    { item: 'kubejs:four_phase_stardust' },
                    { item: 'oritech:processing_unit' },
                    { item: 'oritech:duratium_ingot' }
                ],
                results: [
                    { count: 2, id: 'oritech:advanced_computing_engine' }
                ],
                time: 220
            }).id('cmnh:magic_industry/advanced_computing_engine_stardust_boost')
        }

        // 4. 注册 W4 授权运行时工序 cmnh:factory/w4/stardust（/reload 热重载安全）并同源镜像至 MBD2 JEI
        if (!$SpaceEngine) return
        $SpaceEngine.clearRecipes(W4_ID)
        if (Item.exists('kubejs:four_phase_stardust')) {
            var w4Inputs = [
                'ars_nouveau:magebloom|8',
                'botania:mana_powder|8',
                'malum:arcane_spirit|4',
                'ars_nouveau:source_gem|4',
                'malum:refined_soulstone|4'
            ]
            var w4Outputs = ['kubejs:four_phase_stardust|6']
            $SpaceEngine.registerAuthorizedFactoryRecipe(
                'cmnh:factory/w4/stardust',
                W4_ID,
                null,
                w4Inputs,
                [],
                [],
                24000,
                480000,
                w4Outputs,
                6000000,
                600,
                false,
                null,
                600
            )
            try {
                if (event.recipes && event.recipes.cmnh && typeof event.recipes.cmnh.astral_mana_tower === 'function') {
                    var bW4 = event.recipes.cmnh.astral_mana_tower()
                        .duration(600)
                        .perTick(function (pb) { pb.inputFE(6000000) })
                        .inputSource(24000)
                    var manaRl = $ResourceLocation.parse('curvy_magic:mana')
                    if ($BuiltInRegistries.FLUID.containsKey(manaRl)) {
                        var manaObj = $BuiltInRegistries.FLUID.get(manaRl)
                        if (manaObj) bW4.inputFluids($SizedFluidIngredient.of(manaObj, 480000))
                    }
                    for (var wi = 0; wi < w4Inputs.length; wi++) {
                        var wp = w4Inputs[wi].split('|')
                        var wc = Math.max(1, parseInt(wp[1], 10) || 1)
                        bW4.inputItems(wc > 1 ? (wc + 'x ' + wp[0]) : wp[0])
                    }
                    for (var wo = 0; wo < w4Outputs.length; wo++) {
                        var op = w4Outputs[wo].split('|')
                        var oc = Math.max(1, parseInt(op[1], 10) || 1)
                        bW4.outputItems(oc > 1 ? (oc + 'x ' + op[0]) : op[0])
                    }
                    bW4.id('cmnh:jei_factory/w4/stardust')
                }
            } catch (err) {
                console.warn('[CMNH W4 JEI] Failed to mirror recipe cmnh:factory/w4/stardust: ' + err)
            }
        }

        // 5. 注册 W4 新增三能魔科汇流批量浓缩产线（使用 registerFactoryRecipe + 留样防跳阶，严守 05.20 账本仅计四相星砂实产）
        function registerW4BulkWithJei(recipeId, consumed, keepItems, sourceCost, manaCost, outputs, fePerTick, durationTicks) {
            $SpaceEngine.registerFactoryRecipe(
                recipeId, W4_ID, null, consumed, keepItems, [], sourceCost, manaCost, outputs, fePerTick, durationTicks, false, null, durationTicks
            )
            try {
                if (event.recipes && event.recipes.cmnh && typeof event.recipes.cmnh.astral_mana_tower === 'function') {
                    var b = event.recipes.cmnh.astral_mana_tower()
                        .duration(durationTicks)
                        .perTick(function (pb) { pb.inputFE(fePerTick) })
                        .inputSource(sourceCost)
                    var manaRl = $ResourceLocation.parse('curvy_magic:mana')
                    if ($BuiltInRegistries.FLUID.containsKey(manaRl)) {
                        var manaObj = $BuiltInRegistries.FLUID.get(manaRl)
                        if (manaObj) b.inputFluids($SizedFluidIngredient.of(manaObj, manaCost))
                    }
                    for (var k = 0; k < keepItems.length; k++) {
                        var kp = keepItems[k].split('|')
                        var kc = Math.max(1, parseInt(kp[1], 10) || 1)
                        var kSpec = kc > 1 ? (kc + 'x ' + kp[0]) : kp[0]
                        b.chance(0.0, function (cb) { cb.inputItems(kSpec) })
                    }
                    for (var i = 0; i < consumed.length; i++) {
                        var ip = consumed[i].split('|')
                        var ic = Math.max(1, parseInt(ip[1], 10) || 1)
                        b.inputItems(ic > 1 ? (ic + 'x ' + ip[0]) : ip[0])
                    }
                    for (var o = 0; o < outputs.length; o++) {
                        var op = outputs[o].split('|')
                        var oc = Math.max(1, parseInt(op[1], 10) || 1)
                        b.outputItems(oc > 1 ? (oc + 'x ' + op[0]) : op[0])
                    }
                    b.id(String(recipeId).replace(/^cmnh:/, 'cmnh:jei_'))
                }
            } catch (err) {
                console.warn('[CMNH W4 JEI] Failed to mirror recipe ' + recipeId + ': ' + err)
            }
        }

        // W4 扩展 1：盖亚魂锭三能批量浓缩
        if (Item.exists('botania:terrasteel_ingot') && Item.exists('botania:gaia_spirit')
            && Item.exists('kubejs:four_phase_stardust') && Item.exists('botania:gaia_ingot')) {
            registerW4BulkWithJei(
                'cmnh:factory/w4/gaia_ingot',
                ['botania:terrasteel_ingot|4', 'botania:gaia_spirit|12', 'kubejs:four_phase_stardust|1'],
                ['botania:gaia_ingot|1'],
                16000,
                320000,
                ['botania:gaia_ingot|5'],
                4000000,
                400
            )
        }

        // W4 扩展 2：新生魔艺操控精华批量提纯
        if (Item.exists('ars_nouveau:source_gem') && Item.exists('ars_nouveau:manipulation_essence')) {
            registerW4BulkWithJei(
                'cmnh:factory/w4/manipulation_essence',
                ['ars_nouveau:source_gem|12', 'minecraft:redstone_block|4', 'minecraft:clock|4'],
                ['ars_nouveau:manipulation_essence|1'],
                12000,
                160000,
                ['ars_nouveau:manipulation_essence|16'],
                2000000,
                240
            )
        }

        // W4 扩展 3：觉醒至尊锭三能浓缩（严禁分解为精华，无刷物循环）
        if (Item.exists('mysticalagriculture:supremium_ingot') && Item.exists('mysticalagriculture:awakened_supremium_essence')
            && Item.exists('kubejs:four_phase_stardust') && Item.exists('mysticalagriculture:awakened_supremium_ingot')) {
            registerW4BulkWithJei(
                'cmnh:factory/w4/awakened_supremium_ingot',
                ['mysticalagriculture:supremium_ingot|4', 'mysticalagriculture:awakened_supremium_essence|6', 'kubejs:four_phase_stardust|1'],
                ['mysticalagriculture:awakened_supremium_ingot|1'],
                18000,
                360000,
                ['mysticalagriculture:awakened_supremium_ingot|4'],
                4000000,
                360
            )
        }

        // W4 扩展 4：究极精华锭三能浓缩（仅可拆粒不可拆精华，无刷物循环）
        if (Item.exists('mysticalagriculture:prosperity_ingot') && Item.exists('mysticalagradditions:insanium_essence')
            && Item.exists('kubejs:four_phase_stardust') && Item.exists('mysticalagradditions:insanium_ingot')) {
            registerW4BulkWithJei(
                'cmnh:factory/w4/insanium_ingot',
                ['mysticalagriculture:prosperity_ingot|4', 'mysticalagradditions:insanium_essence|6', 'kubejs:four_phase_stardust|2'],
                ['mysticalagradditions:insanium_ingot|1'],
                24000,
                480000,
                ['mysticalagradditions:insanium_ingot|4'],
                6000000,
                480
            )
        }

        // W4 扩展 5：量子机壳三能批量汇流（留样 1× 量子机壳防跳四脉冒险硬卡）
        if (Item.exists('mekanism:induction_casing') && Item.exists('oritech:machine_core_7')
            && Item.exists('kubejs:quantum_circuit') && Item.exists('kubejs:arcane_printed_matrix')
            && Item.exists('kubejs:four_phase_stardust') && Item.exists('kubejs:quantum_casing')) {
            registerW4BulkWithJei(
                'cmnh:factory/w4/quantum_casing_converge',
                [
                    'mekanism:induction_casing|4',
                    'oritech:machine_core_7|4',
                    'kubejs:quantum_circuit|8',
                    'kubejs:arcane_printed_matrix|4',
                    'kubejs:four_phase_stardust|4'
                ],
                ['kubejs:quantum_casing|1'],
                20000,
                400000,
                ['kubejs:quantum_casing|4'],
                6000000,
                500
            )
        }
    })
})()
