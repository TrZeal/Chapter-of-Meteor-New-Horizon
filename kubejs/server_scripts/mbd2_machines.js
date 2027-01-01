// MBD2 全量多方块运行逻辑、三层能源条实时绑定、实景基座仪式引擎、防跳关与全部配方
// 涵盖：
//   1. 小型星穹温室 (cmnh:starlight_greenhouse)：三层条实时 UI (魔源条-魔力条-电力条) + 铜灯亮灭/氧化停机 + 耕土阶位倍率 + 全作物配方
//   2. 星穹魔力输入仓 (cmnh:mana_input_hatch)：自制魔力输入机器（直连魔力发射器与弯曲魔力管道，无需放魔力池）
//   3. 星穹注魔祭坛 (cmnh:starlight_infusion_altar)：中心+8座注魔基座实景摆料仪式 + 魔源仓(1,000) + 星穹魔力输入仓(10,000)
//   4. 星穹觉醒祭坛 (cmnh:starlight_awakening_altar)：中心+4觉醒基座+4精华容器实景仪式 + 魔源仓(4,000) + 星穹魔力输入仓(50,000) + 附魔/模块继承
//   5. 合成链：炼狱工作台(5×5) → 星穹祭坛半成品 → 奥瑞科技装配器无序装配 → 双祭坛控制器

(function () {
    var $ConcurrentHashMap = Java.loadClass('java.util.concurrent.ConcurrentHashMap')
    var $ArrayList = Java.loadClass('java.util.ArrayList')
    var $AtomicInteger = Java.loadClass('java.util.concurrent.atomic.AtomicInteger')
    var $Boolean = Java.loadClass('java.lang.Boolean')
    var $Integer = Java.loadClass('java.lang.Integer')
    var $Double = Java.loadClass('java.lang.Double')
    var $BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var $Direction = Java.loadClass('net.minecraft.core.Direction')
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var $Block = Java.loadClass('net.minecraft.world.level.block.Block')
    var $BlockStateProps = Java.loadClass('net.minecraft.world.level.block.state.properties.BlockStateProperties')
    var $ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
    var $Ingredient = Java.loadClass('net.minecraft.world.item.crafting.Ingredient')
    var $CraftingInput = Java.loadClass('net.minecraft.world.item.crafting.CraftingInput')
    var $ParticleTypes = Java.loadClass('net.minecraft.core.particles.ParticleTypes')
    var $ItemParticleOption = Java.loadClass('net.minecraft.core.particles.ItemParticleOption')
    var $SoundEvents = Java.loadClass('net.minecraft.sounds.SoundEvents')
    var $SoundSource = Java.loadClass('net.minecraft.sounds.SoundSource')
    var $InteractionHand = Java.loadClass('net.minecraft.world.InteractionHand')
    var $AABB = Java.loadClass('net.minecraft.world.phys.AABB')
    var $ServerPlayer = Java.loadClass('net.minecraft.server.level.ServerPlayer')
    var $Component = Java.loadClass('net.minecraft.network.chat.Component')
    var $CompoundTag = Java.loadClass('net.minecraft.nbt.CompoundTag')
    var $NonNullList = Java.loadClass('net.minecraft.core.NonNullList')
    var $SizedIngredient = Java.loadClass('net.neoforged.neoforge.common.crafting.SizedIngredient')
    var $SizedFluidIngredient = Java.loadClass('net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient')
    var $Fluids = Java.loadClass('net.minecraft.world.level.material.Fluids')
    var $FluidStack = Java.loadClass('net.neoforged.neoforge.fluids.FluidStack')
    var $FluidAction = Java.loadClass('net.neoforged.neoforge.fluids.capability.IFluidHandler$FluidAction')

    var $IO = Java.loadClass('com.lowdragmc.mbd2.api.capability.recipe.IO')
    var $Content = Java.loadClass('com.lowdragmc.mbd2.api.recipe.content.Content')
    var $ContentModifier = Java.loadClass('com.lowdragmc.mbd2.api.recipe.content.ContentModifier')
    var $BlockCondition = Java.loadClass('com.lowdragmc.mbd2.common.recipe.BlockCondition')
    var $MachineLevelCondition = Java.loadClass('com.lowdragmc.mbd2.common.recipe.MachineLevelCondition')
    var $FERecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ForgeEnergyRecipeCapability')
    var $ItemRecipeCap = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability')
    var $IMachineBE = Java.loadClass('com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity')
    var $IMachine = Java.loadClass('com.lowdragmc.mbd2.api.machine.IMachine')
    var $MBDMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.MBDMachine')
    var $MBDMultiblockMachine = Java.loadClass('com.lowdragmc.mbd2.common.machine.MBDMultiblockMachine')
    var $SourceTrait = Java.loadClass('com.lowdragmc.mbd2.integration.arsnouveau.trait.SourceStorageCapabilityTrait')
    var $FluidTrait = Java.loadClass('com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait')
    var $FETrait = Java.loadClass('com.lowdragmc.mbd2.common.trait.forgeenergy.ForgeEnergyCapabilityTrait')
    var $ItemTrait = Java.loadClass('com.lowdragmc.mbd2.common.trait.item.ItemSlotCapabilityTrait')

    var $ProgressBar = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar')
    var $Label = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.Label')
    var $ItemSlot = Java.loadClass('com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot')
    var $DataBindingBuilder = Java.loadClass('com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder')
    var $SupplierDataSource = Java.loadClass('com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource')
    var $Float = Java.loadClass('java.lang.Float')

    var $CropRegistry = Java.loadClass('com.blakebr0.mysticalagriculture.registry.CropRegistry')
    var $ModRecipeTypes = Java.loadClass('com.blakebr0.mysticalagriculture.init.ModRecipeTypes')
    var $InfusionPedestalBE = Java.loadClass('com.blakebr0.mysticalagriculture.tileentity.InfusionPedestalTileEntity')
    var $AwakeningPedestalBE = Java.loadClass('com.blakebr0.mysticalagriculture.tileentity.AwakeningPedestalTileEntity')
    var $EssenceVesselBE = Java.loadClass('com.blakebr0.mysticalagriculture.tileentity.EssenceVesselTileEntity')
    var $AltarJadeBridge = null
    var $KjsJadeBridge = null
    var $HatchSideConfigManager = null
    var $NailongControllerManager = null
    var $GreenhousePlantingManager = null
    try {
        $AltarJadeBridge = Java.loadClass('com.cmnh.curvymagic.jade.AltarJadeBridge')
    } catch (e) {
        $AltarJadeBridge = null
    }
    try {
        $KjsJadeBridge = Java.loadClass('com.cmnh.curvymagic.jade.KjsJadeBridge')
    } catch (e) {
        $KjsJadeBridge = null
    }
    try {
        $HatchSideConfigManager = Java.loadClass('com.cmnh.curvymagic.sideconfig.HatchSideConfigManager')
    } catch (e) {
        $HatchSideConfigManager = null
    }
    try {
        $NailongControllerManager = Java.loadClass('com.cmnh.curvymagic.nailong.NailongControllerManager')
    } catch (e) {
        $NailongControllerManager = null
    }
    try {
        $GreenhousePlantingManager = Java.loadClass('com.cmnh.curvymagic.bridge.GreenhousePlantingManager')
    } catch (e) {
        $GreenhousePlantingManager = null
    }

    function rl(str) {
        return $ResourceLocation.parse(str)
    }

    function getBlock(id) {
        return $BuiltInRegistries.BLOCK.get(rl(id))
    }

    function blockList(ids) {
        var list = new $ArrayList()
        for (var i = 0; i < ids.length; i++) {
            list.add(getBlock(ids[i]))
        }
        return list
    }

    function fmtNum(n) {
        var v = Math.max(0, Math.floor(Number(n) || 0))
        if (v >= 1000000000) return (v / 1000000000).toFixed(2) + 'G'
        if (v >= 1000000) return (v / 1000000).toFixed(2) + 'M'
        if (v >= 10000) return (v / 1000).toFixed(1) + 'K'
        return String(v)
    }

    function readFluidFromTrait(trait, expectedFluidId) {
        if (!(trait instanceof $FluidTrait) || !trait.storages || trait.storages.length === 0) {
            return { cur: 0, max: 0 }
        }
        var st = trait.storages[0]
        var fs = st.getFluid()
        var cur = 0
        if (fs && !fs.isEmpty()) {
            var fid = String($BuiltInRegistries.FLUID.getKey(fs.getFluid()))
            if (!expectedFluidId || fid === expectedFluidId) {
                cur = Number(fs.getAmount())
            }
        }
        return { cur: cur, max: Number(st.getCapacity()) }
    }

    function readManaFromTrait(trait) {
        return readFluidFromTrait(trait, 'curvy_magic:mana')
    }

    function readWaterFromTrait(trait) {
        return readFluidFromTrait(trait, 'minecraft:water')
    }

    function readFluidHatch(machine) {
        try {
            if (!machine) return { cur: 0, max: 32000, label: '水源' }
            var ft = machine.getTraitByName('fluid_in')
            if (!(ft instanceof $FluidTrait) || !ft.storages || ft.storages.length === 0) {
                return { cur: 0, max: 32000, label: '水源' }
            }
            var tank = ft.storages[0]
            var max = Math.max(1, Number(tank.getCapacity()))
            var fs = tank.getFluid()
            if (!fs || fs.isEmpty()) {
                return { cur: 0, max: max, label: '水源' }
            }
            var cur = Math.max(0, Number(fs.getAmount()))
            var lbl = fs.getFluid() === $Fluids.WATER ? '水源' : String(fs.getHoverName().getString())
            return { cur: cur, max: max, label: lbl }
        } catch (err) {
            return { cur: 0, max: 32000, label: '水源' }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 一、小型星穹温室：三层能源条实时 UI + 耕土阶位倍率 + 顶部全新铜灯机制
    // ═══════════════════════════════════════════════════════════════
    var SOIL_TIERS = {
        'minecraft:farmland':                            { tier: 0 },
        'mysticalagriculture:inferium_farmland':         { tier: 1 },
        'mysticalagriculture:prudentium_farmland':       { tier: 2 },
        'mysticalagriculture:tertium_farmland':          { tier: 3 },
        'mysticalagriculture:imperium_farmland':         { tier: 4 },
        'mysticalagriculture:supremium_farmland':        { tier: 5 },
        'mysticalagradditions:insanium_farmland':        { tier: 6 }
    }

    // 基于 30s (600t) 基准周期的 0~6 级阶差效率表（耕地阶位 - 种子阶位 + 1；基础产出翻倍）
    var EFFICIENCY_LEVELS = [
        { level: 0, speed: 1.0, dur: 1.0,       out: 1.0, fe: 1.00 }, // 30.0s (600t)
        { level: 1, speed: 1.2, dur: 5.0 / 6.0, out: 1.0, fe: 1.25 }, // 25.0s (500t)
        { level: 2, speed: 1.5, dur: 2.0 / 3.0, out: 1.0, fe: 1.50 }, // 20.0s (400t)
        { level: 3, speed: 2.0, dur: 0.5,       out: 1.0, fe: 2.00 }, // 15.0s (300t)
        { level: 4, speed: 3.0, dur: 1.0 / 3.0, out: 1.0, fe: 3.00 }, // 10.0s (200t)
        { level: 5, speed: 4.0, dur: 0.25,      out: 1.0, fe: 4.00 }, // 7.5s (150t)
        { level: 6, speed: 6.0, dur: 1.0 / 6.0, out: 1.0, fe: 6.00 }  // 5.0s (100t)
    ]

    var SOIL_LABELS = [
        'T0 普通耕地',
        'T1 下级耕地',
        'T2 初级耕地',
        'T3 中级耕地',
        'T4 高级耕地',
        'T5 终极耕地',
        'T6 究极耕地'
    ]

    var GREENHOUSE_RECIPE_SEED_TIER = {}

    function buildFullInteriorSoilOffsets(radius) {
        var half = radius - 1
        var list = []
        for (var dz = -half; dz <= half; dz++) {
            for (var dx = -half; dx <= half; dx++) {
                list.push([dx, dz])
            }
        }
        return list
    }

    var GREENHOUSE_IDS = [
        'cmnh:starlight_greenhouse',
        'cmnh:medium_starlight_greenhouse',
        'cmnh:large_starlight_greenhouse'
    ]

    var GREENHOUSE_SPECS = {
        'cmnh:starlight_greenhouse': {
            ghTier: 1,
            radius: 3,
            soilOffsets: buildFullInteriorSoilOffsets(3)
        },
        'cmnh:medium_starlight_greenhouse': {
            ghTier: 2,
            radius: 4,
            soilOffsets: buildFullInteriorSoilOffsets(4)
        },
        'cmnh:large_starlight_greenhouse': {
            ghTier: 3,
            radius: 5,
            soilOffsets: buildFullInteriorSoilOffsets(5)
        }
    }

    function getGreenhouseSpec(machine) {
        try {
            if (machine && machine.getDefinition && machine.getDefinition().id) {
                var id = String(machine.getDefinition().id())
                if (GREENHOUSE_SPECS[id]) return GREENHOUSE_SPECS[id]
            }
        } catch (err) {
            // fallback
        }
        return GREENHOUSE_SPECS['cmnh:starlight_greenhouse']
    }

    function recipeTierGroup(seedTier) {
        if (seedTier <= 2) return 1
        if (seedTier <= 4) return 2
        return 3
    }

    function computeGreenhouseMaxParallel(ghTier, seedTier) {
        return Math.max(1, ghTier - recipeTierGroup(seedTier) + 1)
    }

    function computeGreenhouseEffLevel(soilTier, seedTier) {
        if (soilTier <= 0) return 0
        var effSeedTier = Math.max(1, seedTier)
        return Math.max(1, Math.min(6, soilTier - effSeedTier + 1))
    }

    function extractRecipeSeedTier(recipe) {
        if (!recipe) return 0
        var rid = recipe.id ? String(recipe.id) : ''
        if (rid && GREENHOUSE_RECIPE_SEED_TIER[rid] !== undefined) {
            return GREENHOUSE_RECIPE_SEED_TIER[rid]
        }
        var minTier = 99
        try {
            var conds = recipe.conditions
            if (conds && !conds.isEmpty()) {
                for (var i = 0; i < conds.size(); i++) {
                    var cond = conds.get(i)
                    if (!(cond instanceof $BlockCondition)) continue
                    if (typeof cond.getMaxCount === 'function' && Number(cond.getMaxCount()) <= 0) continue
                    var blocks = cond.getBlocks()
                    if (!blocks || blocks.length === 0) continue
                    for (var j = 0; j < blocks.length; j++) {
                        var bid = String($BuiltInRegistries.BLOCK.getKey(blocks[j]))
                        var info = SOIL_TIERS[bid]
                        if (info && info.tier < minTier) {
                            minTier = info.tier
                        }
                    }
                }
            }
        } catch (err) {
            // ignore
        }
        var resolved = (minTier >= 0 && minTier <= 6) ? minTier : 0
        if (rid) {
            GREENHOUSE_RECIPE_SEED_TIER[rid] = resolved
        }
        return resolved
    }

    function readRecipeActiveParallel(recipe) {
        try {
            if (recipe && recipe.data && recipe.data.contains('cmnh_parallel')) {
                return Math.max(1, Number(recipe.data.getInt('cmnh_parallel')))
            }
        } catch (err) {
            // ignore
        }
        return 1
    }

    // BlockPos.relative(Direction, int) is ambiguous with relative(Direction.Axis, int)
    // when called from Rhino with a JS number; step one block at a time instead.
    function stepPos(pos, direction, steps) {
        var dir = steps < 0 ? direction.getOpposite() : direction
        var count = Math.abs(steps)
        var result = pos
        for (var i = 0; i < count; i++) result = result.relative(dir)
        return result
    }

    function getGreenhouseBaseCenter(machine) {
        var spec = getGreenhouseSpec(machine)
        var front = machine.getFrontFacing().orElse($Direction.NORTH)
        return stepPos(machine.getPos(), front.getOpposite(), spec.radius).below(1)
    }

    function readGreenhouseSoilTier(machine) {
        var level = machine.getLevel()
        if (!level) return SOIL_TIERS['minecraft:farmland']
        var spec = getGreenhouseSpec(machine)
        var baseCenter = getGreenhouseBaseCenter(machine)
        var offsets = spec.soilOffsets
        var lowest = null
        for (var i = 0; i < offsets.length; i++) {
            var o = offsets[i]
            var p = new $BlockPos(baseCenter.getX() + o[0], baseCenter.getY(), baseCenter.getZ() + o[1])
            var bid = String($BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()))
            var info = SOIL_TIERS[bid]
            if (!info) return SOIL_TIERS['minecraft:farmland']
            if (lowest === null || info.tier < lowest.tier) {
                lowest = info
            }
        }
        return lowest || SOIL_TIERS['minecraft:farmland']
    }

    var BULB_STAGES = {
        'minecraft:copper_bulb':           { stage: 0, durMult: 1,  invalid: false },
        'minecraft:exposed_copper_bulb':   { stage: 1, durMult: 2,  invalid: false },
        'minecraft:weathered_copper_bulb': { stage: 2, durMult: 5,  invalid: false },
        'minecraft:oxidized_copper_bulb':  { stage: 3, durMult: 10, invalid: false }
    }
    var BULB_INVALID = { stage: 4, durMult: 10, invalid: true }
    var BULB_STAGE_LABELS = [
        '§a铜灯崭新',
        '§e铜灯斑驳',
        '§6铜灯锈蚀',
        '§c铜灯氧化',
        '§4铜灯异常'
    ]

    function readGreenhouseBulbInfo(machine) {
        var level = machine.getLevel()
        if (!level) return BULB_INVALID
        var spec = getGreenhouseSpec(machine)
        var bulbPos = getGreenhouseBaseCenter(machine).above(spec.radius)
        if (!level.isLoaded(bulbPos)) return BULB_INVALID
        var bid = String($BuiltInRegistries.BLOCK.getKey(level.getBlockState(bulbPos).getBlock()))
        return BULB_STAGES[bid] || BULB_INVALID
    }

    function sumGreenhouseParts(machine, kind) {
        var cur = 0
        var max = 0
        try {
            var parts = machine.getParts()
            if (!parts) return { cur: 0, max: 0 }
            for (var i = 0; i < parts.size(); i++) {
                var p = parts.get(i)
                if (!(p instanceof $MBDMachine)) continue
                if (kind === 'source') {
                    var st = p.getTraitByName('source_in')
                    if (st instanceof $SourceTrait) {
                        cur += Number(st.storage.getSource())
                        max += Number(st.storage.getSourceCapacity())
                    }
                } else if (kind === 'mana') {
                    var mt = p.getTraitByName('mana_in')
                    if (mt instanceof $FluidTrait) {
                        var mInfo = readManaFromTrait(mt)
                        cur += mInfo.cur
                        max += mInfo.max
                    }
                } else if (kind === 'energy') {
                    var et = p.getTraitByName('energy_in')
                    if (et instanceof $FETrait) {
                        cur += Number(et.storage.getEnergyStored())
                        max += Number(et.storage.getMaxEnergyStored())
                    }
                } else if (kind === 'water') {
                    var wt = p.getTraitByName('fluid_in')
                    if (wt instanceof $FluidTrait) {
                        var wInfo = readWaterFromTrait(wt)
                        cur += wInfo.cur
                        max += wInfo.max
                    }
                }
            }
        } catch (err) {
            // ignore transient unload
        }
        return { cur: cur, max: max }
    }

    function bindLabelText(label, supplier) {
        label.bindDataSource($SupplierDataSource.of(supplier))
    }

    function bindResourceBar(ui, barId, labelId, colorCode, labelPrefix, unit, readerFn) {
        ui.selectId(barId, $ProgressBar).forEach(function (bar) {
            bar.bind($DataBindingBuilder.floatValS2C(function () {
                var v = readerFn()
                // Rhino numeric arithmetic returns Double; LDLib2's float codec requires java.lang.Float.
                return $Float.valueOf(v.max > 0 ? Math.min(1.0, v.cur / v.max) : 0.0)
            }).build())
        })

        ui.selectId(labelId, $Label).forEach(function (lbl) {
            // LDLib2's double codec checks for java.lang.Double at the primitive boundary.
            // Use an explicit Java Double for both numeric syncs and plain JS holders.
            var refs = { cur: $Double.valueOf(0), max: $Double.valueOf(0) }
            var curSync = $DataBindingBuilder.doubleValS2C(function () {
                return $Double.valueOf(Math.max(0.0, Number(readerFn().cur)))
            }).remoteSetter(function (val) { refs.cur = val }).build()
            var maxSync = $DataBindingBuilder.doubleValS2C(function () {
                return $Double.valueOf(Math.max(0.0, Number(readerFn().max)))
            }).remoteSetter(function (val) { refs.max = val }).build()

            lbl.addSyncValue(curSync.getSyncValue())
            lbl.addSyncValue(maxSync.getSyncValue())

            bindLabelText(lbl, function () {
                return $Component.literal(colorCode + labelPrefix + ' §f' + fmtNum(Number(refs.cur)) + ' §7/ ' + fmtNum(Number(refs.max)) + ' ' + unit)
            })
        })
    }

    function findActiveGreenhouseLogic(machine) {
        try {
            var logics = machine.getRecipeLogics()
            if (!logics) return null
            for (var i = 0; i < logics.size(); i++) {
                var lg = logics.get(i)
                if (lg && lg.isWorking() && lg.getLastRecipe() != null) return lg
            }
            for (var j = 0; j < logics.size(); j++) {
                var lg2 = logics.get(j)
                if (lg2 && lg2.getLastRecipe() != null) return lg2
            }
        } catch (err) {
            // ignore
        }
        return null
    }

    function readActiveRecipeStack(machine, isOutput) {
        try {
            if ($GreenhousePlantingManager) {
                var st = $GreenhousePlantingManager.getStatus(machine)
                if (!st || Number(st.activeTiles()) <= 0) return $ItemStack.EMPTY
                return isOutput ? st.demoOutput() : st.demoSeed()
            }
        } catch (err) {
            // fallback
        }
        return $ItemStack.EMPTY
    }

    function readGreenhouseSoilRange(machine) {
        try {
            if ($GreenhousePlantingManager) {
                var st = $GreenhousePlantingManager.getStatus(machine)
                if (st && (Number(st.activeTiles()) > 0 || Number(st.maxSoilTier()) > 0)) {
                    return {
                        minTier: Math.max(0, Math.min(6, Number(st.minSoilTier()))),
                        maxTier: Math.max(0, Math.min(6, Number(st.maxSoilTier())))
                    }
                }
            }
        } catch (err) {
            // fallback to direct world scan
        }
        var level = machine.getLevel()
        if (!level) return { minTier: 0, maxTier: 0 }
        var spec = getGreenhouseSpec(machine)
        var baseCenter = getGreenhouseBaseCenter(machine)
        var offsets = spec.soilOffsets
        var lowest = 99
        var highest = 0
        for (var i = 0; i < offsets.length; i++) {
            var o = offsets[i]
            var p = new $BlockPos(baseCenter.getX() + o[0], baseCenter.getY(), baseCenter.getZ() + o[1])
            var bid = String($BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()))
            var info = SOIL_TIERS[bid]
            var t = info ? info.tier : 0
            if (t < lowest) lowest = t
            if (t > highest) highest = t
        }
        if (lowest > 6) lowest = 0
        return {
            minTier: Math.max(0, Math.min(6, lowest)),
            maxTier: Math.max(0, Math.min(6, highest))
        }
    }

    function readGreenhouseActiveEffRange(machine) {
        var res = {
            active: 0,
            bestPct: 0,
            activeEff: 0,
            minEff: -1,
            maxEff: -1,
            activePar: 1,
            maxPar: 1,
            fePerTick: 0,
            sourcePerSec: 0,
            manaPerSec: 0,
            waterMbPerSec: 0
        }
        try {
            if ($GreenhousePlantingManager) {
                var st = $GreenhousePlantingManager.getStatus(machine)
                if (st && Number(st.activeTiles()) > 0) {
                    res.active = Number(st.activeTiles())
                    res.bestPct = Number(st.bestPct())
                    res.minEff = Number(st.minEff())
                    res.maxEff = Number(st.maxEff())
                    res.activeEff = res.maxEff
                    res.activePar = Number(st.totalParallel())
                    res.maxPar = res.activePar
                    res.fePerTick = Number(st.fePerTick())
                    res.sourcePerSec = Number(st.sourcePerSec())
                    res.manaPerSec = Number(st.manaPerSec())
                    res.waterMbPerSec = Number(st.waterMbPerSec())
                }
            }
        } catch (err) {
            // ignore
        }
        return res
    }

    var SOIL_UI_SHORT_LABELS = [
        'T0 普通',
        'T1 下级',
        'T2 初级',
        'T3 中级',
        'T4 高级',
        'T5 终极',
        'T6 究极'
    ]

    function formatGreenhouseSoilBadge(soilRange, shortMode) {
        if (soilRange.minTier === soilRange.maxTier) {
            return shortMode ? SOIL_UI_SHORT_LABELS[soilRange.minTier] : SOIL_LABELS[soilRange.minTier]
        }
        return shortMode
            ? ('T' + soilRange.minTier + '~T' + soilRange.maxTier + ' 混铺')
            : ('T' + soilRange.minTier + '~T' + soilRange.maxTier + ' 混铺耕地')
    }

    function fmtRate(n) {
        var v = Number(n) || 0
        if (v <= 0) return '0'
        if (v >= 1000000) return (v / 1000000.0).toFixed(2).replace(/\.?0+$/, '') + 'M'
        if (v >= 1000) return (v / 1000.0).toFixed(1).replace(/\.0$/, '') + 'K'
        if (v >= 10) return String(Math.round(v))
        return v.toFixed(1).replace(/\.0$/, '')
    }

    function formatGreenhouseDemoText(machine) {
        var info = readGreenhouseActiveEffRange(machine)
        if (info.active <= 0) return '§7待机'
        if (info.maxPar > 1) {
            return '§a' + info.bestPct + '% §7| §d×' + info.maxPar
        }
        return '§a' + info.bestPct + '%'
    }

    function formatGreenhouseStatusText(machine) {
        var soilRange = readGreenhouseSoilRange(machine)
        var bulb = Math.max(0, Math.min(4, readGreenhouseBulbInfo(machine).stage))
        var info = readGreenhouseActiveEffRange(machine)
        if (info.active <= 0) {
            return '§b' + formatGreenhouseSoilBadge(soilRange, false) + ' §7| ' + BULB_STAGE_LABELS[bulb]
        }
        var effStr
        if (info.minEff <= 0 && info.maxEff <= 0) {
            effStr = '§7基准'
        } else if (info.minEff === info.maxEff) {
            effStr = '§eLv.' + info.minEff
        } else {
            effStr = '§eLv.' + Math.max(0, info.minEff) + '~' + Math.max(0, info.maxEff)
        }
        return '§b' + formatGreenhouseSoilBadge(soilRange, true) + ' §7| ' + effStr + ' §7| ' + BULB_STAGE_LABELS[bulb]
    }

    function bindGreenhouseControllerBar(ui, barId, labelId, colorCode, labelPrefix, unit, rateSuffix, readerFn, rateFn) {
        ui.selectId(barId, $ProgressBar).forEach(function (bar) {
            bar.bind($DataBindingBuilder.floatValS2C(function () {
                var v = readerFn()
                return $Float.valueOf(v.max > 0 ? Math.min(1.0, v.cur / v.max) : 0.0)
            }).build())
        })

        ui.selectId(labelId, $Label).forEach(function (lbl) {
            var refs = { text: colorCode + labelPrefix + ' §f0 §7/ 0 ' + unit }
            var strSync = $DataBindingBuilder.stringS2C(function () {
                var v = readerFn()
                var r = Number(rateFn()) || 0
                var base = colorCode + labelPrefix + ' §f' + fmtNum(v.cur) + ' §7/ ' + fmtNum(v.max)
                if (r > 0) {
                    return base + ' §8· ' + colorCode + '-' + fmtRate(r) + rateSuffix
                }
                return base + ' ' + unit
            }).remoteSetter(function (val) {
                if (val !== null && val !== undefined) refs.text = String(val)
            }).build()

            lbl.addSyncValue(strSync.getSyncValue())
            bindLabelText(lbl, function () {
                return $Component.literal(refs.text)
            })
        })
    }

    // 统一绑定小 / 中 / 大三座星穹温室控制器 UI 的配方演示区 + 四层细条（含主控实时汇总消耗速率）+ 耕土/效率/铜灯状态
    function bindGreenhouseUIEvent(ghMachineId) {
        MBDMachineEvents.onUI(ghMachineId, function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return

                ui.selectId('demo_in', $ItemSlot).forEach(function (slot) {
                    slot.bind($DataBindingBuilder.itemStackS2C(
                        function () { return readActiveRecipeStack(machine, false) }
                    ).build())
                })
                ui.selectId('demo_out', $ItemSlot).forEach(function (slot) {
                    slot.bind($DataBindingBuilder.itemStackS2C(
                        function () { return readActiveRecipeStack(machine, true) }
                    ).build())
                })
                ui.selectId('demo_info', $Label).forEach(function (lbl) {
                    var refs = { text: '§7待机中' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        return formatGreenhouseDemoText(machine)
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })

                bindGreenhouseControllerBar(ui, 'bar_source', 'lbl_source', '§d', '魔源', 'Source', '/s',
                    function () { return sumGreenhouseParts(machine, 'source') },
                    function () { return readGreenhouseActiveEffRange(machine).sourcePerSec }
                )
                bindGreenhouseControllerBar(ui, 'bar_mana', 'lbl_mana', '§b', '魔力', 'Mana', '/s',
                    function () { return sumGreenhouseParts(machine, 'mana') },
                    function () { return readGreenhouseActiveEffRange(machine).manaPerSec }
                )
                bindGreenhouseControllerBar(ui, 'bar_energy', 'lbl_energy', '§a', '电力', 'FE', '/t',
                    function () { return sumGreenhouseParts(machine, 'energy') },
                    function () { return readGreenhouseActiveEffRange(machine).fePerTick }
                )
                bindGreenhouseControllerBar(ui, 'bar_water', 'lbl_water', '§9', '水源', 'mB', '/s',
                    function () { return sumGreenhouseParts(machine, 'water') },
                    function () { return readGreenhouseActiveEffRange(machine).waterMbPerSec }
                )

                ui.selectId('gh_status', $Label).forEach(function (lbl) {
                    var refs = { text: '§bT0 普通耕地 §7| §a铜灯崭新' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        return formatGreenhouseStatusText(machine)
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })
            } catch (err) {
                console.error('[CMNH MBD2 Greenhouse UI] ' + err)
            }
        })
    }
    for (var guiIdx = 0; guiIdx < GREENHOUSE_IDS.length; guiIdx++) {
        bindGreenhouseUIEvent(GREENHOUSE_IDS[guiIdx])
    }

    function fmtFluid(mb) {
        var v = Math.max(0, Math.floor(Number(mb) || 0))
        if (v < 1000) return v + ' mB'
        if (v >= 1000000) return (v / 1000000.0).toFixed(2).replace(/\.?0+$/, '') + 'K B'
        if (v % 1000 === 0) return Math.floor(v / 1000) + ' B'
        return (v / 1000.0).toFixed(2).replace(/\.?0+$/, '') + ' B'
    }

    function bindCompactResourceBar(ui, barId, labelId, colorCode, labelPrefix, readerFn) {
        ui.selectId(barId, $ProgressBar).forEach(function (bar) {
            bar.bind($DataBindingBuilder.floatValS2C(function () {
                var v = readerFn()
                return $Float.valueOf(v.max > 0 ? Math.min(1.0, v.cur / v.max) : 0.0)
            }).build())
        })

        ui.selectId(labelId, $Label).forEach(function (lbl) {
            var refs = { text: colorCode + labelPrefix + ' §f0§7/0' }
            var strSync = $DataBindingBuilder.stringS2C(function () {
                var v = readerFn()
                return colorCode + labelPrefix + ' §f' + fmtNum(v.cur) + '§7/' + fmtNum(v.max)
            }).remoteSetter(function (val) {
                if (val !== null && val !== undefined) refs.text = String(val)
            }).build()
            lbl.addSyncValue(strSync.getSyncValue())
            bindLabelText(lbl, function () {
                return $Component.literal(refs.text)
            })
        })
    }

    var HATCH_TIER_PREFIXES = ['', 'mv_', 'hv_', 'ev_']
    function bindAllTieredHatchUIs(tierPrefix) {
        MBDMachineEvents.onUI('cmnh:' + tierPrefix + 'input_assembly', function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return

                bindCompactResourceBar(ui, 'bar_source_hatch', 'lbl_source_hatch', '§d', '魔源', function () {
                    var st = machine.getTraitByName('source_in')
                    if (!(st instanceof $SourceTrait)) return { cur: 0, max: 0 }
                    return { cur: Number(st.storage.getSource()), max: Number(st.storage.getSourceCapacity()) }
                })
                bindCompactResourceBar(ui, 'bar_mana_hatch', 'lbl_mana_hatch', '§b', '魔力', function () {
                    return readManaFromTrait(machine.getTraitByName('mana_in'))
                })
                bindCompactResourceBar(ui, 'bar_energy_hatch', 'lbl_energy_hatch', '§a', '电力', function () {
                    var et = machine.getTraitByName('energy_in')
                    if (!(et instanceof $FETrait)) return { cur: 0, max: 0 }
                    return { cur: Number(et.storage.getEnergyStored()), max: Number(et.storage.getMaxEnergyStored()) }
                })

                ui.selectId('bar_fluid_hatch', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var v = readFluidHatch(machine)
                        return $Float.valueOf(v.max > 0 ? Math.min(1.0, v.cur / v.max) : 0.0)
                    }).build())
                })
                ui.selectId('lbl_fluid_hatch', $Label).forEach(function (lbl) {
                    var refs = { text: '§9水源 §f0§7/32B' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var v = readFluidHatch(machine)
                        var shortLbl = v.label.length > 3 ? v.label.substring(0, 3) : v.label
                        return '§9' + shortLbl + ' §f' + fmtFluid(v.cur).replace(' ', '') + '§7/' + fmtFluid(v.max).replace(' ', '')
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })
            } catch (err) {
                console.error('[CMNH MBD2 Input Assembly UI] ' + err)
            }
        })
        MBDMachineEvents.onUI('cmnh:' + tierPrefix + 'source_input_hatch', function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return
                bindResourceBar(ui, 'bar_source_hatch', 'lbl_source_hatch', '§d', '魔源', 'Source', function () {
                    var st = machine.getTraitByName('source_in')
                    if (!(st instanceof $SourceTrait)) return { cur: 0, max: 0 }
                    return { cur: Number(st.storage.getSource()), max: Number(st.storage.getSourceCapacity()) }
                })
            } catch (err) {
                console.error('[CMNH MBD2 Source Hatch UI] ' + err)
            }
        })

        MBDMachineEvents.onUI('cmnh:' + tierPrefix + 'mana_input_hatch', function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return
                bindResourceBar(ui, 'bar_mana_hatch', 'lbl_mana_hatch', '§b', '魔力', 'Mana', function () {
                    var mt = machine.getTraitByName('mana_in')
                    return readManaFromTrait(mt)
                })
            } catch (err) {
                console.error('[CMNH MBD2 Mana Hatch UI] ' + err)
            }
        })

        MBDMachineEvents.onUI('cmnh:' + tierPrefix + 'energy_input_hatch', function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return
                bindResourceBar(ui, 'bar_energy_hatch', 'lbl_energy_hatch', '§a', '电力', 'FE', function () {
                    var et = machine.getTraitByName('energy_in')
                    if (!(et instanceof $FETrait)) return { cur: 0, max: 0 }
                    return { cur: Number(et.storage.getEnergyStored()), max: Number(et.storage.getMaxEnergyStored()) }
                })
            } catch (err) {
                console.error('[CMNH MBD2 Energy Hatch UI] ' + err)
            }
        })

        MBDMachineEvents.onUI('cmnh:' + tierPrefix + 'fluid_input_hatch', function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return

                ui.selectId('bar_fluid_hatch', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var v = readFluidHatch(machine)
                        return $Float.valueOf(v.max > 0 ? Math.min(1.0, v.cur / v.max) : 0.0)
                    }).build())
                })

                ui.selectId('lbl_fluid_hatch', $Label).forEach(function (lbl) {
                    var refs = { text: '§9水源 §f0 mB §7/ 32 B' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var v = readFluidHatch(machine)
                        return '§9' + v.label + ' §f' + fmtFluid(v.cur) + ' §7/ ' + fmtFluid(v.max)
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) {
                            refs.text = String(val)
                        }
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })
            } catch (err) {
                console.error('[CMNH MBD2 Fluid Hatch UI] ' + err)
            }
        })
    }
    for (var htUiIdx = 0; htUiIdx < HATCH_TIER_PREFIXES.length; htUiIdx++) {
        bindAllTieredHatchUIs(HATCH_TIER_PREFIXES[htUiIdx])
    }

    // 绑定圆墩墩奶龙核心与肌肉奶龙核心 UI（四维状态 + 魔源/魔力/气压蠕动条 + 书龙驻留计数）
    function readNailongStatus(machine) {
        if (!$NailongControllerManager || !machine) return null
        try {
            return $NailongControllerManager.getStatus(machine)
        } catch (err) {
            return null
        }
    }

    function bindNailongUIEvent(nailongMachineId) {
        MBDMachineEvents.onUI(nailongMachineId, function (wrapper) {
            try {
                var machine = wrapper.event.machine
                var ui = wrapper.event.ui
                if (!machine || !ui) return

                ui.selectId('nailong_status', $Label).forEach(function (lbl) {
                    var refs = { text: '§c● 奶龙结构未成型' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var st = readNailongStatus(machine)
                        if (!st || !st.formed()) return '§c● 奶龙结构未成型'
                        if (st.online()) return st.lowPower() ? '§e● 核心已激活 · 低电量预警' : '§a● 核心已激活'
                        if (st.powerCharging()) return '§e● 供电缓冲中 · 需满 20 刻电量'
                        return '§e● 结构已成型 · 等待运行条件'
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })

                bindResourceBar(ui, 'bar_nailong_source', 'lbl_nailong_source', '§d', '魔源', 'Source', function () {
                    var st = readNailongStatus(machine)
                    if (!st) return { cur: 0, max: 20000 }
                    return { cur: Number(st.source()), max: Number(st.maxSource()) }
                })

                bindResourceBar(ui, 'bar_nailong_mana', 'lbl_nailong_mana', '§b', '魔力', 'Mana', function () {
                    var st = readNailongStatus(machine)
                    if (!st) return { cur: 0, max: 200000 }
                    return { cur: Number(st.mana()), max: Number(st.maxMana()) }
                })

                ui.selectId('bar_nailong_air', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var st = readNailongStatus(machine)
                        if (!st) return $Float.valueOf(0.0)
                        var p = Math.max(0.0, Number(st.pressure()))
                        var mp = Math.max(4.5, Number(st.maxPressure()))
                        return $Float.valueOf(Math.min(1.0, p / mp))
                    }).build())
                })

                ui.selectId('lbl_nailong_air', $Label).forEach(function (lbl) {
                    var refs = { text: '§a气压 §f0.00 §7/ >4.50 bar' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var st = readNailongStatus(machine)
                        var p = st ? Math.max(0.0, Number(st.pressure())) : 0.0
                        var pColor = p > 4.5 ? '§f' : '§c'
                        return '§a气压 ' + pColor + p.toFixed(2) + ' §7/ >4.50 bar'
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })

                ui.selectId('bar_nailong_energy', $ProgressBar).forEach(function (bar) {
                    bar.bind($DataBindingBuilder.floatValS2C(function () {
                        var st = readNailongStatus(machine)
                        if (!st) return $Float.valueOf(0.0)
                        var cur = Math.max(0, Number(st.energy()))
                        var max = Math.max(1, Number(st.maxEnergy()))
                        return $Float.valueOf(Math.min(1.0, cur / max))
                    }).build())
                })

                ui.selectId('lbl_nailong_energy', $Label).forEach(function (lbl) {
                    var refs = { text: '§e电力 §f0 §7/ 0 FE' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var st = readNailongStatus(machine)
                        var cur = st ? Math.max(0, Number(st.energy())) : 0
                        var max = st ? Math.max(1, Number(st.maxEnergy())) : 1
                        var dem = st ? Math.max(0, Number(st.demandFePerTick())) : 0
                        var valColor = (st && (st.lowPower() || st.powerCharging())) ? '§c' : '§f'
                        var suffix = dem > 0 ? (' §7· §e-' + fmtNum(dem) + '/t') : ' §7· 空载'
                        return '§e电力 ' + valColor + fmtNum(cur) + ' §7/ ' + fmtNum(max) + ' FE' + suffix
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })

                ui.selectId('nailong_bookwyrm', $Label).forEach(function (lbl) {
                    var refs = { text: '§c书龙驻留：0 / 2' }
                    var strSync = $DataBindingBuilder.stringS2C(function () {
                        var st = readNailongStatus(machine)
                        var bw = st ? Number(st.bookwyrms()) : 0
                        return (bw >= 2 ? '§a' : '§c') + '书龙驻留：' + bw + ' / 2'
                    }).remoteSetter(function (val) {
                        if (val !== null && val !== undefined) refs.text = String(val)
                    }).build()
                    lbl.addSyncValue(strSync.getSyncValue())
                    bindLabelText(lbl, function () {
                        return $Component.literal(refs.text)
                    })
                })
            } catch (err) {
                console.error('[CMNH MBD2 Nailong UI] ' + err)
            }
        })
    }

    bindNailongUIEvent('cmnh:chubby_nailong_controller')
    bindNailongUIEvent('cmnh:muscular_nailong_controller')

    var $SimDiskData = null
    var $SimGameplayConfig = null
    try {
        $SimDiskData = Java.loadClass('dev.simcreative.DiskData')
        $SimGameplayConfig = Java.loadClass('dev.simcreative.GameplayConfig')
    } catch (simErr) {
        // optional
    }

    function readNaidouStatus(machine) {
        if (!$NailongControllerManager || !machine) return null
        try {
            return $NailongControllerManager.getNaidouStatus(machine)
        } catch (err) {
            return null
        }
    }

    function readNaidouArrowRatio(machine, st) {
        if (!st || !st.formed()) return 0.0
        if (st.catalystLockBroken() || st.hasPendingRefunds() || st.catalystPaused() || st.catalystAbnormal()) return 0.0
        if (st.paused()) return 1.0
        try {
            var inT = machine.getTraitByName('port_inputs')
            var hasIn = false
            if (inT instanceof $ItemTrait && inT.storage) {
                for (var si = 0; si < inT.storage.getSlots(); si++) {
                    if (!inT.storage.getStackInSlot(si).isEmpty()) {
                        hasIn = true
                        break
                    }
                }
            }
            if ($SimDiskData && $SimGameplayConfig) {
                var req = Math.max(1, Number($SimGameplayConfig.learningRequired()))
                var unitT = machine.getTraitByName('port_units')
                var best = 0
                if (unitT instanceof $ItemTrait && unitT.storage) {
                    for (var u = 0; u < unitT.storage.getSlots(); u++) {
                        var uStack = unitT.storage.getStackInSlot(u)
                        if (uStack.isEmpty()) continue
                        var lmap = $SimDiskData.learning(uStack)
                        if (lmap && !lmap.isEmpty()) {
                            var vit = lmap.values().iterator()
                            while (vit.hasNext()) {
                                var v = Number(vit.next())
                                if (v > best) best = v
                            }
                        }
                    }
                }
                if (best > 0) return Math.max(0.08, Math.min(1.0, best / req))
            }
            if (hasIn && Number(st.readyItems()) > 0) {
                var lvl = machine.getLevel()
                var gt = lvl ? Number(lvl.getGameTime()) : 0
                return ((gt % 16) / 15.0)
            }
        } catch (err) {
            // ignore
        }
        return 0.0
    }

    MBDMachineEvents.onUI('cmnh:naidou_controller', function (wrapper) {
        try {
            var machine = wrapper.event.machine
            var ui = wrapper.event.ui
            if (!machine || !ui) return

            ui.selectId('naidou_status', $Label).forEach(function (lbl) {
                var refs = { text: '§c● 奶豆结构未成型' }
                var strSync = $DataBindingBuilder.stringS2C(function () {
                    var st = readNaidouStatus(machine)
                    if (!st || !st.formed()) return '§c● 奶豆结构未成型'
                    if (st.catalystLockBroken() && st.hasPendingRefunds()) return '§c● 退料待核 · 请联系管理员'
                    if (st.catalystLockBroken()) return '§c● 暂停异常 · 请联系管理员'
                    if (st.hasPendingRefunds()) return '§c● 存在待退回物品 · 已暂停'
                    if (st.catalystAbnormal()) return '§c● 催化剂槽异常 · 已暂停'
                    if (st.catalystPaused()) return '§e● 催化剂已耗尽 · 待补料或编辑'
                    if (st.paused()) return '§e● 学习完成 · 即将判定激活'
                    return '§a● 已激活 §8| §7单元 §b' + Number(st.unitCount()) + '/1 §8| §7权能 §d' + Number(st.writtenAbilities())
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(strSync.getSyncValue())
                bindLabelText(lbl, function () {
                    return $Component.literal(refs.text)
                })
            })

            ui.selectId('naidou_summary', $Label).forEach(function (lbl) {
                var refs = { text: '§7学习 §e0 §8| §7待激活 §60 §8| §7已激活 §a0' }
                var strSync = $DataBindingBuilder.stringS2C(function () {
                    var st = readNaidouStatus(machine)
                    var lrn = st ? Number(st.learningItems()) : 0
                    var rdy = st ? Number(st.readyItems()) : 0
                    var act = st ? Number(st.activeItems()) : 0
                    return '§7学习 §e' + lrn + ' §8| §7待激活 §6' + rdy + ' §8| §7已激活 §a' + act
                }).remoteSetter(function (val) {
                    if (val !== null && val !== undefined) refs.text = String(val)
                }).build()
                lbl.addSyncValue(strSync.getSyncValue())
                bindLabelText(lbl, function () {
                    return $Component.literal(refs.text)
                })
            })

            ui.selectId('@progress_bar', $ProgressBar).forEach(function (bar) {
                bar.bind($DataBindingBuilder.floatValS2C(function () {
                    var st = readNaidouStatus(machine)
                    return $Float.valueOf(readNaidouArrowRatio(machine, st))
                }).build())
            })
        } catch (err) {
            console.error('[CMNH MBD2 Naidou UI] ' + err)
        }
    })

    // 星穹温室实际运行、铜灯亮灭、按格计产与 1:1 槽位作物生长同步已全部交由 CurvyMagic 的 GreenhousePlantingManager 统一驱动

    // ═══════════════════════════════════════════════════════════════
    // 一b、Jade 原生提示注册（全部 9 个星穹多方块与仓口，支持 /reload 热重载）
    // ═══════════════════════════════════════════════════════════════
    var JADE_COLOR_SOURCE = 0xFF8B32D9
    var JADE_COLOR_MANA = 0xFF0099DB
    var JADE_COLOR_ENERGY = 0xFF28A745
    var JADE_COLOR_WATER = 0xFF2B6CB0
    var JADE_COLOR_PROGRESS = 0xFF10B981
    var JADE_COLOR_MISSING = 0xFF4B5563

    function getMachineFromBlockEntity(be) {
        if (!be) return null
        try {
            var opt = $IMachine.ofMachine(be)
            if (opt && opt.isPresent()) {
                var m = opt.get()
                if (m instanceof $MBDMachine) return m
            }
        } catch (err) {
            // ignore
        }
        return null
    }

    function formatHatchSideJadeLine(accessor, machine) {
        if (!$HatchSideConfigManager || !machine) return null
        try {
            var cfg = $HatchSideConfigManager.readConfig(machine)
            var front = $HatchSideConfigManager.resolveFront(machine)
            var aimed = accessor.getSide()
            if (!aimed) aimed = front
            var io = cfg.ioForWorldSide(front, aimed)
            var ioStr = String($HatchSideConfigManager.ioNameZh(io))
            var ioColor = '§8'
            if (io === $IO.IN) ioColor = '§c'
            else if (io === $IO.OUT) ioColor = '§9'
            else if (io === $IO.BOTH) ioColor = '§d'

            var eject = Boolean(cfg.eject())
            var pull = Boolean(cfg.pull())
            var line = '§7当前面：' + ioColor + ioStr
            if (eject && pull) {
                line += ' §8｜ §d自动弹出与吸入'
            } else if (eject) {
                line += ' §8｜ §b自动弹出'
            } else if (pull) {
                line += ' §8｜ §c自动吸入'
            }
            return line
        } catch (err) {
            return null
        }
    }

    function registerAltarJadeBlock(blockId) {
        $KjsJadeBridge.registerBlock(blockId, function (accessor, builder) {
            var snap = $AltarJadeBridge ? $AltarJadeBridge.getStatus(accessor.getLevel(), accessor.getPosition()) : null
            if (!snap || !snap.formed()) {
                builder.text('§7结构：§c未成型')
                return
            }

            var srcCur = Number(snap.sourceCur())
            var srcMax = Number(snap.sourceMax())
            var srcReq = Math.max(1, Number(snap.sourceReq()))
            var manaCur = Number(snap.manaCur())
            var manaMax = Number(snap.manaMax())
            var manaReq = Math.max(1, Number(snap.manaReq()))
            var progress = Number(snap.progress())
            var duration = Math.max(1, Number(snap.duration()))
            var status = Number(snap.statusCode())

            var statusText = '§7待机'
            if (status === Number($AltarJadeBridge.STATUS_WORKING)) statusText = '§a仪式进行中'
            else if (status === Number($AltarJadeBridge.STATUS_READY)) statusText = '§a就绪'
            else if (status === Number($AltarJadeBridge.STATUS_LOW_ENERGY)) statusText = '§c魔源或魔力不足'
            else if (status === Number($AltarJadeBridge.STATUS_LOW_ESSENCE)) statusText = '§c元素精华不足'
            else if (status === Number($AltarJadeBridge.STATUS_NO_RECIPE)) statusText = '§e配方未匹配'

            builder.text('§7结构：§a已成型 §8｜ ' + statusText)

            var srcDen = srcMax > 0 ? srcMax : srcReq
            var srcPrefix = srcCur >= srcReq ? '' : '§c'
            builder.bar(srcCur / srcDen, JADE_COLOR_SOURCE, srcPrefix + '魔源 ' + fmtNum(srcCur) + ' / ' + fmtNum(srcDen) + ' Source')

            var manaDen = manaMax > 0 ? manaMax : manaReq
            var manaPrefix = manaCur >= manaReq ? '' : '§c'
            builder.bar(manaCur / manaDen, JADE_COLOR_MANA, manaPrefix + '魔力 ' + fmtNum(manaCur) + ' / ' + fmtNum(manaDen) + ' Mana')

            if (status === Number($AltarJadeBridge.STATUS_WORKING) && progress > 0) {
                var pct = Math.max(0, Math.min(1, progress / duration))
                builder.bar(pct, JADE_COLOR_PROGRESS, '仪式进度 ' + Math.round(pct * 100) + '%')
            }
        })
    }

    function registerCmnhJadeProviders() {
        if (!$KjsJadeBridge) return
        $KjsJadeBridge.clear()

        registerAltarJadeBlock('cmnh:starlight_infusion_altar')
        registerAltarJadeBlock('cmnh:starlight_awakening_altar')

        function registerGreenhouseJadeBlock(blockId) {
            $KjsJadeBridge.registerBlock(blockId, function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine || !(machine instanceof $MBDMultiblockMachine) || !machine.isFormed()) {
                    builder.text('§7结构：§c未成型')
                    return
                }

                var soilRange = readGreenhouseSoilRange(machine)
                var bulbStage = Math.max(0, Math.min(4, readGreenhouseBulbInfo(machine).stage))
                var effInfo = readGreenhouseActiveEffRange(machine)

                var header = '§7结构：§a已成型 §8｜ §b' + formatGreenhouseSoilBadge(soilRange, false) + ' §8｜ ' + BULB_STAGE_LABELS[bulbStage]
                if (effInfo.active <= 0) {
                    header += ' §8｜ §7待机'
                }
                builder.text(header)

                var src = sumGreenhouseParts(machine, 'source')
                if (src.max > 0) {
                    var srcTxt = '魔源 ' + fmtNum(src.cur) + ' / ' + fmtNum(src.max) + ' Source'
                    if (effInfo.sourcePerSec > 0) srcTxt += ' · -' + fmtRate(effInfo.sourcePerSec) + '/s'
                    builder.bar(src.cur / src.max, JADE_COLOR_SOURCE, srcTxt)
                } else builder.bar(0, JADE_COLOR_MISSING, '§7魔源：未安装输入仓')

                var mana = sumGreenhouseParts(machine, 'mana')
                if (mana.max > 0) {
                    var manaTxt = '魔力 ' + fmtNum(mana.cur) + ' / ' + fmtNum(mana.max) + ' Mana'
                    if (effInfo.manaPerSec > 0) manaTxt += ' · -' + fmtRate(effInfo.manaPerSec) + '/s'
                    builder.bar(mana.cur / mana.max, JADE_COLOR_MANA, manaTxt)
                } else builder.bar(0, JADE_COLOR_MISSING, '§7魔力：未安装输入仓')

                var energy = sumGreenhouseParts(machine, 'energy')
                if (energy.max > 0) {
                    var feTxt = '电力 ' + fmtNum(energy.cur) + ' / ' + fmtNum(energy.max) + ' FE'
                    if (effInfo.fePerTick > 0) feTxt += ' · -' + fmtRate(effInfo.fePerTick) + '/t'
                    builder.bar(energy.cur / energy.max, JADE_COLOR_ENERGY, feTxt)
                } else builder.bar(0, JADE_COLOR_MISSING, '§7电力：未安装输入仓')

                var water = sumGreenhouseParts(machine, 'water')
                if (water.max > 0) {
                    var waterTxt = '水源 ' + fmtNum(water.cur) + ' / ' + fmtNum(water.max) + ' mB'
                    if (effInfo.waterMbPerSec > 0) waterTxt += ' · -' + fmtRate(effInfo.waterMbPerSec) + '/s'
                    builder.bar(water.cur / water.max, JADE_COLOR_WATER, waterTxt)
                } else builder.bar(0, JADE_COLOR_MISSING, '§7水源：未安装输入仓')

                if (effInfo.active > 0) {
                    var pTxt = '培育中 ' + effInfo.bestPct + '% · ' + effInfo.active + '格运行'
                    if (effInfo.minEff > 0 || effInfo.maxEff > 0) {
                        if (effInfo.minEff === effInfo.maxEff) {
                            pTxt += ' · Lv.' + effInfo.minEff
                        } else {
                            pTxt += ' · Lv.' + Math.max(0, effInfo.minEff) + '~' + Math.max(0, effInfo.maxEff)
                        }
                    }
                    if (effInfo.maxPar > 1) {
                        pTxt += ' · ×' + effInfo.maxPar + '并行'
                    }
                    builder.bar(effInfo.bestPct / 100.0, JADE_COLOR_PROGRESS, pTxt)
                }
            })
        }

        for (var jgIdx = 0; jgIdx < GREENHOUSE_IDS.length; jgIdx++) {
            registerGreenhouseJadeBlock(GREENHOUSE_IDS[jgIdx])
        }

        function registerTieredHatchJade(tierPrefix) {
            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'source_input_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var cur = 0
                var max = 20000
                var st = machine.getTraitByName('source_in')
                if (st instanceof $SourceTrait) {
                    cur = Math.max(0, Number(st.storage.getSource()))
                    max = Math.max(1, Number(st.storage.getSourceCapacity()))
                }
                builder.bar(cur / max, JADE_COLOR_SOURCE, '魔源 ' + fmtNum(cur) + ' / ' + fmtNum(max) + ' Source')
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'mana_input_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var m = readManaFromTrait(machine.getTraitByName('mana_in'))
                var max = Math.max(1, m.max || 200000)
                builder.bar(m.cur / max, JADE_COLOR_MANA, '魔力 ' + fmtNum(m.cur) + ' / ' + fmtNum(max) + ' Mana')
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'energy_input_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var cur = 0
                var max = 1000000
                var et = machine.getTraitByName('energy_in')
                if (et instanceof $FETrait) {
                    cur = Math.max(0, Number(et.storage.getEnergyStored()))
                    max = Math.max(1, Number(et.storage.getMaxEnergyStored()))
                }
                builder.bar(cur / max, JADE_COLOR_ENERGY, '电力 ' + fmtNum(cur) + ' / ' + fmtNum(max) + ' FE')
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'fluid_input_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var v = readFluidHatch(machine)
                var max = Math.max(1, v.max || 32000)
                builder.bar(v.cur / max, JADE_COLOR_WATER, v.label + ' ' + fmtFluid(v.cur) + ' / ' + fmtFluid(max))
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'item_input_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'item_output_hatch', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return
                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })

            $KjsJadeBridge.registerBlock('cmnh:' + tierPrefix + 'input_assembly', function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                if (!machine) return

                var st = machine.getTraitByName('source_in')
                if (st instanceof $SourceTrait) {
                    var sCur = Math.max(0, Number(st.storage.getSource()))
                    var sMax = Math.max(1, Number(st.storage.getSourceCapacity()))
                    builder.bar(sCur / sMax, JADE_COLOR_SOURCE, '魔源 ' + fmtNum(sCur) + ' / ' + fmtNum(sMax) + ' Source')
                }

                var m = readManaFromTrait(machine.getTraitByName('mana_in'))
                var mMax = Math.max(1, m.max || 200000)
                builder.bar(m.cur / mMax, JADE_COLOR_MANA, '魔力 ' + fmtNum(m.cur) + ' / ' + fmtNum(mMax) + ' Mana')

                var et = machine.getTraitByName('energy_in')
                if (et instanceof $FETrait) {
                    var eCur = Math.max(0, Number(et.storage.getEnergyStored()))
                    var eMax = Math.max(1, Number(et.storage.getMaxEnergyStored()))
                    builder.bar(eCur / eMax, JADE_COLOR_ENERGY, '电力 ' + fmtNum(eCur) + ' / ' + fmtNum(eMax) + ' FE')
                }

                var v = readFluidHatch(machine)
                var fMax = Math.max(1, v.max || 32000)
                builder.bar(v.cur / fMax, JADE_COLOR_WATER, v.label + ' ' + fmtFluid(v.cur) + ' / ' + fmtFluid(fMax))

                var it = machine.getTraitByName('item_in')
                if (it instanceof $ItemTrait && it.storage) {
                    var used = 0
                    var total = Number(it.storage.getSlots())
                    for (var s = 0; s < total; s++) {
                        if (!it.storage.getStackInSlot(s).isEmpty()) used++
                    }
                    builder.text('§7物品缓存：§e' + used + ' §7/ ' + total + ' 格')
                }

                var sideLine = formatHatchSideJadeLine(accessor, machine)
                if (sideLine) builder.text(sideLine)
            })
        }
        for (var jhIdx = 0; jhIdx < HATCH_TIER_PREFIXES.length; jhIdx++) {
            registerTieredHatchJade(HATCH_TIER_PREFIXES[jhIdx])
        }

        $KjsJadeBridge.registerBlock('cmnh:planting_hatch', function (accessor, builder) {
            var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
            if (!machine) return
            if ($GreenhousePlantingManager) {
                var cap = Number($GreenhousePlantingManager.activeSlotCapacity(machine))
                if (cap <= 0) {
                    builder.text('§7耕地槽位：§e待接入成型温室')
                } else {
                    var planted = Number($GreenhousePlantingManager.countPlantedSeeds(machine))
                    builder.text('§7已播种：§a' + planted + ' §7/ ' + cap + ' 格')
                }
            }
            var sideLine = formatHatchSideJadeLine(accessor, machine)
            if (sideLine) builder.text(sideLine)
        })

        function registerNailongJadeBlock(blockId) {
            $KjsJadeBridge.registerBlock(blockId, function (accessor, builder) {
                var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
                var st = readNailongStatus(machine)
                if (!st || !st.formed()) {
                    builder.text('§7结构：§c未成型')
                    return
                }
                if (st.online()) {
                    builder.text(st.lowPower() ? '§7结构：§e已激活 · 低电量' : '§7结构：§a已激活')
                } else if (st.powerCharging()) {
                    builder.text('§7结构：§e已成型 · 供电缓冲中')
                } else {
                    builder.text('§7结构：§e已成型 · 等待条件')
                }

                var src = Number(st.source())
                var maxSrc = Math.max(1, Number(st.maxSource()))
                builder.bar(src / maxSrc, JADE_COLOR_SOURCE, '魔源 ' + fmtNum(src) + ' / ' + fmtNum(maxSrc) + ' Source')

                var mana = Number(st.mana())
                var maxMana = Math.max(1, Number(st.maxMana()))
                builder.bar(mana / maxMana, JADE_COLOR_MANA, '魔力 ' + fmtNum(mana) + ' / ' + fmtNum(maxMana) + ' Mana')

                var p = Math.max(0.0, Number(st.pressure()))
                var mp = Math.max(4.5, Number(st.maxPressure()))
                var pColor = p > 4.5 ? '' : '§c'
                builder.bar(Math.min(1.0, p / mp), JADE_COLOR_ENERGY, pColor + '气压 ' + p.toFixed(2) + ' / >4.50 bar')

                var feCur = Math.max(0, Number(st.energy()))
                var feMax = Math.max(1, Number(st.maxEnergy()))
                var feDem = Math.max(0, Number(st.demandFePerTick()))
                var fePrefix = (st.lowPower() || st.powerCharging()) ? '§c' : ''
                var feText = fePrefix + '电力 ' + fmtNum(feCur) + ' / ' + fmtNum(feMax) + ' FE'
                if (feDem > 0) feText += ' · -' + fmtNum(feDem) + '/t'
                builder.bar(Math.min(1.0, feCur / feMax), JADE_COLOR_ENERGY, feText)

                var bw = Number(st.bookwyrms())
                var bwColor = bw >= 2 ? '§a' : '§c'
                builder.text('§7书龙：' + bwColor + bw + ' / 2 §8｜ §7单元：§b' + Number(st.unitCount()) + ' §8｜ §7绑定：§e' + Number(st.boundCount()) + ' 人')
            })
        }

        registerNailongJadeBlock('cmnh:chubby_nailong_controller')
        registerNailongJadeBlock('cmnh:muscular_nailong_controller')

        $KjsJadeBridge.registerBlock('cmnh:naidou_controller', function (accessor, builder) {
            var machine = getMachineFromBlockEntity(accessor.getBlockEntity())
            var st = readNaidouStatus(machine)
            if (!st || !st.formed()) {
                builder.text('§7结构：§c未成型')
                return
            }
            builder.text(st.paused() ? '§7结构：§e已激活 · 学习完成缓冲' : '§7结构：§a已激活')
            builder.text('§7单元：§b' + Number(st.unitCount()) + ' / 1 §8｜ §7学习中：§e' + Number(st.learningItems()) + ' §8｜ §7待激活：§6' + Number(st.readyItems()))
            builder.text('§7已激活物品：§a' + Number(st.activeItems()) + ' §8｜ §7已写权能：§d' + Number(st.writtenAbilities()))
        })

        var spaceJadeHook = (global.CMNH_SPACE_HOOKS && global.CMNH_SPACE_HOOKS.get('registerJade')) || null
        if (typeof spaceJadeHook === 'function') {
            spaceJadeHook()
        }

        var m23JadeHook = (global.CMNH_M23_HOOKS && global.CMNH_M23_HOOKS.get('registerJade')) || null
        if (typeof m23JadeHook === 'function') {
            m23JadeHook()
        }
    }

    registerCmnhJadeProviders()

    // ═══════════════════════════════════════════════════════════════
    // 二、星穹注魔祭坛 & 星穹觉醒祭坛：实景 8 基座 / 4 基座+4 精华容器仪式引擎
    //     （接入魔源输入仓 + 自制星穹魔力输入仓，不再需要魔力池）
    // ═══════════════════════════════════════════════════════════════
    var ALTAR_STATES = new $ConcurrentHashMap()

    var OUTER_INFUSION_OFFSETS = [
        [-4, 2, 0], [4, 2, 0], [0, 2, -4], [0, 2, 4],
        [-3, 2, -3], [3, 2, -3], [-3, 2, 3], [3, 2, 3]
    ]
    var OUTER_AWAKENING_PEDESTAL_OFFSETS = [
        [-3, 2, -3], [3, 2, -3], [-3, 2, 3], [3, 2, 3]
    ]
    var OUTER_AWAKENING_VESSEL_OFFSETS = [
        [-4, 2, 0], [4, 2, 0], [0, 2, -4], [0, 2, 4]
    ]
    // 最外围第二环 8 座基座（y=1），与内圈 8 座合计 16 个外围放料点（+ 1 中心基座 = 17 座）
    var OUTER_RING_2_OFFSETS = [
        [-6, 1, 0], [6, 1, 0], [0, 1, -6], [0, 1, 6],
        [-5, 1, -5], [5, 1, -5], [-5, 1, 5], [5, 1, 5]
    ]

    // 1+16 超大仪式自定义配方表（每次 ServerEvents.recipes 重载前清空并动态构建，支持原生 Ingredient 与物品 ID 字符串）
    // 格式：{ id, center: Ingredient|string, inputs: (Ingredient|string)[], essences?: [{item, count}], output: string, count: number, source: number, mana: number, duration: number }
    var GRAND_INFUSION_RECIPES = []
    var GRAND_AWAKENING_RECIPES = []

    // 神秘农业种子阶位映射（seedItemId -> 1..6）与阶位魔能/耗时配置（T1~T2 保留 1+8，T3~T6 升级为双环 1+16）
    var SEED_TIER_BY_ITEM = {}
    var SEED_TIER_CONFIG = {
        1: { source: 1000,  mana: 10000,  duration: 80  },
        2: { source: 1500,  mana: 15000,  duration: 90  },
        3: { source: 2500,  mana: 25000,  duration: 100 },
        4: { source: 4000,  mana: 40000,  duration: 120 },
        5: { source: 6000,  mana: 80000,  duration: 140 },
        6: { source: 10000, mana: 150000, duration: 160 }
    }

    function stackMatchesSpec(stack, spec) {
        if (!stack || stack.isEmpty() || !spec) return false
        if (spec instanceof $Ingredient) {
            return spec.test(stack)
        }
        var sid = String($BuiltInRegistries.ITEM.getKey(stack.getItem()))
        if (typeof spec === 'string') {
            if (spec.charAt(0) === '#') {
                return Item.of(stack).hasTag(spec.substring(1))
            }
            return sid === spec
        }
        return false
    }

    // 二分图完美匹配（增广路算法），确保 Tag/Ingredient 与具体物品混排时不受摆放顺序影响
    function matchUnorderedSpecs(occupied, req) {
        var n = req.length
        if (occupied.length !== n) return false
        var adj = []
        for (var r = 0; r < n; r++) {
            var edges = []
            for (var o = 0; o < n; o++) {
                if (stackMatchesSpec(occupied[o].stack, req[r])) {
                    edges.push(o)
                }
            }
            if (edges.length === 0) return false
            adj.push(edges)
        }
        var matchO = []
        for (var i = 0; i < n; i++) matchO.push(-1)

        function dfs(rIdx, visited) {
            var list = adj[rIdx]
            for (var k = 0; k < list.length; k++) {
                var oIdx = list[k]
                if (visited[oIdx]) continue
                visited[oIdx] = true
                if (matchO[oIdx] === -1 || dfs(matchO[oIdx], visited)) {
                    matchO[oIdx] = rIdx
                    return true
                }
            }
            return false
        }

        for (var r2 = 0; r2 < n; r2++) {
            var visited = {}
            if (!dfs(r2, visited)) return false
        }
        return true
    }

    function matchGrandRecipe(recipes, centerStack, allPedestals, outerVessels, isAwakening) {
        if (!recipes || recipes.length === 0) return null
        var occupied = []
        for (var i = 0; i < allPedestals.length; i++) {
            var st = allPedestals[i].getInventory().getStackInSlot(0)
            if (!st.isEmpty()) occupied.push({ be: allPedestals[i], stack: st })
        }
        for (var r = 0; r < recipes.length; r++) {
            var rec = recipes[r]
            if (!stackMatchesSpec(centerStack, rec.center)) continue
            var req = rec.inputs || []
            if (!matchUnorderedSpecs(occupied, req)) continue
            if (isAwakening && rec.essences && rec.essences.length > 0) {
                var vUsed = {}
                var eOk = true
                for (var ei = 0; ei < rec.essences.length; ei++) {
                    var eReq = rec.essences[ei]
                    var foundV = -1
                    for (var vi = 0; vi < outerVessels.length; vi++) {
                        if (vUsed[vi]) continue
                        var vs = outerVessels[vi].getInventory().getStackInSlot(0)
                        if (stackMatchesSpec(vs, eReq.item) && Number(vs.getCount()) >= Number(eReq.count || 1)) {
                            foundV = vi
                            break
                        }
                    }
                    if (foundV < 0) { eOk = false; break }
                    vUsed[foundV] = true
                }
                if (!eOk) continue
            }
            return { recipe: rec, usedPedestals: occupied }
        }
        return null
    }
    var PILLAR_TOP_OFFSETS = [
        [-4, 5, -4], [4, 5, -4], [-4, 5, 4], [4, 5, 4]
    ]

    function posKey(level, pos) {
        var dim = (typeof level.dimension === 'function') ? String(level.dimension().location()) : String(level.dimension)
        return dim + '|' + pos.getX() + ',' + pos.getY() + ',' + pos.getZ()
    }

    function playBlockSound(level, pos, sound, vol, pitch) {
        try {
            level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, $SoundSource.BLOCKS, vol, pitch)
        } catch (e) {
            // 防止任何极端环境下因音效中断右键/仪式逻辑
        }
    }

    function notifyNearby(level, pos, text, playDenySound) {
        var box = new $AABB(pos).inflate(16.0)
        var players = level.getEntitiesOfClass($ServerPlayer, box)
        var msg = $Component.literal(text)
        for (var i = 0; i < players.size(); i++) {
            players.get(i).displayClientMessage(msg, true)
        }
        if (playDenySound) {
            playBlockSound(level, pos, $SoundEvents.VILLAGER_NO, 0.6, 0.9)
        }
    }

    function collectAltarEnergyPorts(machine) {
        var sourceTraits = []
        var manaTraits = []
        var totalSource = 0
        var maxSource = 0
        var totalMana = 0
        var maxMana = 0

        try {
            var parts = machine.getParts()
            if (parts) {
                for (var i = 0; i < parts.size(); i++) {
                    var p = parts.get(i)
                    if (!(p instanceof $MBDMachine)) continue

                    var st = p.getTraitByName('source_in')
                    if (st instanceof $SourceTrait) {
                        sourceTraits.push(st)
                        totalSource += Number(st.storage.getSource())
                        maxSource += Number(st.storage.getSourceCapacity())
                    }
                    var mt = p.getTraitByName('mana_in')
                    if (mt instanceof $FluidTrait) {
                        manaTraits.push(mt)
                        var mInfo = readManaFromTrait(mt)
                        totalMana += mInfo.cur
                        maxMana += mInfo.max
                    }
                }
            }
        } catch (err) {
            // ignore transient unload
        }
        return {
            sourceTraits: sourceTraits,
            manaTraits: manaTraits,
            totalSource: totalSource,
            maxSource: maxSource,
            totalMana: totalMana,
            maxMana: maxMana
        }
    }

    function pushAltarJade(level, ctrlPos, isAwakening, formed, ports, reqSource, reqMana, progress, duration, statusCode) {
        if (!$AltarJadeBridge) return
        try {
            $AltarJadeBridge.updateStatus(
                level,
                ctrlPos,
                Boolean(isAwakening),
                Boolean(formed),
                Math.floor(ports ? ports.totalSource : 0),
                Math.floor(ports ? ports.maxSource : 0),
                Math.floor(reqSource),
                Math.floor(ports ? ports.totalMana : 0),
                Math.floor(ports ? ports.maxMana : 0),
                Math.floor(reqMana),
                Math.floor(progress),
                Math.floor(duration),
                Math.floor(statusCode)
            )
        } catch (err) {
            // ignore transient jade sync error
        }
    }

    function syncBlockEntity(level, be) {
        if (!be || !level) return
        try {
            be.setChanged()
            var bp = be.getBlockPos()
            var bs = level.getBlockState(bp)
            level.sendBlockUpdated(bp, bs, bs, 3)
        } catch (e) {
            // ignore transient chunk unload
        }
    }

    function drainSourceTraits(traits, amount) {
        var remain = Math.floor(amount)
        for (var i = 0; i < traits.length && remain > 0; i++) {
            var storage = traits[i].storage
            var cur = Math.floor(Number(storage.getSource()))
            if (cur <= 0) continue
            var take = Math.max(1, Math.floor(Math.min(cur, remain)))
            var extracted = Number(storage.extractSource(take, false))
            if (extracted > 0) {
                remain -= extracted
            } else {
                storage.setSource(Math.max(0, cur - take))
                remain -= take
            }
        }
    }

    function drainManaTraits(traits, amount) {
        var remain = Math.floor(amount)
        for (var i = 0; i < traits.length && remain > 0; i++) {
            var mt = traits[i]
            if (!mt.storages || mt.storages.length === 0) continue
            var tank = mt.storages[0]
            var fs = tank.getFluid()
            if (!fs || fs.isEmpty()) continue
            var cur = Math.floor(Number(fs.getAmount()))
            if (cur <= 0) continue
            var takeInt = Math.max(1, Math.floor(Math.min(cur, remain)))
            // 显式构造 FluidStack 调用 drain(FluidStack, FluidAction)，彻底规避 Rhino 把 int 误解析为流体字符串的 TypeWrapper 劫持
            var reqStack = fs.copyWithAmount(takeInt)
            var drained = tank.drain(reqStack, $FluidAction.EXECUTE)
            var took = drained ? Math.floor(Number(drained.getAmount())) : 0
            if (took > 0) {
                remain -= took
            } else {
                var left = cur - takeInt
                tank.setFluid(left > 0 ? fs.copyWithAmount(left) : $FluidStack.EMPTY)
                remain -= takeInt
            }
        }
    }

    function spawnItemFlyParticle(level, fromPos, toPos, stack) {
        if (!stack || stack.isEmpty()) return
        var rand = level.getRandom()
        var x = fromPos.getX() + 0.4 + rand.nextDouble() * 0.2
        var y = fromPos.getY() + 1.2 + rand.nextDouble() * 0.2
        var z = fromPos.getZ() + 0.4 + rand.nextDouble() * 0.2
        var vx = toPos.getX() - fromPos.getX()
        var vy = (toPos.getY() - fromPos.getY()) + 0.35
        var vz = toPos.getZ() - fromPos.getZ()
        level.sendParticles(new $ItemParticleOption($ParticleTypes.ITEM, stack), x, y, z, 0, vx, vy, vz, 0.16)
    }

    function spawnPillarBeams(level, centerPos, centerPedPos, progress) {
        var tx = centerPedPos.getX() + 0.5
        var ty = centerPedPos.getY()
        var tz = centerPedPos.getZ() + 0.5
        for (var i = 0; i < PILLAR_TOP_OFFSETS.length; i++) {
            var o = PILLAR_TOP_OFFSETS[i]
            var px = centerPos.getX() + o[0] + 0.5
            var py = centerPos.getY() + o[1] + 0.55
            var pz = centerPos.getZ() + o[2] + 0.5
            var dx = tx - px
            var dz = tz - pz
            // EndRodParticle friction=0.91 => 总水平位移 ≈ v0 / 0.09；取 0.092 让光束弧线精准汇入祭坛顶盘中心
            level.sendParticles($ParticleTypes.END_ROD, px, py, pz, 0, dx, 0.08, dz, 0.092)
            level.sendParticles(
                $ParticleTypes.ENCHANT,
                tx, ty + 1.3, tz,
                1, o[0] * 0.35, 0.4, o[2] * 0.35, 0.6
            )
        }
        if (progress % 4 === 0) {
            level.sendParticles($ParticleTypes.END_ROD, tx, ty + 1.05, tz, 2, 0.14, 0.12, 0.14, 0.01)
            level.sendParticles($ParticleTypes.WITCH, tx, ty + 1.05, tz, 2, 0.16, 0.12, 0.16, 0.01)
        }
    }

    function tickRitualAltar(machine, isAwakening) {
        var state = null
        try {
            var level = machine.getLevel()
            if (!level || level.isClientSide()) return
            var ctrlPos = machine.getPos()
            var stateKey = posKey(level, ctrlPos)
            state = ALTAR_STATES.get(stateKey)
            if (!state) {
                state = { progress: 0, lastNotifyTick: -100 }
                ALTAR_STATES.put(stateKey, state)
            }
            var duration = isAwakening ? 120 : 80
            var totalReqSource = isAwakening ? 4000 : 1000
            var totalReqMana = isAwakening ? 50000 : 10000

            if (!machine.isFormed()) {
                state.progress = 0
                pushAltarJade(level, ctrlPos, isAwakening, false, null, totalReqSource, totalReqMana, 0, duration, 0)
                return
            }

            var ports = collectAltarEnergyPorts(machine)
            // 祭坛本体直接位于顶层正中央 (0, 3, 0)，底座中心即正下方 3 格，与朝向无关
            var centerPos = ctrlPos.below(3)
            var centerPedPos = ctrlPos

            var centerTrait = machine.getTraitByName('center_item')
            if (!(centerTrait instanceof $ItemTrait)) {
                state.progress = 0
                pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                return
            }
            var centerStorage = centerTrait.storage

            var manualTriggered = (global.CMNH_ALTAR_TRIGGERS && global.CMNH_ALTAR_TRIGGERS.remove(stateKey) != null)
            var redstoneTriggered = level.hasNeighborSignal(ctrlPos) || level.hasNeighborSignal(ctrlPos.below(1))
            var nowTick = Number(level.getLevelData().getGameTime())

            var centerStack = centerStorage.getStackInSlot(0)
            if (centerStack.isEmpty()) {
                state.progress = 0
                pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                if (manualTriggered && nowTick - state.lastNotifyTick >= 30) {
                    state.lastNotifyTick = nowTick
                    notifyNearby(level, centerPedPos, '§e请先将主物品放入顶层祭坛本体，再启动仪式。', true)
                }
                return
            }

            var innerPedestals = []
            var outerRing2Pedestals = []
            var outerVessels = []

            if (isAwakening) {
                for (var p = 0; p < OUTER_AWAKENING_PEDESTAL_OFFSETS.length; p++) {
                    var po = OUTER_AWAKENING_PEDESTAL_OFFSETS[p]
                    var pp = new $BlockPos(centerPos.getX() + po[0], centerPos.getY() + po[1], centerPos.getZ() + po[2])
                    if (!level.isLoaded(pp)) return
                    var pbe = level.getBlockEntity(pp)
                    if (!(pbe instanceof $AwakeningPedestalBE)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                        return
                    }
                    innerPedestals.push(pbe)
                }
                for (var v = 0; v < OUTER_AWAKENING_VESSEL_OFFSETS.length; v++) {
                    var vo = OUTER_AWAKENING_VESSEL_OFFSETS[v]
                    var vp = new $BlockPos(centerPos.getX() + vo[0], centerPos.getY() + vo[1], centerPos.getZ() + vo[2])
                    if (!level.isLoaded(vp)) return
                    var vbe = level.getBlockEntity(vp)
                    if (!(vbe instanceof $EssenceVesselBE)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                        return
                    }
                    outerVessels.push(vbe)
                }
                for (var r2a = 0; r2a < OUTER_RING_2_OFFSETS.length; r2a++) {
                    var roa = OUTER_RING_2_OFFSETS[r2a]
                    var rpa = new $BlockPos(centerPos.getX() + roa[0], centerPos.getY() + roa[1], centerPos.getZ() + roa[2])
                    if (!level.isLoaded(rpa)) return
                    var rbea = level.getBlockEntity(rpa)
                    if (!(rbea instanceof $AwakeningPedestalBE)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                        return
                    }
                    outerRing2Pedestals.push(rbea)
                }
            } else {
                for (var k = 0; k < OUTER_INFUSION_OFFSETS.length; k++) {
                    var io = OUTER_INFUSION_OFFSETS[k]
                    var ip = new $BlockPos(centerPos.getX() + io[0], centerPos.getY() + io[1], centerPos.getZ() + io[2])
                    if (!level.isLoaded(ip)) return
                    var ibe = level.getBlockEntity(ip)
                    if (!(ibe instanceof $InfusionPedestalBE)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                        return
                    }
                    innerPedestals.push(ibe)
                }
                for (var r2i = 0; r2i < OUTER_RING_2_OFFSETS.length; r2i++) {
                    var roi = OUTER_RING_2_OFFSETS[r2i]
                    var rpi = new $BlockPos(centerPos.getX() + roi[0], centerPos.getY() + roi[1], centerPos.getZ() + roi[2])
                    if (!level.isLoaded(rpi)) return
                    var rbei = level.getBlockEntity(rpi)
                    if (!(rbei instanceof $InfusionPedestalBE)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 1)
                        return
                    }
                    outerRing2Pedestals.push(rbei)
                }
            }

            // 合并内圈 + 最外围 8 座基座（注魔：16 座注魔基座；觉醒：12 座觉醒基座 + 4 座精华容器 = 16 放料点）
            var allPedestals = innerPedestals.concat(outerRing2Pedestals)

            // 优先匹配 1+16 超大自定义配方；未命中则向下兼容神秘农业全部原版 1+8 配方（支持任意分布于 16 个放料点）
            var grandMatch = matchGrandRecipe(
                isAwakening ? GRAND_AWAKENING_RECIPES : GRAND_INFUSION_RECIPES,
                centerStack,
                allPedestals,
                outerVessels,
                isAwakening
            )

            var recipe = null
            var craftingInput = null
            var activePedestals = []

            if (grandMatch) {
                duration = Number(grandMatch.recipe.duration || duration)
                totalReqSource = Number(grandMatch.recipe.source || totalReqSource)
                totalReqMana = Number(grandMatch.recipe.mana || totalReqMana)
                for (var gm = 0; gm < grandMatch.usedPedestals.length; gm++) {
                    activePedestals.push(grandMatch.usedPedestals[gm].be)
                }
            } else {
                // 收集所有非空基座（最多取原版上限：注魔 8 座 / 觉醒 4 座；若超过上限说明摆了 1+16 料但未匹配）
                var nonEmptyPeds = []
                for (var ap = 0; ap < allPedestals.length; ap++) {
                    if (!allPedestals[ap].getInventory().getStackInSlot(0).isEmpty()) {
                        nonEmptyPeds.push(allPedestals[ap])
                    }
                }
                var vanillaPedLimit = isAwakening ? 4 : 8
                if (nonEmptyPeds.length > vanillaPedLimit) {
                    state.progress = 0
                    pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 2)
                    if (manualTriggered && nowTick - state.lastNotifyTick >= 30) {
                        state.lastNotifyTick = nowTick
                        notifyNearby(level, centerPedPos, '§c当前 16 放料点的摆料未匹配任何仪式配方。', true)
                    }
                    return
                }

                var stacks = new $ArrayList()
                stacks.add(centerStack)
                for (var np = 0; np < vanillaPedLimit; np++) {
                    if (np < nonEmptyPeds.length) {
                        activePedestals.push(nonEmptyPeds[np])
                        stacks.add(nonEmptyPeds[np].getInventory().getStackInSlot(0))
                    } else {
                        stacks.add($ItemStack.EMPTY)
                    }
                }
                if (isAwakening) {
                    for (var av = 0; av < outerVessels.length; av++) {
                        stacks.add(outerVessels[av].getInventory().getStackInSlot(0))
                    }
                }

                craftingInput = $CraftingInput.of(3, 3, stacks)
                var recipeType = isAwakening ? $ModRecipeTypes.AWAKENING.get() : $ModRecipeTypes.INFUSION.get()
                var holderOpt = level.getRecipeManager().getRecipeFor(recipeType, craftingInput, level)
                if (holderOpt.isEmpty()) {
                    state.progress = 0
                    pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 2)
                    if (manualTriggered && nowTick - state.lastNotifyTick >= 30) {
                        state.lastNotifyTick = nowTick
                        notifyNearby(
                            level,
                            centerPedPos,
                            isAwakening
                                ? '§c当前觉醒基座与精华容器的摆放未匹配任何觉醒配方。'
                                : '§c当前中心基座与外围基座的摆放未匹配任何注魔配方。',
                            true
                        )
                    }
                    return
                }

                recipe = holderOpt.get().value()
                if (!isAwakening) {
                    var outPreview = recipe.getResultItem(level.registryAccess())
                    if (outPreview && !outPreview.isEmpty()) {
                        var outSeedId = String($BuiltInRegistries.ITEM.getKey(outPreview.getItem()))
                        var seedTier = SEED_TIER_BY_ITEM[outSeedId]
                        if (seedTier && seedTier >= 3) {
                            state.progress = 0
                            pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 2)
                            if (manualTriggered && nowTick - state.lastNotifyTick >= 30) {
                                state.lastNotifyTick = nowTick
                                notifyNearby(level, centerPedPos, '§c三阶及以上种子必须在星穹注魔祭坛以 1+16 双环仪式合成。', true)
                            }
                            return
                        }
                        if (seedTier && SEED_TIER_CONFIG[seedTier]) {
                            duration = SEED_TIER_CONFIG[seedTier].duration
                            totalReqSource = SEED_TIER_CONFIG[seedTier].source
                            totalReqMana = SEED_TIER_CONFIG[seedTier].mana
                        }
                    }
                }
                if (isAwakening) {
                    var essList = $NonNullList.create()
                    for (var e = 0; e < outerVessels.length; e++) {
                        essList.add(outerVessels[e].getInventory().getStackInSlot(0))
                    }
                    if (!recipe.hasRequiredEssences(essList)) {
                        state.progress = 0
                        pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 3)
                        if (manualTriggered && nowTick - state.lastNotifyTick >= 30) {
                            state.lastNotifyTick = nowTick
                            notifyNearby(level, centerPedPos, '§c精华容器中的元素精华数量不足，无法启动觉醒仪式！', true)
                        }
                        return
                    }
                }
            }

            if (state.progress === 0) {
                var missingPorts = (ports.maxSource === 0 || ports.maxMana === 0)
                var hasEnough = (!missingPorts && ports.totalSource >= totalReqSource && ports.totalMana >= totalReqMana)
                if (!manualTriggered && !redstoneTriggered) {
                    pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, hasEnough ? 5 : 4)
                    return
                }
                if (missingPorts) {
                    pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 4)
                    if (nowTick - state.lastNotifyTick >= 40) {
                        state.lastNotifyTick = nowTick
                        notifyNearby(
                            level,
                            centerPedPos,
                            '§e请先在最底层外围替换安装「星穹魔源输入仓」与「星穹魔力输入仓」！',
                            true
                        )
                    }
                    return
                }
                if (!hasEnough) {
                    pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, 0, duration, 4)
                    if (nowTick - state.lastNotifyTick >= 40) {
                        state.lastNotifyTick = nowTick
                        notifyNearby(
                            level,
                            centerPedPos,
                            '§d魔能不足，无法启动仪式：§5魔源 ' + ports.totalSource + '/' + totalReqSource
                                + ' §7｜ §b魔力 ' + ports.totalMana + '/' + totalReqMana,
                            true
                        )
                    }
                    return
                }
                state.progress = 1
                playBlockSound(level, centerPedPos, $SoundEvents.BEACON_ACTIVATE, 0.75, 1.25)
                notifyNearby(
                    level,
                    centerPedPos,
                    isAwakening
                        ? '§6星穹觉醒祭坛已引动魔源与魔力，开始觉醒仪式！'
                        : '§d星穹注魔祭坛已引动魔源与魔力，开始注魔仪式！',
                    false
                )
            }

            var tickSrc = Math.floor((state.progress * totalReqSource) / duration) - Math.floor(((state.progress - 1) * totalReqSource) / duration)
            var tickMana = Math.floor((state.progress * totalReqMana) / duration) - Math.floor(((state.progress - 1) * totalReqMana) / duration)

            if (ports.totalSource < tickSrc || ports.totalMana < tickMana) {
                pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, state.progress, duration, 4)
                if (nowTick - state.lastNotifyTick >= 40) {
                    state.lastNotifyTick = nowTick
                    notifyNearby(level, centerPedPos, '§c仪式暂停：魔源或魔力供给中断。', true)
                }
                return
            }

            if (tickSrc > 0) drainSourceTraits(ports.sourceTraits, tickSrc)
            if (tickMana > 0) drainManaTraits(ports.manaTraits, tickMana)

            if (state.progress >= duration) {
                if (grandMatch) {
                    for (var gpi = 0; gpi < activePedestals.length; gpi++) {
                        var gped = activePedestals[gpi]
                        var gOrig = gped.getInventory().getStackInSlot(0)
                        var gRem = (gOrig && !gOrig.isEmpty() && gOrig.hasCraftingRemainingItem())
                            ? gOrig.getCraftingRemainingItem()
                            : $ItemStack.EMPTY
                        gped.getInventory().setStackInSlot(0, gRem)
                        syncBlockEntity(level, gped)
                        var gpp = gped.getBlockPos()
                        level.sendParticles($ParticleTypes.SMOKE, gpp.getX() + 0.5, gpp.getY() + 1.2, gpp.getZ() + 0.5, 14, 0.1, 0.1, 0.1, 0.06)
                        level.sendParticles($ParticleTypes.END_ROD, gpp.getX() + 0.5, gpp.getY() + 1.2, gpp.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.08)
                    }
                    if (isAwakening && grandMatch.recipe.essences) {
                        for (var gei = 0; gei < grandMatch.recipe.essences.length; gei++) {
                            var geReq = grandMatch.recipe.essences[gei]
                            for (var gvi = 0; gvi < outerVessels.length; gvi++) {
                                var gves = outerVessels[gvi]
                                var gvs = gves.getInventory().getStackInSlot(0)
                                if (stackMatchesSpec(gvs, geReq.item) && Number(gvs.getCount()) >= Number(geReq.count || 1)) {
                                    var leftCount = Number(gvs.getCount()) - Number(geReq.count || 1)
                                    gves.getInventory().setStackInSlot(0, leftCount > 0 ? gvs.copyWithCount(leftCount) : $ItemStack.EMPTY)
                                    syncBlockEntity(level, gves)
                                    var gvp = gves.getBlockPos()
                                    level.sendParticles($ParticleTypes.SMOKE, gvp.getX() + 0.5, gvp.getY() + 1.2, gvp.getZ() + 0.5, 14, 0.1, 0.1, 0.1, 0.06)
                                    break
                                }
                            }
                        }
                    }
                    var gOutCount = Math.max(1, Math.floor(Number(grandMatch.recipe.count || 1)))
                    centerStorage.setStackInSlot(0, Item.of(grandMatch.recipe.output, gOutCount))
                } else {
                    var remaining = recipe.getRemainingItems(craftingInput)
                    var result = recipe.assemble(craftingInput, level.registryAccess())

                    for (var pi = 0; pi < activePedestals.length; pi++) {
                        var ped = activePedestals[pi]
                        var pRem = (pi + 1) < remaining.size() ? remaining.get(pi + 1) : $ItemStack.EMPTY
                        ped.getInventory().setStackInSlot(0, pRem)
                        syncBlockEntity(level, ped)
                        var pp2 = ped.getBlockPos()
                        level.sendParticles($ParticleTypes.SMOKE, pp2.getX() + 0.5, pp2.getY() + 1.2, pp2.getZ() + 0.5, 14, 0.1, 0.1, 0.1, 0.06)
                        level.sendParticles($ParticleTypes.END_ROD, pp2.getX() + 0.5, pp2.getY() + 1.2, pp2.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.08)
                    }
                    for (var vi = 0; vi < outerVessels.length; vi++) {
                        var ves = outerVessels[vi]
                        var vRem = (vi + 5) < remaining.size() ? remaining.get(vi + 5) : $ItemStack.EMPTY
                        ves.getInventory().setStackInSlot(0, vRem)
                        syncBlockEntity(level, ves)
                        var vp2 = ves.getBlockPos()
                        level.sendParticles($ParticleTypes.SMOKE, vp2.getX() + 0.5, vp2.getY() + 1.2, vp2.getZ() + 0.5, 14, 0.1, 0.1, 0.1, 0.06)
                        level.sendParticles($ParticleTypes.END_ROD, vp2.getX() + 0.5, vp2.getY() + 1.2, vp2.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.08)
                    }

                    centerStorage.setStackInSlot(0, result)
                }
                syncBlockEntity(level, level.getBlockEntity(ctrlPos))
                state.progress = 0
                pushAltarJade(level, ctrlPos, isAwakening, true, collectAltarEnergyPorts(machine), totalReqSource, totalReqMana, 0, duration, 1)

                level.sendParticles($ParticleTypes.HAPPY_VILLAGER, centerPedPos.getX() + 0.5, centerPedPos.getY() + 1.15, centerPedPos.getZ() + 0.5, 16, 0.15, 0.15, 0.15, 0.08)
                level.sendParticles($ParticleTypes.END_ROD, centerPedPos.getX() + 0.5, centerPedPos.getY() + 1.25, centerPedPos.getZ() + 0.5, 24, 0.18, 0.18, 0.18, 0.1)
                playBlockSound(level, centerPedPos, $SoundEvents.AMETHYST_BLOCK_CHIME, 1.0, 1.0)
                playBlockSound(level, centerPedPos, $SoundEvents.PLAYER_LEVELUP, 0.55, 1.35)
            } else {
                for (var pf = 0; pf < activePedestals.length; pf++) {
                    spawnItemFlyParticle(level, activePedestals[pf].getBlockPos(), centerPedPos, activePedestals[pf].getInventory().getStackInSlot(0))
                }
                for (var vf = 0; vf < outerVessels.length; vf++) {
                    spawnItemFlyParticle(level, outerVessels[vf].getBlockPos(), centerPedPos, outerVessels[vf].getInventory().getStackInSlot(0))
                }
                if (state.progress % 2 === 0) {
                    spawnPillarBeams(level, centerPos, centerPedPos, state.progress)
                }
                state.progress++
                pushAltarJade(level, ctrlPos, isAwakening, true, ports, totalReqSource, totalReqMana, state.progress, duration, 6)
            }
        } catch (err) {
            if (state) state.progress = 0
            console.error('[CMNH MBD2 Altar Tick] ' + err)
        }
    }

    MBDMachineEvents.onTick('cmnh:starlight_infusion_altar', function (wrapper) {
        tickRitualAltar(wrapper.event.machine, false)
    })

    MBDMachineEvents.onTick('cmnh:starlight_awakening_altar', function (wrapper) {
        tickRitualAltar(wrapper.event.machine, true)
    })

    // 祭坛本体直接交互（空手右键取物、手持物品右键放主料、法杖/潜行空手启动仪式；放行 MBD 工具；同步拦截禁用种子再处理器）
    var ALTAR_CONTROLLER_BLOCKS = {
        'cmnh:starlight_infusion_altar': true,
        'cmnh:starlight_awakening_altar': true
    }

    BlockEvents.rightClicked(function (event) {
        if (String(event.hand) !== 'MAIN_HAND') return
        var blockId = String(event.block.id)
        if (blockId === 'mysticalagriculture:seed_reprocessor') {
            event.cancel()
            if (event.player) event.player.tell('§c种子再处理器已禁用，请使用星穹温室培育精华。')
            return
        }
        if (!ALTAR_CONTROLLER_BLOCKS[blockId]) return
        var player = event.player
        var level = event.level
        if (!player || !level) return

        var held = event.item
        var isEmptyHand = !held || held.isEmpty()
        var heldId = isEmptyHand ? '' : String(held.id)

        // 放行 MBD 工具（支持多方块查错与一键建造）
        if (heldId === 'mbd2:mbd_gadgets') return

        var pos = event.block.pos
        var key = posKey(level, pos)
        var isWand = heldId === 'mysticalagriculture:wand'
        var isSneak = player.isCrouching()

        // 1. 神秘农业法杖右键 或 潜行空手右键：启动仪式
        if (isWand || (isSneak && isEmptyHand)) {
            if (global.CMNH_ALTAR_TRIGGERS) {
                global.CMNH_ALTAR_TRIGGERS.put(key, String(player.uuid))
            }
            event.cancel()
            return
        }

        // 潜行手持其他物品时不拦截（便于放置相邻方块或使用扳手等工具）
        if (isSneak) return

        if (level.isClientSide()) {
            event.cancel()
            return
        }

        var be = level.getBlockEntity(pos)
        if (!(be instanceof $IMachineBE)) return
        var m = be.getMetaMachine()
        if (!m) return
        var centerTrait = m.getTraitByName('center_item')
        if (!(centerTrait instanceof $ItemTrait)) return
        var storage = centerTrait.storage
        var cur = storage.getStackInSlot(0)

        var st = ALTAR_STATES.get(key)
        if (st && st.progress > 0) {
            player.displayClientMessage($Component.literal('§e仪式进行中，暂不可取放主物品。'), true)
            event.cancel()
            return
        }

        // 2. 非潜行空手右键：取出祭坛本体主物品还给玩家
        if (isEmptyHand) {
            if (!cur.isEmpty()) {
                var taken = cur.copy()
                storage.setStackInSlot(0, $ItemStack.EMPTY)
                if (player.getMainHandItem().isEmpty()) {
                    player.setItemInHand($InteractionHand.MAIN_HAND, taken)
                } else {
                    player.give(taken)
                }
                playBlockSound(level, pos, $SoundEvents.ITEM_PICKUP, 0.5, 1.15)
            }
            event.cancel()
            return
        }

        // 3. 非潜行手持普通物品右键：槽空则放入 1 个主物品
        if (cur.isEmpty()) {
            storage.setStackInSlot(0, held.copyWithCount(1))
            if (!player.isCreative()) {
                held.shrink(1)
            }
            playBlockSound(level, pos, $SoundEvents.ITEM_FRAME_ADD_ITEM, 0.65, 1.1)
        }
        event.cancel()
    })

    BlockEvents.placed('mysticalagriculture:seed_reprocessor', function (event) {
        event.cancel()
        if (event.entity && event.entity.isPlayer()) {
            event.entity.tell('§c种子再处理器已禁用，请使用星穹温室培育精华。')
        }
    })

    // ═══════════════════════════════════════════════════════════════
    // 三、全部合成配方与 MBD2 机器配方
    // ═══════════════════════════════════════════════════════════════
    ServerEvents.recipes(function (event) {
        // /reload 安全：先清空动态 1+16 仪式表并重建神秘农业种子与温室配方阶位映射
        GRAND_INFUSION_RECIPES.length = 0
        SEED_TIER_BY_ITEM = {}
        GREENHOUSE_RECIPE_SEED_TIER = {}
        $CropRegistry.getInstance().getCrops().forEach(function (crop) {
            if (!crop.isEnabled()) return
            var seedObj = crop.getSeedsItem()
            if (!seedObj) return
            var seedId = String($BuiltInRegistries.ITEM.getKey(seedObj))
            if (!seedId || seedId === 'minecraft:air') return
            var tierVal = Math.max(1, Math.min(6, Number(crop.getTier().getValue())))
            SEED_TIER_BY_ITEM[seedId] = tierVal
        })

        // 1. 屏蔽神秘农业直接合成 AE2 压印模板 & 种子再处理器
        event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/calculation_press' })
        event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/engineering_press' })
        event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/logic_press' })
        event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/silicon_press' })
        event.remove({ id: 'mysticalagriculture:seed_reprocessor' })
        event.remove({ output: 'mysticalagriculture:seed_reprocessor' })
        event.remove({ type: 'mysticalagriculture:reprocessor' })

        // 2. 6 个 MBD2 多方块仓口配方
        event.shaped('cmnh:item_input_hatch', [
            ' H ',
            ' C ',
            ' R '
        ], {
            H: 'minecraft:hopper',
            C: 'tfmg:steel_casing',
            R: 'minecraft:redstone'
        }).id('cmnh:item_input_hatch')

        event.shaped('cmnh:planting_hatch', [
            ' S ',
            'ECE',
            ' H '
        ], {
            S: 'mysticalagriculture:prosperity_seed_base',
            E: 'mysticalagriculture:inferium_essence',
            C: 'tfmg:steel_casing',
            H: 'minecraft:hopper'
        }).id('cmnh:planting_hatch')

        event.shaped('cmnh:item_output_hatch', [
            ' R ',
            ' C ',
            ' H '
        ], {
            H: 'minecraft:hopper',
            C: 'tfmg:steel_casing',
            R: 'minecraft:redstone'
        }).id('cmnh:item_output_hatch')

        event.shaped('cmnh:fluid_input_hatch', [
            ' G ',
            'BCB',
            ' G '
        ], {
            G: '#c:glass_blocks',
            B: 'minecraft:bucket',
            C: 'tfmg:steel_casing'
        }).id('cmnh:fluid_input_hatch')

        event.shaped('cmnh:energy_input_hatch', [
            ' R ',
            'GCG',
            ' R '
        ], {
            R: 'minecraft:redstone_block',
            G: '#c:ingots/gold',
            C: 'tfmg:steel_casing'
        }).id('cmnh:energy_input_hatch')

        event.shaped('cmnh:source_input_hatch', [
            'SGS',
            'GJM',
            'SGS'
        ], {
            S: 'ars_nouveau:sourcestone',
            G: 'ars_nouveau:source_gem',
            J: 'ars_nouveau:source_jar',
            M: 'tfmg:steel_casing'
        }).id('cmnh:source_input_hatch')

        event.shaped('cmnh:mana_input_hatch', [
            'LDL',
            'MCM',
            'LML'
        ], {
            L: 'botania:livingrock',
            D: 'botania:mana_diamond',
            M: 'botania:manasteel_ingot',
            C: 'tfmg:steel_casing'
        }).id('cmnh:mana_input_hatch')

        // 2a-2. MV / HV / EV 三阶高容量仓口升阶合成链
        var TIER_UPGRADE_SPECS = [
            {
                fromPre: '', toPre: 'mv_',
                casing: 'tfmg:heavy_machinery_casing',
                circuit: 'pneumaticcraft:printed_circuit_board',
                essence: 'mysticalagriculture:tertium_essence',
                tank: 'mekanism:basic_fluid_tank',
                power: 'minecraft:gold_block',
                sourceCore: 'ars_nouveau:source_gem_block',
                manaCore: 'botania:manasteel_block'
            },
            {
                fromPre: 'mv_', toPre: 'hv_',
                casing: 'mekanism:steel_casing',
                circuit: 'oritech:processing_unit',
                essence: 'mysticalagriculture:imperium_essence',
                tank: 'mekanism:advanced_fluid_tank',
                power: 'mekanism:energy_tablet',
                sourceCore: 'ars_nouveau:source_jar',
                manaCore: 'botania:terrasteel_ingot'
            },
            {
                fromPre: 'hv_', toPre: 'ev_',
                casing: 'mekanism:induction_casing',
                circuit: 'oritech:advanced_computing_engine',
                essence: 'mysticalagriculture:supremium_essence',
                tank: 'mekanism:elite_fluid_tank',
                power: 'mekanism:energy_tablet',
                sourceCore: 'ars_nouveau:source_gem_block',
                manaCore: 'botania:dragonstone'
            }
        ]

        for (var tusIdx = 0; tusIdx < TIER_UPGRADE_SPECS.length; tusIdx++) {
            var u = TIER_UPGRADE_SPECS[tusIdx]
            event.shaped('cmnh:' + u.toPre + 'item_input_hatch', [
                'KBK',
                'CHC',
                'KEK'
            ], {
                K: 'minecraft:chest',
                B: 'minecraft:hopper',
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'item_input_hatch',
                E: u.casing
            }).id('cmnh:' + u.toPre + 'item_input_hatch')

            event.shaped('cmnh:' + u.toPre + 'item_output_hatch', [
                'KEK',
                'CHC',
                'KBK'
            ], {
                K: 'minecraft:chest',
                B: 'minecraft:hopper',
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'item_output_hatch',
                E: u.casing
            }).id('cmnh:' + u.toPre + 'item_output_hatch')

            event.shaped('cmnh:' + u.toPre + 'fluid_input_hatch', [
                'GTG',
                'CHC',
                'GEG'
            ], {
                G: '#c:glass_blocks',
                T: u.tank,
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'fluid_input_hatch',
                E: u.casing
            }).id('cmnh:' + u.toPre + 'fluid_input_hatch')

            event.shaped('cmnh:' + u.toPre + 'energy_input_hatch', [
                'RPR',
                'CHC',
                'RER'
            ], {
                R: 'minecraft:redstone_block',
                P: u.power,
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'energy_input_hatch',
                E: u.casing
            }).id('cmnh:' + u.toPre + 'energy_input_hatch')

            event.shaped('cmnh:' + u.toPre + 'source_input_hatch', [
                'SAS',
                'CHC',
                'MEM'
            ], {
                S: 'ars_nouveau:sourcestone',
                A: u.sourceCore,
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'source_input_hatch',
                M: u.essence,
                E: u.casing
            }).id('cmnh:' + u.toPre + 'source_input_hatch')

            event.shaped('cmnh:' + u.toPre + 'mana_input_hatch', [
                'LML',
                'CHC',
                'AEA'
            ], {
                L: 'botania:livingrock',
                M: u.manaCore,
                C: u.circuit,
                H: 'cmnh:' + u.fromPre + 'mana_input_hatch',
                A: u.essence,
                E: u.casing
            }).id('cmnh:' + u.toPre + 'mana_input_hatch')
        }

        // 2a-3. 四阶五合一星穹输入总成（支持五仓合一合成 + 跨阶直接升阶两条合成路线）
        event.shaped('cmnh:input_assembly', [
            'SJM',
            'FCE',
            'AIA'
        ], {
            S: 'cmnh:source_input_hatch',
            J: Platform.isLoaded('neovitae') ? 'neovitae:tabula_rasa' : 'ars_nouveau:source_gem_block',
            M: 'cmnh:mana_input_hatch',
            F: 'cmnh:fluid_input_hatch',
            C: 'tfmg:steel_casing',
            E: 'cmnh:energy_input_hatch',
            A: 'create:precision_mechanism',
            I: 'cmnh:item_input_hatch'
        }).id('cmnh:input_assembly_from_hatches')

        var ASSEMBLY_UPGRADE_SPECS = [
            {
                fromPre: '', toPre: 'mv_',
                hull: 'tfmg:heavy_machinery_casing',
                circuit: 'pneumaticcraft:printed_circuit_board',
                cable: Platform.isLoaded('arcanegrid') ? 'arcanegrid:arcane_smart_cable' : 'ae2:fluix_smart_cable',
                slate: Platform.isLoaded('neovitae') ? 'neovitae:tabula_robur' : 'ars_nouveau:source_gem_block',
                magic: 'botania:manasteel_block'
            },
            {
                fromPre: 'mv_', toPre: 'hv_',
                hull: 'mekanism:steel_casing',
                circuit: 'oritech:processing_unit',
                cable: Platform.isLoaded('arcanegrid') ? 'arcanegrid:arcane_dense_smart_cable' : 'ae2:fluix_smart_cable',
                slate: Platform.isLoaded('neovitae') ? 'neovitae:tabula_spiritus' : 'botania:terrasteel_ingot',
                magic: 'mekanism:alloy_reinforced'
            },
            {
                fromPre: 'hv_', toPre: 'ev_',
                hull: 'mekanism:induction_casing',
                circuit: 'oritech:advanced_computing_engine',
                cable: Platform.isLoaded('arcanegrid') ? 'arcanegrid:arcane_dense_smart_cable' : 'ae2:fluix_smart_cable',
                slate: Platform.isLoaded('neovitae') ? 'neovitae:ingot_hellforged' : 'botania:gaia_ingot',
                magic: Platform.isLoaded('occultism') ? 'occultism:iesnium_ingot' : 'mekanism:alloy_atomic'
            }
        ]

        for (var ausIdx = 0; ausIdx < ASSEMBLY_UPGRADE_SPECS.length; ausIdx++) {
            var au = ASSEMBLY_UPGRADE_SPECS[ausIdx]
            // 路线 A：由上一阶输入总成直接升阶
            event.shaped('cmnh:' + au.toPre + 'input_assembly', [
                'KSL',
                'CHC',
                'KML'
            ], {
                K: au.cable,
                S: au.slate,
                L: au.magic,
                C: au.circuit,
                H: 'cmnh:' + au.fromPre + 'input_assembly',
                M: au.hull
            }).id('cmnh:' + au.toPre + 'input_assembly_upgrade')

            // 路线 B：由同阶五个独立输入仓一步合成为同阶输入总成
            event.shaped('cmnh:' + au.toPre + 'input_assembly', [
                'SJM',
                'FCE',
                'AIA'
            ], {
                S: 'cmnh:' + au.toPre + 'source_input_hatch',
                J: au.slate,
                M: 'cmnh:' + au.toPre + 'mana_input_hatch',
                F: 'cmnh:' + au.toPre + 'fluid_input_hatch',
                C: au.hull,
                E: 'cmnh:' + au.toPre + 'energy_input_hatch',
                A: au.circuit,
                I: 'cmnh:' + au.toPre + 'item_input_hatch'
            }).id('cmnh:' + au.toPre + 'input_assembly_from_hatches')
        }

        // 2b. MBD 工具生存配方（支持多方块一键建造器与结构查错调试器）
        if (Item.exists('mbd2:mbd_gadgets')) {
            event.shaped('mbd2:mbd_gadgets', [
                ' A ',
                ' S ',
                ' R '
            ], {
                A: 'minecraft:amethyst_shard',
                S: '#c:ingots/steel',
                R: 'minecraft:redstone'
            }).id('cmnh:mbd_gadgets')
        }

        // 3. 小 / 中 / 大三级星穹温室控制器配方
        event.shaped('cmnh:starlight_greenhouse', [
            'GLG',
            'ESE',
            'CAC'
        ], {
            G: '#c:glass_blocks',
            L: 'minecraft:copper_bulb',
            E: 'mysticalagriculture:prudentium_essence',
            S: 'mysticalagriculture:prosperity_seed_base',
            C: 'tfmg:steel_casing',
            A: 'create:precision_mechanism'
        }).id('cmnh:starlight_greenhouse')

        event.shaped('cmnh:medium_starlight_greenhouse', [
            'CEC',
            'MGM',
            'AUA'
        ], {
            C: 'tfmg:heavy_machinery_casing',
            E: 'mysticalagriculture:tertium_essence',
            M: 'mekanism:alloy_infused',
            G: 'cmnh:starlight_greenhouse',
            A: 'ars_nouveau:source_gem_block',
            U: 'pneumaticcraft:printed_circuit_board'
        }).id('cmnh:medium_starlight_greenhouse')

        event.shaped('cmnh:large_starlight_greenhouse', [
            'CEC',
            'TGD',
            'AUA'
        ], {
            C: 'mekanism:steel_casing',
            E: 'mysticalagriculture:supremium_essence',
            T: 'botania:terrasteel_ingot',
            G: 'cmnh:medium_starlight_greenhouse',
            D: 'mekanism:alloy_reinforced',
            A: 'ars_nouveau:source_gem_block',
            U: 'oritech:processing_unit'
        }).id('cmnh:large_starlight_greenhouse')

        // 4. 炼狱工作台（5×5，tier 2）：锻造星穹祭坛半成品
        event.custom({
            type: 'avaritia:shaped_table',
            tier: 2,
            pattern: [
                'GSNSG',
                'STPTS',
                'NPCPN',
                'STPTS',
                'GSNSG'
            ],
            key: {
                G: { item: 'ars_nouveau:source_gem_block' },
                S: { item: 'ars_nouveau:gilded_sourcestone_mosaic' },
                N: { item: 'minecraft:nether_star' },
                T: { item: 'botania:terrasteel_ingot' },
                P: { item: 'mysticalagriculture:prosperity_block' },
                C: { item: 'tfmg:steel_casing' }
            },
            result: {
                id: 'kubejs:starlight_altar_core',
                count: 1
            }
        }).id('cmnh:starlight_altar_core')

        // 5. 奥瑞科技装配器（oritech:assembler，无序 4 格）：装配双祭坛控制器
        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'kubejs:starlight_altar_core' },
                { item: 'mysticalagriculture:inferium_gemstone_block' },
                { item: 'ars_nouveau:arcane_core' },
                { item: 'botania:corporea_index' }
            ],
            results: [
                { id: 'cmnh:starlight_infusion_altar', count: 1 }
            ],
            time: 200
        }).id('cmnh:starlight_infusion_altar')

        event.custom({
            type: 'oritech:assembler',
            ingredients: [
                { item: 'kubejs:starlight_altar_core' },
                { item: 'mysticalagriculture:awakened_supremium_gemstone_block' },
                { item: 'ars_nouveau:arcane_core' },
                { item: 'botania:corporea_index' }
            ],
            results: [
                { id: 'cmnh:starlight_awakening_altar', count: 1 }
            ],
            time: 240
        }).id('cmnh:starlight_awakening_altar')

        // 6. 觉醒终极宝石引导配方（原版注魔格式，由星穹注魔祭坛 8 座基座执行）
        event.custom({
            type: 'mysticalagriculture:infusion',
            input: { item: 'mysticalagriculture:supremium_gemstone' },
            ingredients: [
                { item: 'mysticalagriculture:cognizant_dust' },
                { item: 'mysticalagriculture:air_essence' },
                { item: 'mysticalagriculture:cognizant_dust' },
                { item: 'mysticalagriculture:earth_essence' },
                { item: 'mysticalagriculture:cognizant_dust' },
                { item: 'mysticalagriculture:water_essence' },
                { item: 'mysticalagriculture:cognizant_dust' },
                { item: 'mysticalagriculture:fire_essence' }
            ],
            result: { id: 'mysticalagriculture:awakened_supremium_gemstone', count: 1 }
        }).id('cmnh:infusion/bootstrap_awakened_supremium_gemstone')

        // 7. 三级星穹温室全量作物配方（魔源 + 魔力 + 电力 + 水四维消耗 + 原生 MachineLevelCondition 阶位解锁 + BlockCondition 耕土阶位防作弊）
        var ALL_SOILS_BY_MIN_TIER = {
            0: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            1: ['mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            2: ['mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            3: ['mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            4: ['mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            5: ['mysticalagriculture:supremium_farmland', 'mysticalagradditions:insanium_farmland'],
            6: ['mysticalagradditions:insanium_farmland']
        }

        var SOILS_BELOW_TIER = {
            1: ['minecraft:farmland'],
            2: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland'],
            3: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland'],
            4: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland'],
            5: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland'],
            6: ['minecraft:farmland', 'mysticalagriculture:inferium_farmland', 'mysticalagriculture:prudentium_farmland', 'mysticalagriculture:tertium_farmland', 'mysticalagriculture:imperium_farmland', 'mysticalagriculture:supremium_farmland']
        }

        var condByTier = {}
        for (var t = 0; t <= 6; t++) {
            // 每块耕地支持混铺独立判定：只要对应格子耕地 >= minSoilTier 即可启动该格（1~64 格兼顾 JEI 阶位展示）
            condByTier[t] = new $BlockCondition(false, 1, 64, blockList(ALL_SOILS_BY_MIN_TIER[t]))
        }

        var levelCondByGroup = {
            1: new $MachineLevelCondition(false, 1, 3),
            2: new $MachineLevelCondition(false, 2, 3),
            3: new $MachineLevelCondition(false, 3, 3)
        }

        var manaFluidRl = rl('curvy_magic:mana')
        var hasManaFluid = $BuiltInRegistries.FLUID.containsKey(manaFluidRl)
        var manaFluidObj = hasManaFluid ? $BuiltInRegistries.FLUID.get(manaFluidRl) : null

        var plantingAllowedIds = []
        function addGreenhouseRecipe(recipeId, seedItem, waterMb, manaCost, sourceCost, fePerTick, ticks, outItem, outCount, priority, minSoilTier) {
            plantingAllowedIds.push(seedItem)
            GREENHOUSE_RECIPE_SEED_TIER[recipeId] = minSoilTier
            var tierGroup = recipeTierGroup(minSoilTier)
            var r = event.recipes.cmnh.starlight_greenhouse()
                .duration(ticks)
                .priority(priority)
                .chance(0.0, function (b) { b.inputItems(seedItem) })
                .inputFluids($SizedFluidIngredient.of($Fluids.WATER, waterMb))
                .perTick(function (b) { b.inputFE(fePerTick) })
                .outputItems(outCount + 'x ' + outItem)
                .addCondition(levelCondByGroup[tierGroup])
                .addCondition(condByTier[minSoilTier])
            if (manaFluidObj && manaCost > 0) {
                r.inputFluids($SizedFluidIngredient.of(manaFluidObj, manaCost))
            }
            if (sourceCost > 0) {
                r.inputSource(sourceCost)
            }
            r.id(recipeId)
        }

        // 0 阶基础作物为 1× 基准（125 mB 水 / 125 Mana / 25 Source / 64 FE/t）；
        // 1~6 阶神秘农业种子按 2^阶位 指数翻倍（2× / 4× / 8× / 16× / 32× / 最高 64×），并开放 6 阶种子进大型温室
        var BASE_GH_WATER = 125
        var BASE_GH_MANA = 125
        var BASE_GH_SOURCE = 25
        var BASE_GH_FE_PER_TICK = 64

        var maCount = 0
        $CropRegistry.getInstance().getCrops().forEach(function (crop) {
            if (!crop.isEnabled()) return
            var seedObj = crop.getSeedsItem()
            var essenceObj = crop.getEssenceItem()
            if (!seedObj || !essenceObj) return
            var seedId = String($BuiltInRegistries.ITEM.getKey(seedObj))
            var essenceId = String($BuiltInRegistries.ITEM.getKey(essenceObj))
            if (!seedId || seedId === 'minecraft:air' || !essenceId || essenceId === 'minecraft:air') return
            var tierVal = Math.max(1, Math.min(6, Number(crop.getTier().getValue())))
            var tierCostMult = 1 << tierVal // 1阶=2×, 2阶=4×, 3阶=8×, 4阶=16×, 5阶=32×, 6阶=64×
            var cropPath = String(crop.getId().getPath())
            addGreenhouseRecipe(
                'cmnh:greenhouse/ma_' + cropPath,
                seedId,
                BASE_GH_WATER * tierCostMult,
                BASE_GH_MANA * tierCostMult,
                BASE_GH_SOURCE * tierCostMult,
                BASE_GH_FE_PER_TICK * tierCostMult,
                600,
                essenceId,
                2,
                10,
                tierVal
            )
            maCount++
        })

        var vanillaCrops = [
            ['wheat', 'minecraft:wheat_seeds', 'minecraft:wheat', 8],
            ['carrot', 'minecraft:carrot', 'minecraft:carrot', 8],
            ['potato', 'minecraft:potato', 'minecraft:potato', 8],
            ['beetroot', 'minecraft:beetroot_seeds', 'minecraft:beetroot', 8],
            ['melon', 'minecraft:melon_seeds', 'minecraft:melon_slice', 12],
            ['pumpkin', 'minecraft:pumpkin_seeds', 'minecraft:pumpkin', 4],
            ['sugar_cane', 'minecraft:sugar_cane', 'minecraft:sugar_cane', 12],
            ['bamboo', 'minecraft:bamboo', 'minecraft:bamboo', 16],
            ['cactus', 'minecraft:cactus', 'minecraft:cactus', 8],
            ['sweet_berries', 'minecraft:sweet_berries', 'minecraft:sweet_berries', 12],
            ['glow_berries', 'minecraft:glow_berries', 'minecraft:glow_berries', 8],
            ['nether_wart', 'minecraft:nether_wart', 'minecraft:nether_wart', 8],
            ['cocoa', 'minecraft:cocoa_beans', 'minecraft:cocoa_beans', 8],
            ['kelp', 'minecraft:kelp', 'minecraft:kelp', 16],
            ['oak_sapling', 'minecraft:oak_sapling', 'minecraft:oak_log', 12],
            ['spruce_sapling', 'minecraft:spruce_sapling', 'minecraft:spruce_log', 12],
            ['birch_sapling', 'minecraft:birch_sapling', 'minecraft:birch_log', 12],
            ['jungle_sapling', 'minecraft:jungle_sapling', 'minecraft:jungle_log', 12],
            ['acacia_sapling', 'minecraft:acacia_sapling', 'minecraft:acacia_log', 12],
            ['dark_oak_sapling', 'minecraft:dark_oak_sapling', 'minecraft:dark_oak_log', 12],
            ['cherry_sapling', 'minecraft:cherry_sapling', 'minecraft:cherry_log', 12],
            ['sourceberry', 'ars_nouveau:sourceberry_bush', 'ars_nouveau:sourceberry_bush', 8],
            ['blue_archwood', 'ars_nouveau:blue_archwood_sapling', 'ars_nouveau:blue_archwood_log', 12],
            ['red_archwood', 'ars_nouveau:red_archwood_sapling', 'ars_nouveau:red_archwood_log', 12],
            ['green_archwood', 'ars_nouveau:green_archwood_sapling', 'ars_nouveau:green_archwood_log', 12],
            ['purple_archwood', 'ars_nouveau:purple_archwood_sapling', 'ars_nouveau:purple_archwood_log', 12],
            ['datura', 'occultism:datura_seeds', 'occultism:datura', 8],
            ['blood_sapling', 'animusnv:blood_sapling', 'animusnv:blood_wood', 12]
        ]
        for (var vc = 0; vc < vanillaCrops.length; vc++) {
            var entry = vanillaCrops[vc]
            if (!Item.exists(entry[1]) || !Item.exists(entry[2])) continue
            addGreenhouseRecipe(
                'cmnh:greenhouse/crop_' + entry[0],
                entry[1], BASE_GH_WATER, BASE_GH_MANA, BASE_GH_SOURCE, BASE_GH_FE_PER_TICK, 600, entry[2], entry[3], 0, 0
            )
        }

        // 血魔法 × 血魂苏生灵植进阶温室培育（T2 初级耕地：虚弱血命果 & 气血树苗产气血核心；T3 中级耕地：饱满血命果）
        var bloodMagicCrops = [
            ['weak_tau', 'neovitae:weak_tau', 'neovitae:weak_tau', 6, 2],
            ['bloodwood_core', 'animusnv:blood_sapling', 'animusnv:blood_core', 2, 2],
            ['strong_tau', 'neovitae:strong_tau', 'neovitae:strong_tau', 4, 3]
        ]
        for (var bmc = 0; bmc < bloodMagicCrops.length; bmc++) {
            var bEntry = bloodMagicCrops[bmc]
            if (!Item.exists(bEntry[1]) || !Item.exists(bEntry[2])) continue
            var bTier = bEntry[4]
            var bMult = 1 << bTier
            addGreenhouseRecipe(
                'cmnh:greenhouse/blood_' + bEntry[0],
                bEntry[1],
                BASE_GH_WATER * bMult,
                BASE_GH_MANA * bMult,
                BASE_GH_SOURCE * bMult,
                BASE_GH_FE_PER_TICK * bMult,
                600,
                bEntry[2],
                bEntry[3],
                5,
                bTier
            )
        }

        // 同步刷新种植仓种子白名单（确保与所有星穹温室配方 100% 一致，含 /reload 热重载）
        try {
            if (global.CMNH_PLANTING_TRAIT_REF && global.CMNH_PLANTING_TRAIT_REF.containsKey('trait')) {
                var pTrait = global.CMNH_PLANTING_TRAIT_REF.get('trait')
                var pf = pTrait.getItemFilterSettings()
                pf.setEnable(true)
                pf.setWhitelist(true)
                pf.setMatchComponent(false)
                pf.getFilterItems().clear()
                var seenSeeds = {}
                for (var pi = 0; pi < plantingAllowedIds.length; pi++) {
                    var psId = plantingAllowedIds[pi]
                    if (seenSeeds[psId]) continue
                    seenSeeds[psId] = true
                    var psRl = rl(psId)
                    if ($BuiltInRegistries.ITEM.containsKey(psRl)) {
                        pf.getFilterItems().add(new $ItemStack($BuiltInRegistries.ITEM.get(psRl)))
                    }
                }
            }
        } catch (pfErr) {
            console.warn('[CMNH MBD2 Planting Filter Sync] ' + pfErr)
        }

        // 8. 神秘农业全阶位种子配方升级（T1~T2 保留 1+8，T3~T6 升级为双环 1+16 跨模组联动）+ MBD2 JEI 分页镜像
        function pickExistingItem(primaryId, fallbackId) {
            if (Item.exists(primaryId)) return primaryId
            if (fallbackId && Item.exists(fallbackId)) return fallbackId
            return primaryId
        }

        function buildOuterTierExtras(tier) {
            var quads = null
            if (tier === 3) {
                quads = [
                    'create:brass_ingot',
                    'botania:manasteel_ingot',
                    'ars_nouveau:source_gem',
                    pickExistingItem('neovitae:tabula_robur', 'create:electron_tube')
                ]
            } else if (tier === 4) {
                quads = [
                    'create:precision_mechanism',
                    'mekanism:alloy_infused',
                    'botania:elementium_ingot',
                    pickExistingItem('neovitae:tabula_animata', 'ars_nouveau:source_gem_block')
                ]
            } else if (tier === 5) {
                quads = [
                    'botania:terrasteel_ingot',
                    'mekanism:alloy_reinforced',
                    pickExistingItem('oritech:processing_unit', 'oritech:fluxite'),
                    pickExistingItem('neovitae:tabula_spiritus', 'ars_nouveau:source_gem_block')
                ]
            } else if (tier === 6) {
                quads = [
                    'botania:gaia_ingot',
                    'mekanism:alloy_atomic',
                    pickExistingItem('neovitae:ingot_hellforged', 'oritech:processing_unit'),
                    'mysticalagriculture:awakened_supremium_essence'
                ]
            }
            if (!quads) return []
            var list = []
            for (var i = 0; i < quads.length; i++) {
                list.push(quads[i])
                list.push(quads[i])
            }
            return list
        }

        function toVanillaIngredient(spec) {
            if (!spec) return null
            if (spec instanceof $Ingredient) return spec
            if (typeof spec === 'string') {
                return Ingredient.of(spec)
            }
            return null
        }

        // 将 JSON 原料对象规范化为稳定的去重键（解决 ServerEvents.recipes 阶段 CropComponentIngredient 尚未绑定标签时同类材料未合并问题）
        function canonicalJsonKey(obj) {
            if (obj === null || obj === undefined) return ''
            if (typeof obj === 'string') {
                return obj.charAt(0) === '#' ? ('tag:' + obj.substring(1)) : ('item:' + obj)
            }
            if (Array.isArray(obj)) {
                var arrParts = []
                for (var i = 0; i < obj.length; i++) arrParts.push(canonicalJsonKey(obj[i]))
                return '[' + arrParts.join(',') + ']'
            }
            if (typeof obj === 'object') {
                var keys = Object.keys(obj).sort()
                if (keys.length === 1 && keys[0] === 'item') return 'item:' + String(obj.item)
                if (keys.length === 1 && keys[0] === 'tag') return 'tag:' + String(obj.tag)
                var parts = []
                for (var k = 0; k < keys.length; k++) {
                    parts.push(JSON.stringify(keys[k]) + ':' + canonicalJsonKey(obj[keys[k]]))
                }
                return '{' + parts.join(',') + '}'
            }
            return String(obj)
        }

        // 从神秘农业 JSON 原料还原原生 Ingredient（作为 orig.getAltarIngredient() 不存在时的兜底）
        function resolveIngredientFromJson(obj) {
            if (!obj) return null
            if (typeof obj === 'string') return Ingredient.of(obj)
            if (obj.item) return Ingredient.of(String(obj.item))
            if (obj.tag) return Ingredient.of('#' + String(obj.tag))
            if (obj.type === 'mysticalagriculture:crop_component' && obj.crop) {
                var crop = $CropRegistry.getInstance().getCropById(rl(String(obj.crop)))
                if (crop) {
                    var comp = String(obj.component || '')
                    if (comp === 'seed') {
                        try {
                            var cType = crop.getType()
                            if (cType && cType.getCraftingSeed) {
                                var seedBase = cType.getCraftingSeed()
                                if (seedBase) return Ingredient.of(String($BuiltInRegistries.ITEM.getKey(seedBase)))
                            }
                        } catch (e) {
                            // fall through
                        }
                        return Ingredient.of('mysticalagriculture:prosperity_seed_base')
                    } else if (comp === 'essence') {
                        var ess = crop.getEssenceItem()
                        if (ess) return Ingredient.of(String($BuiltInRegistries.ITEM.getKey(ess)))
                    } else if (comp === 'material') {
                        try {
                            var mat = crop.getCraftingMaterial()
                            if (mat) return mat
                        } catch (e2) {
                            // fall through
                        }
                    }
                }
            }
            return null
        }

        // 从原版 InfusionRecipe / AwakeningRecipe 安全获取中心主料（InfusionRecipe#getIngredients() 不含中心 input！）
        function extractAltarCenterIngredient(orig, raw, jList, rawIngCount) {
            var center = null
            if (orig && typeof orig.getAltarIngredient === 'function') {
                try { center = orig.getAltarIngredient() } catch (e1) {}
            }
            if ((!center || center.isEmpty()) && orig && typeof orig.getInput === 'function') {
                try { center = orig.getInput() } catch (e2) {}
            }
            if ((!center || center.isEmpty()) && jList && jList.size() === rawIngCount + 1) {
                center = jList.get(0)
            }
            if (!center || center.isEmpty()) {
                center = resolveIngredientFromJson(raw ? raw.input : null)
            }
            return center
        }

        function describeIngredientForLog(ing, fallbackKey) {
            try {
                if (ing && ing.getItems) {
                    var stacks = ing.getItems()
                    if (stacks && stacks.length > 0) {
                        return String($BuiltInRegistries.ITEM.getKey(stacks[0].getItem()))
                    }
                }
            } catch (e) {
                // fall through
            }
            return fallbackKey || 'ingredient'
        }

        function tryGetIngredientItemKey(ing) {
            try {
                var stacks = ing.getItems()
                if (stacks && stacks.length > 0) {
                    var ids = []
                    var lim = Math.min(stacks.length, 8)
                    for (var i = 0; i < lim; i++) {
                        ids.push(String($BuiltInRegistries.ITEM.getKey(stacks[i].getItem())))
                    }
                    if (stacks.length === 1) return 'item:' + ids[0]
                    return 'items:' + stacks.length + ':' + ids.join('|')
                }
            } catch (e) {
                // ignore unbound tags or custom ingredients before tag bind
            }
            return null
        }

        function ingredientsEquivalent(a, aItemKey, aJsonKey, b, bItemKey, bJsonKey) {
            if (aJsonKey && bJsonKey && aJsonKey === bJsonKey) return true
            if (a === b) return true
            try {
                if (a.equals(b)) return true
            } catch (e) {
                // ignore
            }
            return aItemKey !== null && bItemKey !== null && aItemKey === bItemKey
        }

        // 支持混合传入 { ing, key }、原生 Ingredient 或物品 ID 字符串，按规范 JSON 键 + Ingredient.equals + itemKey 合并数量
        function groupIngredients(specList) {
            var entries = []
            for (var i = 0; i < specList.length; i++) {
                var rawSpec = specList[i]
                if (!rawSpec) continue
                var ing = null
                var jsonKey = null
                if (typeof rawSpec === 'string') {
                    ing = toVanillaIngredient(rawSpec)
                    jsonKey = canonicalJsonKey(rawSpec)
                } else if (rawSpec instanceof $Ingredient) {
                    ing = rawSpec
                } else if (rawSpec.ing) {
                    ing = toVanillaIngredient(rawSpec.ing)
                    jsonKey = rawSpec.key || null
                }
                if (!ing) continue
                try {
                    if (ing.isEmpty()) continue
                } catch (e) {
                    // keep non-empty fallback
                }
                var itemKey = tryGetIngredientItemKey(ing)
                var merged = false
                for (var eIdx = 0; eIdx < entries.length; eIdx++) {
                    if (ingredientsEquivalent(ing, itemKey, jsonKey, entries[eIdx].ing, entries[eIdx].itemKey, entries[eIdx].jsonKey)) {
                        entries[eIdx].count += 1
                        merged = true
                        break
                    }
                }
                if (!merged) {
                    entries.push({ ing: ing, itemKey: itemKey, jsonKey: jsonKey, count: 1 })
                }
            }
            var res = []
            for (var j = 0; j < entries.length; j++) {
                res.push(new $SizedIngredient(entries[j].ing, entries[j].count))
            }
            return res
        }

        var infusionSnapshots = []
        var infParseErrors = 0
        event.forEachRecipe({ type: 'mysticalagriculture:infusion' }, function (r) {
            try {
                var orig = (typeof r.getOriginalRecipe === 'function') ? r.getOriginalRecipe() : r.originalRecipe
                if (!orig) return
                var raw = JSON.parse(String(r.json))
                if (!raw || !raw.result) return
                var outId = raw.result.id || raw.result.item
                if (!outId) return
                var outCount = Number(raw.result.count || 1)
                var jList = orig.getIngredients()
                var rawIngs = Array.isArray(raw.ingredients) ? raw.ingredients : []
                if (!jList || jList.size() === 0) return

                // 精确提取中心主料（InfusionRecipe#getAltarIngredient() 返回 this.input，getIngredients() 仅含外围 8 辅料！）
                var centerIng = extractAltarCenterIngredient(orig, raw, jList, rawIngs.length)
                if (!centerIng || centerIng.isEmpty()) return

                // 若 jList 包含中心（长度 = rawIngs.length + 1）则从索引 1 开始取外围；否则全量（0..size-1）均为外围！
                var startIdx = (rawIngs.length > 0 && jList.size() === rawIngs.length + 1) ? 1 : 0
                var outerIngs = []
                var outerEntries = []
                for (var i = startIdx; i < jList.size(); i++) {
                    var oi = jList.get(i)
                    if (!oi || oi.isEmpty()) continue
                    var rawObj = (i - startIdx < rawIngs.length) ? rawIngs[i - startIdx] : null
                    outerIngs.push(oi)
                    outerEntries.push({ ing: oi, key: rawObj ? canonicalJsonKey(rawObj) : null })
                }
                infusionSnapshots.push({
                    id: String(r.getId()),
                    outId: outId,
                    outCount: outCount,
                    centerIng: centerIng,
                    centerKey: canonicalJsonKey(raw.input),
                    outerIngs: outerIngs,
                    outerEntries: outerEntries
                })
            } catch (err) {
                if (infParseErrors < 5) {
                    console.warn('[CMNH MBD2] Failed to read infusion recipe ' + r.getId() + ': ' + err)
                }
                infParseErrors++
            }
        })

        // 仅从 $CropRegistry 补录 13 个 mysticalcustomization:* 新增矿物资源作物，防止误收 MA 原生条件跳过作物
        var CUSTOM_MINERAL_INFUSION_CROPS = {
            'mysticalcustomization:black_quartz': true,
            'mysticalcustomization:cast_iron': true,
            'mysticalcustomization:coal_coke': true,
            'mysticalcustomization:lithium': true,
            'mysticalcustomization:plastic': true,
            'mysticalcustomization:dawnstone': true,
            'mysticalcustomization:ember_shard': true,
            'mysticalcustomization:ice_shard': true,
            'mysticalcustomization:desh': true,
            'mysticalcustomization:pink_slime': true,
            'mysticalcustomization:ostrum': true,
            'mysticalcustomization:calorite': true,
            'mysticalcustomization:etrium': true
        }
        var coveredSeedIds = {}
        for (var csi = 0; csi < infusionSnapshots.length; csi++) {
            if (infusionSnapshots[csi] && infusionSnapshots[csi].outId) {
                coveredSeedIds[infusionSnapshots[csi].outId] = true
            }
        }
        var cropRegistryAdded = 0
        $CropRegistry.getInstance().getCrops().forEach(function (crop) {
            try {
                if (!crop || !crop.isEnabled()) return
                var cropIdObj = crop.getId()
                if (!cropIdObj) return
                var fullCropId = String(cropIdObj)
                if (!CUSTOM_MINERAL_INFUSION_CROPS[fullCropId]) return
                var cropPath = String(cropIdObj.getPath())
                if (!cropPath) return

                var cropType = crop.getType()
                if (!cropType) return
                var cropTypeId = (typeof cropType.getId === 'function')
                    ? String(cropType.getId())
                    : ((typeof cropType.getName === 'function') ? String(cropType.getName()) : '')
                if (cropTypeId !== 'mysticalagriculture:resource' && cropTypeId !== 'resource') return

                var seedItem = crop.getSeedsItem()
                if (!seedItem) return
                var seedId = String($BuiltInRegistries.ITEM.getKey(seedItem))
                if (!seedId || seedId === 'minecraft:air' || coveredSeedIds[seedId]) return

                var tierObj = crop.getTier()
                if (!tierObj) return
                var tierVal = Number(tierObj.getValue())
                if (tierVal < 1 || tierVal > 6) return

                var tierEssence = (typeof tierObj.getEssence === 'function')
                    ? tierObj.getEssence()
                    : ((typeof tierObj.getEssenceItem === 'function') ? tierObj.getEssenceItem() : null)
                if (!tierEssence) return
                var tierEssenceId = String($BuiltInRegistries.ITEM.getKey(tierEssence))
                if (!tierEssenceId || tierEssenceId === 'minecraft:air') return

                var craftingSeed = cropType.getCraftingSeed()
                if (!craftingSeed) return
                var craftingSeedId = String($BuiltInRegistries.ITEM.getKey(craftingSeed))
                if (!craftingSeedId || craftingSeedId === 'minecraft:air') return

                var craftMat = crop.getCraftingMaterial()
                if (!craftMat || craftMat.isEmpty()) return

                var centerIng = toVanillaIngredient(craftingSeedId)
                if (!centerIng || centerIng.isEmpty()) return
                var tierEssIng = toVanillaIngredient(tierEssenceId)
                if (!tierEssIng || tierEssIng.isEmpty()) return

                var outerIngs = [
                    craftMat, craftMat, craftMat, craftMat,
                    tierEssenceId, tierEssenceId, tierEssenceId, tierEssenceId
                ]
                var outerEntries = [
                    { ing: craftMat, key: 'crop_mat:' + cropPath },
                    { ing: craftMat, key: 'crop_mat:' + cropPath },
                    { ing: craftMat, key: 'crop_mat:' + cropPath },
                    { ing: craftMat, key: 'crop_mat:' + cropPath },
                    { ing: tierEssIng, key: 'item:' + tierEssenceId },
                    { ing: tierEssIng, key: 'item:' + tierEssenceId },
                    { ing: tierEssIng, key: 'item:' + tierEssenceId },
                    { ing: tierEssIng, key: 'item:' + tierEssenceId }
                ]
                infusionSnapshots.push({
                    id: 'cmnh:crop_registry_infusion/' + cropPath,
                    customSafeId: 'ma_' + cropPath,
                    fromCropRegistry: true,
                    outId: seedId,
                    outCount: 1,
                    centerIng: centerIng,
                    centerKey: 'item:' + craftingSeedId,
                    outerIngs: outerIngs,
                    outerEntries: outerEntries
                })
                coveredSeedIds[seedId] = true
                cropRegistryAdded++
            } catch (crErr) {
                console.warn('[CMNH MBD2] Failed to build crop registry infusion recipe: ' + crErr)
            }
        })
        if (cropRegistryAdded > 0) {
            console.info('[CMNH MBD2] Synthesized ' + cropRegistryAdded + ' custom resource crop infusion snapshots from CropRegistry.')
        }

        var infMirrored = 0
        var infMirrorErrors = 0
        var bootstrapAwakenedMirrored = false
        var tierStats = { 0: 0, 1: 0, 2: 0, 3: 0, 4: 0, 5: 0, 6: 0 }
        var sampleT2Log = null
        var sampleT4Log = null
        for (var si = 0; si < infusionSnapshots.length; si++) {
            var snap = infusionSnapshots[si]
            if (snap.id === 'cmnh:infusion/bootstrap_awakened_supremium_gemstone') {
                bootstrapAwakenedMirrored = true
            }
            try {
                var tier = SEED_TIER_BY_ITEM[snap.outId] || 0
                tierStats[tier] = (tierStats[tier] || 0) + 1
                var safeId = snap.customSafeId ? snap.customSafeId : snap.id.replace(/[^a-z0-9_]/g, '_')

                if (tier >= 3 && tier <= 6) {
                    // 移除旧 1+8 原版注魔配方，防止玩家只摆内圈 8 料绕过双环 1+16 进阶体系
                    if (!snap.fromCropRegistry) {
                        event.remove({ id: snap.id })
                    }
                    var cfg = SEED_TIER_CONFIG[tier]
                    var extraIds = buildOuterTierExtras(tier)
                    var fullInputs = snap.outerIngs.concat(extraIds)
                    var fullEntries = snap.outerEntries.concat(extraIds)

                    GRAND_INFUSION_RECIPES.push({
                        id: 'cmnh:grand_infusion/' + safeId,
                        center: snap.centerIng,
                        inputs: fullInputs,
                        output: snap.outId,
                        count: snap.outCount,
                        source: cfg.source,
                        mana: cfg.mana,
                        duration: cfg.duration
                    })

                    // 第 0 个输入固定为中心主料（@item_import_0），外围 16 辅料按规范键合并后落入 @item_import_1..8
                    var centerSizedGrand = new $SizedIngredient(toVanillaIngredient(snap.centerIng), 1)
                    var groupedOuterGrand = groupIngredients(fullEntries)
                    var bg = event.recipes.cmnh.starlight_infusion_altar()
                        .duration(cfg.duration)
                        .inputSource(cfg.source)
                        .outputItems(snap.outCount + 'x ' + snap.outId)
                    if (manaFluidObj) {
                        bg.inputFluids($SizedFluidIngredient.of(manaFluidObj, cfg.mana))
                    }
                    bg.inputItems(centerSizedGrand)
                    for (var gg = 0; gg < groupedOuterGrand.length; gg++) {
                        bg.inputItems(groupedOuterGrand[gg])
                    }
                    bg.id('cmnh:mbd2_infusion/' + safeId)
                    infMirrored++

                    if (tier === 4 && !sampleT4Log) {
                        var parts4 = []
                        for (var p4 = 0; p4 < groupedOuterGrand.length; p4++) {
                            parts4.push(groupedOuterGrand[p4].count() + 'x ' + describeIngredientForLog(groupedOuterGrand[p4].ingredient(), ''))
                        }
                        sampleT4Log = snap.outId + ' | center=' + describeIngredientForLog(snap.centerIng, snap.centerKey) + ' | outer(' + fullInputs.length + '->' + groupedOuterGrand.length + ' slots)=[' + parts4.join(', ') + ']'
                    }
                } else {
                    // T1~T2 种子与非种子注魔配方保留原版 1+8，按阶位填准确魔源/魔力
                    var lowCfg = (tier === 2) ? SEED_TIER_CONFIG[2] : SEED_TIER_CONFIG[1]
                    if (snap.fromCropRegistry) {
                        GRAND_INFUSION_RECIPES.push({
                            id: 'cmnh:grand_infusion/' + safeId,
                            center: snap.centerIng,
                            inputs: snap.outerIngs,
                            output: snap.outId,
                            count: snap.outCount,
                            source: lowCfg.source,
                            mana: lowCfg.mana,
                            duration: lowCfg.duration
                        })
                    }
                    var centerSizedLow = new $SizedIngredient(toVanillaIngredient(snap.centerIng), 1)
                    var groupedOuterLow = groupIngredients(snap.outerEntries)
                    var bl = event.recipes.cmnh.starlight_infusion_altar()
                        .duration(lowCfg.duration)
                        .inputSource(lowCfg.source)
                        .outputItems(snap.outCount + 'x ' + snap.outId)
                    if (manaFluidObj) {
                        bl.inputFluids($SizedFluidIngredient.of(manaFluidObj, lowCfg.mana))
                    }
                    bl.inputItems(centerSizedLow)
                    for (var gl = 0; gl < groupedOuterLow.length; gl++) {
                        bl.inputItems(groupedOuterLow[gl])
                    }
                    bl.id('cmnh:mbd2_infusion/' + safeId)
                    infMirrored++

                    if (tier === 2 && !sampleT2Log) {
                        var parts2 = []
                        for (var p2 = 0; p2 < groupedOuterLow.length; p2++) {
                            parts2.push(groupedOuterLow[p2].count() + 'x ' + describeIngredientForLog(groupedOuterLow[p2].ingredient(), ''))
                        }
                        sampleT2Log = snap.outId + ' | center=' + describeIngredientForLog(snap.centerIng, snap.centerKey) + ' | outer(' + snap.outerIngs.length + '->' + groupedOuterLow.length + ' slots)=[' + parts2.join(', ') + ']'
                    }
                }
            } catch (err) {
                if (infMirrorErrors < 5) {
                    console.warn('[CMNH MBD2] Failed to mirror infusion recipe ' + snap.id + ': ' + err)
                }
                infMirrorErrors++
            }
        }

        // event.custom 新增的引导注魔配方没有 datapack 原始对象，显式补入星穹注魔祭坛 JEI 展示防止觉醒终极宝石看起来循环锁死
        if (!bootstrapAwakenedMirrored) {
            var bootCfg = SEED_TIER_CONFIG[1]
            var bBoot = event.recipes.cmnh.starlight_infusion_altar()
                .duration(bootCfg.duration)
                .inputSource(bootCfg.source)
                .outputItems('1x mysticalagriculture:awakened_supremium_gemstone')
            if (manaFluidObj) {
                bBoot.inputFluids($SizedFluidIngredient.of(manaFluidObj, bootCfg.mana))
            }
            bBoot.inputItems('1x mysticalagriculture:supremium_gemstone')
            bBoot.inputItems('4x mysticalagriculture:cognizant_dust')
            bBoot.inputItems('1x mysticalagriculture:air_essence')
            bBoot.inputItems('1x mysticalagriculture:earth_essence')
            bBoot.inputItems('1x mysticalagriculture:water_essence')
            bBoot.inputItems('1x mysticalagriculture:fire_essence')
            bBoot.id('cmnh:mbd2_infusion/cmnh_bootstrap_awakened_supremium_gemstone')
            infMirrored++
        }

        var awkMirrored = 0
        var awkParseErrors = 0
        event.forEachRecipe({ type: 'mysticalagriculture:awakening' }, function (r) {
            try {
                var orig = (typeof r.getOriginalRecipe === 'function') ? r.getOriginalRecipe() : r.originalRecipe
                if (!orig) return
                var raw = JSON.parse(String(r.json))
                if (!raw || !raw.result) return
                var outId = raw.result.id || raw.result.item
                if (!outId) return
                var outCount = Number(raw.result.count || 1)
                var jList = orig.getIngredients()
                var rawIngs = Array.isArray(raw.ingredients) ? raw.ingredients : []
                if (!jList || jList.size() === 0) return

                // AwakeningRecipe#getAltarIngredient() 返回中心主料；getIngredients() 为 8 项交错列表 [ess0, ped0, ess1, ped1, ess2, ped2, ess3, ped3]
                var centerAwkIng = extractAltarCenterIngredient(orig, raw, jList, rawIngs.length)
                if (!centerAwkIng || centerAwkIng.isEmpty()) return

                var outerAwkEntries = []
                if (jList.size() === 8 && rawIngs.length <= 4) {
                    for (var k = 0; k < 4; k++) {
                        var pedIng = jList.get(k * 2 + 1)
                        if (pedIng && !pedIng.isEmpty()) {
                            outerAwkEntries.push({ ing: pedIng, key: (k < rawIngs.length) ? canonicalJsonKey(rawIngs[k]) : null })
                        }
                    }
                } else {
                    for (var m = 0; m < rawIngs.length; m++) {
                        var resolved = resolveIngredientFromJson(rawIngs[m])
                        if (resolved && !resolved.isEmpty()) {
                            outerAwkEntries.push({ ing: resolved, key: canonicalJsonKey(rawIngs[m]) })
                        }
                    }
                }
                var groupedAwkOuter = groupIngredients(outerAwkEntries)
                var b = event.recipes.cmnh.starlight_awakening_altar()
                    .duration(120)
                    .inputSource(4000)
                    .outputItems(outCount + 'x ' + outId)
                if (manaFluidObj) {
                    b.inputFluids($SizedFluidIngredient.of(manaFluidObj, 50000))
                }
                b.inputItems(new $SizedIngredient(toVanillaIngredient(centerAwkIng), 1))
                for (var g = 0; g < groupedAwkOuter.length; g++) {
                    b.inputItems(groupedAwkOuter[g])
                }
                if (Array.isArray(raw.essences)) {
                    for (var e = 0; e < raw.essences.length; e++) {
                        var es = raw.essences[e]
                        if (!es) continue
                        var esId = es.id || es.item
                        if (esId) b.inputItems(Number(es.count || 1) + 'x ' + esId)
                    }
                }
                b.id('cmnh:mbd2_awakening/' + String(r.getId()).replace(/[^a-z0-9_]/g, '_'))
                awkMirrored++
            } catch (err) {
                if (awkParseErrors < 5) {
                    console.warn('[CMNH MBD2] Failed to read awakening recipe ' + r.getId() + ': ' + err)
                }
                awkParseErrors++
            }
        })

        console.info('[CMNH MBD2] Registered ' + maCount + ' MA greenhouse crops, ' + infMirrored + ' infusion JEI entries (T1=' + tierStats[1] + ', T2=' + tierStats[2] + ', T3[1+16]=' + tierStats[3] + ', T4[1+16]=' + tierStats[4] + ', T5[1+16]=' + tierStats[5] + ', T6[1+16]=' + tierStats[6] + ', non-seed=' + tierStats[0] + '), ' + awkMirrored + ' awakening JEI entries.')
        if (sampleT2Log) console.info('[CMNH MBD2 Sample T2] ' + sampleT2Log)
        if (sampleT4Log) console.info('[CMNH MBD2 Sample T4] ' + sampleT4Log)
    })
})()
