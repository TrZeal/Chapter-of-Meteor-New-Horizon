# GTM 电压锻造模板

参考《无限模板》（Infinite Template）以锻造模板推进科技线的玩法，本整合包为 **GregTech Modern（GTM）** 的每个电压等级加入了一枚可用的锻造模板，并做出“空白模板 → ULV → … → MAX”的升级链。这是独立的 KubeJS 实现，没有复制《无限模板》的脚本、数据或美术资源。

## 前置模组

| 模组 | 版本 | 作用 |
|---|---|---|
| GregTech CEu Modern（GTM，`gtceu`） | `7.0.2`（`gtceu-1.21.1-7.0.2.jar`） | 提供电压等级、机器外壳以及与电压相关的游戏内容 |
| LDLib（`ldlib`） | `1.0.35.a` | GTM 的必需前置 |
| Configuration（`configuration`） | `3.1.1` | GTM 的必需前置 |
| GregLink（`greglink`） | `0.1.0` | GTM 7.0.x 与 KubeJS 2101.7.x 之间的运行时兼容层 |

GTM、LDLib、Configuration 通过 Modrinth 元数据引入（`mods/gtceu.pw.toml`、`mods/ldlib.pw.toml`、`mods/configuration.pw.toml`）；GregLink 通过 CurseForge 元数据引入（`mods/greglink.pw.toml`，MIT，作者 SETAZ）。四者都在 CurseForge 的 `manifest.json` 中登记了对应的官方文件。

**为什么需要 GregLink：** 本整合包使用的 KubeJS `2101.7.2-build.381` 属于 2101.7.x；GTM 7.0.2 的 KubeJS 集成与这一系列存在 API 不兼容，没有兼容层时会在加载阶段报错。GregLink 是 KubeJS 2101.7.x + GTM 7.0.2 的运行时兼容层（MIT，作者 SETAZ），不修改 GTM/KubeJS 的 jar；它的发布页说明已对 GTCEu 7.0.1/7.0.2 做过启动、KubeJS 脚本加载和进入世界的测试。KubeJS 本来就在本整合包中，GTM 的加载也因此需要 GregLink。

### 客户端模型兼容补丁

GTM 7.0.2 的 `assets/gtceu/models/block/machine/template/generator_machine.json` 仍使用旧字段 `forge_data`。NeoForge 21.1.250 的模型反序列化会以 `forge_data should be replaced by neoforge_data` 拒绝该文件，并在客户端触发注册事件失败。本整合包用 KubeJS 资源包覆盖这个文件，仅把键名改为 `neoforge_data`：

`kubejs/assets/gtceu/models/block/machine/template/generator_machine.json`

该文件由 `scripts/patch_gtm_forge_data_models.py --jar <GTM jar>` 从 GTM 7.0.2 的原始资源复制并改名生成；其余 GTM 模型已经使用 `neoforge_data`。这个补丁只修正模型加载，不改变 GTM 的配方或玩法。

### 专用服务器限制

在 NeoForge 21.1.268 专用服务器上的本次加载测试中，KubeJS 启动脚本成功加载（`1/1 scripts, 0 errors and 0 warnings`），但在加入 GregLink、通过 GTM/KubeJS 的 API 兼容阶段后，GTM 7.0.2 仍在 `CommonInit.init` 中因读取客户端类 `ClientLevel` 而失败。这个专用服务器启动问题是 GTM 7.0.2 自身的已知缺陷（[GregTech-Modern issue #4379](https://github.com/GregTechCEu/GregTech-Modern/issues/4379)）；上游后来表示已修复，但截至 2026-12-17，Modrinth 和 CurseForge 上最新的 1.21.1 公开版本仍是 7.0.2。因此当前整合包以**客户端**为目标；如果要开专用服务器，需要使用包含该修复的 GTM 1.21.1 新构建（例如上游的快照版）并重新验证。

## 模板列表

GTM `7.0.2` 的 `GTValues` 共有 15 个电压档位（包含 `OpV`、`MAX`；此版本没有 `UMV`）：

| 档位 | 中文名称 | 物品 ID | 在锻造台使用的 `addition` |
|---|---|---|---|
| ULV | 超低压锻造模板 | `cmnh:ulv_smithing_template` | `gtceu:ulv_machine_hull` |
| LV | 低压锻造模板 | `cmnh:lv_smithing_template` | `gtceu:lv_machine_hull` |
| MV | 中压锻造模板 | `cmnh:mv_smithing_template` | `gtceu:mv_machine_hull` |
| HV | 高压锻造模板 | `cmnh:hv_smithing_template` | `gtceu:hv_machine_hull` |
| EV | 超高压锻造模板 | `cmnh:ev_smithing_template` | `gtceu:ev_machine_hull` |
| IV | 强导压锻造模板 | `cmnh:iv_smithing_template` | `gtceu:iv_machine_hull` |
| LuV | 剧差压锻造模板 | `cmnh:luv_smithing_template` | `gtceu:luv_machine_hull` |
| ZPM | 零点压锻造模板 | `cmnh:zpm_smithing_template` | `gtceu:zpm_machine_hull` |
| UV | 极限压锻造模板 | `cmnh:uv_smithing_template` | `gtceu:uv_machine_hull` |
| UHV | 极高压锻造模板 | `cmnh:uhv_smithing_template` | `gtceu:uhv_machine_hull` |
| UEV | 极超压锻造模板 | `cmnh:uev_smithing_template` | `gtceu:uhv_machine_hull`（替代） |
| UIV | 极巨压锻造模板 | `cmnh:uiv_smithing_template` | `gtceu:uhv_machine_hull`（替代） |
| UXV | 极顶压锻造模板 | `cmnh:uxv_smithing_template` | `gtceu:uhv_machine_hull`（替代） |
| OpV | 过载压锻造模板 | `cmnh:opv_smithing_template` | `gtceu:uhv_machine_hull`（替代） |
| MAX | 上限压锻造模板 | `cmnh:max_smithing_template` | `gtceu:uhv_machine_hull`（替代） |

此外还有一个 `cmnh:blank_voltage_template`（空白电压模板），用于整个模板链。

**关于 UEV~MAX 的替代材料：** GTM 7.0.2 默认 `highTierContent: false`，`gtceu:uev_machine_hull`、`uiv_machine_hull`、`uxv_machine_hull`、`opv_machine_hull`、`max_machine_hull` 在游戏里没有注册，所以这 5 个模板的配方使用可正常获得的 `gtceu:uhv_machine_hull` 作为添加物。模板物品本身仍然按 GTM 的 15 个电压档位命名。GTM 的高电压内容属于面向整合包作者的内容，开启它还会带出缺少配方的高电压机器；本包没有开启 `highTierContent`，不依赖这些未注册物品。

## 获取与使用

### 空白电压模板

在工作台中以十字形摆放 4 张纸和 1 个铁锭，合成 1 个空白电压模板：

```text
 P
PIP
 P
```

`P` = `minecraft:paper`，`I` = `minecraft:iron_ingot`。

### 模板升级链

```text
空白模板 → ULV → LV → MV → HV → EV → IV → LuV → ZPM → UV
→ UHV → UEV → UIV → UXV → OpV → MAX
```

除 ULV 外，每一级的锻造台配方都是：

| 锻造台槽位 | 放入物品 |
|---|---|
| 模板槽 | 上一电压等级的 `cmnh:<上一档>_smithing_template` |
| 基底槽 | `cmnh:blank_voltage_template` |
| 添加槽 | `gtceu:<当前档>_machine_hull`（UEV~MAX 见上方替代材料说明） |
| 产物 | `cmnh:<当前档>_smithing_template` |

ULV 模板的种子配方略有不同：模板槽放入原版 `minecraft:netherite_upgrade_smithing_template`，基底槽放空白电压模板，添加槽放 `gtceu:ulv_machine_hull`，产物为 `cmnh:ulv_smithing_template`。

也就是说，**每次升级都会消耗上一级模板、一个空白模板和一个机器外壳**（UEV~MAX 目前用 UHV 机器外壳），最终得到当前电压的锻造模板。`machine_hull` 是 GTM 自带的机器外壳，本整合包没有改动 GTM 的机器、工具或配方；这里的模板链只负责产出模板本身，方便整合包作者或玩家继续在 KubeJS / 数据包中把这些模板用作更高阶配方的材料。

以上配方可以在玩家有权限时用 `/give @s cmnh:ulv_smithing_template` 等命令直接测试，或在生存模式中按链条制作。所有模板都是 KubeJS `smithing_template` 类型的真实锻造模板物品，带有自己的物品贴图、中英文名称和锻造台提示文本。

## 文件

- `kubejs/startup_scripts/cmnh_voltage_templates.js`：注册空白模板与 15 个电压模板。
- `kubejs/server_scripts/cmnh_voltage_templates.js`：空白模板配方及 15 个锻造台升级配方。
- `kubejs/assets/cmnh/lang/zh_cn.json`、`en_us.json`：物品名称的本地化。
- `kubejs/assets/cmnh/textures/item/*.png`：16 个模板贴图。
- `scripts/generate_voltage_template_textures.py`：贴图的 Pillow 生成脚本，便于以后批量调整颜色或尺寸。
- `kubejs/assets/gtceu/models/block/machine/template/generator_machine.json`：GTM 模型字段的兼容性覆盖文件。
- `scripts/patch_gtm_forge_data_models.py`：生成上述模型覆盖文件的脚本。

> KubeJS 7 使用 `kubejs/startup_scripts/` 和 `kubejs/server_scripts/`（下划线）作为加载目录。仓库里原有的 `kubejs/server-scripts/example.js` 使用的是连字符目录，KubeJS 不会加载它，故保留原样。

## 测试记录（2026-12-17）

- **客户端**：使用本机已有的 NeoForge 21.1.250 测试环境（GTM 7.0.2、LDLib 1.0.35.a、Configuration 3.1.1、KubeJS 2101.7.2-build.381、Rhino 2101.2.8-build.91、Architectury 13.0.12、GregLink 0.1.0），快速进入已有测试世界。
  - KubeJS 启动脚本 `1/1`，`0 errors / 0 warnings`；资源校验 `19 files in kubejs/assets/` 通过。
  - KubeJS 服务端脚本 `1/1`，`0 errors / 0 warnings`。
  - 配方事件结果：`Added 16 recipes, removed 0 recipes, modified 0 recipes, with 0 failed recipes`（1 个空白模板配方 + 15 个电压模板配方）。
- **专用服务器**：使用 NeoForge 21.1.268 测试时，加载到 GTM 自身的 `CommonInit.init` 后因上述已知的 `ClientLevel` 缺陷失败；详见上方“专用服务器限制”。
- 以上验证覆盖了初始化、资源加载和配方注册；没有手动在锻造台中逐个合成 16 个配方，也没有在 NeoForge 21.1.268 客户端上重复测试。

## 参考

- [无限模板（Infinite Template）资源页](https://www.xyebbs.com/res-id/IT)：以锻造模板作为科技线推进核心的设计来源。
- [GregTech CEu Modern（Modrinth）](https://modrinth.com/mod/gregtechceu-modern)：GTM 7.0.2 的发布版本，本整合包使用该版本。
- [GregTech-Modern GitHub 仓库](https://github.com/GregTechCEu/GregTech-Modern)：GTM 的版本与依赖说明。
- [GregLink（CurseForge）](https://www.curseforge.com/minecraft/mc-mods/greglink)：GTM 7.0.1/7.0.2 与 KubeJS 2101.7.x 的兼容桥（MIT）。
