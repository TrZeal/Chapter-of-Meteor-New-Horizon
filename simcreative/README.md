# 千机星穹（CMNHcore）

《星之篇章：新视野》的独立权能拆分模组（`0.11.0` 起已彻底脱离 AE2）：把物品样本投入已成型的**奶豆核心**（`cmnh:naidou_controller`）写入**创造资源单元**，把权能卡写入**创造权能单元**，分别装入**圆墩墩奶龙核心**（承载资源与通用创造单元）与**肌肉奶龙核心**（承载创造权能单元）；玩家使用**权能绑定卡**授权，手持便携无线**权能终端**随时打开创造目录取用物品。

- 版本：`0.12.3`
- 环境：Minecraft `1.21.1`、NeoForge `21.1.268`、Re-Avaritia `1.4.5`、Curvy Pipes `1.15+`
- 模组 ID：`simcreative`（统一承载 `simcreative:*` 与 `curvy_magic:*` 命名空间，并通过 NeoForge 官方 Jar-in-Jar 内嵌 `arcanegrid`）
- 已打包文件：[build/libs/CMNHcore-0.12.3.jar](build/libs/CMNHcore-0.12.3.jar)
- 贴图预览：[docs/texture_preview.png](docs/texture_preview.png)
- 玩家指南：[GUIDE.md](GUIDE.md)

## 0.12.3 变更

- **武器古遗物镶嵌全面对齐神化宝石镶嵌方式（无模板锻造台直镶 + 摘除符石无损取下 + 神化同款图标孔位 Tooltip）**：
  - `ArtifactInlaySmithingRecipe` 改为模板槽留空（`Ingredient.EMPTY`）：在锻造台直接放入「武器 + 已鉴定莱特兰古遗物」即可无模板镶入完整 5 个部位（头饰、项链、手镯、腰带、身体各 1 枚，仅词条不触发套装效果），操作方式与神化宝石完全一致且零冲突。
  - 新增 `ArtifactWithdrawalSmithingRecipe` 与 `SmithingMenuWithdrawalMixin`：锻造台模板槽留空放入「已镶嵌武器 + `apotheosis:sigil_of_withdrawal` 摘除符石」即可一次性无损取回全部古遗物（若同时镶有神化宝石则自动让位给神化先取宝石，再取一次即取回全部古遗物）。
  - 新增 `ArtifactSocketTooltipComponent` 与 `ClientArtifactSocketTooltipComponent`，直接复用神化 `apotheosis:textures/gui/socket.png` 9×9 镶孔框与缩放 0.5× 的真实古遗物图标在武器 Tooltip 中绘制 5 部位镶孔，按住 `Shift` 展开全部副词条。

## 0.12.2 变更

- **武器古遗物镶嵌扩展为完整 5 部位一套（仅词条，不触发套装效果）**：
  - `ArtifactInlayHelper` 槽位上限从 3 扩为 5（头饰、项链、手镯、腰带、身体各 1 枚，同部位不可重复镶嵌，允许任意跨套装自由混搭或完整镶入一整套 5 件），按部位顺序排序存储并在 Tooltip 直接标出 `[头饰]` / `[项链]` / `[手镯]` / `[腰带]` / `[身体]`。
  - 仅叠加 5 枚古遗物的主词条与全部副词条，明确不触发莱特兰古遗物 2/4/5 件套装效果（套装效果仍由饰品栏独立结算）。

## 0.12.1 变更

- **武器古遗物镶嵌系统（`curvy_magic:artifact_inlay_smithing_template`）**：
  - 新增原版锻造模板物品「古遗物镶嵌锻造模板」、武器持久化数据组件 `curvy_magic:weapon_artifacts`（基于 `ItemContainerContents`，锻造台升阶武器自动保留）、自定义锻造台配方 `curvy_magic:artifact_inlay_smithing` 与工作台无损拆卸配方 `curvy_magic:artifact_extract_crafting`。
  - 通过隔离软桥接 `ArtifactInlayBridge` 直接读取莱特兰古遗物（`l2artifacts`）原生 `ArtifactStats`，在 `ItemAttributeModifierEvent` 动态将已镶嵌古遗物（每把武器最多 3 枚）的主词条与全部副词条按独立槽位 ID 挂载至武器主手属性，全面支持原版与模组近战/弓弩/三叉戟/重锤/法杖类武器；在任意 2×2 或 3×3 合成格将武器与模板合成可逐枚无损拆出古遗物且不消耗模板与武器附魔耐久。
  - 客户端 Tooltip 自动展示武器当前镶嵌孔位、品阶配色、强化等级与主词条摘要（按住 `Shift` 展开全部副词条）。
- **星穹秘境五阶难度整体抬升（I 阶起对标原 III 阶）**：
  - `DomainConfig` 将 I–V 阶默认恶意等级从 `[20, 55, 105, 175, 260]` 上调至 `[105, 175, 260, 360, 480]`（回退血攻倍率同步上调至 `[2.2, 3.2, 4.5, 6.2, 8.5]` 与 `[1.55, 1.90, 2.35, 2.90, 3.60]`），并支持检测旧默认 `settings.json` 自动平滑迁移。
  - `DomainWaveEngine` 同步调整为 I 阶起全阶位强制满词条（上限 4 条、全局禁用「不死」），以承接武器镶嵌古遗物后的战力曲线。

## 0.12.0 变更

- **三大自制模组合一（`CMNHcore` + `Curvy Magic` + `Arcane Grid` → 单一 `CMNHcore-0.12.0.jar`）**：
  - 将原 `CurvyMagic`（1.2.24）全部源码、资源、`curvy_magic.mixins.json` 及全部功能（弯曲魔力/魔源管道、双奶龙与奶豆核心引擎、四阶星穹仓口与五合一输入总成、星穹温室作物同步、星隙光幕与万机星穹传送门渲染/JEI 插件、炼金魔源通道扩展、新生魔艺原生收容罐识别、背倍加升级锻造模板与全阶继承）完整并入 `CMNHcore`，由 `SimCreativeMod` 统一初始化并保持全部 `curvy_magic:*` 注册表 ID 与旧存档 100% 兼容。
  - 通过 NeoForge 官方 Jar-in-Jar（`META-INF/jarjar/metadata.json` → `META-INF/jarjar/arcanegrid-1.0.1.jar`）内嵌 `Arcane Grid`（奥术 ME 控制器与奥术线缆），保留 `arcanegrid:*` 命名空间、`config/arcanegrid-server.toml` 与 `SpiritCensusMixin` 全部兼容，同时 `mods/` 目录只需维护单个 `CMNHcore-*.jar`。

## 0.11.31 变更

- **星穹秘境赐福与地脉增益严格限定在副本内，离场 / 掉线重连自动清除**：
  - `DomainBlessing` 新增 `grantDomainEffect` / `clearDomainEffects`，将星渊无尽三选一赐福与副本周期地脉效果登记至玩家持久化 NBT（`simcreative_domain_effects`），不干扰玩家自备药水、信标或饰品增益。
  - 在正常退场（`DomainInstance.evacuatePlayer`）、掉线（`DomainManager.onPlayerLogout`）、重连回城（`DomainManager.onPlayerLogin` / `restoreToSafeBase`）及跨维度离场（`PlayerChangedDimensionEvent`）时自动剥离全部副本增益，杜绝掉线或离场后把无尽赐福带出副本。

## 0.11.30 变更

- **修复诡厄敌意「野火（`HostileWildfire`）」与 Apothic Attributes 冲突导致的网络协议错误踢出存档**：
  - 根因：客户端处理 `ClientboundDamageEventPacket` 时，原版 `LivingEntity.handleDamageEvent` 调用 `hurt(generic, 0)`，`goetyhostility` 的 `HostileWildfire.hurt` 在 `damageContainers` 栈为空时直接调用 `getDamageAfterMagicAbsorb`，触发 `ApothicAttributes`（`apoth_sunderingApplyEffect`）调用 `damageContainers.peek()` 抛出 `EmptyStackException`，导致客户端网络协议报错踢出。
  - 新增高优先级通用 Mixin `LivingEntityDamageStackMixin`，在 `getDamageAfterMagicAbsorb` 与 `getDamageAfterArmorAbsorb` 入口检测到 `damageContainers` 为空时临时压入兼容 `DamageContainer` 并在返回时安全弹出（正常受击路径零开销零改动），彻底根治该断线崩溃。

## 0.11.29 变更

- **彻底拦截星穹秘境（含星渊无尽）内怪物死亡生成的宝箱与方块掉落**：
  - 新增通用 Mixin `DomainBlockGuardMixin` 拦截 `Level.setBlock`，结合 `DomainArenaBuilder.isForbiddenDomainDropBlock` 在源头阻止诡厄巫法红石傀儡/首领死亡放置的 `goety:lofty_chest`（华丽宝箱）、各类诡厄宝箱/宝库/瓮/头骨、铁魔法宝库、灾变重生笼以及非通关中央位的任何 `lootr:*` 战利品容器。
  - `DomainInstance.recordBossPos` 改为 48 槽滚动队列（修复星渊无尽累积超过 32 只怪死亡后不再记录清理坐标的问题），并在 `LivingDeathEvent`、`EntityLeaveLevelEvent` 与 `RightClickBlock` 增加未授权 `RandomizableContainer` 战利品箱即时清空兜底，保证副本内仅通关后中央唯一 Lootr 战利品箱生效。

## 0.11.28 变更

- **F3 与主界面视觉替换文案调整**：
  - `DisplaySpoofHelper` 将 `neoforge` / `fabric` 统一按原大小写风格替换为 `forbric`（`Forbric` / `FORBRIC`），并新增 `modern` → `classic`（`Classic` / `CLASSIC`，使主界面 `ModernFix 5.28.0+mc1.21.1` 显示为 `ClassicFix 5.28.0+mc1.21.1`）。

## 0.11.27 变更

- **星穹秘境场内怪物零掉落，全部战利品统一汇聚于中央 Lootr 战利品箱**：
  - `DomainEventHandler` 新增双优先级 `LivingDropsEvent`（`HIGHEST` + `LOWEST`）拦截及 `EntityJoinLevelEvent` 非玩家掉落物 / 灵灾精魂实体拦截，彻底禁止副本内任何普通怪、精英怪与首领掉落战利品；同时通过通用 Mixin `PlayerDropMixin` 与 `ItemTossEvent` 标记所有玩家主动丢弃/界面拖出物品，确保玩家自身丢物绝不误删。
  - `DomainInstance.beginLooting` 改为每次通关始终在场地中央生成带金色光柱提示的 Lootr 独立战利品箱（每人独立箱内掉落、首次开启扣除 1 枚对应阶位秘钥，默认领取倒计时提升至 `30` 秒），不再直接塞入背包；`DomainLootGenerator` 同步将莱特兰恶意材料（`hostility_essence` / `miracle_powder` / `chaos_ingot`）及灾变/诡厄/灾变法术书首领附属掉落实装进 Lootr 奖励生成，并严格将星渊无尽与全副本堆叠数约束在 27 格单箱容量以内。
  - `DomainIntelScreen` 右栏补充「战利品机制：场内零掉落 · 统归 Lootr」说明，并同步更新星渊无尽首领数文案（23 位）。

## 0.11.26 变更

- **星穹秘境首领征讨扩展至 25 本（新增诡厄、诡厄敌意与铁魔法 7 大新首领）**：
  - `DomainCatalogSeeder` 新增 7 座 III–V 阶球形碗状首领征讨本并支持旧存档自动补齐：`boss_goety_apostle`（使徒 · 渎神祭坛）、`boss_goety_vizier`（灾厄宰相 · 暗影厅堂）、`boss_goety_redstone_monstrosity`（红石巨兽 · 熔铁巨炉）、`boss_goety_ender_keeper`（末影守护者 · 虚空回廊）、`boss_goety_wildfire`（野火 · 炽焰炼狱）、`boss_irons_dead_king`（死者之王 · 地下墓穴）与 `boss_irons_fire_boss`（提洛斯回响 · 远古城堡），各自配备对应先锋波次、主题地脉与核心保底掉落/首领唱片。
  - `DomainWaveEngine` 同步将 7 位新首领编入星渊无尽每 5 层陆战首领池（16 → 23 位）并扩充 6 种诡厄/铁魔法精英怪至常规层怪池（18 → 24 种）；细化 `isDomainEnemyMob` 区分「玩家自有仆从」与「首领召唤敌对仆从」，确保使徒/灾厄宰相/死者之王召唤的仆从同样严格锁定玩家。

## 0.11.25 变更

- **F3 调试界面与主界面（`TitleScreen`）纯视觉文本注入**：
  - 新增 `simcreative.mixins.json` 及 3 个客户端 Mixin（`FontMixin`、`BrandingControlMixin`、`MinecraftTitleMixin`）与事件作用域桥接 `DisplaySpoofClientEvents` / `DisplaySpoofHelper`，仅在渲染 F3 调试层（`VanillaGuiLayers.DEBUG_OVERLAY`，同时覆盖原版 F3、BetterF3 与 `CustomizeGuiOverlayEvent.DebugText`）与主界面（`TitleScreen`，含 NeoForge 品牌行、FancyMenu 层与回退窗口标题）期间生效，按原大小写风格将所有显示文本中的 `neoforge` → `farbic`、`java` → `rust`、`minecraft` → `miniworld`（保留 BetterF3 彩色分段与背景框宽对齐）。
  - 严格限定为纯视觉展示，不改动 `BrandingControl.getClientBranding()` / `getServerBranding()` 网络握手、物品/方块注册 ID、JEI、任务书、聊天栏或局内菜单，且不影响玩家既有 `config/f3_mixin-client.toml` 配置。

## 0.11.24 变更

- **「出怪与数值」独立为宽松双栏子窗口（`DomainIntelScreen`）**：
  - 移除原先塞在 `DomainLobbyScreen` 与 `AutoDomainGateScreen` 窄中栏里的内嵌子页签与文字预览条，恢复主大厅中栏的清爽留白，并在结算凭证上方放置独立的「查看出怪与数值」按钮。
  - 新增 `376×224` 独立模态子窗口 `DomainIntelScreen`：顶栏带副本标题、实时可切换的 `I–V`（首领本 `III–V`）难度按钮与关闭键，左栏为「波次出怪名单」（左名右数量对齐，零折行），右栏为「怪物数值与规则」（标签左对齐 / 数值右对齐，分组展示小怪与首领恶意等级、血攻倍率、线性公式、组队/无尽递增、词条上限禁不死与 128 格锁敌），按 `ESC`、点击返回键或窗口外空白处即无缝返回主大厅并同步所选阶位。

## 0.11.23 变更

- **首领征讨副本取消 V 阶独占，全面开放 III–V 阶**：
  - `DomainConfig` 新增 `BOSS_MIN_TIER = 3` 与统一校验/归一化逻辑（`isTierAllowed`、`clampTier`、`normalizeBossDifficulties`），自动为旧版仅含 V 阶的 `boss_domains/*.json` 补齐 III/IV/V 三阶配置；`DomainCatalogSeeder` 同步改为默认生成 III–V 阶（量子秘钥 / 星穹秘钥 / 终焉秘钥，限时 `525 / 560 / 595` 秒）。
  - `DomainLobbyScreen` 与 `AutoDomainGateScreen` 选中首领本时仅置灰 I–II 阶、完整开放 III–V 阶切换，实时联动展示各阶秘钥、古遗物品阶（特质 / 传奇 / 神化）与「出怪与数值」面板的恶意等级及血攻倍率。
  - `DomainManager`、`DomainGateBlockEntity`、`DomainPartyHelper`、`DomainCommands`、`AutoDomainGateBlockEntity`、`DomainLootGenerator`、`DomainMemoryChipItem` 与 `DomainSimulatorBlockEntity` 全面接入 III–V 阶（星穹演武机首领本按 III / IV / V 阶分别消耗 `48,000 / 80,000 / 128,000 FE/t`）。

## 0.11.22 变更

- **秘境之门与自动化秘境之门界面新增实时「出怪与数值」面板**：
  - `DomainConfig` 同步读取 `config/l2configs/l2hostility-server.toml` 的 `healthFactor`、`damageFactor` 与 `maxTraitCount`；`DomainLobbyPayload` 与 `AutoDomainPayload` 共用 `buildDomainView` 向下发各阶波次出怪名单（含阶位倍率换算后的精确数量）、含地脉加成的实际小怪/首领恶意等级与递增参数。
  - `DomainLobbyScreen` 与 `AutoDomainGateScreen` 中央详情区新增「概览与产出 / 出怪与数值」双子页签：概览页底部直接展示实时恶意等级、血攻倍率与出怪速览（点击即跳转详表），详表页支持滚轮浏览完整波次出怪名单、实时按当前所选阶位与组队人数换算的恶意等级与线性血攻公式、出怪倍率、禁「不死」词条及 128 格玩家锁敌铁律。

## 0.11.21 变更

- **秘境之门与自动化秘境之门开启后投影上移至拱门顶部**：
  - 将 `DomainGateRenderer` 与 `AutoDomainGateRenderer` 在门幕开启/运行时的 3D 首领虚影（`y = 4.82`）与古遗物徽记物品（`y = 5.20`）由门洞内部移至拱门顶冠上方悬浮展示，保持门内流光幕完整纯净，同步上移状态浮字（`y = 6.08 / 6.82`）并扩展渲染包围盒高度至 `7.5` 格防视锥裁切。

## 0.11.20 变更

- **星穹启程之剑 3D 悬浮剑体 + 全门体多方块精准碰撞箱与全身可交互**：
  - **悬浮启程之剑（`simcreative:domain_pylon`）**：新增 `DomainPylonBlockEntity` 与 `DomainPylonRenderer`，将场地中央的启动装置升级为高约 `2.85` 格的原神风格悬浮星穹长剑（洁白双刃剑身 + 青金血槽 + 香槟金飞翼护手与紫金星晶 + 旋转地面/护手双光环 + 剑顶交互提示）；3 格全剑身均可右键开启挑战（空手或手持武器皆可触发）、**全程零碰撞箱**（玩家可自由穿行不卡位），右键开战后立即伴随闪光与星光粒子**整剑消散**。
  - **秘境之门与自动化秘境之门全身可交互 + 按 3D 建模贴合碰撞箱**：新增不可见结构代理方块 `DomainProxyBlock` / `DomainProxyBlockEntity`，为两座 3.4×4.6 格神殿拱门自动布设 12 格环绕代理（共 13 格精准贴合门柱、石阶、门扇、拱额与顶冠轮廓），且旧存档已放置的门在区块加载时自动补齐代理无需重放；门体任意位置均支持右键交互、破坏联动与中键吸取，并接入 `DomainJadePlugin` 代理转发；闭门时门柱与双扇石门为实体碰撞箱，开门展开光幕后门洞中央碰撞箱实时清空以便丝滑步入传送，同时门柱、横梁、圆弧门拱与顶冠保留精准实体碰撞箱。

## 0.11.19 变更

- **星穹秘境全面统一碗状竞技场、禁「不死」词条与全员超大范围玩家锁敌**：
  - **取消原生结构，统一球形碗状竞技场**：`DomainCatalogSeeder`、`DomainConfig` 与 `DomainArenaBuilder` 将全部 10 座原使用 `NATIVE_STRUCTURE` 的首领征讨本统一转为 `VOID_CIRCLE` 球形碗状竞技场（星陨穹庭），视野开阔零卡怪（水生首领保留球形深海碗，通臂大师保留碗内登阶云台）。
  - **双层禁用「不死（`l2hostility:undying`）」恶意词条**：在 `config/l2configs/l2hostility-server.toml` 原生关闭 `allow_undying = false`，并在 `DomainHostilityBridge.stripBannedDomainTraits` 增加代码级剥离兜底，确保副本怪物绝不刷出不死复活词条。
  - **全员超大范围玩家专属仇恨**：在 `DomainWaveEngine`、`DomainEventHandler` 与 `DomainInstance` 中，为秘境敌怪（含原本中立生物与首领召唤物，排除玩家自有召唤/驯服仆从）统一将 `FOLLOW_RANGE` 提升至 `128` 格覆盖全场，并在生成、目标切换（`LivingChangeTargetEvent`）、被其他生物误伤（`LivingDamageEvent.Post`）及战斗周期巡检时强制锁定存活玩家（同步覆盖 `Mob.setTarget`、`NeutralMob` 持续激怒与 `Brain` 攻击/受击记忆），彻底杜绝中立发呆与怪物内讧。

## 0.11.18 变更

- **新增中后期「自动化秘境之门」与「秘境自动机器人」容器协作刷本体系**：
  - **自动化秘境之门（`simcreative:auto_domain_gate`）**：右键打开 2 页签选本界面（覆盖全部 11 座古遗物秘境与 18 座 V 阶首领征讨本）；自动扫描周围 3 格内任意容器（支持原版箱子/双箱去重、木桶、精致存储、抽屉与 ME 接口等），读取其中的「秘境自动机器人」与对应阶位秘钥，周期自动通关并将完整古遗物套装、大量古遗物经验、词条材料与首领保底掉落/灾变唱片直接存入附近容器，满箱时安全暂停不耗秘钥。
  - **秘境自动机器人（`simcreative:domain_bot`）**：放入自动化秘境之门周围 3 格内任意容器即生效且永不消耗；单台每 20 秒 2★ 通关，放入 2 台起升级为 3★ 满额整套掉落，最多支持 8 台并联提速至 4.4 秒/轮；门体亦支持可选接入 FE 电网（2,000 FE/t）获得额外 2× 超频加速。
  - **3D 视觉与原生 Jade 联动**：新增 `AutoDomainGateRenderer`（青金奥术纹理大理石拱门、环绕门幕飞行的 3D 迷你机器人、首领 3D 虚影/遗物徽记与门顶进度浮字）及 `DomainJadePlugin` 原生进度条联动；方块与物品贴图严格采用 5 面区分的原版柔和像素风。
  - **五阶秘境秘钥造价调优**：`astral_domain_recipes.js` 中 I–V 阶秘钥全面收束至前中期材料（最高 V 阶终焉秘钥仅需不锈钢板、电子电路、工程处理器与下界合金锭），中后期开放自动化秘境之门与秘境自动机器人合成。

## 0.11.17 变更

- **星穹秘境通关直接发放完整古遗物套装与大量古遗物经验**：
  - **通关即领，直入背包**：在 `DomainInstance.beginLooting` 与 `DomainManager.grantDirectClearRewards` 中，清场瞬间自动消耗 1 枚对应阶位秘钥（创造模式免耗）并将全部战利品直接发放入背包（背包满时无延迟掉落在脚下）；全员直领完成后 8 秒平滑退回据点，仅当多人队中存在未携带秘钥的成员时才生成中央补领 Lootr 箱（且禁止已直领队员重复开箱）。
  - **整套古遗物 + 大量古遗物经验**：重构 `DomainLootGenerator`，古遗物秘境 1★/2★ 必出 1 套完整古遗物套装、3★ 必出 2 套完整古遗物套装（附带对应品阶古遗物经验 `24 / 36 / 48`、主/副词条充能水晶各 `1–3` 枚与词条容器 `1–2` 枚）；V 阶首领征讨本必出 1 套完整 V 阶神化级 5 件套 + `32 / 48 / 64` 份 V 阶古遗物经验 + 全部首领保底掉落与灾变唱片；星渊无尽按层数发放 `1–4` 套完整 5 件套与 `16 + 12×层数`（上限 `128`）份古遗物经验。
  - **星穹演武机 9 槽安全兼容**：`rollSimulationRewards` 采用紧凑模式（严格不超过 8 组不同物品），古遗物演武直出整套完整套装 + 大量古遗物经验，永不卡死 9 格输出槽。

## 0.11.16 变更

- **新增「秘境记忆芯片」与「星穹演武机」后期刷本自动化系统**：
  - **秘境记忆芯片**（`simcreative:domain_memory_chip`）：随身携带空白芯片通关任意古遗物秘境或 V 阶首领征讨本后自动刻录副本 ID、阶位与星级（星渊无尽不可刻录）；每次通关优先刻录背包第一枚空白芯片，若无空白芯片则自动升级同副本低阶位/低星级芯片。
  - **星穹演武机**（`simcreative:domain_simulator`）：独立 FE 自动化机器（容量 `8,000,000 FE`，最大输入 `512,000 FE/t`，每轮 `400 tick` / 20 秒），含 1 格不消耗芯片槽、1 格对应阶位秘钥输入槽与 9 格产物输出槽；完整注册 NeoForge `IItemHandler` 与 `IEnergyStorage` Capability，支持管道/漏斗/AE2 自动送入秘钥与抽取产物，输出槽满时自动暂停且不浪费秘钥与电力；I–V 阶古遗物本分别消耗 `1k / 4k / 12k / 24k / 32k FE/t`，V 阶首领本消耗 `128k FE/t`。
  - **防撑爆 AE2 的无随机 NBT 产物策略**：复用 `DomainLootGenerator.rollSimulationRewards` 产出定向套装未鉴定古遗物、遗物经验、主/副词条充能水晶、词条容器与首领保底掉落/灾变唱片，全部为无随机鉴定组件的可堆叠物品。
  - **原生 Jade 联动与原版 1.21 柔和风贴图**：新增 `DomainJadePlugin`（原生文本 + 原生纯色进度条）；演武机严格区分 5 面朝向与 `front_active` 工作态，与记忆芯片均采用原版凝灰岩/磨制深板岩/哑光铜金/柔和紫水晶微光质感绘制。

## 0.11.15 变更

- **首领征讨严格限定 V 阶 + 灾变 8 首领保底唱片 + 星渊无尽科技线加速里程碑**：
  - **18 个首领征讨本仅开放 V 阶**：`DomainCatalogSeeder` 与 `DomainConfig` 仅保留 V 阶配置（`simcreative:domain_key_5` 终焉秘钥、恶意 Lv.285、神化级古遗物）；`DomainLobbyScreen` 选中首领本时自动锁定 V 阶并置灰 I–IV 阶按钮；`DomainGateBlockEntity`、`DomainPartyHelper`、`DomainManager` 与 `/cmnhdomain enter` 全面执行服务端校验并拒绝非 V 阶请求（古遗物秘境与星渊无尽保留 I–V 阶）。
  - **灾变 8 首领本保底音乐唱片**：在 `DomainCatalogSeeder` 中为末影守卫、下界合金巨兽、焰魔、先驱者、远古遗魂、咒翼灵骸、斯库拉、利维坦 8 本分别追加对应 `cataclysm:music_disc_*` 1 张保底掉落。
  - **星渊无尽首次突破科技线里程碑奖励**：`EndlessRecordData` 在首次突破第 5 / 10 / 15 / 20 层时安全查找并额外发放 MI / Oritech / Avaritia 高阶金属与量子电路、高阶秘钥与神化词条容器。

## 0.11.14 变更

- **出怪倍率收束至 1.0–1.5 倍 & 古遗物秘境波次上限 2 波**：
  - 将 `DomainConfig.Settings.tier_spawn_count_scaling` 调整为 `[1.0, 1.12, 1.25, 1.38, 1.5]`，并取消种子模板内的叠加额外怪数，确保 I–V 阶实际出怪数量严格控制在 `1.0×` 至 `1.5×`；
  - `DomainCatalogSeeder` 与 `DomainWaveEngine` 将所有古遗物秘境（I–V 阶）统一限制为最多 2 波，避免刷本节奏冗长。

## 0.11.13 变更

- **秘境之门比例与拱顶精细修复**：
  - 将门扇贴图改为严格 `1:3` 比例的 `24×72`（与单扇门 `0.96×2.88` 几何比例完全一致），彻底解决中央圆形星纹印记被竖向拉成椭圆的问题，同时使左右门扇在门缝处严丝合缝闭合（无中缝透光）。
  - 将顶部圆弧门拱升级为 16 段真梯形斜接曲面（彻底消除多段方块重叠穿模），内部补齐内凹雕纹白石拱额壁与中心鎏金星徽，消除原先横梁上方中空如提手的违和感，并平滑收拢立柱两侧阶梯扶壁。

## 0.11.12 变更

- **自动清除秘境内的灾变 Boss 重生笼与原生刷怪/召唤方块**：
  - `DomainArenaBuilder` 在加载原生首领结构时自动扫描并清除结构自带的 `cataclysm:boss_respawner`（Boss 重生笼）、`cataclysm:altar_of_*`、`cataclysm:cursed_tombstone` 以及原版刷怪笼/试炼刷怪笼；
  - `DomainEventHandler`、`DomainWaveEngine` 与 `DomainInstance` 在秘境 Boss 生成、阵亡、离场及结算期间自动清理其脚底/出生点动态生成的 `cataclysm:boss_respawner`，防止秘境场地残留多余重生笼。

## 0.11.11 变更

- **秘境之门 3D 建模全面重做 + 全套原版 Jappa 柔和像素风贴图重绘**：
  - **优雅神殿拱门建模**（`DomainGateRenderer`）：移除外侧悬浮木板与僵硬阶梯屋顶，重做为协调修长的 `~3.4×4.6` 白色石英神殿拱门——双层切角石阶、带 3D 竖向槽肋的双立柱、紧贴柱身收拢的阶梯扶壁、9 段平滑圆弧石拱与内侧香槟金拱肋、以及拱顶纤细金色光环与四芒星晶冠。
  - **真实世界比例 UV 与无缝原版柔和材质**：全部石材与金饰采用 `16px/格` 世界比例无缝平铺 UV（彻底消除拉伸变形与高对比噪点网格）；门扇改用 `32×64` 精雕白石英左右镜像拼合，闭合时在门缝中央自然拼成完整的圆形星纹浮雕封印。
  - **同步柔和重绘秘境方块与奶龙/奶豆核心贴图**：`domain_gate`、`domain_pylon`（休眠/激活）、五阶秘钥以及 `kubejs/assets/cmnh/textures/block/` 下全部 9 张奶龙/奶豆核心贴图（`chubby_nailong_*`、`muscular_nailong_*`、`naidou_*`、`nailong_arcane_*`）全部改为低对比柔光倒角、柔和暖石与香槟金原版 Jappa 风格，彻底去除生硬纯黑描边与刺眼亮黄框。

## 0.11.10 变更

- **莱特兰恶意（L2Hostility）仅限星穹秘境生效 + 高阶恶意等级与出怪递增**：
  - **常规游戏完全隔离**：更新 `config/l2configs/l2hostility-server.toml`（同步至仓库与实例）关闭主世界/下界/末地自动恶意应用、实体/结构/装备预设与区域难度累积；`DomainHostilityBridge` + `DomainEventHandler` 在非秘境维度内对实体生成及次 tick 补查自动清理意外附着的恶意等级、词条与属性修饰符，确保日常探索与原版/模组野外 Boss 零受影响。
  - **副本怪物数值完全由莱特兰恶意驱动**：新增 `DomainHostilityBridge` 软桥接 L2Hostility 原生 `MobTraitCap`，波次生成时不再额外叠加手动血量/攻击倍率，直接按 I–V 阶难度赋予定阶恶意等级（默认 `20 / 55 / 105 / 175 / 260`，首领额外 `+25` 级，每多 1 名队友额外 `+15` 级，星渊无尽每深 1 层 `+18` 级）并由 L2Hostility 原生公式计算血量、攻击与词条（大厅 UI 同步显示各阶目标恶意等级）。
  - **高阶难度与深层无尽出怪密度大幅提升**：`DomainConfig.Settings` 新增 `tier_spawn_count_scaling`（`1.0 / 1.3 / 1.65 / 2.1 / 2.6`），同时升级 `DomainCatalogSeeder`（古遗物本 III–IV 阶升至 3 波、V 阶升至 4 波；首领本 III 阶起增设先锋波、IV–V 阶首领携带护卫齐出）与星渊无尽深层波次怪物种类和数量。

## 0.11.9 变更

- **类原神白色大理石鎏金 3D 秘境之门、钥匙坍缩动画与全队入幕传送**：
  - **紧凑高细节 3D 白色大门**（`DomainGateBlockEntity`、`DomainGateRenderer`）：单格锚点渲染宽 `3.7` 格 × 高 `4.7` 格的纯白大理石鎏金秘境大门（双层白石台阶、双雕纹立柱、外侧悬浮星翼耳饰、五层阶梯三角门楣、顶部旋转八芒星冠冕与双开浮雕白石门扇），非巨构占地极小但层次细节完整。
  - **钥匙共鸣向心坍缩动画 + 等级色光幕 + Boss 3D 虚影**：在大厅选定副本并携带对应阶位秘境秘钥（或手持对应秘钥直接右键大门）激活后，播放 `1.8` 秒双门向门心奇点急速坍缩并向内拉扯星光粒子与收缩能量环的动画，爆发后展开为对应 `I–V` 阶等级色的流光能量光幕；首领征讨本的光幕中央实时渲染对应 Boss 的半透明发光 3D 虚影投影，古遗物本渲染悬浮旋转代表遗物徽记。
  - **全队步入光幕后同步传送**：光幕开启后底座转为可步行门槛，单人走入光幕立即传送；多人组队时实时显示门顶 `已入幕 X / Y` 进度，必须全部小队成员步入光幕后才同步激活跃迁传送并合拢大门（潜行右键可随时取消关闭）。

## 0.11.8 变更

- **星穹秘境系统 · 阶段 3 完整内容、原生多片殿堂与星渊无尽冲层落地**：
  - **完整 30 本主题秘境自动释放**（`DomainCatalogSeeder`）：
    - **11 个古遗物秘境**（100% 覆盖 `L2Artifacts` 全部 29 套古遗物，I–V 阶严格对应 1–5 级品阶，怪物阵容按套装名定制）；
    - **18 个纯模组首领征讨本**（灾变 8 + Mowzie 4 + Alex's Caves 4 + 新生魔艺荒野奇美拉 + 神秘学未受缚魔王；剔除盖亚守护者与原版 Boss；利维坦与碎船兽采用球形深海碗、通臂大师采用登阶云台跑酷场）；
    - **1 个星渊无尽冲层本**（每层递增波次、每 5 层降临陆战模组首领）。
  - **双模原生结构加载器**（`DomainArenaBuilder`）：优先调用 MC 1.21.1 原生世界生成 `Structure.generate` + `StructureStart.placeInChunk` 完整还原灾变七大殿堂与 Mowzie 原生多片结构并清除结构预刷怪，兼容单片 `.nbt` 回退与严密空气墙封框。
  - **星渊无尽三选一赐福与全服排行榜**（`EndlessRecordData`、`DomainBlessing`、`DomainBlessingPayload`、`DomainBlessingScreen`）：每清一层弹出 8 选 3 星渊赐福界面，支持随时「立即结算并生成战利品箱」（Lootr 箱掉落按通关层数递增），持久化记录个人最高层、首通 5/10/15/20/30/50 层里程碑大礼与全服冲层榜（接入秘境之门第三页签）。
  - **KubeJS 配套配方**：新增 `kubejs/server_scripts/astral_domain_recipes.js` 提供秘境之门与五阶独立秘境秘钥的阶梯合成配方。

## 0.11.7 变更

- **星穹秘境大厅 UI 排版修复与四类场地雅称优化**：
  - 扩宽大厅面板至 `420×236` 并重调三栏宽度（左 `140` / 中 `148` / 右 `104`），为详情栏启用 `Scissor` 裁剪与自动截断，彻底消除元信息越界叠字、地脉异常英文空格断行与列表名称裁切问题；首领本详情页同步预览首领核心掉落图标，去掉按钮与凭证中的冗余括号。
  - 四类场地正式更名为 **星陨穹庭**、**古域殿堂**、**登阶云台**、**沧溟深海**；**沧溟深海**同步重构为半径 `44` 格的**球形深海碗地形**（中心深 `34` 格满水体、平滑弧形海床、海面浮台与蓝色玻璃天窗封顶），大幅提速生成并更贴合利维坦与碎船兽作战尺度。

## 0.11.6 变更

- **星穹秘境系统 · 阶段 2 核心战斗、大厅 UI、组队与动态古遗物掉落落地**：
  - **秘境之门 3 页签暗色星穹大厅 UI**（`DomainLobbyScreen`、`DomainLobbyPayload`、`DomainClientBridge`）：右键据点「秘境之门」直接打开大厅，支持 `古遗物秘境 / 首领征讨 / 星渊无尽` 三页签切换、滚动列表、I–V 难度与五档古遗物品阶预览、L2Artifacts 对应套装实时图标预览、地脉异常说明、开箱门票库存核验。
  - **多人组队邀请系统**（`DomainPartyHelper`）：软反射联动包内 **FTB Teams** 在线队友 + 自动扫描秘境之门 8 格半径内邻近玩家，支持勾选后发送 20 秒可点击 `[接受]` / `[拒绝]` 邀请（`/cmnhdomain accept` / `decline`），全员确认或倒计时结束自动传送入独立临时维度。
  - **波次刷怪引擎与地脉异常**（`DomainWaveEngine`）：启动柱触发多波次刷怪、按难度 I–V × 队伍人数 × 地脉异常倍率动态缩放血量与攻击、3 秒波次间隔、禁止临时维度自然刷怪、越界怪物自动拉回防卡波次、清完全部波次自动按剩余时间评定 1–3 星并触发中央 Lootr 战利品箱与 15 秒倒计时清退。
  - **动态 Lootr 古遗物战利品池**（`DomainRewardLootEntry`、`DomainLootGenerator`）：注册原生 `simcreative:domain_reward_pool` 战利品池条目，开箱时由 Lootr 按玩家独立调用并实时读取 `config/` JSON 生成对应 1–5 级莱特兰古遗物套装、遗物经验、主/副词条充能水晶、词条容器与 Boss 核心掉落，彻底零外部数据包。

## 0.11.5 变更

- **星穹秘境竞技场与规则调优**：
  - **类冒险模式规则**：进入秘境保持生存交互状态，通过 `PlayerEvent.BreakSpeed` 与 `BlockEvent.BreakEvent` 彻底禁止破坏方块，同时允许存活玩家在竞技场有效区域内自由放置方块（受保护的中央启动柱/战利品箱与界外区域除外；观战态仍完全禁用）。
  - **球形大碗竞技场与可见天顶**：常规圆形竞技场升级为半径 `42` 格、碗深 `25` 格的**球形大碗结构**（中央平坦作战区 + 球面弧形台阶碗壁 + 顶部带镀金肋梁与染色玻璃天窗的实体天顶 + 无缝 `BARRIER` 封顶气密盖），汪洋大海顶部同步加装海晶玻璃天窗与封顶空气墙。
  - **战斗倒计时与超时清退**：启动挑战后顶部 BossBar 实时显示 `MM:SS` 剩余时间、进度条与当前星级（`★★★` / `★★☆` / `★☆☆`），最后 10 秒倒计时提示音；超时自动判定失败、全员退回据点并彻底清零卸载临时维度；新增 `/cmnhdomain time <seconds>` 便于快速测试超时逻辑。

## 0.11.4 变更

- **星穹秘境系统 · 阶段 1 基础设施落地**：
  - 新增据点入口方块 **秘境之门**（`simcreative:domain_gate`）、中央不可破坏 **星穹启动柱**（`simcreative:domain_pylon`，含休眠/激活态，严格六面区分深紫奥术+镀金朝向贴图）及 **五阶独立秘境秘钥**（`simcreative:domain_key_1..5`：碎星/秘银/量子/星穹/终焉秘钥，对应 I–V 阶难度与五档古遗物品阶）。
  - 新增动态临时维度引擎 `DomainDimensionManager`（基于模组内置 `simcreative:domain_arena` 维度类型）：按队伍动态创建独占临时 `ServerLevel`，全员撤离或失败后自动清怪、卸载 `ServerLevel` 并删除磁盘临时目录，服务器启动时自动清理异常残留目录。
  - 新增四类场地生成器 `DomainArenaBuilder`：超大虚空圆形竞技场（半径 36 格 + 外围与顶面空气墙）、辽阔汪洋大海立体水战区（`144×56×144` 全封闭空气墙海域）、通臂大师大平台多层跑酷试炼场、运行时加载包内模组原生 `.nbt` 结构界定场。
  - 新增规则护盾与无原版 TP 的类旁观者观战系统（`DomainEventHandler`、`DomainInstance`、`DomainManager`）：副本内禁拆禁放、禁地形爆炸与生物破坏；单人阵亡直接失败退本并卸载维度，多人阵亡保持 `ADVENTURE` 模式进入禁攻击/禁交互/禁拾取/禁原版 TP 的场内飞行观战态，全员阵亡则团灭卸载；通关后中央生成原生 Lootr 接管的战利品箱（首次开箱扣对应阶位门票）并启动 15 秒强制倒计时清退重置。
  - 新增纯 `config/simulated_creative/domains/` JSON 配置引擎与 `/cmnhdomain reload | list | enter | finish | leave` 命令；同步更新 GuideME 指南与 `tools/validate_jar.py` 校验断言。

## 0.11.3 变更

- **调整奶豆核心槽位布局为左 3×3 投料 + 右 1 格创造单元槽**：`AuthorityPortEngine` 将左侧样本与权能卡输入槽扩为 `9` 格（`3×3`），右侧创造单元槽精简为 `1` 格专属槽位，同步更新 GuideME 四页指南、`GUIDE.md` 与静态校验。

## 0.11.2 变更

- **退役单方块权能端口，升级为「奶豆」多方块写入架构（用户特例）**：
  - 按用户要求退役并移除原 `1×1` 单方块 `simcreative:authority_port` 及其方块实体、菜单与方块资源（本模组现保留 19 个纯净注册物品）；新增可复用的服务端写入与激活引擎 `AuthorityPortEngine`，由外部 MBD2 多方块 **`cmnh:naidou_controller`（奶豆核心，29×28×24）** 在结构成型状态下直接调用驱动。
  - 完整保留左 6 格投料、右 6 格单元、有数据元件自动归入右槽或退回、32 样本快速学习、0.5 秒停顿、每秒 20 个双层 `PityData` 激活判定、终层 30% 成功 / 70% 重置与 5 秒冷却、50% 权能卡写入、左键空左槽查看进度、32 格动作栏与音效反馈、自定义统计及隐藏任务见证进度。
  - 同步更新 `root`、`master_creator`、`quest/activation_reset` 进度、GuideME 四页指南、中英文语言文件、`GUIDE.md` 及 `tools/validate_jar.py` 静态校验断言。

## 0.11.1 变更

- **九权归一进度、GuideME 指南与文档同步修正**：
  - 修复 `seven_authorities` 进度漏检测 `module_insight`（洞悉）与 `module_voidstep`（踏虚）以及多条件 `requirements` 单列表误做“或”判定的问题，中英文标题与描述更新为**九权归一**（`Nine Authorities United`），并同步将 `resource_tier_v` 与 `master_creator` 修正为全条件“与”判定。
  - 更新 GuideME `cards.md` 第 4 页文案（`在线权能驱动器` → `已激活的肌肉奶龙核心`）与 `full_creative` 进度描述。
  - 同步更新 `GUIDE.md`、`README.md` 现行玩法章节及 `tools/validate_jar.py` 静态校验断言。

## 0.11.0 变更

- **彻底脱离 AE2，升级为独立权能核心体系**：
  - 源码移除全部 `appeng.*` 引用，`neoforge.mods.toml` 移除 `ae2` 强依赖，退役并移除原 `simcreative:authority_drive`（现共 20 个注册物品）。
  - **`simcreative:authority_port`（权能端口）完全独立化**：改为原生 `Block + EntityBlock + BlockEntity`，无需任何 AE2 频道或电力，通过 `RegisterCapabilitiesEvent` 暴露标准 `IItemHandler` 兼容漏斗/管道自动化；界面改为 `176×168` 独立 GTL 金属框 + 深色 CRT 暗屏 UI，保留全部 32 样本学习、0.5 秒停顿、两层 `PityData` 概率、5 秒冷却、左键空槽查看进度、统计与隐藏进度见证。
  - **`simcreative:authority_terminal`（权能终端）改为便携无线终端**：使用独立 `16×16` 灰壳翠绿掌机像素贴图与 `item/generated` 模型，手持右键直连已激活且绑定该玩家的**圆墩墩奶龙核心**打开创造目录。
  - **独立单元图标预览 Tooltip**：新增 `DiskTooltipComponent` + `ClientDiskTooltipComponent` 替代原 AE2 元件预览组件。
  - **`AuthorityService` 外部奶龙节点注册桥**：公开 `ExternalNodeSnapshot`、`ExternalAuthoritySource`、`registerExternalSource`、`openCreativeTerminal`，严格区分圆墩墩（仅读资源/通用创造单元）与肌肉（仅读权能单元）；`GameplayConfig` 默认取物代价改为 `none`（兼容旧存档残留 `ae` 配置自动免费放行）。
  - 同步更新 `/simcreative stats`、GuideME 四页指南、`master_creator` 进度、语言键与 `tools/validate_jar.py`。

## 0.10.22 变更

- **新增终局纪念物品「博士后证书」（`simcreative:postdoc_certificate`，用户特例）**：
  - 配合整合包终局「博士后」任务（提交一份通用创造单元领取）注册独立纪念物品，上限 1、防火（`fireResistant`），加入「千机星穹」创造物品栏与 GuideME 指南索引（现共 21 个注册物品）。
  - 物品名称与首行悬浮梗句（`「抱歉哈，本人博士后在读」`）直接调用 Re-Avaritia 原生 `TextUtils.makeFabulous` 渲染 100% 同款动态流动彩虹字；图标采用玩家指定原图无损等比居中生成的 `512×512` 透明底正方形 RGBA 贴图。
  - 手持右键在服务端自动切换 **生存模式 (`GameType.SURVIVAL`) ↔ 创造模式 (`GameType.CREATIVE`)**，附带 5 tick 防误触冷却、音效与动作栏提示。
  - 同步更新 `master_creator` 进度、GuideME 指南（横向多图标行）、中英文语言键与 `tools/validate_jar.py` 静态校验断言。

## 0.10.21 变更

- **移除自带多方块祭坛，改由 MMCR 统一实现**：按用户要求删除 `simcreative:grand_infusion_altar` 方块/实体/多方块结构/3D 虚影渲染/JEI 插件及对 Mystical Agriculture、Ars Nouveau、Botania、JEI 的强依赖；星穹注魔祭坛与星穹觉醒祭坛统一迁移至 MMCR 多方块系统（直接使用 MMCR 自带魔源输入接口与模块化输入魔力池）。恢复 20 个纯净核心注册物品。

## 0.10.20 变更

- **模组更名为“千机星穹”并更换通用创造单元图标**：
  - 将模组显示名（`neoforge.mods.toml` 的 `displayName`）、创造物品栏页签标题、权能终端菜单标题、GuideME 指南标题及指令反馈中的旧名“模拟创造 / CMNHcore”统一改为**千机星穹**（`modId="simcreative"` 与数据命名空间不变，兼容旧存档）。
  - 创造模式物品栏页签图标由权能绑定卡改为**通用创造单元**（`simcreative:creative_unit`），`simcreative_logo.png` 模组图标同步改用通用创造单元贴图峰值帧。

## 0.10.19 变更

- **修复启动时 Botania `mana_spark_attachable` 能力上下文类型冲突崩溃**：`ModRegistry` 原先用 `BlockCapability.createVoid(...)`（上下文为基本类型 `void.class`）静态提前注册了 `botania:mana_spark_attachable`，而 Botania 自身使用装箱类型 `Void.class`，导致启动阶段抛出 `void != class java.lang.Void`。现改为在 `registerCapabilities` 内统一按 `BlockCapability.create(..., Void.class)` 匹配 Botania 原版定义。

## 0.10.18 变更

- **新增星穹注魔祭坛 JEI 交互式 3D 多方块结构预览**：新增可选 [JeiCompat.java](src/main/java/dev/simcreative/JeiCompat.java)（`@JeiPlugin`），对 `simcreative:grand_infusion_altar` 按 `R` 或 `U`（以及对 11 种结构方块按 `U`）均可打开「星穹注魔祭坛 · 多方块结构」分页。视口内实时 3D 渲染全部 206 格方块，支持左键拖拽任意角度旋转、滚轮缩放、点击切层（全 / 1 / 2 / 3 / 顶）、暂停/继续旋转与一键重置，下方列出全部 12 项精确数量的可点击 JEI 槽位。
- **接管神秘农业注魔 JEI 催化剂**：将 `simcreative:grand_infusion_altar` 注册为 `mysticalagriculture:infusion` 分类催化剂，在 JEI 对星穹注魔祭坛按 `U` 可直接查看全部神秘农业注魔配方。

## 0.10.17 变更

- **星穹注魔祭坛强绑定新生魔艺与植物魔法**：
  - 3 层 15×15 圆形结构全面改为魔艺×植魔专属建材（205 格）：底层魔源石（32）+ 活石（56）+ 魔源石马赛克（8）；中层活石砖（28）+ 魔源石小砖（20）+ 框边活石砖（8）；顶层活石（24）+ 魔源宝石块十字（8）+ 活化水晶块（1）；8 座原版注魔基座 + 4 根活木原木（8）/ 微光活木原木（4）立柱。
  - **魔源 + 魔力双驱动**：内建 `10,000 Source` 与 `100,000 Mana` 缓存，每次注魔需消耗 **`1,000 Source` + `10,000 Mana`**，能量不足禁止启动并动作栏明确提示；支持新生魔艺魔源中转器/支配之杖、周围 6 格魔源罐自动抽取、植物魔法魔力发射器直射、火花（`ManaSparkAttachable`）无线拉魔以及 `CurvyMagic` 弯曲魔源/魔力管道同时直连。
  - Jade 面板同步显示魔源储量、魔力储量、结构成型度与注魔进度。

## 0.10.16 变更

- **新增星穹注魔祭坛（`simcreative:grand_infusion_altar`，用户特例）**：接管神秘农业全部 `mysticalagriculture:infusion` 配方并替代原版注魔祭坛。核心为 **3 层 15×15（半径 7，贴合单区块 16×16 边界、四向严格对称）圆形阶梯圣坛（共 205 格结构方块）**：底层（`dy=-3`）深板岩砖/磨制深板岩/雕纹深板岩外环、中层（`dy=-2`）深板岩瓦/雕纹石英基座、顶层（`dy=-1`）7×7 核心圆台 + 平滑石英十字 + 中心活化水晶块，配 8 座神秘农业原版注魔基座（`dy=-1` 环绕半径 ~4.1）与 4 根石英柱 + 海晶灯星光立柱。
- **3D 虚影蓝图、自动化与联动**：内置 Cucumber `GHOST` 3D 缺失方块虚影预览，潜行+空手右键祭坛可切换虚影并汇报缺失方块与最近坐标，结构成型且配方匹配时也可直接启动注魔（同时兼容红石信号与神秘农业法杖 `IActivatable`）；暴露 `IItemHandler` 能力支持漏斗/管道自动化，80 tick（4 秒）完成凝炼并附带基座飞粒与星光立柱粒子特效；Jade 联动显示结构成型度与注魔进度。
- **构建与验证**：`build.ps1` 自动引入 `mysticalagriculture-api.jar` 与 `cucumber-api.jar`；GuideME 指南、创造宗师成就、中英文语言键与 `tools/validate_jar.py` 同步更新至 21 个注册物品与 `0.10.16`。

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

- **权能终端**：便携无线手持终端物品。手持右键即可随时无线打开已绑定且激活的**圆墩墩奶龙核心**创造物品目录（195×136、9×5 物品格、上下页签、滚动条、仅底部快捷栏为真实槽位）。贴图为灰壳翠绿屏幕掌机样式。
- **双奶龙多方块核心**（由整合包 `CurvyMagic` + MBD2 驱动并接入 `AuthorityService`）：
  - **圆墩墩奶龙核心**：内置 10 个创造资源单元槽（接受创造资源单元 I–V 与通用创造单元）+ 1 个权能绑定卡槽，主控界面自带“打开创造目录”按钮。
  - **肌肉奶龙核心**：内置 9 个创造权能单元槽（接受已写入权能的创造权能单元，可同时承载全部九大权能）+ 1 个权能绑定卡槽，独立为已绑定玩家授予权能。
- **权能端口**：独立工作台方块，无需接入任何电网或频道，放下即用，兼容漏斗与管道自动化。左侧 6 格投入普通物品、权能卡或空白单元；右侧 6 格接受创造资源单元或创造权能单元。投入后先快速累计学习样本；某物品第 32 个样本完成、刚进入待激活时会立即停止本批并停顿 0.5 秒，随后剩余堆叠按每秒 20 个（每服务器 tick 1 个）继续判定。待激活物品每次先按“触发激活”概率判定（默认首次 0.01%，每次未触发 +0.02 个百分点，最高 5%），触发后才进入最后层 30% 成功 / 70% 重置判定。左键点击空左槽可查看学习/待激活/已激活进度。失败重置后同一物品 ID 5 秒内不能再次尝试。
- **权能绑定卡**：手持右键把自己加入绑定名单。默认消耗 30 级经验；已绑定玩家不重复扣费；不同玩家可依次绑定同一张卡。提示显示绑定人数、玩家名和当前配置的经验代价。
- **创造资源单元 I–V**：记录具体物品 ID，容量 2/4/8/16/32；已激活与待激活条目共同占容量。每个新物品先学习默认 32 个样本，学完后待激活（终端中灰色背景、提示“需要激活”、不可拿取）；激活成功后即可在终端无限取用。
- **通用创造单元**：全物品通用单元。放进已授权且激活的圆墩墩奶龙核心后，终端显示全部创造模式页签与物品。
- **创造权能单元**：保存一张权能卡对应的权能，容量 1。权能卡写入前需要空白的权能单元。
- **九张权能卡**：`module_flight` 御风、`module_invulnerable` 不朽、`module_satiety` 无饥、`module_instant_mine` 瞬掘、`module_armament` 军械、`module_purity` 无垢、`module_revival` 复苏、`module_insight` 洞悉、`module_voidstep` 踏虚。它们只能通过权能端口写入创造权能单元；默认 50% 成功，成功/失败均消耗投入的 1 张卡。
- **博士后证书**：终局纪念物品，手持右键在生存模式与创造模式之间切换。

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
6. 每次找到目标并处理，无论结果都消耗 1 个输入。处理结果向 32 格内玩家发送动作栏提示并播放音效。剩余暂停 tick 写入方块实体 NBT，重新加载区块后会从剩余暂停自动继续。

### 1.2 奶龙核心授权与分工

- 权限按外部注册的**双奶龙多方块核心**节点（`ExternalAuthoritySource`）聚合：某座已激活奶龙核心的绑定卡槽包含你的 UUID 时，该核心内的单元即为你生效。
- **圆墩墩奶龙核心**（`resourceNode = true`）仅提供创造资源单元已激活条目、待激活条目（灰显）与通用创造单元（全部物品）。
- **肌肉奶龙核心**（`resourceNode = false`）仅提供已写入权能的创造权能单元效果。
- 核心失活、缺少四维奥术供能、区块卸载或单元/绑定卡被取走时，对应权限立即刷新失效。

### 1.3 权能终端与取物代价

- 终端直接使用原版与模组创造模式页签的显示名、图标与物品归属；只显示包含已激活或待激活物品的页签（拥有通用创造单元时显示全部页签和全部物品）。
- 左键取一组，右键或 Shift+左键取 1 个；堆叠数量按 `maxStackSize`。
- 默认 `withdraw_costs` 为空数组 `[]`（免费无限取物）；如配置了 `xp_levels` 等代价，`AuthorityService.chargeWithdrawal` 会在发放前校验并扣除。
- 取物后 `ModStats.ITEMS_TAKEN` 按实际数量累计玩家统计。

### 1.4 九种权能

| 权能 | 效果 |
| --- | --- |
| 御风 `flight` | 打开原版 `mayfly`；失去授权恢复此前 `mayfly/flying` 状态 |
| 不朽 `invulnerable` | 取消一般伤害；带 `bypasses_invulnerability` 的伤害仍生效 |
| 无饥 `satiety` | 维持饱食/饱和/消耗度为最佳值，免疫饥饿伤害 |
| 瞬掘 `instant_mine` | 左键瞬间破坏方块并正常掉落，不检查工具和硬度 |
| 军械 `armament` | 修复背包内可损坏装备；弓不耗箭、弩返还弹药、投掷三叉戟返回 |
| 无垢 `purity` | 免疫摔落/火焰/溺水/冰冻/闪电及多种环境伤害，清除有害状态效果 |
| 复苏 `revival` | 致命伤免死回满，5 分钟冷却；持有时每秒恢复 2 点生命 |
| 洞悉 `insight` | 持续夜视，并高亮周围 32 格内除自己外的存活生物 |
| 踏虚 `voidstep` | 可在水面和岩浆表面行走；潜行时正常下沉 |

权能只来自已授权且激活的肌肉奶龙核心内的创造权能单元。

### 1.5 成就与统计

- 8 个进度（`data/simcreative/advancement/`）：获得权能端口、获得绑定卡、获得创造资源单元、同时持有 I–V、集齐九张权能卡（九权归一）、获得创造权能单元、获得通用创造单元、同时持有全部 20 个千机星穹物品（创造宗师）。另有 4 个供整合包任务读取的隐藏行为见证（`quest/*`）。
- 8 个原版自定义统计（`ModStats`，写入 `Stats.CUSTOM`）：完成学习、成功激活、失败重置、激活失败、成功写入权能、写入权能失败、从终端取出的物品、绑定次数。
- 管理员可用 `/simcreative stats` 查看已注册奶龙核心总数、已激活数、绑定玩家数、已激活/待激活条目数、已写入权能数与通用创造单元数。

---

## 2. 命令

```text
/simcreative reload  重新读取 unit_tiers.json 与 gameplay.json，并刷新在线权限（OP 等级 2）
/simcreative stats   显示当前奶龙核心与权能网络概况（OP 等级 2）
```

## 3. 配置文件

均位于实例 `config/simulated_creative/` 下，首次启动生成默认文件；修改后 `/simcreative reload` 或重启。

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
  "withdraw_costs": []
}
```

- `learning_required`：学习样本数，最小 1。
- `activation_trigger_start_percent` / `activation_trigger_step_percent` / `activation_trigger_max_percent`：第一层“触发激活”概率的起始值（默认 0.01%）、每次未触发后的增量（默认 +0.02 个百分点）与上限（默认 5%）。按物品 ID 全服共享累进计数；第一层触发时计数清零。
- `activation_success_percent` / `activation_reset_percent`：0–100；两者之和超过 100 时重置率会被限制为 `100 - 成功率`。
- `ability_card_success_percent`：权能卡写入成功率，0–100。
- `binding_cost_experience_levels`：每名玩家绑定消耗的经验等级，最小 0。
- `withdraw_costs`：每取 1 个物品的代价列表，默认为空数组 `[]`（免费取物）；支持 `xp_levels` 等代价配置。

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

---

## 4. 安装、源码与构建

### 安装

把 [build/libs/CMNHcore-0.11.1.jar](build/libs/CMNHcore-0.11.1.jar) 复制到实例 `mods` 目录（先完全退出游戏并删除旧的 `CMNHcore-*.jar`，只保留新版本）：

```text
D:\MC\串子服务器\Chapter Of Meteor：New Horizon\versions\Chapter Of Meteor：New Horizon\mods
```

依赖：NeoForge ≥ 21.1.169、Re-Avaritia ≥ 1.4.5（必需，基于其 `avaritia:cosmic` 渲染流程）；GuideME 为整合包内的可选集成。

### 构建与校验

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File build.ps1
python tools\validate_jar.py
```

## 5. 当前限制与排错

- **实机验证**：已通过离线 javac 编译与静态校验；安装前确认游戏已退出，避免旧 jar 被占用。
- 终端右键提示未连接：检查你的权能绑定卡是否已绑定自己并放入已成型且激活的**圆墩墩奶龙核心**（满足魔源、魔力、>4.5 bar 气压及至少 2 只书龙/罐装书龙）；待激活物品灰显不可领取，需继续在权能端口投入直到激活成功。
- 端口不处理：右侧没有对应写入目标；新物品学习完还需要成功激活；失败重置后有 5 秒冷却且需重新学习；权能卡必须经权能端口写入创造权能单元后再放入**肌肉奶龙核心**。
- 指南：全部 20 个物品在 GuideME 指南索引里，悬停物品按 G 打开四页精简指南（精简教程/方块与物品/机制/九种权能），图标横向多列陈列。
