"""Chapter 3: The Authority Era (simcreative learning, activation, writing and witnesses)."""

from ftbq_core import Chapter, Node, simple_item


def build_ch3() -> Chapter:
    ch = Chapter(
        "ch3",
        "07_authority_era",
        "第七章：权能纪元",
        "simcreative:authority_terminal",
        order_index=6,
        desc=(
            "领取权能启程包，把四件权能硬件接入奥术 ME 电网，用现代工业化四级电路做出五阶创造资源单元，"
            "并走通「激活成功、终端取物、写入权能」三项隐藏见证。随后进入第八章《无尽余晖》逐级升级无尽工作台。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch3", "starter", "领取：权能启程包",
            check="领取首套权能演示装备",
            icon="simcreative:authority_port",
            deps=["ch2b:entangled_singularity"],
            desc=(
                "勾选后领取一套入门演示件：权能绑定卡、权能端口、权能驱动器、权能终端、创造资源单元 I、空白创造权能单元，"
                "以及一张「无饥」权能卡。所有部件都有配方可重复制作，用来先跑通整套流程。"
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
            shape="hexagon", size=2.0, xp_reward=20, min_width=300,
        ),
        Node(
            "ch3", "binding", "权能绑定卡",
            items=["simcreative:binding_card"],
            deps=["starter"],
            desc="手持右键绑定自己（默认消耗 30 级经验，可依次绑定多名玩家），放进在线权能驱动器右侧卡槽后，同电网内共享授权。",
        ),
        Node(
            "ch3", "drive", "权能驱动器",
            items=["simcreative:authority_drive"],
            deps=["binding"],
            desc="左侧 10 槽放创造资源单元或创造权能单元，右侧单槽放绑定卡。同一奥术 ME 电网内所有在线驱动器的数据自动合并共享。",
        ),
        Node(
            "ch3", "terminal", "权能终端",
            items=["simcreative:authority_terminal"],
            deps=["drive"],
            desc="装在 &d奥术 ME 线缆&r 上，打开原版创造物品栏界面。普通情况下只显示已激活或待激活物品对应页签（待激活灰显不可取）；放入通用创造单元后开放全部页签。",
        ),
        Node(
            "ch3", "port", "权能端口",
            items=["simcreative:authority_port"],
            deps=["starter"],
            desc="学习、激活与写卡都在这里完成：左 6 格投普通物品或权能卡，右 6 格放创造资源单元或空白创造权能单元。左键点击空左槽可查看右侧全部单元进度。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch3", "disk1", "创造资源单元 I",
            items=["simcreative:general_disk_1"],
            deps=["port", "ch1:analog_circuit"],
            desc="容量 2（&aMI 模拟电路 LV ×1&r + 1k 存储组件），按具体物品 ID 记录，待激活与已激活条目共同占格。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch3", "disk2", "创造资源单元 II",
            items=["simcreative:general_disk_2"],
            deps=["disk1", "ch1b:electronic_circuit"],
            desc="容量 4（&aMI 电子电路 MV ×1&r + 4k 存储组件）。五级资源单元均为独立配方，不消耗上一级单元。",
        ),
        Node(
            "ch3", "disk3", "创造资源单元 III",
            items=["simcreative:general_disk_3"],
            deps=["disk2", "ch1b:digital_circuit"],
            desc="容量 8（&aMI 数字电路 HV ×1&r + 16k 存储组件）。",
        ),
        Node(
            "ch3", "disk4", "创造资源单元 IV",
            items=["simcreative:general_disk_4"],
            deps=["disk3", "ch1b:quantum_circuit"],
            desc="容量 16（&aMI 量子电路 ×1&r + 64k 存储组件）。",
        ),
        Node(
            "ch3", "disk5", "创造资源单元 V",
            items=["simcreative:general_disk_5"],
            deps=["disk4"],
            desc="容量 32（&aMI 量子电路 ×2&r + 量子纠缠奇点 ×2 + 256k 存储组件）。最高级资源单元，终局通用创造单元需要 4 个。",
            shape="gear", size=1.6, xp_reward=25,
        ),
        Node(
            "ch3", "activated", "第一证：激活成功",
            advancement="simcreative:quest/activation_success",
            icon="simcreative:general_disk_5",
            deps=["port"],
            desc=(
                "在权能端口右槽放创造资源单元，左槽投入便宜可再生的普通物品：\n\n"
                "先累计学满 &e32 个样本&r 进入待激活并立即暂停本批（剩余物品留在左槽）；"
                "再次编辑左槽投入（手动放取或自动输入）后才会开始激活判定——先按 &e0.01% 起、每次未触发 +0.02%、上限 5%&r "
                "判定是否触发激活（按物品 ID 全服共享累进），触发后再判定终层 &a30% 成功 / 70% 重置&r（重置清空进度并冷却 5 秒）。"
            ),
            shape="gear", size=1.8, xp_reward=30, min_width=320,
        ),
        Node(
            "ch3", "terminal_take", "第二证：终端取物",
            advancement="simcreative:quest/terminal_take",
            icon="simcreative:authority_terminal",
            deps=["activated", "terminal"],
            desc=(
                "把激活好的资源单元和绑定卡放进同一奥术 ME 电网的在线驱动器，从权能终端取出一次物品。\n\n"
                "默认每取 1 件消耗已授权电网 &e100 AE&r（具体代价可在 `gameplay.json` 配置）。"
            ),
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "ch3", "ability_written", "第三证：写入权能卡",
            advancement="simcreative:quest/ability_written",
            icon="simcreative:ability_unit",
            deps=["port"],
            desc=(
                "把启程包送的「空白创造权能单元」放端口右槽、「无饥权能卡」放左槽，完成一次成功写入（默认 50% 成功，无论成败均消耗 1 张卡）。\n\n"
                "写好后插入在线权能驱动器即生效；三证与五阶资源单元齐备后，进入第八章《无尽余晖》。"
            ),
            shape="gear", size=1.8, xp_reward=30,
        ),
        # ── 6 条侧边提示 ──
        Node(
            "ch3", "guide", "内置指南（按 G）",
            check="了解可按 G 打开 GuideME 指南",
            tip_of="starter", icon="simcreative:authority_port", xp_reward=5,
            desc="鼠标悬停本模组任意物品按 G 即可打开四页中文 GuideME 指南，随时查阅方块用法、概率规则和九种权能效果。",
        ),
        Node(
            "ch3", "tip_units", "查进度与容量规则",
            check="了解端口查询与容量占用",
            tip_of="disk1", icon="simcreative:general_disk_2", xp_reward=5,
            desc="左键点击权能端口空的左槽可在聊天栏查看右侧所有单元的学习/待激活/已激活进度；待激活与已激活条目都会占用单元容量。",
        ),
        Node(
            "ch3", "tip_learning_flow", "先用廉价物品练手",
            check="了解双层激活概率与自动供料",
            tip_of="activated", icon="minecraft:cobblestone",
            rewards=[simple_item("minecraft:cobblestone", 64)], xp_reward=10,
            desc="第一层触发累进只影响是否进入终层判定，终层仍按 30% 成功 / 70% 重置计算，综合平均约 400 个样本激活一次。建议先拿圆石等廉价物品配合管道自动投料练手。",
        ),
        Node(
            "ch3", "reset", "触发一次终层重置",
            advancement="simcreative:activation_reset",
            tip_of="activated", icon="simcreative:general_disk_3", xp_reward=15,
            desc="终层 70% 失败会清空该单元内该物品 ID 的学习进度并进入 5 秒冷却（第一层触发累进已在触发时清零）。",
        ),
        Node(
            "ch3", "tip_terminal", "保持在线与区块加载",
            check="了解离线会使权能失效",
            tip_of="terminal_take", icon="simcreative:authority_drive", xp_reward=5,
            desc="驱动器断电、缺频道、奥术控制器停机或区块卸载都会导致目录和权能立刻失效，出门前记得给机房做好区块加载。",
        ),
        Node(
            "ch3", "cards_port_only", "权能卡需经端口写入",
            check="了解权能卡不直接插驱动器",
            tip_of="ability_written", icon="simcreative:module_satiety", xp_reward=5,
            desc="权能卡不能直接放进驱动器，必须通过权能端口写入空白创造权能单元（默认 50% 成功，成败均消耗 1 张卡）。",
        ),
    )
    return ch
