# Chapter of Meteor New Horizon
> [!NOTE]
> 整合包制作详见：[CONTRIBUTING.md](CONTRIBUTING.md)

*一款致力于纪念[万机星穹](https://www.bilibili.com/video/BV1hPfiBYE81/?vd_source=59f56b902741a19978c9eba11edef359)整合包的[高质量](https://www.bilibili.com/video/BV1Cf421q7mg/?spm_id_from=333.337.search-card.all.click&vd_source=59f56b902741a19978c9eba11edef359)科技包 目标是超越[GTNH](https://gtnh.huijiwiki.com/wiki/%E9%A6%96%E9%A1%B5)*

本整合包基于1.21.1 [Neo](https://baike.baidu.com/item/NEO/23406326?fromModule=lemma_search-box)[forge](https://baike.baidu.com/item/%E9%82%93%E6%9D%B0/54473566?fromtitle=Forge&fromid=61738423#viewPageContent)版本制作，并在本仓库公布其脚本以及模组文件,**本仓库以 packwiz 元数据（`mods/*.pw.toml`）记录模组来源与版本（Modrinth / CurseForge），仅对无法从公开平台获取或维护者要求固定的模组附带 jar 文件**

## 前言
### 为什么我们会制作它
由于前作者[秋寂](https://space.bilibili.com/600020285?spm_id_from=333.337.search-card.all.click)酷爱食用廉价[溜溜梅](https://baike.baidu.com/item/%E6%B3%95%E5%AD%A6%E7%A1%95%E5%A3%AB/2788902?fromtitle=llm&fromid=10842341)，在赛博[舍曲林](https://baike.baidu.com/item/%E8%88%8D%E6%9B%B2%E6%9E%97/9637416?fromModule=disambiguation)、[利他林](https://baike.baidu.com/item/%E5%93%8C%E9%86%8B%E7%94%B2%E9%85%AF%E7%BC%93%E9%87%8A%E7%89%87?fromtitle=%E5%88%A9%E4%BB%96%E6%9E%97&fromid=7799103&fromModule=lemma_search-box)和[多奈哌齐](https://baike.baidu.com/item/%E5%A4%9A%E5%A5%88%E5%93%8C%E9%BD%90?fromModule=lemma_search-box)问世之前过量使用[xQc式编程](https://www.bilibili.com/video/BV1fWU3zKEoK/?spm_id_from=333.337.search-card.all.click&vd_source=59f56b902741a19978c9eba11edef359),导致做出来的整合包热衷于表现自己对于[工具调用的主观能动性](https://baike.baidu.com/item/3A%E6%B8%B8%E6%88%8F?fromModule=lemma_search-box)和[惊人的注意力](https://wiki.ottohub.cn/%E6%A3%8D%E6%AF%8D)，以及某种近乎狂热的残障人士关怀。不过[可惜](https://music.163.com/#/song?id=333750)的是，由于邪恶的up主[晌明](https://space.bilibili.com/494382450?spm_id_from=333.788.0.0)虚空指出它[圈钱](https://zhuanlan.zhihu.com/p/472391738)的罪名，秋寂只能带着它[依法所得](https://ailegal.baidu.com/?fr=seo_qadetail_bing&template=business&articleType=qadetail&articleId=ec2b0b413677ad250930)的800余元，十分[不甘](https://baike.baidu.com/item/%E6%80%A7%E9%AB%98%E6%BD%AE?fromModule=lemma_search-box)地删库跑路。
但是，由于遗留了太多万机星穹的[真爱粉](https://baike.baidu.com/item/%E4%B8%B2%E5%AD%90/2410737)，那些不舍得这个优秀整合包就此[落幕](https://www.mcmod.cn/modpack/1133.html)的人，这个故事并没有就此[完结](https://www.bilibili.com/video/BV1hPfiBYE81/?vd_source=59f56b902741a19978c9eba11edef359)。TrZeal召集了[前万机星穹SVIP+工会](https://baike.baidu.com/item/EDG%E7%94%B5%E5%AD%90%E7%AB%9E%E6%8A%80%E4%BF%B1%E4%B9%90%E9%83%A8/18714812?fromtitle=EDG&fromid=15092333)成员，投身于这个新整合包《新视野》的[制作](https://baike.baidu.com/item/%E8%B5%A4%E7%9F%B3?fromModule=lemma_search-box)。于是，它出现了。


## 模组

2026-12-17 按 MC百科最低评分档加入的模组和本地冒烟测试记录见 [docs/low-rated-mods.md](docs/low-rated-mods.md)。

2026-12-17 新增真实黑暗模组 **True Darkness Biomes**（Minecraft 1.21.1 / NeoForge，`mods/darkness.pw.toml`）。

2026-12-17 新增 **GregTech CEu Modern 7.0.2** 及前置 **LDLib**、**Configuration**、兼容层 **GregLink**，并用 KubeJS 实现 15 个电压档位的锻造模板与“空白模板 → ULV → … → MAX”升级链，详见 [docs/voltage-smithing-templates.md](docs/voltage-smithing-templates.md)。

2026-12-17 新增自研整活模组 **翔（Xiang）1.0.0**（依赖 AE2 19.2.17、GuideME 21.1.17、JEI 19.51.0.418）；其触发方式、效果与安全警告见 [docs/xiang-mod.md](docs/xiang-mod.md)。

## CurseForge 打包

按 CurseForge 提交标准打包：`python scripts/build_curseforge_pack.py`，生成的 `dist/Chapter-of-Meteor-New-Horizon-0.0.0.zip` 只包含 `manifest.json` 和 `overrides/`。模组 ID 映射、第三方模组披露清单和校验记录见 [docs/curseforge.md](docs/curseforge.md)。

## 流程

## 魔改

## 理念

## 协议
### 本项目遵循[MIT开源协议](https://mit-license.org/)
这是[哈勃体积](https://baike.baidu.com/item/%E5%93%88%E5%8B%83%E4%BD%93%E7%A7%AF?fromtitle=%E5%8F%AF%E8%A7%82%E6%B5%8B%E5%AE%87%E5%AE%99&fromid=2948682&fromModule=lemma_search-box)内最为宽松的开源协议，这意味着你可以：
  1. 随便拿走这个包体去玩
  2. 把这个包体任意分发给任何人
  3. 对这个包体进行你想要的修改并再分发
  4. 标注你的署名并拿去[出售](https://www.goofish.com/search)
  5. 用AI生成一段宣传片并租一个7天退款的服务器开始圈钱
  6. 开一个QQ群分享此包并声明自己是作者开展商业服活动
  7. 抹除其他开发者和AI的功劳并声明自己的技术力
---

但是，如果有机会，我们还是希望您尽量可以
  1. 再分发时声明原作者
  2. 宣传时标注来源
  3. 不要对外[虚张](https://baike.baidu.com/item/%E7%B2%BE%E7%A5%9E%E7%A9%BA%E8%99%9A%E7%97%87/5445599?fromModule=search-result_lemma)自己或者任何人的[学历](https://www.toutiao.com/article/7662970329924600356/)，更不要要求查询[学信网](https://www.chsi.com.cn/)信息
  4. 不要在他人QQ空间底下[调情](https://baike.baidu.com/item/%E7%BD%91%E7%BB%9C%E6%9A%B4%E5%8A%9B/4707152)
  5. 不要辱骂或者以任何形式攻击原作者(秋寂)和我们
  6. 不要因为圈不到米而[急眼](https://baike.baidu.com/item/%E8%87%AA%E5%8F%91%E6%80%A7%E7%9F%A5%E8%A7%89%E7%BB%8F%E7%BB%9C%E5%8F%8D%E5%BA%94?fromtitle=%E9%A2%85%E5%86%85%E9%AB%98%E6%BD%AE&fromid=62106611&fromModule=lemma_search-box)
  7. 不要超时空出警
---
致谢名单：
  1. [秋寂_antu](https://space.bilibili.com/600020285?spm_id_from=333.337.0.0) 前作者
  2. [孙笑川258](https://space.bilibili.com/402574397?spm_id_from=333.337.0.0) 前参谋
  3. [永雏塔菲](https://space.bilibili.com/1265680561?spm_id_from=333.337.0.0) 开源了部分前作者的想法
