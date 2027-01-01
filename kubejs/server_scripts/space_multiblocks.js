// ============================================================================
// CMNH v0.2.0 航天方案 B「两次汇流」与首批四座星际/恒星 MBD2 多方块完整脚本
//   - 修复 KubeJS 7 global 赋值限制（改用 startup 预注册的 ConcurrentHashMap）
//   - 四座多方块 UI 实时同步 + 原生 Jade 显示 + 正式配方接入：
//       * cmnh:deep_space_listening_station (L1 深空监听站 · 唯一必经)
//       * cmnh:moon_rabbit_pounding_table   (L2 月兔捣矿台 · 月球限定)
//       * cmnh:solar_sail_weaving_mill      (M3 星帆织造厂 · 水星透镜加速)
//       * cmnh:starfire_stellar_furnace     (G1 星火恒星炉 · 终局无尽催化剂倍增)
//   - 航天方案 B 配方：IE 金属冲压机/电弧炉、Ad Astra NASA 工作台与四阶火箭发动机、戴森球工程设施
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

    var SPACE_MACHINE_IDS = [
        'cmnh:deep_space_listening_station',
        'cmnh:moon_rabbit_pounding_table',
        'cmnh:solar_sail_weaving_mill',
        'cmnh:starfire_stellar_furnace'
    ]

    var JADE_COLOR_ENERGY = 0xFF28A745
    var JADE_COLOR_PROGRESS = 0xFF10B981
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

    function readSpaceStatus(machine) {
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
        if (code === Number($SpaceEngine.STATUS_RUNNING)) {
            return st.lensBoosted() ? '§a● 运行中 · 集光提速' : '§a● 运行中'
        }
        if (code === Number($SpaceEngine.STATUS_LOCK_BROKEN)) {
            return st.hasPendingRefunds() ? '§c● 退料待核 · 请联系管理员' : '§c● 暂停异常 · 请联系管理员'
        }
        if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) return '§e● 供电不足 · 已暂停保进度'
        if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) return '§e● 输出仓已满 · 待取料'
        if (code === Number($SpaceEngine.STATUS_KEEP_RETURN_BLOCKED)) return '§e● 退料/样板待归还 · 请腾出仓位'
        if (code === Number($SpaceEngine.STATUS_WRONG_DIM)) return '§c● 维度不符'
        return '§7● 已成型 · 待机'
    }

    function bindSpaceMachineUI(machineId) {
        MBDMachineEvents.onUI(machineId, function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return

                ui.selectId('space_status', $Label).forEach(function (lbl) {
                    var refs = { text: '§c● 结构未成型' }
                    var sync = $DataBindingBuilder.stringS2C(function () {
                        return statusLineForCode(readSpaceStatus(machine))
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(sync.getSyncValue())
                    bindLabelText(lbl, function () { return $Component.literal(refs.text) })
                })

                ui.selectId('bar_space_progress', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var st = readSpaceStatus(machine)
                        if (!st || !st.formed()) return $Float.valueOf(0.0)
                        var dur = Math.max(1, Number(st.durationTicks()))
                        var prog = Math.max(0, Number(st.progressTicks()))
                        return $Float.valueOf(Math.min(1.0, prog / dur))
                    }).build())
                })

                ui.selectId('lbl_space_progress', $Label).forEach(function (lbl) {
                    var refs = { text: '§b进度 §7待机' }
                    var sync = $DataBindingBuilder.stringS2C(function () {
                        var st = readSpaceStatus(machine)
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
                        var st = readSpaceStatus(machine)
                        if (!st || Number(st.energyMax()) <= 0) return $Float.valueOf(0.0)
                        return $Float.valueOf(Math.min(1.0, Number(st.energyCur()) / Number(st.energyMax())))
                    }).build())
                })

                ui.selectId('lbl_space_energy', $Label).forEach(function (lbl) {
                    var refs = { text: '§a电 §f0§7/0 §70 FE/t' }
                    var sync = $DataBindingBuilder.stringS2C(function () {
                        var st = readSpaceStatus(machine)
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
            } catch (err) {
                console.error('[CMNH Space Multiblock UI] ' + err)
            }
        })
    }

    for (var i = 0; i < SPACE_MACHINE_IDS.length; i++) {
        bindSpaceMachineUI(SPACE_MACHINE_IDS[i])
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

    function registerSpaceJadeProviders() {
        if (!$KjsJadeBridge || !$SpaceEngine) return
        for (var idx = 0; idx < SPACE_MACHINE_IDS.length; idx++) {
            (function (blockId) {
                $KjsJadeBridge.registerBlock(blockId, function (accessor, builder) {
                    var machine = getMachineFromBE(accessor.getBlockEntity())
                    var st = readSpaceStatus(machine)
                    if (!st || !st.formed()) {
                        builder.text('§7结构：§c未成型')
                        return
                    }
                    var code = Number(st.statusCode())
                    var badge = '§7待机'
                    if (code === Number($SpaceEngine.STATUS_LOCK_BROKEN)) {
                        badge = st.hasPendingRefunds() ? '§c退料待核 · 请联系管理员' : '§c暂停异常 · 请联系管理员'
                    } else if (code === Number($SpaceEngine.STATUS_RUNNING)) {
                        badge = st.lensBoosted() ? '§a运行中 · 集光提速' : '§a运行中'
                    } else if (code === Number($SpaceEngine.STATUS_POWER_PAUSED)) {
                        badge = '§e供电不足 · 暂停保进度'
                    } else if (code === Number($SpaceEngine.STATUS_OUTPUT_FULL)) {
                        badge = '§e输出仓已满'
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
            })(SPACE_MACHINE_IDS[idx])
        }
    }

    // 通过 startup_scripts 预注册的 ConcurrentHashMap 暴露回调，彻底避免 KubeJS 7 禁止给 global 赋值的报错
    if (global.CMNH_SPACE_HOOKS) {
        global.CMNH_SPACE_HOOKS.put('registerJade', registerSpaceJadeProviders)
    }
    registerSpaceJadeProviders()

    // =========================================================================
    // 航天方案 B「两次汇流」配方 + 四座多方块控制器与运行时加工配方
    // =========================================================================
    ServerEvents.recipes(function (event) {
        // ─────────────────────────────────────────────────────────────────
        // 1. 四座星际/恒星多方块控制器合成配方（严格无逆向卡死）
        // ─────────────────────────────────────────────────────────────────
        if (Item.exists('cmnh:deep_space_listening_station')) {
            event.shaped('cmnh:deep_space_listening_station', [
                'CWC',
                'SPS',
                'HGH'
            ], {
                C: 'immersiveengineering:coil_hv',
                W: 'immersiveengineering:wire_copper',
                S: 'immersiveengineering:sheetmetal_steel',
                P: 'pneumaticcraft:printed_circuit_board',
                H: 'tfmg:heavy_machinery_casing',
                G: 'ae2:engineering_processor'
            }).id('cmnh:space/deep_space_listening_station')
        }

        if (Item.exists('cmnh:moon_rabbit_pounding_table')) {
            event.shaped('cmnh:moon_rabbit_pounding_table', [
                'SDS',
                'PMP',
                'BDB'
            ], {
                S: '#c:plates/steel',
                D: 'ad_astra:desh_ingot',
                P: 'oritech:processing_unit',
                M: 'tfmg:heavy_machinery_casing',
                B: 'ad_astra:moon_stone_bricks'
            }).id('cmnh:space/moon_rabbit_pounding_table')
        }

        if (Item.exists('cmnh:solar_sail_weaving_mill')) {
            event.shaped('cmnh:solar_sail_weaving_mill', [
                'SOS',
                'KCK',
                'HMH'
            ], {
                S: 'immersiveengineering:sheetmetal_steel',
                O: 'ad_astra:ostrum_ingot',
                K: 'kubejs:quantum_circuit',
                C: 'mekanism:steel_casing',
                H: 'immersiveengineering:coil_hv',
                M: 'oritech:machine_core_7'
            }).id('cmnh:space/solar_sail_weaving_mill')
        }

        if (Item.exists('cmnh:starfire_stellar_furnace')) {
            event.shaped('cmnh:starfire_stellar_furnace', [
                'CQC',
                'KIK',
                'HWH'
            ], {
                C: 'ad_astra:calorite_ingot',
                Q: 'kubejs:quantum_circuit',
                K: 'kubejs:quantum_casing',
                I: 'mekanism:induction_casing',
                H: 'immersiveengineering:coil_hv',
                W: 'oritech:superconductor'
            }).id('cmnh:space/starfire_stellar_furnace')
        }

        // ─────────────────────────────────────────────────────────────────
        // 2. 航天方案 B 两次汇流中间件（IE 金属冲压机 / IE 电弧炉 / 测绘星图 / 透镜）
        // ─────────────────────────────────────────────────────────────────
        // 加强筋铝蒙皮：沉浸工程金属冲压机（铝板 + 板材模具 → 加强筋铝蒙皮）
        if (Platform.isLoaded('immersiveengineering') && Item.exists('kubejs:ribbed_aluminum_skin')) {
            event.custom({
                type: 'immersiveengineering:metal_press',
                energy: 2400,
                input: { tag: 'c:plates/aluminum' },
                mold: 'immersiveengineering:mold_plate',
                result: { item: 'kubejs:ribbed_aluminum_skin' }
            }).id('cmnh:space/metal_press_ribbed_aluminum_skin')
        }

        // 宇航航电模块：奥瑞五阶核心 + 气动 PCB + 末影双层电容 + 月球轨道坐标
        if (Item.exists('kubejs:avionics_module')) {
            event.shaped('kubejs:avionics_module', [
                'CLC',
                'PKP',
                'CEC'
            ], {
                C: 'enderio:double_layer_capacitor',
                L: 'kubejs:lunar_coordinates',
                P: 'pneumaticcraft:printed_circuit_board',
                K: 'oritech:machine_core_5',
                E: 'ae2:engineering_processor'
            }).id('cmnh:space/avionics_module')
        }

        // 月火星图（母版，不消耗）：戴斯锭 + 月球圆石 + 紫金锭 + 火星圆石 + 月球坐标 + 末影水晶
        if (Item.exists('kubejs:lunar_martian_star_chart')) {
            event.shaped('kubejs:lunar_martian_star_chart', [
                'DLD',
                'NCE',
                'OMO'
            ], {
                D: 'ad_astra:desh_ingot',
                L: 'kubejs:lunar_coordinates',
                N: 'ad_astra:moon_cobblestone',
                C: 'minecraft:compass',
                E: 'enderio:ender_crystal',
                O: 'ad_astra:ostrum_ingot',
                M: 'ad_astra:mars_cobblestone'
            }).id('cmnh:space/lunar_martian_star_chart')
        }

        // 耐热发动机衬套：沉浸工程电弧炉（金星耐热金属 + 钢锭 → 耐热发动机衬套，绝不倒卡霜原星）
        if (Platform.isLoaded('immersiveengineering') && Item.exists('kubejs:thermal_engine_liner')) {
            event.custom({
                type: 'immersiveengineering:arc_furnace',
                additives: [
                    { tag: 'c:ingots/steel' },
                    { item: 'immersiveengineering:graphite_electrode' }
                ],
                energy: 51200,
                input: { item: 'ad_astra:calorite_ingot' },
                results: [{ item: 'kubejs:thermal_engine_liner' }],
                time: 100
            }).id('cmnh:space/arc_furnace_thermal_engine_liner')
        }

        // 水星集光透镜（M3 星帆织造厂提速插槽催化件，不消耗）
        if (Item.exists('kubejs:mercury_focusing_lens')) {
            event.shaped('kubejs:mercury_focusing_lens', [
                'GMG',
                'MLM',
                'GCG'
            ], {
                G: 'ae2:quartz_glass',
                M: 'ad_astra:mercury_cobblestone',
                L: 'oritech:enderic_lens',
                C: 'ad_astra:calorite_ingot'
            }).id('cmnh:space/mercury_focusing_lens')
        }

        // 比邻星图（母版，不消耗；合成时保留月火星图不消耗）：金星耐热金属 + 霜原星冰晶碎片 + 霜原石 + 月火星图 + 量子电路
        if (Item.exists('kubejs:proxima_star_chart')) {
            event.shaped('kubejs:proxima_star_chart', [
                'CQC',
                'ISI',
                'GGG'
            ], {
                C: 'ad_astra:calorite_ingot',
                Q: 'kubejs:quantum_circuit',
                I: 'ad_astra:ice_shard',
                S: 'kubejs:lunar_martian_star_chart',
                G: 'ad_astra:glacio_cobblestone'
            }).keepIngredient('kubejs:lunar_martian_star_chart').id('cmnh:space/proxima_star_chart')
        }

        // ─────────────────────────────────────────────────────────────────
        // 3. Ad Astra NASA 工作台与火箭发动机方案 B 改口（严防逆向卡死）
        // ─────────────────────────────────────────────────────────────────
        if (Platform.isLoaded('ad_astra')) {
            // NASA 工作台：中心工作台换为宇航航电模块
            event.remove({ id: 'ad_astra:nasa_workbench' })
            event.shaped('ad_astra:nasa_workbench', [
                '|#|',
                'TMT',
                '#B#'
            ], {
                '|': '#ad_astra:iron_rods',
                '#': '#ad_astra:steel_plates',
                T: 'minecraft:redstone_torch',
                M: 'kubejs:avionics_module',
                B: '#ad_astra:steel_blocks'
            }).id('cmnh:space/nasa_workbench')

            // 一阶钢发动机：两侧钢板替换为 IE 冲压加强筋铝蒙皮
            event.remove({ id: 'ad_astra:steel_engine' })
            event.shaped('ad_astra:steel_engine', [
                '###',
                'AEA',
                ' F '
            ], {
                '#': '#ad_astra:steel_plates',
                A: 'kubejs:ribbed_aluminum_skin',
                E: 'ad_astra:engine_frame',
                F: 'ad_astra:fan'
            }).id('cmnh:space/steel_engine')

            // 三阶紫金发动机（去金星/水星）：顶中融入七阶核心，承接七阶汇流成果
            event.remove({ id: 'ad_astra:ostrum_engine' })
            event.shaped('ad_astra:ostrum_engine', [
                '#K#',
                '#E#',
                ' F '
            ], {
                '#': '#ad_astra:ostrum_plates',
                K: 'oritech:machine_core_7',
                E: 'ad_astra:desh_engine',
                F: 'ad_astra:fan'
            }).id('cmnh:space/ostrum_engine')

            // 四阶耐热发动机（去霜原星）：两侧接入金星电弧炉耐热发动机衬套，绝不倒卡霜原星
            event.remove({ id: 'ad_astra:calorite_engine' })
            event.shaped('ad_astra:calorite_engine', [
                '###',
                'LEL',
                ' F '
            ], {
                '#': '#ad_astra:calorite_plates',
                L: 'kubejs:thermal_engine_liner',
                E: 'ad_astra:ostrum_engine',
                F: 'ad_astra:fan'
            }).id('cmnh:space/calorite_engine')
        }

        // ─────────────────────────────────────────────────────────────────
        // 4. 戴森球（Dyson Cube Project）研究生工程配方对齐
        //    （保留手搓/普通产线与 M3 高产两条路；绝不锁博士/通用单元/换证）
        // ─────────────────────────────────────────────────────────────────
        if (Platform.isLoaded('dysoncubeproject')) {
            if (Item.exists('dysoncubeproject:em_railejector_controller')) {
                event.remove({ id: 'dysoncubeproject:em_railejector_controller' })
                event.shaped('dysoncubeproject:em_railejector_controller', [
                    'HQB',
                    'QCB',
                    'SZS'
                ], {
                    H: 'immersiveengineering:coil_hv',
                    Q: 'kubejs:quantum_circuit',
                    B: 'dysoncubeproject:beam',
                    C: 'mekanism:steel_casing',
                    S: 'immersiveengineering:sheetmetal_steel',
                    Z: 'immersiveengineering:coil_hv'
                }).id('cmnh:dyson/em_railejector_controller')
            }

            if (Item.exists('dysoncubeproject:ray_receiver_controller')) {
                event.remove({ id: 'dysoncubeproject:ray_receiver_controller' })
                event.shaped('dysoncubeproject:ray_receiver_controller', [
                    'PZP',
                    'QBQ',
                    'ICI'
                ], {
                    P: 'dysoncubeproject:solar_sail',
                    Q: 'kubejs:quantum_circuit',
                    B: 'dysoncubeproject:beam',
                    I: 'mekanism:induction_casing',
                    C: 'kubejs:quantum_casing',
                    Z: 'dysoncubeproject:solar_sail_package'
                }).id('cmnh:dyson/ray_receiver_controller')
            }
        }

        // ─────────────────────────────────────────────────────────────────
        // 5. 注册四座星际/恒星多方块运行时加工配方（SpaceMultiblockEngine）
        //    并同源镜像写入对应原生 MBD2 JEI 展示配方
        // ─────────────────────────────────────────────────────────────────
        function toKjsItemSpec(spec) {
            var parts = String(spec).split('|')
            var itemId = parts[0]
            var cnt = parts.length > 1 ? Math.max(1, parseInt(parts[1], 10) || 1) : 1
            return cnt > 1 ? (cnt + 'x ' + itemId) : itemId
        }

        function emitSpaceJeiRecipe(recipeId, machineId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks) {
            try {
                var path = String(machineId).split(':')[1]
                if (!path || !event.recipes || !event.recipes.cmnh || typeof event.recipes.cmnh[path] !== 'function') return
                var b = event.recipes.cmnh[path]().duration(durationTicks)
                if (fePerTick > 0) {
                    b.perTick(function (pb) { pb.inputFE(fePerTick) })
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
                console.warn('[CMNH Space JEI] Failed to mirror recipe ' + recipeId + ': ' + err)
            }
        }

        function registerSpaceWithJei(recipeId, machineId, dimId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks, speedItem, speedTicks) {
            $SpaceEngine.registerRecipe(
                recipeId, machineId, dimId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks, speedItem, speedTicks
            )
            emitSpaceJeiRecipe(recipeId, machineId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks)
        }

        function registerSpaceFactoryWithJei(recipeId, machineId, dimId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks, speedItem, speedTicks) {
            $SpaceEngine.registerFactoryRecipe(
                recipeId, machineId, dimId, consumed, keepItems, fluids, 0, 0, outputs, fePerTick, durationTicks, false, speedItem, speedTicks
            )
            emitSpaceJeiRecipe(recipeId, machineId, consumed, keepItems, fluids, outputs, fePerTick, durationTicks)
        }

        if ($SpaceEngine) {
            for (var ci = 0; ci < SPACE_MACHINE_IDS.length; ci++) {
                $SpaceEngine.clearRecipes(SPACE_MACHINE_IDS[ci])
            }

            // L1 深空监听站 · 4,096 FE/t × 200t (819,200 FE/批)
            // 配方 1：解码月球轨道坐标（催化剂为任意 AE2 压印模板，不消耗）
            registerSpaceWithJei(
                'cmnh:l1/lunar_coordinates',
                'cmnh:deep_space_listening_station',
                null,
                ['minecraft:paper|4', 'immersiveengineering:wire_copper|4'],
                ['#ae2:inscriber_presses|1'],
                [],
                ['kubejs:lunar_coordinates|1'],
                4096,
                200,
                null,
                200
            )

            // 配方 2：母版复制星际导航晶圆（催化剂为地月火测绘星图，不消耗；供七阶核心汇流）
            registerSpaceWithJei(
                'cmnh:l1/stellar_navigation_wafer',
                'cmnh:deep_space_listening_station',
                null,
                ['create:copper_sheet|4', 'minecraft:redstone|4'],
                ['kubejs:lunar_martian_star_chart|1'],
                [],
                ['kubejs:stellar_navigation_wafer|16'],
                4096,
                200,
                null,
                200
            )

            // 配方 3：深空校准永恒无尽控制电路（催化剂为比邻星深空星图，不消耗；供通用创造单元第二次汇流）
            if (Item.exists('avaritia_integration:infinity_control_circuit')) {
                registerSpaceWithJei(
                    'cmnh:l1/calibrated_infinity_circuit',
                    'cmnh:deep_space_listening_station',
                    null,
                    ['avaritia_integration:infinity_control_circuit|1'],
                    ['kubejs:proxima_star_chart|1'],
                    [],
                    ['kubejs:calibrated_infinity_circuit|1'],
                    4096,
                    200,
                    null,
                    200
                )
            }

            // L2 月兔捣矿台 · 五颗行星维度专属星际采矿精选（保留原月球戴斯 + 新增 5 条，共 6 条）
            registerSpaceWithJei(
                'cmnh:l2/moon_rabbit_desh_pounding',
                'cmnh:moon_rabbit_pounding_table',
                'ad_astra:moon',
                ['ad_astra:moon_cobblestone|64', 'ad_astra:moon_sand|8'],
                [],
                ['minecraft:water|1000'],
                ['ad_astra:raw_desh|2', 'minecraft:clay_ball|8'],
                16384,
                200,
                null,
                200
            )
            if (Item.exists('ad_astra:moon_sand') && Item.exists('ad_astra:ice_shard') && Item.exists('ad_astra:cheese')) {
                registerSpaceWithJei(
                    'cmnh:l2/moon_cheese_ice_pounding',
                    'cmnh:moon_rabbit_pounding_table',
                    'ad_astra:moon',
                    ['ad_astra:moon_sand|64', 'ad_astra:moon_cobblestone|32'],
                    [],
                    ['minecraft:water|1000'],
                    ['ad_astra:ice_shard|4', 'ad_astra:cheese|6'],
                    16384,
                    200,
                    null,
                    200
                )
            }
            if (Item.exists('ad_astra:mars_cobblestone') && Item.exists('ad_astra:mars_sand')
                && Item.exists('ad_astra:raw_ostrum') && Item.exists('ad_astra:ice_shard')) {
                registerSpaceWithJei(
                    'cmnh:l2/mars_ostrum_pounding',
                    'cmnh:moon_rabbit_pounding_table',
                    'ad_astra:mars',
                    ['ad_astra:mars_cobblestone|64', 'ad_astra:mars_sand|8'],
                    [],
                    ['minecraft:water|1000'],
                    ['ad_astra:raw_ostrum|2', 'ad_astra:ice_shard|4'],
                    32768,
                    220,
                    null,
                    220
                )
            }
            if (Item.exists('ad_astra:venus_cobblestone') && Item.exists('ad_astra:venus_sand')
                && Item.exists('ad_astra:raw_calorite') && Item.exists('tfmg:sulfur_dust')) {
                registerSpaceWithJei(
                    'cmnh:l2/venus_calorite_pounding',
                    'cmnh:moon_rabbit_pounding_table',
                    'ad_astra:venus',
                    ['ad_astra:venus_cobblestone|64', 'ad_astra:venus_sand|8'],
                    [],
                    ['minecraft:water|1500'],
                    ['ad_astra:raw_calorite|2', 'tfmg:sulfur_dust|8'],
                    65536,
                    240,
                    null,
                    240
                )
            }
            if (Item.exists('ad_astra:mercury_cobblestone') && Item.exists('oritech:raw_platinum')) {
                registerSpaceWithJei(
                    'cmnh:l2/mercury_heavy_metal_pounding',
                    'cmnh:moon_rabbit_pounding_table',
                    'ad_astra:mercury',
                    ['ad_astra:mercury_cobblestone|64', 'minecraft:obsidian|4'],
                    [],
                    ['minecraft:water|1500'],
                    ['minecraft:raw_iron|12', 'oritech:raw_platinum|2'],
                    65536,
                    240,
                    null,
                    240
                )
            }
            if (Item.exists('ad_astra:glacio_cobblestone') && Item.exists('ad_astra:permafrost')
                && Item.exists('ad_astra:ice_shard') && Item.exists('ad_astra:raw_desh')) {
                registerSpaceWithJei(
                    'cmnh:l2/glacio_cryo_pounding',
                    'cmnh:moon_rabbit_pounding_table',
                    'ad_astra:glacio',
                    ['ad_astra:glacio_cobblestone|64', 'ad_astra:permafrost|16'],
                    [],
                    ['minecraft:water|1000'],
                    ['ad_astra:ice_shard|12', 'ad_astra:raw_desh|4'],
                    98304,
                    240,
                    null,
                    240
                )
            }

            // M3 星帆织造厂 · 保留原太阳帆/激光束包 + 新增 6 条戴森配件/光伏阵列/四阶魔法力场护盾（均支持水星透镜提速至 80t）
            if (Item.exists('dysoncubeproject:solar_sail_package') && Item.exists('dysoncubeproject:beam_package')) {
                registerSpaceWithJei(
                    'cmnh:m3/solar_sail_and_beam_batch',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        'create:copper_sheet|64',
                        'minecraft:glass|64',
                        'minecraft:lapis_lazuli|32',
                        'industrialforegoing:plastic|64',
                        'ad_astra:photovoltaic_etrium_cell|16',
                        'tfmg:heavy_plate|16',
                        'ad_astra:ostrum_plate|8',
                        'kubejs:quantum_circuit|2'
                    ],
                    [],
                    ['tfmg:liquid_asphalt|2000'],
                    [
                        'dysoncubeproject:solar_sail_package|16',
                        'dysoncubeproject:beam_package|4'
                    ],
                    1000000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('dysoncubeproject:beam_package') && Item.exists('tfmg:heavy_plate')
                && Item.exists('ad_astra:ostrum_plate') && Item.exists('immersiveengineering:component_steel')
                && Item.exists('tfmg:steel_mechanism')) {
                registerSpaceWithJei(
                    'cmnh:m3/beam_package_batch',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        'tfmg:heavy_plate|32',
                        'ad_astra:ostrum_plate|16',
                        'minecraft:iron_bars|16',
                        'immersiveengineering:component_steel|8',
                        'tfmg:steel_mechanism|4'
                    ],
                    [],
                    ['tfmg:liquid_asphalt|1000'],
                    ['dysoncubeproject:beam_package|6'],
                    750000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('ad_astra:photovoltaic_etrium_cell') && Item.exists('ad_astra:desh_plate')
                && Item.exists('ae2:silicon')) {
                registerSpaceWithJei(
                    'cmnh:m3/photovoltaic_etrium_batch',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        'minecraft:blue_stained_glass|48',
                        'ad_astra:desh_plate|32',
                        'minecraft:diamond|16',
                        'ae2:silicon|16'
                    ],
                    [],
                    ['tfmg:liquid_asphalt|500'],
                    ['ad_astra:photovoltaic_etrium_cell|24'],
                    500000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('kubejs:magic_field_shield_1') && Item.exists('botania:livingrock')
                && Item.exists('ars_nouveau:source_gem') && Item.exists('botania:manasteel_ingot')) {
                registerSpaceFactoryWithJei(
                    'cmnh:m3/magic_field_shield_1',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        'botania:livingrock|12',
                        'ars_nouveau:source_gem|6',
                        'botania:manasteel_ingot|6',
                        '#ad_astra:steel_blocks|3'
                    ],
                    ['kubejs:magic_field_shield_1|1'],
                    ['tfmg:liquid_asphalt|500'],
                    ['kubejs:magic_field_shield_1|4'],
                    256000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('kubejs:magic_field_shield_2') && Item.exists('botania:manasteel_ingot')
                && Item.exists('botania:mana_pearl') && Item.exists('ars_nouveau:source_gem_block')
                && Item.exists('occultism:spirit_attuned_gem')) {
                registerSpaceFactoryWithJei(
                    'cmnh:m3/magic_field_shield_2',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        '#ad_astra:desh_blocks|3',
                        'botania:manasteel_ingot|6',
                        'botania:mana_pearl|6',
                        'ars_nouveau:source_gem_block|6',
                        'occultism:spirit_attuned_gem|6'
                    ],
                    ['kubejs:magic_field_shield_2|1'],
                    ['tfmg:liquid_asphalt|750'],
                    ['kubejs:magic_field_shield_2|4'],
                    512000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('kubejs:magic_field_shield_3') && Item.exists('botania:manaweave_cloth')
                && Item.exists('botania:mana_diamond') && Item.exists('occultism:spirit_attuned_crystal')
                && Item.exists('neovitae:tabula_robur')) {
                registerSpaceFactoryWithJei(
                    'cmnh:m3/magic_field_shield_3',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        '#ad_astra:ostrum_blocks|3',
                        'botania:manaweave_cloth|6',
                        'botania:mana_diamond|6',
                        'occultism:spirit_attuned_crystal|6',
                        'neovitae:tabula_robur|6'
                    ],
                    ['kubejs:magic_field_shield_3|1'],
                    ['tfmg:liquid_asphalt|1000'],
                    ['kubejs:magic_field_shield_3|4'],
                    768000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }
            if (Item.exists('kubejs:magic_field_shield_4') && Item.exists('botania:mana_diamond_block')
                && Item.exists('occultism:spirit_attuned_crystal') && Item.exists('neovitae:tabula_animata')
                && Item.exists('malum:soul_stained_steel_ingot')) {
                registerSpaceFactoryWithJei(
                    'cmnh:m3/magic_field_shield_4',
                    'cmnh:solar_sail_weaving_mill',
                    null,
                    [
                        '#ad_astra:calorite_blocks|3',
                        'botania:mana_diamond_block|6',
                        'occultism:spirit_attuned_crystal|6',
                        'neovitae:tabula_animata|6',
                        'malum:soul_stained_steel_ingot|6'
                    ],
                    ['kubejs:magic_field_shield_4|1'],
                    ['tfmg:liquid_asphalt|1250'],
                    ['kubejs:magic_field_shield_4|4'],
                    1000000,
                    100,
                    'kubejs:mercury_focusing_lens',
                    80
                )
            }

            // G1 星火恒星炉 · 16,000,000 FE/t × 1,200t (19.2B FE/批)
            // 需先在 9×9 终焉工作台造出首批无尽催化剂作为点火样本（不消耗），
            // 投入一份完整 9×9 无尽催化剂原配料 + 金星耐热金属 + 低温燃料，直出 4 枚无尽催化剂（对比 9×9 的 3 枚净增产）
            var stellarConsumed = [
                'minecraft:bedrock|1',
                'avaritia:crystal_matrix_ingot|1',
                'avaritia:neutron_ingot|1',
                'avaritia:cosmic_meatballs|1',
                'avaritia:ultimate_stew|1',
                'avaritia:endest_pearl|1',
                'avaritia:record_fragment|1',
                'avaritia:eternal_singularity|1',
                'kubejs:quantum_circuit|1',
                'mekanism:pellet_antimatter|1',
                'avaritia_integration:neutron_control_circuit|1',
                'oritech:machine_core_7|1',
                'oritech:superconductor|1',
                'avaritia_integration:extreme_crushing_wheel|1',
                'botania:gaia_ingot|1',
                'ars_nouveau:manipulation_essence|1',
                'pneumaticcraft:aerial_interface|1',
                'mysticalagradditions:insanium_ingot|1'
            ]
            if (Platform.isLoaded('occultism')) stellarConsumed.push('occultism:iesnium_ingot|1')
            if (Platform.isLoaded('neovitae')) stellarConsumed.push('neovitae:ingot_hellforged|1')
            if (Item.exists('l2hostility:miracle_ingot')) stellarConsumed.push('l2hostility:miracle_ingot|1')
            if (Item.exists('l2artifacts:stat_container_5')) stellarConsumed.push('l2artifacts:stat_container_5|1')
            if (Item.exists('alexscaves:pure_darkness')) stellarConsumed.push('alexscaves:pure_darkness|1')
            if (Item.exists('malum:malignant_pewter_ingot')) stellarConsumed.push('malum:malignant_pewter_ingot|1')
            if (Item.exists('goety:philosophers_stone')) stellarConsumed.push('goety:philosophers_stone|1')
            if (Item.exists('irons_spellbooks:pyrium_ingot')) stellarConsumed.push('irons_spellbooks:pyrium_ingot|1')
            if (Item.exists('cataclysm_spellbooks:abyssal_upgrade_orb')) stellarConsumed.push('cataclysm_spellbooks:abyssal_upgrade_orb|1')
            if (Item.exists('goety_cataclysm:primordial_essence')) stellarConsumed.push('goety_cataclysm:primordial_essence|1')
            if (Item.exists('goetyiron:tarnished_focus')) stellarConsumed.push('goetyiron:tarnished_focus|1')
            if (Item.exists('malstone:eternal_fallen_soul')) stellarConsumed.push('malstone:eternal_fallen_soul|1')
            stellarConsumed.push('ad_astra:calorite_ingot|2')

            registerSpaceWithJei(
                'cmnh:g1/stellar_infinity_catalyst',
                'cmnh:starfire_stellar_furnace',
                null,
                stellarConsumed,
                ['avaritia:infinity_catalyst|1'],
                ['ad_astra:cryo_fuel|1000'],
                ['avaritia:infinity_catalyst|4'],
                16000000,
                1200,
                null,
                1200
            )

            // G1 扩展 1：晶体矩阵锭恒星批量锻造（留样 1× 晶体矩阵锭防跳阶）
            if (Item.exists('avaritia:diamond_lattice') && Item.exists('avaritia:crystal_matrix_ingot')
                && Item.exists('ad_astra:calorite_ingot') && Item.exists('kubejs:quantum_circuit')) {
                registerSpaceFactoryWithJei(
                    'cmnh:g1/stellar_crystal_matrix',
                    'cmnh:starfire_stellar_furnace',
                    null,
                    [
                        'avaritia:diamond_lattice|24',
                        'minecraft:nether_star|12',
                        'ad_astra:calorite_ingot|4',
                        'kubejs:quantum_circuit|2'
                    ],
                    ['avaritia:crystal_matrix_ingot|1'],
                    ['ad_astra:cryo_fuel|1000'],
                    ['avaritia:crystal_matrix_ingot|8'],
                    8000000,
                    400,
                    null,
                    400
                )
            }

            // G1 扩展 2：中子锭超压批量合成（留样 1× 中子锭防跳阶，零中子原料输入杜绝分解刷物）
            if (Item.exists('mekanism:pellet_polonium') && Item.exists('ad_astra:calorite_ingot')
                && Item.exists('oritech:superconductor') && Item.exists('kubejs:four_phase_stardust')
                && Item.exists('oritech:machine_core_7') && Item.exists('avaritia:neutron_ingot')) {
                registerSpaceFactoryWithJei(
                    'cmnh:g1/stellar_neutron_ingot',
                    'cmnh:starfire_stellar_furnace',
                    null,
                    [
                        'mekanism:pellet_polonium|8',
                        'ad_astra:calorite_ingot|8',
                        'oritech:superconductor|4',
                        'kubejs:four_phase_stardust|4',
                        'oritech:machine_core_7|1'
                    ],
                    ['avaritia:neutron_ingot|1'],
                    ['ad_astra:cryo_fuel|1500'],
                    ['avaritia:neutron_ingot|4'],
                    12000000,
                    600,
                    null,
                    600
                )
            }

            // G1 扩展 3：无尽锭恒星超压锻造（留样 1× 无尽锭防跳阶，省 3 枚无尽催化剂）
            if (Item.exists('avaritia:neutron_ingot') && Item.exists('avaritia:crystal_matrix_ingot')
                && Item.exists('avaritia:infinity_catalyst') && Item.exists('ad_astra:calorite_ingot')
                && Item.exists('kubejs:calibrated_infinity_circuit') && Item.exists('avaritia:infinity_ingot')) {
                registerSpaceFactoryWithJei(
                    'cmnh:g1/stellar_infinity_ingot',
                    'cmnh:starfire_stellar_furnace',
                    null,
                    [
                        'avaritia:neutron_ingot|24',
                        'avaritia:crystal_matrix_ingot|10',
                        'avaritia:infinity_catalyst|8',
                        'ad_astra:calorite_ingot|4',
                        'kubejs:calibrated_infinity_circuit|1'
                    ],
                    ['avaritia:infinity_ingot|1'],
                    ['ad_astra:cryo_fuel|2000'],
                    ['avaritia:infinity_ingot|1'],
                    20000000,
                    1000,
                    null,
                    1000
                )
            }

            // G1 扩展 4：永恒奇点恒星辅助浓缩（留样 1× 永恒奇点防跳阶）
            if (Item.exists('ae2:singularity') && Item.exists('avaritia:neutron_ingot')
                && Item.exists('avaritia:crystal_matrix_ingot') && Item.exists('mekanism:pellet_antimatter')
                && Item.exists('kubejs:quantum_casing') && Item.exists('kubejs:four_phase_stardust')
                && Item.exists('avaritia:eternal_singularity')) {
                registerSpaceFactoryWithJei(
                    'cmnh:g1/stellar_eternal_singularity',
                    'cmnh:starfire_stellar_furnace',
                    null,
                    [
                        'ae2:singularity|16',
                        'avaritia:neutron_ingot|4',
                        'avaritia:crystal_matrix_ingot|2',
                        'mekanism:pellet_antimatter|2',
                        'kubejs:quantum_casing|1',
                        'kubejs:four_phase_stardust|4'
                    ],
                    ['avaritia:eternal_singularity|1'],
                    ['ad_astra:cryo_fuel|2000'],
                    ['avaritia:eternal_singularity|2'],
                    16000000,
                    800,
                    null,
                    800
                )
            }

            // G1 扩展 5：反物质球超级恒星增产（留样 1× 反物质球防跳阶）
            if (Item.exists('mekanism:pellet_polonium') && Item.exists('mekanism:pellet_plutonium')
                && Item.exists('oritech:superconductor') && Item.exists('ad_astra:calorite_ingot')
                && Item.exists('kubejs:quantum_circuit') && Item.exists('mekanism:pellet_antimatter')) {
                registerSpaceFactoryWithJei(
                    'cmnh:g1/stellar_antimatter_pellet',
                    'cmnh:starfire_stellar_furnace',
                    null,
                    [
                        'mekanism:pellet_polonium|8',
                        'mekanism:pellet_plutonium|8',
                        'oritech:superconductor|4',
                        'ad_astra:calorite_ingot|4',
                        'kubejs:quantum_circuit|2'
                    ],
                    ['mekanism:pellet_antimatter|1'],
                    ['ad_astra:cryo_fuel|1500'],
                    ['mekanism:pellet_antimatter|2'],
                    16000000,
                    600,
                    null,
                    600
                )
            }
        }
    })
})()
