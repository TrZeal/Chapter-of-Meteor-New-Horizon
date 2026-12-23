"""Chapter 9: Dual Arcane Sources (Ars Nouveau Source + Botania Mana for Arcane Grid)."""

from ftbq_core import Chapter, Node


def build_ch9() -> Chapter:
    ch = Chapter(
        "ch9",
        "03_arcane_sources",
        "第三章：奥术双源",
        "ars_nouveau:source_jar",
        order_index=2,
        desc=(
            "本包的 AE2 使用 Arcane Grid 机制：原版 ME 控制器和普通线缆已禁用，"
            "奥术 ME 控制器需要「气动气压（>4.5 bar）+ 新生魔艺魔源 + 植物魔法魔力」三路同时供能。"
            "本章把魔源和魔力两条产线搭起来，并备齐魔源宝石与魔力钢。"
        ),
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch9", "dual_intro", "奥术双源概览",
            check="了解魔源与魔力的供能需求",
            icon="ars_nouveau:worn_notebook",
            deps=["ch1:steel_casing"],
            desc=(
                "拿到钢机器外壳后，可以一边推气动工艺，一边并行搭建两套魔法供能：\n\n"
                "上方路线是 &d新生魔艺（魔源 Source）&r，下方路线是 &a植物魔法（魔力 Mana）&r。"
                "两边产出的魔源宝石和魔力钢既是合成奥术 ME 控制器与线缆的原料，魔源和魔力本身也是控制器的持续燃料。"
            ),
            shape="hexagon", size=1.8, xp_reward=15,
        ),
        # ── 北线：新生魔艺（魔源 Source） ──
        Node(
            "ch9", "worn_notebook", "残破的宝典",
            items=["ars_nouveau:worn_notebook"],
            deps=["dual_intro"],
            desc="新生魔艺自带手册，灌注室、魔源通道和中转器的用法都在里面。",
        ),
        Node(
            "ch9", "imbuement_chamber", "灌注室",
            items=["ars_nouveau:imbuement_chamber"],
            deps=["worn_notebook"],
            desc="放入青金石或紫水晶碎片即可自动灌注出魔源宝石；没有魔源也能缓慢工作，旁边放魔源罐会快很多。",
        ),
        Node(
            "ch9", "source_gem", "魔源宝石",
            items=["ars_nouveau:source_gem"],
            deps=["imbuement_chamber"],
            desc=(
                "新生魔艺的基础材料，同时也是合成 &d奥术 ME 控制器&r 与 &d奥术线缆&r 的必需品。"
                "后期拉线缆用量不小，建议多存几组。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch9", "source_jar", "魔源罐",
            items=["ars_nouveau:source_jar"],
            deps=["source_gem"],
            desc="存储魔源的容器，单罐容量 10,000。放在魔源通道附近即可自动接收魔源。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch9", "agronomic_sourcelink", "农艺魔源通道",
            items=["ars_nouveau:agronomic_sourcelink"],
            deps=["source_jar"],
            desc="放在农田、树苗或魔源浆果旁，在植物生长时自动产出魔源并存入附近的魔源罐，基本无需维护。",
        ),
        Node(
            "ch9", "volcanic_sourcelink", "火山魔源通道（备选）",
            items=["ars_nouveau:volcanic_sourcelink"],
            deps=["source_jar"],
            optional=True,
            desc="烧煤炭、木头或烈焰燃料产魔源，产率更高，缺爆发供能时可以换成它。",
        ),
        Node(
            "ch9", "relay", "魔源中转器",
            items=["ars_nouveau:relay"],
            deps=["agronomic_sourcelink"],
            desc="用于长距离转发魔源，把农场或产能区的魔源罐一路连到 ME 控制器旁。",
        ),
        Node(
            "ch9", "dominion_wand", "支配之杖",
            items=["ars_nouveau:dominion_wand"],
            deps=["agronomic_sourcelink"],
            desc=(
                "绑定魔源输送的工具：先右键魔源罐或中转器，再右键接收端即可建立连接。\n\n"
                "造好 &d奥术 ME 控制器&r 后，直接用它把魔源连过去。"
            ),
        ),
        # ── 南线：植物魔法（魔力 Mana） ──
        Node(
            "ch9", "lexica_botania", "植物魔法辞典",
            items=["botania:lexica_botania"],
            deps=["dual_intro"],
            desc="植物魔法内置手册，查阅神秘花、花药台配方、魔力传输与自动化摆法都靠它。",
        ),
        Node(
            "ch9", "petal_apothecary", "花药台",
            items=["botania:petal_apothecary"],
            deps=["lexica_botania"],
            desc="倒一桶水，按配方丢入神秘花瓣，最后丢入一粒小麦种子即可合成产能花与功能花。",
        ),
        Node(
            "ch9", "pure_daisy", "白雏菊",
            items=["botania:pure_daisy"],
            deps=["petal_apothecary"],
            desc="周围紧贴摆放的 8 格原木或石头会在约 1 分钟后转化为活木和活石。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch9", "livingwood_log", "活木原木",
            items=["botania:livingwood_log"],
            deps=["pure_daisy"],
            desc="白雏菊转化出的活木，用于合成森林法杖和魔力发射器。",
        ),
        Node(
            "ch9", "livingrock", "活石",
            items=["botania:livingrock"],
            deps=["pure_daisy"],
            desc="白雏菊转化出的活石，合成魔力池与符文祭坛的主要材料。",
        ),
        Node(
            "ch9", "wand_of_the_forest", "森林法杖",
            items=["botania:wand_of_the_forest"],
            deps=["livingwood_log", "livingrock"],
            desc=(
                "植物魔法的绑定与调试工具，潜行右键切换「绑定模式 / 功能模式」。\n\n"
                "绑定模式下先潜行右键魔力发射器，再潜行右键魔力池或 &d奥术 ME 控制器&r 即可定向发射魔力。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch9", "endoflame", "火红莲",
            items=["botania:endoflame"],
            deps=["wand_of_the_forest"],
            desc="吞噬附近掉落的可燃固体燃料（煤、木炭、煤块等）产出魔力，前期最省心的稳定产能花。",
        ),
        Node(
            "ch9", "hydroangeas", "水绣球（备选）",
            items=["botania:hydroangeas"],
            deps=["wand_of_the_forest"],
            optional=True,
            desc="吸水产魔的过渡花，会随时间枯萎，只适合前期应急；给 ME 控制器长期供魔还是用火红莲更稳。",
        ),
        Node(
            "ch9", "mana_spreader", "魔力发射器",
            items=["botania:mana_spreader"],
            deps=["endoflame"],
            desc="接收附近产能花的魔力并射向魔力池或 &d奥术 ME 控制器&r。注意光束路径上不要挡方块。",
        ),
        Node(
            "ch9", "mana_pool", "魔力池",
            items=["botania:mana_pool"],
            deps=["mana_spreader"],
            desc="储存大量魔力，同时用来把铁锭、末影珍珠、钻石等投入池中转化为魔力材料。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch9", "manasteel_ingot", "魔力钢锭",
            items=["botania:manasteel_ingot"],
            deps=["mana_pool"],
            desc=(
                "把铁锭丢进有魔力的魔力池即可得到 &b魔力钢锭&r。\n\n"
                "合成 &d奥术 ME 控制器&r 和所有 &d奥术线缆&r 都会用到它。"
            ),
            xp_reward=15,
        ),
        # ── 三能汇聚 ──
        Node(
            "ch9", "dual_ready", "三能就绪",
            check="魔源、魔力与气动 PCB 已备齐",
            icon="ars_nouveau:source_gem_block",
            deps=["relay", "dominion_wand", "manasteel_ingot", "ch6:pcb"],
            desc=(
                "魔源、魔力、气动气压与 PCB 都准备妥当。\n\n"
                "接下来进入第四章《灾变与外星唱片》：集齐灾变九唱片做出外星唱片，解锁 AE2 起步机器，再在第五章点亮 &d奥术 ME 控制器&r。"
            ),
            shape="hexagon", size=2.0, xp_reward=30,
        ),
        # ── 侧边机制提示 ──
        Node(
            "ch9", "tip_source_link", "给控制器连魔源",
            check="了解魔源输入方式",
            tip_of="dominion_wand", icon="ars_nouveau:dominion_wand", xp_reward=5,
            desc="奥术 ME 控制器自带 10,000 魔源缓存，开机持续消耗（默认 1/tick）。用支配之杖把魔源罐或中转器连向控制器即可持续补满。",
        ),
        Node(
            "ch9", "tip_mana_link", "给控制器连魔力",
            check="了解魔力输入方式",
            tip_of="manasteel_ingot", icon="botania:mana_spreader", xp_reward=5,
            desc="奥术 ME 控制器自带 10,000 魔力缓存，开机持续消耗（默认 1/tick）。用森林法杖把魔力池旁的魔力发射器绑定到控制器即可自动充能。",
        ),
        Node(
            "ch9", "tip_pressure_link", "别忘了 >4.5 bar 气压",
            check="了解气压安全范围",
            tip_of="dual_ready", icon="pneumaticcraft:safety_tube_module", xp_reward=5,
            desc="奥术 ME 控制器要求持续维持 &e> 4.5 bar&r（且会有轻微漏气），超过 5.0 bar 会炸。装上安全阀或压力调节器稳在 4.6–4.9 bar。",
        ),
        Node(
            "ch9", "tip_botania_fuel", "火红莲自动投料",
            check="了解火红莲投料方式",
            tip_of="endoflame", icon="botania:endoflame", xp_reward=5,
            desc="火红莲每次只烧一个燃料，烧完才吃下一个。用花格箱配合木压力板和红石火把就能搭出不会刷物品的自动投煤机。",
        ),
    )
    return ch
