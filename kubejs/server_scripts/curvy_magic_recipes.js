// Curvy Magic（弯曲管道附属）：植物魔法魔力管道 & 新生魔艺魔源管道合成配方（KubeJS 管理，方便随时平衡）
ServerEvents.recipes(event => {
    // 1. 植物魔法：小型魔力管道（活石 + 魔力钢锭 + 小型流体管道 → 4x 小型魔力管道）
    event.shaped('4x curvy_pipes:small_mana_pipe', [
        'LML',
        'MPM',
        'LML'
    ], {
        L: 'botania:livingrock',
        M: 'botania:manasteel_ingot',
        P: 'curvy_pipes:small_fluid_pipe'
    }).id('cmnh:curvy_magic/small_mana_pipe')

    // 2. 新生魔艺：小型魔源管道（魔源石 + 魔源宝石 + 金锭 + 小型流体管道 → 4x 小型魔源管道）
    event.shaped('4x curvy_pipes:small_source_pipe', [
        'SGS',
        'GPG',
        'SIS'
    ], {
        S: 'ars_nouveau:sourcestone',
        G: 'ars_nouveau:source_gem',
        I: '#c:ingots/gold',
        P: 'curvy_pipes:small_fluid_pipe'
    }).id('cmnh:curvy_magic/small_source_pipe')

    // 3. 4:1 升阶 / 降阶转换链（与 Curvy Pipes 原版管道一致）
    const registerTierChain = (prefix, items) => {
        for (let i = 0; i < items.length - 1; i++) {
            const lower = items[i]
            const upper = items[i + 1]
            // 4 个低阶 → 1 个高阶
            event.shapeless(upper, [lower, lower, lower, lower])
                .id(`cmnh:curvy_magic/${prefix}_up_${i}`)
            // 1 个高阶 → 4 个低阶
            event.shapeless(`4x ${lower}`, [upper])
                .id(`cmnh:curvy_magic/${prefix}_down_${i}`)
        }
    }

    registerTierChain('mana', [
        'curvy_pipes:tiny_mana_pipe',
        'curvy_pipes:small_mana_pipe',
        'curvy_pipes:medium_mana_pipe',
        'curvy_pipes:large_mana_pipe',
        'curvy_pipes:huge_mana_pipe'
    ])

    registerTierChain('source', [
        'curvy_pipes:tiny_source_pipe',
        'curvy_pipes:small_source_pipe',
        'curvy_pipes:medium_source_pipe',
        'curvy_pipes:large_source_pipe',
        'curvy_pipes:huge_source_pipe'
    ])
})
