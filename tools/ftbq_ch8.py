"""Chapter 8: Endless Afterglow (Re-Avaritia, aligned with actual 1.4.5 recipe progression)."""

from ftbq_core import Chapter, Node


def build_ch8() -> Chapter:
    ch = Chapter(
        "ch8",
        "08_avaritia",
        "第八章：无尽余晖",
        "avaritia:infinity_catalyst",
        order_index=7,
        desc=(
            "Re-Avaritia 四级工作台与无尽材料产线。本包把四级工作台改成了逐级升级链："
            "二重压缩 → 幽匿（3×3）→ 炼狱（5×5，可做第三梯队权能卡）→ 终末（7×7，可做第二梯队权能卡）→ 终焉（9×9，可做第一梯队权能卡与通用创造单元）。"
        ),
        optional=False,
        default_shape="rsquare",
    )
    ch.add(
        # ── 阶段 1：压缩工作台 + 水晶矩阵 → 终焉工作台 ──
        Node(
            "ch8", "compressed_table", "压缩工作台",
            items=["avaritia:compressed_crafting_table"],
            deps=["ch3:disk5", "ch3:terminal_take", "ch3:ability_written"],
            desc="九个原版工作台压成一个压缩工作台，四级无尽工作台升级链的起点。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch8", "double_table", "二重压缩工作台",
            items=["avaritia:double_compressed_crafting_table"],
            deps=["compressed_table"],
            desc="九个压缩工作台合成二重压缩工作台，用来当幽匿工作台的中心材料。",
        ),
        Node(
            "ch8", "sculk_table", "幽匿工作台（3×3）",
            items=["avaritia:sculk_crafting_table"],
            deps=["double_table"],
            desc="第一级无尽工作台（Tier 1，3×3），在普通工作台合成；用它来合成下一级的炼狱工作台。",
        ),
        Node(
            "ch8", "nether_table", "炼狱工作台（5×5）",
            items=["avaritia:nether_crafting_table"],
            deps=["sculk_table"],
            desc=(
                "第二级无尽工作台（Tier 2，5×5），本包将配方正中央改成了上一级的&b幽匿工作台&r。\n\n"
                "做出它就可以提前合成第三梯队权能卡（&e御风、洞悉、无饥&r）。"
            ),
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch8", "end_table", "终末工作台（7×7）",
            items=["avaritia:end_crafting_table"],
            deps=["nether_table"],
            desc=(
                "第三级无尽工作台（Tier 3，7×7），配方正中央已改为上一级的&c炼狱工作台&r。\n\n"
                "用来合成第二梯队权能卡（&b踏虚、瞬掘、军械&r）以及最终的终焉工作台。"
            ),
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "ch8", "lattice", "钻石晶格",
            items=["avaritia:diamond_lattice"],
            deps=["compressed_table"],
            desc="钻石加下界合金碎片在普通工作台合成，用来做水晶矩阵、终焉工作台以及第一/二梯队权能卡。",
        ),
        Node(
            "ch8", "matrix_ingot", "水晶矩阵锭",
            items=["avaritia:crystal_matrix_ingot"],
            deps=["lattice"],
            desc="钻石晶格与下界之星合成，建造终焉工作台、基础中子素收集器以及第一/二梯队权能卡都要用到。",
        ),
        Node(
            "ch8", "matrix", "水晶矩阵",
            items=["avaritia:crystal_matrix"],
            deps=["matrix_ingot"],
            desc="九枚水晶矩阵锭合成一块水晶矩阵，终焉工作台与终局通用创造单元（×8）都会用到。",
        ),
        Node(
            "ch8", "extreme_table", "终焉工作台（9×9）",
            items=["avaritia:extreme_crafting_table"],
            deps=["end_table", "matrix"],
            desc=(
                "第四级无尽工作台（Tier 4，9×9），配方正中央已改为上一级的&d终末工作台&r。\n\n"
                "基础中子素收集器、无尽催化剂、第一梯队权能卡（&d不朽、复苏、无垢&r）与终局通用创造单元都在这里合成。"
            ),
            shape="hexagon", size=2.0, xp_reward=25,
        ),
        # ── 阶段 2：基础中子收集 → 中子锭 → 压缩器 / 齿轮 / 精炼煤 / 寰宇肉丸 → 无尽催化剂 ──
        Node(
            "ch8", "collector", "基础中子素收集器",
            items=["avaritia:neutron_collector"],
            deps=["extreme_table"],
            desc="在终焉工作台合成，放下来无需供能即可随时间自动产出中子素尘堆，建议一次多摆几台。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch8", "pile", "中子素尘堆",
            items=["avaritia:neutron_pile"],
            deps=["collector"],
            desc="中子素收集器的直接产物，9 堆合 1 粒。",
        ),
        Node(
            "ch8", "nugget", "中子素粒",
            items=["avaritia:neutron_nugget"],
            deps=["pile"],
            desc="9 堆中子素尘合成 1 粒，9 粒合 1 锭，也用于合成寰宇肉丸。",
        ),
        Node(
            "ch8", "ingot", "中子锭",
            items=["avaritia:neutron_ingot"],
            deps=["nugget"],
            desc="压缩器、中子齿轮、无尽催化剂和第一梯队权能卡（每张 ×12）都需要中子锭。",
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "ch8", "compressor", "基础中子素压缩器",
            items=["avaritia:neutron_compressor"],
            deps=["ingot"],
            desc="需要中子锭与水晶矩阵锭合成，用来把大批量基础方块或金属压缩成无尽奇点。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch8", "gear", "中子齿轮",
            items=["avaritia:neutron_gear"],
            deps=["ingot"],
            desc="升级高阶中子机器的材料，第一梯队三张权能卡（每张 ×4）和通用创造单元（×8）也都要用到。",
        ),
        Node(
            "ch8", "refined_coal", "精炼煤",
            items=["avaritia:refined_coal"],
            deps=["ingot"],
            desc="压缩后的高热值燃料，部分无尽配方和机器升级会用到。",
        ),
        Node(
            "ch8", "cosmic_meatballs", "寰宇肉丸",
            items=["avaritia:cosmic_meatballs"],
            deps=["ingot"],
            desc="在终焉工作台用各类原版肉和中子素粒合成，是制作 &d无尽催化剂&r 的必需原料之一。",
        ),
        Node(
            "ch8", "catalyst", "无尽催化剂",
            items=["avaritia:infinity_catalyst"],
            deps=["compressor", "gear", "refined_coal", "cosmic_meatballs"],
            desc=(
                "汇总各类奇点、水晶矩阵锭、中子锭、寰宇肉丸与终极炖菜合成 &d无尽催化剂&r。\n\n"
                "它是无尽锭、第一梯队权能卡（每张 ×1）与通用创造单元（×12）的核心原料。"
            ),
            shape="gear", size=1.8, xp_reward=35,
        ),
        # ── 可选提速线：高阶中子收集器与压缩器（均需中子锭/齿轮/奇点） ──
        Node(
            "ch8", "dense_collector", "致密中子素收集器（提速）",
            items=["avaritia:dense_neutron_collector"],
            deps=["gear"],
            optional=True,
            desc="一阶提速升级，产出效率远高于基础收集器。",
        ),
        Node(
            "ch8", "denser_collector", "精英中子素收集器（提速）",
            items=["avaritia:denser_neutron_collector"],
            deps=["dense_collector"],
            optional=True,
            desc="二阶提速收集器，需要中子齿轮和奇点升级。",
        ),
        Node(
            "ch8", "densest_collector", "终极中子素收集器（提速）",
            items=["avaritia:densest_neutron_collector"],
            deps=["denser_collector"],
            optional=True,
            desc="最高阶中子收集器，后期缺中子锭时直接做几台。",
        ),
        Node(
            "ch8", "dense_compressor", "致密中子素压缩器（提速）",
            items=["avaritia:dense_neutron_compressor"],
            deps=["compressor"],
            optional=True,
            desc="压缩奇点更快的一阶升级压缩器。",
        ),
        Node(
            "ch8", "denser_compressor", "精英中子素压缩器（提速）",
            items=["avaritia:denser_neutron_compressor"],
            deps=["dense_compressor"],
            optional=True,
            desc="二阶提速压缩器。",
        ),
        Node(
            "ch8", "densest_compressor", "终极中子素压缩器（提速）",
            items=["avaritia:densest_neutron_compressor"],
            deps=["denser_compressor"],
            optional=True,
            desc="最高阶压缩器，大批量压奇点时很省时间。",
        ),
        # ── 终局顶点材料：无尽锭 ──
        Node(
            "ch8", "infinity_ingot", "无尽锭",
            items=["avaritia:infinity_ingot"],
            deps=["catalyst"],
            desc=(
                "无尽产线的最终金属。第九章《新视野》中第一梯队三张权能卡各需要 &d4 枚&r，"
                "最终的「通用创造单元」还需要 &d20 枚&r（总计 32 枚）。"
            ),
            shape="hexagon", size=2.2, xp_reward=40,
        ),
        Node(
            "ch8", "infinity_nugget", "无尽粒（可选）",
            items=["avaritia:infinity_nugget"],
            deps=["infinity_ingot"],
            optional=True,
            desc="由无尽锭拆出的无尽粒，可按需收藏或用于拓展配方。",
        ),
    )
    return ch
