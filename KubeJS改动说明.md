# KubeJS 进度、配方与任务书改动

> 实施日期：2026-12-21  
> 适用范围：Chapter of Meteor: New Horizon 的 KubeJS 7 / NeoForge 1.21.1 脚本。  
> 本次只改整合包脚本、自定义物品和所需前置模组，不修改 CMNHcore 模组本体。

> 同一天曾追加 X 光块转化与 ReXray 矿脉禁用，随后按用户要求**全部撤销**：ReXray 模组、X 光块右键脚本、ReXray 群系覆盖、AE2 陨石禁用覆盖均已删除；神秘方块改为手持外星唱片右键无瑕的赛特斯石英母岩：75% 破坏母岩、25% 消耗唱片并转化为神秘方块（见第十五节，第八/九节为历史记录）。另将外星唱片点唱机歌曲从灾变原曲改为本包原创合成的《KubeJS 合成器 - 深空静电》（见第十节）。

> 再追加：配套的 FTB Quests 任务书已实装，首版 8 章 281 个任务，后按 ATM10 风格重构为 8 章 290 个任务；为核验终章的权能三证与最终制作，`CMNHcore` 升级到 0.10.15 并新增四个隐藏见证进度（见第十一节和 [`docs/FTBQuests任务书实装说明.md`](docs/FTBQuests任务书实装说明.md)）。

## 一、这次改动形成了怎样的流程

目标是让权能体系更贵、更有阶段感，并把三条必经路线串起来：

```text
原版生存
  └─ 现代工业化：炼钢 → 钢机壳 → 新压力管配方
       └─ 气动工艺：印刷电路板 / 高级压力管

原版生存
  └─ 灾变：击败全部 Boss、收齐 9 张唱片
       └─ 合成「外星唱片」

        气动工艺 + 外星唱片
              └─ AE2 三台起步机器 → AE2 中后期
                   └─ 权能端口 / 驱动器 / 终端 / 权能单元 / 九张权能卡
                        └─ 九卡归一，亲手合成通用创造单元
```

核心约束：

- **现代化工业开局**：不改现代工业化自身的进度，只让气动工艺的基础材料「压力管」必须使用现代工业化的钢机壳。
- **气动工艺是必经线**：AE2 的三台起步机器需要气动工艺的印刷电路板；终局消耗的御风权能卡也需要印刷电路板和高级压力管。
- **使用 AE2 的前置**：击败灾变全部 Boss、集齐九张灾变唱片并合成外星唱片。三台 AE2 起步机器的普通配方全部替换。
- **终局必须亲手制作**：通用创造单元只能由九张权能卡各一张合成，没有捷径配方，也不会由脚本直接发放。

## 二、新增或修改的文件

| 路径 | 用途 |
| --- | --- |
| [`kubejs/startup_scripts/alien_music_disc.js`](kubejs/startup_scripts/alien_music_disc.js) | 用 KubeJS 注册自定义物品 `kubejs:alien_music_disc` 与声音事件 `kubejs:deep_space_static`，并绑定原创点唱机歌曲 |
| [`kubejs/data/kubejs/jukebox_song/deep_space_static.json`](kubejs/data/kubejs/jukebox_song/deep_space_static.json) | 点唱机歌曲数据：声音事件 `kubejs:deep_space_static`、时长 24 秒、比较器输出 15 |
| [`kubejs/assets/kubejs/sounds.json`](kubejs/assets/kubejs/sounds.json) | 声音事件 `kubejs:deep_space_static`：`record` 类别、字幕与流式播放的 Ogg 音频 |
| [`kubejs/assets/kubejs/sounds/deep_space_static.ogg`](kubejs/assets/kubejs/sounds/deep_space_static.ogg) | 本包原创合成的 24 秒 44.1 kHz 立体声 Ogg Vorbis 曲目，538350 字节 |
| [`tools/generate_alien_music.py`](tools/generate_alien_music.py) | 可重复运行的纯合成生成器，用 NumPy 数学波形与固定种子噪声生成曲目，再调用 ffmpeg 编码 |
| [`kubejs/server_scripts/simcreative_progression_recipes.js`](kubejs/server_scripts/simcreative_progression_recipes.js) | 移除旧配方及气动工艺的逆向装配配方，新增外星唱片、压力管、AE2 门槛配方与权能全套配方 |
| ~~`kubejs/server_scripts/alien_disc_mysterious_cube.js`~~ | 已删除：X 光块右键转化脚本，随 ReXray 一起移除 |
| ~~`kubejs/data/rexray/neoforge/biome_modifier/*.json`~~ | 已删除：ReXray 三组群系覆盖；模组本体也已从实例移除 |
| ~~`kubejs/data/ae2/worldgen/structure_set/meteorite.json`~~ | 已删除：恢复 AE2 原版陨石自然生成 |
| [`kubejs/assets/kubejs/textures/item/alien_music_disc.png`](kubejs/assets/kubejs/textures/item/alien_music_disc.png) | 16×16 紫白外星唱片贴图 |
| [`kubejs/assets/kubejs/models/item/alien_music_disc.json`](kubejs/assets/kubejs/models/item/alien_music_disc.json) | 物品模型 |
| [`kubejs/assets/kubejs/lang/zh_cn.json`](kubejs/assets/kubejs/lang/zh_cn.json)、[`en_us.json`](kubejs/assets/kubejs/lang/en_us.json) | 唱片中英文名称、点唱机歌曲名与字幕 |
| [`kubejs/data/minecraft/tags/item/music_discs.json`](kubejs/data/minecraft/tags/item/music_discs.json) | 将外星唱片加入 `#minecraft:music_discs` |
| [`README.md`](README.md) | 在「魔改」一节添加入口 |

游戏实际读取的是实例目录中的 `kubejs/`；仓库中的上述文件是供版本管理和分发使用的同步副本。仅同步仓库不会自动安装到别的实例，仍需复制到对应实例；Cataclysm、Lionfish API 和 Curios 也需处于已安装、启用状态。

## 三、阶段门槛

### 3.1 现代工业化 → 压力管

- 移除 PneumaticCraft 原版的 `pneumaticcraft:pressure_tube` 配方（原为 2 压缩铁锭 + 1 玻璃，产出 8 个）。
- 新配方：2 个 `#c:ingots/compressed_iron` + 1 个 `#c:glass_blocks` + 1 个 `modern_industrialization:steel_machine_casing`，产出 **8 个压力管**。

压缩铁原有的气动工艺获取方式不受影响，但合成压力管必须先在现代化工业化中炼钢并制作钢机壳；而压力管是展开大多数气动工艺机器的起点。

### 3.2 灾变九唱片 → 外星唱片

`kubejs:alien_music_disc` 的合成配方是固定 3×3 摆放的消耗配方：以下九张唱片各消耗 1 张，产出 1 张外星唱片。

| 3×3 摆放 | 第 1 列 | 第 2 列 | 第 3 列 |
| --- | --- | --- | --- |
| 第 1 行 | `cataclysm:music_disc_ancient_remnant` | `cataclysm:music_disc_ender_guardian` | `cataclysm:music_disc_ignis` |
| 第 2 行 | `cataclysm:music_disc_maledictus` | `cataclysm:music_disc_netherite_monstrosity` | `cataclysm:music_disc_scylla` |
| 第 3 行 | `cataclysm:music_disc_the_cataclysmfarer` | `cataclysm:music_disc_the_harbinger` | `cataclysm:music_disc_the_leviathan` |

第九张 `cataclysm:music_disc_the_cataclysmfarer` 由 Cataclysm 3.33 自身在完成 `cataclysm:kill_all_bosses` 进度时发放。实测中撤销再重新授予该进度，物品栏里只增加一张；不要另加脚本重复发放，否则会变成两张。

### 3.3 外星唱片 + 气动电路板 → AE2

移除 AE2 原版的 `ae2:charger`、`ae2:inscriber` 和 `ae2:energy_acceptor` 常规配方（共 5 个配方文件，能量接收器有普通与备用两种）。三台机器的新配方如下：

| 产物 | 其他材料 | 共享门槛材料 | 备注 |
| --- | --- | --- | --- |
| `ae2:charger` ×1 | 铁锭 ×5（`#c:ingots/iron`）、铜锭 ×2 | 印刷电路板 ×1、外星唱片 ×1 | 外星唱片不消耗 |
| `ae2:inscriber` ×1 | 铁锭 ×4、活塞 ×2、铜锭 ×1 | 印刷电路板 ×1、外星唱片 ×1 | 外星唱片不消耗 |
| `ae2:energy_acceptor` ×1 | 铁锭 ×4、石英玻璃 ×2、铜锭 ×1 | 印刷电路板 ×1、外星唱片 ×1 | 外星唱片不消耗 |

三台机器都使用 `.keepIngredient('kubejs:alien_music_disc')`：同一张外星唱片可以依次制作三台起步机器，不会每台各吞一张。三台机器分别对应 AE2 的充能、压印和接入电网，缺少任一台都难以正常发展 AE2，因此正常流程需要先完成灾变和气动工艺。

### 3.4 权能全套配方

以下材料数量均按单个产物计。表格中的 `ae2:quartz_glass`、处理器、存储组件、印刷电路板等均使用模组原始物品 ID。

#### 基础硬件与能量单元

| 产物 | 材料 |
| --- | --- |
| `simcreative:binding_card` ×1 | 纸 ×1、金锭 ×1、福鲁伊克斯水晶 ×1、充能赛特斯石英水晶 ×1（无序合成） |
| `simcreative:authority_port` ×1 | 石英玻璃 ×4、铁锭 ×2、`ae2:formation_core` ×1、`ae2:calculation_processor` ×1、`ae2:annihilation_core` ×1 |
| `simcreative:authority_drive` ×1 | 石英玻璃 ×4、逻辑处理器 ×4、`ae2:drive` ×1 |
| `simcreative:authority_terminal` ×1 | 石英玻璃 ×2、福鲁伊克斯珍珠 ×2、`ae2:terminal` ×1 |
| `simcreative:ability_unit` ×1 | 石英玻璃 ×4、逻辑处理器 ×2、福鲁伊克斯珍珠 ×2、下界之星 ×1 |
| `simcreative:general_disk_1` ×1 | 石英玻璃 ×4、金锭 ×3、`modern_industrialization:analog_circuit` ×1、`ae2:cell_component_1k` ×1 |
| `simcreative:general_disk_2` ×1 | 石英玻璃 ×4、逻辑处理器 ×3、`modern_industrialization:digital_circuit` ×1、`ae2:cell_component_4k` ×1 |
| `simcreative:general_disk_3` ×1 | 石英玻璃 ×4、运算处理器 ×3、`modern_industrialization:electronic_circuit` ×1、`ae2:cell_component_16k` ×1 |
| `simcreative:general_disk_4` ×1 | 石英玻璃 ×4、工程处理器 ×3、`modern_industrialization:quantum_circuit` ×1、`ae2:cell_component_64k` ×1 |
| `simcreative:general_disk_5` ×1 | 石英玻璃 ×4、量子纠缠奇点 ×2、`modern_industrialization:quantum_circuit` ×2、`ae2:cell_component_256k` ×1 |

五种创造资源单元是平级的独立配方，不做「前一级吃掉后一级」的升级链，便于按顺序收集。创造资源单元 I–V 按等级分别加入现代工业化的模拟电路 / 数字电路 / 电子电路 / 量子电路 ×1 / 量子电路 ×2，把 MI 的电路升级线接进资源单元门槛。空白权能单元合成后仍需经权能端口学习、写入权能才会生效。

#### 九张权能卡

全部九张权能卡已从普通 3×3 工作台迁到 Re-Avaritia 的 **终焉工作台**（`avaritia:extreme_crafting_table`，`avaritia:shaped_table`、`tier: 4`、9×9 配方）。旧普通配方在脚本里按产物 ID 全部移除，避免绕过。

每张卡的 9×9 配方共用同一套无尽框架：

| 共同材料 | 数量 |
| --- | ---: |
| `avaritia:crystal_matrix_ingot` | 4 |
| `avaritia:diamond_lattice` | 10 |
| `avaritia:neutron_ingot` | 6 |
| `avaritia:neutron_gear` | 4 |
| `avaritia:infinity_catalyst` | 1 |

在此之上，每张卡再放 8 个主题材料（`T`）与 2 个核心材料（`E`、`F`）：

| 权能卡 | 主题材料 ×8 | 核心材料 E | 核心材料 F | 额外量子电路 |
| --- | --- | --- | --- | --- |
| `simcreative:module_flight` | 印刷电路板 ×8 | 高级压力管 ×1 | 鞘翅 ×1 | 不需要（御风/飞行） |
| `simcreative:module_invulnerable` | 下界合金锭 ×8 | `cataclysm:witherite_ingot` ×1 | 下界之星 ×1 | `modern_industrialization:quantum_circuit` ×1 |
| `simcreative:module_satiety` | 金胡萝卜 ×8 | 附魔金苹果 ×1 | 金块 ×1 | 不需要（无饥/饱食） |
| `simcreative:module_instant_mine` | 钛板 ×8 | 工程处理器 ×1 | 下界合金镐 ×1 | `modern_industrialization:quantum_circuit` ×1 |
| `simcreative:module_armament` | 下界合金锭 ×8 | `cataclysm:ignitium_ingot` ×1 | 下界合金剑 ×1 | `modern_industrialization:quantum_circuit` ×1 |
| `simcreative:module_purity` | 恶魂之泪 ×8 | `cataclysm:cursium_ingot` ×1 | 钻石块 ×1 | `modern_industrialization:quantum_circuit` ×1 |
| `simcreative:module_revival` | 恶魂之泪 ×8 | 不死图腾 ×1 | 绿宝石块 ×1 | `modern_industrialization:quantum_circuit` ×1 |
| `simcreative:module_insight` | 末影之眼 ×8 | 运算处理器 ×1 | 无线接收器 ×1 | 不需要（洞悉/夜视） |
| `simcreative:module_voidstep` | 末影之眼 ×8 | 量子纠缠奇点 ×1 | `ae2:singularity` ×1 | `modern_industrialization:quantum_circuit` ×1 |

每张卡基础合计 35 件材料（25 件无尽框架 + 8 件主题材料 + 2 件核心）；除御风（飞行）、无饥（饱食）、洞悉（夜视）外，其余六张卡还在 9×9 配方顶部中央格额外放入 1 个现代工业化量子电路，共 36 件。御风卡仍直接消耗印刷电路板与高级压力管，气动工艺仍是终局前置；同时九张卡都需要终焉工作台与无尽催化剂，所以无尽余晖的中子素/催化剂机器链也已从可选后日谈变成终局必经。只是拿到催化剂之后的更多无尽装备与寰宇肉丸仍是毕业后可选内容。

#### 终局

- `simcreative:creative_unit` ×1：上述九张权能卡各 ×1，按 3×3 配方合成。
- 该配方会消耗九张卡。九张卡的获取、以及最终合成，都必须由玩家实际完成；本次没有任务奖励发放或直接生成通用创造单元的脚本。

## 四、外星唱片的自定义内容

- 物品 ID：`kubejs:alien_music_disc`；中文名「外星唱片」，英文名 `Alien Music Disc`。
- 最大堆叠：1。
- 外观：16×16 像素、紫白配色、带中心孔的唱片；模型使用 `minecraft:item/generated` 的 `layer0`。
- 点唱机：`jukeboxPlayable` 绑定 `kubejs:deep_space_static`。歌曲数据位于 `kubejs/data/kubejs/jukebox_song/deep_space_static.json`，声音事件为 `kubejs:deep_space_static`，时长 24 秒，比较器输出 15。
- 歌曲名称：中文《KubeJS 合成器 - 深空静电》，英文 `KubeJS Synth - Deep-Space Static`；字幕键 `subtitles.kubejs.deep_space_static`。
- 原创音源：`kubejs/assets/kubejs/sounds/deep_space_static.ogg` 由 [`tools/generate_alien_music.py`](tools/generate_alien_music.py) 生成，不采样、不截取、不变调整合包或任何模组已有歌曲。曲目为 24 秒、120 BPM 的原创合成电子/工业噪音：以 D 为中心的持续低音与亚低频、静电噪声铺底、合成鼓与拍手、位压缩贝斯、FM/三角波主旋律、第 10 小节噪声扫升、末小节回归和淡出。所有声音来自数学波形与固定种子 `20261221` 的 NumPy 随机噪声，最终编码为 44.1 kHz 立体声 Ogg Vorbis。
- 播放音量与资源读取：`kubejs/assets/kubejs/sounds.json` 将事件放入 `record` 类别并启用 `stream`；音频文件为 538350 字节，SHA-256 `8AC2FA38C4CC8CBE5C0D058089546A58EFB6C4F36E55B96BCB51094696D9F381`。重新生成命令为 `python tools/generate_alien_music.py`，需要 Python、NumPy 与 PATH 中的 ffmpeg（含 libvorbis）；游戏运行不需要 Python。
- 已加入 `#minecraft:music_discs` 物品标签。

## 五、为本次内容补装的依赖

实例 `mods` 中当前使用：

- `cataclysm-3.33.jar`
- `lionfishapi-3.1.jar`（Cataclysm 的前置）
- `curios-neoforge-9.6.1-1.21.1.jar`

原实例缺少 Cataclysm 与 Lionfish API，直接写脚本会因物品不存在而无法加载；现已补齐。模组 jar 仍只存放在游戏实例中，不纳入本仓库。

## 六、验证记录

以下均为 2026-12-21 在本实例的实际测试结果：

1. KubeJS 启动脚本、服务端脚本与资源正常加载，`/reload` 后 KubeJS 无错误；重载配方事件报告 **新增 25 个、移除 5 个、失败 0 个**。当时移除的 5 个就是原压力管 1 个、AE2 充电器 1 个、压印器 1 个、能量接收器 2 个。（当天稍后追加禁用陨石的改动后，启动日志为移除 6 个，见第九节。）
2. 在游戏内用 `/kubejs export debug` 导出当前运行时配方，共 8046 个配方 JSON。逐个扫描导出结果：
   - 外星唱片、压力管、三台 AE2 起步机器和全部 20 个模拟创造物品，均**恰好只有 1 个**配方产出对应 ID；
   - 这些配方全部来自本次的 KubeJS 脚本，旧的压力管、AE2 三机器配方没有残留；
   - 三台 AE2 机器的导出配方均带有 `kubejs:ingredient_actions` 的 `keep` 动作，目标为外星唱片。
3. 游戏内用 `/give` 取得外星唱片，确认名称、紫白外观、拥有 `#minecraft:music_discs` 标签。最初版本曾绑定 Cataclysm 原曲，放入点唱机后提示正在播放 `Yuri_0 - The Cataclysmfarer` 且保留 1 张外星唱片；该绑定现已替换为本包原创歌曲，当前版本的实际验证见第十节。
4. 授予/撤销 `cataclysm:kill_all_bosses` 进度验证了第九张唱片的发放；发现并删除了早期重复发放的脚本，最终依赖 Cataclysm 原生发放，单次只给 1 张。

边界说明：

- 已验证配方在运行时被正确加载、旧配方被移除、自定义唱片和第九张唱片的实际行为。没有从新建世界开始完整手打一遍「现代工业化 → 气动工艺 → 灾变 → AE → 通用创造单元」的生存流程。
- 门槛通过**替换正常合成配方**实现。若其他模组的战利品、交易或奖励直接给出 AE2 起步机器、印刷电路板等物品，KubeJS 配方本身无法阻止这种绕过；本次没有为此额外改动战利品表或玩法数值。

## 七、维护提示

- `startup_scripts` 中注册的自定义物品与声音事件只在游戏启动时加载，新增或修改后需要完整重启游戏；`/reload` 不会重新注册 `sound_event`。服务端配方通常可用 `/reload` 或 `/kubejs reload server_scripts` 重载。
- 修改 `jukebox_song` 数据、歌曲音频、`sounds.json` 或字幕语言文件后也应完整重启客户端再验证。重新生成歌曲后需确认 `deep_space_static.ogg` 的 Ogg 头为 `OggS`、时长与点唱机 JSON 的 `length_in_seconds` 一致，并同步实例与仓库。
- 若以后升级 Cataclysm、AE2、PneumaticCraft 或 Modern Industrialization，需复核九张唱片 ID、物品标签和配方材料 ID 是否仍存在。
- `文档/任务系统方案.md` 是较早的总体任务草案，其中「气动工艺可选」「AE 常规推进」等描述已被本次实装的必经路线取代；实际配方与进度以本说明及脚本为准。FTB Quests 任务书已另行实装，见第十一节。

## 八、X 光块转化与 ReXray 矿脉禁用（历史记录，已撤销）

### 8.1 外星唱片 → 神秘方块（已撤销）

- 实现在 [`kubejs/server_scripts/alien_disc_mysterious_cube.js`](kubejs/server_scripts/alien_disc_mysterious_cube.js)，监听 `BlockEvents.rightClicked('rexray:xray_block', ...)`。
- 服务端事件中检查玩家手持物品为 `kubejs:alien_music_disc` 后，`event.item.shrink(1)` 消耗 1 张，`event.block.set('ae2:mysterious_cube')` 替换目标方块，并 `event.cancel()` 取消本次默认右键处理。
- 普通右键即可；主手或副手持有外星唱片都算。空手或其他物品不会触发，也不会改变方块。外星唱片最大堆叠为 1，每次消耗受理的那 1 张；其它唱片无效。
- 被替换的是被右键的那个 X 光块本身，周围方块不受影响。X 光块的原有合成获取方式没有改动。

### 8.2 关闭 ReXray 三类矿脉的自然生成

ReXray 用 NeoForge 群系修改器把矿脉加入群系。本包在 KubeJS 数据包内用相同资源 ID 覆盖以下三个文件：

- `kubejs/data/rexray/neoforge/biome_modifier/xray_ore_biome_modifier.json`
- `kubejs/data/rexray/neoforge/biome_modifier/super_ore_biome_modifier.json`
- `kubejs/data/rexray/neoforge/biome_modifier/deepslate_super_ore_biome_modifier.json`

三个文件内容均为：

```json
{
  "type": "neoforge:none"
}
```

这会让 ReXray 的三组群系修改器在加载时变成空操作（`NoneBiomeModifier`），对应矿脉不再被加入新生成群系。该改动只针对自然生成：不删除 ReXray 模组、方块、物品或配方，也不清除已经生成的区块里的矿方块；已有存档中已经自然生成的矿脉会保留，新生成区块才按禁用后的规则运行。

### 8.3 本次实机验证

在全新生存测试世界中（非旧存档）验证，证据截图保存于外层 `文档/`：

1. 启动后 KubeJS 服务端脚本加载 `3/3`，0 错误、0 警告；本轮 X 光相关测试开始时新增 25 个配方、移除 5 个、失败 0 个；稍后追加陨石禁用后的启动记录见第九节。
2. 主手手持 `kubejs:alien_music_disc` 右键 X 光块：目标变成 `ae2:mysterious_cube`，手里原槽的 1 张唱片消失；同一条快捷栏里另外两张未受影响的唱片仍保留。截图：`文档/KubeJS实机验证-X光块变神秘方块.png`。
3. 空手右键 X 光块：方块仍是 X 光块，唱片数量不变，证明不会误触。
4. 主手空着、副手持外星唱片右键：同样完成转化并消耗副手 1 张，证明主手、副手都可触发。
5. 用临时 KubeJS 探针读取服务端加载后的 `neoforge:biome_modifier` 注册表，确认 `rexray:xray_ore_biome_modifier`、`rexray:super_ore_biome_modifier`、`rexray:deepslate_super_ore_biome_modifier` 三个实例全部是 `net.neoforged.neoforge.common.world.NoneBiomeModifier`。探针脚本已在验证后删除，最终 `/reload` 显示 `Reloaded with no KubeJS errors!`。
6. 本次没有从新世界开始长时间自然挖矿统计矿脉密度；「自然生成已关闭」的结论来自三组群系修改器运行时实际变为 `NoneBiomeModifier`。

## 九、关闭陨石自然生成与逆向配方（历史记录，已撤销）

### 9.1 使神秘方块只能由外星唱片转化获得（已撤销）

1. **关闭陨石自然生成**：新增 `kubejs/data/ae2/worldgen/structure_set/meteorite.json`，以相同的 `ae2:meteorite` 结构集 ID 覆盖 AE2 原文件。保留原版的 `minecraft:random_spread` 放置参数（`salt: 124895654`、`separation: 8`、`spacing: 32`），只把 `structures` 置为空数组。AE2 的 `ae2:meteorite` 结构本身及其战利品表没有删除，但结构集不再引用它，结构放置逻辑不会再把陨石放进新生成的区块。
2. **移除逆向装配配方**：在 [`kubejs/server_scripts/simcreative_progression_recipes.js`](kubejs/server_scripts/simcreative_progression_recipes.js) 中增加

   ```js
   event.remove({ id: 'appliedpneumatics:assembly/not_so_mysterious_cube_to_mysterious_cube' })
   ```

   这条 Applied Pneumatics 原配方会把可正常合成的 `ae2:not_so_mysterious_cube` 在装配机中重新变成 `ae2:mysterious_cube`，属于原版陨石之外的另一条生存获取路径，因此一并移除。安装的所有模组数据中，只有这一条配方产出 `ae2:mysterious_cube`；该物品也没有其他掉落、交易或奖励来源。

结果是：陨石不再自然生成；不再神秘方块仍可按 AE2 原配方合成，但不能逆向装配回神秘方块；正常生存中，神秘方块只能通过 `kubejs:alien_music_disc` 右键 `rexray:xray_block` 的方式取得。此改动不删除 AE2 或 Applied Pneumatics 的模组、方块、物品，也不清除已经生成的陨石；已有存档中已经生成的陨石及其方块会保留，之后新生成的区块不再生成陨石。

> 掉落补充（AE2 原版行为，未改动）：普通方式打碎神秘方块会一次掉落 **硅、逻辑、运算、工程四种压印模板各 1 个，以及一本 AE2 指南**；用带精准采集的工具打碎只掉落神秘方块本体。`ae2:inscriber_presses` 标签配合 `expand: false` 的条目会为标签内每个物品各生成一个堆，不是随机抽一个。

### 9.2 验证记录

- **最终配置启动**：2026-12-21 重启后，`logs/latest.log` 记录 KubeJS 服务端脚本 `Loaded 3/3 KubeJS server scripts ... with 0 errors and 0 warnings`；配方事件记录 `Added 25 recipes, removed 6 recipes, modified 0 recipes, with 0 failed recipes`。相比改动前的「移除 5 个」，新增的第 6 个移除项对应上面的逆向装配配方。
- **陨石禁用实机对照**：在新建的独立测试世界 `kubejs_meteorite_test` 中，保留覆盖文件时执行 `/locate structure ae2:meteorite`，游戏提示「无法在附近找到类型为“ae2:meteorite”的结构」；同一世界执行 `/locate structure minecraft:village_plains` 可正常找到原版村庄，证明定位命令本身可用。随后临时移走覆盖文件、重启并重新进入同一测试世界，完全相同的地形种子和命令会找到「最近的 ae2:meteorite 位于 [288, ~, -928]（964 个方块外）」；把覆盖文件移回、再次进入同一世界后，又恢复到找不到。由此确认是这份结构集覆盖关闭了陨石生成，而不是命令或该世界本身没有陨石。验证结束后已恢复覆盖文件（SHA-256 `3C97147B3F027BDF2D10BA1EAECD23C23CEA1FAC06FD2BEA312BF1234F42326E`），测试世界 `kubejs_meteorite_test` 已删除，原实例的「新的世界」存档未改动。
- **逆向配方运行时确认**：用 `/kubejs export debug` 导出配方，运行时 `recipes` 从改动前的 8046 个降为 8045 个；导出结果中有 `removed_recipes/appliedpneumatics/assembly/not_so_mysterious_cube_to_mysterious_cube.json`，且全部运行时配方中产出 `ae2:mysterious_cube` 的数量为 0。原版 `ae2:shaped/not_so_mysterious_cube` 配方仍在，不再神秘方块仍可正常合成。

本次没有做长时间自然探矿统计；上述同世界 A/B 对照与运行时配方导出已覆盖本次改动的两个入口。证据见外层 `文档/KubeJS实机验证-陨石禁用与逆向配方移除.txt` 以及同目录下两张 `KubeJS实机验证-陨石禁用*.png` 截图。已有存档中已经生成的陨石不会因本数据包而消失。

## 十、外星唱片改用原创合成的《深空静电》（同日追加）

### 10.1 实现

1. **歌曲资源**：`kubejs/data/kubejs/jukebox_song/deep_space_static.json` 定义 `kubejs:deep_space_static`，`sound_event` 指向同名声音事件，`length_in_seconds` 为 `24.0`，`comparator_output` 为 `15`，`description` 使用语言键 `jukebox_song.kubejs.deep_space_static`。物品 `kubejs:alien_music_disc` 的 `jukeboxPlayable` 已从 `cataclysm:the_cataclysmfarer` 改为该歌曲。
2. **声音事件**：在 `kubejs/startup_scripts/alien_music_disc.js` 中用 `StartupEvents.registry('sound_event', ...)` 注册 `deep_space_static`，设置字幕键 `subtitles.kubejs.deep_space_static` 与流式的 `kubejs:deep_space_static` 声音实例；同时保留物品注册与 `jukeboxPlayable`。1.21.1 的点唱机歌曲加载器会在数据加载阶段解析 `minecraft:sound_event` 注册表；只提供 `jukebox_song` JSON 和 `sounds.json`、不注册声音事件会导致创建世界时注册表加载失败，因此这一步是必需的。
3. **客户端资源**：`kubejs/assets/kubejs/sounds.json` 将声音事件设为 `record` 类别、带字幕、引用 `kubejs:deep_space_static` 并设置 `stream: true`；实际音频为 `kubejs/assets/kubejs/sounds/deep_space_static.ogg`。中英文语言文件分别加入歌曲名与字幕文本。
4. **合成方式**：`tools/generate_alien_music.py` 用纯数学波形与固定种子噪声合成：D 持续低音与亚低频、静电噪声床、120 BPM 合成鼓/拍手/踩镲、位压缩贝斯、FM/三角波主旋律、长 1 小节的噪声扫升和收尾淡出，最后经软限幅、归一化与首尾淡入淡出，再由 ffmpeg 的 libvorbis 编码为 44.1 kHz 立体声 Ogg（约 24 秒、538350 字节）。没有使用外部录音或模组歌曲作为采样。
5. **一次性出现的问题**：第一次只写了歌曲 JSON、`sounds.json` 与语言文件，未注册 `sound_event`，进入“创建新的世界”时崩溃；`logs/latest.log` 报 `Failed to get element ResourceKey[minecraft:sound_event / kubejs:deep_space_static]`，根因是 `Registry loading errors ... minecraft:jukebox_song / kubejs:deep_space_static`。补上 `StartupEvents.registry('sound_event', ...)` 并完整重启后，世界创建与进入正常。此失败记录已随测试崩溃报告清理，不影响最终文件。
6. **`record` 类别优先级的核对**：KubeJS 会为通过其构建器注册的 `sound_event` 自动生成一份内置 `assets/kubejs/sounds.json`，但生成器只写 `subtitle` 与声音实例，不能写 `category`。只看 KubeJS 的生成结果会误以为手写文件里设置的 `category: record` 被覆盖；实际注入顺序是内置生成包在前、`KubeJS File Resource Pack [assets]`（手写 `kubejs/assets/kubejs/sounds.json`）在后，而 Minecraft 1.21.1 的 `FallbackResourceManager` 从包列表末尾向前查找，因此最终取到的是手写文件中带 `record` 和 `stream: true` 的条目。保持手写文件与脚本中的同一声音事件定义一致即可，不要删掉手写 `sounds.json`。

### 10.2 实机验证

- **启动与加载**：2026-12-21 补上声音事件后完整重启客户端。`logs/latest.log` 记录 KubeJS 启动脚本 `Loaded 2/2 ... with 0 errors and 0 warnings`、客户端脚本 `1/1 ... 0 errors, 0 warnings`、服务端脚本 `3/3 ... 0 errors, 0 warnings`；新建独立测试世界 `kubejs_music_test_v2` 正常进入，日志出现 `Starting integrated minecraft server version 1.21.1`，未再出现 `jukebox_song` 或 `sound_event` 注册表加载错误；对 `kubejs:deep_space_static` 也没有 `Missing sound for event` 警告（启动时列出的缺失声音是其它既有模组/原版条目）。
- **点唱机实测**：在新世界取得 `kubejs:alien_music_disc` 与 `minecraft:jukebox`，主手选中外星唱片，对点唱机右键。唱片从手中消耗并进入点唱机；悬浮提示显示「唱片机」「正在播放：KubeJS 合成器 - 深空静电」「1× 外星唱片」，同时屏幕下方动作栏显示「正在播放：KubeJS 合成器 - 深空静电」。这说明运行时已解析到新的原创歌曲数据、声音事件与点唱机方块实体播放路径，而不是旧的 Cataclysm 曲目。截图见外层 `文档/KubeJS实机验证-外星唱片深空静电.png`（SHA-256 `E0CD375AD1A1D05253686A1B16465412195E981B6D1D1784891E3BB1804111B2`），详细文本记录见同目录 `KubeJS实机验证-外星唱片深空静电.txt`。
- **未做项**：没有使用外部录音设备对系统混音输出做响度/波形捕获；确认依据是游戏实际进入点唱机播放状态、显示了新曲目名与动作栏提示、日志没有缺失该声音事件的警告，以及 Ogg 文件可由 ffprobe 正常解析。用生成器重跑到临时文件后，两个 Ogg 的容器哈希因 Vorbis 流标识不同而不相同，但解码 PCM 的 MD5 都是 `e7ed40ec9cbc5289808ca0b38ccbf493`，说明合成的音频内容可重复；临时文件已删除。
- **清理**：验证后正常关闭游戏，删除测试世界 `kubejs_music_test_v2` 与本次导出残留；原实例的「新的世界」存档未改动。

## 十一、配套 FTB Quests 任务书（同日追加）

1. **任务书成品**：由 [`tools/generate_ftbquests.py`](tools/generate_ftbquests.py) 与 `tools/ftbq_ch1.py` … `ftbq_ch8.py` 生成到 [`config/ftbquests/quests/`](config/ftbquests/quests/)，2026-12-21 按 ATM10 风格重构后共 8 章、290 个任务、302 个唯一对象 ID，按主线任务/科技/魔法与奇物/资源分为 4 个大章分组。主线六章为《从篝火到电网》52（含 4 个可选提示）、《气动工艺：空气也干活》37（35+2）、《终端里的世界》50（48+2）、《权能纪元》42（25 个主任务 + 17 个机制提示）、《新视野》8（4+4）、《无尽余晖》24，共 213 个；可选专题两章为《Oritech：另一条工业线》38、《新生魔艺与星外奇物》39，共 77 个。首版 281 个任务的蛇形单链布局已被单根、分支展开再汇合的依赖图取代。完整章节结构、判定与验证见 [`docs/FTBQuests任务书实装说明.md`](docs/FTBQuests任务书实装说明.md)。
2. **模组侧见证**：为核验终章硬条件，`CMNHcore` 升至 **0.10.15**。`QuestProgress` 新增 4 个隐藏进度（`simcreative:quest/activation_success`、`quest/ability_written`、`quest/terminal_take`、`quest/general_creative_crafted`）及对应真实成功分支的授予点；不改变学习、激活、写入、取物的概率、花费或原进度/统计含义。`PlayerEvent.ItemCraftedEvent` 只认实际合成出的 `simcreative:creative_unit`，`/give`、创造取出或任务奖励都不算。
3. **终章门钥**：`新视野` 要求三证与 19 件收藏（均按“曾取得过一次”累计），完成后可重复领取带 `minecraft:custom_data: {simcreative_finale: 1}` 的归一洞悉卡。最终 3×3 配方中央必须放这张归一卡，普通洞悉卡不能代替。
4. **实机验证（旧版 281 任务，供格式参考）**：新世界 `ftbq_runtime_verify2` 中 FTB Quests 日志为 `Loaded 1 chapter groups, 8 chapters, 281 quests, 0 reward tables`；修复气动输入/输出物品 ID 后没有 `Tried to load invalid item` 或 `ftbquests:missing_item` 残留。KubeJS 服务端脚本 `3/3 ... 0 errors and 0 warnings`，配方事件 `Added 25 recipes, removed 6 recipes ... 0 failed recipes`。截图与文本记录在外层 `文档/FTBQ任务书实机验证*`。新版 290 任务的图结构重构见上述实装说明的静态校验记录。

## 十二、权能卡配方迁入终焉工作台（2026-12-21 追加）

- 九张权能卡 `simcreative:module_*` 的普通 3×3 `event.shaped` 配方全部改为 `event.custom` 的 `avaritia:shaped_table`（`tier: 4`、9×9），在 Re-Avaritia 的终焉工作台（`avaritia:extreme_crafting_table`）合成；脚本先按输出 ID 对所有九张卡执行 `event.remove({ output: ... })`，清掉旧普通配方，避免用 3×3 工作台绕过。
- 每张卡共用无尽框架：水晶矩阵锭 ×4、钻石晶格 ×10、中子锭 ×6、中子齿轮 ×4、无尽催化剂 ×1；再加 8 个主题材料与 2 个核心材料（详见 3.4 节表格），每张共 35 件材料。
- 无尽余晖随之从可选后日谈变为终局前置：`08_avaritia` 章节不再标 `optional`，入口 `compressed_table` 的跨章依赖改为 `ch3:to_finale`，终章 `04_new_horizon:final_craft` 额外依赖 `ch8:catalyst`；任务总数仍为 290（主线 6 章 213 个、可选 2 章 77 个）。
- 校验：`node --check kubejs/server_scripts/simcreative_progression_recipes.js` 通过；用 Node 桩执行 `ServerEvents.recipes` 回调后得到 9 条自定义配方，全部满足 `type=avaritia:shaped_table`、`tier=4`、9 行 × 9 列，`key` 覆盖图案中所有非空符号，输出均为对应的 `simcreative:module_*`。本轮未启动游戏做 `/reload` 或 JEI/EMI 实机验证；下次进游戏应确认终焉工作台能查到九张卡配方、普通工作台不再显示旧配方。


## 十三、MI 电路接入权能卡与资源单元（2026-12-21 追加）

- 九张权能卡中，除御风（飞行）、无饥（饱食）、洞悉（夜视）外，其余六张（不朽、瞬掘、军械、无垢、复苏、踏虚）的 9×9 终焉工作台配方都在顶部中央格额外需要 1 个 `modern_industrialization:quantum_circuit`（量子电路）；这三张豁免卡配方保持不变（35 件，其余六张 36 件）。
- 创造资源单元 I–V 分别按等级接入现代工业化四级电路：I `analog_circuit` ×1、II `digital_circuit` ×1、III `electronic_circuit` ×1、IV `quantum_circuit` ×1、V `quantum_circuit` ×2；`general_disk_5` 还保留量子纠缠奇点 ×2（原 ×4）。所有 3×3 配方仍以石英玻璃四角和对应 AE2 存储组件为中心。
- 校验：`node --check` 通过；Node 桩执行脚本确认 15 条有序配方与 9 条 `avaritia:shaped_table`（tier 4、9×9）全部生成，所有图案符号都在 `key` 中；本轮未启动游戏做 JEI 实机检查。


## 十四、移除 X 光并恢复 AE2 陨石（历史记录，已由第十五节替代）

- 按用户要求删除整个 ReXray/X 光内容：实例 `mods` 中的 `[X光与超级工具：重生] rexray-6.0.1-neoforge-1.21.1.jar` 已移除；仓库和实例中的 `kubejs/server_scripts/alien_disc_mysterious_cube.js`、`kubejs/data/rexray/` 三个群系修改器覆盖、`kubejs/data/ae2/worldgen/structure_set/meteorite.json` 均已删除。原文件已备份到 `.workbuddy/backups/xray-removal-20261221/`。
- `simcreative_progression_recipes.js` 中移除 Applied Pneumatics 逆向装配配方的语句也已删除。神秘方块现在按 AE2 原版从自然生成的陨石中获得；外星唱片仍作为三台 AE2 起步机器的保留配料。
- 任务书第二章同步改写：章节简介、外星唱片与神秘方块说明不再提 X 光；提示节点 `tip_xray` 改名为 `tip_meteorite`（标题「神秘方块来自陨石」，检查改为从 AE2 陨石获取），任务总数仍为 50。
- 已重新运行生成器并同步实例任务书；本轮未启动游戏实测，建议下次进游戏确认日志无 ReXray 缺失报错，并在新区块能找到 AE2 陨石。


## 十五、外星唱片右键无瑕母岩获取神秘方块（2026-12-21 追加）

- 新增 [`kubejs/server_scripts/alien_disc_flawless_budding_quartz.js`](kubejs/server_scripts/alien_disc_flawless_budding_quartz.js)：监听 `BlockEvents.rightClicked('ae2:flawless_budding_quartz', ...)`。仅当玩家手持 `kubejs:alien_music_disc`（主手或副手）时生效，服务端执行并 `event.cancel()`。
- 概率：&a75%&r 直接破坏无瑕的赛特斯石英母岩（正常掉落母岩产物），**不消耗唱片**；&c25%&r 消耗 1 张唱片，并把该母岩替换为 `ae2:mysterious_cube`。
- 为保持这条路径唯一，重新启用 `kubejs/data/ae2/worldgen/structure_set/meteorite.json` 覆盖以关闭 AE2 陨石自然生成，并恢复 `event.remove({ id: 'appliedpneumatics:assembly/not_so_mysterious_cube_to_mysterious_cube' })`。
- 任务书第二章同步改写：章节简介、外星唱片与神秘方块说明写明 75/25 概率；提示节点 `tip_meteorite` 改名为 `tip_disc_budding`（标题「神秘方块这样来」），任务总数仍 50。
- 校验：`node --check` 通过；`python tools/generate_ftbquests.py --check` 通过（8 章 290 任务）。未启动游戏实机抛骰验证。
