"""Main Stage 6 (博士): Avaritia & Infinity (4-tier crafting tables -> Neutron -> Infinity Catalyst & Ingot)."""

from ftbq_core import Chapter, Node


def build_s6() -> Chapter:
    ch = Chapter(
        "s6",
        "06_phd_infinity",
        "博士：无尽余晖",
        "avaritia:infinity_ingot",
        order_index=5,
        desc=(
            "逐级升华四阶无尽工作台（幽匿 → 炼狱 → 终末 → 终焉），收集尘埃凝练中子锭，"
            "最终锻出无尽催化剂与无尽锭，开启博士后《新视野》的至高权能。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s6", "sculk_table", "幽匿工作台（3×3）",
            items=[
                "avaritia:compressed_crafting_table",
                "avaritia:double_compressed_crafting_table",
                "avaritia:sculk_crafting_table",
            ],
            icon="avaritia:sculk_crafting_table",
            deps=["s5:starter"],
            desc="幽匿微光流转的 3×3 锻造台——四座无尽工作台一脉相承，每一阶都将由上一座工作台蜕变升华而成。",
            shape="hexagon", size=1.8, pos=(-8.0, 0.0),
        ),
        Node(
            "s6", "nether_table", "炼狱工作台（5×5）",
            items=["avaritia:nether_crafting_table"],
            deps=["sculk_table"],
            desc=(
                "由幽匿工作台升华而成的 5×5 烈焰工坊。\n\n"
                "铸成此桌即刻开启博士后《新视野》，可率先锻造 &e御风、洞悉、无饥&r 三张权能卡。"
            ),
            shape="gear", size=1.6, xp_reward=15, pos=(-5.5, -1.0),
        ),
        Node(
            "s6", "end_table", "终末工作台（7×7）",
            items=["avaritia:end_crafting_table"],
            deps=["nether_table"],
            desc="凝结末地星辉的 7×7 精密工坊，可在此锻造 &b踏虚、瞬掘、军械&r 等进阶权能卡，并迈向终焉。",
            shape="gear", size=1.6, xp_reward=20, pos=(-3.0, -1.0),
        ),
        Node(
            "s6", "crystal_matrix", "钻石晶格与水晶矩阵",
            items=[
                "avaritia:diamond_lattice",
                "avaritia:crystal_matrix_ingot",
                "avaritia:crystal_matrix",
            ],
            icon="avaritia:crystal_matrix",
            deps=["sculk_table"],
            desc="晶格叠翠，矩光成棱——由钻石晶格凝华而成的水晶矩阵，是承载终焉工坊与高阶权能的核心骨架。",
            pos=(-4.25, 1.5),
        ),
        Node(
            "s6", "extreme_table", "终焉工作台（9×9）",
            items=["avaritia:extreme_crafting_table"],
            deps=["end_table", "crystal_matrix"],
            desc="容纳 81 格星穹的 9×9 终极工坊。中子机械、无尽催化剂、至高权能卡与最后的通用创造单元皆诞生于此。",
            shape="hexagon", size=2.0, xp_reward=25, pos=(-0.5, 0.0),
        ),
        Node(
            "s6", "neutron_ingot", "中子素收集与中子锭",
            items=[
                "avaritia:neutron_collector",
                "avaritia:neutron_pile",
                "avaritia:neutron_nugget",
                "avaritia:neutron_ingot",
            ],
            icon="avaritia:neutron_ingot",
            deps=["extreme_table"],
            desc="无需供能，静置即可从虚空中缓缓凝结中子尘埃；建议多摆几台并行收集，积尘成锭。",
            shape="gear", size=1.7, xp_reward=25, pos=(2.0, 0.0),
        ),
        Node(
            "s6", "neutron_parts", "压缩器、中子齿轮与寰宇肉丸",
            items=[
                "avaritia:neutron_compressor",
                "avaritia:neutron_gear",
                "avaritia:refined_coal",
                "avaritia:cosmic_meatballs",
            ],
            icon="avaritia:neutron_compressor",
            deps=["neutron_ingot"],
            desc="中子压缩器可将海量常见金属与方块压缩为奇点；配齐中子齿轮、精炼煤与寰宇肉丸，为凝练无尽催化剂做好准备。",
            pos=(4.25, 0.0),
        ),
        Node(
            "s6", "fast_neutron", "高阶中子提速机（可选）",
            items=[
                "avaritia:dense_neutron_collector",
                "avaritia:densest_neutron_collector",
                "avaritia:dense_neutron_compressor",
                "avaritia:densest_neutron_compressor",
            ],
            icon="avaritia:densest_neutron_collector",
            deps=["neutron_parts"],
            optional=True,
            desc="更高阶的致密与终极收集器、压缩器，大幅缩短中子积累与奇点压制的等待时间。",
            pos=(4.25, 2.25),
        ),
        Node(
            "s6", "catalyst", "无尽催化剂",
            items=["avaritia:infinity_catalyst"],
            deps=["neutron_parts"],
            desc="万象奇点坍缩于一隅，流光溢彩的 &d无尽催化剂&r 是锻造无尽锭与至高权能的引信。",
            shape="gear", size=1.8, xp_reward=35, pos=(6.5, 0.0),
        ),
        Node(
            "s6", "infinity_ingot", "无尽锭",
            items=["avaritia:infinity_ingot"],
            deps=["catalyst", "s5:disk5", "s5:terminal_take", "s5:ability_written"],
            desc="群星寂灭而凝成的 &d&n无尽锭&r——握住它，便已触及博士后《新视野》至高权能的门槛。",
            shape="hexagon", size=2.2, xp_reward=40, pos=(9.0, 0.0),
        ),
    )
    return ch
