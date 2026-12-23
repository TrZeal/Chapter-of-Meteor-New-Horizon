// 小型星穹温室（MMCR 多方块机器定义 + 耕土结构等级系统）
// 温室内部 3x3 中心为水源、外围 8 格为耕土等级槽（cmnh:greenhouse_soil）：
// 无需把耕土放进输入总线，多方块直接识别内部实际摆放的 8 格耕土方块，并按等级自动提供速度/产量/耗电倍率。

(function () {
    var $GH_Boolean = Java.loadClass('java.lang.Boolean')
    var $GH_BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var $GH_BlockStateProps = Java.loadClass('net.minecraft.world.level.block.state.properties.BlockStateProperties')
    var $GH_ControllerBlock = Java.loadClass('cn.howxu.mmcr.internal.block.MachineControllerBlock')

    function syncGreenhouseBulb(ctx) {
        try {
            var lvl = ctx.level()
            if (!lvl) return
            var pos = ctx.controllerPos()
            var ctrlState = lvl.getBlockState(pos)
            if (!ctrlState.hasProperty($GH_ControllerBlock.FACING)) return

            var dirName = String(ctrlState.getValue($GH_ControllerBlock.FACING)).toLowerCase()
            var dx = 0
            var dz = 0
            if (dirName === 'north') dz = 2
            else if (dirName === 'south') dz = -2
            else if (dirName === 'west') dx = 2
            else if (dirName === 'east') dx = -2
            else return

            var bulbPos = new $GH_BlockPos(pos.getX() + dx, pos.getY() + 3, pos.getZ() + dz)
            var bulbState = lvl.getBlockState(bulbPos)
            if (!bulbState.hasProperty($GH_BlockStateProps.LIT)) return
            var descId = String(bulbState.getBlock().getDescriptionId())
            if (descId.indexOf('copper_bulb') === -1) return

            var formed = ctrlState.hasProperty($GH_ControllerBlock.FORMED)
                && String(ctrlState.getValue($GH_ControllerBlock.FORMED)) === 'true'
            var ctrl = ctx.controller()
            var isFreshBulb = descId === 'block.minecraft.copper_bulb'

            // 一旦顶部铜灯自然氧化或被涂蜡，立刻失效结构并熄灭灯体，等待斧头除锈或替换新铜灯
            if (!isFreshBulb) {
                if (formed && ctrl != null) {
                    ctrl.invalidateFormedStructure()
                }
                if (String(bulbState.getValue($GH_BlockStateProps.LIT)) === 'true') {
                    lvl.setBlock(bulbPos, bulbState.setValue($GH_BlockStateProps.LIT, $GH_Boolean.FALSE), 3)
                }
                return
            }

            var activeProp = ctrlState.hasProperty($GH_ControllerBlock.ACTIVE)
                && String(ctrlState.getValue($GH_ControllerBlock.ACTIVE)) === 'true'
            var working = activeProp
                || (ctrl != null && (String(ctrl.isRuntimeActive()) === 'true' || String(ctrl.recipeRuntime().working()) === 'true'))
            var shouldLit = formed && working

            var currentLit = String(bulbState.getValue($GH_BlockStateProps.LIT)) === 'true'
            if (currentLit !== shouldLit) {
                lvl.setBlock(bulbPos, bulbState.setValue($GH_BlockStateProps.LIT, $GH_Boolean.valueOf(shouldLit)), 3)
            }
        } catch (err) {
            console.error('[CMNH Greenhouse Bulb] ' + err)
        }
    }

    MMCREvents.startup(function (event) {
        var api = event.getAPI()

        // 1. 注册温室耕土等级类型
        event.createLevelType('cmnh:greenhouse_soil')
            .displayName('温室耕土等级')
            .register()

        // 2. 注册 8 档耕土方块等级（泥土 → 原版耕地 → 神秘农业 1–5 阶精华耕地 → 6 阶究极精华耕地）
        //    api.modifier(target, scope, value, operation, affectsChance)
        var soilLevels = [
            { id: 'cmnh:soil_dirt',       priority: 1, state: 'minecraft:dirt',                           dur: 1.00, out: 1.0, fe: 1.00 },
            { id: 'cmnh:soil_farmland',   priority: 2, state: 'minecraft:farmland',                       dur: 0.90, out: 1.0, fe: 1.00 },
            { id: 'cmnh:soil_inferium',   priority: 3, state: 'mysticalagriculture:inferium_farmland',    dur: 0.85, out: 1.5, fe: 1.25 },
            { id: 'cmnh:soil_prudentium', priority: 4, state: 'mysticalagriculture:prudentium_farmland',  dur: 0.75, out: 2.0, fe: 1.50 },
            { id: 'cmnh:soil_tertium',    priority: 5, state: 'mysticalagriculture:tertium_farmland',     dur: 0.65, out: 2.5, fe: 2.00 },
            { id: 'cmnh:soil_imperium',   priority: 6, state: 'mysticalagriculture:imperium_farmland',    dur: 0.55, out: 3.0, fe: 3.00 },
            { id: 'cmnh:soil_supremium',  priority: 7, state: 'mysticalagriculture:supremium_farmland',   dur: 0.40, out: 4.0, fe: 4.00 },
            { id: 'cmnh:soil_insanium',   priority: 8, state: 'mysticalagradditions:insanium_farmland',   dur: 0.30, out: 5.0, fe: 6.00 }
        ]

        soilLevels.forEach(function (lvl) {
            var mods = []
            if (lvl.dur !== 1.0) mods.push(api.modifier('duration', 'input', lvl.dur, 'multiply', false))
            if (lvl.out !== 1.0) mods.push(api.modifier('output', 'output', lvl.out, 'multiply', false))
            if (lvl.fe  !== 1.0) mods.push(api.modifier('energy', 'input', lvl.fe, 'multiply', false))

            var builder = event.createLevel(lvl.id)
                .type('cmnh:greenhouse_soil')
                .priority(lvl.priority)
                .state(lvl.state)
            if (mods.length > 0) {
                builder.modifier(api.modifierDefinition(mods))
            }
            builder.register()
        })

        // 3. 注册小型星穹温室机器
        event.createMachine('mmcr:starlight_greenhouse')
            .localizedName('小型星穹温室')
            .recipePool(['mmcr:starlight_greenhouse'])
            .machineBasicBlock('modern_industrialization:steel_machine_casing')
            .allowParallelism(true)
            .maxParallelism(4)
            .controllerTooltip([
                '§a小型半圆雪屋温室（5×4×5）§r',
                '§7MI钢外壳骨架 + 半圆玻璃穹顶 + 顶部未涂蜡铜灯 + 中心水源与8格耕土床§r',
                '§e只需通电、供水并放入种子（不消耗），无需再把耕土放进物品总线。§r',
                '§b内部8格耕土决定可种植阶位与效率：原版作物可用泥土/耕地，1~6阶精华种子需对应阶位及以上精华耕地。§r',
                '§c注意：顶部铜灯仅认未氧化且未涂蜡的原版铜灯，氧化或涂蜡都会停机，需定期除锈维护。§r'
            ])
            .postServerTick(function (ctx) {
                if (!ctx.isDue(2)) return
                syncGreenhouseBulb(ctx)
            })
            .register()
    })
})()
