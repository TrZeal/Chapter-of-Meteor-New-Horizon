// 外星唱片与无瑕的赛特斯石英母岩：
// 手持 kubejs:alien_music_disc 右键 ae2:flawless_budding_quartz 时：
//   75% 直接破坏母岩（唱片不消耗）；
//   25% 消耗 1 张唱片，并把母岩替换为 ae2:mysterious_cube。
// 注意：KubeJS 7 的 event.cancel() 会抛出 EventExit 立即中止后续代码，
// 因此所有方块修改、扣物品与提示必须在 event.cancel() 之前执行。
BlockEvents.rightClicked(event => {
    if (!event.server) return

    var itemId = String(event.item.id)
    if (itemId != 'kubejs:alien_music_disc') return

    var blockId = String(event.block.id)

    if (
        blockId == 'ae2:flawed_budding_quartz' ||
        blockId == 'ae2:chipped_budding_quartz' ||
        blockId == 'ae2:damaged_budding_quartz'
    ) {
        event.player.setStatusMessage('§c需要「无瑕的赛特斯石英母岩」才能转化！（当前为非无瑕母岩）')
        event.cancel()
        return
    }

    if (blockId != 'ae2:flawless_budding_quartz') return

    if (Math.random() < 0.75) {
        event.block.getDrops().forEach(stack => event.block.popItem(stack))
        event.block.set('minecraft:air')
        event.player.setStatusMessage('§7无瑕母岩崩碎，外星唱片未消耗')
        event.cancel()
        return
    }

    event.item.shrink(1)
    event.block.set('ae2:mysterious_cube')
    event.player.setStatusMessage('§d转化成功！消耗 1 张外星唱片获得神秘方块')
    event.cancel()
})

// 在 JEI 信息页显示外星唱片右键无瑕母岩转化为神秘方块的获取方式
RecipeViewerEvents.addInformation('item', event => {
    event.add('ae2:mysterious_cube', [
        '获取方式：手持「外星唱片」右键「无瑕的赛特斯石英母岩」。',
        '• 25% 概率：消耗 1 张外星唱片，将母岩转化为神秘方块。',
        '• 75% 概率：直接破坏母岩，外星唱片不消耗。',
        '（本包已关闭 AE2 陨石自然生成与气动逆向装配配方）'
    ])
    event.add('kubejs:alien_music_disc', [
        '1. 用于合成 AE2 充能器、压印器、能源接收器（合成后保留不消耗）。',
        '2. 手持右键「无瑕的赛特斯石英母岩」：25% 消耗 1 张唱片转化为神秘方块，75% 直接破坏母岩且不消耗唱片。',
        '建议先造齐三台 AE2 起步机器再去转化母岩。'
    ])
    event.add('ae2:flawless_budding_quartz', [
        '手持「外星唱片」右键可触发转化：25% 消耗 1 张唱片变为神秘方块，75% 直接破坏母岩且不消耗唱片。'
    ])
    event.add('cataclysm:music_disc_the_cataclysmfarer', [
        '亲手击败全部 8 只灾变首领触发进度后自动发放到背包；其余 8 张首领唱片已改为对应首领 100% 必掉。'
    ])
})
