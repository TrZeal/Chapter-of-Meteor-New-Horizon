# CurseForge 打包与提交

本仓库沿用与 [All the Mons](https://github.com/AllTheMods/All-the-Mons) 相同的源目录组织：`config/`、`kubejs/` 等直接放在仓库根目录。CurseForge 提交包由脚本生成，不使用仓库根目录以外的运行时文件。

## 提交包结构

```text
Chapter-of-Meteor-New-Horizon-0.0.0.zip
├─ manifest.json
└─ overrides/
   ├─ config/
   ├─ kubejs/
   ├─ defaultconfigs/       （非空时）
   ├─ local/                （非空时）
   ├─ resourcepacks/        （非空时）
   ├─ options.txt
   └─ mods/                 （仅非 CurseForge 第三方模组）
```

这与 All the Mons CurseForge 发布包的结构一致：ZIP 根目录只有 `manifest.json` 和 `overrides/`，`manifest.json` 指向已有的 CurseForge 项目/文件，配置文件放在 `overrides/` 下。当前标准不需要 `modlist.html`。

## manifest.json

- Minecraft：`1.21.1`
- 加载器：`neoforge-21.1.268`
- 名称：`星之篇章：新视野`
- 版本：`0.0.0`
- 作者：`TrZeal`
- `files`：**68** 个基础 CurseForge 文件条目（全部 `required: true`、`isLocked: false`，projectID/fileID 均唯一）
- `overrides`：`overrides`
- `recommendedRam`：`8192`

当前清单已收录 ChestLie、Evil Seagull、Sacrifice、WhatVersioning、YourEnder 及其中四个模组所需的 Duplicationless。DungeonConfig 和 KubeJS 的本地 JAR 已与 CurseForge 文件逐字节核对，离线构建也走清单下载。最终条目取决于构建时的文件匹配结果。

新增的 **True Darkness Biomes**（`darkness-1.2.1.jar`，True Darkness / 真实黑暗的 1.21.1 NeoForge 分支，modId `darkness`）在 CurseForge manifest 中使用 `projectID 1120802 / fileID 5837265`。

新增的 **GregTech CEu Modern 7.0.2** 及必需前置 **LDLib 1.0.35.a**、**Configuration 3.1.1** 也同时加入 Modrinth 元数据和 CurseForge manifest（项目/文件 ID 分别为 `890405/6792853`、`626676/6260254`、`444699/6779573`）。由于整合包使用 KubeJS 2101.7.x，还加入了 CurseForge 上的兼容层 **GregLink 0.1.0**（`1618662/8476337`，MIT）。GTM 电压锻造模板由 `kubejs/startup_scripts`、`kubejs/server_scripts` 与 `kubejs/assets/cmnh` 提供，随 `overrides/kubejs` 打进 ZIP，详见 [voltage-smithing-templates.md](voltage-smithing-templates.md)。

新增的自研整活模组 **翔（Xiang）1.0.0** 作为第三方模组放入 `overrides/mods/xiang-1.0.0.jar`；它的依赖 **AE2 19.2.17**、**GuideME 21.1.17** 与 **JEI 19.51.0.418** 通过 manifest 下载，项目/文件 ID 分别为 `223794/7027323`、`1173950/8420861`、`238222/8792638`。玩法与安全警告见 [xiang-mod.md](xiang-mod.md)。

部分模组在 CurseForge 与 Modrinth 上的官方文件名不同（例如 AsyncParticles、ModernFix、Noisium、Kaleidoscope Cookery、MMCR、Reese's Sodium Options），manifest 使用的是 CurseForge 上对应版本的 fileID，版本号与仓库 `.pw.toml` 一致。

## 非 CurseForge 第三方模组

CurseForge 要求项目简介中列出未托管在 CurseForge 的模组并署名作者。以下 7 个 jar 在离线构建时放进 `overrides/mods/`：

| 文件名 | 模组 | 作者 | 许可证 | 来源 / 原因 |
|---|---|---|---|---|
| `SmoothBoot-NeoForge+1.21-1.0.0.jar` | Smooth Boot | 5opka_Slay_Pobeda | MIT | Modrinth `smooth-boot`；CurseForge 项目仅发布 1.21.10+ 构建 |
| `conditional-mixin-neoforge-0.6.5.jar` | Conditional Mixin | Fallen_Breath | LGPL-3.0-only | GitHub `Fallen-Breath/conditional-mixin`；无对应 CurseForge 文件 |
| `f3_mixin-1.0.0+1.21.1.jar` | F3 Mixin | CMNH | MIT | 仓库自有客户端模组；未在公开平台发布 |
| `flyimpact-0.0.2-preview+NeoForge1.21.1.jar` | PoopSky: Flyimpact | Clockcycas | MIT | PoopSky 附属；无 CurseForge 项目 |
| `flywheel-neoforge-1.21.1-1.0.6.jar` | Flywheel | Jozufozu, PepperCode1 | MIT | GitHub `Engine-Room/Flywheel`；CurseForge 仅有旧版 Legacy 项目 |
| `mekanismpoop-1.0.0.jar` | Mekanism Poop | BLSDLSR | MIT | GitHub `BLSDLSR/Mekanism-Poop`；无 CurseForge 文件 |
| `xiang-1.0.0.jar` | 翔（Xiang） | dfzhb | MIT | 自研整活 JEI 模组；未在 CurseForge 发布，工作区源码构建 |

可直接粘贴到 CurseForge 项目简介中的披露文本：

```text
非 CurseForge 模组：
- Smooth Boot — 作者 5opka_Slay_Pobeda（MIT）
- Conditional Mixin — 作者 Fallen_Breath（LGPL-3.0-only）
- F3 Mixin — 作者 CMNH（MIT）
- PoopSky: Flyimpact — 作者 Clockcycas（MIT）
- Flywheel — 作者 Jozufozu, PepperCode1（MIT）
- Mekanism Poop — 作者 BLSDLSR（MIT）
- 翔（Xiang） — 作者 dfzhb（MIT）
```

## 构建

需要 Python 3.11+（仅使用标准库）：

```powershell
python scripts/build_curseforge_pack.py
```

产物默认位于 `dist/Chapter-of-Meteor-New-Horizon-0.0.0.zip`。脚本会：

1. 校验 `manifest.json` 的格式、Minecraft/NeoForge 版本、`files` 条目唯一性；
2. 把 `config/`、`defaultconfigs/`、`kubejs/`、`local/`、`resourcepacks/`、`options.txt` 放进 `overrides/`（跳过 `.gitkeep`）；
3. 扫描 `mods/` 顶层的 JAR，按哈希核对已有映射和 packwiz 的 CurseForge 元数据。
4. 已匹配的文件在生成的清单中按项目去重，文件 ID 冲突会停止构建。其余文件写入 `overrides/mods/`。

Actions 自动在临时目录对副本运行 `packwiz curseforge detect`，向 CurseForge 发送文件指纹。查询超时或工具不可用时使用离线映射，未确认的文件会内置。请按实际内置列表核对分发许可和署名。可在安装 packwiz 后运行 `python scripts/validate_modpack.py --packwiz packwiz` 复现在线构建。新增的 JAR 无需维护文件名列表，依赖仍需自行一并提供。

## 校验记录（2026-12-17）

- `manifest.json`：62 个 projectID/fileID 对全部唯一；62 个文件条目都通过 CFWidget 的项目数据核对，只有 Noisium 例外：其 CurseForge 项目已归档，CFWidget 不再返回文件列表，fileID `5650508` 通过该 2.3.0 NeoForge 文件在 CurseMaven/packwiz 元数据中的记录核对。
- 仓库 `mods/` 中 9 个 jar 全部完成分类：7 个进 overrides，2 个（DungeonConfig、KubeJS）由 manifest 的官方 CurseForge 文件提供。
- 生成的 ZIP 已检查：根目录只有 `manifest.json` 和 `overrides/`，不包含 `docs/`、`server/`、`scripts/`、`.pw.toml` 等仓库文件。
- 客户端加载验证（测试环境为 NeoForge 21.1.250）：KubeJS 启动脚本与服务端脚本均为 `0 errors / 0 warnings`，新增的 16 个电压模板配方 `0 failed`。GTM 7.0.2 的专用服务器启动存在上游已知缺陷，详见 [voltage-smithing-templates.md](voltage-smithing-templates.md#专用服务器限制)。

## 提交到 CurseForge 前

在 CurseForge 项目后台创建项目并上传生成的 ZIP；网站还要求独立上传 400×400 以上的项目 Logo，并提供说明整合包用途和特色的简介。上面的七项第三方模组清单也属于提交信息。第三方模组能否通过审核取决于 CurseForge 的第三方模组政策；仓库侧已经准备好它们各自的许可证与作者信息。
