// 禁用并从 JEI 中隐藏神秘农业「种子再处理器」及其处理分页

RecipeViewerEvents.removeEntriesCompletely('item', function (event) {
    event.remove('mysticalagriculture:seed_reprocessor')
})

RecipeViewerEvents.removeCategories(function (event) {
    event.remove('mysticalagriculture:reprocessor')
})

ItemEvents.modifyTooltips(function (event) {
    event.add('mysticalagriculture:seed_reprocessor', ['§c已禁用：请使用星穹温室培育精华。'])
})
