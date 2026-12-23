# FTB Quests 任务书实装说明

> 更新日期：2026-12-21（第二轮：按 ATM10 风格重构任务图）
> 适用版本：FTB Quests 2101.1.41 / NeoForge 1.21.1
> 状态：已重新生成到仓库 `config/ftbquests/quests/`，并同步本机实例。本轮完成生成器自检与静态图结构校验；未启动游戏逐项实机重放。

## 一、产物与生成方式

- 任务书共 **8 章、290 个任务、302 个唯一对象 ID**（含 4 个章节组 ID）。跨章不重复检查同一物品/进度任务：新视野不再重复权能纪元已经布置的三证、四件基础硬件、五级资源单元与九张权能卡，只保留归一卡、最终合成与提示。其中主线 6 章 213 个（52 + 37 + 50 + 42 + 8 + 24），可选专题 2 章 77 个（38 + 39）。无尽余晖因九张权能卡改在终焉工作台合成，已从可选专题改为终局前置章。
- 生成器已拆分为生成期模块，全部在 `tools/`：
  - `ftbq_core.py`：`Node`/`Chapter` 数据模型、跨章节依赖解析、分层分支布局引擎、碰撞校验与 SNBT 写出；
  - `ftbq_ch1.py` … `ftbq_ch8.py`：各章节点内容、依赖与提示；
  - `generate_ftbquests.py`：章节构建、计数与目录校验、写出 `config/ftbquests/quests/`；
  - `preview_ftbquests.py`：把生成的布局渲染成 HTML/SVG（`--chapter ch3` 可单独看一章）。
- 任务/章节/任务条目/奖励 ID 仍是稳定 key 的 SHA-256 派生 16 位十六进制，但**最高位清零**（首字符固定 0–7，即 Java 有符号 64 位非负数）。这是为兼容 FTB Quests 1.21：其用 `Long.parseLong(hex, 16)` 解析 `dependencies` 字符串，若依赖目标 ID 首字符为 8–F 会抛异常并被静默丢弃，导致任务在图上“没有连线”；ATM10 的 ID 也全部以 0–7 开头。
- 终局依赖 `CMNHcore 0.10.15` 的 4 个隐藏见证进度（`simcreative:quest/activation_success`、`ability_written`、`terminal_take`、`general_creative_crafted`）及对应服务端触发点，本轮未改动模组。

```powershell
python tools/generate_ftbquests.py --check   # 只校验并打印各章统计
python tools/generate_ftbquests.py           # 重新生成 config/ftbquests/quests/
python tools/preview_ftbquests.py --chapter ch1 --out ..\.workbuddy\quest-preview\ch1.html
```

## 二、ATM10 风格的图结构

旧版是“每 6 个节点一行的蛇形清单”，节点只是单链相连；现在每章都按 ATM10 任务章节的做法改成**一张连通的依赖图**：

1. **每章只有一个局部根节点**（不依赖本章其它任务）。部分章根节点额外带跨章节依赖，用来承接上一阶段：`ch6` 根 `air` 依赖 `ch1:steel_casing`；`ch2` 的 `charger`/`inscriber`/`acceptor` 依赖 `ch6:pcb`；`ch3` 根 `starter` 依赖 `ch2:entangled_singularity`；`ch4` 根 `intro` 依赖 `ch3:to_finale`。
2. **科技分支从枢纽扇形展开，再汇合到下一个枢纽**：根/关键汇合点用 `gear` / `hexagon` 大节点，普通物品用章节默认形状（`rsquare` 或 `diamond`），布线按 0.25 格网格横向前进（根在左、后续枢纽向右；普通节点列距 1.5 格，涉及大节点自动加距到 1.75–2.25 格），同列节点纵距 1.25 格起（按 0.45×(尺寸和)+0.3 避让），紧凑排版避免重叠。
3. **每一条主/支任务都有前置**；支线尽头要么汇入下一个枢纽，要么作为收集/装备叶子挂在明确父节点下，不再有“漂浮任务”。
4. **机制说明与提醒改成 optional 侧边提示**：形状 `circle`、`optional: true`、挂在对应主任务旁边（黄色虚线），不阻塞主线。第三章的 17 个提示、第一/二/六章各 2–4 个提示都是这种写法。
5. 可选专题章（`05_oritech`、`07_ars_and_wonders`）的**全部节点**在写出时继承章节 `optional: true`；`06_pneumaticcraft` 与 `08_avaritia` 是主线必经章，不标可选（前者提供 AE2 与御风卡门槛，后者提供九张权能卡必需的终焉工作台与无尽催化剂链）。
6. **分大章（章节组）**：`chapter_groups.snbt` 写入 4 个章节组并在每章 `group` 字段引用，任务书面板按大章分组显示：`主线任务`（从篝火到电网 → 气动工艺 → 终端里的世界 → 权能纪元 → 新视野）、`科技`（Oritech，可选）、`魔法与奇物`（新生魔艺与星外奇物，可选）、`资源`（无尽余晖，终局前置）。
7. **全包单根连通**：以 `ch1:forge` 为唯一全局根，290 个任务全部可达；跨章入口依赖为：`ch6:air`←`ch1:steel_casing`；`ch2:disc_hub`←`ch1:quantum_circuit`+`ch6:upgrade_matrix`，三台 AE2 起步机器←`ch6:pcb`；`ch3:starter`←`ch2:entangled_singularity`；`ch4:intro`←`ch3:to_finale`；`ch5:raw_nickel`←`ch1:lv_turbine`；`ch7:notebook`←`ch4:epilogue`；`ch8:compressed_table`←`ch3:to_finale`；`ch4:final_craft`←`ch8:catalyst`（九张权能卡需终焉工作台与无尽催化剂）。

## 三、章节结构一览（游戏内显示顺序）

| 顺序 | 文件 | 章节 | 任务数 | 图结构与关键节点 |
| ---: | --- | --- | ---: | --- |
| 0 | `01_campfire_to_grid.snbt` | 从篝火到电网 | 52（48 主 + 4 提示） | 根 `forge` 分出铁双层锭→铁板、焦炉→焦炭、青铜锭→青铜板→青铜机壳三路，汇入 `bronze_boiler` 齿轮枢纽；五台青铜蒸汽机器汇入 `steel_ingot`，钢机壳/钢炉/钢锅炉/蒸汽采石场汇入 `lv_turbine`，低压电动六机风扇汇入 `mv_turbine`，再经 `hv_turbine`、`titanium_ingot`、`quantum_casing` 落到 `quantum_circuit`。提示：锤子收益、锅炉水、电压等级、高炉备料。 |
| 1 | `06_pneumaticcraft.snbt` | 气动工艺：空气也干活 | 37（35 主 + 2 提示） | 根 `air` → 压力管→压缩铁块→压力室墙壁后，玻璃/气阀/接口/散热片/涡流管五件并列汇入 `pressure_chamber`；随后空板、蚀刻器、电容、晶体管四线并列，空板+蚀刻器合成未组装板，再与电容、晶体管一起汇入 `pcb`；`pcb` 后分无人机线、装配台线（三件→`assembly_io_units`）、三条升级链（充气→容量、磁铁→范围、速度→物品栏）汇入 `upgrade_matrix`。 |
| 2 | `02_world_inside_terminal.snbt` | 终端里的世界 | 50（48 主 + 2 提示） | 根 `disc_hub` 分三条各三张的灾变唱片链，汇入 `alien_disc`（外星唱片）；三台 AE2 起步机器（跨依赖 `ch6:pcb`）与 `mysterious_cube` 汇入 `certus`；石英粉→硅→印刻硅→三处理器风扇、氟石/石英玻璃汇入 `controller`；控制器后分存储、终端/样板/样板供应器、能量、线缆、无线四条线，最终汇入 `entangled_singularity`。 |
| 3 | `03_authority_era.snbt` | 权能纪元 | 42（25 主 + 17 提示） | 根 `starter`（启程包）→ 四件基础硬件风扇 → `grid` 枢纽；磁盘 I→II→III→IV→V 链条与“学满 32 样本→`activated`”并行；`terminal_take` 独立成支；`ability_written` 先到齿轮枢纽 `module_flight`（御风/飞行）；做出御风后，它与磁盘 V、终端取物、激活证即可直接汇入 `to_finale` 进入新视野。其余八张权能卡从御风分出一条 optional 单线支链（踏虚→洞悉→无饥→复苏→无垢→不朽→军械→瞬掘），不阻塞主线；不过九张卡现在都要在终焉工作台合成，最终制作实际会用到全部九张。17 个机制提示挂在对应节点旁。 |
| 4 | `04_new_horizon.snbt` | 新视野 | 8（4 主 + 4 提示） | 根 `intro`（跨依赖 `ch3:to_finale`；三证与 19 件收藏已在权能纪元逐项检查，本章不再重复相同任务）→ 可重复领取的 `token`（归一洞悉卡）→ `final_craft`（依赖 `ch8:catalyst`，亲手合成见证）→ `epilogue`；4 个提示说明只认亲手合成、归一卡别写入、九卡摆法与毕业后可选内容。 |
| 5 | `05_oritech.snbt` | Oritech：另一条工业线 | 38 | 全章可选。根 `raw_nickel` 分四路矿料，汇入 `steam_engine`；五台加工机汇入 `motor`→`assembler`；发电/太阳能/储电三线汇入 `energy_pipe`；`assembler` 与 `energy_pipe` 汇入 `processing_unit`，再分核心 1→3→5→7 与三种插件链汇入 `superconductor`；反应堆、外骨骼、电磁炮三支汇入 `done`。 |
| 6 | `07_ars_and_wonders.snbt` | 新生魔艺与星外奇物 | 39 | 全章可选。根 `notebook` 分魔源链与法术书/法师之花链，汇入 `arcane_core`；基座→附魔装置、仪式火盆、三护符链与法术书链汇入 `enchanter_sword`；`relic_hub` 四条 Relics 链汇入 `artifact_hub`，四条奇物链汇入 `cataclysm_hub`，四枚灾变之眼汇入 `void_core`。 |
| 7 | `08_avaritia.snbt` | 无尽余晖 | 24 | 终局前置（九张权能卡需此章的终焉工作台与催化剂链；后面无尽装备仍是毕业后收藏）。根 `compressed_table`（依赖 `ch3:to_finale`）分工作台升级链、四级收集器链、四级压缩器链，三线汇入 `pile`；`nugget`→`ingot` 后分齿轮、精炼煤、钻石晶格→水晶矩阵→矩阵锭，汇入 `catalyst`→`infinity_ingot`，再分无尽粒与寰宇肉丸汇入 `end`。 |

## 四、判定与奖励（保持原规则）

- 物品任务采用“曾经获得过”的累计判定，不消耗物品；三证与最终制作使用 `simcreative:quest/*` 隐藏进度，只承认真实成功/真实合成。
- 归一洞悉卡仍由 `token` 可重复领取，奖励带 `minecraft:custom_data: {simcreative_finale: 1}`；最终 3×3 配方中央必须用它，通用创造单元只能由九张权能卡合成。
- 九张权能卡的普通配方已全部移除，改为 Re-Avaritia 终焉工作台（`avaritia:extreme_crafting_table`、`avaritia:shaped_table`、`tier: 4`、9×9）合成：每张共用 4 水晶矩阵锭 + 10 钻石晶格 + 6 中子锭 + 4 中子齿轮 + 1 无尽催化剂，再加 8 个主题材料与 2 个核心材料，共 35 件；除御风（飞行）、无饥（饱食）、洞悉（夜视）外的六张卡另需 1 个现代工业化量子电路（共 36 件）；逐张材料见 `KubeJS改动说明.md` 3.4 节。
- 第三章数值说明以 0.10.14 实现为准：32 样本后进入待激活；每次先掷首层触发（0.01% 起，每次未触发 +0.02 个百分点，最高 5%）；触发后最后层 30% 成功、70% 重置并清该 ID 学习进度；重置后 5 秒冷却；触发累进按物品 ID 全服共享持久化；权能卡仅经端口写入且默认 50% 成功并消耗一张；取物默认每件 100 AE。
- 奖励仍以 XP 为主；`token` 为自定义数据物品奖励，`starter` 保留启程包演示件。
- 终章配方与见证进度实现在 `kubejs/server_scripts/simcreative_progression_recipes.js`、`simcreative/src/main/java/dev/simcreative/QuestProgress.java` 与 `simcreative/src/main/resources/data/simcreative/advancement/quest/`。

## 五、校验记录

1. `python tools/generate_ftbquests.py --check`：
   `OK: 8 chapters, 290 quests, 302 unique object IDs (ch1=52, ch6=37, ch2=50, ch3=42, ch4=8, ch5=38, ch7=39, ch8=24)`。
2. 生成器内置断言：章节计数、章节组覆盖全部章节、依赖目标存在（含跨章节依赖）、全局唯一根（`ch1:forge`）加拓扑全可达、单章局部根、无环、坐标最小间距与提示落点不重叠、任务物品 ID 都在 `quest_item_names.json` 或 `LABEL_OVERRIDES` 中。
3. 对写出后的 SNBT 另做独立解析审计：8 章 290 个任务 ID 全局唯一且首字符均为 0–7（无符号溢出）、所有依赖 ID 可解析且前向解析不丢边；全包以 `ch1:forge` 单根 BFS 可达 290/290，各章局部根 100% 可达，无孤点；`05/07` 全部节点带 `optional: true`，`08` 已改为必做章（无整章 optional）；4 个章节组的 `title` 与章节 `group` 引用一致，`03` 有 17 个 optional 提示节点和 8 个 optional 权能卡支链节点（共 25 个 optional）；所有节点坐标唯一。
4. 本轮未启动游戏客户端重放全部任务；此前旧版 281 任务文件曾在新世界实机验证 FTB Quests 能正常加载、显示与写回。当前 290 任务版本已按同一 SNBT 结构与合法物品 ID 生成并同步到实例，建议下次启动时查看 `logs/latest.log` 的 FTB Quests 加载行（应为 8 chapters / 290 quests）并抽查各章任务书视图。
5. 部署说明：实例目录为 `Chapter Of Meteor：New Horizon/versions/Chapter Of Meteor：New Horizon/config/ftbquests/quests/`；同步新生成文件时删除了实例里旧的 `lang/en_us.snbt` 缓存，让 FTB Quests 下次启动按新的内联标题/描述重新生成语言缓存。

## 六、维护提示

- 改内容只改 `tools/ftbq_ch*.py`；改布局规则/写出逻辑改 `tools/ftbq_core.py`；改完先 `--check`，再生成并用 `preview_ftbquests.py` 看各章形状。
- 新增节点必须有 `deps`（唯一例外是各章局部根），并尽量让它最终汇入一个枢纽或挂到明确父节点，避免退回“漂浮清单”。
- 不要把可选提示改成必做 checkmark：机制说明应为 `tip_of` 节点（自动 `optional`、`circle`、依赖锚点）。
- 改物品 ID 后先更新 `tools/quest_item_names.json` 或在 `ftbq_core.LABEL_OVERRIDES` 加中文名；终章三证/最终制作不能用普通物品任务替代。
- 未来升级 CMNHcore、FTB Quests、Modern Industrialization、AE2、PneumaticCraft、Oritech、Ars Nouveau、Cataclysm 或 Re-Avaritia 后，应重跑 `--check` 并至少重新进入一个新世界检查 FTBQ 日志中的 invalid item 与任务计数。
