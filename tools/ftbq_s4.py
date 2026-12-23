"""Main Stage 4: The Authority Era (simcreative witnesses & 5-tier disks + Avaritia 4-tier tables & infinity)."""

from ftbq_core import Chapter, Node, simple_item


def build_s4() -> Chapter:
    ch = Chapter(
        "s4",
        "04_authority_era",
        "第四阶段：权能纪元",
        "simcreative:authority_terminal",
        order_index=3,
        desc=(
            "上方路线：接入权能硬件、走通三项见证、配齐五阶创造资源单元（I–V）；"
            "下方路线：逐级升级四阶无尽工作台（幽匿→炼狱→终末→终焉）并产出无尽催化剂与无尽锭。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        # ── 起点：权能启程包 ──
        Node(
            "s4", "starter", "领取：权能启程包",
            check="领取",
            icon="simcreative:authority_port",
            deps=["s3:entangled_singularity"],
            desc=(
                "领取一套入门权能演示件：绑定卡、权能端口、权能驱动器、权能终端、创造资源单元 I、空白创造权能单元与一张「无饥」权能卡（所有部件均可重复制作）。\n\n"
                "下方无尽工作台推进到「炼狱工作台」时，便可提前前往第五阶段锻造第一批权能卡。"
            ),
            rewards=[
                simple_item("simcreative:binding_card"),
                simple_item("simcreative:authority_port"),
                simple_item("simcreative:authority_drive"),
                simple_item("simcreative:authority_terminal"),
                simple_item("simcreative:general_disk_1"),
                simple_item("simcreative:ability_unit"),
                simple_item("simcreative:module_satiety"),
            ],
            shape="hexagon", size=2.0, xp_reward=20, min_width=320,
        ),
        # ── 上线：权能硬件、三项见证与五阶创造资源单元 ──
        Node(
            "s4", "hardware", "绑定卡、驱动器与终端",
            items=[
                "simcreative:binding_card",
                "simcreative:authority_drive",
                "simcreative:authority_terminal",
            ],
            icon="simcreative:authority_drive",
            deps=["starter"],
            desc=(
                "• &e绑定卡&r：手持右键绑定自己（默认消耗 30 级经验，可依次绑定多名玩家），放入在线权能驱动器右侧卡槽；同一奥术 ME 电网共享授权与单元数据，跨网不共享。\n"
                "• &e权能驱动器&r：左侧 10 槽只收资源单元 / 创造权能单元 / 通用创造单元，&c不收权能卡&r。\n"
                "• &e权能终端&r：装在奥术线缆上打开原版创造界面，只显示含已激活或待激活物品的页签（待激活灰显不可取）。"
            ),
            min_width=320,
        ),
        Node(
            "s4", "port", "权能端口",
            items=["simcreative:authority_port"],
            deps=["starter"],
            desc=(
                "学习、激活与写卡都在这里完成：左 6 格放普通物品、权能卡或空白单元（暂放不消耗），"
                "右 6 格放创造资源单元或创造权能单元（有数据的单元只能放右侧）。左键点击空左槽可查看右侧全部进度。"
            ),
            shape="gear", size=1.6,
        ),
        Node(
            "s4", "activated", "第一证：激活成功",
            advancement="simcreative:quest/activation_success",
            icon="simcreative:general_disk_5",
            deps=["port"],
            desc=(
                "右槽放创造资源单元，左槽投便宜可再生的普通物品：\n\n"
                "1. 先学满 &e32 个样本&r 进入待激活，此时本批&c立刻暂停&r（剩余堆叠留在左槽）；\n"
                "2. 再次编辑左槽投入（放取、交换或管道自动插入）后开始判定：第一层触发 &e0.01% 起，每次未触发 +0.02%，上限 5%&r（按物品 ID 全服共享累进，触发后清零）；\n"
                "3. 触发后再判终层 &a30% 成功 / 70% 失败重置&r（清空该单元此 ID 进度并冷却 5 秒）。"
            ),
            shape="gear", size=1.7, xp_reward=30, min_width=340,
        ),
        Node(
            "s4", "terminal_take", "第二证：终端取物",
            advancement="simcreative:quest/terminal_take",
            icon="simcreative:authority_terminal",
            deps=["activated", "hardware"],
            desc="把激活好的资源单元和绑定卡放进同一奥术 ME 电网的在线驱动器，从权能终端取出一次物品（每取 1 件消耗电网 &e100 AE&r）。",
            shape="gear", size=1.7, xp_reward=25,
        ),
        Node(
            "s4", "ability_written", "第三证：写入权能卡",
            advancement="simcreative:quest/ability_written",
            icon="simcreative:ability_unit",
            deps=["port"],
            desc="把空白创造权能单元放右槽、权能卡放左槽完成一次成功写入（默认 &e50% 成功&r，成败均消耗 1 张卡）；写好后放入在线驱动器生效。",
            shape="gear", size=1.7, xp_reward=30,
        ),
        Node(
            "s4", "disk_1_3", "创造资源单元 I–III",
            items=[
                "simcreative:general_disk_1",
                "simcreative:general_disk_2",
                "simcreative:general_disk_3",
            ],
            icon="simcreative:general_disk_3",
            deps=["port", "s1:analog_circuit", "s3:electronic_circuit", "s3:digital_circuit"],
            desc="容量依次为 &e2 / 4 / 8&r 格（待激活与已激活条目均占格），三阶单元各自独立制作，无需牺牲上一级成品。",
        ),
        Node(
            "s4", "disk4", "创造资源单元 IV",
            items=["simcreative:general_disk_4"],
            deps=["disk_1_3", "s3:quantum_circuit"],
            desc="容量跃升至 &e16&r 格的高阶创造资源单元，足以收纳一整条主力产线的常用物资。",
        ),
        Node(
            "s4", "disk5", "创造资源单元 V",
            items=["simcreative:general_disk_5"],
            deps=["disk4"],
            desc="单盘可铭刻 &e32&r 种物资的巅峰资源单元，也是铸就最终通用创造单元的重要基石。",
            shape="gear", size=1.7, xp_reward=25,
        ),
        # ── 下线：四级无尽工作台逐级升级链 + 中子/无尽产线 ──
        Node(
            "s4", "sculk_table", "幽匿工作台（3×3）",
            items=[
                "avaritia:compressed_crafting_table",
                "avaritia:double_compressed_crafting_table",
                "avaritia:sculk_crafting_table",
            ],
            icon="avaritia:sculk_crafting_table",
            deps=["starter"],
            desc="幽匿微光流转的 3×3 锻造台——四座无尽工作台一脉相承，每一阶都将由上一座工作台蜕变升华而成。",
        ),
        Node(
            "s4", "nether_table", "炼狱工作台（5×5）",
            items=["avaritia:nether_crafting_table"],
            deps=["sculk_table"],
            desc=(
                "由幽匿工作台升华而成的 5×5 烈焰工坊。\n\n"
                "铸成此桌即刻开启第五阶段，可率先锻造 &e御风、洞悉、无饥&r 三张权能卡。"
            ),
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "s4", "end_table", "终末工作台（7×7）",
            items=["avaritia:end_crafting_table"],
            deps=["nether_table"],
            desc="凝结末地星辉的 7×7 精密工坊，可在此锻造 &b踏虚、瞬掘、军械&r 等进阶权能卡，并迈向终焉。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "s4", "crystal_matrix", "钻石晶格与水晶矩阵",
            items=[
                "avaritia:diamond_lattice",
                "avaritia:crystal_matrix_ingot",
                "avaritia:crystal_matrix",
            ],
            icon="avaritia:crystal_matrix",
            deps=["sculk_table"],
            desc="晶格叠翠，矩光成棱——由钻石晶格凝华而成的水晶矩阵，是承载终焉工坊与高阶权能的核心骨架。",
        ),
        Node(
            "s4", "extreme_table", "终焉工作台（9×9）",
            items=["avaritia:extreme_crafting_table"],
            deps=["end_table", "crystal_matrix"],
            desc="容纳 81 格星穹的 9×9 终极工坊。中子机械、无尽催化剂、至高权能卡与最后的通用创造单元皆诞生于此。",
            shape="hexagon", size=2.0, xp_reward=25,
        ),
        Node(
            "s4", "neutron_ingot", "中子素收集与中子锭",
            items=[
                "avaritia:neutron_collector",
                "avaritia:neutron_pile",
                "avaritia:neutron_nugget",
                "avaritia:neutron_ingot",
            ],
            icon="avaritia:neutron_ingot",
            deps=["extreme_table"],
            desc="无需供能，静置即可从虚空中缓缓凝结中子尘埃；建议多摆几台并行收集，积尘成锭。",
            shape="gear", size=1.7, xp_reward=25,
        ),
        Node(
            "s4", "neutron_parts", "压缩器、中子齿轮与寰宇肉丸",
            items=[
                "avaritia:neutron_compressor",
                "avaritia:neutron_gear",
                "avaritia:refined_coal",
                "avaritia:cosmic_meatballs",
            ],
            icon="avaritia:neutron_compressor",
            deps=["neutron_ingot"],
            desc="中子压缩器可将海量常见金属与方块压缩为奇点；配齐中子齿轮、精炼煤与寰宇肉丸，为凝练无尽催化剂做好准备。",
        ),
        Node(
            "s4", "fast_neutron", "高阶中子提速机（可选）",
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
        ),
        Node(
            "s4", "catalyst", "无尽催化剂",
            items=["avaritia:infinity_catalyst"],
            deps=["neutron_parts"],
            desc="万象奇点坍缩于一隅，流光溢彩的 &d无尽催化剂&r 是锻造无尽锭与至高权能的引信。",
            shape="gear", size=1.8, xp_reward=35,
        ),
        Node(
            "s4", "infinity_ingot", "无尽锭",
            items=["avaritia:infinity_ingot"],
            deps=["catalyst", "disk5", "terminal_take", "ability_written"],
            desc="群星寂灭而凝成的 &d&n无尽锭&r——握住它，便已触及至高权能与最终新视野的门槛。",
            shape="hexagon", size=2.2, xp_reward=40,
        ),
        # ── 5 条侧边提示 ──
        Node(
            "s4", "guide", "内置指南（按 G）",
            check="明白",
            tip_of="starter", icon="simcreative:authority_port", xp_reward=5,
            desc="鼠标悬停模拟创造任意物品按 G 可打开四页中文 GuideME 指南，查看方块、概率参数与九种权能。",
        ),
        Node(
            "s4", "tip_learning_flow", "用圆石等廉价物品练手",
            check="明白",
            tip_of="activated", icon="minecraft:cobblestone",
            rewards=[simple_item("minecraft:cobblestone", 64)], xp_reward=10,
            desc="双层概率综合平均约 400 个样本激活一次；建议给端口接漏斗/管道自动投料，先拿圆石练手。",
        ),
        Node(
            "s4", "reset", "触发一次终层重置",
            advancement="simcreative:activation_reset",
            tip_of="activated", icon="simcreative:general_disk_3", xp_reward=15,
            desc="终层 70% 失败会清空该单元内此物品 ID 的学习进度并冷却 5 秒（首层触发累进已在触发时清零）。",
        ),
        Node(
            "s4", "tip_terminal", "保持在线与区块加载",
            check="明白",
            tip_of="terminal_take", icon="simcreative:authority_drive", xp_reward=5,
            desc="驱动器断电、缺频道、奥术控制器停机或区块卸载都会导致目录和权能失效，出门前记得加载机房区块。",
        ),
        Node(
            "s4", "cards_port_only", "权能卡只能走端口写入",
            check="明白",
            tip_of="ability_written", icon="simcreative:module_satiety", xp_reward=5,
            desc="权能卡不能直接放进驱动器槽位，必须经权能端口写入空白创造权能单元（默认 50% 成功，成败均消耗 1 张卡）。",
        ),
    )
    pos = {
        "starter": (-8.25, 0.0),
        "guide": (-8.25, 2.25),
        "hardware": (-5.25, -4.0),
        "terminal_take": (2.5, -4.0),
        "tip_terminal": (4.75, -4.0),
        "port": (-5.25, -1.0),
        "activated": (-2.25, -2.5),
        "tip_learning_flow": (0.75, -2.75),
        "reset": (-0.25, -1.5),
        "disk_1_3": (-2.25, -0.5),
        "disk4": (0.75, -0.5),
        "disk5": (3.75, -0.5),
        "ability_written": (-2.25, 1.75),
        "cards_port_only": (0.5, 2.0),
        "sculk_table": (-5.25, 3.75),
        "nether_table": (-3.25, 3.5),
        "end_table": (-1.25, 3.5),
        "crystal_matrix": (-2.5, 5.25),
        "extreme_table": (1.0, 4.0),
        "neutron_ingot": (3.25, 4.0),
        "neutron_parts": (5.25, 4.0),
        "fast_neutron": (5.25, 5.75),
        "catalyst": (7.25, 4.0),
        "infinity_ingot": (8.5, 0.0),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
