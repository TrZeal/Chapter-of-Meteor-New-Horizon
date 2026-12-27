"""Main Stage 5 (研究生): The Authority Era (simcreative hardware, 3 witnesses & 5-tier resource disks)."""

from ftbq_core import Chapter, Node, simple_item


def build_s5() -> Chapter:
    ch = Chapter(
        "s5",
        "05_grad_authority_era",
        "研究生：权能纪元",
        "simcreative:authority_terminal",
        order_index=4,
        desc=(
            "接入权能硬件、走通「激活成功、终端取物、写入权能」三项见证，并配齐五阶创造资源单元（I–V）；"
            "领取启程包后便可同步开启博士《无尽余晖》升级无尽工作台。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s5", "starter", "领取：权能启程包",
            check="领取",
            icon="simcreative:authority_port",
            deps=["s3:entangled_singularity"],
            desc=(
                "领取一套入门权能演示件：绑定卡、权能端口、权能驱动器、权能终端、创造资源单元 I、空白创造权能单元与一张「无饥」权能卡（所有部件均可重复制作）。\n\n"
                "领完此包即可同步开启博士《无尽余晖》逐级升华四座无尽工作台。"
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
            shape="hexagon", size=2.0, xp_reward=20, min_width=320, pos=(-7.5, 0.0),
        ),
        Node(
            "s5", "hardware", "绑定卡、驱动器与终端",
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
            min_width=320, pos=(-4.5, -2.75),
        ),
        Node(
            "s5", "port", "权能端口",
            items=["simcreative:authority_port"],
            deps=["starter"],
            desc=(
                "学习、激活与写卡都在这里完成：左 6 格放普通物品、权能卡或空白单元（暂放不消耗），"
                "右 6 格放创造资源单元或创造权能单元（有数据的单元只能放右侧）。左键点击空左槽可查看右侧全部进度。"
            ),
            shape="gear", size=1.6, pos=(-4.5, 0.5),
        ),
        Node(
            "s5", "activated", "第一证：激活成功",
            advancement="simcreative:quest/activation_success",
            icon="simcreative:general_disk_5",
            deps=["port"],
            desc=(
                "右槽放创造资源单元，左槽投便宜可再生的普通物品：\n\n"
                "1. 先学满 &e32 个样本&r 进入待激活，此时本批&c立刻暂停&r（剩余堆叠留在左槽）；\n"
                "2. 再次编辑左槽投入（放取、交换或管道自动插入）后开始判定：第一层触发 &e0.01% 起，每次未触发 +0.02%，上限 5%&r（按物品 ID 全服共享累进，触发后清零）；\n"
                "3. 触发后再判终层 &a30% 成功 / 70% 失败重置&r（清空该单元此 ID 进度并冷却 5 秒）。"
            ),
            shape="gear", size=1.7, xp_reward=30, min_width=340, pos=(-1.25, -1.25),
        ),
        Node(
            "s5", "terminal_take", "第二证：终端取物",
            advancement="simcreative:quest/terminal_take",
            icon="simcreative:authority_terminal",
            deps=["activated", "hardware"],
            desc="把激活好的资源单元和绑定卡放进同一奥术 ME 电网的在线驱动器，从权能终端取出一次物品（每取 1 件消耗电网 &e100 AE&r）。",
            shape="gear", size=1.7, xp_reward=25, pos=(3.0, -2.75),
        ),
        Node(
            "s5", "ability_written", "第三证：写入权能卡",
            advancement="simcreative:quest/ability_written",
            icon="simcreative:ability_unit",
            deps=["port"],
            desc="把空白创造权能单元放右槽、权能卡放左槽完成一次成功写入（默认 &e50% 成功&r，成败均消耗 1 张卡）；写好后放入在线驱动器生效。",
            shape="gear", size=1.7, xp_reward=30, pos=(-1.25, 2.75),
        ),
        Node(
            "s5", "disk_1_3", "创造资源单元 I–III",
            items=[
                "simcreative:general_disk_1",
                "simcreative:general_disk_2",
                "simcreative:general_disk_3",
            ],
            icon="simcreative:general_disk_3",
            deps=["port", "s1:analog_circuit", "s4:electronic_circuit", "s4:digital_circuit"],
            desc="容量依次为 &e2 / 4 / 8&r 格（待激活与已激活条目均占格），三阶单元各自独立制作，无需牺牲上一级成品。",
            pos=(-1.25, 0.75),
        ),
        Node(
            "s5", "disk4", "创造资源单元 IV",
            items=["simcreative:general_disk_4"],
            deps=["disk_1_3", "s4:quantum_circuit"],
            desc="容量跃升至 &e16&r 格的高阶创造资源单元，足以收纳一整条主力产线的常用物资。",
            pos=(1.75, 0.75),
        ),
        Node(
            "s5", "disk5", "创造资源单元 V",
            items=["simcreative:general_disk_5"],
            deps=["disk4"],
            desc="单盘可铭刻 &e32&r 种物资的巅峰资源单元，也是铸就最终通用创造单元的重要基石。",
            shape="gear", size=1.7, xp_reward=25, pos=(4.75, 0.75),
        ),
        # ── 5 条侧边提示 ──
        Node(
            "s5", "guide", "内置指南（按 G）",
            check="明白",
            tip_of="starter", icon="simcreative:authority_port", xp_reward=5, pos=(-7.5, 2.25),
            desc="鼠标悬停模拟创造任意物品按 G 可打开四页中文 GuideME 指南，查看方块、概率参数与九种权能。",
        ),
        Node(
            "s5", "tip_learning_flow", "用圆石等廉价物品练手",
            check="明白",
            tip_of="activated", icon="minecraft:cobblestone",
            rewards=[simple_item("minecraft:cobblestone", 64)], xp_reward=10, pos=(1.75, -1.25),
            desc="双层概率综合平均约 400 个样本激活一次；建议给端口接漏斗/管道自动投料，先拿圆石练手。",
        ),
        Node(
            "s5", "reset", "触发一次终层重置",
            advancement="simcreative:activation_reset",
            tip_of="activated", icon="simcreative:general_disk_3", xp_reward=15, pos=(0.5, -0.25),
            desc="终层 70% 失败会清空该单元内此物品 ID 的学习进度并冷却 5 秒（首层触发累进已在触发时清零）。",
        ),
        Node(
            "s5", "tip_terminal", "保持在线与区块加载",
            check="明白",
            tip_of="terminal_take", icon="simcreative:authority_drive", xp_reward=5, pos=(5.25, -2.75),
            desc="驱动器断电、缺频道、奥术控制器停机或区块卸载都会导致目录和权能失效，出门前记得加载机房区块。",
        ),
        Node(
            "s5", "cards_port_only", "权能卡只能走端口写入",
            check="明白",
            tip_of="ability_written", icon="simcreative:module_satiety", xp_reward=5, pos=(1.5, 2.75),
            desc="权能卡不能直接放进驱动器槽位，必须经权能端口写入空白创造权能单元（默认 50% 成功，成败均消耗 1 张卡）。",
        ),
    )
    return ch
