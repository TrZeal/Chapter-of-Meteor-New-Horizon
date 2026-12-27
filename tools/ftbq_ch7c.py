"""Side Chapter: Relics, Artifacts and Cataclysm Exploration (optional full tutorial)."""

from ftbq_core import Chapter, Node


def build_ch7c() -> Chapter:
    ch = Chapter(
        "ch7c",
        "15_relics_and_wonders",
        "星外奇物与遗迹探索",
        "relics:jellyfish_necklace",
        order_index=14,
        desc=(
            "野外探索与饰品养成指南：涵盖 Relics 遗物养成机制、Artifacts 宝箱怪饰品体系，"
            "以及 Cataclysm 灾变四大寻路之眼与 Boss 召唤攻略。"
        ),
        optional=True,
        default_shape="diamond",
        bilateral=True,
    )
    ch.add(
        Node(
            "ch7c", "wonder_hub", "遗迹探索与奇物指南",
            check="开启",
            icon="relics:jellyfish_necklace",
            deps=["s1:steel_casing"],
            desc=(
                "本章汇总本包的三条独立探索收集线，彼此不卡进度，拿到过一次即点亮：\n\n"
                "1、&dRelics 遗物&r：带独立技能树与星级品质的可升级神装；\n"
                "2、&bArtifacts 饰品&r：即戴即用的强力被动饰品，装进饰品栏不占护甲位；\n"
                "3、&cCataclysm 灾变 Boss&r：用寻路之眼定位巨型地牢并召唤 Boss（本包灾变 Boss 均 &e100% 必掉唱片&r，正好对接初中阶段进度）。\n\n"
                "&a跑图贴士&r：找特定地牢建筑可配合&e结构罗盘&r，找特定群系可配合&a自然罗盘&r。"
            ),
            shape="hexagon", size=1.8, min_width=360,
        ),
        # ── Relics ──
        Node(
            "ch7c", "relic_hub", "Relics 遗物养成教程",
            check="确认",
            icon="relics:jellyfish_necklace",
            deps=["wonder_hub"],
            desc=(
                "Relics 遗物多藏在各类地牢、神殿、沉船、堡垒和村庄宝箱里，装进 &eCurios 饰品栏&r 生效。\n\n"
                "&a核心养成机制&r：\n"
                "1、&b解锁研究&r：刚开出的遗物部分能力处于锁定状态，放进&e研究台&r（或按物品提示右键打开详情页）消耗经验即可研究解锁；\n"
                "2、&e实战升级&r：穿戴使用遗物技能会自动攒技能经验，攒满后花经验等级升级，数值会成倍变强；\n"
                "3、&d重铸品质&r：在研究台还能花经验重骰或锁定提升各项属性的星级（最高 5 星），后期能养出极其离谱的毕业饰品。"
            ),
            shape="gear", size=1.5, min_width=360,
        ),
        Node(
            "ch7c", "hunting_belt", "狩猎腰带",
            items=["relics:hunting_belt"],
            deps=["relic_hub"],
            desc=(
                "畜牧与驯宠向遗物腰带（装在腰带饰品槽）。\n\n"
                "戴上后可以提升对被动动物的战利品产出，并强化已驯服伙伴（狼、猫等）的战斗属性；前期缺皮革、羽毛或想带着狼群探险时顺手戴着收益很不错。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "kinetic_belt", "动能腰带",
            items=["relics:kinetic_belt"],
            deps=["hunting_belt"],
            desc=(
                "高机动冲锋向遗物腰带：持续疾跑或移动时会不断积攒动能槽，升级技能后能将积蓄的动能转化为更快的冲刺与冲撞爆发。\n\n"
                "配合轮滑鞋或跑鞋这类提速饰品，跑图手感极其丝滑。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "jellyfish_necklace", "水母项链",
            items=["relics:jellyfish_necklace"],
            deps=["relic_hub"],
            desc=(
                "水下探索神级遗物（装在项链饰品槽），多在海底遗迹与沉船宝箱开出。\n\n"
                "入水后自动赋予高速游泳与水下优势，受到敌人攻击时还会放出电流麻痹并反伤周边目标；下海找深渊沉没之城时戴上它能省下大量水肺药水。"
            ),
            min_width=330,
        ),
        Node(
            "ch7c", "ghostly_mantle", "幽灵披风",
            items=["relics:ghostly_mantle"],
            deps=["jellyfish_necklace"],
            desc=(
                "潜行隐身向遗物披风（装在背部饰品槽）：可触发短暂隐身并大幅降低被怪物发现的概率。\n\n"
                "前期装备还没成型、只想摸进危险地牢开宝箱搜刮物资时，开隐身绕开怪群非常好用。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "chorus_staff", "弹簧靴",
            items=["relics:springy_boot"],
            deps=["relic_hub"],
            desc=(
                "高机动弹跳向遗物靴子（装在足部饰品槽）：蓄力或跳跃时可弹出惊人高度并减免摔落伤害。\n\n"
                "升级弹跳高度与蓄力效率后，在复杂地形和巨型地牢里纵跃翻越非常顺手（注：穿墙与时停类超模遗物已为平衡禁用）。"
            ),
            min_width=330,
        ),
        Node(
            "ch7c", "piglin_mask", "猪灵面具",
            items=["relics:piglin_mask"],
            deps=["chorus_staff"],
            desc=(
                "下界探索必备遗物（装在头部饰品槽）：戴上后下界猪灵默认对你保持中立，再也不用为了防仇恨特意穿一件脆弱的金甲。\n\n"
                "升级后还带与猪灵互动相关的额外增益，进下界堡垒掏箱子轻松很多。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "roller_skate", "轮滑鞋",
            items=["relics:roller_skate"],
            deps=["relic_hub"],
            desc=(
                "装在足部饰品槽的加速遗物：只要持续奔跑就会不断叠加移速倍率，在平地和长桥上能滑出极高速度。\n\n"
                "&e使用提示&r：高速滑行时惯性较大，在悬崖边或下界岩浆湖附近记得提前松手刹车。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "shield_of_retaliation", "反击之盾",
            items=["relics:shield_of_retaliation"],
            deps=["roller_skate"],
            desc=(
                "副手举盾防反型遗物：成功格挡敌人攻击后会积蓄反击充能，松开或触发时能把蓄满的能量爆发射出重创周围敌人。\n\n"
                "打高攻灾变 Boss 或清理密集怪群时，配合升级后的格挡上限与反伤倍率容错极高。"
            ),
            min_width=330,
        ),
        # ── Artifacts ──
        Node(
            "ch7c", "artifact_hub", "Artifacts 饰品寻宝教程",
            check="确认",
            icon="artifacts:crystal_heart",
            deps=["wonder_hub"],
            desc=(
                "Artifacts 提供几十种风格迥异的实用饰品，同样装在 &eCurios 饰品栏&r 里即戴即生效，且大多数饰品支持在背包里右键关闭/开启效果或隐藏外观。\n\n"
                "&e主要获取渠道&r：\n"
                "1、地下随机生成的&b地下露营地&r（有床、熔炉、矿车和宝箱，下矿听见奇特动静或看到木头结构可以挖过去）；\n"
                "2、&c警惕宝箱怪！&r 营地里的箱子有一半是伪装的宝箱怪（靠得很近或右键打开就会扑过来咬人），但它血厚攻高、&a击败必掉 1 件 Artifacts 饰品&r；\n"
                "3、原版各类遗迹、村庄与地牢宝箱也有几率开出。"
            ),
            shape="gear", size=1.5, min_width=360,
        ),
        Node(
            "ch7c", "crystal_heart", "生命水晶",
            items=["artifacts:crystal_heart"],
            deps=["artifact_hub"],
            desc=(
                "装进饰品栏直接常驻增加一大截最大生命上限，简单粗暴。\n\n"
                "前中期打灾变 Boss 或进高压地牢前戴上它，瞬间多出半排红心，性价比极高。"
            ),
            min_width=300,
        ),
        Node(
            "ch7c", "running_shoes", "跑鞋",
            items=["artifacts:running_shoes"],
            deps=["crystal_heart"],
            desc=(
                "装在足部饰品槽后显著提高疾跑速度，并附带&e自动迈上一格台阶&r（走台阶不用一直按空格跳）。\n\n"
                "前期没有飞行权能之前，跑鞋基本是戴上就不想摘下来的探索神器。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "night_goggles", "夜视仪",
            items=["artifacts:night_vision_goggles"],
            deps=["artifact_hub"],
            desc=(
                "装在头部饰品槽即可常驻夜视效果，下矿洞、探海底遗迹与逛黑暗地牢完全不用一路插火把。\n\n"
                "在物品栏对着夜视仪可切换开关，白天觉得太亮可以随手关掉。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "cloud_bottle", "云朵瓶",
            items=["artifacts:cloud_in_a_bottle"],
            deps=["night_goggles"],
            desc=(
                "装在腰带/饰品槽后赋予一次&b空中二段跳&r：不仅能直接跳上三格高台，从高处坠落快落地前再按一下空格还能重置摔落距离，关键时刻保命。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "fire_gauntlet", "烈火手套",
            items=["artifacts:fire_gauntlet"],
            deps=["artifact_hub"],
            desc=(
                "装在手部饰品槽后，你的所有近战攻击都会自动附带火焰灼烧效果。\n\n"
                "前期打动物能直接出熟肉，省去随身带熔炉烤肉的麻烦，打怪也能多蹭一截持续灼伤。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "warp_drive", "传送腰带",
            items=["artifacts:warp_drive"],
            deps=["fire_gauntlet"],
            desc=(
                "装在腰带饰品槽后，按住快捷键（或触发条件）即可消耗少量饥饿值向准星位置瞬移。\n\n"
                "遇到岩浆沟、悬崖或怪群包围时用来拉扯走位非常灵活，记得背包常备食物。"
            ),
            min_width=320,
        ),
        Node(
            "ch7c", "chorus_totem", "紫颂图腾",
            items=["artifacts:chorus_totem"],
            deps=["artifact_hub"],
            desc=(
                "被动保命饰品：受到致命伤害时有高概率免死并像吃紫颂果一样随机传送到附近安全位置。\n\n"
                "进灾变地牢或下界探险时占一个饰品格，能救下不少翻车瞬间。"
            ),
            min_width=320,
        ),
        # ── Cataclysm Exploration ──
        Node(
            "ch7c", "cataclysm_hub", "灾变寻路与 Boss 攻略",
            check="确认",
            icon="cataclysm:cursed_eye",
            deps=["wonder_hub"],
            desc=(
                "Cataclysm（灾变）在主世界、下界与末地隐藏了数座巨型 Boss 建筑，用对应的&e寻路之眼&r右键抛出即可跟着飞行的轨迹找到方向（寻路之眼不会碎裂，可反复使用）。\n\n"
                "&a本包改动提示&r：击败各座建筑里的灾变 Boss 均 &e100% 必掉对应唱片&r，用来在初中阶段合成「外星唱片」点化无瑕赛特斯母岩，再也不用为了刷一张唱片满世界反复拆地牢。"
            ),
            shape="gear", size=1.5, min_width=360,
        ),
        Node(
            "ch7c", "cursed_eye", "诅咒之眼（冰霜监狱 / 咒翼灵骸）",
            items=["cataclysm:cursed_eye"],
            deps=["cataclysm_hub"],
            desc=(
                "在主世界右键抛出，指引前往雪原群系的&b冰霜监狱&r。\n\n"
                "&eBoss 攻略&r：监狱深处镇守着「咒翼灵骸」（Maledictus），擅长高速戟击、跃斩与冰霜范围技，建议备好护盾或闪避位移再入场；击败必掉对应唱片与诅咒系神兵素材。"
            ),
            min_width=340,
        ),
        Node(
            "ch7c", "flame_eye", "烈焰之眼（烈焰竞技场 / 焰魔）",
            items=["cataclysm:flame_eye"],
            deps=["cataclysm_hub"],
            desc=(
                "在&c下界&r右键抛出，指引前往宏伟的&6烈焰竞技场&r。\n\n"
                "&e召唤方法&r：先击杀竞技场外围的焰魔守卫拿到&e燃烧灰烬&r，再带着燃烧灰烬右键竞技场中央的&c火焰祭坛&r即可召唤 Boss「焰魔」（Ignis）。战斗中会施加减甲灼烧并切换二阶段，务必带足抗火药水与回血手段。"
            ),
            min_width=350,
        ),
        Node(
            "ch7c", "mech_eye", "机械之眼（古代工厂 / 先驱者）",
            items=["cataclysm:mech_eye"],
            deps=["cataclysm_hub"],
            desc=(
                "在主世界右键抛出，指引前往深埋地底的&7古代工厂&r。\n\n"
                "&e召唤方法&r：清理工厂内部的自动机兵后，在深处房间会看到休眠中的钢铁巨兽「先驱者」（The Harbinger）；手持 &e1 颗下界之星&r 右键它即可唤醒开战。注意躲避它的死亡激光与追踪导弹，击败掉落凋灵合金装备素材。"
            ),
            min_width=350,
        ),
        Node(
            "ch7c", "abyss_eye", "深渊之眼（沉没之城 / 利维坦）",
            items=["cataclysm:abyss_eye"],
            deps=["cataclysm_hub"],
            desc=(
                "在主世界海洋右键抛出，指引前往深海底部的&b沉没之城&r。\n\n"
                "&e召唤方法&r：进城前请一定戴好水母项链或水肺/夜视装备；探索建筑收集材料合出&d深渊献祭&r，右键放入深处的&b深渊祭坛&r即可召唤深海巨兽「利维坦」。二阶段会召唤吸入旋涡与深渊激光，记得保持水下机动。"
            ),
            min_width=350,
        ),
        Node(
            "ch7c", "void_core", "虚空核心（废墟要塞 / 末影守卫）",
            items=["cataclysm:void_core"],
            deps=["cursed_eye", "flame_eye", "mech_eye", "abyss_eye"],
            desc=(
                "在&d末地&r寻找「废墟要塞」（可用虚空之眼定位）并深入底层击败「末影守卫」（Ender Guardian）后掉落。\n\n"
                "虚空核心可用来锻造&d虚空锻造锤&r与&5守卫护手&r等灾变顶配神兵（右键能释放黑曜石震波或引力牵引），是探索线的强力战利品。"
            ),
            shape="hexagon", size=1.8, xp_reward=40, min_width=350,
        ),
    )
    return ch
