// KubeJS 7 / NeoForge 1.21.1
// 自定义唱片：贴图、模型、语言键与音乐由本包自己的资源提供。
// 歌曲 kubejs:deep_space_static 是 tools/generate_alien_music.py 合成的原创电子音。
const ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
const ResourceKey = Java.loadClass('net.minecraft.resources.ResourceKey')
const Registries = Java.loadClass('net.minecraft.core.registries.Registries')

// 1.21.1 的 jukebox_song 数据通过声音事件注册表引用声音；只写 sounds.json 不够。
StartupEvents.registry('sound_event', event => {
    event.create('deep_space_static').sounds(sound => {
        sound.subtitle('subtitles.kubejs.deep_space_static')
        sound.sound('kubejs:deep_space_static', instance => {
            instance.stream()
        })
    })
})

StartupEvents.registry('item', event => {
    const song = ResourceKey.create(
        Registries.JUKEBOX_SONG,
        ResourceLocation.parse('kubejs:deep_space_static')
    )

    event.create('alien_music_disc')
        .displayName('外星唱片')
        .maxStackSize(1)
        .jukeboxPlayable(song)
})
