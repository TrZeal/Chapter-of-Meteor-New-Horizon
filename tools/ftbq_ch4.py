"""Main Chapter 9: New Horizon (hard finale: 3-tier Authority Cards -> 9x9 Creative Unit)."""

from ftbq_core import Chapter, Node


def build_ch4() -> Chapter:
    ch = Chapter(
        "ch4",
        "09_new_horizon",
        "第九章：新视野",
        "simcreative:creative_unit",
        order_index=8,
        desc=(
            "九张权能卡按强度分属炼狱（5×5）、终末（7×7）与终焉（9×9）三级工作台；"
            "集齐九张卡后，配合 4 个 V 级创造资源单元、2 个创造权能单元与无尽/量子材料，在 9×9 终焉工作台合成通用创造单元。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch4", "intro", "三梯队权能卡总览",
            check="了解九张权能卡对应的工作台梯队",
            icon="avaritia:extreme_crafting_table",
            deps=["ch8:infinity_ingot"],
            desc=(
                "九张权能卡按实用与强度分为三档，分别在不同等级的无尽工作台合成：\n\n"
                "• &e第三梯队（炼狱工作台 5×5，前期即可做）&r：御风、洞悉、无饥\n"
                "• &b第二梯队（终末工作台 7×7，中高阶）&r：踏虚、瞬掘、军械\n"
                "• &d第一梯队（终焉工作台 9×9，顶级 OP）&r：不朽、复苏、无垢"
            ),
            shape="hexagon", size=2.0, xp_reward=30, min_width=320,
        ),
        # ── 第三梯队：炼狱工作台（5×5，tier 2，前期即可做） ──
        Node(
            "ch4", "module_flight", "权能卡·御风（第三梯队）",
            items=["simcreative:module_flight"],
            deps=["intro"],
            desc=(
                "【炼狱工作台 5×5】持续创造飞行。\n\n"
                "框架只需下界之星、钻石、黑曜石、烈焰棒，搭配羽毛 ×6 + 幻翼膜 + 烟花火箭，前期造出炼狱工作台就能直接做。"
            ),
            shape="gear", size=1.5, xp_reward=20,
        ),
        Node(
            "ch4", "module_insight", "权能卡·洞悉（第三梯队）",
            items=["simcreative:module_insight"],
            deps=["module_flight"],
            desc=(
                "【炼狱工作台 5×5】持续夜视，并高亮周围 32 格内存活生物。\n\n"
                "专属材料：荧石 ×6 + 末影之眼 + 望远镜。"
            ),
            xp_reward=20,
        ),
        Node(
            "ch4", "module_satiety", "权能卡·无饥（第三梯队）",
            items=["simcreative:module_satiety"],
            deps=["module_insight"],
            desc=(
                "【炼狱工作台 5×5】维持满饱食度与饱和度，免疫饥饿掉血。\n\n"
                "专属材料：金胡萝卜 ×6 + 金苹果 + 蛋糕。"
            ),
            xp_reward=20,
        ),
        # ── 第二梯队：终末工作台（7×7，tier 3） ──
        Node(
            "ch4", "module_voidstep", "权能卡·踏虚（第二梯队）",
            items=["simcreative:module_voidstep"],
            deps=["intro"],
            desc=(
                "【终末工作台 7×7】可在水面与岩浆表面行走，潜行正常下沉。\n\n"
                "框架：钻石晶格 ×8 + 水晶矩阵锭 ×8 + 下界合金锭 ×4 + 下界之星 ×4 + 工程处理器 ×4 + MI 量子电路 ×4；"
                "专属材料：末影之眼 ×8 + 量子纠缠奇点 + 奇点 + 下界合金靴子。"
            ),
            shape="gear", size=1.5, xp_reward=25,
        ),
        Node(
            "ch4", "module_instant", "权能卡·瞬掘（第二梯队）",
            items=["simcreative:module_instant_mine"],
            deps=["module_voidstep"],
            desc=(
                "【终末工作台 7×7】左键瞬间破坏方块并正常掉落，不限工具与方块硬度。\n\n"
                "专属材料：&aMI 钛板 ×8&r + 工程处理器 + 信标 + 下界合金镐。"
            ),
            xp_reward=25,
        ),
        Node(
            "ch4", "module_armament", "权能卡·军械（第二梯队）",
            items=["simcreative:module_armament"],
            deps=["module_instant"],
            desc=(
                "【终末工作台 7×7】自动修复背包装备；弓不耗箭、弩返弹药、三叉戟自动飞回。\n\n"
                "专属材料：下界合金锭 ×8 + 灾变炎魔锭 + 三叉戟 + 下界合金剑。"
            ),
            xp_reward=25,
        ),
        # ── 第一梯队：终焉工作台（9×9，tier 4，顶级 OP） ──
        Node(
            "ch4", "module_invulnerable", "权能卡·不朽（第一梯队）",
            items=["simcreative:module_invulnerable"],
            deps=["intro"],
            desc=(
                "【终焉工作台 9×9】免疫常规伤害（无视无敌的伤害除外）。\n\n"
                "八角星徽框架（水晶矩阵锭 ×20、中子锭 ×12、钻石晶格 ×8、中子齿轮 ×4、MI 量子电路 ×4、无尽锭 ×4、无尽催化剂 ×1）+ 下界合金锭 ×8 + 下界之星 ×4 + 灾变凋灵合金锭 ×4。"
            ),
            shape="gear", size=1.6, xp_reward=30,
        ),
        Node(
            "ch4", "module_revival", "权能卡·复苏（第一梯队）",
            items=["simcreative:module_revival"],
            deps=["module_invulnerable"],
            desc=(
                "【终焉工作台 9×9】每秒持续回血，受到致命伤时免死并回满（5 分钟冷却）。\n\n"
                "八角星徽无尽框架 + 金苹果 ×8 + 绿宝石块 ×4 + 不死图腾 ×4。"
            ),
            xp_reward=30,
        ),
        Node(
            "ch4", "module_purity", "权能卡·无垢（第一梯队）",
            items=["simcreative:module_purity"],
            deps=["module_revival"],
            desc=(
                "【终焉工作台 9×9】免疫摔落、火焰、溺水、冰冻、闪电等环境伤害，并持续清除负面状态。\n\n"
                "八角星徽无尽框架 + 恶魂之泪 ×8 + 钻石块 ×4 + 灾变咒魂锭 ×4。"
            ),
            xp_reward=30,
        ),
        # ── 九卡归一：9×9 终焉工作台满格合成通用创造单元 ──
        Node(
            "ch4", "final_craft", "亲手合成：通用创造单元",
            advancement="simcreative:quest/general_creative_crafted",
            icon="simcreative:creative_unit",
            deps=["module_satiety", "module_armament", "module_purity"],
            desc=(
                "在 &d9×9 终焉工作台&r 填满 81 格，亲手合成终局物品 &d&n通用创造单元&r。\n\n"
                "核心材料：&e全部 9 张权能卡各 ×1&r + &b创造资源单元 V ×4&r + &d创造权能单元 ×2&r；"
                "外围材料：无尽锭 ×20、无尽催化剂 ×12、MI 量子电路 ×10、水晶矩阵 ×8、中子齿轮 ×8、量子纠缠奇点 ×4、奥术 ME 控制器 ×2、量子机器外壳 ×2。\n\n"
                "放入在线奥术 ME 权能驱动器后，权能终端将开放全部原版与模组创造页签。"
            ),
            shape="hexagon", size=3.0, xp_reward=200, min_width=340,
        ),
        # ── 2 条侧边提示 ──
        Node(
            "ch4", "tip_hand_craft", "仅认亲手合成",
            check="了解毕业进度只认亲手工作台合成",
            tip_of="intro", icon="minecraft:crafting_table", xp_reward=5,
            desc="终局见证监听真实的玩家合成事件，/give、创造模式拿取或别人丢给你都不会触发完成。",
        ),
        Node(
            "ch4", "tip_after", "通关后支线内容",
            check="了解通关后可继续游玩的可选章节",
            tip_of="final_craft", icon="avaritia:infinity_ingot", xp_reward=5,
            desc="主线通关后还可以继续清完《实用仓储与生存工具》《Oritech》《新生魔艺》《植物魔法》《星外奇物》以及无尽套装备收集。",
        ),
    )
    return ch
