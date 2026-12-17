# 低评分模组与本地冒烟测试

> 记录日期：2026-12-17

## 选取标准

- 以 [MC百科](https://www.mcmod.cn/) 模组详情页左侧显示的“评分”（页面元素 `.star .block-left .up`）为准；本次选取时，这三款模组均为最低评分档 **0.0（无人问津）**。
- 限制为 Minecraft 1.21.1、NeoForge 加载器，并在 Modrinth 上有公开的对应版本文件。
- 三款模组均通过 Modrinth `.pw.toml` 元数据引入（未随仓库附带 jar），下载文件的 SHA-512 与元数据一致。

## 新增模组

| 模组 | MC百科页面 | 选取时评分 | 页面投票 | Modrinth 版本 | 仓库文件 |
|---|---|---|---|---|---|
| Giant Spawn（巨人自然生成） | [class/8354](https://www.mcmod.cn/class/8354.html) | 0.0（无人问津） | 红票 5（100%）/ 黑票 0（0%） | `1.21.1-5.6-fabric+forge+neo` | `mods/giantspawn.pw.toml` |
| [MLM]高速企鹅 (Moves Like Mafuyu) | [class/19258](https://www.mcmod.cn/class/19258.html) | 0.0（无人问津） | 红票 7（100%）/ 黑票 0（0%） | `1.2.0fix` | `mods/moveslikemafuyu.pw.toml` |
| [RTD]更真实的用餐 (Realistic Dining) | [class/26005](https://www.mcmod.cn/class/26005.html) | 0.0（无人问津） | 红票 4（100%）/ 黑票 0（0%） | `2.4.2` | `mods/realisticdining.pw.toml` |

## 为它们补上的必需前置

这些前置本身不是低评分模组，只因为新增模组需要而加入：

| 前置 | 版本 | 被谁需要 | 仓库文件 |
|---|---|---|---|
| Collective | `1.21.1-9.1-fabric+forge+neo` | Giant Spawn（声明需要 `[8.59,)`） | `mods/collective.pw.toml` |
| Architectury API | `13.0.12+neoforge` | Realistic Dining | `mods/architectury.pw.toml` |
| GeckoLib | `4.9.6` | Realistic Dining（Modrinth 版本依赖） | `mods/geckolib.pw.toml` |
| Kaleidoscope Cookery | `1.7.0-neoforge+mc1.21.1` | Realistic Dining（Modrinth 版本依赖） | `mods/kaleidoscope_cookery.pw.toml` |

Moves Like Mafuyu 没有必需前置；其可选联动 `smartkeyprompts` / `tacz` 未加入。

## 本地冒烟测试

### 环境与方式

- Windows；隔离的 PrismLauncher 12.0.0 根目录（工作区内的临时目录，没有改动现有启动器实例或存档）。
- Java 21.0.7（`java-runtime-delta`）；Minecraft 1.21.1；NeoForge 21.1.268。
- 按仓库 `mods/*.pw.toml` 解析并下载全部 53 个模组，逐个校验 SHA-512；加上仓库附带的 7 个 jar（含上游测试期间新增的 `f3_mixin-1.0.0+1.21.1.jar`），共 **60 个模组**。
- 复制仓库的 `config/`、`defaultconfigs/`、`kubejs/`、`resourcepacks/` 与 `options.txt` 到测试实例。
- 先用 NeoForge 21.1.268 官方安装器的离线模式生成客户端版本文件，再用 Java 21 以 `cpw.mods.bootstraplauncher.BootstrapLauncher` 和 `forgeclient` 目标启动。

### 结果

- **客户端启动成功**：主菜单加载完成，ModernFix 记录本次启动约 24.2 秒；未生成 crash-report。
- **新增模组全部被 FML 扫描到**：日志中均出现 `Found mod file`，包括 `architectury-13.0.12-neoforge.jar`、`collective-1.21.1-9.1.jar`、`geckolib-neoforge-1.21.1-4.9.6.jar`、`giantspawn-1.21.1-5.6.jar`、`kaleidoscopecookery-1.7.0-neoforge+mc1.21.1.jar`、`moveslikemafuyu-neoforge-1.21.1-1.2.0.jar`、`realisticdining-2.4.2-neoforge-1.21.1.jar`。
- **进入单人世界成功**：日志出现 `Preparing start region for dimension minecraft:overworld`，窗口标题为 `Minecraft NeoForge* 1.21.1 - 单人游戏`。KubeJS 服务端脚本加载结果为 `1/1 ... 0 errors and 0 warnings`。

### 本次测试发现的非致命问题

- **Realistic Dining**：日志中有约 179 条与它相关的 WARN/ERROR，主要为其自身缺少模型文件（`realisticdining:item/napa_cabbage_stage_10` 至 `..._37` 等）、缺失纹理，以及配方 `realisticdining:cooked_apple` 引用未注册物品导致解析失败。游戏仍可启动并进入世界；这些是该模组 jar 自带数据的问题，不是本次打包错误。
- **Kaleidoscope Cookery**（Realistic Dining 的前置）：载入标签时报告缺少 Quark 联动的可选物品（`kaleidoscope_cookery:kalc/quark/...`），属于未安装 Quark 时的非致命标签告警。
- 测试世界复用了本地另一实例的存档，其中带有未安装的 `mcphone` 模组数据，因此日志出现若干 `mcphone` 残留数据的预期报错；与本次新增模组无关。
- 原整合包已存在的非致命报错仍会出现在日志中（例如 `poopsky` 引用 `patchouli`、`flyimpact` 配方问题），本次未修改这些内容。

### 结论

新增模组没有阻止客户端启动或单人世界载入，未观察到崩溃。若要获得无数据告警的发布版本，建议后续替换或更新 Realistic Dining，并处理其缺失模型/配方问题。
