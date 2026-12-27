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
        event.player.setStatusMessage('§c需要「无瑕的赛特斯石英母岩」才能转化。')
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
