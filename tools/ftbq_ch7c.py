"""Side Chapter: Relics, Artifacts and Cataclysm Exploration (optional)."""

from ftbq_core import Chapter, Node


def build_ch7c() -> Chapter:
    ch = Chapter(
        "ch7c",
        "15_relics_and_wonders",
        "星外奇物与遗迹探索",
        "relics:chorus_staff",
        order_index=10,
        desc="Relics 遗物、Artifacts 饰品与灾变寻路之眼收集线，拿到过一次即点亮。",
        optional=True,
        default_shape="diamond",
        bilateral=True,
    )
    ch.add(
        Node(
            "ch7c", "wonder_hub", "遗迹与奇物",
            check="开启",
            icon="relics:chorus_staff",
            deps=["s1:steel_casing"],
            desc="三条探索线互不阻塞；找地牢与灾变结构可配合结构罗盘。",
            shape="hexagon", size=1.8,
        ),
        # ── Relics ──
        Node(
            "ch7c", "relic_hub", "Relics 遗物",
            check="确认",
            icon="relics:jellyfish_necklace",
            deps=["wonder_hub"],
            desc="从地牢与遗迹宝箱开出，穿戴后可消耗经验升级各项能力。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch7c", "hunting_belt", "狩猎腰带",
            items=["relics:hunting_belt"],
            deps=["relic_hub"],
            desc="穿戴后可提升对被动生物的掉落或提供驯服伙伴增益的遗物腰带。",
        ),
        Node(
            "ch7c", "kinetic_belt", "动能腰带",
            items=["relics:kinetic_belt"],
            deps=["hunting_belt"],
            desc="通过持续奔跑积攒动能、强化移动与冲击效果的遗物腰带。",
        ),
        Node(
            "ch7c", "jellyfish_necklace", "水母项链",
            items=["relics:jellyfish_necklace"],
            deps=["relic_hub"],
            desc="水下探索向遗物，提供游泳加速并在受击时电击附近敌人。",
        ),
        Node(
            "ch7c", "ghostly_mantle", "幽灵披风",
            items=["relics:ghostly_mantle"],
            deps=["jellyfish_necklace"],
            desc="可短暂进入隐身状态、降低被怪物发现概率的遗物披风。",
        ),
        Node(
            "ch7c", "chorus_staff", "紫颂法杖",
            items=["relics:chorus_staff"],
            deps=["relic_hub"],
            desc="可定向短距传送的遗物法杖，翻地形和进出地牢都很方便。",
        ),
        Node(
            "ch7c", "piglin_mask", "猪灵面具",
            items=["relics:piglin_mask"],
            deps=["chorus_staff"],
            desc="戴上后下界猪灵默认保持中立，不用为了防仇恨特意占一格金甲。",
        ),
        Node(
            "ch7c", "roller_skate", "轮滑鞋",
            items=["relics:roller_skate"],
            deps=["relic_hub"],
            desc="持续奔跑会不断提速的遗物靴子，长距离跑图很实用。",
        ),
        Node(
            "ch7c", "shield_of_retaliation", "反击之盾",
            items=["relics:shield_of_retaliation"],
            deps=["roller_skate"],
            desc="格挡攻击后可反弹或释放蓄能反击伤害的遗物盾牌。",
        ),
        # ── Artifacts ──
        Node(
            "ch7c", "artifact_hub", "Artifacts 饰品",
            check="确认",
            icon="artifacts:crystal_heart",
            deps=["wonder_hub"],
            desc="宝箱、营地或宝箱怪掉落的饰品，装进 Curios 饰品栏生效。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch7c", "crystal_heart", "生命水晶",
            items=["artifacts:crystal_heart"],
            deps=["artifact_hub"],
            desc="装备后直接增加最大生命上限。",
        ),
        Node(
            "ch7c", "running_shoes", "跑鞋",
            items=["artifacts:running_shoes"],
            deps=["crystal_heart"],
            desc="提高疾跑移速并附带自动跨格，前期跑图很顺手。",
        ),
        Node(
            "ch7c", "night_goggles", "夜视仪",
            items=["artifacts:night_vision_goggles"],
            deps=["artifact_hub"],
            desc="装在头部饰品栏提供常驻夜视，下矿省去大量火把。",
        ),
        Node(
            "ch7c", "cloud_bottle", "云朵瓶",
            items=["artifacts:cloud_in_a_bottle"],
            deps=["night_goggles"],
            desc="提供一次空中二段跳，同时能用来抵消部分摔落高度。",
        ),
        Node(
            "ch7c", "fire_gauntlet", "烈火手套",
            items=["artifacts:fire_gauntlet"],
            deps=["artifact_hub"],
            desc="让近战攻击自带火焰附加效果。",
        ),
        Node(
            "ch7c", "warp_drive", "传送腰带",
            items=["artifacts:warp_drive"],
            deps=["fire_gauntlet"],
            desc="消耗饥饿值向准星位置瞬移的位移饰品。",
        ),
        Node(
            "ch7c", "chorus_totem", "紫颂图腾",
            items=["artifacts:chorus_totem"],
            deps=["artifact_hub"],
            desc="受到致命伤害时有概率触发随机传送保命。",
        ),
        # ── Cataclysm Exploration ──
        Node(
            "ch7c", "cataclysm_hub", "灾变寻路之眼",
            check="确认",
            icon="cataclysm:cursed_eye",
            deps=["wonder_hub"],
            desc="四枚寻路之眼用于定位灾变 Boss 建筑，配合第二阶段收集灾变唱片。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch7c", "cursed_eye", "诅咒之眼",
            items=["cataclysm:cursed_eye"],
            deps=["cataclysm_hub"],
            desc="右键抛出，指引前往冰霜监狱（咒翼灵骸）。",
        ),
        Node(
            "ch7c", "flame_eye", "烈焰之眼",
            items=["cataclysm:flame_eye"],
            deps=["cataclysm_hub"],
            desc="右键抛出，指引前往下界烈焰竞技场（焰魔）。",
        ),
        Node(
            "ch7c", "mech_eye", "机械之眼",
            items=["cataclysm:mech_eye"],
            deps=["cataclysm_hub"],
            desc="右键抛出，指引前往古代工厂（先驱者）。",
        ),
        Node(
            "ch7c", "abyss_eye", "深渊之眼",
            items=["cataclysm:abyss_eye"],
            deps=["cataclysm_hub"],
            desc="右键抛出，指引前往深海沉没之城（利维坦）。",
        ),
        Node(
            "ch7c", "void_core", "虚空核心",
            items=["cataclysm:void_core"],
            deps=["cursed_eye", "flame_eye", "mech_eye", "abyss_eye"],
            desc="击败末影守卫掉落的虚空核心，用来制作末影守卫系的强力武器与防具。",
            shape="hexagon", size=1.8, xp_reward=40,
        ),
    )
    return ch
