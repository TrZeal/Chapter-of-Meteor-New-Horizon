// ============================================================================
// CMNH v0.2.0 维度飞升基站服务端配方、JEI 展示配方与 Jade 联动
//   - 4 个首飞基础配方：星火原始窑魔源宝石/原油桶、飞升基站主控、1 阶火箭
//   - 16 条原生 MBD2 JEI 展示配方：7 枚维度之眼 + 2 条血魔法前坛保底 + 7 条地表航线三能
//   - KjsJadeBridge 极简联动：直读 AscensionStationService.getJadeInfo
// ============================================================================

(function () {
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $SizedFluidIngredient = Java.loadClass('net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient')

    var $AscensionService = null
    var $KjsJadeBridge = null
    try {
        $AscensionService = Java.loadClass('com.cmnh.curvymagic.ascension.AscensionStationService')
    } catch (e) {
        $AscensionService = null
    }
    try {
        $KjsJadeBridge = Java.loadClass('com.cmnh.curvymagic.jade.KjsJadeBridge')
    } catch (e) {
        $KjsJadeBridge = null
    }

    var STATION_ID = 'cmnh:dimensional_ascension_station'
    var JADE_COLOR_ENERGY = 0xFF28A745
    var JADE_COLOR_MANA = 0xFF00B4D8
    var JADE_COLOR_SOURCE = 0xFF9B5DE5

    function fmtNum(n) {
        var v = Math.max(0, Math.floor(Number(n) || 0))
        if (v >= 1000000000) return (v / 1000000000).toFixed(2) + 'B'
        if (v >= 1000000) return (v / 1000000).toFixed(2) + 'M'
        if (v >= 10000) return (v / 1000).toFixed(1) + 'K'
        return String(v)
    }

    function stageDisplayName(stageId) {
        if (stageId === 'outer') return '完整体'
        if (stageId === 'inner') return '内台'
        return '未成型'
    }

    function statusColorCode(phaseId, crafting) {
        if (crafting) return '§b'
        if (phaseId === 'READY' || phaseId === 'OPENING') return '§a'
        if (phaseId === 'IGNITED_LOCKED' || phaseId === 'CHARGING') return '§b'
        if (phaseId === 'CLOSING') return '§e'
        if (phaseId === 'COLLAPSING') return '§c'
        if (phaseId === 'EYE_LOADED') return '§d'
        return '§7'
    }

    function registerAscensionJadeProvider() {
        if (!$KjsJadeBridge || !$AscensionService) return
        $KjsJadeBridge.registerBlock(STATION_ID, function (accessor, builder) {
            var info = $AscensionService.getJadeInfo(accessor.getLevel(), accessor.getPosition())
            if (!info || !info.formed()) {
                var unformedText = info ? String(info.statusText()) : '结构未成型'
                builder.text('§7状态：§c' + unformedText)
                return
            }

            var phaseId = String(info.phaseId())
            var stageStr = stageDisplayName(String(info.stageId()))
            var crafting = Boolean(info.crafting())
            var statusCol = statusColorCode(phaseId, crafting)
            var statusDesc = String(info.statusText())
            if (crafting) {
                var craftRatio = Number(info.craftingRatio())
                var craftPct = Math.max(0, Math.min(100, Math.round(craftRatio * 100)))
                var craftLabel = String(info.craftingLabel() || '')
                statusDesc = craftLabel.length > 0
                    ? ('前坛聚能 ' + craftLabel + ' ' + craftPct + '%')
                    : ('前坛聚能 ' + craftPct + '%')
            }
            var statusLine = '§7状态：' + statusCol + statusDesc + ' §8｜ §7' + stageStr
            var bufSec = -1
            if (typeof info.bufferSeconds === 'function') {
                bufSec = Number(info.bufferSeconds())
            }
            if (bufSec >= 0 && (phaseId === 'READY' || phaseId === 'IGNITED_LOCKED')) {
                var bufCol = bufSec <= 5 ? '§c' : (bufSec <= 10 ? '§e' : '§a')
                statusLine += ' §8｜ §7维持缓冲 ' + bufCol + Number(bufSec).toFixed(1) + 's'
            } else if (phaseId === 'OPENING' || phaseId === 'CLOSING' || phaseId === 'COLLAPSING') {
                var remTicks = Number(info.remainingWindowTicks())
                if (remTicks > 0) {
                    statusLine += ' §8｜ §f' + Math.ceil(remTicks / 20) + 's'
                }
            }
            builder.text(statusLine)

            var targetName = String(info.targetName() || '')
            var minTier = Number(info.minRocketTier())
            if (targetName.length > 0) {
                var targetLine = '§7目标：§f' + targetName
                if (minTier > 0) {
                    targetLine += ' §8｜ §7最低阶位：§e' + minTier + '阶火箭'
                }
                builder.text(targetLine)
                builder.text('§7维持 每分1份航费 · 护盾魔源 I:100 II:1.8K III:4.8K IV:16K')
            }

            var accFe = Number(info.accountFe())
            var reqFe = Number(info.requiredFe())
            var accMana = Number(info.accountMana())
            var reqMana = Number(info.requiredMana())
            var accSource = Number(info.accountSource())
            var reqSource = Number(info.requiredSource())

            builder.bar(
                Number(info.feRatio()),
                JADE_COLOR_ENERGY,
                '电力 ' + fmtNum(accFe) + ' / ' + fmtNum(reqFe) + ' FE'
            )
            builder.bar(
                Number(info.manaRatio()),
                JADE_COLOR_MANA,
                '魔力 ' + fmtNum(accMana) + ' / ' + fmtNum(reqMana) + ' Mana'
            )
            builder.bar(
                Number(info.sourceRatio()),
                JADE_COLOR_SOURCE,
                '魔源 ' + fmtNum(accSource) + ' / ' + fmtNum(reqSource) + ' Source'
            )
        })
    }

    registerAscensionJadeProvider()

    ServerEvents.loaded(function () {
        registerAscensionJadeProvider()
    })

    ServerEvents.recipes(function (event) {
        // 确保在 mbd2_machines.js 顶层清空后重新挂载维度飞升基站 Jade 提供者
        registerAscensionJadeProvider()

        // =====================================================================
        // 1. 4 个首飞基础配方
        // =====================================================================
        if (event.recipes && event.recipes.cmnh && typeof event.recipes.cmnh.starfire_primitive_kiln === 'function') {
            if (Item.exists('ars_nouveau:source_gem')) {
                event.recipes.cmnh.starfire_primitive_kiln()
                    .duration(200)
                    .inputItems('minecraft:amethyst_shard')
                    .inputItems('minecraft:lapis_lazuli')
                    .inputItems('minecraft:coal')
                    .outputItems('ars_nouveau:source_gem')
                    .id('cmnh:kiln/ascension_source_gem')
            }

            if (Item.exists('ad_astra:oil_bucket') && Item.exists('tfmg:coal_coke')) {
                event.recipes.cmnh.starfire_primitive_kiln()
                    .duration(400)
                    .inputItems('4x tfmg:coal_coke')
                    .inputItems('minecraft:bucket')
                    .inputItems('minecraft:coal')
                    .outputItems('ad_astra:oil_bucket')
                    .id('cmnh:kiln/ascension_oil_bucket')
            }
        }

        if (Item.exists(STATION_ID)
            && Item.exists('create:copper_sheet')
            && Item.exists('botania:livingrock')
            && Item.exists('tfmg:steel_casing')
            && Item.exists('ars_nouveau:source_gem')) {
            event.shaped(STATION_ID, [
                'CLC',
                'SXS',
                'GLG'
            ], {
                C: 'create:copper_sheet',
                L: 'botania:livingrock',
                S: 'tfmg:steel_casing',
                X: 'minecraft:compass',
                G: 'ars_nouveau:source_gem'
            }).id('cmnh:crafting/dimensional_ascension_station')
        }

        // 1.1 四阶魔法力场护盾 Plan C 配方
        if (Item.exists('kubejs:magic_field_shield_1')
            && Item.exists('botania:livingrock')
            && Item.exists('ars_nouveau:source_gem')
            && Item.exists('botania:manasteel_ingot')) {
            event.shaped('kubejs:magic_field_shield_1', [
                'LSL',
                'MBM',
                'LSL'
            ], {
                B: '#ad_astra:steel_blocks',
                L: 'botania:livingrock',
                S: 'ars_nouveau:source_gem',
                M: 'botania:manasteel_ingot'
            }).id('cmnh:crafting/magic_field_shield_1')
        }

        if (Platform.isLoaded('ars_nouveau')) {
            var SHIELD_ENCHANTING_SPECS = [
                {
                    id: 'cmnh:enchanting/magic_field_shield_2',
                    output: 'kubejs:magic_field_shield_2',
                    reagentTag: 'ad_astra:desh_blocks',
                    sourceCost: 1000,
                    pedestals: [
                        'botania:manasteel_ingot',
                        'botania:mana_pearl',
                        'ars_nouveau:source_gem_block',
                        'occultism:spirit_attuned_gem',
                        'botania:manasteel_ingot',
                        'botania:mana_pearl',
                        'ars_nouveau:source_gem_block',
                        'occultism:spirit_attuned_gem'
                    ]
                },
                {
                    id: 'cmnh:enchanting/magic_field_shield_3',
                    output: 'kubejs:magic_field_shield_3',
                    reagentTag: 'ad_astra:ostrum_blocks',
                    sourceCost: 3000,
                    pedestals: [
                        'botania:manaweave_cloth',
                        'botania:mana_diamond',
                        'occultism:spirit_attuned_crystal',
                        'neovitae:tabula_robur',
                        'botania:manaweave_cloth',
                        'botania:mana_diamond',
                        'occultism:spirit_attuned_crystal',
                        'neovitae:tabula_robur'
                    ]
                },
                {
                    id: 'cmnh:enchanting/magic_field_shield_4',
                    output: 'kubejs:magic_field_shield_4',
                    reagentTag: 'ad_astra:calorite_blocks',
                    sourceCost: 5000,
                    pedestals: [
                        'botania:mana_diamond_block',
                        'occultism:spirit_attuned_crystal',
                        'neovitae:tabula_animata',
                        'malum:soul_stained_steel_ingot',
                        'botania:mana_diamond_block',
                        'occultism:spirit_attuned_crystal',
                        'neovitae:tabula_animata',
                        'malum:soul_stained_steel_ingot'
                    ]
                }
            ]

            for (var sei = 0; sei < SHIELD_ENCHANTING_SPECS.length; sei++) {
                var se = SHIELD_ENCHANTING_SPECS[sei]
                if (!Item.exists(se.output)) continue
                var pedOk = true
                var pedObjs = []
                for (var pi = 0; pi < se.pedestals.length; pi++) {
                    if (!Item.exists(se.pedestals[pi])) {
                        pedOk = false
                        break
                    }
                    pedObjs.push({ item: se.pedestals[pi] })
                }
                if (!pedOk) continue
                event.custom({
                    type: 'ars_nouveau:enchanting_apparatus',
                    reagent: { tag: se.reagentTag },
                    pedestalItems: pedObjs,
                    keepNbtOfReagent: false,
                    sourceCost: se.sourceCost,
                    result: {
                        id: se.output,
                        count: 1
                    }
                }).id(se.id)
            }
        }

        // 1.2 5 条火箭总装入口（地表 1 阶工作台 + NASA 工作台 1~4 阶，核心槽接入对应魔法力场护盾）
        if (Item.exists('ad_astra:tier_1_rocket')
            && Item.exists('kubejs:magic_field_shield_1')
            && Item.exists('ad_astra:rocket_fin')
            && Item.exists('ad_astra:rocket_nose_cone')
            && Item.exists('ad_astra:steel_tank')
            && Item.exists('ad_astra:steel_block')
            && Item.exists('ad_astra:engine_frame')
            && Item.exists('ad_astra:fan')) {
            event.shaped('ad_astra:tier_1_rocket', [
                'FNF',
                'THT',
                'BEV'
            ], {
                F: 'ad_astra:rocket_fin',
                N: 'ad_astra:rocket_nose_cone',
                T: 'ad_astra:steel_tank',
                H: 'kubejs:magic_field_shield_1',
                B: 'ad_astra:steel_block',
                E: 'ad_astra:engine_frame',
                V: 'ad_astra:fan'
            }).id('cmnh:crafting/ascension_tier_1_rocket')
        }

        if (Platform.isLoaded('ad_astra')) {
            var NASA_ROCKET_TIERS = [
                {
                    tier: 1,
                    id: 'ad_astra:nasa_workbench/tier_1_rocket_from_nasa_workbench',
                    result: 'ad_astra:tier_1_rocket',
                    blockTag: 'ad_astra:steel_blocks',
                    shield: 'kubejs:magic_field_shield_1',
                    tank: 'ad_astra:steel_tank',
                    engine: 'ad_astra:steel_engine'
                },
                {
                    tier: 2,
                    id: 'ad_astra:nasa_workbench/tier_2_rocket_from_nasa_workbench',
                    result: 'ad_astra:tier_2_rocket',
                    blockTag: 'ad_astra:desh_blocks',
                    shield: 'kubejs:magic_field_shield_2',
                    tank: 'ad_astra:desh_tank',
                    engine: 'ad_astra:desh_engine'
                },
                {
                    tier: 3,
                    id: 'ad_astra:nasa_workbench/tier_3_rocket_from_nasa_workbench',
                    result: 'ad_astra:tier_3_rocket',
                    blockTag: 'ad_astra:ostrum_blocks',
                    shield: 'kubejs:magic_field_shield_3',
                    tank: 'ad_astra:ostrum_tank',
                    engine: 'ad_astra:ostrum_engine'
                },
                {
                    tier: 4,
                    id: 'ad_astra:nasa_workbench/tier_4_rocket_from_nasa_workbench',
                    result: 'ad_astra:tier_4_rocket',
                    blockTag: 'ad_astra:calorite_blocks',
                    shield: 'kubejs:magic_field_shield_4',
                    tank: 'ad_astra:calorite_tank',
                    engine: 'ad_astra:calorite_engine'
                }
            ]

            for (var ni = 0; ni < NASA_ROCKET_TIERS.length; ni++) {
                var nr = NASA_ROCKET_TIERS[ni]
                if (!Item.exists(nr.result)
                    || !Item.exists(nr.shield)
                    || !Item.exists(nr.tank)
                    || !Item.exists(nr.engine)
                    || !Item.exists('ad_astra:rocket_nose_cone')
                    || !Item.exists('ad_astra:rocket_fin')) {
                    continue
                }
                event.remove({ id: nr.id })
                event.custom({
                    type: 'ad_astra:nasa_workbench',
                    ingredients: [
                        { item: 'ad_astra:rocket_nose_cone' },
                        { tag: nr.blockTag },
                        { tag: nr.blockTag },
                        { item: nr.shield },
                        { tag: nr.blockTag },
                        { tag: nr.blockTag },
                        { tag: nr.blockTag },
                        { item: 'ad_astra:rocket_fin' },
                        { item: nr.tank },
                        { item: nr.tank },
                        { item: 'ad_astra:rocket_fin' },
                        { item: 'ad_astra:rocket_fin' },
                        { item: nr.engine },
                        { item: 'ad_astra:rocket_fin' }
                    ],
                    result: {
                        count: 1,
                        id: nr.result
                    }
                }).id(nr.id)
            }
        }

        // =====================================================================
        // 2. 原生 MBD2 JEI 配方页（双分类：前坛制眼 + 裂隙航线与血魔法前坛）
        // =====================================================================
        if (!event.recipes || !event.recipes.cmnh) {
            return
        }
        var hasStationRt = typeof event.recipes.cmnh.dimensional_ascension_station === 'function'
        var hasEyeRt = typeof event.recipes.cmnh.dimensional_ascension_eye === 'function'
        if (!hasStationRt && !hasEyeRt) {
            return
        }

        var manaRl = $ResourceLocation.parse('curvy_magic:mana')
        var manaFluid = $BuiltInRegistries.FLUID.containsKey(manaRl) ? $BuiltInRegistries.FLUID.get(manaRl) : null

        function allItemsExist(items) {
            for (var i = 0; i < items.length; i++) {
                if (!Item.exists(items[i])) return false
            }
            return true
        }

        function emitAltarJeiRecipe(recipeBuilderFn, id, centerItem, keepCenter, ringItems, outputItem, outputCount, durationTicks, fePerTick, manaAmt, sourceAmt) {
            if (typeof recipeBuilderFn !== 'function') return
            var checkList = [centerItem, outputItem]
            for (var c = 0; c < ringItems.length; c++) {
                checkList.push(ringItems[c])
            }
            if (!allItemsExist(checkList)) return

            var b = recipeBuilderFn()
                .duration(durationTicks)

            if (keepCenter) {
                b.chance(0.0, function (cb) { cb.inputItems(centerItem) })
            } else {
                b.inputItems(centerItem)
            }

            var mergedIds = []
            var mergedCounts = {}
            for (var i = 0; i < ringItems.length; i++) {
                var itemId = ringItems[i]
                if (mergedCounts[itemId]) {
                    mergedCounts[itemId] += 1
                } else {
                    mergedIds.push(itemId)
                    mergedCounts[itemId] = 1
                }
            }
            for (var m = 0; m < mergedIds.length; m++) {
                var mId = mergedIds[m]
                var mCnt = mergedCounts[mId]
                b.inputItems(mCnt > 1 ? (mCnt + 'x ' + mId) : mId)
            }

            if (fePerTick > 0) {
                b.perTick(function (pb) { pb.inputFE(fePerTick) })
            }
            if (manaAmt > 0 && manaFluid) {
                b.inputFluids($SizedFluidIngredient.of(manaFluid, manaAmt))
            }
            if (sourceAmt > 0) {
                b.inputSource(sourceAmt)
            }

            b.outputItems(outputCount > 1 ? (outputCount + 'x ' + outputItem) : outputItem)
            b.id(id)
        }

        function emitRouteJeiRecipe(id, eyeItem, durationTicks, fePerTick, manaAmt, sourceAmt) {
            if (!hasStationRt || !Item.exists(eyeItem)) return
            var b = event.recipes.cmnh.dimensional_ascension_station()
                .duration(durationTicks)
                .inputItems(eyeItem)

            if (fePerTick > 0) {
                b.perTick(function (pb) { pb.inputFE(fePerTick) })
            }
            if (manaAmt > 0 && manaFluid) {
                b.inputFluids($SizedFluidIngredient.of(manaFluid, manaAmt))
            }
            if (sourceAmt > 0) {
                b.inputSource(sourceAmt)
            }

            b.id(id)
        }

        // 2.1 7 枚维度之眼前坛制眼配方
        var EYE_RECIPES = [
            {
                key: 'the_nether',
                output: 'cmnh:eye_the_nether',
                center: 'minecraft:obsidian',
                keepCenter: false,
                ring: [
                    'minecraft:coal_block',
                    'minecraft:redstone_block',
                    'create:copper_sheet',
                    'botania:manasteel_ingot',
                    'ars_nouveau:source_gem',
                    'botania:manasteel_ingot',
                    'create:copper_sheet',
                    'minecraft:redstone_block'
                ]
            },
            {
                key: 'the_end',
                output: 'cmnh:eye_the_end',
                center: 'minecraft:ender_eye',
                keepCenter: false,
                ring: [
                    'minecraft:blaze_rod',
                    'minecraft:obsidian',
                    'minecraft:ender_pearl',
                    'minecraft:glowstone',
                    'minecraft:diamond',
                    'minecraft:glowstone',
                    'minecraft:ender_pearl',
                    'minecraft:obsidian'
                ]
            },
            {
                key: 'moon',
                output: 'cmnh:eye_moon',
                center: 'ad_astra:nasa_workbench',
                keepCenter: true,
                ring: [
                    'kubejs:lunar_coordinates',
                    'create:copper_sheet',
                    'kubejs:ribbed_aluminum_skin',
                    'minecraft:amethyst_shard',
                    'ad_astra:steel_engine',
                    'minecraft:amethyst_shard',
                    'kubejs:ribbed_aluminum_skin',
                    'create:copper_sheet'
                ]
            },
            {
                key: 'mars',
                output: 'cmnh:eye_mars',
                center: 'ad_astra:desh_ingot',
                keepCenter: false,
                ring: [
                    'ad_astra:moon_cobblestone',
                    'ad_astra:desh_plate',
                    'minecraft:redstone_block',
                    'minecraft:gold_ingot',
                    'minecraft:compass',
                    'minecraft:gold_ingot',
                    'minecraft:redstone_block',
                    'ad_astra:desh_plate'
                ]
            },
            {
                key: 'venus',
                output: 'cmnh:eye_venus',
                center: 'ad_astra:ostrum_ingot',
                keepCenter: false,
                ring: [
                    'kubejs:stellar_navigation_wafer',
                    'ad_astra:ostrum_plate',
                    'ad_astra:mars_cobblestone',
                    'minecraft:gold_ingot',
                    'minecraft:blaze_rod',
                    'minecraft:gold_ingot',
                    'ad_astra:mars_cobblestone',
                    'ad_astra:ostrum_plate'
                ]
            },
            {
                key: 'mercury',
                output: 'cmnh:eye_mercury',
                center: 'ad_astra:ostrum_ingot',
                keepCenter: false,
                ring: [
                    'kubejs:stellar_navigation_wafer',
                    'ad_astra:ostrum_plate',
                    'ad_astra:moon_cobblestone',
                    'minecraft:amethyst_shard',
                    'minecraft:spyglass',
                    'minecraft:amethyst_shard',
                    'ad_astra:moon_cobblestone',
                    'ad_astra:ostrum_plate'
                ]
            },
            {
                key: 'glacio',
                output: 'cmnh:eye_glacio',
                center: 'ad_astra:calorite_ingot',
                keepCenter: false,
                ring: [
                    'kubejs:thermal_engine_liner',
                    'ad_astra:calorite_plate',
                    'minecraft:blue_ice',
                    'ad_astra:ostrum_ingot',
                    'kubejs:stellar_navigation_wafer',
                    'ad_astra:ostrum_ingot',
                    'minecraft:blue_ice',
                    'ad_astra:calorite_plate'
                ]
            }
        ]

        var eyeBuilder = hasEyeRt
            ? function () { return event.recipes.cmnh.dimensional_ascension_eye() }
            : (hasStationRt ? function () { return event.recipes.cmnh.dimensional_ascension_station() } : null)
        var stationBuilder = hasStationRt
            ? function () { return event.recipes.cmnh.dimensional_ascension_station() }
            : null

        for (var ei = 0; ei < EYE_RECIPES.length; ei++) {
            var er = EYE_RECIPES[ei]
            emitAltarJeiRecipe(
                eyeBuilder,
                'cmnh:ascension_jei/eye_' + er.key,
                er.center,
                er.keepCenter,
                er.ring,
                er.output,
                1,
                100,
                0,
                0,
                0
            )
        }

        // 2.2 2 条血魔法前坛保底配方（写入 cmnh:dimensional_ascension_station）
        if (Platform.isLoaded('neovitae')) {
            emitAltarJeiRecipe(
                stationBuilder,
                'cmnh:ascension_jei/bm_weak_tau',
                'neovitae:ritual_diviner_tenebrae',
                true,
                [
                    'minecraft:wheat_seeds',
                    'minecraft:gold_ingot',
                    'neovitae:tabula_spiritus',
                    'minecraft:soul_sand',
                    'minecraft:wheat_seeds',
                    'minecraft:gold_ingot',
                    'neovitae:tabula_spiritus',
                    'minecraft:soul_sand'
                ],
                'neovitae:weak_tau',
                1,
                200,
                200,
                12000,
                1000
            )

            emitAltarJeiRecipe(
                stationBuilder,
                'cmnh:ascension_jei/bm_raw_demonite',
                'neovitae:blood_orb_master',
                true,
                [
                    'neovitae:strong_tau',
                    'minecraft:raw_iron',
                    'minecraft:obsidian',
                    'minecraft:blaze_powder',
                    'neovitae:strong_tau',
                    'minecraft:raw_iron',
                    'minecraft:obsidian',
                    'minecraft:blaze_powder'
                ],
                'neovitae:raw_demonite',
                2,
                400,
                600,
                50000,
                4000
            )
        }

        // 2.3 7 条地表航线三能展示配方（200 刻 perTick 拆分，防止大数值溢出）
        var ROUTE_SPECS = [
            { key: 'the_nether', eye: 'cmnh:eye_the_nether', duration: 200, fePerTick: 200, mana: 12000, source: 1000 },
            { key: 'the_end', eye: 'cmnh:eye_the_end', duration: 200, fePerTick: 1200, mana: 50000, source: 4000 },
            { key: 'moon', eye: 'cmnh:eye_moon', duration: 200, fePerTick: 4096, mana: 80000, source: 8000 },
            { key: 'mars', eye: 'cmnh:eye_mars', duration: 200, fePerTick: 16384, mana: 240000, source: 18000 },
            { key: 'venus', eye: 'cmnh:eye_venus', duration: 200, fePerTick: 64000, mana: 600000, source: 48000 },
            { key: 'mercury', eye: 'cmnh:eye_mercury', duration: 200, fePerTick: 64000, mana: 600000, source: 48000 },
            { key: 'glacio', eye: 'cmnh:eye_glacio', duration: 200, fePerTick: 256000, mana: 1800000, source: 160000 }
        ]

        for (var ri = 0; ri < ROUTE_SPECS.length; ri++) {
            var rs = ROUTE_SPECS[ri]
            emitRouteJeiRecipe(
                'cmnh:ascension_jei/route_' + rs.key,
                rs.eye,
                rs.duration,
                rs.fePerTick,
                rs.mana,
                rs.source
            )
        }
    })
})()
