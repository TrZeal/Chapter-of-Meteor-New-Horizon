# 翔（Xiang）1.0.0

本整合包包含自研整活 JEI 模组 **翔（Xiang）**，来源为 [Ky1l0N/xiang-mod](https://github.com/Ky1l0N/xiang-mod)：

- 随仓库附带：[mods/xiang-1.0.0.jar](../mods/xiang-1.0.0.jar)（14,173 字节）
- 模组 ID：`xiang`
- 版本：`1.0.0`
- 作者：`dfzhb`
- 许可证：MIT
- 文件 SHA-256：`98660d25afc3e59918015355b10b28963f1f3bc9fcd9652522dc2842b218db90`

## 依赖

| 依赖 | 本包版本 | 说明 |
|---|---|---|
| Applied Energistics 2（`ae2`） | `19.2.17` | 必需，`mods/ae2.pw.toml` |
| GuideME（`guideme`） | `21.1.17` | AE2 的必需依赖，`mods/guideme.pw.toml` |
| JEI（`jei`） | `19.51.0.418` | 客户端必需（JEI 读取页面）；`mods/jei.pw.toml` |

## 玩法

本模组是一个搞笑向 JEI 模组，不提供真正的“创造ME元件”获取方式。在 JEI 中查看 AE2 的创造ME元件（`ae2:creative_storage_cell`）获取方式时，会显示一张仿参考图的定制页面；按页面提示在聊天框发送**完整消息** `我是萝莉控` 时，玩家会得到一颗命名为“翔”的可可豆，并受到一次 19 点的自定义魔法闪电伤害。

这个伤害使用 `xiang:retribution_lightning`，会穿透护甲、盾牌、保护附魔、抗性提升、无敌帧、创造模式无敌、出生保护和不死图腾。也就是说，它不只是普通的整蛊提示：**哪怕在创造模式或开启了无敌效果，也可能受到伤害/死亡**。每条完整的触发消息都会再次触发；请只在允许整活的存档或服务器使用，不要在未经同意的公共服务器使用。

## 验证说明

模组上游的 [验证记录](https://github.com/Ky1l0N/xiang-mod/blob/main/docs/verification.md) 记录了在 NeoForge 21.1.248、AE2 19.2.17、GuideME 21.1.17、JEI 19.51.0.418 下的端到端测试：触发后恰好获得 1 颗“翔”可可豆，生命值从 20.0 降到 1.0，伤害来源为 `xiang:retribution_lightning`；非完整触发消息不生效；JEI 页面可打开。本整合包接入的是同一份 1.0.0 发布 jar 和依赖版本；接入本轮未重新跑整包内的聊天/JEI 交互测试。
