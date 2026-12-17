# CMNH 性能优化说明

> 适用实例：`D:\.minecraft\versions\CMNH`（Minecraft 1.21.1 / NeoForge 21.1.268）
> 优化模组来源：`D:\.minecraft\versions\AENX-0.5.1pillow\mods`
> 说明：仓库 `mods/` 以 packwiz `.pw.toml` 标注每个模组的来源与版本（Modrinth / CurseForge），仅对公开平台无法解析或维护者要求固定的 6 个模组附带 jar（含 KubeJS）（详见 [mod-sources.md](mod-sources.md)）。优化模组清单与 SHA-256 见 [optimization-mods.json](optimization-mods.json)，也可用 `scripts/install-optimization-mods.ps1` 从本地 AENX 实例批量安装/校验。

## 1. 结果摘要

- 在保留 CMNH 原有 10 个模组的前提下，从 AENX 精选并加入 **42 个** 模组（14 个渲染/客户端优化 + 14 个逻辑/服务端/内存优化 + 4 个稳定性/工具 + 10 个必需前置库）。
- 应用 **28 个** 优化配置文件到 `config/`，并在仓库根目录与实例中写入优化后的 `options.txt`。
- 三级校验通过：L1 缺失依赖 0、L2 版本范围不满足 0、重复 modId 仅 `midnightlib`（CullLeaves 内置 1.9.2 与独立 1.10.0；实际加载为 1.10.0，属 AENX 同款正常组合）。
- 实机冒烟测试通过：客户端正常进入主菜单（全部模组加载，ModernFix 记录首次启动约 42s、后续约 24-40s）；使用测试世界成功启动内置服务端并进入单人游戏（窗口标题 `Minecraft NeoForge* 1.21.1 - 单人游戏`），无 crash-report，无 Mixin 致命冲突。

## 2. 已加入模组

> 版本与 SHA-256 以 [optimization-mods.json](optimization-mods.json) 为准；仓库 `mods/` 已用 packwiz `.pw.toml` 标注来源，完整来源清单见 [mod-sources.md](mod-sources.md)。安装脚本会按清单逐文件校验。

### 渲染 / 客户端

| 文件 | modId | 版本 | 作用 |
|---|---|---|---|
| `AsyncParticles-21.1.4.14+1.21.1.jar` | `asyncparticles` | 21.1.4.14 | AsyncParticles 粒子 tick 异步化与 GPU 加速 |
| `BadOptimizations-2.4.1-1.21.1.jar` | `badoptimizations` | 2.4.1 | BadOptimizations 非渲染微优化（光照/天空/粒子/调试） |
| `betterfpsdist-1.21.1-6.1.jar` | `betterfpsdist` | 6.1 | betterfpsdist 渲染距离椭球裁剪（减少角落区块段） |
| `cullleaves-neoforge-4.1.1+1.21.1.jar` | `cullleaves` | 4.1.1 | CullLeaves 树叶剔除 |
| `dynamic-fps-3.11.4+minecraft-1.21.0-neoforge.jar` | `dynamic_fps` | 3.11.4 | Dynamic FPS 后台/闲置降帧降资源 |
| `entityculling-neoforge-1.12.2-mc1.21.1.jar` | `entityculling` | 1.12.2 | EntityCulling 实体与方块实体可见性剔除 |
| `fast-ip-ping-v1.0.12-mc1.21.1-neoforge.jar` | `fastipping` | 1.0.12 | Fast IP Ping 跳过 IP 反向 DNS 查询 |
| `ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar` | `immediatelyfast` | 1.6.15+1.21.1 | ImmediatelyFast 即时模式渲染批处理 |
| `liubai-neoforge-1.21.1-1.0.3.jar` | `liubai` | 1.0.3-1.21.1 | Liubai 大型技术基地遮挡剔除与远处特效 LOD |
| `moreculling-neoforge-1.21.1-1.0.11.jar` | `moreculling` | 1.0.11 | More Culling 方块面/云/告示牌/画/信标等剔除 |
| `particle_core-0.3.3+1.21+neoforge.jar` | `particle_core` | 0.3.3+1.21+neoforge | Particle Core 粒子剔除/渲染/异步 tick |
| `reeses-sodium-options-neoforge-2.2.6+mc1.21.1.jar` | `reeses_sodium_options` | 2.2.6+mc1.21.1 | Sodium 选项界面重排 |
| `sodium-neoforge-0.8.13+mc1.21.1.jar` | `sodium` | 0.8.13+mc1.21.1 | Sodium 渲染引擎（帧率与卡顿核心优化） |
| `vanillin-neoforge-1.21.1-1.1.3.jar` | `vanillin` | 1.1.3 | Vanillin 基于 Flywheel 的实体/方块实体实例化渲染优化 |

### 游戏逻辑 / 服务端 / 内存

| 文件 | modId | 版本 | 作用 |
|---|---|---|---|
| `Clumps-neoforge-1.21.1-19.0.0.1.jar` | `clumps` | 19.0.0.1 | Clumps 经验球合并 |
| `[工作台性能优化] FastWorkbench-1.21.1-9.1.3.jar` | `fastbench` | 9.1.3 | Fast Workbench 工作台配方缓存 |
| `[熔炉性能优化] FastFurnace-1.21.1-9.0.1.jar` | `fastfurnace` | 9.0.1 | FastFurnace 熔炉配方缓存 |
| `FastSuite-1.21.1-6.0.7.jar` | `fastsuite` | 6.0.7 | Fast Suite 配方并行匹配 |
| `ferritecore-7.0.3-neoforge.jar` | `ferritecore` | 7.0.3 | FerriteCore 方块状态/模型/内存占用优化 |
| `Ksyxis-1.4.6.jar` | `ksyxis` | 1.4.6 | Ksyxis 跳过出生点区块加载，加快进世界 |
| `letmedespawn-neoforge-1.21.1-1.26.11.1.jar` | `letmedespawn` | 1.26.11.1 | LetMeDespawn 修正意外持久化怪物以降低实体负担 |
| `lithium-neoforge-0.15.4+mc1.21.1.jar` | `lithium` | 0.15.4+mc1.21.1 | Lithium 游戏逻辑/区块/实体/集合优化 |
| `modernfix-neoforge-5.28.0+mc1.21.1.jar` | `modernfix` | 5.28.0+mc1.21.1 | ModernFix 启动、资源加载、内存与补丁优化 |
| `noisium-neoforge-2.3.0+mc1.21-1.21.1.jar` | `noisium` | 2.3.0+mc1.21-1.21.1 | Noisium 世界生成噪声优化 |
| `packetfixer-3.3.1-1.20.5-1.21.X-merged.jar` | `packetfixer` | 3.3.1 | PacketFixer 网络包大小限制与超时修正 |
| `saturn-mc1.21.1-0.1.5.jar` | `saturn` | 0.1.5 | Saturn 内存分配与 GC 优化 |
| `servercore-neoforge-1.5.19+1.21.1.jar` | `servercore` | 1.5.19+1.21.1 | ServerCore 服务端/内置服务端优化 |
| `SmoothBoot-NeoForge+1.21-1.0.0.jar` | `smoothboot` | 1.0.0 | Smooth Boot 启动期 CPU 调度优化 |

### 稳定性修复

| 文件 | modId | 版本 | 作用 |
|---|---|---|---|
| `cyanide-neoforge-1.21.1-5.0.0.jar` | `cyanide` | 5.0.0 | Cyanide 世界生成数据错误检测与恢复 |
| `entityguardian-1.0.jar` | `entityguardian` | 1.0 | EntityGuardian 修复实体区块管理器并发修改崩溃 |

### 诊断与预生成工具

| 文件 | modId | 版本 | 作用 |
|---|---|---|---|
| `Chunky-NeoForge-1.4.23.jar` | `chunky` | 1.4.23 | Chunky 区块预生成（减少游玩时区块生成卡顿） |
| `spark-1.10.124-neoforge.jar` | `spark` | 1.10.124 | spark 性能剖析器（/spark profiler） |

### 必需前置库

| 文件 | modId | 版本 | 作用 |
|---|---|---|---|
| `almanac-neoforge-1.21.1-1.26.11.1.jar` | `almanac` | 1.26.11.1 | Almanac（LetMeDespawn 前置） |
| `cloth-config-15.0.140-neoforge.jar` | `cloth_config` | 15.0.140 | Cloth Config（More Culling 前置） |
| `conditional-mixin-neoforge-0.6.5.jar` | `conditional_mixin` | 0.6.5 | Conditional Mixin（More Culling / Particle Core 相关库） |
| `cupboard-1.21.1-4.2.jar` | `cupboard` | 4.2 | Cupboard（betterfpsdist 前置） |
| `DungeonConfig-1.21.1-neoforge-1.26.11.2.jar` | `dungeonconfig` | 1.26.11.2 | Dungeon Config（LetMeDespawn / Almanac 前置） |
| `flywheel-neoforge-1.21.1-1.0.6.jar` | `flywheel` | 1.0.6 | Flywheel 实例化渲染 API（Vanillin 前置） |
| `fzzy_config-0.7.7+1.21+neoforge.jar` | `fzzy_config` | 0.7.7+1.21+neoforge | Fzzy Config（Particle Core 配置前置） |
| `kotlinforforge-5.12.0-all.jar` | `kotlinforforge` | 5.12.0 | KotlinForForge（Particle Core / Fzzy Config 前置） |
| `midnightlib-neoforge-1.10.0+1.21.1.jar` | `midnightlib` | 1.10.0 | MidnightLib（CullLeaves 前置） |
| `Placebo-1.21.1-9.9.4.jar` | `placebo` | 9.9.4 | Placebo（FastSuite / FastWorkbench / FastFurnace 前置） |

## 3. 配置优化明细

所有配置文件同时存在于实例 `D:\.minecraft\versions\CMNH\config` 和本仓库 `config/`，并由游戏实际运行验证可解析。

| 配置文件 | 优化内容 |
|---|---|
| `config/vanillin-client.toml` | Vanillin 实例化渲染（实体/方块实体：箱子、告示牌、物品展示框、矿车、掉落物等），全部保持 `DEFAULT`。 |
| `config/flywheel-client.toml` | Flywheel 后端 `DEFAULT`、`limitUpdates=true`、`workerThreads=-1`（自动），光影平滑度 `SMOOTH`。 |
| `config/sodium-options.json` | 沿用 AENX 验证过的 Sodium 0.8.13 配置：`weather_quality=FAST`、`leaves_quality=FAST`、`chunk_builder_threads=8`（本机 16C/24T）、`cpu_render_ahead_limit=3`、`chunk_build_defer_mode=ALWAYS`、仅动画可见贴图、实体剔除、雾遮挡、方块面剔除、`quad_splitting_mode=SAFE`。 |
| `config/liubai-client.toml` | 自适应帧预算目标 `targetFps = 240`（避免默认 60 把帧率压到 60），`adaptiveMode = true`；开启遮挡剔除、远处实体/粒子/名牌/阴影 LOD；`occlusionMode = AUTO` 委托给 EntityCulling。 |
| `config/betterfpsdist.json` | 保持安全默认 `verticalScaling = 2.0`、`horizontalScaling = 1.0`、`affectEntities = true`。**未**照搬 AENX 的 0.5 / 1.14 —— 过低 verticalScaling 会导致远处/下方区块段不渲染。 |
| `config/badoptimizations.txt` | 沿用 AENX 全开稳定项（光照缓存、天空颜色缓存、天空角度缓存、粒子/Toast/调试渲染器跳过等），`ignore_mod_incompatibilities=false`、`ignore_mod_cache_hooks=false`。 |
| `config/modernfix-mixins.properties` | 不写任何覆盖项，全部稳定（GA）优化保持默认开启；**未**照搬 AENX 针对 AE2/AnvilCraft 的 4 条禁用。 |
| `config/lithium.properties` | 不写任何禁用项，Lithium 148 项优化全部保持默认开启；**未**照搬 AENX 针对 dimensionalripper 的两条禁用（本包无该模组）。 |
| `config/ferritecore-mixin.toml` | 方块状态/模型/数据组件等内存优化全开，`useSmallThreadingDetector=false`（避免极小概率崩溃）。 |
| `config/moreculling.toml` | 云、告示牌、雨、方块状态、物品展示框 LOD/三面剔除、画、信标光柱等剔除全开，`useOnModdedBlocksByDefault=true`。 |
| `config/cullleaves.json` | 树叶剔除开启，`cullRoots=true`。 |
| `config/entityculling.json` | `safeMode=true`、`tracingDistance=128`、`tickCulling=true`、方块实体视锥剔除开启，保留常见方块实体白名单。 |
| `config/immediatelyfast.json` | 字体图集缩放、地图图集生成、HUD 批处理、快速文本查找/缓冲上传开启；实验项保持关闭。 |
| `config/particle_core_config.toml` / `particle_core_disabled_optimizations_v2.json` | 粒子异步 tick、剔除与渲染优化开启，不额外禁用粒子类型（`disableOptimizations=["NONE"]`）。 |
| `config/asyncparticles/asyncparticles.json` / `asyncparticles-mixin.properties` | 粒子 tick 异步（SEQUENTIAL）、GPU 加速、渲染剔除、天气异步、`safeLegacyRandomSource=true`。 |
| `config/saturn-optimizations.toml` | 内存分配缓存、减少 GC 堆、内存泄漏修复、去重线程检测锁全开。 |
| `config/packetfixer.properties` | `allSizesUnlimited=true`，避免大型模组包超限；其余保持默认。 |
| `config/fastsuite.cfg` / `fastbench.cfg` | 配方并行匹配与工作台网格更新缓存；`Unsafe Mode=false`（安全模式）。 |
| `config/letmedespawn/letmedespawn.json5` | 允许刷怪笼/试炼刷怪笼怪物正常清除，避免持久化怪物堆积。 |
| `config/servercore/config.yml` | `prevent-moving-into-unloaded-chunks=true`，减少跨未加载区块卡顿；其余保持默认（关闭会改变玩法/刷怪行为的激进项）。 |
| `config/servercore/optimizations.yml` | `reduce-sync-loads=true`、`cache-ticking-chunks=true`、`optimize-command-blocks=true`；其余保持默认。 |
| `config/chunky/config.json` / `config/spark/config.json` | 区块预生成与性能剖析器默认配置。 |
| `options.txt` | 优化画质基线：`graphicsMode=1`、`renderDistance=10`、`simulationDistance=8`、`maxFps=260`、`enableVsync=false`、`particles=1`、`renderClouds="fast"`、`entityShadows=false`、`biomeBlendRadius=1`、`mipmapLevels=2`、`entityDistanceScaling=1.0`。可按显示器刷新率/显卡另行调整。 |

## 4. 未引入的 AENX 性能向模组及原因

| 模组 | 原因 |
|---|---|
| `createbetterfps` / `stellarcreateoptimization` | 仅对 Create 6.0.x 生效；CMNH 未安装 Create，避免无意义依赖。 |
| `FTBQuestsOptimizer` | 依赖 FTB Quests；CMNH 未安装。 |
| `pipez_optimizer` | 依赖 Pipez；CMNH 未安装。 |
| `enderio_conduit_opt` | 依赖 Ender IO；CMNH 未安装。 |
| `ae2_crafting_order_optimization` / Thunderbolt 等 AE2 优化附属 | 依赖 AE2；CMNH 未安装。 |
| `C2ME`（`mods-disabled`：c2me-neoforge 0.4.0-alpha） | AENX 自身未启用（位于 `mods-disabled`）；alpha 版且与 Noisium/Lithium/Cyanide/ModernFix 等改动区块系统的模组存在潜在冲突，稳定优先未纳入。 |
| `Flerovium` / `Sodium Extra` / `Sodium 0.8.14-beta.2` / `Reese's Sodium Options 2.2.7-beta.1` | 同样位于 AENX `mods-disabled`，整套依赖 beta 版 Sodium 0.8.14-beta.2（会替换当前 AENX 启用的稳定版 0.8.13）；AENX 未启用，故未纳入。 |
| `modelfix`（Model Gap Fix） | 修复模型缝隙的视觉修正，不提升性能。 |
| `iris` / `RyoamicLights` / `sound-physics-remastered` / `entity_model_features` / `entity_texture_features` / `Chimes` | 光影、动态光源、音效、实体外观、内容类模组，非性能优化且部分会降低帧率。 |
| `early-window` / `ScalableCatsForce` / `ChenCoremod` / `loadedmodsexporter` | 非性能优化（UI/语言库/核心库/调试导出）。 |
| `acceleratedrendering` / `dlssmc` / `sodium-extra`（已装配置残留） | AENX 仅残留旧配置文件，mods 目录中并无对应启用 jar（Sodium Extra 等实际在 `mods-disabled`，见上表）。 |

## 5. 验证记录

- 静态校验：`mods/` 共 52 个 jar（10 个原版 CMNH 模组 + 42 个新增/前置），59 个 modId；L1 缺失依赖 0，L2 版本范围不满足 0。
- 启动测试（NeoForge 21.1.268 / Java 21）：加载全部模组（含内嵌库），无 `Critical injection failure` / `MixinApplyError` / `ModLoadingCrashException`，成功进入主菜单。
- 世界测试：成功启动内置服务端（`Starting integrated minecraft server version 1.21.1`、`Time elapsed`），玩家进入世界（含 Vanillin + Flywheel 实例化渲染测试），无 crash-report。
- 已知无害日志：
  - `Method overwrite conflict for removeIf ... modernfix ... previously written by lithium`（WARN 级；ModernFix paper_chunk_patches 覆盖 Lithium 同一方法，不影响启动/运行）。
  - AsyncParticles 的 `mixinsquared-canceller` 取消条件 mixin、Placebo 的 Patreon SSL 失败、离线账号 Realms 认证失败均属正常联网/条件日志。
  - Liubai 提示 `Flywheel 1.0.6 is not supported by Liubai's adaptive limiter; the integration will safely remain inactive`：仅自适应限速集成不启用，功能安全降级。
  - `flyimpact:simple_breeding_chest` 配方解析报错（`poopsky:poopsky:poop_block` 非法物品 ID）为包内原有模组数据问题，与本次优化模组无关，可后续在 KubeJS/数据包中修正。
- 测试世界 `CMNH/saves/cmnhtest` 已删除，未留在实例中。

## 6. 复现 / 部署

```powershell
# 从本地 AENX 实例安装并校验（默认路径已写好）
powershell -ExecutionPolicy Bypass -File scripts\install-optimization-mods.ps1

# 仅校验目标实例是否与清单一致
powershell -ExecutionPolicy Bypass -File scripts\install-optimization-mods.ps1 -VerifyOnly
```

配置文件直接从仓库 `config/` 同步到实例 `D:\.minecraft\versions\CMNH\config\`，`options.txt` 从仓库根目录同步到实例根目录即可。仓库 `mods/` 的 `.pw.toml` 可直接交给 packwiz 或支持 packwiz 元数据的启动器/脚本读取；随仓库附带的 6 个 jar 放入 `mods/` 即可。

## 7. 回滚

1. 删除清单中 42 个 jar（清单见 [optimization-mods.json](optimization-mods.json)）。
2. 删除 `config/` 下对应优化配置文件（见第 3 节表格）与 `options.txt` 中的优化项。
3. 若之前未安装，恢复 `options.txt` 仅保留 `lang:zh_cn`。

## 8. 使用建议

- 进入游戏后按显示器刷新率调整 `options.txt` 的 `maxFps` 与 `liubai-client.toml` 的 `targetFps`。
- 首次进服或开新档可执行 `/chunky start` 预生成区块；卡顿排查用 `/spark profiler`。
- 若后续加入 Create：再补 `createbetterfps` 与 `stellarcreateoptimization`；加入 FTB Quests 补 `FTBQuestsOptimizer`；加入 Pipez 补 `pipez_optimizer`。
- 若想进一步尝试 AENX `mods-disabled` 中的 `C2ME` / `Flerovium` + `Sodium Extra` + beta Sodium 组合，建议先在副本实例做完整世界生成/长时运行测试后再启用。
