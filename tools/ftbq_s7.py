"""Main Stage 7 (博士后): New Horizon (Finale — 3-tier Authority Cards -> 9x9 Creative Unit)."""

from ftbq_core import Chapter, Node


def build_s7() -> Chapter:
    ch = Chapter(
        "s7",
        "07_postdoc_new_horizon",
        "博士后：新视野",
        "simcreative:creative_unit",
        order_index=6,
        desc=(
            "九重权能随无尽工作台逐阶启封：乘风破雾、履水碎岩、万劫不侵；"
            "待九卡归一，终将在终焉工作台铸就通用创造单元。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s7", "intro", "九重权能，终汇一盘",
            check="确认",
            icon="avaritia:extreme_crafting_table",
            deps=["s6:nether_table"],
            desc=(
                "九张权能卡各司一界法则，随无尽工作台逐步升阶而启封：\n\n"
                "• &e炼狱工坊&r：御风、洞悉、无饥——乘风破夜，饱食无忧\n"
                "• &b终末工坊&r：踏虚、瞬掘、军械——履水崩岩，锋刃长新\n"
                "• &d终焉工坊&r：不朽、复苏、无垢——劫火难侵，死生由己\n\n"
                "权能卡需经权能端口写入空白创造权能单元、放进在线驱动器方可生效；集齐九卡，便能铸就最终的通用创造单元。"
            ),
            shape="hexagon", size=2.0, xp_reward=30, min_width=340, pos=(-4.5, 0.0),
        ),
        # ── 初阶三卡（炼狱工作台） ──
        Node(
            "s7", "module_flight", "权能卡·御风",
            items=["simcreative:module_flight"],
            deps=["intro"],
            desc=(
                "&e「长风借翼，扶摇直上九重云。」&r\n\n"
                "写入创造权能单元并在线生效后，赋予持续的创造模式自由飞行。"
            ),
            shape="gear", size=1.5, xp_reward=20, pos=(-2.0, -2.0),
        ),
        Node(
            "s7", "module_insight", "权能卡·洞悉",
            items=["simcreative:module_insight"],
            deps=["module_flight"],
            desc=(
                "&e「明眸破夜，百步生灵尽入怀。」&r\n\n"
                "赋予常驻夜视，并高亮标记周围 32 格内的所有存活生物。"
            ),
            xp_reward=20, pos=(0.0, -2.0),
        ),
        Node(
            "s7", "module_satiety", "权能卡·无饥",
            items=["simcreative:module_satiety"],
            deps=["module_insight"],
            desc=(
                "&e「玉液常盈，万里奔行不知饥。」&r\n\n"
                "时刻维持满饱食度与饱和度，彻底免受饥饿困扰。"
            ),
            xp_reward=20, pos=(2.0, -2.0),
        ),
        # ── 进阶三卡（终末工作台） ──
        Node(
            "s7", "module_voidstep", "权能卡·踏虚",
            items=["simcreative:module_voidstep"],
            deps=["intro", "s6:end_table", "s4:quantum_circuit"],
            desc=(
                "&b「沧海横行如履地，熔岩信步不沾尘。」&r\n\n"
                "可在水面与岩浆表面如履平地，按住潜行即可正常下沉。"
            ),
            shape="gear", size=1.5, xp_reward=25, pos=(-2.0, 0.0),
        ),
        Node(
            "s7", "module_instant", "权能卡·瞬掘",
            items=["simcreative:module_instant_mine"],
            deps=["module_voidstep"],
            desc=(
                "&b「一念崩山，万仞顽岩应手落。」&r\n\n"
                "左键瞬间破除方块并正常掉落，无视工具种类与方块硬度。"
            ),
            xp_reward=25, pos=(0.0, 0.0),
        ),
        Node(
            "s7", "module_armament", "权能卡·军械",
            items=["simcreative:module_armament"],
            deps=["module_instant"],
            desc=(
                "&b「神兵自砺不生锈，矢去无竭戟自归。」&r\n\n"
                "自动修复随身装备耐久；弓箭不耗箭矢，弩箭返还弹药，掷出的三叉戟自动飞回手中。"
            ),
            xp_reward=25, pos=(2.0, 0.0),
        ),
        # ── 至高三卡（终焉工作台） ──
        Node(
            "s7", "module_invulnerable", "权能卡·不朽",
            items=["simcreative:module_invulnerable"],
            deps=["intro", "s6:infinity_ingot"],
            desc=(
                "&d「万劫加身如拂袖，金身不坏傲星穹。」&r\n\n"
                "免疫一切常规伤害（无视无敌的特殊伤害除外）。"
            ),
            shape="gear", size=1.6, xp_reward=30, pos=(-2.0, 2.0),
        ),
        Node(
            "s7", "module_revival", "权能卡·复苏",
            items=["simcreative:module_revival"],
            deps=["module_invulnerable"],
            desc=(
                "&d「枯木逢春生不息，绝处回澜再续命。」&r\n\n"
                "每秒持续回复生命，遭遇致命一击时免死并瞬间回满（冷却 5 分钟）。"
            ),
            xp_reward=30, pos=(0.0, 2.0),
        ),
        Node(
            "s7", "module_purity", "权能卡·无垢",
            items=["simcreative:module_purity"],
            deps=["module_revival"],
            desc=(
                "&d「水火不侵雷电散，百毒难染一身清。」&r\n\n"
                "免疫摔落、火焰、溺水、冰冻与雷击等环境伤害，并持续净化一切负面状态。"
            ),
            xp_reward=30, pos=(2.0, 2.0),
        ),
        # ── 九卡归一：通用创造单元 ──
        Node(
            "s7", "final_craft", "通用创造单元",
            advancement="simcreative:quest/general_creative_crafted",
            icon="simcreative:creative_unit",
            deps=["module_satiety", "module_armament", "module_purity", "s5:disk5"],
            desc=(
                "&d「九权归位，万象同源；星之篇章，于此启新。」&r\n\n"
                "在终焉工作台亲手锻造出这枚最终的 &d&n通用创造单元&r。\n\n"
                "将它置入在线权能驱动器，权能终端便为你敞开全部原版与模组的创造图鉴——自此，星海万物尽在掌中。"
            ),
            shape="hexagon", size=3.0, xp_reward=200, min_width=340, pos=(4.75, 0.0),
        ),
        # ── 2 条侧边提示 ──
        Node(
            "s7", "tip_hand_craft", "须亲手锻造",
            check="明白",
            tip_of="intro", icon="minecraft:crafting_table", xp_reward=5, pos=(-4.5, -2.25),
            desc="终局见证只认可亲手在工作台合成出的成品，指令获取、创造拿取或他人转交均不会触发。",
        ),
        Node(
            "s7", "tip_after", "星海未尽",
            check="明白",
            tip_of="final_craft", icon="avaritia:infinity_ingot", xp_reward=5, pos=(4.75, -2.5),
            desc="主线之外，左侧科技与魔法支线还有仓储工具、气动无人机、Oritech、新生魔艺、植物魔法与星外奇物等待探索。",
        ),
    )
    return ch
