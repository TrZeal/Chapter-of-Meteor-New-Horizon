"""Main Stage 3 (高中): Arcane Star-Net (Arcane Cables, ME Storage, Autocrafting CPU & Quantum Entangled Singularity)."""

from ftbq_core import Chapter, Node


def build_s3() -> Chapter:
    ch = Chapter(
        "s3",
        "03_high_star_net",
        "高中：奥术星网",
        "arcanegrid:arcane_dense_smart_cable",
        order_index=2,
        desc=(
            "点亮奥术 ME 控制器后，立刻铺开奥术线缆、搭起 ME 仓储与自动合成 CPU，"
            "再炸出量子纠缠奇点，为大学工业产线与研究生权能体系打好底座。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s3", "arcane_cables", "奥术智能与致密线缆",
            items=["arcanegrid:arcane_smart_cable", "arcanegrid:arcane_dense_smart_cable"],
            icon="arcanegrid:arcane_smart_cable",
            deps=["s2:controller"],
            desc=(
                "普通 AE2 线缆无法铺设，需以 &d奥术智能线缆（8 频道）&r 与 &d致密线缆（32 频道）&r 织就星网。\n\n"
                "切记&c线缆本身也会占频道&r且小机器不传频道，尽量从控制器各面拉出致密主干；可用染料分色防串线，单根放合成格可洗回透明。"
            ),
            shape="hexagon", size=1.8, xp_reward=15, min_width=320, pos=(-6.0, 0.0),
        ),
        Node(
            "s3", "energy_and_fiber", "能源元件与石英纤维",
            items=["ae2:energy_cell", "ae2:quartz_fiber"],
            icon="ae2:energy_cell",
            deps=["arcane_cables"],
            desc="能源元件存 AE 电量防止高耗电掉网；石英纤维只传电不传频道，可正常贴在奥术线缆上隔离子网。",
            pos=(-6.0, 2.25),
        ),
        Node(
            "s3", "storage_terminal", "ME 驱动器与合成终端",
            items=["ae2:drive", "ae2:item_storage_cell_1k", "ae2:crafting_terminal"],
            icon="ae2:crafting_terminal",
            deps=["arcane_cables"],
            desc="驱动器（10 槽）插存储元件、奥术线缆贴合成终端，统一存取与合成网内物品。",
            shape="gear", size=1.6, xp_reward=15, pos=(-3.75, 0.0),
        ),
        Node(
            "s3", "autocraft_pattern", "样板终端与样板供应器",
            items=["ae2:pattern_encoding_terminal", "ae2:blank_pattern", "ae2:pattern_provider"],
            icon="ae2:pattern_provider",
            deps=["storage_terminal"],
            desc="样板终端可写「合成样板」（配分子装配室）与「处理样板」（配 MI 机器/压印器），放进样板供应器即可自动推料收成品。",
            shape="gear", size=1.6, xp_reward=20, pos=(-1.5, 0.0),
        ),
        Node(
            "s3", "crafting_cpu", "合成 CPU",
            items=[
                "ae2:crafting_unit",
                "ae2:crafting_accelerator",
                "ae2:crafting_monitor",
                "ae2:1k_crafting_storage",
            ],
            icon="ae2:1k_crafting_storage",
            deps=["autocraft_pattern"],
            desc="拼成长方体多方块（至少 1 块合成存储器），加并行处理单元提高并发步数、加显示面板查看卡料步骤；自动合成就绪后即可升入大学推进电力工业。",
            shape="gear", size=1.7, xp_reward=20, pos=(1.0, 0.0),
        ),
        Node(
            "s3", "wireless_ae", "无线合成终端",
            items=["ae2:wireless_access_point", "ae2:wireless_crafting_terminal"],
            icon="ae2:wireless_crafting_terminal",
            deps=["crafting_cpu"],
            desc="无线接入点插无线增幅卡扩大覆盖，将无线合成终端放进接入点绑定后可在范围内随时存取与下单。",
            pos=(3.25, 0.0),
        ),
        Node(
            "s3", "entangled_singularity", "量子纠缠奇点",
            items=["ae2:quantum_entangled_singularity"],
            deps=["wireless_ae"],
            desc=(
                "以物质聚合器将海量杂物坍缩成奇点，再与末影粉一同爆破，便可得到一对跨越空间的 &d&n量子纠缠奇点&r。\n\n"
                "握住它即可提前叩开研究生《权能纪元》的大门。"
            ),
            shape="hexagon", size=2.0, xp_reward=30, pos=(5.75, 0.0),
        ),
    )
    return ch
