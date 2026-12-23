# CMNHcore

《星之篇章：新视野》的权能拆分附属模组：把物品样本投入**权能端口**写入**创造资源单元**，把权能卡写入**创造权能单元**，再把单元放进 AE2 网络上的**权能驱动器**；玩家用绑定卡授权，通过装在 AE2 线缆上的**权能终端**取用受限物品、获得权能。

- 版本：`0.10.15`
- 环境：Minecraft `1.21.1`、NeoForge `21.1.268`、Applied Energistics 2 `19.2.20`、Re-Avaritia `1.4.5`；Jade `15.11.0` 为可选联动
- 模组 ID：`simcreative`（命令、配置目录与资源命名空间不变）
- 已打包文件：[build/libs/CMNHcore-0.10.15.jar](build/libs/CMNHcore-0.10.15.jar)
- 贴图预览：[docs/texture_preview.png](docs/texture_preview.png)
- 玩家指南：[GUIDE.md](GUIDE.md)

## 0.10.15 变更

- **为整合包任务提供隐藏的游戏行为见证**：新增 4 个不显示在原版进度树中的隐藏进度，不改变原 8 个物品成就。`quest/activation_success` 在实际激活成功时发放，`quest/ability_written` 在权能卡写入成功时发放，`quest/terminal_take` 在玩家经权能终端从已授权网络成功取出物品时发放，`quest/general_creative_crafted` 只在玩家亲手在工作台合成**通用创造单元**时发放。FTB Quests 的任务通过原版进度触发器读取这些见证，而不是把任何“领取奖励”或“拥有物品”当作行为证明；前三个行为见证给 32 格内的在场玩家，终局合成按实际合成者发放。
- **验证**：`tools/validate_jar.py` 校验 4 个见证的隐藏、翻译、图标、`minecraft:impossible` 触发条件及真实调用路径；验证器期望版本号与 TOML 一并更新为 `0.10.15`。

## 0.10.14 变更

- **学习完成后自动进入激活**：第 32 个样本完成时仍提示 `32 / 32` 并进入待激活，但不再要求玩家再次编辑或投入左槽；学习完成即停顿 **0.5 秒（10 tick）**，随后自动消耗左槽剩余堆叠继续做激活判定。暂停剩余 tick 写入方块实体 NBT，重新加载区块后会从剩余暂停自动继续。
- **激活节流为每秒 20 个**：待激活阶段每个服务器 tick 最多处理 **1 次**激活尝试（消耗 1 个物品），即 20 tick/秒下 **20 个物品/秒**；新物品学习仍会快速累计至 32 个后再进入停顿。两层触发概率、最后层 30% / 70%、失败重置与 5 秒冷却均不变。
- **文案与验证**：学习完成动作栏与端口进度总结改为“0.5 秒后自动开始判定/尝试激活”；`tools/validate_jar.py` 更新为自动续接、每 tick 至多一次激活、暂停 tick 持久化与旧等待字段无残留的断言。

## 0.10.13 变更

- **宇宙单元呼吸灯加强到权能卡级别的明显度**：仍保留 16 帧、每帧 4 tick、`interpolate: true`、3.2 秒一轮，以及 frame 0 的 **25%**、frame 8 的 **150%** 端点；把余弦脉冲按 **2.4 次幂**塑形，让暗态停留更久、亮峰更集中，接近权能卡从暗色灯窗到明亮图标的反差。底图与宇宙遮罩同步；灰壳仍静止。生成器、14 张动画贴图哈希、`tools/validate_jar.py` 的脉冲曲线与 frame 4 暗态断言同步更新。

## 0.10.12 变更

- **呼吸灯亮度区间改为 25%–150%**：通用创造单元、创造资源单元 I–V 与创造权能单元的彩色底图和宇宙遮罩仍用同一套 16 帧余弦曲线、每帧 4 tick、`interpolate: true`、3.2 秒一轮；frame 0 从原先 0% 提高到 **25%**，frame 8 从原先 75% 提高到 **150%**。框架、灰壳与中性高光仍保持不动，九张权能卡的呼吸不变。
- **8 位通道的峰值处理**：底图与遮罩仍为 16×256 的普通 8 位 PNG，乘色超过 255 的通道在 150% 峰值阶段自然饱和到 255（纯白遮罩约从脉冲 60% 起达到 255），不会写坏贴图；生成器、权重哈希和 `tools/validate_jar.py` 的 25%/150%（含饱和）断言同步更新。

## 0.10.11 变更

- **修复七种宇宙单元游戏内只剩彩色带、灰壳消失**：`simcreative:cosmic_tint` 的 `CosmicTintGeometry` 原先直接实现 `IUnbakedGeometry`，没有像 Re-Avaritia 原版 `CosmicGeometry` 那样继承 `BaseGeometry` 并把 `baseModel` 的父模型（`minecraft:item/generated`）解析完；结果底图烘焙为空，只有宇宙遮罩层被绘制。现在改为继承 `BaseGeometry<CosmicTintGeometry>`，构造时调用 `super(baseModel)`，完整复用原版的父模型解析、烘焙与渲染流程，仅保留按物品给宇宙层乘色的逻辑；贴图、模型遮罩、呼吸动画与色彩均未改动。
- **静态验证**：`tools/validate_jar.py` 新增宇宙加载器必须继承 `BaseGeometry`、调用 `super(baseModel)`、产物包含 `CosmicTintGeometry` 类的断言，防止再次丢掉底图父模型解析。

## 0.10.10 变更

- **恢复正确的两层激活概率**：0.9.0 起把激活误做成了单层 30% / 70%。现在按最初规则补回第一层“触发激活”概率：完成学习进入待激活后，每次投入先掷第一层，默认首次 **0.01%**，每次未触发 **+0.02 个百分点**，最高 **5%**；未触发只消耗本次输入、保持待激活并继续累进。第一层触发后才进入最后层：默认 **30%** 成功激活、**70%** 失败并重置（移除待激活并清空该单元中此物品 ID 的学习进度，需重新学习）。第一层触发时即清零该物品 ID 的累进计数；失败重置后的 5 秒冷却不变。
- **持久化与配置**：恢复按物品 ID 全服共享的 `PityData`（`SavedData`，主世界 `simcreative_pity`，schema 3；旧 schema 计数自动丢弃）。`gameplay.json` 新增 `activation_trigger_start_percent`（默认 0.01）、`activation_trigger_step_percent`（默认 0.02）、`activation_trigger_max_percent`（默认 5.0）；旧配置缺少这三个键时会按默认值补全并写回。`/simcreative reload` 会重读这些数值。
- **提示与验证**：第一层未触发时，32 格内玩家会在动作栏看到本次与下次的触发概率，并听到较轻的提示音；学习完成消息改为提示“再次投入将先判定是否触发激活”。`tools/validate_jar.py` 更新 `PityData` 与两层概率顺序、配置默认值、语言键断言。

## 0.10.9 变更

> 注：0.10.9 当时误将激活实现为单层 30% / 70%；它只修复了批次停顿与 32/32 提示。第一层累进触发概率已在 0.10.10 恢复。

- **修复“学习看起来只到 31 次就判定”**：旧逻辑在一组 64 个样本的同一 tick 内，第 32 个样本刚把物品转入待激活，循环马上又拿剩下的 1 个去掷判定，动作栏的“已学成”会被同 tick 的判定结果覆盖，玩家只看到 1/32…31/32 后就出判定。0.10.9 在学习满 32 个的当次立即结束本 tick 的批次，不再继续消耗剩余堆叠；剩余物品留在左槽，必须等玩家再次编辑投入槽（放入、取出、交换，或自动插入）后才进行下一次激活判定（当时为单层 30% / 70%，见 0.10.10 修正）。等待状态写入方块实体 NBT，重新加载区块不会重置。
- **学习完成反馈**：第 32 个样本现在提示 `学习进度：32 / 32，已学成并进入待激活；再次投入将先判定是否触发激活。`，不会再被同 tick 的判定消息覆盖。32 个样本完成学习本身仍不掷概率；当时未实现第一层累进触发概率（已在 0.10.10 修正）。
- **静态验证**：`tools/validate_jar.py` 新增“达到待激活立即停止本批次、等待输入槽编辑才恢复、等待状态持久化、32/32 完成提示”的源码断言。

## 0.10.8 变更

- **七种宇宙单元分别着色**：通用创造单元、创造资源单元 I–V、创造权能单元不再共用同一蓝色宇宙层。新模型加载器 `simcreative:cosmic_tint` 继承 Re-Avaritia 原版 cosmic 的烘焙与渲染流程，保留原版宇宙着色器、遮罩与 16 帧呼吸节奏；只在宇宙层绘制期间按物品乘入不同的 shader 颜色——I 蓝、II 金、III 青、IV 绿、V 橙、通用创造单元玫红、创造权能单元紫。灰壳与基础色块保持原样，绘制后立即恢复渲染颜色，不影响其他物品或界面。
- **模型与构建**：7 个宇宙单元模型仍引用 `avaritia:mask/item` 遮罩，`loader` 改为 `simcreative:cosmic_tint`；`build.ps1` 自动从 mods 找到 Re-Avaritia jar、复制到 ASCII 路径 `build/avaritia-api.jar` 并加入 javac classpath。静态校验新增加载器、注册、编译产物与颜色恢复保护断言。

## 0.10.7 变更

- **呼吸灯亮度区间改为 0–75%**：七个创造类单元的底图色块与宇宙遮罩同步从 frame 0 的全暗（0%）呼吸到 frame 8 的 75% 亮度，再回落；仍为 16 帧、每帧 4 tick、`interpolate: true`、3.2 秒一轮。灰壳与中性像素保持不动，权能卡呼吸不变。
- **静态验证**：更新七组底图/遮罩哈希；断言 frame 0 底图色块与遮罩完全为 0，frame 8 遮罩峰值为 255×75%=191、色块仍有可见亮度；保留全色块覆盖断言。

## 0.10.6 变更

- **宇宙色块全覆盖**：七个创造类单元（通用创造单元、创造资源单元 I–V、创造权能单元）的宇宙遮罩改为覆盖原图所有彩色像素——包含左右外缘色块、三档明暗色以及原先因饱和度阈值漏掉的浅色高光；灰壳、描边、内部白色反光等中性像素不变。`cosmic_mask` 改为按 AE2 单元固定的 9 种中性机壳色排除，不再依赖中心区域或饱和度阈值。
- **呼吸灯最低亮度 75%**：七种宇宙单元的底图与遮罩仍在 16 帧、每帧 4 tick、`interpolate: true` 的节奏下同步呼吸，frame 0 由 35% 提高到 75%，frame 8 仍为 100%，3.2 秒一轮；权能卡不变。
- **静态验证**：`tools/validate_jar.py` 更新七组底图/遮罩哈希，并新增“全部 34/39 个彩色像素被遮罩覆盖且不覆盖任何中性壳色像素”和“最低/最高亮度约 75%”断言。

## 0.10.5 变更

- **驱动器外观实时同步修复**：权能驱动器改用 AE2 原版驱动器的 `writeToStream` / `readFromStream` 视觉同步通道（单元物品 ID + 硬件状态位 + 在线标志），客户端模型数据也从这份同步后的单元列表读取。原本只显示首次放入单元、不随取出或移位刷新的外观，现在取出、移位、增加或替换驱动器内的单元后也会立即刷新；槽位内容仍由服务端真实物品栏保存，不影响绑定、授权与学习数据。
- **静态验证**：`tools/validate_jar.py` 增加驱动器流式视觉同步断言，并禁止重新加入会绕过 AE2 更新包的自定义 `getUpdatePacket` / `getUpdateTag` 路径。

## 0.10.4 变更

- **七个宇宙单元的色块呼吸灯**：按用户要求，通用创造单元、创造资源单元 I–V 与创造权能单元的彩色色块现在和权能卡一样做 16 帧呼吸——frame 0 压暗到约 35% 亮度，frame 8 回到原本的满亮，每帧 4 tick 并开启帧间插值，一轮 3.2 秒。灰壳、白色反光件等中性像素在 16 帧内保持不动；`avaritia:cosmic` 宇宙层继续叠加，并由同相位的 16 帧遮罩一起明暗变化，宇宙流动与色块呼吸不再各走各的。
- **贴图生成**：`tools/generate_textures.py` 为这 7 个物品各生成 16×256 的彩色底图动画和同尺寸的 Avaritia 遮罩动画（附带 `frametime:4`、`interpolate:true` 的 `.mcmeta`）；`creative_unit` 不再直接引用 AE2 静态物品贴图，而使用生成器派生的 `simcreative:item/creative_unit`。预览图取最亮的 frame 8，因此静态预览外观与此前一致。
- **静态验证**：`tools/validate_jar.py` 对 7 个基础贴图与 7 个遮罩逐一核对 SHA-256、16×256 尺寸、动画元数据与 RGB 峰值/谷值帧位，并继续断言七个模型使用 `avaritia:cosmic` 与 `avaritia:mask/item` 遮罩；`creative_unit` 模型断言改为生成后的呼吸底图。

## 0.10.3 变更

- **移除试作的信息面板终端**：已按你的要求彻底删除 0.10.0–0.10.2 加入的只读终端，包括物品与部件注册、菜单/界面/网络包、物品模型与界面样式、中英文语言键、GuideME 指南条目，以及创造宗师进度中的对应条件。权能终端、权能驱动器、权能端口与权能玩法保持不变。
- **文档与验证器**：GuideME 索引、方块/机制说明、GUIDE 与 README 同步移除该功能；验证器改为断言注册物品为 20 个、jar 内不再残留任何相关类、资源、语言键或进度条件。

## 0.10.0 变更

- **两张新权能卡**：新增 `module_insight`（洞悉，夜视并高亮 32 格内生物）与 `module_voidstep`（踏虚，可在水与岩浆表面行走，潜行正常下沉），沿用权能卡写入与生效流程。
- **权能端口交互**：左侧 6 格可放普通物品、权能卡与空白单元；有数据的元件只能放右侧，空白单元放左侧不会被当作样本消耗。左侧投入物在同一 tick 内整组处理并恢复空槽位（0.10.9 修正：达到待激活的当次会停下并保留未处理堆叠，等待再次投入）；左键点击空的投入格会在聊天栏列出右侧单元中全部学习中、已学满待激活与已激活物品的进度。激活失败重置后的 5 秒（100 tick）冷却继续按物品 ID 生效。
- 学习与激活、多人绑定、同网共享、取物代价、权限与全部原有数值保持不变；Tier 规则仍是创造资源单元 I–V 的 2/4/8/16/32 容量。GuideME 改为 4 页精简教程/方块/机制/权能卡说明，保留全部 20 个物品索引，图标每行 2–3 个横向陈列；验证器同步扩至 20 个物品、9 种权能并移除旧 6 页断言。

## 0.9.1 变更

- **权能卡描边补全**：七张权能卡的右下边框此前误用了与外侧阴影相同的深色，导致画面上像“右边和下面缺了一条边”。现在右下改用由卡面底色与高光色混合的中亮描边，与左上高光一起闭合四边，同时保留像素斜面的明暗层次。
- **无垢图标居中**：将无垢的 6×6 灯窗图标改为对称菱形，并重新计算像素位置，使其水平、垂直中心都对齐灯窗与卡面的中心（7.5, 7.5）；其余六张权能卡的图标不动。
- **静态验证**：`tools/validate_jar.py` 新增逐帧检查七张权能卡下边/右边描边必须明显亮于外侧阴影，并检查无垢峰值帧的亮色图标包围盒精确居中。

## 0.9.0 变更

- **学习与激活重做**：普通物品仍先学习（默认 32 个样本，可配置）；完成学习后进入待激活，继续投入同 ID 物品时，默认 **30% 成功激活**、**70% 失败并重置**——失败重置会移除待激活状态并清空该单元中此物品的学习进度，需要重新学习。两项概率合计不足 100% 时，其余概率为“失败但保留待激活”。（此版本当时误删了第一层触发概率与按物品 ID 的累计计数；0.10.10 已恢复，30% / 70% 仅是最后层。）
- **操作反馈**：端口附近 32 格内的玩家会在动作栏看到学习进度、学习完成、激活成功 / 重置 / 保留失败、权能写入成功 / 失败等提示，并听到对应音效；绑定、取物和领取不足也有消息提示。
- **可配置数值**：新增 `config/simulated_creative/gameplay.json`，可调学习数量、激活成功率、重置率、权能卡成功率、绑定经验等级和取物代价。`/simcreative reload` 同时重载 `gameplay.json` 与 `unit_tiers.json`。
- **进度与统计**：新增 8 个物品进度（创造权能的起点、契约已成、知识入库、五阶资源、七权归一、权能封存、无中生有、创造宗师）；新增 8 个原版“统计信息”自定义统计，并新增管理员命令 `/simcreative stats`。
- **多人绑定与同网共享**：一张权能绑定卡可被多名玩家依次右键绑定，每人默认消耗 30 级经验，已绑定的玩家不会重复扣费；物品提示列出全部绑定玩家。同一 AE2 电网内，任意一台在线驱动器的有效绑定卡都会让该网络内**所有在线驱动器**的单元为该玩家授权，不再局限于“驱动器自己的卡槽给自己的单元授权”；不同网络不共享。
- **界面修正**：权能驱动器槽位改用 AE2 `AppEngSlot`（含容器适配器），恢复槽位背景的正确显示。
- **取物代价**：通过权能终端领取物品前会校验并扣除配置的代价，默认每领取 1 个物品消耗 **100 AE**，从已授权驱动器的 AE2 网络能量中扣除；也支持经验等级与 ME 存储物品代价。代价不足则不能领取并提示所需量。
- **创造资源单元扩充为 I–V**：容量改为 **2 / 4 / 8 / 16 / 32** 条（此前 I–IV 为 1/4/12/32），新增 V 级；中文名称统一为“创造资源单元 I–V”。`unit_tiers.json` 的 `minTier` 范围为 1–5。全物品“通用创造单元”仍是单独物品，不通过端口写入。
- **权能卡整理**：七张权能卡不再直接放进驱动器生效，只能投入权能端口写入空白创造权能单元；卡面去掉“针脚”装饰，无垢的中央图标居中，七个简介缩短。宇宙动态层保留；权能卡呼吸灯放慢为每帧 4 tick 并开启帧间插值（仍为 16 帧、3.2 秒周期），帧数和过渡流畅度保持不变，七个创造类单元（通用创造单元、创造资源单元 I–V 与创造权能单元）的宇宙动画不受影响（该静态描述已在 0.10.4 由用户要求的色块呼吸灯取代）。
- 指南（GuideME 六页）、GUIDE、README 与验证器同步到 0.9.0；`tools/generate_textures.py` 可重现全部贴图与宇宙遮罩。

> 早期版本（0.1–0.8）的玩法与实现说明已被上述当前规则取代。0.8.0 引入的七种权能、0.7.3 的 GuideME、0.7.4 的 Re-Avaritia 宇宙层模型和 0.7.5 的 AE2 升级槽面板仍保留。

---

## 1. 方块、物品与玩法

- **权能终端**：AE2 原版 `ItemTerminalPart` 子类，手持右键 AE2 线缆或可挂载面安装；在线时非扳手右键打开经典原版创造物品栏风格的目录（195×136、9×5 物品格、上下页签、滚动条、仅底部快捷栏为真实槽位）。模型、屏幕层与状态层均由 AE2 原版资源派生：灰壳、绿色屏幕。
- **权能驱动器**：AE2 网络节点，10 个单元槽 + 1 个 AE2 原版升级槽面板中的绑定卡槽。单元槽接受创造资源单元、通用创造单元、创造权能单元；**不再接受权能卡**。槽内单元使用 AE2 原版槽内模型，并由 `AuthorityDriveRenderer` 调用 `CellLedRenderer` 显示在线灯光。
- **权能端口**：AE2 原版 IO 端口的模型与显示变换，灰壳绿色强调。左侧 6 格投入任意物品；右侧 6 格接受创造资源单元或创造权能单元。投入后先快速累计学习样本；某物品第 32 个样本完成、刚进入待激活时会立即停止本批并停顿 0.5 秒，随后无需再次编辑或投入左槽，剩余堆叠会自动按每秒 20 个（每服务器 tick 1 个）继续判定。待激活物品每次先按“触发激活”概率判定（默认首次 0.01%，每次未触发 +0.02 个百分点，最高 5%），未触发则保留待激活；触发后才进行最后层 30% 成功 / 70% 重置的判定。点击空左槽可查看学习/待激活/已激活进度。失败重置后同一物品 ID 5 秒内不能再次尝试。
- **权能绑定卡**：手持右键把自己加入绑定名单。默认消耗 30 级经验；已绑定玩家不重复扣费；不同玩家可依次绑定同一张卡。提示显示绑定人数、玩家名和当前配置的经验代价。
- **创造资源单元 I–V**：记录具体物品 ID，容量 2/4/8/16/32；已激活与待激活条目共同占容量。每个新物品先学习默认 32 个样本，学完后待激活（终端中灰色背景、提示“需要激活”、不可拿取）；停顿 0.5 秒后自动消耗剩余投入，按每秒 20 个的速度先掷 0.01% 起、每次未触发 +0.02 个百分点、最高 5% 的“触发激活”概率，触发后再按 30% 成功 / 70% 重置判定。
- **通用创造单元**：全物品通用单元。放进任一已授权网络的在线驱动器后，终端显示全部原版创造模式页签与物品；仍可受取物代价限制。
- **创造权能单元**：保存一张权能卡对应的权能，容量 1。权能卡写入前需要空白的权能单元。
- **九张权能卡**：`module_flight` 御风、`module_invulnerable` 不朽、`module_satiety` 无饥、`module_instant_mine` 瞬掘、`module_armament` 军械、`module_purity` 无垢、`module_revival` 复苏、`module_insight` 洞悉、`module_voidstep` 踏虚。它们只能通过权能端口写入创造权能单元；默认 50% 成功，成功/失败均消耗投入的 1 张卡。
- 全部物品无合成配方。

### 1.1 权能端口：学习与激活

1. 左侧投入格放物品或权能卡，右侧放对应的创造资源单元或空创造权能单元。
2. 权能卡：按 `ability_card_success_percent`（默认 50%）写入；成功或失败均消耗 1 张卡；不参与学习或普通物品概率。
3. 普通物品新 ID：累计学习进度到 `learning_required`（默认 32）；期间不掷概率。第 32 个样本当次提示 `32 / 32` 并进入待激活，同时暂停本批次处理并停顿 **0.5 秒（10 tick）**，剩余堆叠留在输入槽；无需再次编辑左槽，停顿结束后会自动继续判定。
4. 已待激活的物品：停顿结束后自动继续，只送往保存它的那个单元；每个服务器 tick 最多消耗 1 个输入做一次激活尝试（20 tick/秒下即每秒 20 个）。每次先掷第一层“触发激活”概率：`activation_trigger_start_percent`（默认 0.01%）+ `activation_trigger_step_percent`（默认 0.02 个百分点）× 该物品 ID 此前连续未触发的次数，最后不超过 `activation_trigger_max_percent`（默认 5%）。
   - 未触发：消耗本次输入，保持待激活，该 ID 的累进计数 +1；动作栏提示本次与下次触发概率。
   - 触发：该 ID 的累进计数清零，并立即进入最后层判定。
5. 最后层判定（只在第一层触发后发生）掷 0–1 随机数：
   - `< 成功率`（默认 30%）：移除待激活并加入已激活条目；终端可领取。
   - `成功率 ≤ x < 成功率 + 重置率`（默认到 100%）：移除待激活并清零该单元中该 ID 的学习进度；需要重新学习。
   - 其余：失败但保持待激活（只有成功与重置合计 <100% 时存在）。
6. 每次找到目标并处理，无论结果都消耗 1 个输入。处理结果向 32 格内玩家发送动作栏提示并播放音效。完成学习后若仍有未处理的剩余堆叠，先停顿 0.5 秒再自动继续；剩余暂停 tick 写入方块实体 NBT，重新加载区块后会从剩余暂停自动继续。

### 1.2 驱动器授权与共享

- 权限按 **AE2 电网（IGrid）** 聚合：`AuthorityService.networkBindings()` 遍历所有已加载且在线的驱动器，收集各驱动器绑定卡的 player UUID；同一网格内只要有驱动器携带绑定你的有效绑定卡，该网格内所有在线驱动器的单元槽内容就会合并为你授权。
- 单元内容仍只按驱动器自己的槽位读取，不扫描 ME 存储。不同 AE2 网格不共享绑定或单元。
- 权限来源：创造资源单元已激活条目、待激活条目（仅灰显）、通用创造单元（全部物品）、创造权能单元记录的权能。直接放在驱动器里的权能卡不再生效。
- 驱动器掉线、断电、失去频道、区块卸载或被拆，或者提供绑定/单元的物品被取走时，对应权限立即刷新失效。

### 1.3 权能终端与取物代价

- 终端用原版创造模式页签的显示名、图标与物品归属；只显示包含已激活或待激活物品的页签（拥有通用创造单元时显示全部页签和全部物品）。
- 左键取一组，右键或 Shift+左键取 1 个；堆叠数量按 `maxStackSize`。
- 每次发放前 `AuthorityService.chargeWithdrawal(player, 实际数量)` 从已授权网络/玩家收取代价：
  - `ae`：按 `amount × 数量` 从已授权网格的 AE 能量服务抽取。
  - `xp_levels`：按 `ceil(amount × 数量)` 扣除玩家经验等级。
  - `me_item`：从已授权网络的 ME 存储抽取 `count × 数量` 个指定物品。
- 默认只有一项 `ae` 代价 100/个。所有配置代价必须由同一个已授权网格/玩家支付成功才发放物品；不足时提示并拒绝领取。`withdraw_costs` 为空数组表示免费。
- 取物后 `ModStats.ITEMS_TAKEN` 按实际数量累计玩家统计。

### 1.4 七种权能

| 权能 | 效果 |
| --- | --- |
| 御风 `flight` | 打开原版 `mayfly`；失去授权恢复此前 `mayfly/flying` 状态 |
| 不朽 `invulnerable` | 取消一般伤害；带 `bypasses_invulnerability` 的伤害仍生效 |
| 无饥 `satiety` | 维持饱食/饱和/消耗度为最佳值，免疫饥饿伤害 |
| 瞬掘 `instant_mine` | 左键瞬间破坏方块并正常掉落，不检查工具和硬度 |
| 军械 `armament` | 修复背包内可损坏装备；弓不耗箭、弩返还弹药、投掷三叉戟返回 |
| 无垢 `purity` | 免疫摔落/火焰/溺水/冰冻/闪电及多种环境伤害，清除有害状态效果 |
| 复苏 `revival` | 致命伤免死回满，5 分钟冷却；持有时每秒恢复 2 点生命 |

权能只来自网络内已授权驱动器的创造权能单元。

### 1.5 成就与统计

- 8 个进度（`data/simcreative/advancement/`）：获得权能端口、获得绑定卡、获得创造资源单元、同时持有 I–V、集齐七张权能卡、获得创造权能单元、获得通用创造单元、同时持有全部 20 个 CMNHcore 物品。全部由原版 `minecraft:inventory_changed` 触发，显示在原版进度界面。
- 8 个原版自定义统计（`ModStats`，写入 `Stats.CUSTOM`，可在原版统计信息界面的“常规”页看到）：完成学习、成功激活、失败重置、激活失败（含第一层未触发与最后层失败保留）、成功写入权能、写入权能失败、从终端取出的物品、绑定次数。
- 管理员可用 `/simcreative stats` 查看已加载驱动器、在线数、绑定玩家数、已激活/待激活条目数、权能单元数、通用创造单元数。

---

## 2. 命令

```text
/simcreative reload  重新读取 unit_tiers.json 与 gameplay.json，并刷新在线权限（OP 等级 2）
/simcreative stats   显示当前已加载驱动器的统计（OP 等级 2）
```

## 3. 配置文件

均位于实例 `config/simulated_creative/` 下（版本隔离实例在 `versions/Chapter Of Meteor：New Horizon/config/simulated_creative/`），首次启动生成默认文件；修改后 `/simcreative reload` 或重启。

### 3.1 `gameplay.json`

```json
{
  "learning_required": 32,
  "activation_trigger_start_percent": 0.01,
  "activation_trigger_step_percent": 0.02,
  "activation_trigger_max_percent": 5.0,
  "activation_success_percent": 30.0,
  "activation_reset_percent": 70.0,
  "ability_card_success_percent": 50.0,
  "binding_cost_experience_levels": 30,
  "withdraw_costs": [
    { "type": "ae", "amount": 100.0, "item": "", "count": 1 }
  ]
}
```

- `learning_required`：学习样本数，最小 1。
- `activation_trigger_start_percent` / `activation_trigger_step_percent` / `activation_trigger_max_percent`：第一层“触发激活”概率的起始值（默认 0.01%）、每次未触发后的增量（默认 +0.02 个百分点）与上限（默认 5%）。按物品 ID 全服共享累进计数；第一层触发时计数清零。旧配置缺少这些键时自动补默认值并写回。
- `activation_success_percent` / `activation_reset_percent`：0–100；两者之和超过 100 时重置率会被限制为 `100 - 成功率`。
- `ability_card_success_percent`：权能卡写入成功率，0–100。
- `binding_cost_experience_levels`：每名玩家绑定消耗的经验等级，最小 0。
- `withdraw_costs`：每取 1 个物品的代价列表。`type` 可为 `ae`、`xp_levels`、`me_item`；`amount` 为每单位消耗量（负数会被归零），`me_item` 使用 `item` 物品 ID 与 `count` 每次数量。未知类型或无效物品会被忽略并记日志。空列表 = 免费。
- 无效 JSON 会记录错误并在本次运行回退到默认值（同时保留 `gameplay.invalid.json` 备份）。

### 3.2 `unit_tiers.json`：创造资源单元最低阶

```json
{
  "_comment": "match: exact item id, namespace:*, *, or #tag; minTier: 1-5; highest matching minTier wins",
  "rules": [
    { "match": "minecraft:nether_star", "minTier": 5 },
    { "match": "minecraft:diamond", "minTier": 2 },
    { "match": "#c:ingots", "minTier": 2 }
  ]
}
```

- 默认所有物品最低阶为 1（创造资源单元 I），`rules` 可为空。
- `match` 支持完整 ID、`namespace:*`、`*`、通配符、`#命名空间:标签`；多条匹配取最高 `minTier`（限制 1–5）。
- `minTier` 只限制写入时所需单元阶位，不改变终端页签。旧 `categories.json` 不再读取。

---

## 4. 安装、源码与构建

### 安装

把 [build/libs/CMNHcore-0.10.15.jar](build/libs/CMNHcore-0.10.15.jar) 复制到实例 `mods` 目录（先完全退出游戏并删除旧的 `CMNHcore-*.jar`，只保留新版本）：

```text
D:\MC\串子服务器\Chapter Of Meteor：New Horizon\versions\Chapter Of Meteor：New Horizon\mods
```

依赖：`ae2` ≥ 19.2.20、NeoForge ≥ 21.1.169、Re-Avaritia ≥ 1.4.5（必需，基于其 `avaritia:cosmic` 渲染流程）；Jade / GuideME 为整合包内的可选集成。

### 构建与校验

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File build.ps1
python tools\validate_jar.py
```

- 源码：`src/main/java/dev/simcreative/`（30 个 Java 文件，含 `GameplayConfig.java`、`PityData.java`、`ModStats.java`、`CosmicTintModelLoader.java`）。
- 资源：`src/main/resources/`（TOML、模型、贴图、语言、20 个物品模型、8 个进度、4 页精简 GuideME 指南与界面样式）。
- 贴图生成：`tools/generate_textures.py`（从 AE2 原版贴图重着色灰壳/绿色；17 张物品贴图，其中 7 个宇宙单元为 16 帧 16×256 彩色底图动画，9 张权能卡为 16 帧呼吸灯、绑定卡为静态图；另有 7 张同相位 16 帧宇宙遮罩和终端/端口/驱动器的 AE2 派生资源）。宇宙单元与权能卡的呼吸灯均为每帧 4 tick 并启用插值（`frametime: 4`、`interpolate: true`，16 帧、3.2 秒）；无垢图标居中、去针脚。
- 静态验证：`tools/validate_jar.py`（jar 结构、20 物品、9 种权能、9 张权能卡、5 级创造资源单元容量 2/4/8/16/32、语言、8 个进度、8 个自定义统计、`gameplay.json` 默认值、两层激活概率与 `PityData` 持久化、共享绑定与取物代价源码守卫、7 个宇宙单元的 `simcreative:cosmic_tint` 加载器/注册/颜色恢复与呼吸动画哈希/元数据/峰谷帧位断言、4 页精简指南与横向多图标行断言、已删除功能无残留断言）。

### 实现速览（0.10.14）

- `GameplayConfig`：读写 `simulated_creative/gameplay.json`，带范围校验、默认值与 `/simcreative reload` 重读；百分比对外提供 0–1 概率。
- `AuthorityPortBlockEntity.processOne`：学习进度来自 `DiskData.learningProgress/setLearningProgress`；学满后 `addLearned` 并清零进度，同时设 `activationPauseTicks=LEARNING_COMPLETE_PAUSE_TICKS`（10 tick = 0.5 秒）并立即结束当前批次。`serverTick` 在暂停期间每 tick 递减（用 `super.setChanged()` 持久化剩余 tick），归零后无需编辑输入槽便自动继续；暂停剩余 tick 存入 NBT `ActivationPauseTicks`，加载时夹在 0–10。`processOne` 返回处理类型，`serverTick` 遇到 `ACTIVATION` 立即结束本 tick，所以待激活阶段每个服务器 tick 最多消耗 1 个输入（每秒 20 个）；新物品学习仍在一个 tick 内批量累计。待激活后先取 `PityData.get(serverLevel).attempts(inputId)` 并以 `GameplayConfig.activationTriggerChance(previousAttempts)` 掷第一层：未触发则 `setAttempts(nextAttempts)` 并保留待激活；触发则 `setAttempts(inputId, 0)`，再使用 `activationSuccessChance()/activationResetChance()` 做最后层判定。成功 `removeLearned+addEntry`，重置 `removeLearned+setLearningProgress(...,0)`，剩余不修改；`ModStats` 与动作栏、音效反馈一并发生。
- `PityData`：`SavedData`（主世界 `simcreative_pity`，`SCHEMA=3`），按物品 ID 保存第一层连续未触发次数，`attempts/setAttempts` 与 `setDirty()` 持久化；加载时 schema 不匹配的旧档自动丢弃。它是按物品 ID 全服共享的累进计数，不是保底保触发，也不替代最后层 30% / 70% 判定。
- `DiskData`：`GENERAL_CAPACITY = {2,4,8,16,32}`；新增 `removeLearned`、`setLearningProgress`；绑定卡存储改为 `bound_players` 列表并兼容迁移旧 `bound_uuid`/`bound_name`；`addBinding` 去重返回是否新增。
- `AuthorityService`：`networkBindings()` / `authorizedGrids()` 按电网共享；`bindCard` 支持追加多个绑定并扣配置经验；`chargeWithdrawal` 与 `canPayFromGrid` 校验/扣除 AE、经验、ME 物品；`takeCreativeItem` 扣除成功后发放并累计统计。
- `AuthorityDriveMenu`：用匿名 `BaseInternalInventory` 适配原版 `Container` 后传入 AE2 `AppEngSlot`，保留读取驱动器自身槽位的授权规则。
- `ModItems`：`GeneralDiskItem` 最高阶支持 5，名称“创造资源单元”；`ModuleItem.appendHoverText` 显示缩短后的权能效果与用法；`BindingCardItem` 显示全部绑定玩家（超过 `TOOLTIP_LIMIT` 时以“还有 N 人”折叠）及当前经验代价。
- `ModStats`：注册 8 个 `Registries.CUSTOM_STAT` ResourceLocation，使用 `Stats.CUSTOM.get(id)` 计入原版统计并在统计界面按本地化键显示。
- `CosmicTintModelLoader`：`simcreative:cosmic_tint` 几何加载器先按 Avaritia 相同步骤移除 `cosmic` 对象并烘焙基础 `BlockModel`，再返回 `CosmicBakeModel` 子类；仅重写 `renderCosmicLayer`，用 `RenderSystem.setShaderColor` 给该宇宙层乘上按物品区分的 RGB 色并 `finally` 还原旧颜色。
- 资源：7 个宇宙单元模型使用 `simcreative:cosmic_tint`；0.10.0 新增 `module_insight`/`module_voidstep` 模型贴图。生成器可重建 17 张物品贴图（7 个宇宙单元底图为 16 帧竖条）、7 张宇宙遮罩（同为 16 帧竖条）与 AE2 派生资源；`creative_unit` 模型引用生成后的 `simcreative:item/creative_unit`。

## 5. 当前限制与排错

- **实机验证**：已通过离线 javac 编译（30 个 Java 文件）与静态校验；安装前确认游戏已退出，避免旧 jar 被占用。
- 终端右键只提示离线/没有页签：检查终端所在 AE2 线缆是否加载、有电、有频道；同一 AE2 电网里至少有一台在线驱动器的绑定卡包含你；网络内在线驱动器单元里要有对应条目或通用创造单元。待激活物品灰显不可领取，需继续投入直到成功激活。
- 取物失败：默认每取 1 个消耗 100 AE；若配置了 `me_item` / `xp_levels`，检查网络 ME 存储/你的经验等级。携带通用创造单元虽解锁全部物品，但仍受取物代价限制（`withdraw_costs: []` 可关闭）。
- 端口不处理：右侧没有对应写入目标；新物品学习完还需要一次成功激活；失败重置后要重新学习；权能卡不能再直接放进驱动器。
- 指南：GuideME 需由整合包启用；全部 20 个物品在指南索引里，悬停物品按 G 打开四页精简指南（精简教程/方块与物品/机制/权能卡），图标横向多列陈列。
