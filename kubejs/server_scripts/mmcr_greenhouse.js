// 小型星穹温室（MMCR 多方块结构、控制器配方、防跳关清理与全作物培育配方）
//
// 结构尺寸：5 宽 (X) × 4 高 (Y) × 5 深 (Z)，原版雪屋风格半圆玻璃穹顶：
//   Y=0 (底座): 5×5 切角圆润地基；正面中央为控制器 C，外圈 11 格 P 可放 MI 钢机壳或任意 MMCR 仓口，
//               中央 3×3 为外围 8 格耕土等级槽 D（自动识别泥土/耕地/神秘农业 1–5 阶精华耕地）+ 中心 1 格水源 W。
//   Y=1 (下壁): 8 根 MI 钢外壳弧形骨架柱 F + 四面透明玻璃窗 G。
//   Y=2 (收腰): 3×3 玻璃收口环 G。
//   Y=3 (顶冠): 十字玻璃穹顶 G + 正中央顶部未涂蜡全新铜灯 L（仅认 minecraft:copper_bulb，氧化或涂蜡均不成型，需定期除锈维护）。

MMCREvents.server(event => {
    const api = event.getAPI()

    const steelCasing = api.block('modern_industrialization:steel_machine_casing')
    const baseOrPort = api.anyOf([
        steelCasing,
        api.anyOfItemInput(),
        api.anyOfItemOutput(),
        api.anyOfFluidInput(),
        api.anyOfEnergyInput(),
        api.parallelControllers()
    ])
    // 耕土直接作为结构等级槽识别（泥土 / 原版耕地 / 神秘农业 1-5 阶精华耕地）
    const soilLevelSlot = api.levelSlot('cmnh:greenhouse_soil')
    const domeGlass = api.tag('c:glass_blocks')
    const centerWater = api.block('minecraft:water')
    // 严格限定为未氧化且未涂蜡的全新铜灯（氧化或涂蜡均不认，形成定期维护/自动化换灯玩法）
    const growLight = api.block('minecraft:copper_bulb')

    // 每个 pattern([...]) 为一个 Z 切片（由后向前 z=0..4，MMCR 基准朝向 SOUTH=+Z，控制器 C 放最后一片 z=4 才能屏幕朝外）
    // 每个切片内 4 行依次为 y=0(底)..y=3(顶)
    event.createStructure('mmcr:starlight_greenhouse')
        .pattern([
            ' PPP ',
            ' FGF ',
            '     ',
            '     '
        ])
        .pattern([
            'PDDDP',
            'F   F',
            ' GGG ',
            '  G  '
        ])
        .pattern([
            'PDWDP',
            'G   G',
            ' G G ',
            ' GLG '
        ])
        .pattern([
            'PDDDP',
            'F   F',
            ' GGG ',
            '  G  '
        ])
        .pattern([
            ' PCP ',
            ' FGF ',
            '     ',
            '     '
        ])
        .controller('C')
        .set('F', steelCasing)
        .set('P', baseOrPort)
        .set('D', soilLevelSlot)
        .set('W', centerWater)
        .set('G', domeGlass)
        .set('L', growLight)
        .build()
})

ServerEvents.recipes(event => {
    const BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    const CropRegistry = Java.loadClass('com.blakebr0.mysticalagriculture.registry.CropRegistry')

    // 1. 屏蔽神秘农业用精华直接合成 AE2 四种压印模板的配方，保护主线“外星唱片→神秘方块”进度
    event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/calculation_press' })
    event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/engineering_press' })
    event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/logic_press' })
    event.remove({ id: 'mysticalagriculture:essence/appliedenergistics2/silicon_press' })

    // 2. 小型星穹温室控制器配方
    event.shaped('mmcr:starlight_greenhouse_controller', [
        'SGL',
        'SPS',
        'SAS'
    ], {
        S: 'modern_industrialization:steel_machine_casing',
        G: '#c:glass_blocks',
        L: 'minecraft:copper_bulb',
        P: 'mysticalagriculture:prosperity_seed_base',
        A: 'modern_industrialization:analog_circuit'
    }).id('cmnh:starlight_greenhouse_controller')

    // Helper: 注册一条 MMCR 小型星穹温室配方（耕土由多方块结构等级自动识别，按种子阶位限制最低耕土等级）
    const addGreenhouseRecipe = (recipeId, seedItem, waterMb, fePerTick, ticks, outItem, outCount, priority, requiredSoilLevel) => {
        const requirements = [
            {
                type: 'minecraft:item',
                io: 'input',
                item: { item: seedItem },
                count: 1,
                consume_chance: 0.0
            },
            {
                type: 'minecraft:fluid',
                io: 'input',
                fluid: { fluid: 'minecraft:water' },
                amount: waterMb
            },
            {
                type: 'neoforge:energy',
                io: 'input',
                fe_per_tick: fePerTick
            },
            {
                type: 'minecraft:item',
                io: 'output',
                stack: { id: outItem, count: outCount },
                chance: 1.0
            }
        ]
        if (requiredSoilLevel) {
            requirements.push({
                type: 'mmcr:level',
                io: 'input',
                level_type: 'cmnh:greenhouse_soil',
                level: requiredSoilLevel
            })
        }
        event.custom({
            type: 'mmcr:machine_recipe',
            recipe_pool: 'mmcr:starlight_greenhouse',
            tick_time: ticks,
            priority: priority,
            parallelized: true,
            requirements: requirements
        }).id(recipeId)
    }

    // 3. 自动为全部已启用的神秘农业/神秘农业扩展作物生成配方，并按作物 Tier 严格绑定最低耕土阶位
    //    Tier 1→下级精华耕地, 2→初级, 3→中级, 4→高级, 5→至高, 6→究极（泥土/普通耕地只能种原版作物）
    const tierToSoilLevel = {
        1: 'cmnh:soil_inferium',
        2: 'cmnh:soil_prudentium',
        3: 'cmnh:soil_tertium',
        4: 'cmnh:soil_imperium',
        5: 'cmnh:soil_supremium',
        6: 'cmnh:soil_insanium'
    }
    let maCount = 0
    const tierCounts = {}
    CropRegistry.getInstance().getCrops().forEach(crop => {
        if (!crop.isEnabled()) return
        const seedObj = crop.getSeedsItem()
        const essenceObj = crop.getEssenceItem()
        if (!seedObj || !essenceObj) return

        const seedId = String(BuiltInRegistries.ITEM.getKey(seedObj))
        const essenceId = String(BuiltInRegistries.ITEM.getKey(essenceObj))
        if (!seedId || seedId === 'minecraft:air' || !essenceId || essenceId === 'minecraft:air') return

        const tierVal = Number(crop.getTier().getValue())
        const requiredSoil = tierToSoilLevel[tierVal] || (tierVal > 6 ? 'cmnh:soil_insanium' : 'cmnh:soil_inferium')
        const cropPath = String(crop.getId().getPath())

        // 基础：1 种子(不耗) + 250 mB 水 + 128 FE/t，100 tick(5s) 产出 2 精华
        // 换对应/更高级精华耕地后自动满足阶位门槛并享受速度与产量倍率
        addGreenhouseRecipe(
            `cmnh:greenhouse/ma/${cropPath}`,
            seedId,
            250,
            128,
            100,
            essenceId,
            2,
            10 + tierVal,
            requiredSoil
        )
        maCount++
        tierCounts[tierVal] = (tierCounts[tierVal] || 0) + 1
    })

    // 4. 常见原版作物温室培育（不限耕土阶位，泥土/原版耕地即可）
    const vanillaCrops = [
        ['wheat', 'minecraft:wheat_seeds', 'minecraft:wheat', 4],
        ['carrot', 'minecraft:carrot', 'minecraft:carrot', 4],
        ['potato', 'minecraft:potato', 'minecraft:potato', 4],
        ['beetroot', 'minecraft:beetroot_seeds', 'minecraft:beetroot', 4],
        ['sugar_cane', 'minecraft:sugar_cane', 'minecraft:sugar_cane', 4],
        ['bamboo', 'minecraft:bamboo', 'minecraft:bamboo', 6],
        ['nether_wart', 'minecraft:nether_wart', 'minecraft:nether_wart', 4],
        ['oak_log', 'minecraft:oak_sapling', 'minecraft:oak_log', 6],
        ['spruce_log', 'minecraft:spruce_sapling', 'minecraft:spruce_log', 6]
    ]
    vanillaCrops.forEach(([key, seed, out, count]) => {
        addGreenhouseRecipe(
            `cmnh:greenhouse/vanilla/${key}`,
            seed,
            200,
            64,
            80,
            out,
            count,
            5,
            null
        )
    })

    console.info(`[CMNH Greenhouse] Registered ${maCount} Mystical Agriculture crops (${JSON.stringify(tierCounts)}) + ${vanillaCrops.length} vanilla crops with soil tier gating`)
})

// 拆掉温室控制器时，顺手把顶部亮着的铜灯熄灭
;(function () {
    var $GH_Boolean = Java.loadClass('java.lang.Boolean')
    var $GH_BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var $GH_BlockStateProps = Java.loadClass('net.minecraft.world.level.block.state.properties.BlockStateProperties')
    var $GH_ControllerBlock = Java.loadClass('cn.howxu.mmcr.internal.block.MachineControllerBlock')

    BlockEvents.broken('mmcr:starlight_greenhouse_controller', function (event) {
        try {
            var lvl = event.level
            if (lvl.isClientSide()) return
            var state = event.block.blockState
            if (!state.hasProperty($GH_ControllerBlock.FACING)) return
            var dirName = String(state.getValue($GH_ControllerBlock.FACING)).toLowerCase()
            var dx = 0
            var dz = 0
            if (dirName === 'north') dz = 2
            else if (dirName === 'south') dz = -2
            else if (dirName === 'west') dx = 2
            else if (dirName === 'east') dx = -2
            else return
            var pos = event.block.pos
            var bulbPos = new $GH_BlockPos(pos.getX() + dx, pos.getY() + 3, pos.getZ() + dz)
            var bulbState = lvl.getBlockState(bulbPos)
            if (!bulbState.hasProperty($GH_BlockStateProps.LIT)) return
            if (String(bulbState.getBlock().getDescriptionId()).indexOf('copper_bulb') === -1) return
            if (String(bulbState.getValue($GH_BlockStateProps.LIT)) === 'true') {
                lvl.setBlock(bulbPos, bulbState.setValue($GH_BlockStateProps.LIT, $GH_Boolean.FALSE), 3)
            }
        } catch (err) {
            console.error('[CMNH Greenhouse Bulb] ' + err)
        }
    })
})()
