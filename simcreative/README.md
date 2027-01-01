# 千机星穹（CMNHcore）

《星之篇章：新视野》的独立权能拆分模组（`0.11.0` 起已彻底脱离 AE2）：把物品样本投入已成型的**奶豆核心**（`cmnh:naidou_controller`）写入**创造资源单元**，把权能卡写入**创造权能单元**，分别装入**圆墩墩奶龙核心**（承载资源与通用创造单元）与**肌肉奶龙核心**（承载创造权能单元）；玩家使用**权能绑定卡**授权，手持便携无线**权能终端**随时打开创造目录取用物品。

- 版本：`0.19.10`
- 环境：Minecraft `1.21.1`、NeoForge `21.1.268`、Re-Avaritia `1.4.5`、Curvy Pipes `1.15+`
- 模组 ID：`simcreative`（统一承载 `simcreative:*` 与 `curvy_magic:*` 命名空间，并通过 NeoForge 官方 Jar-in-Jar 内嵌 `arcanegrid`）
- 已打包文件：[build/libs/CMNHcore-0.19.10.jar](build/libs/CMNHcore-0.19.10.jar)
- 贴图预览：[docs/texture_preview.png](docs/texture_preview.png) · [docs/rift_void_and_planets_preview.png](docs/rift_void_and_planets_preview.png)
- 玩家指南：[GUIDE.md](GUIDE.md)

## 0.19.10 变更

- **W4 多配方共存诊断优先级收口（`SpaceMultiblockEngine` / `M24RegressionTest` Suite 8）**：
  - `SpaceMultiblockEngine.tickEngine` 新增 `sawAuthInputsMatched`：在 W4 未授权状态下，仅当已匹配需授权配方原料或空载无匹配普通配方时才回报 `STATUS_AWAITING_AUTH`；当仓内已备齐普通三能浓缩配方原料但存在输出仓满或供电不足时，优先精确回报 `STATUS_OUTPUT_FULL` / `STATUS_POWER_PAUSED`，避免主控界面与 Jade 误导玩家去授权；
  - `M24RegressionTest.java` 在 Suite 8 补齐普通输入仓放料+0 FE（返回 `STATUS_POWER_PAUSED`）、满输出仓（返回 `STATUS_OUTPUT_FULL`）与星砂放料未授权（返回 `STATUS_AWAITING_AUTH`）三组回归；`validate_jar.py` 同步升版至 `0.19.10`。

## 0.19.9 变更

- **方案 A 多维度星际多方块空载状态修复（`SpaceMultiblockEngine` / `M23` & `M24` 回归）**：
  - `SpaceMultiblockEngine.tickEngine` 修复同一多方块挂载多个不同 `requiredDimension` 配方（如 `L2 月兔捣矿台` 覆盖月球/火星/金星/水星/霜原星五维）时的空载诊断逻辑：改为追踪 `sawMatchingDim`、`sawWrongDim` 与 `sawWrongDimInputMatched`，仅当当前维度无任何可执行配方或仓内投入了其他维度配方原料时才回报 `STATUS_WRONG_DIM`，避免在合法星球上空载误报“维度不符”；
  - `M23RegressionTest.java` 新增多维度 `L2` 诊断与跨星加工回归，`M24RegressionTest.java` 新增 `W4` 授权四相星砂与非授权留样大宗配方共存且不污染 `W4ProductionLedger` / `05.20` 的回归测试；`validate_jar.py` 同步升版至 `0.19.9`。

## 0.19.8 变更

- **0.19.7 唯一 P2 压轴收口（零 discard `RENDERTYPE_BEACON_BEAM_SHADER` + `DefaultVertexFormat.BLOCK`）**：
  - `DimensionalRiftRenderer.RiftRenderTypes.createPlanetTypes()` 将 5 个星球 `RenderType` 切换为原版无 `0.1` discard 阈值的 `RENDERTYPE_BEACON_BEAM_SHADER` 与 `DefaultVertexFormat.BLOCK`，并在 `emitClippedPlanetVertex` 链式补齐 `.setNormal(0.0f, 1.0f, 0.0f)`，彻底消除 `|h| = 0.803 -> 0.802`（`alpha 26 -> 25`）时的片元丢弃断层，实现 `[0.45, 2.25]` 全区间双侧丝滑淡出；
  - `M11RegressionTest.java` 在 Suite 26f 新增全部 5 个星球 `RenderType` 的格式与 `RENDERTYPE_BEACON_BEAM_SHADER` 校验，并覆盖双侧 `±2.5, ±1.80, ±1.35, ±0.90, ±0.803(26), ±0.802(25), ±0.55(2), ±0.451(0), ±0.449(0)` 连续透明度验证；`validate_jar.py` 同步升版至 `0.19.8`。

## 0.19.7 变更

- **0.19.6 独立审计 1×P1 + 1×P2 精准清零（`DimensionalRiftRenderer` / Suite 26e–26f）**：
  - **[P1] 彻底取消星球投影顶点 `±0.018` Y 偏移**：`emitPlanetPassForRift` 与 `emitClippedPlanetVertex` 严格落于 `AscensionGeometry.riftPlaneY(xOut, zOut)`（Pass 1A/1B/1C 均为 `COLOR_WRITE` 不写深度且按序 `endBatch`，零深度冲突），根治斜视角下屏幕射线反投影溢入相邻短列；
  - **[P2] 双侧 `[0.45, 2.25]` 贴面平滑淡出**：`RIFT_PLANET_TYPES` 切换为 `TRANSLUCENT_TRANSPARENCY`，新增公开方法 `computePlanetGrazingAlpha(double hCam)` 以 smoothstep 在 `|hCam| ∈ [0.45, 2.25]` 区间平滑淡出至 0（`< 0.45` 不输出冗余顶点），彻底消除穿面硬切突跳；
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 在 Suite 26e 新增逐三角形屏幕射线反投影同列硬断言、新增 Suite 26f 覆盖双侧 7 档高度平滑单调渐隐，`validate_jar.py` 同步升版至 `0.19.7`。

## 0.19.6 变更

- **真传送门窗口内部 3D 方块星球（深空视差投影 + 72 列 Sutherland-Hodgman 严格裁切 + 移除外盒，`DimensionalRiftRenderer` / Suite 26e）**：
  - `RIFT_PLANET_TYPES` 调整为 `NO_CULL` + `LEQUAL_DEPTH_TEST` + `COLOR_WRITE`、缓冲扩容至 `8192`，确保仰视与俯视双面可见且不干扰裂隙电弧与世界前景遮挡；
  - 彻底移除 `emitCorePassForRift` 中星球半透明玻璃方盒外罩，保持极简原版 MC 方块星球悬浮于无尽末地门星空之中；
  - `emitPlanetPassForRift` 升级为将 5 颗 3D 自转方块星球置于相机对侧深空（`D = 12` 格、半边长 `R = 2.6 * planetScale`），执行凸立方体背面剔除、透视校正射线投影到裂隙平面，并逐列进行 72 列 Sutherland-Hodgman 精确 2D 裁切与扇形三角化提交（严守仅沿 Y 微偏防 Z-fighting、零横向越界、贴面 `|hCam| < 0.45` 安全隐去）；
  - `M11RegressionTest.java` 新增 9 参 `renderSingleRiftForTest` 重载与 Suite 26e，对全部 5 颗星球 × 4 视角验证 72 列零越界、真实背后窗口 3D 视差、双面可见与贴面安全护栏。

## 0.19.5 变更

- **裂隙动画时钟独立化（审计 P2 彻底收口）+ 极简硬边 MC 像素风定版（`DimensionalRiftRenderer` / 12 张贴图 / Suite 26d）**：
  - **[P2] 独立连续动画时钟 `animTimeSec`**：`VisibleRift` 新增与 `serverStartTick` 完全解耦的连续时钟 `animTimeSec = (gameTime + partialTick) / 20.0`，并通过双精度取模纯辅助 `computePlanetSpinRadians`、`computePlanetBobOffsetY`、`wrapUnitDrift` 驱动 Pass 1B 空间视差漂移、Pass 1C 3D 星球升降与自转以及 Pass 1D 星球大气光晕壳，彻底消除 `OPENING→READY`、`READY→IGNITED_LOCKED`、`READY→CLOSING` 阶段切换时的视觉跳变与大 `gameTime` 浮点精度退化；开合几何、缝合与坍缩仍严格沿用阶段计时；
  - **极简原版 MC 硬边像素风定版**：7 张维度空间视差贴图定版为 `16×16` 硬边大像素且 `RIFT_SPACE_OVERLAY_TYPES` 切换为无模糊近邻采样（`blur=false`、`x/12.0`、`z/12.0` 平铺尺度），5 张 `64×48` 粗像素方块星球贴图搭配 1:1:1 等距预览；
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 在 Suite 26 新增 26d 捕获渲染顶点校验三组跨阶段切换连续性与大时钟精度，`validate_jar.py` 同步更新 7 张空间贴图 `16×16` 尺寸校验并升版至 `0.19.5`。

## 0.19.4 变更

- **裂隙末地门无尽虚空 + 7 维度空间视差 + 5 星球 3D 自转方块星球（`DimensionalRiftRenderer` / 12 张效果贴图）**：
  - 彻底移除造成 72 列泥棕竖纹的旧逐列左右渐变 `emitQuad` 渲染路径，新增复用原版 `RENDERTYPE_END_PORTAL_SHADER` + `TheEndPortalRenderer.END_SKY_LOCATION` / `END_PORTAL_LOCATION` 的无深度写入双面专用 `RIFT_VOID_PORTAL_TYPE`（`NO_CULL` + `LEQUAL_DEPTH_TEST` + `COLOR_WRITE`，复用原版 End Portal 着色器与标准多纹理状态（实屏效果待双端客户端实测）），仰视与俯视均呈现无缝无尽末地门深空虚空；
  - 新增 7 张 `64×64` 无缝维度空间视差贴图（`assets/cmnh/textures/effect/rift_void_{nether,end,moon,mars,venus,mercury,glacio}.png`）与 7 个专用 `RIFT_SPACE_OVERLAY_TYPES`，按局部 `(x, z)` 连续 UV 与相机视角视差无缝叠加（下界/末地双层深度视差、五星球轻薄星云视差，彻底零列缝）；
  - 新增 5 张 `64×48`（6 面 `16×16` 展开）原版像素风星球贴图（`rift_planet_{moon,mars,venus,mercury,glacio}.png`）与 5 个不透明真 3D 深度写入 `RIFT_PLANET_TYPES`：月球/火星/金星/水星/霜原星裂隙开启（`openFrac > 0.08`）后于裂口中央悬浮缓慢自转且带轴倾角与柔和大气光晕壳的 3D 方块星球，关闭/缝合归零态不残留，下界/末地保持纯异界空间无星球；
  - 新增 `DimensionalRiftRenderer.dryRunLayerBreakdown` 分层离线检验接口与 `simcreative/docs/rift_void_and_planets_preview.png` 预览拼图。
- **前坛 8 基座无序多重集匹配与 JEI 同料合槽（`AscensionConstants` / `AscensionStationService` / KubeJS）**：
  - `AscensionConstants.matchesUnorderedRing` 统一驱动 `matchAltarRecipe`、`findRecipeByIngredients` 与 `tickAltarCrafting` 完成扣料，9 条前坛配方支持 8 基座任意顺序摆放且原子扣料；
  - `dimensional_ascension_station.js` 的 `emitAltarJeiRecipe` 将相同基座材料合并为堆叠数量槽位（如 `2x 黑曜石`），`mbd2_jei_ui.js` 对 `cmnh:dimensional_ascension_eye` 与 `bm_*` 同步自动隐藏多余空槽与空行，移除全部 JEI 文案中的“顺时针”字样；
  - `M11RegressionTest.java` 与 `validate_jar.py` 同步补强 12 张贴图校验、分层干跑与无序多重集回归。

## 0.19.3 变更

- **0.19.2 终审最后 2 项收口（1×P1 + 1×P2）+ JEI 宽裕精修**：
  - **[P1] 维持缓冲与失稳等级严格读取真实维持余量（`AscensionStationService`）**：`getJadeInfo` 与右键主控状态提示 `formatReadyRiftStatusMessage` 统一改回基于 `computeEquivalentBufferTicks` 展示真实维持缓冲与失稳等级（与每刻实扣与 S2C 裂隙同步 100% 一致），同时保留 `evaluateLaunchEnergyReadiness` 驱动点火资格、状态文案（`补足本班航费中`/`缓冲补能中`/`补足护盾魔源中`）与分母，消除续班补眼后维持缓冲突降 `0.0s`/等级 3 的错报。
  - **[P2] 分离暂缓开裂/重载冷却与接触警示清理（`AscensionStationService`）**：新增独立 `DEFER_WARN_TICKS` 与 `shouldEmitDeferWarning`、`clearStationHazardTracking`、`clearStationDeferWarnings`，非活跃刻（`CHARGING`/`IDLE`/`EYE_LOADED`）仅清接触警示而不清暂缓冷却，65 刻连续暂缓严格仅触发 2 次（60t 节流）。
  - **JEI 宽裕精修（`dimensional_ascension_station.js` / `mbd2_jei_ui.js`）**：`lbl_jei_note_2` 收紧为 `§d护盾魔源 I-IV 100/1.8K/4.8K/16K`（实宽 `158px <= 170px`，留足 `12px` 边距）。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 25 完整覆盖上述 2 项，`validate_jar.py` 同步升版校验至 `0.19.3`。

## 0.19.2 变更

- **0.19.1 复审最后 4 项收口（2×P1 + 2×P2）**：
  - **[P1-1] 蓝图精确推导区块覆盖（`AscensionStationService`）**：移除硬编码 `-15..18` / `-23..24` 范围，新增 `computeRequiredChunkKeys` 严格按 `StageBlueprint` 原点与尺寸并集发射台、净空区、主控与已认领仓口推导覆盖区块，四朝向（含 `NORTH` `lz=25`）全纳入且反侧零多算。
  - **[P1-2] 续班发射就绪度同源统一与 UI/文案对齐（`AscensionStationService` / `AscensionFlightService` / KubeJS）**：新增只读 `LaunchEnergyReadiness` 与 `evaluateLaunchEnergyReadiness` 供点火门控、续班补眼提示与 Jade 共享，消除续班缺航费/缺护盾魔源时的误报；JEI 航线第 2 行与 Jade 明确展示按阶护盾魔源 `I:100 II:1.8K III:4.8K IV:16K`。
  - **[P2-3] 缓冲秒数 0.1s 向下截断与冻结倒计时暂停（`AscensionStationService`）**：新增 `floorBufferSecondsTenth` / `formatBufferSecondsFloor`（`399t -> 19.9s`、`400t -> 20.0s`），冻结或重载暂缓恢复时 Jade 倒计时暂停并明确提示 `等待区块加载` / `等待附近玩家离开`。
  - **[P2-4] 玩家+基站组合键生产限频路径（`AscensionStationService`）**：新增 `evaluateHazardProximityWarning` 按 `playerUuid@ctrlPos` 独立追踪进入/离开与声音重响，消除多玩家遮蔽与跨站串扰。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 对齐 Suite 23b/23d 并新增 Suite 24 完整覆盖上述 4 项，`validate_jar.py` 同步升版校验至 `0.19.2`。

## 0.19.1 变更

- **0.19.0 审计返工全面清零（1×P0 + 3×P1 + 1×P2）**：
  - **[P0] 持续供能满 400t 缓冲 + 无外供 35s 预充 + 续班（`AscensionStationService`）**：抽离 `computePeriodicEnergyTargets`，开裂前预充上限提升至单程航费 + 35s（700t）维持（开裂触发仍为单程 + 400t），活跃维持期目标增加当刻待扣增量 `nextDelta`，同刻扣后净余额精准达 400t（`20.0s`），断供 1 刻立即跌破 400t 拦截点火，首班飞走后自动补齐未预留航费支持无等待续班。
  - **[P1-2] 消除 `Long.MIN_VALUE` 溢出导致首次预警失效（`AscensionStationService`）**：新增无溢出节流 `shouldEmitThrottledWarning`，替换开裂暂缓、6 格动作栏警示、入界警示音与心跳同步的全部 `Long.MIN_VALUE` 哨兵。
  - **[P1-3] 部分区块卸载冻结、绝对时钟补偿与重载 6 格安全复核（`AscensionLedgerData` / `AscensionStationService`）**：持久化 `StationRecord.lastActiveTick`，新增 `areStructureChunksLoaded` 与 `computeUnloadFreezeAdjustedStartTick`，活跃无航次基站遇部分区块未载齐时静默冻结不误判损毁；重全后平滑顺延 `phaseStartTick`，若 6 格内有生存/冒险玩家则暂缓恢复并限频提示离开。
  - **[P1-4] JEI 航线两行防溢出与按箭阶护盾费 + Jade 分母/状态/小数统一（`dimensional_ascension_station.js` / `mbd2_jei_ui.js` / `AscensionStationService`）**：JEI 航线卡拆为 `lbl_jei_note`（单程与每分维持）+ `lbl_jei_note_2`（按实际箭阶 `100/1.8K/4.8K/16K`）；Jade 进度分母严格对齐含 400t 缓冲门槛、`READY` 缓冲不足报 `缓冲补能中`、维持缓冲秒数统一 `toFixed(1) + 's'`。
  - **[P2-5] 护盾同状态心跳不重播闭合动画（`AscensionFlightService` / `AscensionNetwork`）**：服务端 `resolveRocketShieldStartTick` 与客户端 `applyClientRocketShieldSync` 双端保留同状态 `serverStartTick`，仅状态切换时重置。
  - **回归与校验同步**：`M11RegressionTest.java` 新增 Suite 23 完整覆盖上述 5 项修复，`validate_jar.py` 同步升版校验至 `0.19.1`。

## 0.19.0 变更

- **11.3 R7 维度裂隙与火箭护盾大版本（模块 A–E 全面交付）**：
  - **模块 A（4 阶星穹输入总成 + 逐刻补能 + P2 中文提示）**：维度飞升基站 `P` 仓口白名单由 12 项扩容至 16 项，原生接入 4 阶星穹输入总成（单台即同时满足能量/魔力/魔源三仓且单物理坐标独占，三通道独立读取原生 `energy_in`/`mana_in`/`source_in` trait 绝不触碰通用物品/流体槽）；`onServerTickPost` 将补能与 5 刻结构复查解耦为逐刻补能并解除活跃阶段拦截；预检与缺块状态提示全面中文化，零英文内部注册名。
  - **模块 B（11.3 R7 裂隙时序、精确维持、20s 缓冲坍缩、常开多班与 72 列裸触/强闯）**：展开升级为 300 刻、常开稳态无固定关窗上限（`WINDOW_TICKS=0`）、正常缝合 100 刻、断供急坍缩 20 刻（前 16 刻判伤/后 4 刻无伤余辉）；新增按航线模 1200 精确整数维持账本（任意 `k` 刻和严格等于 `ceil(k*perTrip/1200)`、零溢出、与航费/护盾挂账严格隔离）、20 秒（400 刻）满缓冲门槛与 10s/5s 失稳分级；共享 72 列方块断口几何驱动服务端连续扫掠裸触致死（`cmnh:dimensional_rift` 保留图腾/无敌/复苏保命并安全退回）与 6 格限频预警；新增空眼禁飞、满缓冲门槛、4 阶护盾激活魔源幂等扣费（`[100, 1800, 4800, 16000]`）与已确认低阶强闯爆毁结算（`cmnh:dimensional_rift_breach` 独立致死、毁箭失油、十槽货物进出发残骸、持续供能保持常开）。
  - **模块 C（11.3 R7 裂隙仪式与 4 阶火箭魔法力场护盾渲染）**：`DimensionalRiftSpec`/`DimensionalRiftRenderer` 同源接入 72 列直角台阶暗星海黑面、15 秒引弧/生长/蓄力/睁眼仪式、四主束+双翼 3 股绞合光丝与 24 刻方形脉冲块、100 刻起缝/交叉缝针与 20 刻急坍缩、缺眼熄灭与低粒子保留核心结构；新增 `RocketShieldRenderer`（独立固定缓冲）渲染 4 阶对应配色力场方片外壳、底部 1–4 层棱形亮带、近裂面分叉电弧、足阶穿面退隐与强闯过载/12 刻爆裂。
  - **模块 D（4 阶魔法力场护盾物品、Plan C 配方、NASA Mixin 加固与禁学）**：新增 `kubejs:magic_field_shield_1..4` 物品/贴图生成脚本/模型/双语汉化与 Plan C 配方，5 条火箭总装入口全部接入对应护盾（NASA 1–4 阶槽 3 替换），`AdAstraNasaWorkbenchMixin` 加固 14 槽全扣料与护盾校验，`unit_tiers.json` 将 4 阶护盾与 1–4 阶火箭纳入禁学清单，JEI 航线页与 Jade 同步展示维持与护盾激活魔源。
  - **模块 E（星穹温室效率 ×2 与产物 ×2）**：全部星穹温室配方（神秘农业、28 种常规作物、3 种血魔法灵植）基准周期由 `1200t`（60s）减半至 `600t`（30s）且基础产物全部翻倍，`GreenhousePlantingManager` 默认回退工时与 JEI 占位同步至 `600t`/`30.0s`。
  - **回归与校验同步**：`M11RegressionTest.java` 新增 Suite 20–22 全面覆盖模块 A–C 核心不变量，`validate_jar.py` 同步升版校验至 `0.19.0` 并新增 11.3 伤害类型/标签、`RocketShieldRenderer.class`、双语死亡消息与最新蓝图/特效 SHA-256 校验。

## 0.18.13 变更

- **0.18.12 复审最后 4 项（2×P0 + 2×P1）+ Mixin 范围收紧精准清零**：
  - **P0-1 Rhino 重载消歧（`Mbd2ShapeInfoBridge`）**：将变参重载收口为私有 `createDisabledRecipeLogicSettingsMulti`，保留 `createDisabledRecipeLogicSettings(ResourceLocation, ResourceLocation)` 为全类唯一公开同名方法并清理未使用的 `java.util.Collection` 导入，彻底消除 KubeJS/Rhino 重载歧义报错。
  - **P0-2 全计划写入范围跨站防误毁与不兼容保留位预检（`AscensionStationService`）**：`liveProbe.isClaimedByOtherStation` 同步识别其他未毁主控坐标与 `cmnh:dimensional_ascension_station` 方块；`validateCreativeOuterPreflight` 对全部计划体素（含实体块、仓位、净空 `airClear`）与 9 格发射台无条件校验跨站冲突，同时拦截不兼容受保护方块（`PROTECTED_CONFLICT`），0 格写入阻断防半建与跨站误毁。
  - **P1-3 临界高度与 `AscensionGeometry.isValidOriginHeight` 彻底统一（`AscensionStationService`）**：`CreativePreflightProbe` 新增 `minBuildHeight()` / `maxBuildHeight()`，与 `origin.above(SAFETY_MARGIN_Y)` 共同纳入预检，主控 `Y=292`（`O+31=320`）在动工前即被 `OUT_OF_BOUNDS` 拒绝、`Y=291` 正常通过。
  - **P1-4 已有仓口分配顺序修正 + 容量预检 + 失败提示全中文化（`AscensionStationService`）**：新增 `OuterHatchAllocation` 与 `planMissingOuterHatches`，写入循环优先落实缺失仓口分配（不再被既有 `polished_deepslate` 跳过）且在 27 仓口全满无空闲时提前以 `INSUFFICIENT_PORT_CAPACITY` 拒绝；新增 `formatStructureFailureForPlayer` 将全部结构校验失败原因映射为纯中文提示。
  - **P2 Mixin 精准收紧（`Mbd2MachineDefinitionMixin`）**：仅对 `cmnh:dimensional_ascension_station` + `cmnh:dimensional_ascension_eye` 生效，绝不影响其他任何 MBD2 机器定义。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 19 全量覆盖上述 5 项，`validate_jar.py` 同步升版校验至 `0.18.13`。

## 0.18.12 变更

- **0.18.11 复核四项阻断精准清零（2×P0 + 2×P1）**：
  - **P0-1 创造 `MULTIBLOCK_BUILDER` 首击达成 `Stage.INNER` + 二击升级 `Stage.OUTER`（`AscensionStationService`）**：新增 `isInnerShellBuilt` 与 `PENDING_CREATIVE_INNER_HATCH_FILLS` 同刻/次刻后置补仓队列，创造首击放行 MBD2 原生内台建造后自动补齐缺失的能量/魔力/魔源默认三仓（绝不覆盖既有合法仓口），实达 `Stage.INNER`；二击普通/潜行右键直接识别内壳或成型态并升级至 `Stage.OUTER`。
  - **P0-2 创造完整体建造全范围原子预检 + 终态实测核验（`AscensionStationService`）**：新增 `validateCreativeOuterPreflight`，在写入世界任何 1 格前全量核验世界建筑高度、所有计划体素与完整 9 格发射台不可破坏方块/基岩、领地交互权及多基站独占冲突，任一违例即 0 格写入阻断；写入后仅当实测 `Stage.OUTER` 成型且零冲突才提示成功。
  - **P1-1 副手工具流转 + 严格校验 `MBDGadgetsItem.Mode.MULTIBLOCK_BUILDER`（`AscensionStationService`）**：新增 `isMbdGadgetMultiblockBuilderMode`（默认 `RECIPE_DEBUGGER` 模式即使创造+潜行亦严格放行绝不触发建造）与 `shouldYieldMainHandToOffhandGadget`（主手持非维度之眼物品+副手持工具时主手不取消、顺利流转至副手执行）。
  - **P1-2 修复 `cmnh:dimensional_ascension_eye` JEI 图标、主控催化与客户端零脚本报错（`Mbd2ShapeInfoBridge` / `Mbd2MachineDefinitionMixin` / `PortalTransformJeiPlugin` / `dimensional_ascension_station.js` / `mbd2_jei_ui.js`）**：彻底移除 `mbd2_jei_ui.js` 对未知事件 `RecipeViewerEvents.registerCatalysts` / `JEIEvents.addRecipeCatalysts` 的调用；通过 `Mbd2ShapeInfoBridge.createDisabledRecipeLogicSettings` 写入 MBD2 原生 `additionalRecipeLogics`（全程 `enable=false` 不启用 MBD2 运行期配方逻辑）并配合 `Mbd2MachineDefinitionMixin` 使 `MBDMachineDefinition#runsRecipeType(eyeRt)` 返回 `true`，由 MBD2 原生 `MBDRecipeTypeCategory` 自动完成制眼页主控图标（非屏障）与主控催化注册，同时保留 `PortalTransformJeiPlugin` 去重兜底。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 18 全覆盖四项阻断回归，`validate_jar.py` 同步升版校验至 `0.18.12`。

## 0.18.11 变更

- **实机修单：维度飞升基站 `mbd2:mbd_gadgets` 放行与完整体一键补建 + JEI UI 主题防溢出加固**：
  - **P0 `mbd2:mbd_gadgets` 放行与创造模式完整体一键补建（`AscensionStationService`）**：`onRightClickBlock` 识别主/副手 `mbd2:mbd_gadgets`，经 `evaluateMbdGadgetRightClick` 对生存模式及创造模式未潜行且内台未成型情形完全放行 MBD2 原生预览与 17×6×34 内台一键建造，对创造模式潜行或内台已成型情形执行服务端 `planCreativeOuterBuild` / `buildCreativeOuterStation` 按四朝向一键补建 45×18×48 完整体（保留基岩、既有仓口、基座与发射台，并自动触发原生 3×3 发射台展开与复核）。
  - **P1 JEI 主题双保险防撑爆与金色中心框（`CmnhModernUITheme`）**：严格限定 `isRecipeUI` 与 `cmnh:*`，锁定 JEI `FluidSlot` 为 `18×18` 方形槽防 LDLib2 `18×54` 默认液罐撑爆；统一居中防溢出 `lbl_jei_*`/`lbl_altar_*` 与左对齐防越界 `lbl_route_*` 标签；为 `cmnh:dimensional_ascension_eye` 与 `cmnh:dimensional_ascension_station` 的中心槽 `@item_import_0` 套用 `GTL_SLOT_GOLD_RING` 金色内框。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 17 覆盖 `evaluateMbdGadgetRightClick` 全真值表与四朝向 `planCreativeOuterBuild` 完整体成型/基岩保护/既有仓口保留回归，`validate_jar.py` 同步升版校验至 `0.18.11`。

## 0.18.10 变更

- **11.2 维度飞升基站 QA P0 双阶段强类型预览桥接 + 十审 2 项微 P2 收口**：
  - **QA P0 强类型双阶段预览工厂（`Mbd2ShapeInfoBridge` / `dimensional_ascension_station.js`）**：新增 `Mbd2ShapeInfoBridge.dualPreviewFactory(...)`，严格通过 `list.toArray(new MultiblockShapeInfo[0])` 返回强类型 `MultiblockShapeInfo[]`（支持单侧异常优雅回退单元素强类型数组与非空缓存），移除 KubeJS 启动脚本中 Rhino `ArrayList.toArray` 回调，彻底修复 JEI 3D 预览与一键建造 `ClassCastException`。
  - **微 P2-1 未追踪火箭 `tick HEAD` `O(1)` 索引短路（`AscensionLedgerData` / `AscensionFlightService`）**：新增 `unsettledVoyageByRocketUuid` 内存索引并在 `load`/`registerVoyage`/`transitionVoyage`/`markCargoHandedOverOnce`/`recordPostIgnitionFuel` 等状态点同步维护，`findLatestUnsettledVoyageByRocket` 改为 `O(1)` 直查消除对全部历史航次的线性扫描。
  - **微 P2-2 无绑定火箭 `Y >= 500` 空爆清理燃油追踪缓存（`AscensionFlightService`）**：新增 `clearRocketFuelTrackingCaches` 统一清理 `POST_IGNITION_FUEL_BY_ROCKET` 与 `LAST_NATIVE_BURN_TICK_BY_ROCKET`，并接入 `detonateRocketNonDestructive` 与无绑定高空/喉道空爆终止路径，确保零内存残留。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 16 覆盖 `dualPreviewFactory` 强类型与异常回退、1,050 条历史航次下 `O(1)` 未结索引短路及无绑定空爆缓存清理，`validate_jar.py` 同步升版校验至 `0.18.10`。

## 0.18.9 变更

- **11.2 维度飞升基站十轮单点收口（P1 原生倒计时槽位合法补油/取油/换油同步更新可信油量）**：
  - **原生 `Rocket#tick()` 槽位 0↔1 合法转液追踪（`AdAstraRocketMixin` / `AscensionFlightService`）**：在 `Rocket#tick()` 的 `HEAD`/`RETURN` 注入轻量化快照 `captureRocketTickFuelHead` / `onRocketTickFuelReturn`（防御性拷贝槽 0、槽 1，空槽且未追踪时直接零开销跳过），并在同一 tick 内发生 `consumeFuel(false)` 时自动以扣后油量为基线；仅当 `slotsChanged == true`（真实发生原生槽位 0↔1 双向转液）且处于点火后追踪态时，经 `applyNativeSlotFluidTransfer` 更新航次持久化可信油量（完整支持补油 `0→1000` / `2000→3000`、空桶取油 `2000→1000` / `1000→0` 与归零后换油种 `0→1000 cryo_fuel`）并同步 `ad_astra:fluids` 持久化附件；未发生槽位转液的旧存档回弹高值仍由 `reconcilePostBurnFuel` 严格拦截。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 15 全量覆盖满箱预放第 4 桶普通油/高效油合法补油、空桶取油、归零换油种、无转液回弹拦截与单次领取幂等，`validate_jar.py` 同步升版校验至 `0.18.9`。

## 0.18.8 变更

- **11.2 维度飞升基站九轮压轴单点收口（P1 原生扣油同步持久化油箱 + 航次记录扣后实值防冷启回弹）**：
  - **原生扣油后同步持久化油箱（`AdAstraRocketMixin` / `AscensionFlightService`）**：在 `Rocket#consumeFuel(boolean)` 的 `@At("RETURN")` 注入回调 `AscensionFlightService.onRocketNativeFuelConsumed`，实时读取扣后较小非负余油（`0 mB` 作为一等有效值），同步通知原生流体容器、排清能力差值并经 NeoForge 公共 `ATTACHMENT_TYPES` 同步 `ad_astra:fluids` 持久化附件（`0 mB` 清除附件，`> 0 mB` 通过 `patchSerializedFluidAttachmentTag` 递归更新并写回），彻底消除停服 `.mca` 残留旧油量；同时修复 `readRocketFuelInfoReadOnly` 在实时油箱为 `0 mB` 时误回退读旧实体 NBT 的问题。
  - **航次持久化扣后实值与冷启防回弹对账（`AscensionLedgerData` / `AscensionFlightService`）**：`VoyageRecord` 新增持久化 `postIgnitionFuelRecorded`、`postIgnitionFuelFluidId`、`postIgnitionFuelMb` 字段及 `recordPostIgnitionFuel` / `findLatestUnsettledVoyageByRocket`；新增 `reconcilePostBurnFuel` 防回弹对账并接入当场源世界回收、迟到实箭拦截与喉道穿面封存，确保普通油 `3000 → 0 mB` 与高效油 `3000 → 2000 mB` 跨冷重启均严防回弹且不二次扣费。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 14 覆盖普通油/高效油冷启防回弹、合法降油保留、NeoForge/Botarium 序列化油箱补丁与单次领取幂等，`validate_jar.py` 同步升版校验至 `0.18.8`。

## 0.18.7 变更

- **11.2 维度飞升基站八轮唯一单点收口（P0 破站迟到源箭持久化待回收拦截）**：
  - **持久化待回收账本与火箭 UUID 独立索引（`AscensionLedgerData` / `AscensionStationService`）**：`VoyageRecord` 新增并持久化 `pendingSourceRocketRecovery`（`"PendingSourceRocketRecovery"`），`AscensionLedgerData` 维护 `load` 自动重建的 `pendingRecoveryByRocketUuid` 索引并提供 `markPendingSourceRocketRecovery`、`clearPendingSourceRocketRecovery`、`findPendingSourceRecoveryByRocket` 与 `getPendingSourceRecoveryVoyages`，完全独立于已毁基站与原址新建基站；`settleBrokenStationRecord` 对破站时尚未完成实箭回收的 `IGNITED` 航次同步保底挂起待回收。
  - **分离当场实箭回收与延迟待回收 + 三重迟到实箭优先拦截（`AscensionFlightService`）**：`abortAndSafelyRecoverInSourceWorld` 严格区分实体已加载当场回收与实体未加载转入 `pendingSourceRocketRecovery`（未加载时绝不按快照发待领货、绝不误报已安全回收，通过 `formatDeferredSourceRecoveryNotice` 准确告知玩家待区块加载自动安全回收且保持离线 0 票）；新增 `tryInterceptPendingSourceRecovery` 接入 `onEntityJoinLevel` 最前端（早于 `loadedFromDisk()` 过滤并取消加入）、`onRocketFlightTick` 最前端（早于常规飞行与 Y500 无证空爆）及 `onServerTickPost` 轻量兜底巡检 `reconcilePendingSourceRecoveries`（零离线区块票，仅原主在线且源点 3×3 自然实体加载连续 2 刻无箭才安全结案），捕获后唯一交付/待领给 `voyage.riderUuid` 并输出 `formatLateSourceRecoveryCompletedNotice`。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 13 全链路覆盖冷重启破站实体晚到拦截、原址新建主控隔离、二次冷重启幂等与连续 2 刻无箭安全结案，`validate_jar.py` 同步升版校验至 `0.18.7`。

## 0.18.6 变更

- **11.2 维度飞升基站七轮终极收口（最后 1×P0 + 1×P2 + 1 处提示文案清零）**：
  - **P0 `IGNITED` 期间拆主控 / 心跳主控缺失统一源世界安全回收（`AscensionLedgerData` / `AscensionStationService` / `AscensionFlightService`）**：新增 `stationBrokenIgnitedAbortHandler` 回调与统一入口 `settleBrokenControllerRecord`，覆盖 `onBlockBreak` 与心跳检出主控缺失两条路径；存在活跃 `IGNITED` 航次时先标记基站损毁并触发 `abortIgnitedVoyageOnBrokenController` 执行源世界安全回收（清弃存活源箭防 Y500 无证空爆、安全安置乘员、将带原生余油的火箭与十槽货物唯一归属 `voyage.riderUuid`）；`refundEyeOnAbort` 与 `settleBrokenStationRecord` 严格锁定锁眼待领归属为 `voyage.riderUuid`（回退 `station.eyeOwnerUuid`，绝不退给拆除者），同时彻底释放 `station.voyageEnergyHolds` 并杜绝原址重建或重启后能量挂账泄漏；完整保留 `TRANSFERRING` 延迟裁决与未锁眼 `RESERVED` 零退款。
  - **P2 `READY` 自动转 `CLOSING` 同步撤预载（`AscensionStationService`）**：抽出 `tickReadyAutoClosing`，在 `READY` 结构失效与窗口到期自动转 `CLOSING` 两条路径中均即时调用 `notifyCancelPreloads` 中止关联 `RESERVED` 预约并释放预载区块票与映射。
  - **UI 提示文案按眼实际去向精确区分（`AscensionFlightService`）**：新增 `formatAbortedEyeOutcomeNotice`，冷重启破站转场中止时按 `ledger.hasPendingEyeClaimForVoyage` 区分「退回完好基站」与「原基站已损毁，维度之眼已转入待领记录，右键任意维度飞升基站主控即可领取」，全程零说教括号。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 12 全量覆盖七轮收口项，`validate_jar.py` 同步升版校验至 `0.18.6`。

## 0.18.5 变更

- **11.2 维度飞升基站六轮压轴收口（最后 3 处极细边角全清零）**：
  - **P0 `TRANSFERRING` 待对账期间破站持锁眼持久转存归属（`AscensionLedgerData` / `AscensionStationService`）**：`VoyageRecord` 新增持久化 `detachedLockedEyeId` 字段，`AscensionLedgerData` 新增按 `voyageId` 幂等去重的 `hasPendingEyeClaimForVoyage`；基站破损时若被 `TRANSFERRING` 航次实锁，先将锁眼转存至 `voyage.detachedLockedEyeId` 暂不发待领眼；最终裁决若 `eyeConsumed=true`（成功 `LANDED`）直接核销发 0 条待领眼，若 `eyeConsumed=false`（对账中止 `ABORTED`）按 `voyageId` 幂等发放且仅发放 1 条 `PendingEyeClaim`，即使原主控已拆除或原址已重建新主控均零干扰、零刷眼。
  - **P1 首次点火 `rocket` 严格绑定原生 `CENTER` 格与主/副手并移除邻格扫描（`AscensionStationService` / `AscensionFlightService`）**：新增 `isLaunchPadCenterState` 严格校验 `ad_astra:launch_pad` 的原生 `PART == CENTER`（拒绝 `bottom/top/left/right` 等边格）；`RightClickBlock` 改用 `event.getItemStack()` 原生兼容主/副手按精确中心格坐标与期望火箭 ID 登记短时令牌；`EntityJoinLevelEvent` 彻底删除邻格扫描，仅查精确中心发射台坐标并核对 `!loadedFromDisk` 与期望火箭 ID。
  - **P2 取消开缝即时撤预载 + 下界/行星预选补边界与 `mayInteract` 校验（`AscensionStationService` / `AscensionFlightService`）**：新增 `stationCancelPreloadsHandler` 在 `handleCancelOrClose`、破站与结构失效时立即中止该主控全部未点火 `RESERVED` 预载并释放预载区块票与映射（不动眼槽、不退眼）；下界与行星落点预选全面补齐世界边界与 `mayInteract` 保护检查，跳过不合格候选继续搜寻后续安全点。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 11 全量覆盖六轮收口项，`validate_jar.py` 同步升版校验至 `0.18.5`。

## 0.18.4 变更

- **11.2 维度飞升基站五轮最终收口（5 项精准缺口全清零）**：
  - **P0 `RESERVED` 未锁眼预载严禁退眼/动站/误删同箭新航次（`AscensionLedgerData` / `AscensionFlightService`）**：`StationRecord.refundEyeOnAbort` 与 `commitEyeConsumption` 严格校验物理锁持有权（`voyageId.equals(eyeReservedByVoyageId)`），未锁眼的 `RESERVED` 预载绝不在槽空时补回第 2 枚眼或在破站时发待领眼；预载超时/取消/替换改走专用 `abortReservedPreloadOnly`，仅标记 `ABORTED`（`eyeSettled=true, energySettled=true`）并按精确 `(rocketUuid, voyageId)` 条件释放映射。
  - **P1-1 单一受航次约束原子结算入口（`AscensionStationService` / `AscensionFlightService`）**：移除调用 `onVoyageSettledOrAborted` 前提前清眼的重复逻辑，统一收敛至 `settleStationForVoyage(...)`：清 ID 前判定 `matchesCurrent`、清眼前回捕 `closingRouteIndex`、按 `voyageId` 原子结算眼与独立三能预留，仅当匹配当前站时切入 36 刻 `CLOSING` 并立即触发 `RiftSyncPayload`（成功 `hasEye=false` 36 刻后回 `IDLE`，中止保眼保能 36 刻后回 `EYE_LOADED`，杜绝 `IGNITED_LOCKED` 残留与旧航次误清新航次）。
  - **P1-2 首次点火 `rocket` 装配严格绑定真实放置者并排除磁盘重载（`AscensionFlightService`）**：`EntityJoinLevelEvent` 入口立即过滤 `event.loadedFromDisk()` 并移除 6 格最近玩家回退；`RightClickBlock` 手持精确 `tier_1..4_rocket` 点击发射台仅登记短时（`<= 2` 刻）放置令牌，紧随其后的真实火箭生成事件消耗对应令牌仅归真实放置者及其队伍，杜绝旁观者误记与重载重记。
  - **P1-3 `RESERVED` 200 刻全期硬限时 + 非阻塞候选区搜索 + 启动清理无主预约（`AscensionFlightService` / `AscensionLedgerData`）**：移除候选落点搜索中全部同步 `getChunk` 改为非阻塞 `hasChunk` 收集缺块加入预载票；预载清扫提升至每刻执行且每次点火入口先验 200 刻硬限时；`reconcileTransientStatesOnStartup` 自动清理无主 `RESERVED` 预约。
  - **P2 离线 `TRANSFERRING` 仅冻结零常驻票 + 返程保底台全失败安全拒绝（`AscensionFlightService`）**：启动对离线 `TRANSFERRING` 航次仅冻结不挂 9 票，玩家上线时挂票核验、新增 `PlayerLoggedOutEvent` 断线即释 9 票并清零连续就绪计数；`findSafeReturnSpotEnsureSafe` 全候选与临时安全台复核皆失败时返回 `null`，调用方安全中止返程并完整保留 `ReturnRight` 与 `LANDED` 状态。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 10 全量覆盖五轮收口项，`validate_jar.py` 同步升版校验至 `0.18.4`。

## 0.18.3 变更

- **11.2 维度飞升基站四轮终审收口（2×P0 + 5×P1 + `CLOSING` 收束渲染缺口清零）**：
  - **P0-1 乘员变更中止财物唯一归属原预约人（`AscensionFlightService`）**：`abortAndSafelyRecoverInSourceWorld`、喉道乘员不符中止与非破坏解体统一调用 `resolveRecoveryCargoRecipient(voyage.riderUuid, occupantUuid)`；替换乘员仅安全卸下与地面安置、零获利，火箭（含原生余油）与 10 槽货物严格仅交付本人或按 `voyage.riderUuid` + `voyage.voyageId` 记入 `WreckageClaim`。
  - **P0-2 冷重启 `TRANSFERRING` 跨 tick 3×3 实体段就绪对账（`AscensionFlightService`）**：对源点周边 3×3 共 9 个区块挂接 `ASCENSION_CHUNK_TICKET`，跨 `ServerTickEvent.Post` 校验全部 9 区块 `areEntitiesLoaded` 与 `isPositionEntityTicking` 连续 `>= 2` 刻就绪前强制冻结（绝不单次 `getEntity == null` 误发残骸）；就绪后经 3×3 范围 UUID 扫描完成唯一裁决并成对释放 9 块区块票。
  - **P1-1 航次独立三能预留跨 `CLOSING` 持久防白嫖（`AscensionLedgerData` / `AscensionStationService` / `AscensionFlightService`）**：`StationRecord` 新增持久化 `voyageEnergyHolds` 与 `VoyageRecord` 新增 `reservedFe/Mana/Source`、`energySettled`；点火锁站时挂账至 `voyageId`，`CLOSING` 与 `releaseLockedStationUiOnly` 仅清临时未绑定预留绝不清除挂账；全路径改用 5 参 `onVoyageSettledOrAborted(..., voyageId, eyeConsumed, nowTick)` 精准核销或退还。
  - **P1-2~P1-5 全量收口（`AscensionFlightService` / `AscensionStationService` / `AscensionNetwork`）**：移除模糊 `path.contains("rocket")` 物品判定与 `RightClickBlock` 提前记账，新增 `isExactRocketItemId`（仅认 `ad_astra:tier_1..4_rocket`）并改在真实完整火箭 `EntityJoinLevelEvent` 落于发射台后记录 `7F0B` 火箭分项；点火前改为真异步 `RESERVED` 200 刻预载（目标未载时挂票提示稍候再点，超时自动回收），并绑定 `stationIgnitionTimeoutHandler` 统一走源世界安全回收；轨道落点/建站全量补齐 `mayInteract` 保护校验，返程临时安全石台搭设后强制复核立足面与 2 格净空；`UnderTierReleasePayload` 经 `underTierReleaseEntityHandler` 严格核对当前骑乘 `rocketEntityId` 拒绝切载具迟到包。
  - **UI `CLOSING` 收束航线保留与已核销眼座隔离（`AscensionStationService` / `AscensionNetwork` / `DimensionalRiftRenderer`）**：核销眼进入 36 刻 `CLOSING` 时在 `station.closingRouteIndex` 保留原航线索引至收束结束，`RiftSyncPayload` 显式携带 `boolean hasEye`；`DimensionalRiftRenderer` 仅在 `hasEye && routeIndex >= 0` 时绘制悬浮眼、专属 3D 光环与眼座粒子（绝不将 `-1` 回落路线 0 发下界火星），同时以原航线色完整渲染 36 刻裂隙收束。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 9 全量覆盖四轮收口项，`validate_jar.py` 同步升版校验至 `0.18.3`。

## 0.18.2 变更

- **11.2 维度飞升基站三轮终审收口（3×P0 + 4×P1 + 眼座与客户端缓存全清零）**：
  - **P0-1 独立区块票与 200 刻预载/航次期限分离（`AscensionFlightService`）**：移除 `setChunkForced(false)`，改用独立 `TicketType<String> ASCENSION_CHUNK_TICKET` 成对 `addRegionTicket` / `removeRegionTicket` 绝不干扰他人强加载区块；仅 `RESERVED` 等待落区受 200 刻预载超时约束，`IGNITED` 绑定 600 刻航次驻留期限（完整覆盖 200 刻原生倒计时与约 287 刻爬升穿面），绝不在起飞倒计时结束时误中止。
  - **P0-2 返航传送确认抵达主世界后再结清（`AscensionFlightService`）**：正常返航、`/cmnh return` 紧急救援与轨道虚空救援统一先传送并显式核验 `player.level() == overworld`；传送被取消或失败时释放引导锁、恢复 `LANDED`、完整保留 `ReturnRight`/回收舱/货物不扣不停放，确认抵达后再交付或停放并结清 `SETTLED`。
  - **P0-3 `TRANSFERRING` 重启跨世界防复制对账 & `IGNITED_LOCKED` 保护（`AscensionFlightService` / `AscensionStationService`）**：重启/登录对账加载源区块核查源箭存活态，源箭存活且玩家未达目标时严禁凭快照建 `WreckageClaim`，源箭存活且玩家已达目标时先清弃并核验 `!isAlive()` 再经 `hasClaimForVoyage` 去重停放，源区块不可核验则冻结待核；`IGNITED_LOCKED` 超时或受损不再误退 `TRANSFERRING`/`LANDED`/`RECOVERING`/`SETTLED` 航次。
  - **P1-1~P1-4 全量加固（`AscensionLedgerData` / `AscensionStationService` / `AscensionFlightService`）**：NASA 工作台改为 `dim@pos` 维度隔离且仅放置成功时按 `registerNasaWorkbenchOwnerIfAbsent` 登记（杜绝右键覆写）；首飞 `7F0B000000000010` 改为 `rocket`/`fuel`/`eye` 三项独立记录与单子任务补判，移除空手触碰空火箭误判；删除两刻未尝试推定松键并严格核验真实 C2S 松键与当前火箭 UUID；发射台校验 `findStationByLaunchpadCenter` 唯一中心箭，飞行途中失效在源世界安全回收箭货防 Y500 空爆；末地落点严验真实 `3×3` 立足面与净高且绝不盲删方块，返程无立足面时非破坏铺设临时安全石台，建站失败全额退料清块；落地回收舱严验本人+精确航次+12 格距离，分离潜行右键舱旁分批取货、普通右键正常返航与 `/cmnh return` 紧急救援三条路径。
  - **眼座持续显示与客户端跨维缓存卫生（`AscensionStationService` / `AscensionNetwork` / `DimensionalRiftRenderer`）**：`EYE_LOADED` 与 `0% CHARGING` 持续渲染眼座悬浮自转与 7 眼专属 3D 光环，仅 `OPENING`/`READY`/`IGNITED_LOCKED`/`CLOSING` 展开 36×12 空间裂缝；新增 `ClientRiftEntry` 与 `pruneExpiredOrOtherDimRifts` 实现主世界独占渲染、换维即清缓存与 100 刻心跳过期清理。
  - **离线回归与构建校验同步**：`M11RegressionTest.java` 新增 Suite 8 覆盖全部三审收口项（含 200t 倒计时+爬升精确动力学模拟），`validate_jar.py` 同步校验 `0.18.2`。

## 0.18.1 变更

- **11.2 维度飞升基站深度审计收口（P0/P1 全闭环）与 7 枚维度之眼动态特效升级**：
  - **P0 重启对账、死亡留货分批领回与出发原子提交（`AscensionLedgerData` / `AscensionFlightService`）**：重载时强制复位 `ReturnRight` 瞬态返航锁并提供 `reconcileTransientStatesOnStartup()`，启动与登录自动对账 `RECOVERING` / `TRANSFERRING` 航次；死亡先于注销 `ReturnRight` 原子停放未领火箭/原生燃料 ID/舱货至 `StrandedCargoRecord`，异星滞留货与出发残骸支持背包满时原地分批领取；喉道穿面改为先复核目标与完成跨维传送并显式校验抵达后，再清弃源箭、核销眼与三能、写入地表实访与返航权。
  - **P1 基站三能预留、前坛原子回滚、真实祭坛/真满氧/原生余油与 Mixin 加固（`AscensionStationService` / `AscensionNetwork` / `AdAstraRocketMixin` / `AdAstraNasaWorkbenchMixin`）**：开缝改为 `reserveEnergyForOpening` 预留并在取消/超时/中止时完整退还，潜行右键主控可直接取消 `OPENING`/`READY` 开缝，`IGNITED_LOCKED` 实时复核结构完整性；前坛制眼与血魔法保底升级为逐槽验证抽取与失败逆序回滚（零提前扣能）；血魔法祭坛修正为真实方块 ID `neovitae:ara_vitae`；新增 `UnderTierReleasePayload` 与 `RocketLaunchDeniedPayload` 打通低阶 5 秒松键双端同步；宇航服严格校验满量 `ad_astra:oxygen`，火箭余油改用原生 `FluidHandler.ITEM` / `FluidApi.ITEM` 写回；NASA 工作台建立设备归属队伍登记表并精确核验打开菜单的操作者；新增 200 刻 `setChunkForced` 预载票、非破坏轨道/末地落区与 `7F0B000000000010` 已装配补判。
  - **7 枚维度之眼 16 帧动画与专属 3D 光环/粒子（`generate_ascension_textures.py` / `DimensionalRiftRenderer`）**：全部 7 枚眼升级为 `16×256` 16 帧无缝循环动态贴图及 `.png.mcmeta`（`frametime=3, interpolate=true`）；眼座 `(0, 5.2, 18)` 新增阶段加速 3D 自转、7 套航线专属 3D 光环（48/96/160 LOD 递减）、装/取眼共鸣粒子音效，以及眼座环境粒子与手持轻量粒子。
  - **UI / Jade / 任务书与验收回归同步**：优化飞升基站 JEI 页隐藏航线虚拟耗时与零能耗空条并加宽维度之眼列宽；Jade 严格保持 3 条原生能量条并将前坛聚能百分比并入状态行；`01_primary_steel.snbt` 任务 `7F0B000000000010` 移除多余原油桶项；`M11RegressionTest.java` 新增 Suite 7 覆盖全部二轮审计与 7 眼 3D 光环回归，`validate_jar.py` 同步校验 `0.18.1` 与 `16×256` 动画眼资产。

## 0.18.0 变更

- **v0.2.0 11.2 / ABBA「维度飞升基站」全量落地**：
  - **两阶段多方块结构与几何内核（`AscensionConstants` / `AscensionGeometry`）**：内嵌冻结蓝图 `assets/cmnh/dimensional_ascension_blueprint.json`（内阶 `17×6×34` / 879 格、外阶 `45×18×48` / 3,367 格，主控位于局部 `(0,3,18)`），支持四向水平旋转、`OUTER → INNER` 优先判定、8 态切制铜变体、`ad_astra:launch_pad` 九格 `PART` 精确对齐、井道净空 `[-3..3]×[3..30]` 固/液阻挡校验（豁免 `[-1..1]×[3]` 发射台）、`O.y + 31 < 500` 安全顶限、27 处 `P` 仓口三能必检（12 种 FE/Mana/Source 仓口混搭）与双主控独占防共用。
  - **ABBA 持久化账本与航次状态机（`AscensionLedgerData` / `AscensionStationService` / `AscensionFlightService`）**：实现 64 位 `long` 三能分批记账（高价换低价保留差额）、②B 维度之眼预留/幂等核销（仅 `transfer_committed` 与 `confirmed_under_tier_burst`）/中止退还与主控毁坏 `PendingEyeClaim` 托管、十槽原子单次移交与出发点残骸防双领、③B 正常返航与 `/cmnh return` 紧急撤离（火箭/余油/舱货转 `StrandedCargoRecord` 仅限同维物理近距本人领回，死亡仅注销 `ReturnRight`）、地表实访/NASA T1 授证/血魔法四阶祭坛队伍账本、穿面数学（`H = O.y + 23`、喉口半径 `1.5`）、低阶火箭 5 秒松手二次强闯与非站 `Y >= 500` 空爆。
  - **全域跨维拦截与 Mixin 守卫（`DimensionGateGuard` & 6 枚新增 Mixin）**：在 `curvy_magic.mixins.json` 新增 `AdAstraRocketMixin`、`AdAstraModUtilsMixin`、`AdAstraPacketsMixin`、`AdAstraNasaWorkbenchMixin`、`VanillaPortalGuardMixin`、`OrbitBelowWorldMixin`（Ad Astra 相关 Mixin 受 `CurvyMagicMixinPlugin` 模组/类存在守卫）；封堵无票跨维传送与 `ae2:spatial_storage` 活体承载，完整保留同维机制、无人运输与 ④A 已验证星穹秘境往返。
  - **7 枚维度之眼物品、七色 36×12 空间裂隙渲染与主控资产（`AscensionItems` / `DimensionalRiftSpec` / `DimensionalRiftRenderer` / `AdaptiveHatchRenderer`）**：注册 `cmnh:eye_{the_nether,the_end,moon,mars,venus,mercury,glacio}` 及中英文语言键与 16×16 贴图模型；内嵌冻结 `assets/cmnh/dimensional_rift_effects.json`，以独立固定缓冲双趟渲染（`48/96/160` LOD 与视锥体裁剪）呈现七色动态空间裂隙；`AdaptiveHatchRenderer` 新增 `cmnh:dimensional_ascension_station` 伪装映射，配套主控 6 面及 5px `front_emissive` 贴图。
  - **离线 JVM 回归与构建验收**：新增 `simcreative/tools/M11RegressionTest.java` 与 `run_m11_tests.ps1`（覆盖几何/账本/穿面与空爆/跨维门卫/11.2 七项故障注入/裂隙离线顶点与 LOD 回归），并同步更新 `validate_jar.py` 校验 0.18.0 全部资产、SHA-256 与 Mixin 契约。

## 0.17.7 变更

- **终审 `P1-1` + `P2-1 / P2-2 / P2-3` 精准闭环**：
  - **P1-1（`planting_hatch_ui` 侧边 IO 配置抽屉右栏内嵌定位防窄屏越界）**：`Mbd2SideConfigUI` 仅针对 `planting_hatch_ui` 将配置按钮（`[338..360] × [6..28]`）与 `78×106` 配置抽屉（`[233..311] × [36..142]`）定位在 `366×184` 根面板右栏内部（全正坐标，720p GUI 3 与 1080p GUI 4 零出屏），展开抽屉时同步隐藏并禁用被遮挡的 `planting_right_col`（含状态提示卡与玩家背包子树，防穿透误点），收起时完整恢复；其余普通仓口保持原 `left = -80` 与 `tab = -21` 零回退。
  - **P2-1（保留 `planting_hatch_ui_hint` `164×24` 双行尺寸）**：`CmnhModernUITheme.normalizeHatchHintLabels` 仅排除 `planting_hatch_ui_hint`，其余机器与仓口的 `*_hint` 继续保持 `154×11`。
  - **P2-2 / P2-3（两处 KubeJS 提示文案精准对齐）**：更新 `kubejs/client_scripts/early_game_jei.js` 魔导印制件说明（加热搅拌制得，用于量子机壳与工作台扩产高级计算引擎）及 `kubejs/startup_scripts/early_game_expansion.js` 发酵沼气燃料砖说明（星火原始窑批量制成，用作熔炉燃料）。
  - `M10RegressionTest.java` 新增 Suite 7 实类回归：覆盖 `planting_hatch_ui` 抽屉坐标越界检查、右栏显隐与子树激活切换、非种植仓 `left=-80` 零回退以及 `CmnhModernUITheme.normalizeHatchHintLabels` 尺寸保留断言。

## 0.17.6 变更

- **玩家过审 26 项自定义物品外观资产全面落盘（纯美术/模型更新，零 Java 源码改动）**：
  - **6 件星穹秘境物品真 3D 立体 JSON 模型与 16×16 材质贴图**（均含 `"gui_light": "side"`、完整 `"elements"` 与 `"display"`）：`domain_key_1..5`（秘境钥匙 I–V）与 `domain_memory_chip`（秘境记忆芯片）。
  - **3 件核心平面物品新版 16×16 像素贴图**：`simcreative:binding_card`（权能绑定卡）、`curvy_magic:artifact_inlay_smithing_template`（神器镶嵌锻造模板）与 `curvy_magic:backpack_plus_smithing_template`（背包扩容锻造模板）。
  - **配合整包 KubeJS 17 张物品贴图全面换新**（12 张跨模组科技组件 + `astral_igniter`、`fermented_poop_briquette`、`four_phase_stardust`、`naiwa_worker_figurine`、`starlight_altar_core`）；`alien_music_disc`、`domain_bot`、7 件宇宙呼吸灯创造单元、9 张呼吸灯权能卡与 `authority_terminal` / `postdoc_certificate` 均原样保留。
  - `simcreative/tools/generate_textures.py` 保护现有过审 `binding_card.png` 不被重跑覆盖；`simcreative/tools/validate_jar.py` 新增 6 件真 3D 模型结构与 `binding_card.png` 16×16 校验断言。

## 0.17.5 变更

- **v0.2.0 收官精修 + `0.17.4` 最后 2 项非阻断 P2 清零**：
  - **P2-1（同故障期多原因集合去重）**：`GreenhousePlantingManager.LAST_LOGGED_FAILURE_REASON` 由 `Map<GlobalPos, String>` 升级为 `Map<GlobalPos, Set<String>>`，同一故障期内按位置去重所有已记录原因集合（恢复正常、拆机、卸载及停服时清除），杜绝“具体异常 + 回滚提示”两条交替覆盖反复刷屏。
  - **P2-2（移除旧 6 参数 `executePlantingAutoIO` 重载）**：删除传入空原仓与空掉落回调的旧 6 参数重载，全仓统一强制使用完整 8 参数余量守恒接口（`M10RegressionTest` 全部 4 处旧调用已同步迁移）。
  - 配合整包收官：12 张 `kubejs:*` 物品贴图重绘为 16×16 立体像素风；`planting_hatch_ui` 升级为 `366×≤198px` 左右双栏布局适配高缩放；`05_grad_infinity` 章节图标改用 `avaritia:neutron_ingot`；更新 `fermented_poop_briquette` 提示与 `arcane_printed_matrix` JEI 说明；`config/fml.toml` 设为 `maxThreads = 1` 与 `earlyWindowControl = false`。

## 0.17.4 变更

- **v0.2.0 10.4 三轮终审最后 1×P1 + 2×P2 精准闭环（仅 `GreenhousePlantingManager.java`）**：
  - **P1（`executePlantingAutoIO` 弹出与吸入双路余量严格守恒）**：弹出路径遇邻箱模拟收/实际拒收或部分接收时，绝不再插回只出不进的 `guardedSelfOut`，改为仅在未锁且原槽在合法容量内、原槽为空或可无损堆叠时安全恢复原槽（绝不覆盖新物、绝不写隐藏格、绝不绕过锁），仍无法放回则立刻经 `fallbackDropper` 安全掉出世界；吸入路径遇实插余量先尝试回插邻箱原槽/其余可收槽，若邻箱只出不进继续拒收同样立即经 `fallbackDropper` 掉出世界，全程总物品数与组件严格守恒。
  - **P2-1（同窗口锁→恢复实时生效 + 消除重复红字）**：`onMachineUI` 区分服务端与客户端构造槽位守卫（服务端实时读取真实状态绝不被仅客户端刷新的 `stateRef[2]` 短路，客户端读取 `remoteSetter` 同步值），实现同一打开窗口内由锁态恢复正常后立即可操作；底部提示 `formatPlantingHint` 锁态改为简短灰色引导语（`§7修复异常存档数据后将自动恢复操作`），不再与顶部红色主告警重复。
  - **P2-2（持续异常按 `(GlobalPos, reason)` 去重记日志）**：新增 `LAST_LOGGED_FAILURE_REASON` 与 `logMigrationFailureOnce`（于恢复正常、拆机、卸载及停服时清理），同位置同原因仅首次记录 `LOGGER.error`、原因变更或恢复后再失败正常记录，彻底消除每 2 tick 刷屏 ERROR；同步补注 `0.17.2` 历史条目关于 `setAllowSameItems` 语义的更正说明。

## 0.17.3 变更

- **v0.2.0 10.4 二轮终审 4×P1 + 3×P2 精准闭环**：
  - **P1-1（统一种植仓运行态失败锁贯穿显示/槽位/模拟/实写与自动化）**：`GreenhousePlantingManager` 新增按 `GlobalPos` 隔离的运行态失败锁集合（`RUNTIME_HATCH_FAILED_LOCKS`，于 `MachineRemovedEvent` / `LevelEvent.Unload` / `ServerStoppingEvent` 清理，且绝不污染原异常 NBT）；`isHatchMigrationLocked`、`allowedInsertSlotLimit`、`PlantingExternalItemHandler`（`insertItem`/`extractItem`/`getSlotLimit`/`isItemValid` 不分 `simulate`）、`PlantingBoundedModifiableHandler`、`GuardedPlantingSlot`（`mayPlace`/`mayPickup`/`getMaxStackSize`/`set`/`remove`）与 UI 同步全部统一走 `isReadyAndUnlocked()`，杜绝空 `custom` + 槽 61 残留时 `Slot.safeInsert` 吞掉手持物品。
  - **P1-2（WAL 恢复严格校验版本、锁/WAL 配对与盘面合法性）**：进入迁移/恢复前先校验 `layout_ver`（仅 `0`/`1` 允许迁移，`v2` 携带锁/WAL 或 `99` 等非法版本一律 `FAILED_CLOSED`）、强制锁与 WAL 严格成对（`hasWal != lockedFlag` 一律 `FAILED_CLOSED`），并在合法配对 WAL 恢复前逐槽核对当前盘面每格仅允许为 WAL 原快照物、目标预期物或空槽（如槽 80 存在无关新增物品立即 `FAILED_CLOSED` 完整保留库存与 NBT）。
  - **P1-3（封堵 `cmnh:planting_hatch` 空方向与自动 IO 两条自动化绕过路径）**：`SimpleCapabilityTraitTypeMixin` 对 `cmnh:planting_hatch` 的 `side == null` 能力与合并结果同样强制经 `wrapExternalPlantingHandler` 封装（零影响其他仓口）；新增 `ItemSlotCapabilityTraitMixin`（受 `CurvyMagicMixinPlugin` `mbd2` 存在守卫）仅对 `cmnh:planting_hatch` 拦截 `handleAutoIO` 并转交 `GreenhousePlantingManager.handlePlantingHatchAutoIO`，在 H1 满 25 / H2 满 49 时严格停手留源端，未成型拒吸、锁态同时禁吸禁弹。
  - **P1-4（`cmnh_gh_layout_ver: 2` 主控首次读取严格校验 `cmnh_gh_tile_runs`）**：主控即便已标 `v2`，首次读取仍逐条校验 `cmnh_gh_tile_runs` 元素类型、字段类型、`0..80` 槽位范围与槽位唯一性，异常一律置 `RUNTIME_CTRL_FAILED_LOCKS` 停机并禁止 40 刻持久化覆写。
  - **P2-1（按 MBD2 21.1.3 `ItemHandlerWrapper` 反向语义放开多格同种灌料）**：`kubejs/startup_scripts/mbd2_machines.js` 将 `plantingTrait.setAllowSameItems(false)`（MBD2 21.1.3 中 `allowSameItems=false` 才允许不同槽位放入同一种子，保持 `setSlotLimit(1)` 与种子白名单不变），并在 `M10RegressionTest` 使用真实 `LargeItemStackTransfer` + `ItemHandlerWrapper(IO.IN, false)` 实测 `25/25`、`49/49`、`81/81` 同种满填及越界拒收。
  - **P2-2（拆分种植仓「未成型」与「异常只读锁定」UI 文案）**：`mbd2_machines.js` 为提示标签新增 `planting_unformed_lbl` 并将提示栏扩至 `172px`；`GreenhousePlantingManager.formatPlantingBanner` / `formatPlantingHint` 严格区分未成型（“未接入成型的星穹温室”）与异常锁态（“种植仓迁移数据异常，已只读锁定并停止运行”）。
  - **P2-3（验收口径严谨表述）**：同步修正下方 `0.17.1` 中对 `M10RegressionTest` 渲染验证的表述为离线 `HeadlessRealBufferSource` + `RegisterRenderBuffersEvent` 顶点提交回归。

## 0.17.2 变更

- **隔离专服 QA 拦截的温室种植仓 P1 竞态根治 + 多格同种种子放开**：
  - **P1 首次 tick 前迁移竞态根治（`GreenhousePlantingManager.java`）**：
    - 在 `registerEvents()` 新增 `MachineOnLoadEvent` 监听（`onMachineLoad`），服务端加载/放置种植仓与温室主控时第一时间执行 `ensureHatchMigrated` / `ensureControllerMigrated`，全新空仓立即落盘 `layout_ver = 2`、旧档第一时间安全迁移；
    - 在入口层加硬防线：`wrapExternalPlantingHandler` / `PlantingExternalItemHandler`（`insertItem` / `extractItem` 当 `!simulate`）、`PlantingBoundedModifiableHandler.setStackInSlot` 以及 `onMachineUI` / `GuardedPlantingSlot`（`set` / `remove`）在任何实际变更前先同步执行 `ensureHatchReadyForMutation`（内置 `layout_ver == 2` 零拷贝快路径），确保全新 H3 首次 tick 前外插 `slot 80` 正常落盘且降级 `H3 → H1` 100% 退种、旧档未迁移仓先无损迁移再插入、异常 NBT 仓立即 `FAILED_CLOSED` 拒收且不覆写 NBT。
  - **多格同种种子支持（`kubejs/startup_scripts/mbd2_machines.js`）**：当时初版误按常规语义设置 `plantingTrait.setAllowSameItems(true)`（在 MBD2 21.1.3 `ItemHandlerWrapper` 反向语义下实际仍拒收同种），已于 `0.17.3` 更正为 `plantingTrait.setAllowSameItems(false)` 生效（保持 `setSlotLimit(1)` 与种子白名单不变）。
  - `M10RegressionTest.java` 新增 4 组专项回归（全新 H3 首次 tick 前外插 `slot 80` 与 `H3→H1` 退种、旧档未迁移先迁后插及碰撞拒覆写、畸形 NBT 与预存 `slot 80` 脏数据拒收、H1 连续投入 26 粒同种小麦种子前 25 粒填满且第 26 粒拒收）。

## 0.17.1 变更

- **v0.2.0 10.4 终审 1×P0 + 4×P1 + 1×P2-1 精准收口**：
  - **P0-1（固定渲染缓冲注册 + 严格按 `RenderType` 分批提交 + `PoseStack` 异常防护）**：`CurvyMagicClient` 在客户端模组总线注册 `RegisterRenderBuffersEvent`，为 `RenderType.debugQuads()`、`RenderType.lightning()` 及 `MultiblockEffectsRenderer` 的专用 `RenderType` 注册独立固定缓冲（零修改锁定文件 `GreenhouseCropRenderer.java` 同步根治连续取缓冲崩溃）；`MultiblockEffectsRenderer` 改为按 `RenderType` 严格分四趟批处理并全量 `try/finally` 守卫 `PoseStack`。
  - **P1-1（温室异常 NBT 失败关闭禁编）**：`GreenhousePlantingManager` 严格校验 `cmnh_plant_cfg`、`layout_ver`（拒绝 `2b` 等非整型）、`cmnh_gh_layout_ver` 及 `cmnh_gh_tile_runs` 元素类型（拒绝 `[5]` 等非复合列表），遇非法 NBT 一律 `FAILED_CLOSED` 原样保留且在 UI 层禁用全部 81 格放置与拾取。
  - **P1-2（迁移前持久化 WAL 快照 + 逐槽组件级校验）**：迁移写入前先落盘 `cmnh_migrate_wal` 与 `cmnh_migrate_locked`，写回后逐槽核验 `ItemStack.isSameItemSameComponents` 与精确数量；写回异常或被篡改即回滚校验，回滚亦拒写时保留 WAL 与锁，待恢复可写后重入无损恢复且零重发。
  - **P1-3（种植仓外部管道/漏斗/UI 快捷移动越界实时拒收）**：通过 `SimpleCapabilityTraitTypeMixin` 与 `GreenhousePlantingManager` 槽级守卫（`wrapExternalPlantingHandler` / `wrapPlantingItemHandler` / `createGuardedPlantingSlot`），在外部 `IItemHandler` 与容器 `Slot` 层实时按当前成型温室阶位（25/49/81，未成型与锁态为 0）拒收越界槽，同时完整保留降级退种机制。
  - **P1-4（动效与 10.4 冻结预览 100% 视觉对齐）**：修正 `idle: 0` 为 0 相位静止展示（5 机 14 件实机运动件待机可见，仅 4 类纯能量光效待机隐藏）；13 件绑定模组方块 ID 的运动件改用真实方块图集纹理、旋转方芯改用内嵌 `assets/cmnh/textures/misc/voxel_grid_8x8.png`；三轴旋转改为严格 `X → Y → Z`（`mulPose(Z) → Y → X`）。
  - **P2-1（`W2` `activeLight` 恢复 `12` + 16 主控正面 5 像素 `5/15` 局部自发光）**：`m23_factory_multiblocks.js` 恢复 `W2` `activeLight = 12`；16 座主控 `*_active.json` 通过原生 5 像素透明叠加层与 `neoforge_data.block_light = 5` / `light_emission = 5` 实现局部自发光且不改世界光照。
  - `M10RegressionTest.java` 补充离线 `HeadlessRealBufferSource` + `RegisterRenderBuffersEvent` 的 22/22 动效与温室 3 档顶点提交回归（离线 JVM 缓冲/姿态栈验证，非完整进世界客户端渲染验收），以及异常 NBT/WAL 恢复/越界拒收/XYZ 欧拉数值断言。

## 0.17.0 变更

- **v0.2.0 10.4 全包 16 座多方块美学与动效全量重构 + 方形满耕地温室升级**：
  - **严格蓝图匹配与显示分离（`Mbd2ShapeInfoBridge`）**：新增 `requireBlock`、`strictBlock`、`matchWithDisplay` 与 `padPredicate`，杜绝缺方块静默回退为铁块，并将所有 `P` 仓口垫展示统一为单一外壳 `BlockInfo`（JEI 与 `mbd2:mbd_gadgets` 预览零仓口，匹配放行全部 `pad.allow` 与全局限 1 种植仓）。
  - **全 16 座主控六面伪装与仓口映射（`AdaptiveHatchRenderer`）**：新增 `resolveShellBlockIdForController` 与 `CTRL_PRIMITIVE_KILN` / `CTRL_GLIMMER_NURSERY` 映射，将全部 16 座多方块仓口伪装底壳对齐至 10.4 冻结蓝图外壳方块（同时完整保留祭坛/奶龙/奶豆既有逻辑）。
  - **方形满耕地温室与无损一次性迁移（`GreenhousePlantingManager` / `GreenhouseVisualSync`）**：小/中/大温室槽位由 `21 / 37 / 61` 升级为 `25 / 49 / 81`（`5×5 / 7×7 / 9×9` 满耕地），实现按坐标保真映射表 `LEGACY_TO_SQUARE` 的种植仓物品与主控 `cmnh_gh_tile_runs` 一次性幂等迁移（`layout_ver = 2`，异常严格失败关闭且不丢物），并保持 `GreenhouseCropRenderer.java` 零字节修改。
  - **统一客户端动态特效渲染器（`MultiblockEffectsSpec` / `MultiblockEffectsRenderer`）**：内嵌冻结资源 `assets/cmnh/multiblock_effects.json`，严格仅作用于 11 座启用动效主机（5 座立方型含 16 旋转立方/8 环/15 光束 + 6 座机械型含 25 运动件/5 光束），支持四朝向右手局部坐标系变换、视锥体扩展包围盒裁剪、三档距离 LOD（`40 / 80 / 128` 格）与 `off / idle / working` 状态机，绝不触碰 `K1 / N1 / H1 / H2 / H3` 及其他 MBD2 机器。
  - 新增 `simcreative/tools/M10RegressionTest.java` 与 `run_m10_tests.ps1`，全量验证方形温室槽位/保湿/无损迁移/故障回滚、特效规格数学/曲线/LOD/包围盒及 16 主控外壳映射。

## 0.16.3 变更

- **M2.4 三轮终审 `W4FtbBridge.java` 最后 1×P0 + 1×P1 精准闭环（`P2 = 0`）**：
  - **P0（无实产新队沿 FTB Quests 任务图拓扑重算所有下游父任务完成态）**：`W4FtbBridge.reconcileTeamData(false)` 清除 `05.20` 后（即使旧存档中 `05.20` 自身已干净），继续从 `05.20` 出发沿 `BaseQuestFile` 任务依赖图按 BFS + Kahn 拓扑序遍历全部直接与间接下游任务（覆盖 `06.12`、`07.1` 及任意未来依赖 `05.20` 的任务）；凡 `isCompleted(dq) && !areDependenciesComplete(dq)` 的下游任务仅清除其父 `completed / started` 时间戳（及相应章完成缓存位），严格保留下游子任务进度（如 `06.12` 个人合成见证 `1L`）、已领奖标记（防止补实产后重复领奖）及非下游无关任务；当新队补齐真实 W4 实产后，`reconcileTeamData(true)` 按拓扑序自然恢复满足前置与子任务条件的 `05.20 → 06.12 → 07.1` 且不重置已领奖标记。
  - **P1（提前实产严禁越过 `03.11` 前置强写 `05.20` 父完成时间戳）**：`W4FtbBridge.reconcileTeamData(true)` 移除无条件强写 `setCompleted(q0520.id, now)`，仅确保子任务 `0x7105000000000201L` 进度为 `1L`；若 `!areDependenciesComplete(q0520)`（例如 `03.11` 未完成），保留子进度 `1L` 与账本记录，同时拦截并清理任何违规/旧存档残留的父完成时间戳，使 `05.20` 保持未完成且 150 XP 奖励处于 `CANT_CLAIM`；仅当 `03.11` 等前置全部完成后才自然置起 `05.20` 与 `CAN_CLAIM`。
  - `simcreative/tools/M24RegressionTest.java` 新增 Suite 7（真实服务端 `BaseQuestFile(isServerSide=true)` + 原生 `TeamData / Quest / CustomTask / AdvancementTask / ItemTask / XPReward(150)`），实测 `03.11 → 05.20 → 06.12 (+ 6 项实际前置) → 07.1` 完整链路。

## 0.16.2 变更

- **M2.4 二轮终审最后 1×P0 + 1×P1 + 1×P2 精准闭环**：
  - **P0（彻底清除无记录新队继承的 `05.20` 父任务完成态 + 下一刻 `post-copyData/mergeData` 强制校正）**：`W4FtbBridge.reconcileTeamData` 在目标队伍无账本记录时同时核查 `getProgress(task) != 0L`、`isCompleted(quest)` 与 `isStarted(quest)`（绝不因 `cur == 0L` 跳过），完整清零子任务 `0x7105000000000201L` 与父任务 `0x7105000000000200L`（`setProgress(0L)`、`setCompleted(null)`、`setStarted(null)`、`clearCachedProgress()`、`markDirty()`，零误清其他任务或奖励）；`TeamEvent.PLAYER_CHANGED` 将新/旧队 UUID 均入队至按服隔离的 `DEFERRED_TEAM_SYNC_QUEUE`，于紧接着的 `ServerTickEvent.Post`（在 FTB Quests 原生 `copyData/mergeData` 完成后）强制按 `W4ProductionLedgerData` 校正，全面覆盖创队、入队、离线换队、登录与旧存档残余。
  - **P1（拆塔未记账批次先持久移交 `SpaceRemovalReceiptData` 再清 BE，永不因 200 刻超时或停服重启丢失）**：`SpaceRemovalReceiptData` 新增持久化表 `PendingLedgerCompletions`（支持完整 `save / load`）；拆塔遇账本不可用时先落盘移交 `SpaceRemovalReceiptData` 并 `setDirty()` 再清 BE；后台重试超过 200 刻后仅降频轮询（每 100 刻一次）永不丢弃；停服释放内存强引用同时完整保留 `SavedData` 持久化队列，下次开服（`ServerStartedEvent` / 周期 tick / `flushPersistedPendingLedgerCompletions`）自动幂等补记且绝不二次出货。
  - **P2（`computeStatus` 锁态优先展示可信历史作业冻结归属）**：在 `STATUS_LOCK_BROKEN` 等所有状态分支前按 `CmnhSpaceJob → CmnhPendingLedgerCompletions → CmnhSpaceStaging → CmnhW4Auth` 顺序解析展示归属，故障锁态严禁被根部新授权覆写。
  - `simcreative/tools/M24RegressionTest.java` 新增 Suite 6，直接使用真实 `ftb-quests` `TeamData / Quest / CustomTask` 实测 `copyData`、`mergeData`、旧存档残余、离线延迟队列、250 刻断账、拆塔停服重载与锁态 `computeStatus` 归属。

## 0.16.1 变更

- **M2.4 首轮审计 1×P0 + 2×P1 + 2×P2 彻底根治**：
  - **P0（`05.20` 改用原生 `type: "custom"` 并按当前队伍存档账本直连 FTB Quests `TeamData`）**：新增编译校验桥接 `W4FtbBridge.java`，通过 FTB Teams 与 FTB Quests 官方公开 API 监听 `TeamEvent.PLAYER_CHANGED` 与登录事件，按 `W4ProductionLedgerData.hasOwnerRecord(ownerKey)` 精确同步 `05.20`（`0x7105000000000201`）至所属队伍 `TeamData`，彻底斩断个人 `AdvancementTask` 换队偷跑；新成员加入已完成队伍当场同步，换入未产砂新队绝不放行并撤销装饰性进度；`ftbteams` 已加载时查队异常或为空严格失败关闭（绝不冒充 `solo`）；保留 `06.12` 本人亲手合成见证不变。
  - **P1-1（`CmnhPendingLedgerCompletions` 持久化待补记账本队列）**：W4 完工出货与清除 `CmnhSpaceJob` 同一次原子写盘并落盘 `CmnhPendingLedgerCompletions`，若当刻账本暂不可用则在后续刻与拆机路径自动重试（拆机时转交按服隔离的 `PENDING_FAILED_LEDGER_COMPLETIONS`），绝不漏记也绝不二次出货。
  - **P1-2（`copyActiveJob` 完整保留冻结归属三字段）**：`copyActiveJob` 完整复制 `InitiatorUuid`、`OwnerKey`、`InitiatorTeamName`，`computeStatus` 严禁用主控根部可重授权的 `CmnhW4Auth` 篡改历史作业归属。
  - **P2-1（未完整入仓进度严格封顶 `99%` / `0.99`）**：`SpaceMachineStatus` 新增 `displayProgressPercent()` / `displayProgressRatio()`，`m24_astral_mana_tower.js` UI 与 Jade 在 `STATUS_OUTPUT_FULL` 等挂起态（含 `600/600`）一律封顶 `99%` 与 `0.99`。
  - **P2-2（修复汉化包 `pack.mcmeta`）**：统一 `pack.description` 为 `4,018` 条并移除顶层重复字段。
  - `simcreative/tools/M24RegressionTest.java` 新增 Suite 5 完整覆盖上述全部 P0/P1/P2 回归用例并实跑全绿。

## 0.16.0 变更

- **v0.2.0 M2.4 魔法工业与 W4 星界魔力聚合塔里程碑全量落地 + M2.3 遗留 P2 清零**：
  - **W4 星界魔力聚合塔（`cmnh:astral_mana_tower`）与 Botania 魔力真实适配**：`SpaceMultiblockEngine` 新增 `ID_ASTRAL_MANA_TOWER`、`STATUS_AWAITING_AUTH = 8`、`NBT_W4_AUTH`、`authorizeW4Initiator`、`registerAuthorizedFactoryRecipe`；加固 `wrapMana` 真实魔力流体适配器（严格校验 `CurvyMagicMod.isManaFluid(fs) && fs.getComponentsPatch().isEmpty()`、按 `CurvyMagicMod.manaStack` 实扣/空罐回填并 `onContentsChanged()`）；`AdaptiveHatchRenderer` 新增 `cmnh:astral_mana_tower` → `minecraft:smooth_quartz` 伪装底壳映射；`SpaceMachineStatus` 同步魔力储量与授权归属显示。
  - **W4 团队/单人实产归属账本（`W4ProductionLedger` & `simcreative:quest/w4_team_production`）**：接入 FTB Teams 公开 API（`team:<teamUuid>` / 单人 `solo:<playerUuid>`），开工瞬间将发起人及队伍快照冻结进 `CmnhSpaceJob`（换队不转移、离队/退服保留原队归属、严拒旁观者与 FakePlayer、无人授权不自动开工）；仅当 6 枚四相星砂完整入仓且作业提交清盘后，幂等写入世界级存档隔离 `W4ProductionLedgerData`（`SavedData`，完整 `save/load`），并在完工与登录同步时仅为所属队伍有真实记录的非旁观成员授予进度 `simcreative:quest/w4_team_production`。
  - **M2.3 八轮终审遗留 P2 清零**：`resolveReceiptDataChecked` 在实时服务器获取 `SpaceRemovalReceiptData` 异常时失败关闭挂起重试，同服 `serverScope` 下 `isRemovalAlreadySettled` / `markRemovalSettled` 双向对账同步（关闭 `null ↔ receipts` 交替 `1+1`，同时保持独立存档严格 `1+1`），并在 `M23RegressionTest` 补齐 `13f` 双向回归。
  - 新增 `simcreative/tools/M24RegressionTest.java` 与 `run_m24_tests.ps1`，全量覆盖 W4 10 批 64 位账本（`4.8M Mana + 240K Source + 36B FE → 60 星砂`）、故障回滚/满仓/断电重启/拆机守恒、W4 团队归属全矩阵与九卡/高级计算引擎防绕过校验。

## 0.15.7 变更

- **M2.3 七轮终审 `SpaceMultiblockEngine` 最后 2 项隔离边界 P1 彻底闭环（`P0 = 0 / P2 = 0`）**：
  - **P1-1（去重表绑定存档生命周期，杜绝跨存档串键）**：彻底移除无作用域的进程全局 `SETTLED_REMOVAL_KEYS`；当存在世界级 `SpaceRemovalReceiptData` 时，`isRemovalAlreadySettled` 与 `markRemovalSettled` 唯一且直接以该存档各自的 `SavedData` 为准，绝不跨存档串键；无 `SavedData` 时的内存兜底改用按 `serverScope` 分桶的 `SCOPED_SETTLED_REMOVAL_KEYS`，并在 `ServerStoppingEvent` / `retryAndEvictPendingFailedRemovalsForServer` 中随对应服务器一并清理。
  - **P1-2（未决失败拆除独立 `trackingId` 追踪，严禁同址覆盖或误删旧存根）**：每笔入队的未决失败拆除分配独立唯一 UUID `trackingId`，队列改按 `PendingFailedKey(serverScope, trackingId)` 独立索引，持久化存根键改为 `dim@posLong:readfail:<trackingId>`；同址两台不同实例先后读错拆除可全部恢复结算（1+2=3），同一实例重复通知恢复后仍按统一 `settlementKey` 严格去重仅退 1 本，且新笔结清时仅清除自身 `stubKey` 绝不抹掉同址已卸载遗留的旧未决存根。
  - `simcreative/tools/M23RegressionTest.java` 新增 Suite 13（`13a/13b/13c/13d/13e`）完整覆盖上述 5 组对照场景并实跑全绿。

## 0.15.6 变更

- **M2.3 六轮终审 `SpaceMultiblockEngine` 最后 1 项 P1 与 1 项 P2 彻底闭环**：
  - **P1（遗留纯退款 NBT 去重键彻底改用规范化载荷 SHA-256，摆脱 `System.identityHashCode(store)`）**：彻底移除 `SpaceMultiblockEngine.java` 内全部 `System.identityHashCode` 依赖；对无 `CmnhSpaceInstanceId` 与 `BatchId` 的 0.15.3 遗留纯退款/锁 NBT，递归按键名字典序规范化序列化全部退款/锁/审计载荷字段并计算 `SHA-256` 摘要，生成稳定去重键 `legacy:<dim>@<posLong>:sha256:<64-hex>`（若仍无法提炼唯一有效负载则按未确认审计凭据留存绝不盲发）；无论每次新建 `StateStore` 代理还是跨 `SpaceRemovalReceiptData.save/load` 重载后复调均严格 `1 + 0`，且同坐标新放 0.15.4+ 新机自有实例键绝不被误吞。
  - **P2（`PENDING_FAILED_REMOVALS` 单服隔离与停服/卸载强引用释放）**：`PendingFailedRemoval` 改按 `PendingFailedKey(serverScope, dimId, pos)` 隔离存储并记录归属 `MinecraftServer`；`ServerTickEvent.Post` 仅通过 `retryPendingFailedRemovalsForServer(event.getServer())` 重试当前服条目；`LevelEvent.Unload` 与 `ServerStoppingEvent` 执行完末次重试后保留 `SpaceRemovalReceiptData` 持久化未决存根，同时立即清除内存中归属该卸载维度/停止服务器的全部条目，彻底消除对旧 `ServerLevel` 与旧机器的强引用泄露。
  - `simcreative/tools/M23RegressionTest.java` 新增 Suite 12（`12a/12b/12c/12d`）完整验证新代理复调、凭据重载复调、同坐标新机零误吞、以及停服/卸载清理与单服隔离。

## 0.15.5 变更

- **M2.3 五轮终审 `SpaceMultiblockEngine` 最后 2 组 P1 与 2 组 P2 彻底闭环**：
  - **P1-1（瞬时读错可恢复交接 + 旧纯退款 NBT 统一稳定去重键）**：`settleNonCancelableRemoval` 遇 `getCustomData()` 瞬时异常时先执行 1 次受控立即重读；持续读失败绝不盲发，将其转入 `PENDING_FAILED_REMOVALS`（由 `ServerTickEvent.Post` 与公开 `retryPendingFailedRemovals()` 有限重试结算）并在 `SpaceRemovalReceiptData` 持久化未决存根；入口查重与失败登记统一通过 `buildRemovalSettlementKey(mk, store, custom, journal)` 计算同一稳定键（对无 `instanceId`/`batchId` 的 0.15.3 遗留纯退款 NBT 生成固定 `legacy:dim@pos:identityHashCode(store)`），复调旧 Store 严格返回空掉落、绝不双发。
  - **P1-2（`SpaceRemovalReceiptData` 完整持久化带组件审计凭据 `RemovalAuditRecord`）**：`SpaceRemovalReceiptData` 完整实现 `save(CompoundTag, Provider)` 与 `load(CompoundTag, Provider)`，按 `settlementKey` 持久化保存带全部 `DataComponents` 的 `unverifiedAuditItems`、`unverifiedAuditFluids`、`unreturnedFluids` 及魔源/魔力/跳过计数，生产 `onMachineRemoved` 与 `settleNonCancelableRemoval` 产生审计/未返还凭据时自动落盘并 `setDirty()`（保持 `verifiedDrops` 为空不盲发）。
  - **P2-1（流体预检、快照与实扣统一纯净准入）**：`FluidRequirement.matches` 增加 `stack.getComponentsPatch().isEmpty()` 校验，且 `collectPlannedStartSnapshot` 改为从真实 `fluidInputs` 按同一谓词采集，带自定义组件的流体在扣任何物品前直接拒启（0 物品实扣、0 流体实扣、0 虚假 staging）。
  - **P2-2（测试注释与变更记录如实对齐）**：修正 `0.15.4` 变更说明与 `M23RegressionTest.java` Suite 9a-ii 注释，并新增 Suite 11 完整覆盖上述 4 项五轮终审场景且实跑全绿。

## 0.15.4 变更

- **M2.3 四轮终审 `SpaceMultiblockEngine` 最后 2 组 P1 与 1 组 P2 彻底闭环**：
  - **P1-1（`CmnhSpaceInstanceId` 实例唯一归属隔离 + 不可取消移除单次去重交接）**：主控首次进入 Staging/Job 时持久化唯一 `CmnhSpaceInstanceId`；所有内存 `PENDING_FAULT_JOURNALS` 与 `RUNTIME_BROKEN_LATCH` 按 `OwnerKey(MachineKey, instanceId)` 绑定，任何 `tickEngine` / `tryFlushFaultJournal` / `isRuntimeLocked` / `settleRemoval` 生效前均严格核对实例归属，同坐标全新空白 Store 或不同实例新机绝不继承旧账或被误锁；生产 `onMachineRemoved` 改走 `settleNonCancelableRemoval` 并引入 `SETTLED_REMOVAL_KEYS` + 世界级 `SpaceRemovalReceiptData`（`SavedData`）单次去重交接，即使濒死 BE 拒写清盘也能准确交付留样且任何重复调用均返回空、绝不双发。
  - **P1-2（首扣前真实带组件快照 Staging WAL + 跨重启拆机守卫与审计凭据）**：新增 `collectPlannedStartSnapshot` 在扣任何资源前从仓口采集完整真实 `ItemStack`（含全部 `DataComponents`）与 `FluidStack` 写入 `CmnhSpaceStaging`（`StagedInputItems` / `StagedKeepItems` / `StagedFluids` / `StagedSource` / `StagedMana`）；跨进程重启遇到未结清 `CmnhSpaceStaging` 或 `CmnhPendingFeTick` 时，`shouldBlockCancelableBreak` 严格保持 `true`，不可取消拆机不凭配方盲补 `verifiedDrops`，而将全部带组件物品与流体实况完整保留于 `RemovalDrops.unverifiedAuditItems` / `unverifiedAuditFluids` / `unverifiedAuditSource` / `unverifiedAuditMana`。
  - **P2（`getStatus` / `computeStatus` 与 `tickServer` 对 `!parts.allPartsValid()` 严格一致）**：任一非能源仓口失效时即使能源仓健康有电也绝不重算为 `STATUS_RUNNING`，保持暂停态（保留进度且 `fePerTick = 0L`，UI 与 Jade 一致显示 `0 FE/t`），仓口恢复后自动恢复 `STATUS_RUNNING`。
  - 修正 `M23RegressionTest.java` Suite 9a-ii 为如实断言第 1 次写后 `markDirty` 抛错即通过 `AppliedFaultTxIds` 读回确认生效、后续刻零重写（`mdFails == 1`），并新增 Suite 10 完整覆盖上述 4 项四轮终审场景且实跑全绿。

## 0.15.3 变更

- **M2.3 三轮终审 `SpaceMultiblockEngine` 3 组 P1 幂等/WAL/安全拆机与 1 组 P2 轻量身份缓存彻底闭环**：
  - **P1-1（持久化事务 ID 幂等防重复入账）**：新增 `AppliedFaultTxIds` 与按 `txId` 索引的 `PendingFaultTx`，回滚落盘、`tryFlushFaultJournal` 重试及 `settleRemoval` 合并结算均先核对 `AppliedFaultTxIds`；写后抛错（`setCustomData` 先赋值再抛或 `markDirty` 抛）立刻读回核实 `txId` 已落地即停止重加，彻底消除写后异常与多次重试导致的物品/流体翻倍。
  - **P1-2（拆机清 NBT 成功前不删唯一内存账本 + 保留流体/魔源/魔力凭据）**：`onBlockBreak` / `shouldBlockCancelableBreak` 同时核查 NBT 与内存故障账本及运行锁；`settleRemoval` 先 `peek` 读取内存账本，仅在确认 NBT 清理成功后才移除内存记录与运行锁，失败时返回 `settlementFailed=true` 保持锁与账本完整可重试，并将未返还流体/魔源/魔力幂等合并写入 `RemovalDrops` 审计凭据。
  - **P1-3（扣电前 `CmnhPendingFeTick` WAL + 卸载失败不清项防硬重载重扣）**：每工作刻实扣 FE 前先落盘 `CmnhPendingFeTick` WAL（首写失败直接零扣电中止），实扣后单次原子写入 `FePaid` 并清除 `CmnhPendingFeTick`；重载检测到未结清 `CmnhPendingFeTick` 立即锁死并记 `UnverifiedEnergyAudit` 绝不重扣；区块/维度卸载与停服仅清理冲刷成功项，保留失败项。
  - **P2（生产 `PART_CACHE` 校验 `IMachine.ofMachine(liveBe) == pm` 并拆分轻量身份校验与能力包装构建）**：缓存命中仅走 `inspectPartIdentities()`（校验 `liveMachineAtBe == partIdentity` 防同坐标换 BE 滞后，零包装器分配），仅失效重建时才调用 `buildPartCapabilities()`。
  - `simcreative/tools/M23RegressionTest.java` 新增 Suite 9 精准覆盖全部 4 项三轮终审反例并实跑全绿。

## 0.15.2 变更

- **M2.3 二轮终审 3 组 P1 事务守恒与 3 组 P2 收口闭环（`SpaceMultiblockEngine` / KubeJS UI & JEI）**：
  - **P1-1（`commitStartedJob` 写后异常按 `BatchId` 核对提交态防双给留样）**：`commitStartedJob`（含 `setCustomData` 先写入后抛错或 `markDirty` 抛错）异常时必须先读回 `store.getCustomData()` 校验 `CmnhSpaceJob.BatchId`——若已生效则锁定作业绝不回填退料，若读回异常则保守停机绝不盲目退料，仅当确认未生效时才执行回滚，确保作业托管留样与退款 100% 互斥。
  - **P1-2（持续拒写 + 仓口拒收时保留完整真实物品/组件/流体明细）**：新增按 `MachineKey(dimensionId, pos)` 隔离的内存故障恢复账本 `PENDING_FAULT_JOURNALS`，严格区分「确认未退（`insertItem` 无异常拒收，保留完整 `ItemStack` 组件）」与「真正不确定（抛错或读回异常）」，故障恢复后首次 `tick` 自动冲刷落盘，或 `settleRemoval` 直接将确认未退物品交付 `verifiedDrops`、仅不确定项进入 `skippedUnverified`。
  - **P1-3（跨维度同坐标严格隔离 + 区块/维度卸载前主动冲刷）**：`StateStore` 新增默认 `dimensionId()`，`settleRemoval` 与所有内存锁/诊断/缓存/故障账本均以 `MachineKey(dimensionId, pos)` 精准隔离（彻底取消裸 `BlockPos` 跨维清锁）；`onChunkUnload` / `onLevelUnload` / `ServerStoppingEvent` 卸载前主动调用 `flushPendingFaultsForChunk` / `flushPendingFaultsForDimension` 将未落盘 `FePaid` 与锁冲刷至 NBT。
  - **P2-1 / P2-2 / P2-3**：生产 `PART_CACHE` 统一改用 `MultiblockPartSource` + `getOrCollectParts`，复检控制器与每个部件的 `isInValid()`、同维度、`isLoaded(pos)` 及 `BlockEntity` 身份一致性（防御同坐标换仓/拆仓/未加载滞后）并在 `M23RegressionTest.java` 直接测试生产缓存路径；状态 7 文案改用中性表述「退料/样板待归还 · 请腾出仓位」；未完工前进度百分比统一封顶 `99%` 并精简旧 G1 进度行字宽；移除 `m23_factory_jei.js` 括号说教注解。

## 0.15.1 变更

- **M2.3 首轮终审 4 组事务守恒 P1、3 组 UI/文案 P2 与仓口缓存优化彻底闭环（`SpaceMultiblockEngine` / `m23_factory_multiblocks.js`）**：
  - **P1-1（Fluid / Source / Mana 退款 WAL 预写与异常隔离）**：`repayPendingRefunds` 对流体、魔源、魔力退款统一改为先 WAL 持久化（移出自动欠退并写入独立 `UnverifiedRefundFluids` / `UnverifiedRefundSource` / `UnverifiedRefundMana` + `CmnhSpaceLockBroken`），再单仓执行并核对前后差额；任何回调或写盘失败立即转入 `Unverified` 隔离停机，绝不跨仓或下一刻重发。
  - **P1-2（流体 / 魔源 / 魔力扣料与回滚前后差额核对）**：新增 `safeDrainFluidSinglePort` / `safeFillFluidSinglePort` / `safeExtractSourceSinglePort` / `safeReceiveSourceSinglePort` 与魔力对称方法，单仓抛错时按前后余额精确核对已实扣/已入账差额并立刻停止，严禁重填同一仓或其他仓导致翻倍。
  - **P1-3（开工预写 WAL 与确定性回滚防黑洞丢料）**：开工扣料前先落盘 `CmnhSpaceStaging` + 锁标记（首写失败直接零扣料中止）；若扣料后 `commitStartedJob` 写盘抛错，立即按 `ConsumptionReceipt` 执行全量回滚并落盘剩余/审计记录，彻底杜绝黑洞蒸发。
  - **P1-4（64 位扣电与落盘异常完整拦截防重扣）**：`drainEnergySafe` 逐仓记录扣前余额、`confirmedDrained` 先于 `markDirty()` 入账，拦截所有扣电/回调/写盘异常并落盘已扣 `FePaid` + `UnverifiedEnergyAudit` + `CmnhSpaceLockBroken`（辅以内存熔断锁），绝不抛出 `tickEngine` 导致重复收费。
  - **仓口结构失效缓存**：新增 `PART_CACHE` 与通用 `StructurePartCache`，仅在结构失效/重成型、部件列表变动或任一缓存仓口 `isInValid()` / `isRemoved()` 时失效重建。
  - **P2-1 / P2-2 / P2-3**：新增 `STATUS_KEEP_RETURN_BLOCKED = 7` 区分输出仓满与样板/退料待归还；非扫描刻保持 `LAST_IDLE_DIAG` 消除 UI 闪烁；暂停/停机状态耗电一律显示 `0 FE/t`；D1 与 L3 移除冗余样板槽并提示从物品输入仓投料；精简电力与进度条文本宽度杜绝溢出；JEI 与提示统一使用「重型钢板」「恶念之铅」。
  - `simcreative/tools/M23RegressionTest.java` 新增 Suite 7 覆盖全部 4 组 P1 故障注入、P2 状态防闪烁与仓口缓存失效单测并实跑全绿。

## 0.15.0 变更

- **M2.3 广义多方块事务引擎升级与 6 座轻中型多方块支持（`SpaceMultiblockEngine` / `AdaptiveHatchRenderer`）**：
  - 扩展 `SpaceMultiblockEngine` 在完整保留原有四座星际/恒星巨构（`L1 / L2 / M3 / G1`）零回归的同时，统一承载 M2.3 新增 6 座轻中型多方块：`cmnh:relic_appraisal_table`（遗物勘验台 D1）、`cmnh:peach_prefab_workshop`（黄桃预制间 L3）、`cmnh:heavy_oil_press`（重油压板车间 T1）、`cmnh:bookwyrm_print_house`（书龙制版房 L5）、`cmnh:spirit_casting_altar`（万魂熔铸祭坛 W2）与 `cmnh:magnetic_precision_works`（磁轨精工坊 D2），并预留魔力输入与批次完工回调钩子。
  - **留样 `keep` 严格隔离与物理托管**：启动时在统一虚拟余额表上校验 `consume + keep` 互不重叠占用，加工期间将留样物理托管至 Job NBT（附唯一 `batchId`），杜绝中途抽走白嫖，完工、中止或拆机时精准归还。
  - **D1 纯净组件校验与多堆叠输出模拟**：支持 `rejectModifiedInputs`（拒绝非空 `DataComponentPatch` 物品且不阻塞其他合法槽位），以及跨堆叠输出空间精确模拟（如黄桃 160 按 `64+64+32` 校验 3 格空位）。
  - **Ars Nouveau 魔源输入与 M2.1 级物品守恒**：支持 `source_in` 仓口实扣/回滚与持久化欠退；完整继承 `safeExtractCount` / `safeInsertIntoSlot` 前后差值核对、遇不确定态立即停止跨槽重试、`"Unverified": true` 审计占位、Write-Ahead 先持久化再发物/还退料，以及不可取消 `MachineRemovedEvent` 单次结清（跳过 `Unverified` 且绝不同时退输入与发成品）。
  - `AdaptiveHatchRenderer` 补齐 6 座 M2.3 主控伪装机壳映射；新增并实跑真实 NeoForge 离线回归测试 `simcreative/tools/M23RegressionTest.java`（含 6 机×10 批账本、D1 纯净过滤、L3 多堆叠、留样锁定、断电/满仓/WAL/回调故障与 L1–G1 零回归）。

## 0.14.4 变更

- **M2.1 四轮终审最后 4 组不确定态物品守恒反例（P1-3）彻底闭环**：
  - **跨槽防复制（`AuthorityPortEngine.safeInsertBack` / `rollbackPair`）**：`insertItem` 抛错且读回失败或存在未核清余量时立即 `break` 终止跨槽重试，不再向后续空槽插入同一件物品；不确定余量记为带 `"Unverified": true` 持久化标记的待核隔离记录（`RefundEntry.ofUnverified`）并立即落盘 `UNVERIFIED_LOCK`。
  - **异常锁前置拦截与待核记录不重放不掉落（`AuthorityPortEngine` / `NailongControllerManager`）**：`serverTick` 与 `repayPendingRefunds` 均最先检查 `isBrokenPauseLock`，处于 `UNVERIFIED_LOCK` 时直接停机跳过偿还；`repayPendingRefunds` 永不自动偿还 `unverified` / `corrupted` 条目；`onMachineRemoved` 拆机时对 `unverified` 条目仅记日志审计、绝不自动掉落。
  - **严格单件扣料核对（`AuthorityPortEngine.safeExtractOne`）**：仅当读回确认同物且精确满足 `beforeCount - afterCount == 1` 时才自动退还 1 件；遇到 `delta > 1`（如回调移走剩余物品）、异物或读回失败时绝不按整槽差量退多件，仅记录上限 1 件的 `unverified` 待核记录并落盘 `UNVERIFIED_LOCK`。
  - **Write-Ahead 先持久化再偿还（`AuthorityPortEngine.repayPendingRefunds`）**：调用 `insertItem(..., false)` 前先将拟偿还项降级为 `unverified` 占位并连同 `UNVERIFIED_LOCK` 持久化，预提交写盘失败则中止绝不发物；写槽后若提交写盘失败，持久化端已保留 `unverified` + `UNVERIFIED_LOCK`，重载绝不重发第二件。
  - `simcreative/tools/M21RegressionTest.java` 追加 Suite 5 四组守恒反例与 `"Unverified": true` NBT 编解码测试并实跑全通过。

## 0.14.3 变更

- **M2.1 三轮终审最后 5 组回调故障反例（P1-3）与 2 项 P2 彻底闭环**：
  - **P1-3 回调异常逐槽核账与先锁后检（`AuthorityPortEngine`）**：
    - `safeExtractOne` 与 `safeInsertBack` 在每次 `extractItem` / `insertItem` 前记录目标槽快照，若底层写槽后 `onContentsChanged` 抛异常，立刻读回目标槽核对真实增减量（杜绝扣料抛错吞料、退料抛错重复入欠退，读回异常则保守加 `UNVERIFIED_LOCK`）；
    - `rollbackPair` 将样品与催化剂退料拆为两个独立 `try/catch` 块，第一件退料抛错绝不阻断第二件退料；
    - `repayPendingRefunds` 改为逐项实时清账并实时落盘 NBT，彻底杜绝第 2 项回调抛错导致重试全队列翻倍；
    - 写盘确认后**先立即落盘 `UNVERIFIED_LOCK`**，再于独立 `try/catch` 中执行 `shouldArmExhaustionPause` 与计算 `v1:` 签名，仅无异常确认不需暂停时才清锁。
  - **P2-A 消除随身盘跨会话提示污染（`UnitTierConfig` / `ModEvents`）**：`ServerStoppedEvent` 立即清理服务端静态快照 `active`；`checkForClientTooltip` 严格优先使用当前连接的 S2C `clientSynced`（含无效策略快照），不再被先前单人世界残留覆盖。
  - **P2-B 区分异常暂停锁与正常耗尽暂停（`NailongControllerManager` / `mbd2_machines.js`）**：`NaidouStatus` 拆出独立 `catalystLockBroken()` 与 `catalystPaused()`，异常锁展示独立排查提示并保持箭头 `0.0`。
  - `simcreative/tools/M21RegressionTest.java` 追加全部 5 组 P1-3 回调故障反例与 P2-A 跨会话用例并实跑全通过。

## 0.14.2 变更

- **M2.1 复审剩余 2 处 P1 失败分支与 2 处 P2 收口**：
  - **P1-3 事务单次结算、回调异常核对、反馈隔离与不可取消拆机结算（`AuthorityPortEngine` / `NailongControllerManager`）**：
    - `executeCatalystCommit` 在退回样品/催化剂前先清零暂存引用，外层 `catch` 绝不重复退款；`setStackInSlot` 抛错时先读回目标槽核对，已写入激活盘则保留提交不退料，仅槽内仍为原盘时才回滚；遇到回调换入其他盘或读回失败等不确定态时绝不覆盖当前槽，记录 `ERROR` 并转入 `UNVERIFIED_LOCK` 保守停机；提交后消息/音效/统计/见证移出主回滚块独立 `try/catch`。
    - 持久化欠退解析改用 `RefundEntry`，遇到损坏/空解析条目保留原始占位并记 `ERROR` 继续阻塞新批；欠退掉落从可取消 `BreakEvent` 迁移至不可取消 `MachineRemovedEvent`，先清 NBT 与内存并标脏再掉落，保证单次结算。
  - **P1-4 严格四态 fail-closed 暂停签名（`AuthorityPortEngine` / `NailongControllerManager`）**：
    - `readPersistedPauseSig` 与 `shouldStayPaused` 严格区分键不存在、旧锁/坏锁/截断 `v1:bad`/未知版本/错类型（一律归一为 `UNVERIFIED_LOCK` 保守暂停）、合法 `v1:<64-hex>` 相等（暂停）及合法 `v1:<64-hex>` 明确不等（仅此解锁）。
  - **P2-1 / P2-2**：欠退未清时 `NaidouStatus.hasPendingRefunds` 同步暂停状态与 `0.0` 静止箭头；新增 `ModNetwork.TierPolicyPayload`（协议升级至 `"4"`）在玩家登录与 `/simcreative reload` 时向客户端同步轻量分阶/禁学规则（登出清空），使独立专服客户端悬停随身创造资源单元也能准确提示受限条目。
  - 新增并执行离线真实 Java 回归测试 `simcreative/tools/M21RegressionTest.java`（覆盖 `P1-1` 配置反例与旧快照保留、`P1-3` 四组故障注入及 `P1-4` 五态校验）。

## 0.14.1 变更

- **M2.1 审计 4 组 P1 与 3 组 P2 收口**：
  - **P1-1 严格配置 fail-closed（`UnitTierConfig`）**：移除缺失自动写弱默认表行为；显式要求顶层存在非空 `rules` 数组与非空 `banned_items` 数组（且必须包含 `avaritia:infinity_catalyst`），拒绝缺文件、`{}`、`{"rules":[]}`、缺字段与 `minTier=6`；重载失败保留上一份有效策略，冷启动无有效配置时停用普通盘学习与提取并记 `ERROR` 告警。
  - **P1-2 催化剂槽显式三态保护（`AuthorityPortEngine` / `NailongControllerManager`）**：显式区分 `CONFIRMED_EMPTY` / `VALID_CATALYST` / `ABNORMAL`（空存储/0 槽/改名或带外来组件催化剂/脏物），异常态绝不回退普通学习或随机续投，保持暂停锁、双零消耗并给玩家清晰提示；`NailongControllerManager` 禁止传 `null` 并走统一入口。
  - **P1-3 催化直激事务化闭环（`AuthorityPortEngine` / `NailongControllerManager`）**：独立 `copy()` 快照、按 `GlobalPos` 重入保护、提取后严格复核物品 ID 与数量、写盘前复核目标盘与写盘后读回校验、任意失败完整回滚并接入持久化欠退队列 `NaidouPendingRefunds`（拆机按未取消事件掉落），待写盘与暂停签名持久化全部完成后再发动作栏消息/音效/统计/见证。
  - **P1-4 原生确定性 NBT 暂停签名（`AuthorityPortEngine`）**：禁用 `Object::toString()`，改用 `ItemStack.saveOptional` + 按键字典序递归规范化 NBT 的 SHA-256 签名；编解码或读取异常时保守 fail-closed 保持暂停，绝不自动解锁。
  - **P2-1 服务端同步真实受限原因与协议升级 `"3"`（`ModNetwork` / `AuthorityService` / `SimCreativeScreen`）**：`CatalogPayload` 新增 `LockedEntry(itemId, reason, requiredTier)` 区分 `NEEDS_ACTIVATION` / `BANNED` / `TIER_TOO_LOW` / `POLICY_UNAVAILABLE`，协议升级至 `"3"`，终端悬停与点击清晰展示对应中文原因。
  - **P2-2 / P2-3**：`st.catalystPaused()` / `st.catalystAbnormal()` 时奶豆进度箭头归零静止；`config/simulated_creative/unit_tiers.json` 补齐 `neovitae:raw_demonite*` / `demonite_{fragment,gravel}`（V 阶）及神秘农业 `fluix` / `compressed_iron` / `rubber`（II 阶）、`vibrant_alloy`（III 阶）、`crystal_matrix`（V 阶）精华与种子。

## 0.14.0 变更

- **奶豆核心中央箭头正上方独立无尽催化剂专槽（M2.1）**：
  - 在 `cmnh:naidou_controller` 中央 `arrowBox`（`22×58`）内于 `20×16` 箭头正上方居中新增独立 `port_catalyst` 槽位（`18×18`，白名单仅收 `avaritia:infinity_catalyst`，同步对 `port_inputs` 加黑名单防止催化剂误入普通输入，空槽悬停提示「无尽催化剂」，其余 UI 与 Jade 零变动）。
  - `AuthorityPortEngine` 新增原子化催化直激路径：投入合法普通样品 + 1 枚无尽催化剂与合格创造资源单元时，消耗 1+1 直接激活该物品（跳过 32 样本与两层随机、不改全服 `PityData`），每刻最多激活 1 项；非法/禁学/低阶/带外来数据/已激活/满盘/冷却中均双零消耗且不回退随机；最后一枚催化剂耗尽且仍有未激活目标时，以跨重启稳定的容器签名锁持久化至主控 NBT（`NaidouCatalystPauseSig`）暂停剩料直至补料或编辑；权能卡始终独立走 50% 概率不参与催化。
- **普通盘统一判定、分阶与独立禁学机制（M2.1，禁用 `minTier=6`）**：
  - `UnitTierConfig` 拆分独立 `banned_items` / `banned_tags` / `banned_namespaces` 与硬编码安全底线（含 `avaritia:infinity_catalyst`、`simcreative:postdoc_certificate`、`simcreative:domain_memory_chip`），严格校验 `minTier` 为 `1..5`（遇到 `6` 或损坏 JSON 时保留上一份有效策略；首次无有效策略时停止普通盘学习与提取并告警），并新增 `hasForeignData` 拦截带库存/特殊数据的物品。
  - 普通学习、已有待激活续投、催化直激与普通盘目录提取（`AuthorityService`）复用同一判定；**通用创造单元（`simcreative:creative_unit`）完全豁免**；旧盘中历史受限条目只读保留不删数据并在 Tooltip 与学习摘要中明确提示。
- **成功见证收紧与星穹秘境 P2-C 合流**：
  - `QuestProgress.onItemCrafted` 增加 `!player.isSpectator()`、`!(player instanceof FakePlayer)` 与 `!event.getCrafting().isEmpty()` 边界保护；万机星穹传送门换证在原生事件无法无猜归人前保持原转换与证书/目录边界不动。
  - 合流星穹秘境 `P2-C`（`DomainInstance` / `DomainManager` 严格校验 Lootr `getInfoPos` / `getInfoDimension` / `getInfoUUID` 并在空 UUID 时显式报错拒绝放行）。
  - 同步更新 GuideME 中文指南、`zh_cn.json`/`en_us.json` 与 `tools/validate_jar.py` 静态契约断言。

## 0.13.0 变更

- **双奶龙动态 FE 供电与付费快照授权（2222 第 05 节）**：
  - `NailongControllerManager` 在保留四维奥术条件基础上接入主控原生高吞吐 FE 输入（圆墩墩 16 亿 / 64M FE/t，肌肉 3.6 亿 / 16M FE/t，奶豆不收电），按有效资源盘 I–V（25/50/100/200/400 万 FE/t）、通用创造单元（整座 4000 万 FE/t）与去重有效权能（每项 100 万 FE/t）动态计费，满载 4900 万 FE/t、空载 0 FE/t；实现 20 刻启动缓冲、不足 10 刻低电预警、真实可抽量模拟与实扣验证、按已付费快照 ∩ 实时槽位授权（防空载换盘白嫖并保持拆盘瞬时撤销）及区块卸载/重启 NBT 持久化。
  - `AbilityEngine` 保留断电期间复生冷却不清空、空中失飞赋予 5 秒缓降，并新增公开接口 `AbilityEngine.resync(ServerPlayer)` / `resyncFlight(ServerPlayer)`；`AuthorityService.takeCreativeItem` 增加节点在线实时复验。
- **64 位长整型星际/恒星多方块批次引擎（`SpaceMultiblockEngine`）**：
  - 统一驱动首批四座新 MBD2 多方块（深空监听站、月兔捣矿台、星帆织造厂、星火恒星炉），支持多能源仓真实可抽吞吐模拟与 64 位 `long` 实扣累加、停电保进度暂停、事务性物品/流体扣料与全量回滚、两段式输出模拟/实插对齐与残余持久化、拒绝未注册输出 ID、`GlobalPos` 跨维度防串台与卸载清理及 KubeJS `/reload` 热重载配方接口。
- **仓口自适应材质去 MI & 标题界面伪装作用域收紧**：
  - `AdaptiveHatchRenderer` 移除全部 4 处 MI 机壳依赖，切换为新主线机壳并对齐首批四座新多方块回退材质链。
  - `BrandingControlMixin` 配合 `DisplaySpoofHelper.isTitleScreenActive()` 严格收紧至标题界面渲染作用域。
- **网络协议升级至 `"2"` 与星穹秘境去 MI/审计修复合流**：
  - `ModNetwork` 协议版本由 `"1"` 升级至 `"2"`，与星穹秘境更新后的网络负载结构（含 `DomainLobbyPayload`、`DomainBlessingPayload`）、`DomainReturnData` 持久化回传、离场/重登调用 `AbilityEngine.resync` 防过期飞行恢复及全秘境模块去 MI 替换统一合流。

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
