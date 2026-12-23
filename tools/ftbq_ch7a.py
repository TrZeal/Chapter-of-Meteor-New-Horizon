"""Side Chapter: Ars Nouveau Mastery (optional)."""

from ftbq_core import Chapter, Node


def build_ch7a() -> Chapter:
    ch = Chapter(
        "ch7a",
        "13_ars_nouveau",
        "新生魔艺：进阶施法",
        "ars_nouveau:archmage_spell_book",
        order_index=8,
        desc="附魔装置、法师之花、仪式火盆、三系魔法仆从与三阶法术书。",
        optional=True,
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch7a", "ars_hub", "新生魔艺进阶",
            check="开启",
            icon="ars_nouveau:arcane_core",
            deps=["s2:source_jar"],
            desc="魔源罐已在第二阶段做好，从附魔装置与法术书起步。",
            shape="hexagon", size=1.7,
        ),
        Node(
            "ch7a", "arcane_core", "奥术核心",
            items=["ars_nouveau:arcane_core"],
            deps=["ars_hub"],
            desc="凝聚奥术能量的基座核心，必须放在附魔装置正下方一格才能启动仪式合成。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch7a", "pedestal", "奥术基座",
            items=["ars_nouveau:arcane_pedestal"],
            deps=["arcane_core"],
            desc="围绕奥术核心 3 格内摆放用来放副材料，同时也是合成仪式火盆的原料。",
        ),
        Node(
            "ch7a", "apparatus", "附魔装置",
            items=["ars_nouveau:enchanting_apparatus"],
            deps=["pedestal"],
            desc="摆在奥术核心正上方即可进行魔艺合成，法师之花、仆从护符、法术装备和高级附魔都靠它。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch7a", "magebloom", "法师之花",
            items=["ars_nouveau:magebloom"],
            deps=["apparatus"],
            desc="在附魔装置合出法师之花种子并种下收获，织成纤维后用来制作法师护甲和饰品。",
        ),
        Node(
            "ch7a", "ritual_brazier", "仪式火盆",
            items=["ars_nouveau:ritual_brazier"],
            deps=["pedestal"],
            desc="放进对应仪式石板再消耗魔源启动，可以改天气、唤昼夜、飞翔或召唤特定生物。",
        ),
        Node(
            "ch7a", "novice", "初学者法术书",
            items=["ars_nouveau:novice_spell_book"],
            deps=["ars_hub"],
            desc="一阶施法书，可以自由组合一阶魔符（如挖掘、照明、投射、加速）。",
        ),
        Node(
            "ch7a", "apprentice", "法师法术书",
            items=["ars_nouveau:apprentice_spell_book"],
            deps=["novice"],
            desc="二阶施法书，解锁二阶魔符并提升法力上限与回复。",
        ),
        Node(
            "ch7a", "archmage", "大法师法术书",
            items=["ars_nouveau:archmage_spell_book"],
            deps=["apprentice"],
            desc="最高阶法术书，解锁全部三阶魔符。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch7a", "starbuncle", "星宝石兽护符",
            items=["ars_nouveau:starbuncle_charm"],
            deps=["apparatus"],
            desc="召唤星宝石兽自动在箱子之间搬运物品或拾取掉落物，用支配之杖设置起点和终点。",
        ),
        Node(
            "ch7a", "drygmy", "德格米护符",
            items=["ars_nouveau:drygmy_charm"],
            deps=["starbuncle"],
            desc="召唤德格米后，只要附近有存活生物和箱子，就能不击杀生物定期产出对应战利品。",
        ),
        Node(
            "ch7a", "whirlisprig", "风转草护符",
            items=["ars_nouveau:whirlisprig_charm"],
            deps=["drygmy"],
            desc="召唤风转草在花草树苗附近消耗魔源自动复制原木、作物和植物产物。",
        ),
        Node(
            "ch7a", "enchanter_sword", "巫师之剑",
            items=["ars_nouveau:enchanters_sword"],
            deps=["magebloom", "archmage", "ritual_brazier", "whirlisprig"],
            desc="可在抄写台刻录接触类法术的长剑，每次挥砍命中目标时会自动触发内嵌法术。",
            shape="hexagon", size=1.8, xp_reward=30,
        ),
    )
    pos = {
        "ars_hub": (-5.25, 0.0),
        "novice": (-2.5, -2.5),
        "apprentice": (0.0, -2.5),
        "archmage": (2.5, -2.5),
        "arcane_core": (-3.5, 0.5),
        "pedestal": (-1.75, 0.5),
        "apparatus": (0.0, 0.0),
        "magebloom": (2.5, -1.0),
        "starbuncle": (1.5, 0.5),
        "drygmy": (3.0, 0.5),
        "whirlisprig": (4.5, 0.5),
        "ritual_brazier": (3.0, 3.0),
        "enchanter_sword": (6.5, 0.0),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
