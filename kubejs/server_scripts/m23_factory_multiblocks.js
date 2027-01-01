// ============================================================================
// CMNH v0.2.0 M2.3 六座轻中型多方块运行时脚本（D1 / L3 / T1 / L5 / W2 / D2）
//   - UI 实时同步 + 原生 Jade 联动（支持 FE / 魔源 / 断电暂停 / 异常锁区分）
//   - 主控合成配方（严格按 ABA / DCD / ABA，保留全部原生普通工艺与首件路径）
//   - 17 组运行时加工配方注册至 SpaceMultiblockEngine（/reload 安全热重载）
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

    var M23_MACHINE_IDS = [
        'cmnh:relic_appraisal_table',
        'cmnh:peach_prefab_workshop',
        'cmnh:heavy_oil_press',
        'cmnh:bookwyrm_print_house',
        'cmnh:spirit_casting_altar',
        'cmnh:magnetic_precision_works'
    ]

    var SOURCE_MACHINES = {
        'cmnh:bookwyrm_print_house': true,
        'cmnh:spirit_casting_altar': true
    }

    var JADE_COLOR_ENERGY = 0xFF28A745
    var JADE_COLOR_PROGRESS = 0xFF10B981
    var JADE_COLOR_SOURCE = 0xFFA855F7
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

    function statusLineForCode(st) {
        if (!st || !st.formed()) return '§c● 结构未成型'
        var code = Number(st.statusCode())
        if (code === Number($SpaceEngine.STATUS_LOCK_BROKEN)) {
            return st.hasPendingRefunds() ? '§c● 退料待核 · 请联系管理员' : '§c● 暂停异常 · 请联系管理员'
        }
        if (code === Number($SpaceEngine.STATUS_RUNNING)) return '§a● 运行中'
        if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) return '§e● 供电不足 · 已暂停保进度'
        if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) return '§e● 输出仓空间不足 · 待取料'
        if (code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED)) return '§e● 退料/样板待归还 · 请腾出仓位'
        if (code === Number($SpaceEngine.STATUS_WRONG_DIM)) return '§c● 维度不符'
        return '§7● 已成型 · 待机'
    }

    function bindFactoryUI(machineId) {
        var showSource = !!SOURCE_MACHINES[machineId]
        MBDMachineEvents.onUI(machineId, function (wrapper) {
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

                ui.selectId('bar_space_progress', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var st = readStatus(machine)
                        if (!st || !st.formed()) return $Float.valueOf(0.0)
                        var dur = Math.max(1, Number(st.durationTicks()))
                        var prog = Math.max(0, Number(st.progressTicks()))
                        return $Float.valueOf(Math.min(1.0, prog / dur))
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
                        var pct = prog >= dur ? 100 : Math.min(99, Math.floor((prog * 100) / dur))
                        var curS = Math.floor(prog / 20)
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

                if (showSource) {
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
                }
            } catch (err) {
                console.error('[CMNH M23 Factory UI] ' + err)
            }
        })
    }

    for (var i = 0; i < M23_MACHINE_IDS.length; i++) {
        bindFactoryUI(M23_MACHINE_IDS[i])
    }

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

    function registerM23JadeProviders() {
        if (!$KjsJadeBridge || !$SpaceEngine) return
        for (var idx = 0; idx < M23_MACHINE_IDS.length; idx++) {
            (function (blockId) {
                var showSource = !!SOURCE_MACHINES[blockId]
                $KjsJadeBridge.registerBlock(blockId, function (accessor, builder) {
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
                    } else if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) {
                        badge = '§e供电不足 · 暂停保进度'
                    } else if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) {
                        badge = '§e输出仓空间不足'
                    } else if (code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED)) {
                        badge = '§e退料/样板待归还'
                    } else if (code === Number($SpaceEngine.STATUS_WRONG_DIM)) {
                        badge = '§c维度不符'
                    }
                    builder.text('§7结构：§a已成型 §8｜ ' + badge)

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

                    if (showSource) {
                        var sMax = Number(st.sourceMax())
                        if (sMax > 0) {
                            builder.bar(Number(st.sourceCur()) / sMax, JADE_COLOR_SOURCE,
                                '魔源 ' + fmtNum(st.sourceCur()) + ' / ' + fmtNum(sMax))
                        } else {
                            builder.bar(0, JADE_COLOR_MISSING, '§7魔源：未安装魔源输入仓')
                        }
                    }

                    var hasActiveJob = (st.activeRecipeId() && String(st.activeRecipeId()).length > 0) || Number(st.progressTicks()) > 0
                    if (hasActiveJob && (code === Number($SpaceEngine.STATUS_RUNNING)
                        || code === Number($SpaceEngine.STATUS_POWER_PAUSED)
                        || code === Number($SpaceEngine.STATUS_OUTPUT_FULL)
                        || code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED))) {
                        var dur = Math.max(1, Number(st.durationTicks()))
                        var prog = Math.max(0, Number(st.progressTicks()))
                        var pct = prog >= dur ? 100 : Math.min(99, Math.floor((prog * 100) / dur))
                        var barColor = code === Number($SpaceEngine.STATUS_RUNNING) ? JADE_COLOR_PROGRESS : JADE_COLOR_WARN
                        builder.bar(Math.min(1.0, prog / dur), barColor, '进度 ' + pct + '%')
                    }
                })
            })(M23_MACHINE_IDS[idx])
        }
    }

    if (global.CMNH_M23_HOOKS) {
        global.CMNH_M23_HOOKS.put('registerJade', registerM23JadeProviders)
    }
    registerM23JadeProviders()

    // =========================================================================
    // M2.3 六座轻中型多方块控制器合成（ABA / DCD / ABA）与运行时加工配方
    // =========================================================================
    ServerEvents.recipes(function (event) {
        // 1. D1 遗物勘验台主控
        if (Item.exists('cmnh:relic_appraisal_table')) {
            event.shaped('cmnh:relic_appraisal_table', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'immersiveengineering:sheetmetal_steel',
                B: 'create:precision_mechanism',
                C: 'minecraft:amethyst_block',
                D: 'pneumaticcraft:printed_circuit_board'
            }).id('cmnh:factory/controller_relic_appraisal_table')
        }

        // 2. L3 黄桃预制间主控
        if (Item.exists('cmnh:peach_prefab_workshop')) {
            event.shaped('cmnh:peach_prefab_workshop', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'immersiveengineering:sheetmetal_steel',
                B: 'create:precision_mechanism',
                C: 'tfmg:heavy_machinery_casing',
                D: 'pneumaticcraft:printed_circuit_board'
            }).id('cmnh:factory/controller_peach_prefab_workshop')
        }

        // 3. T1 重油压板车间主控
        if (Item.exists('cmnh:heavy_oil_press')) {
            event.shaped('cmnh:heavy_oil_press', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'tfmg:heavy_machinery_casing',
                B: 'oritech:processing_unit',
                C: 'tfmg:steel_mechanism',
                D: 'enderio:double_layer_capacitor'
            }).id('cmnh:factory/controller_heavy_oil_press')
        }

        // 4. L5 书龙制版房主控
        if (Item.exists('cmnh:bookwyrm_print_house')) {
            event.shaped('cmnh:bookwyrm_print_house', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'immersiveengineering:sheetmetal_steel',
                B: 'create:precision_mechanism',
                C: 'kubejs:arcane_printed_matrix',
                D: 'pneumaticcraft:printed_circuit_board'
            }).id('cmnh:factory/controller_bookwyrm_print_house')
        }

        // 5. W2 万魂熔铸祭坛主控
        if (Item.exists('cmnh:spirit_casting_altar')) {
            event.shaped('cmnh:spirit_casting_altar', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'tfmg:heavy_machinery_casing',
                B: 'oritech:processing_unit',
                C: 'malum:soul_stained_steel_ingot',
                D: 'enderio:double_layer_capacitor'
            }).id('cmnh:factory/controller_spirit_casting_altar')
        }

        // 6. D2 磁轨精工坊主控
        if (Item.exists('cmnh:magnetic_precision_works')) {
            event.shaped('cmnh:magnetic_precision_works', [
                'ABA',
                'DCD',
                'ABA'
            ], {
                A: 'tfmg:heavy_machinery_casing',
                B: 'oritech:processing_unit',
                C: 'l2artifacts:artifact_experience_3',
                D: 'enderio:double_layer_capacitor'
            }).id('cmnh:factory/controller_magnetic_precision_works')
        }

        // ─────────────────────────────────────────────────────────────────
        // 运行时配方注册（严格逐机清理，绝不影响 L1/L2/M3/G1）
        // 并同源镜像写入对应原生 MBD2 JEI 展示配方
        // ─────────────────────────────────────────────────────────────────
        function toKjsItemSpec(spec) {
            var parts = String(spec).split('|')
            var itemId = parts[0]
            var cnt = parts.length > 1 ? Math.max(1, parseInt(parts[1], 10) || 1) : 1
            return cnt > 1 ? (cnt + 'x ' + itemId) : itemId
        }

        function emitFactoryJeiRecipe(recipeId, machineId, consumed, keepItems, fluids, sourceCost, manaCost, outputs, fePerTick, durationTicks) {
            try {
                var path = String(machineId).split(':')[1]
                if (!path || !event.recipes || !event.recipes.cmnh || typeof event.recipes.cmnh[path] !== 'function') return
                var b = event.recipes.cmnh[path]().duration(durationTicks)
                if (fePerTick > 0) {
                    b.perTick(function (pb) { pb.inputFE(fePerTick) })
                }
                if (sourceCost > 0) {
                    b.inputSource(sourceCost)
                }
                if (manaCost > 0) {
                    var manaRl = $ResourceLocation.parse('curvy_magic:mana')
                    if ($BuiltInRegistries.FLUID.containsKey(manaRl)) {
                        var manaObj = $BuiltInRegistries.FLUID.get(manaRl)
                        if (manaObj) b.inputFluids($SizedFluidIngredient.of(manaObj, manaCost))
                    }
                }
                for (var k = 0; k < keepItems.length; k++) {
                    var keepSpec = toKjsItemSpec(keepItems[k])
                    b.chance(0.0, function (cb) { cb.inputItems(keepSpec) })
                }
                for (var i = 0; i < consumed.length; i++) {
                    b.inputItems(toKjsItemSpec(consumed[i]))
                }
                for (var f = 0; f < fluids.length; f++) {
                    var fParts = String(fluids[f]).split('|')
                    var fRl = $ResourceLocation.parse(fParts[0])
                    var fAmt = Math.max(1, parseInt(fParts[1], 10) || 1000)
                    if ($BuiltInRegistries.FLUID.containsKey(fRl)) {
                        var fObj = $BuiltInRegistries.FLUID.get(fRl)
                        if (fObj) b.inputFluids($SizedFluidIngredient.of(fObj, fAmt))
                    }
                }
                for (var o = 0; o < outputs.length; o++) {
                    var oParts = String(outputs[o]).split('|')
                    var oId = oParts[0]
                    var rem = Math.max(1, parseInt(oParts[1], 10) || 1)
                    while (rem > 0) {
                        var take = Math.min(64, rem)
                        b.outputItems(take > 1 ? (take + 'x ' + oId) : oId)
                        rem -= take
                    }
                }
                b.id(String(recipeId).replace(/^cmnh:/, 'cmnh:jei_'))
            } catch (err) {
                console.warn('[CMNH Factory JEI] Failed to mirror recipe ' + recipeId + ': ' + err)
            }
        }

        function registerFactoryWithJei(recipeId, machineId, dimId, consumed, keepItems, fluids, sourceCost, manaCost, outputs, fePerTick, durationTicks, pureOnly, speedItem, speedTicks) {
            $SpaceEngine.registerFactoryRecipe(
                recipeId, machineId, dimId, consumed, keepItems, fluids, sourceCost, manaCost, outputs, fePerTick, durationTicks, pureOnly, speedItem, speedTicks
            )
            emitFactoryJeiRecipe(recipeId, machineId, consumed, keepItems, fluids, sourceCost, manaCost, outputs, fePerTick, durationTicks)
        }

        if ($SpaceEngine) {
            for (var ci = 0; ci < M23_MACHINE_IDS.length; ci++) {
                $SpaceEngine.clearRecipes(M23_MACHINE_IDS[ci])
            }

            // ── D1 遗物勘验台：II/III/IV 阶主↔副词条充能水晶纯净互换（严格拒绝任何附加组件）──
            var d1Tiers = [2, 3, 4]
            for (var ti = 0; ti < d1Tiers.length; ti++) {
                var tier = d1Tiers[ti]
                var expId = 'l2artifacts:artifact_experience_' + tier
                var mainId = 'l2artifacts:boost_main_' + tier
                var subId = 'l2artifacts:boost_sub_' + tier
                if (Item.exists(expId) && Item.exists(mainId) && Item.exists(subId)) {
                    registerFactoryWithJei(
                        'cmnh:factory/d1/main' + tier,
                        'cmnh:relic_appraisal_table',
                        null,
                        [expId + '|2', mainId + '|1', 'minecraft:paper|4'],
                        [],
                        [],
                        0,
                        0,
                        [subId + '|1'],
                        16384,
                        160,
                        true,
                        null,
                        160
                    )
                    registerFactoryWithJei(
                        'cmnh:factory/d1/sub' + tier,
                        'cmnh:relic_appraisal_table',
                        null,
                        [expId + '|2', subId + '|1', 'minecraft:paper|4'],
                        [],
                        [],
                        0,
                        0,
                        [mainId + '|1'],
                        16384,
                        160,
                        true,
                        null,
                        160
                    )
                }
            }

            // ── L3 黄桃预制间：7 种奶龙建材 4 份原配方原料 + 1 桶水 → 5 份产量 ──
            var l3Specs = [
                ['yellow_peach', 'minecraft:yellow_concrete|32', 'create:brass_ingot|4', 'cmnh:yellow_peach|160'],
                ['egg_white', 'minecraft:smooth_sandstone|32', 'botania:livingrock|4', 'cmnh:egg_white|80'],
                ['milk_algae', 'minecraft:lime_concrete|32', 'mysticalagriculture:prudentium_essence|4', 'cmnh:milk_algae|40'],
                ['longan_pit', 'minecraft:black_concrete|32', 'ae2:fluix_crystal|4', 'cmnh:longan_pit|40'],
                ['egg_yolk', 'minecraft:yellow_terracotta|32', 'ars_nouveau:source_gem|4', 'cmnh:egg_yolk|40'],
                ['flavor_gradient_gloves', 'minecraft:gray_terracotta|32', 'pneumaticcraft:ingot_iron_compressed|4', 'cmnh:flavor_gradient_gloves|80'],
                ['brown_coconut', 'minecraft:brown_terracotta|32', 'mekanism:alloy_infused|4', 'cmnh:brown_coconut|80']
            ]
            for (var li = 0; li < l3Specs.length; li++) {
                var s = l3Specs[li]
                var outItemId = s[3].split('|')[0]
                if (Item.exists(outItemId)) {
                    registerFactoryWithJei(
                        'cmnh:factory/l3/' + s[0],
                        'cmnh:peach_prefab_workshop',
                        null,
                        [s[1], s[2]],
                        [],
                        ['minecraft:water|1000'],
                        0,
                        0,
                        [s[3]],
                        32000,
                        160,
                        false,
                        null,
                        160
                    )
                }
            }

            // ── T1 重油压板车间：原重型钢板 + 7 条大宗金属/航天板材重油高速压制（共 8 条）──
            if (Item.exists('tfmg:heavy_plate') && Item.exists('tfmg:bitumen')) {
                registerFactoryWithJei(
                    'cmnh:factory/t1/plate',
                    'cmnh:heavy_oil_press',
                    null,
                    ['#c:ingots/steel|8'],
                    ['tfmg:heavy_plate|1'],
                    ['tfmg:heavy_oil|500'],
                    0,
                    0,
                    ['tfmg:heavy_plate|8', 'tfmg:bitumen|2'],
                    192000,
                    240,
                    false,
                    null,
                    240
                )

                var t1ExtraSpecs = [
                    ['steel_plate', '#c:ingots/steel|16', 'immersiveengineering:plate_steel', 16, 400, 2, 128000, 160],
                    ['iron_plate', '#c:ingots/iron|32', 'create:iron_sheet', 32, 300, 1, 96000, 120],
                    ['copper_plate', '#c:ingots/copper|32', 'create:copper_sheet', 32, 300, 1, 96000, 120],
                    ['brass_plate', '#c:ingots/brass|16', 'create:brass_sheet', 16, 350, 1, 128000, 140],
                    ['desh_plate', 'ad_astra:desh_ingot|16', 'ad_astra:desh_plate', 16, 500, 2, 192000, 180],
                    ['ostrum_plate', 'ad_astra:ostrum_ingot|16', 'ad_astra:ostrum_plate', 16, 600, 2, 256000, 200],
                    ['calorite_plate', 'ad_astra:calorite_ingot|16', 'ad_astra:calorite_plate', 16, 750, 3, 320000, 220]
                ]
                for (var t1i = 0; t1i < t1ExtraSpecs.length; t1i++) {
                    var t1s = t1ExtraSpecs[t1i]
                    var t1InSpec = t1s[1]
                    var t1InId = t1InSpec.split('|')[0]
                    var t1OutId = t1s[2]
                    if ((t1InId.indexOf('#') === 0 || Item.exists(t1InId)) && Item.exists(t1OutId)) {
                        registerFactoryWithJei(
                            'cmnh:factory/t1/' + t1s[0],
                            'cmnh:heavy_oil_press',
                            null,
                            [t1InSpec],
                            [t1OutId + '|1'],
                            ['tfmg:heavy_oil|' + t1s[4]],
                            0,
                            0,
                            [t1OutId + '|' + t1s[3], 'tfmg:bitumen|' + t1s[5]],
                            t1s[6],
                            t1s[7],
                            false,
                            null,
                            t1s[7]
                        )
                    }
                }
            }

            // ── L5 书龙制版房：原魔导印制件 + 5 条魔导拓印/存储/符文批量制版（共 6 条）──
            if (Item.exists('kubejs:arcane_printed_matrix') && Item.exists('oritech:processing_unit')
                && Item.exists('actuallyadditions:empowered_diamatine_crystal')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/matrix',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['oritech:processing_unit|2', 'actuallyadditions:empowered_diamatine_crystal|2'],
                    ['kubejs:arcane_printed_matrix|1'],
                    ['create_enchantment_industry:experience|540'],
                    1200,
                    0,
                    ['kubejs:arcane_printed_matrix|10'],
                    64000,
                    300,
                    false,
                    null,
                    300
                )
            }
            if (Item.exists('ae2:cell_component_4k') && Item.exists('ae2:calculation_processor')
                && Item.exists('ae2:cell_component_16k')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/ae2_cell_16k',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['ae2:cell_component_4k|3', 'ae2:calculation_processor|2', 'minecraft:glowstone_dust|8'],
                    ['ae2:cell_component_16k|1'],
                    ['create_enchantment_industry:experience|300'],
                    1000,
                    0,
                    ['ae2:cell_component_16k|2'],
                    64000,
                    240,
                    false,
                    null,
                    240
                )
            }
            if (Item.exists('ae2:cell_component_16k') && Item.exists('ae2:calculation_processor')
                && Item.exists('ae2:cell_component_64k')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/ae2_cell_64k',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['ae2:cell_component_16k|3', 'ae2:calculation_processor|2', 'minecraft:glowstone_dust|8'],
                    ['ae2:cell_component_64k|1'],
                    ['create_enchantment_industry:experience|500'],
                    1800,
                    0,
                    ['ae2:cell_component_64k|2'],
                    96000,
                    280,
                    false,
                    null,
                    280
                )
            }
            if (Item.exists('ars_nouveau:source_gem')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/source_gem_batch',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['minecraft:amethyst_shard|16', 'minecraft:lapis_lazuli|8'],
                    ['ars_nouveau:source_gem|1'],
                    ['create_enchantment_industry:experience|250'],
                    2400,
                    0,
                    ['ars_nouveau:source_gem|24'],
                    48000,
                    180,
                    false,
                    null,
                    180
                )
            }
            if (Item.exists('mysticalagriculture:prosperity_shard') && Item.exists('mysticalagriculture:unattuned_augment')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/unattuned_augment',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['mysticalagriculture:prosperity_shard|16', '#c:ingots/iron|8'],
                    ['mysticalagriculture:unattuned_augment|1'],
                    ['create_enchantment_industry:experience|360'],
                    1200,
                    0,
                    ['mysticalagriculture:unattuned_augment|4'],
                    64000,
                    200,
                    false,
                    null,
                    200
                )
            }
            if (Item.exists('botania:manasteel_ingot') && Item.exists('botania:mana_pearl')
                && Item.exists('botania:livingrock') && Item.exists('botania:rune_of_mana')) {
                registerFactoryWithJei(
                    'cmnh:factory/l5/rune_of_mana',
                    'cmnh:bookwyrm_print_house',
                    null,
                    ['botania:manasteel_ingot|12', 'botania:mana_pearl|4', 'botania:livingrock|4'],
                    ['botania:rune_of_mana|1'],
                    ['create_enchantment_industry:experience|400'],
                    2000,
                    0,
                    ['botania:rune_of_mana|4'],
                    80000,
                    240,
                    false,
                    null,
                    240
                )
            }

            // ── W2 万魂熔铸祭坛：原恶念白镴 + 6 条全魔法高阶合金集中熔铸（共 7 条）──
            if (Item.exists('malum:malignant_lead') && Item.exists('malum:soul_stained_steel_ingot')
                && Item.exists('malum:arcane_spirit') && Item.exists('malum:malignant_pewter_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/pewter',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['malum:malignant_lead|4', 'malum:soul_stained_steel_ingot|4', 'malum:arcane_spirit|2'],
                    ['malum:malignant_pewter_ingot|1'],
                    [],
                    3200,
                    0,
                    ['malum:malignant_pewter_ingot|10'],
                    256000,
                    320,
                    false,
                    null,
                    320
                )
            }
            if (Item.exists('malum:refined_soulstone') && Item.exists('malum:wicked_spirit')
                && Item.exists('malum:soul_stained_steel_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/soul_stained_steel',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['minecraft:iron_ingot|8', 'malum:refined_soulstone|24', 'malum:wicked_spirit|8'],
                    ['malum:soul_stained_steel_ingot|1'],
                    [],
                    2400,
                    0,
                    ['malum:soul_stained_steel_ingot|10'],
                    160000,
                    240,
                    false,
                    null,
                    240
                )
            }
            if (Item.exists('botania:manasteel_ingot') && Item.exists('botania:mana_pearl')
                && Item.exists('botania:mana_diamond') && Item.exists('botania:terrasteel_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/terrasteel',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['botania:manasteel_ingot|8', 'botania:mana_pearl|8', 'botania:mana_diamond|8'],
                    ['botania:terrasteel_ingot|1'],
                    [],
                    4800,
                    0,
                    ['botania:terrasteel_ingot|10'],
                    256000,
                    300,
                    false,
                    null,
                    300
                )
            }
            if (Item.exists('botania:manasteel_ingot') && Item.exists('botania:pixie_dust')
                && Item.exists('botania:elementium_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/elementium',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['botania:manasteel_ingot|16', 'botania:pixie_dust|4'],
                    ['botania:elementium_ingot|1'],
                    [],
                    2000,
                    0,
                    ['botania:elementium_ingot|10'],
                    160000,
                    220,
                    false,
                    null,
                    220
                )
            }
            if (Item.exists('neovitae:raw_demonite') && Item.exists('malum:infernal_spirit')
                && Item.exists('neovitae:ingot_hellforged')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/hellforged',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['neovitae:raw_demonite|8', 'minecraft:netherite_scrap|4', 'malum:infernal_spirit|4'],
                    ['neovitae:ingot_hellforged|1'],
                    [],
                    3600,
                    0,
                    ['neovitae:ingot_hellforged|12'],
                    256000,
                    280,
                    false,
                    null,
                    280
                )
            }
            if (Item.exists('occultism:raw_iesnium') && Item.exists('occultism:spirit_attuned_gem')
                && Item.exists('malum:eldritch_spirit') && Item.exists('occultism:iesnium_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/iesnium',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['occultism:raw_iesnium|8', 'occultism:spirit_attuned_gem|4', 'malum:eldritch_spirit|4'],
                    ['occultism:iesnium_ingot|1'],
                    [],
                    3600,
                    0,
                    ['occultism:iesnium_ingot|12'],
                    256000,
                    280,
                    false,
                    null,
                    280
                )
            }
            if (Item.exists('irons_spellbooks:cinder_essence') && Item.exists('irons_spellbooks:arcane_essence')
                && Item.exists('irons_spellbooks:pyrium_ingot')) {
                registerFactoryWithJei(
                    'cmnh:factory/w2/pyrium',
                    'cmnh:spirit_casting_altar',
                    null,
                    ['minecraft:netherite_ingot|4', 'irons_spellbooks:cinder_essence|8', 'irons_spellbooks:arcane_essence|16'],
                    ['irons_spellbooks:pyrium_ingot|1'],
                    [],
                    4000,
                    0,
                    ['irons_spellbooks:pyrium_ingot|2'],
                    320000,
                    300,
                    false,
                    null,
                    300
                )
            }

            // ── D2 磁轨精工坊：原处理单元 + 6 条高频处理器/PCB/超导/量子电路批量封装（共 7 条）──
            if (Item.exists('alexscaves:scarlet_neodymium_ingot') && Item.exists('alexscaves:azure_neodymium_ingot')
                && Item.exists('l2artifacts:artifact_experience_3') && Item.exists('pneumaticcraft:printed_circuit_board')
                && Item.exists('oritech:processing_unit')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/processor',
                    'cmnh:magnetic_precision_works',
                    null,
                    [
                        'alexscaves:scarlet_neodymium_ingot|4',
                        'alexscaves:azure_neodymium_ingot|4',
                        'l2artifacts:artifact_experience_3|4',
                        'pneumaticcraft:printed_circuit_board|4'
                    ],
                    ['oritech:processing_unit|1'],
                    ['tfmg:lubrication_oil|250'],
                    0,
                    0,
                    ['oritech:processing_unit|10'],
                    512000,
                    320,
                    false,
                    null,
                    320
                )
            }
            if (Item.exists('ae2:silicon') && Item.exists('ae2:logic_processor')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/ae2_logic',
                    'cmnh:magnetic_precision_works',
                    null,
                    ['minecraft:gold_ingot|16', 'ae2:silicon|16', 'minecraft:redstone|16'],
                    ['ae2:logic_processor|1'],
                    ['tfmg:lubrication_oil|200'],
                    0,
                    0,
                    ['ae2:logic_processor|16'],
                    128000,
                    160,
                    false,
                    null,
                    160
                )
            }
            if (Item.exists('ae2:silicon') && Item.exists('ae2:certus_quartz_crystal')
                && Item.exists('ae2:calculation_processor')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/ae2_calculation',
                    'cmnh:magnetic_precision_works',
                    null,
                    ['ae2:certus_quartz_crystal|16', 'ae2:silicon|16', 'minecraft:redstone|16'],
                    ['ae2:calculation_processor|1'],
                    ['tfmg:lubrication_oil|200'],
                    0,
                    0,
                    ['ae2:calculation_processor|16'],
                    128000,
                    160,
                    false,
                    null,
                    160
                )
            }
            if (Item.exists('ae2:silicon') && Item.exists('ae2:engineering_processor')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/ae2_engineering',
                    'cmnh:magnetic_precision_works',
                    null,
                    ['minecraft:diamond|16', 'ae2:silicon|16', 'minecraft:redstone|16'],
                    ['ae2:engineering_processor|1'],
                    ['tfmg:lubrication_oil|250'],
                    0,
                    0,
                    ['ae2:engineering_processor|16'],
                    192000,
                    180,
                    false,
                    null,
                    180
                )
            }
            if (Item.exists('pneumaticcraft:unassembled_pcb') && Item.exists('pneumaticcraft:transistor')
                && Item.exists('pneumaticcraft:capacitor') && Item.exists('pneumaticcraft:printed_circuit_board')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/pnc_pcb',
                    'cmnh:magnetic_precision_works',
                    null,
                    ['pneumaticcraft:unassembled_pcb|8', 'pneumaticcraft:transistor|16', 'pneumaticcraft:capacitor|16'],
                    ['pneumaticcraft:printed_circuit_board|1'],
                    ['tfmg:lubrication_oil|300'],
                    0,
                    0,
                    ['pneumaticcraft:printed_circuit_board|10'],
                    256000,
                    240,
                    false,
                    null,
                    240
                )
            }
            if (Item.exists('oritech:flux_gate') && Item.exists('oritech:dubios_container')
                && Item.exists('oritech:energite_ingot') && Item.exists('oritech:superconductor')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/superconductor',
                    'cmnh:magnetic_precision_works',
                    null,
                    ['oritech:flux_gate|2', 'oritech:dubios_container|2', 'oritech:energite_ingot|2', '#c:ingots/electrum|2'],
                    ['oritech:superconductor|1'],
                    ['tfmg:lubrication_oil|400'],
                    0,
                    0,
                    ['oritech:superconductor|10'],
                    512000,
                    260,
                    false,
                    null,
                    260
                )
            }
            if (Item.exists('oritech:machine_core_7') && Item.exists('enderio:octadic_capacitor')
                && Item.exists('ae2:engineering_processor') && Item.exists('oritech:superconductor')
                && Item.exists('kubejs:quantum_circuit')) {
                registerFactoryWithJei(
                    'cmnh:factory/d2/quantum_circuit',
                    'cmnh:magnetic_precision_works',
                    null,
                    [
                        'oritech:machine_core_7|2',
                        'enderio:octadic_capacitor|2',
                        'ae2:engineering_processor|4',
                        'oritech:superconductor|2'
                    ],
                    ['kubejs:quantum_circuit|1'],
                    ['tfmg:lubrication_oil|500'],
                    0,
                    0,
                    ['kubejs:quantum_circuit|10'],
                    768000,
                    360,
                    false,
                    null,
                    360
                )
            }
        }
    })
})()
