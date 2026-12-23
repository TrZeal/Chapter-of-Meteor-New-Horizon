"""Main Chapter 4: Cataclysm and the Alien Music Disc (unlocking AE2)."""

from ftbq_core import Chapter, Node


def build_ch2a() -> Chapter:
    ch = Chapter(
        "ch2a",
        "04_cataclysm_and_disc",
        "第四章：灾变与外星唱片",
        "kubejs:alien_music_disc",
        order_index=3,
        desc=(
            "击败灾变八位首领集齐九张音乐唱片，合成原创《外星唱片》。"
            "用外星唱片和气动 PCB 合成 AE2 三台起步机器，再手持外星唱片右键无瑕的赛特斯石英母岩获取神秘方块。"
        ),
        default_shape="diamond",
        fold=False,
    )
    ch.add(
        Node(
            "ch2a", "disc_hub", "收集灾变九唱片",
            check="准备讨伐灾变首领",
            icon="cataclysm:music_disc_the_cataclysmfarer",
            deps=["ch9:dual_ready"],
            desc=(
                "打开 AE2 的钥匙是 &d外星唱片&r。\n\n"
                "八位灾变首领没有固定击杀顺序，全部打完后触发进度自动发放第九张《灾变远航者》，九张摆满 3×3 工作台即可合成外星唱片。"
            ),
            shape="hexagon", size=1.8, xp_reward=15,
        ),
        Node(
            "ch2a", "disc_ancient", "远古遗魂",
            items=["cataclysm:music_disc_ancient_remnant"],
            deps=["disc_hub"],
            desc="在沙漠诅咒金字塔击败「远古遗魂」获取唱片。",
        ),
        Node(
            "ch2a", "disc_guardian", "末影守卫",
            items=["cataclysm:music_disc_ender_guardian"],
            deps=["disc_hub"],
            desc="在末地废墟要塞击败「末影守卫」获取唱片。",
        ),
        Node(
            "ch2a", "disc_ignis", "焰魔",
            items=["cataclysm:music_disc_ignis"],
            deps=["disc_hub"],
            desc="在下界烈焰竞技场击败「焰魔」获取唱片。",
        ),
        Node(
            "ch2a", "disc_maledictus", "咒翼灵骸",
            items=["cataclysm:music_disc_maledictus"],
            deps=["disc_hub"],
            desc="在冰霜监狱击败「咒翼灵骸」获取唱片。",
        ),
        Node(
            "ch2a", "disc_monstrosity", "下界合金巨兽",
            items=["cataclysm:music_disc_netherite_monstrosity"],
            deps=["disc_hub"],
            desc="在下界灵魂锻炉击败「下界合金巨兽」获取唱片，建议带抗火药水。",
        ),
        Node(
            "ch2a", "disc_scylla", "斯库拉",
            items=["cataclysm:music_disc_scylla"],
            deps=["disc_hub"],
            desc="在风暴神殿击败「斯库拉」获取唱片。",
        ),
        Node(
            "ch2a", "disc_harbinger", "先驱者",
            items=["cataclysm:music_disc_the_harbinger"],
            deps=["disc_hub"],
            desc="在古代工厂唤醒并击败「先驱者」获取唱片。",
        ),
        Node(
            "ch2a", "disc_leviathan", "利维坦",
            items=["cataclysm:music_disc_the_leviathan"],
            deps=["disc_hub"],
            desc="在深海沉没之城击败「利维坦」获取唱片。",
        ),
        Node(
            "ch2a", "disc_cataclysmfarer", "灾变远航者",
            items=["cataclysm:music_disc_the_cataclysmfarer"],
            deps=[
                "disc_ancient", "disc_guardian", "disc_ignis", "disc_maledictus",
                "disc_monstrosity", "disc_scylla", "disc_harbinger", "disc_leviathan",
            ],
            desc="八位首领全部击败后自动发放第九张唱片。",
            shape="gear", size=1.6, xp_reward=25,
        ),
        Node(
            "ch2a", "alien_disc", "外星唱片",
            items=["kubejs:alien_music_disc"],
            deps=["disc_cataclysmfarer"],
            icon="kubejs:alien_music_disc",
            desc=(
                "九张灾变唱片 3×3 合成 &d&n外星唱片&r（放进点唱机可播放《逆星丿辰 - 深空静电》）。\n\n"
                "用途分两步：\n"
                "1. 合成 AE2 三台起步机器时&a不会消耗&r外星唱片；\n"
                "2. 手持它右键 &7无瑕的赛特斯石英母岩&r：&a75%&r 破坏母岩（唱片保留），&c25%&r 消耗 1 张唱片把母岩转化为神秘方块。\n\n"
                "一定先造完三台起步机器再去右键母岩。"
            ),
            shape="hexagon", size=2.2, xp_reward=30, min_width=300,
        ),
        Node(
            "ch2a", "charger", "充能器",
            items=["ae2:charger"],
            deps=["alien_disc", "ch6:pcb"],
            desc="给赛特斯石英水晶充能。配方需要气动 PCB 和外星唱片（不消耗）。",
        ),
        Node(
            "ch2a", "inscriber", "压印器",
            items=["ae2:inscriber"],
            deps=["alien_disc", "ch6:pcb"],
            desc="搭配压印模板压制各种电路板和处理器。同样需要 PCB 和外星唱片（不消耗）。",
        ),
        Node(
            "ch2a", "acceptor", "能源接收器",
            items=["ae2:energy_acceptor"],
            deps=["alien_disc", "ch6:pcb"],
            desc="将 FE 电力转换成 AE 能量供网络使用，需要 PCB 和外星唱片（不消耗）。",
        ),
        Node(
            "ch2a", "mysterious_cube", "神秘方块",
            items=["ae2:mysterious_cube"],
            deps=["alien_disc"],
            desc=(
                "本包关闭了 AE2 陨石自然生成，且关闭了应用气动的逆向装配配方，只能用外星唱片右键无瑕母岩按 75/25 概率转化。\n\n"
                "用普通镐挖碎会掉落全部四种压印模板和 AE2 指南；精准采集会保留方块本体。"
            ),
            shape="gear", size=1.7, xp_reward=25,
        ),
        Node(
            "ch2a", "tip_disc_budding", "先造机器，再碰母岩",
            check="记住先合成机器再去转化母岩",
            tip_of="alien_disc", xp_reward=5,
            desc="合成充能器、压印器、能源接收器都不会消耗外星唱片；但右键无瑕母岩有 25% 几率消耗唱片生成神秘方块，顺序别搞反。",
        ),
    )
    return ch
