# Chapter of Meteor New Horizon

[![Build modpack](https://github.com/TrZeal/Chapter-of-Meteor-New-Horizon/actions/workflows/build-modpack.yml/badge.svg?branch=main)](https://github.com/TrZeal/Chapter-of-Meteor-New-Horizon/actions/workflows/build-modpack.yml)

> [!NOTE]
> 整合包制作详见：[！贡！献！.md](CONTRIBUTING.md)

*一款致力于纪念[万机星穹](https://www.bilibili.com/video/BV1hPfiBYE81/?vd_source=59f56b902741a19978c9eba11edef359)整合包的[高质量](https://www.bilibili.com/video/BV1Cf421q7mg/?spm_id_from=333.337.search-card.all.click&vd_source=59f56b902741a19978c9eba11edef359)科技包 目标是超越[给他娘化](https://gtnh.huijiwiki.com/wiki/%E9%A6%96%E9%A1%B5)*

本整合包基于1.21.1 [新](https://baike.baidu.com/item/NEO/23406326?fromModule=lemma_search-box)[锻造](https://baike.baidu.com/item/%E9%82%93%E6%9D%B0/54473566?fromtitle=Forge&fromid=61738423#viewPageContent)版本制作，并在本仓库公布其脚本以及模组文件,**本仓库以 [包巫师](https://www.mcmod.cn/class/28146.html) 元数据（`模组/*.配我.汤姆乐`）记录模组来源与版本（魔豆瑞驰 / 诅咒铁砧），仅对无法从公开平台获取或维护者要求固定的模组附带 杰尔 文件**

## 前言
### 为什么我们会制作它
由于前作者[秋寂](https://space.bilibili.com/600020285?spm_id_from=333.337.search-card.all.click)酷爱食用廉价[溜溜梅](https://baike.baidu.com/item/%E6%B3%95%E5%AD%A6%E7%A1%95%E5%A3%AB/2788902?fromtitle=llm&fromid=10842341)，在赛博[舍曲林](https://baike.baidu.com/item/%E8%88%8D%E6%9B%B2%E6%9E%97/9637416?fromModule=disambiguation)、[利他林](https://baike.baidu.com/item/%E5%93%8C%E9%86%8B%E7%94%B2%E9%85%AF%E7%BC%93%E9%87%8A%E7%89%87?fromtitle=%E5%88%A9%E4%BB%96%E6%9E%97&fromid=7799103&fromModule=lemma_search-box)和[多奈哌齐](https://baike.baidu.com/item/%E5%A4%9A%E5%A5%88%E5%93%8C%E9%BD%90?fromModule=lemma_search-box)问世之前过量使用[xQc式编程](https://www.bilibili.com/video/BV1fWU3zKEoK/?spm_id_from=333.337.search-card.all.click&vd_source=59f56b902741a19978c9eba11edef359),导致做出来的整合包热衷于表现自己对于[工具调用的主观能动性](https://baike.baidu.com/item/3A%E6%B8%B8%E6%88%8F?fromModule=lemma_search-box)和[惊人的注意力](https://wiki.ottohub.cn/%E6%A3%8D%E6%AF%8D)，以及某种近乎狂热的残障人士关怀。不过[可惜](https://music.163.com/#/song?id=333750)的是，由于邪恶的up主[晌明](https://space.bilibili.com/494382450?spm_id_from=333.788.0.0)虚空指出它[圈钱](https://zhuanlan.zhihu.com/p/472391738)的罪名，秋寂只能带着它[依法所得](https://ailegal.baidu.com/?fr=seo_qadetail_bing&template=business&articleType=qadetail&articleId=ec2b0b413677ad250930)的800余元，十分[不甘](https://baike.baidu.com/item/%E6%80%A7%E9%AB%98%E6%BD%AE?fromModule=lemma_search-box)地删[库跑](https://pao.qq.com/main.shtml)路。
但是，由于遗留了太多万机星穹的[真爱粉](https://baike.baidu.com/item/%E4%B8%B2%E5%AD%90/2410737)，那些不舍得这[个优](https://baike.baidu.com/item/%E8%91%9B%E4%BC%98?fromModule=lemma_search-box)秀整合包就此[落幕](https://www.mcmod.cn/modpack/1133.html)的人，这个故事并没有就此[完结](https://www.bilibili.com/video/BV1hPfiBYE81/?vd_source=59f56b902741a19978c9eba11edef359)。TrZeal召集了[前万机星穹SVIP+工会](https://baike.baidu.com/item/EDG%E7%94%B5%E5%AD%90%E7%AB%9E%E6%8A%80%E4%BF%B1%E4%B9%90%E9%83%A8/18714812?fromtitle=EDG&fromid=15092333)成员，投身于这个新整合包《新视野》的[制作](https://baike.baidu.com/item/%E8%B5%A4%E7%9F%B3?fromModule=lemma_search-box)。于是，它出现了。


## Packwiz 打包

本仓库采用标准 **packwiz** 结构（`pack.toml`、`index.toml`、`.packwizignore` 与 `mods/*.pw.toml`），同时支持导出 **Modrinth（`.mrpack`）** 和 **CurseForge（`.zip`）** 客户端包。服务端配置保留在 `server/` 目录中，不会被打入客户端包。

本地可直接运行：

```bash
packwiz refresh
packwiz modrinth export --restrictDomains=false -o dist/Chapter-of-Meteor-New-Horizon.mrpack
packwiz curseforge export -o dist/Chapter-of-Meteor-New-Horizon.zip
```

或通过仓库脚本一次性校验并双格式打包（输出至 `dist/`）：

```bash
python -m unittest discover -s scripts -p test_modpack.py -b
python scripts/validate_modpack.py --packwiz packwiz
```

## 流程

### 下载与验证

在 [释放](https://github.com/TrZeal/Chapter-of-Meteor-New-Horizon/releases) 下载同一版本的 `篇章-由-流星-新-眼界-<版本>.拉链` 和 `.拉链.杀256`。选择带版本号的客户端包，跳过 [全球最大同性恋交友网站](github.com) 自动附带的源码压缩包。导入 诅咒铁砧 时仍需联网下载清单中的模组。

测试包在 [行动 → 建造 模组包](https://github.com/TrZeal/Chapter-of-Meteor-New-Horizon/actions/workflows/build-modpack.yml) 的运行详情页，保留 14 天。下载 `诅咒铁砧-客户-*` 后先解开外层压缩包，再校验里面的 客户端.拉链。以正式版 `1.2.3` 为例，在两个文件所在目录运行 [力量壳](https://learn.microsoft.com/zh-cn/powershell/) 命令。

```力量壳
$zip = 'Chapter-of-Meteor-New-Horizon-1.2.3.zip'
$expected = (Get-Content -LiteralPath "$zip.sha256" -Raw).Split(' ')[0]
if ((Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash -ne $expected) { throw '校验失败，请重新下载' }
```

### 构建与发布

任意分支推送和 [PR](https://pr.sujiee.cn/?qhclickid=3a5cd0e7242d7ab6) 都会构建并校验客户端包。同一分支或 [PR](https://pr.sujiee.cn/?qhclickid=3a5cd0e7242d7ab6) 的新提交会取消旧构建。只改 `文档/`、`网址/`、妈的 或 `协议` 时跳过，混合提交照常运行。测试包采用源清单版本。使用 [蟒蛇](https://baike.baidu.com/item/%E7%BC%85%E7%94%B8%E8%9F%92/282125?fromtitle=%E8%9F%92%E8%9B%87&fromid=455189) 3.12 可在仓库根目录复现检查，产物写入 `分发/`。

```力量壳
python -m unittest discover -s scripts -p test_modpack.py -b
python scripts/validate_modpack.py
```

**推送版本 标签 会自动发布。** 确认当前提交是发版目标后，选择一个未使用的版本号。以下命令会直接发布正式版。

```力量壳
git tag -a v1.2.3 -m "1.2.3"
git push origin refs/tags/v1.2.3
```

- 使用 [神烦](https://semver.org/lang/zh-CN/)，可省略前导小写 [v](https://baike.baidu.com/item/v/24492145?fromModule=lemma_sense-layer#viewPageContent)。例如 `v1.2.3-rc.1`、`v1.2.3-beta.1` 会标为预发布，单独的构建元数据（如 `1.2.3+建造.7`）不改变正式版状态。工作流仅在临时清单里去掉前导 `v`，保留完整版本后缀。
- 标签 指向的提交即使只改文档也会发布。删除 Tag、推送 `最新`、`v1.2` 或 `v01.2.3` 等无效版本不会打包或发版。
- 手动运行时，在 **跑 工作流** 选择引用。留空 `释放_标签` 仅测试所选引用，即使选中 标签 也不会发布。重发时建议从 `主要` 运行，填入已存在的完整 标签 名。工作流按该 标签 的提交构建，发布前再次核对提交和摘要。标签 无效、不存在或已移动时会失败，不会创建新 标签。
- 同一 标签 的发布依次执行，重发会覆盖同名 拉链 和校验文件。请把手写更新日志放在 `<!-- 村民娘化:建造:开始 -->` 与 `<!-- 村民娘化:建造:结束 -->` 标记区域之外。该区域自动记录版本、提交、字节数和 [SHA](https://www.sanguosha.com/)-256。

### 新增模组与排查失败

把新的 杰尔 放进 `模组/` 顶层并提交即可。行动们 会用 包巫师 查询 诅咒铁砧 指纹，再比对文件哈希。确认匹配的文件由 诅咒铁砧 下载，其余 加尔 随包提供。工作流只修改 拉链 里的清单。离线打包使用本地映射，已安装 包巫师 时可运行 `蟒蛇 脚本/校验_模组包.蟒 --包巫师 包巫师` 开启同样的查询。

如果日志提示指纹查询失败，检查内置文件列表并在网络恢复后重跑。同一项目有不同文件 ID 时构建会停止，请核对 `模组们/` 和 `表现.杰森`，避免重复安装。仅有 魔豆润驰 元数据且没有本地 加尔 的项目仍需人工核对跨平台映射。详见 [打包说明](docs/curseforge.md)。

发布失败时检查 标签 指向、自动说明标记、仓库 行动们 写权限及 释放 是否允许修改。

## 魔改

- **[v0.2.0 整合包更新记录](docs/整合包更新记录.md)**：204 模组（197 份 `.pw.toml` + 7 个内置 JAR；`ArcaneGrid` 由 `CMNHcore-0.19.10.jar` 通过 NeoForge Jar-in-Jar 内嵌 `arcanegrid-1.0.1.jar`〔声明版本 `1.0.0`〕，不设外部 `.pw.toml`）标准 packwiz 双格式打包（`.mrpack` + CurseForge `.zip`），自研 `CMNHcore 0.19.10`；移除 Modern Industrialization 与旧末地收集模组，以「2222 七阶汇流」重构工业主线并新增 14 个模组；实装 **11.2 / 11.3 R7 维度飞升基站与裂隙系统**（`cmnh:dimensional_ascension_station`，内台 `17×6×34` / `879` 实体格 → 完整体 `45×18×48` / `3,367` 实体格两阶段原地扩建，支持 `mbd2:mbd_gadgets` 创造首击建内台并补齐三类能量仓、二击扩建完整体与全范围保护预检，支持 16 种白名单能量仓含 4 阶星穹输入总成与中文状态提示；15 秒撕裂开启、常开维持、20 秒缓冲失稳、5 秒平稳缝合与 1 秒急坍缩、裸触黑面致命及低阶强闯二次确认；末地门无尽虚空裂隙底面 + 7 张 `16×16` 极简像素空间贴图 + 5 颗 3D 自转方块星球〔裂隙窗口 12 格深空视差投影、72 列零外溢裁切、`RENDERTYPE_BEACON_BEAM_SHADER` 贴面平滑渐隐与跨阶段连续动画时钟〕；7 枚 `16×256` 动态 `cmnh:eye_*` 维度之眼与专属特效、前坛 8 基座无序多重集匹配与制眼/航线双 JEI 分类同料合槽计数及玩家文案净化；新增 4 阶魔法力场护盾 `kubejs:magic_field_shield_1..4` 并改口 5 条火箭合成配方）；完成 10.4 全包 16 座多方块美学与动效重构及 **方案 A 8 座多方块实用产线扩充**（11 座新机含 `W2/D2` 巨构升格与原生 MBD2 JEI 配方分类页〔共 69 条运行时加工与同源展示配方，其中 8 座单配方多方块由 8 条扩充至 53 条（新增 +45 条：T1 8 / D2 7 / L5 6 / W2 7 / W4 6 / L2 6 / M3 7 / G1 6），均以留样母版/星球维度严防跳阶与刷物循环；`CMNHcore 0.19.10` 同步修复 `L2` 五星多维度空载/维度不符精确判定与 `W4` 未授权普通三能产线缺电/输出满状态优先诊断；全部 13 类新多方块 JEI 流体槽锁定 `18×18` 与防溢出/防重叠排版〕+ `K1/N1` + `H1/H2/H3` 方形满耕地 `25/49/81` 温室〔统一 30 秒 `600t` 周期与精华产量翻倍〕与 `81` 格左右双栏防溢屏种植仓〔含右栏内嵌防越界 IO 抽屉与 `164×24` 双行状态栏保护〕+ 96 张六面主控伪装贴图与 16 套 5 像素 `5/15` 局部自发光 + 11 座统一客户端旋转方芯/机械动效 BER + 旧档方阵无损迁移与安全守恒；星穹双祭坛、双奶龙、奶豆与 `GreenhouseCropRenderer` 保持不变），航天方案 B「两次汇流」、四相星砂、7 类新增模组基础矿物全量矿辞统一、13 种新增神秘农业基础矿物种子与 22 种原生兼容金属/合金作物显式启用、26 项自制物品外观升级与文案对齐、奶豆中央无尽催化剂专槽与普通盘 253 分阶 / 128 禁学、`W4FtbBridge` 团队首产归属（`05.20 / 06.12`）、双奶龙动态 FE 供电与付费快照授权、戴森球 5% 里程碑仅列入「研究生」章节考核；08 方案 123 条超模机器配方收紧与 2 项安全修补（精确移除 `avaritia:eio_creative_power`、全链路禁用 `industrialforegoing:infinity_nuke`）；空中厕所红苍蝇方案 A（熔岩转化 + 繁殖箱辣椒兜底 + 中文 JEI / Patchouli 覆盖）；`config/fml.toml` 设置 `maxThreads = 1` 与 `earlyWindowControl = false` 防并行构造死锁与早期窗口卡死；FTB Quests 09 + Wave 2 全 33 章 / 817 任务 0 交叉防重叠排版整理（含 `31_space_and_dyson.snbt` 产线文案同步，`05_grad_infinity` 图标换为 `avaritia:neutron_ingot`）与全量 204 模组 31 命名空间简中汉化补全（新增 1,373 条 + 更新 4 条词条，覆盖 TFMG、Goety×Apotheosis、L2 Weaponry、Actually Additions 等）；`G3` 舰坞与 10 张候选设计图未纳入 v0.2.0，亦不宣称已完成真人联机通关或客户端实机 GUI / 渲染实屏验收。
- **[v0.1.5 整合包更新记录](docs/整合包更新记录.md)**：192 模组标准 packwiz 双格式打包（`.mrpack` + CurseForge `.zip`），自研三合一 `CMNHcore 0.12.3`、星穹秘境竞技场重构与秘境自动化、武器直镶整套莱特兰古遗物、背倍加锻造模板、神化 + 三大秘术（灵灾/诡厄/铁魔法）+ 莱特兰/灾变/洞穴/YUNG 遗迹接入与深度平衡修复、FTB Quests 扩容至 27 章 730 任务与全量汉化补齐。
- **[v0.1.0 整合包更新记录](docs/整合包更新记录.md)**：160 模组全量对齐，自研 `CurvyMagic 1.2.21` + `CMNHcore 0.11.3` + MBD2 多方块体系全面取代 MMCR（小/中/大型星穹温室 1:1 种植仓与逐格指数结算、四阶五合一星穹输入总成、星穹双祭坛、双奶龙与奶豆三巨构）、星隙裂口与万机星穹双光幕传送门及原生 JEI 页、机械动力/通用机械/神秘学/血魔法与全部附属深度联动（2.4× 绯红命血秘药产魔、无尽 33 件纯轮廓装备链）、FTB Quests 21 章 488 任务全覆盖与定制像素风星门主界面。
- **[v0.0.4 整合包更新记录](docs/整合包更新记录.md)**：MMCR 多方块「小型星穹温室」（1–6 阶耕土结构识别与阶位限制、运行亮铜灯/氧化停机维护）、神秘农业全家桶接入、去除通用机械全家桶并强化 Oritech 为发电主力、融合 `0.0.3 fall` 模组与性能优化清理、FTB Quests 11 章 227 任务阶段制重构、权能卡三阶工作台与通用创造单元无尽配方、背包×MI×强化箱联动、灾变 BOSS 100% 掉唱片与动态闪电外星唱片。
- **[FTB Quests 任务书实装说明](docs/FTBQuests任务书实装说明.md)**：按游戏阶段推进的 11 章 227 任务与排版说明（`CMNHcore 0.10.15` 提供四个隐藏见证进度）。

## 理念

## 协议
### 本项目遵循[MIT开源协议](https://mit-license.org/)
这是[哈勃体积](https://baike.baidu.com/item/%E5%93%88%E5%8B%83%E4%BD%93%E7%A7%AF?fromtitle=%E5%8F%AF%E8%A7%82%E6%B5%8B%E5%AE%87%E5%AE%99&fromid=2948682&fromModule=lemma_search-box)内最为宽松的开[源](ys.mihoyo.com)协议，这意味着你可以：
  1. 随便拿走这个包体去玩
  2. 把这个包体任意分发给任何人
  3. 对这个包体进行你想要的修改并再分发
  4. 标注你的署名并拿去[出售](https://www.goofish.com/search)
  5. 用AI生成一段宣传片并租一个7天退款的服务器开始圈钱
  6. 开一个[QQ群](https://baike.baidu.com/item/%E7%8C%AA%E5%9C%88/8565728)分享此包并声明自己是作者开展商业服活动
  7. 抹除其他开发者和AI的功劳并声明自己的[技术力](https://maimaimoe.cn/region)
---

但是，如果有机会，我们还是希望您尽量可以
  1. 再分发时声明[原作者](https://wiki.ottohub.cn/%E6%A3%8D%E6%AF%8D)
  2. 宣传时标注来[源](ys.mihoyo.com)
  3. 不要对外[虚张](https://baike.baidu.com/item/%E7%B2%BE%E7%A5%9E%E7%A9%BA%E8%99%9A%E7%97%87/5445599?fromModule=search-result_lemma)自己或者任何人的[学历](https://www.toutiao.com/article/7662970329924600356/)，更不要要求查询[学信网](https://www.chsi.com.cn/)信息
  4. 不要在他人QQ空间底下[调情](https://baike.baidu.com/item/%E7%BD%91%E7%BB%9C%E6%9A%B4%E5%8A%9B/4707152)
  5. 不要辱骂或者以任何形式攻击[原](ys.mihoyo.com)作者(秋寂)和我们
  6. 不要因为圈不到米而[急眼](https://baike.baidu.com/item/%E8%87%AA%E5%8F%91%E6%80%A7%E7%9F%A5%E8%A7%89%E7%BB%8F%E7%BB%9C%E5%8F%8D%E5%BA%94?fromtitle=%E9%A2%85%E5%86%85%E9%AB%98%E6%BD%AE&fromid=62106611&fromModule=lemma_search-box)
  7. 不要超时空出警
---
致谢名单：
  1. [秋寂_antu](https://space.bilibili.com/600020285?spm_id_from=333.337.0.0) 前作者
  2. [孙笑川258](https://space.bilibili.com/402574397?spm_id_from=333.337.0.0) 前参谋
  3. [永雏塔菲](https://space.bilibili.com/1265680561?spm_id_from=333.337.0.0) 开源了部分前作者的想法
