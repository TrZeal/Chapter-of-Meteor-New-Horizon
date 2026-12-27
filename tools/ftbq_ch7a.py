"""Side Chapter: Ars Nouveau Complete Mastery Tutorial (26 quests, optional)."""

from ftbq_core import Chapter, Node


def build_ch7a() -> Chapter:
    ch = Chapter(
        "ch7a",
        "13_ars_nouveau",
        "新生魔艺：进阶施法",
        "ars_nouveau:archmage_spell_book",
        order_index=12,
        desc=(
            "新生魔艺从入门到毕业全套实操教程：涵盖抄写台学魔符、三阶法术书与法术武器、"
            "五大魔源通道与中转网络、炮塔与折跃传送门、附魔装置与改衣台纤维，"
            "以及六大魔法仆从自动化、仪式火盆与魔艺酿药。"
        ),
        optional=True,
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch7a", "ars_hub", "新生魔艺完全教程",
            check="开启",
            icon="ars_nouveau:worn_notebook",
            deps=["s2:source_jar"],
            desc=(
                "初中阶段已经造出灌注室、魔源宝石与魔源罐；本章把新生魔艺完整拆成五条互相独立的实操教程线：\n\n"
                "1、&e施法与法术书（顶排）&r：抄写台学魔符、编法规则、三阶法术书与巫师剑/杖/弓/镜；\n"
                "2、&d魔源产供与炮塔（中上）&r：五大魔源通道选型、四类进阶中转器、自动法术炮塔与跨维传送门；\n"
                "3、&b附魔装置与法师套装（中轴）&r：核心+基座摆法、定制附魔、法师之花、三系护甲改衣台与节魔饰品；\n"
                "4、&a六大魔法仆从与仓储（中下）&r：星宝石兽、德格米、风转草、薇克精、紫晶傀儡与书龙存储讲台；\n"
                "5、&6仪式与魔艺酿药（底排）&r：仪式火盆、可重复喝的混合药水烧瓶与光/湮灭实用瓶。\n\n"
                "&b本包贴士&r：搬运魔源除了中转器，还能用「物流管网」章的&d弯曲魔源管道&r直连魔源罐与机器。"
            ),
            shape="hexagon", size=1.8, min_width=380,
        ),
        # ── 路线 1（y = -4.0）：抄写台、三阶法术书与法术武器 ──
        Node(
            "ch7a", "scribes_table", "抄写台（学魔符与刻录）",
            items=["ars_nouveau:scribes_table"],
            deps=["ars_hub"],
            desc=(
                "新生魔艺一切法术的起点，占 2 格宽，兼顾&e制造新魔符&r与&b给道具刻录法术&r两项功能：\n\n"
                "&a学习新魔符步骤&r：\n"
                "1、直接空手右键抄写台（或在背包备齐法术书与经验）打开魔符图鉴，点击想解锁的魔符；\n"
                "2、台面会浮现所需材料虚影，把材料丢到台上或右键放上去，经验会自动扣除并掉出魔符物品；\n"
                "3、手持魔符&e右键使用&r即可永久学会，解锁记录绑定玩家且升级法术书不会丢失。\n\n"
                "&b刻录法术步骤&r：把空白羊皮纸、巫师之剑/杖/弓/镜右键平放到台上，选中法术书里的目标法术，&e潜行右键抄写台&r即完成刻录。"
            ),
            shape="gear", size=1.5, min_width=370,
        ),
        Node(
            "ch7a", "novice", "初学者法术书（编法规则）",
            items=["ars_nouveau:novice_spell_book"],
            deps=["scribes_table"],
            desc=(
                "一阶施法书，手持按 &eC&r 打开编法界面，按 &eV&r 呼出轮盘切换 10 个法术槽。\n\n"
                "&e编法铁律（顺序决定一切）&r：\n"
                "1、第 1 格必须放&b形态&r（自身 / 接触 / 弹射物，一条法术只能有一个初始形态）；\n"
                "2、后面接&a效果&r（如破坏、照明、伤害、治疗、跃迁、采集等）；\n"
                "3、&d强化&r（加速、放大、范围、穿透、精准、幸运、延长等）必须&e紧跟在它要强化的效果后面&r，只作用于前面那一个效果。\n\n"
                "&b前期神技示例&r：\n"
                "·远距挖矿：弹射物 → 破坏 → 范围 → 穿透（或 幸运/精准）；\n"
                "·随身插火把：弹射物 → 照明（零火把照亮矿洞）；\n"
                "·救急回血：自身 → 治疗 → 放大。"
            ),
            min_width=380,
        ),
        Node(
            "ch7a", "apprentice", "法师法术书",
            items=["ars_nouveau:apprentice_spell_book"],
            deps=["novice"],
            desc=(
                "二阶法术书，升级后完整继承之前学会的全部魔符与编好的 10 个法术槽，并提高最大法力与回蓝速度。\n\n"
                "&e解锁二阶核心魔符&r：粉碎（石头变砂砾变沙）、融炼（边挖边烧成锭）、收割、成长、重力、风爆、延长时间、范围扩大与二阶放大。\n\n"
                "&a实用组合&r：「弹射物 → 破坏 → 融炼 → 幸运」挖矿直接出多倍熟锭，矿洞不用背熔炉。"
            ),
            min_width=360,
        ),
        Node(
            "ch7a", "archmage", "大法师法术书",
            items=["ars_nouveau:archmage_spell_book"],
            deps=["apprentice"],
            desc=(
                "三阶毕业法术书，解锁全部&d三阶魔符&r并把基础法力池与回蓝推到顶档。\n\n"
                "&e三阶代表魔符&r：闪现（短距瞬移，配合折跃卷轴放副手还能定点传回家）、闪电、陨石、凋零、裂解、灵体穿墙与连环传播。\n\n"
                "配合改衣台满配法师套装与高等节魔之戒，高频连发高耗蓝三阶法术也游刃有余。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=360,
        ),
        Node(
            "ch7a", "spell_weapons", "巫师之杖、巫师之弓与巫师之镜",
            items=[
                "ars_nouveau:wand",
                "ars_nouveau:spell_bow",
                "ars_nouveau:enchanters_mirror",
            ],
            icon="ars_nouveau:wand",
            deps=["archmage"],
            desc=(
                "三件各带专属加成的免形态法术载体，都在&e抄写台&r上刻录（编法时&c不要加第 1 格形态&r，道具会自动补上自带形态）：\n\n"
                "1、&b巫师之杖&r：自带「弹射物 + 加速」，右键瞬发且额外省蓝；\n"
                "2、&e巫师之弓&r：自带「弹射物」，没箭也能射出魔力箭矢，命中立刻触发内嵌法术，拉满伤害超高；\n"
                "3、&a巫师之镜&r：自带「自身」，对着自己施放增益/治疗/护盾/跃迁法术时&e大幅减免蓝耗并延长持续时间&r，自 Buff 神器。"
            ),
            min_width=380,
        ),
        Node(
            "ch7a", "enchanter_sword", "巫师之剑（近战刻录毕业）",
            items=["ars_nouveau:enchanters_sword"],
            deps=["spell_weapons"],
            desc=(
                "把近战高攻与法术连招合一的毕业武器，&e刻录步骤&r：\n\n"
                "1、将巫师之剑右键平放到&b抄写台&r；\n"
                "2、在法术书里编一条&c不带形态&r的攻击法术（例如 伤害→放大→放大→点火→寒冷，或 伤害→放大→虚弱→吸血），长剑会自动在最前面补上「接触」形态；\n"
                "3、手持法术书&a潜行右键抄写台&r完成写入。\n\n"
                "此后每次挥砍命中敌人都会同步释放该法术，并附带额外法术伤害加成（不占法术书槽位，可随时重新覆盖刻录）。"
            ),
            shape="hexagon", size=1.7, xp_reward=30, min_width=380,
        ),
        # ── 路线 2（y = -2.0）：五大魔源通道、中转器、炮塔与折跃门 ──
        Node(
            "ch7a", "sourcelinks_mid", "五大魔源通道（全产源指南）",
            items=[
                "ars_nouveau:volcanic_sourcelink",
                "ars_nouveau:mycelial_sourcelink",
                "ars_nouveau:alchemical_sourcelink",
                "ars_nouveau:vitalic_sourcelink",
            ],
            icon="ars_nouveau:volcanic_sourcelink",
            deps=["ars_hub"],
            desc=(
                "所有魔源通道都会自动把产出的魔源灌进&e周围 5 格内的魔源罐&r，按你的基地资源选最省心的一种即可：\n\n"
                "1、&a农艺魔源通道&r：周边 15×15 范围内每有作物、树苗或魔源浆果成熟就产源（搭自动农场零消耗挂机）；\n"
                "2、&6火山魔源通道&r：自动吸周围掉落的煤炭、木炭、烈焰棒或至高木原木燃烧产源（&e烧燃焰至高木原木产率暴涨&r，同时会融化周边石头成岩浆，记得脚下垫不可燃方块）；\n"
                "3、&e菌丝魔源通道&r：吃旁边基座/容器里的食物产源，&a魔源浆果派&r性价比最高；\n"
                "4、&d炼金魔源通道&r：喝旁边药水罐里的药水产源，药水效果越复杂等级越高产源越夸张；\n"
                "5、&c生死魔源通道&r：周边生物繁殖、幼崽成长或怪物死亡时产源，放在刷怪塔旁简直永动机。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=390,
        ),
        Node(
            "ch7a", "source_relays", "进阶魔源中转器（无线与跨维）",
            items=[
                "ars_nouveau:relay_collector",
                "ars_nouveau:relay_deposit",
                "ars_nouveau:relay_splitter",
                "ars_nouveau:relay_warp",
            ],
            icon="ars_nouveau:relay_splitter",
            deps=["sourcelinks_mid"],
            desc=(
                "用&e支配之杖&r「先右键起点、再右键终点」即可远程无线连线传魔源（普通中转器一对一、上限 30 格），进阶四款各自解决不同痛点：\n\n"
                "1、&a收集型&r：自动抽取周围 5 格内所有魔源罐的魔源并转发出去，不用逐个绑罐；\n"
                "2、&b存放型&r：自动把收到的魔源灌进周围 5 格内所有魔源罐，适合魔源蓄水池；\n"
                "3、&e分流型&r：支持&a多进多出&r，一只就能把魔源同时分给奥术控制器、附魔装置、火盆和炮塔；\n"
                "4、&d折跃型&r：&e无视距离、支持跨维度&r传送魔源（超长距离会有少量损耗）。\n\n"
                "&b本包贴士&r：不想拉中转线时，直接用「物流管网」章的&d弯曲魔源管道&r也能在同维高速直连魔源罐。"
            ),
            min_width=390,
        ),
        Node(
            "ch7a", "spell_turrets", "法术炮塔与法术棱镜（法术自动化）",
            items=[
                "ars_nouveau:basic_spell_turret",
                "ars_nouveau:spell_turret",
                "ars_nouveau:timer_spell_turret",
                "ars_nouveau:spell_prism",
            ],
            icon="ars_nouveau:spell_turret",
            deps=["source_relays"],
            desc=(
                "用红石或定时器自动替你放法术（从附近魔源罐扣魔源，不扣玩家法力）：\n\n"
                "1、&e写入法术&r：先在抄写台把法术刻到&b法术羊皮纸&r上（必须带形态，通常选弹射物或接触），再拿羊皮纸右键炮塔即可；\n"
                "2、&a三种炮塔区别&r：基础炮塔给红石脉冲发射一次；&d附魔法术炮塔&r耗魔源减半；&b定时法术炮塔&r右键可调间隔自动连发（空手右键加时间，潜行右键减时间）；\n"
                "3、&e法术棱镜&r：法术打中棱镜后会沿其箭头朝向折射转弯（用支配之杖旋转方向），可用来把一束法术引到刷石机、农田或防御拐角。"
            ),
            min_width=390,
        ),
        Node(
            "ch7a", "warp_portal", "折跃卷轴与永久折跃传送门",
            items=[
                "ars_nouveau:warp_scroll",
                "ars_nouveau:stable_warp_scroll",
            ],
            icon="ars_nouveau:stable_warp_scroll",
            deps=["spell_turrets"],
            desc=(
                "魔艺版定点传送与跨维度传送门，&e搭建步骤&r：\n\n"
                "1、在目的地手持&e折跃卷轴&r（或稳定化折跃卷轴）&a潜行右键&r记录坐标与维度；普通卷轴直接右键即可单次传回，稳定化卷轴可反复使用；\n"
                "2、在家里用&d魔源宝石块&r搭一圈矩形门框（横竖皆可，最小内空 1×2，最大 21×21）；\n"
                "3、在门框旁放一罐满魔源的&b魔源罐&r，把记录好坐标的卷轴&e按 Q 丢进门框内&r，门框瞬间燃起紫色传送门——从此穿门直达目标点（支持跨维与传送实体）。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=380,
        ),
        # ── 路线 3（y = 0.0）：核心主轴——附魔装置、法师装备与饰品 ──
        Node(
            "ch7a", "arcane_core", "奥术核心",
            items=["ars_nouveau:arcane_core"],
            deps=["ars_hub"],
            desc=(
                "附魔装置多方块仪式的底座供能核心，&e必须摆在附魔装置正下方紧挨的一格&r。\n\n"
                "摆放后无需连线，只要周围 6 格内有装满魔源的魔源罐，上方附魔装置启动时就会经由它自动吸魔源。"
            ),
            shape="gear", size=1.5, min_width=330,
        ),
        Node(
            "ch7a", "pedestal", "奥术基座（摆放规则）",
            items=["ars_nouveau:arcane_pedestal"],
            deps=["arcane_core"],
            desc=(
                "围绕奥术核心&e水平 3 格以内&r（以核心为中心的 7×7 区域，高度与核心平齐或上下 1 格内皆可）任意摆放，建议直接做 &e8 个&r 围成一圈。\n\n"
                "右键放材料、空手右键取回，也支持漏斗与管道自动化上下料；基座之间无先后顺序要求。此外它还是合成仪式火盆的前置部件。"
            ),
            min_width=350,
        ),
        Node(
            "ch7a", "apparatus", "附魔装置（合成与定制附魔）",
            items=["ars_nouveau:enchanting_apparatus"],
            deps=["pedestal"],
            desc=(
                "紧贴摆在&e奥术核心正上方&r，附近 6 格内放一罐魔源罐即可开用，承担两大功能：\n\n"
                "1、&a高阶合成&r：副材料摆满四周奥术基座，手持主材料右键中央附魔装置即刻启动（护符、法术装备、戒指、折跃中转器都靠它）；\n"
                "2、&d精准附魔（不用赌附魔台）&r：按 JEI 查好目标附魔书/等级所需材料摆上基座，把待附魔的武器、工具或护甲右键放进中央附魔装置，消耗魔源直接打上指定附魔（连高阶时运、经验修补、魔力再生都能手搓）。"
            ),
            shape="gear", size=1.6, xp_reward=15, min_width=380,
        ),
        Node(
            "ch7a", "magebloom", "法师之花与纤维",
            items=[
                "ars_nouveau:magebloom_crop",
                "ars_nouveau:magebloom",
                "ars_nouveau:magebloom_fiber",
            ],
            icon="ars_nouveau:magebloom",
            deps=["apparatus"],
            desc=(
                "在附魔装置凝出&d法师之花种子&r，像小麦一样种在耕地上收割花朵，再在工作台织成&e法师之花纤维&r。\n\n"
                "法师之花纤维是全部三系法师护甲、空白纤维以及大量高阶饰品的基础布料，建议用风转草或农艺魔源通道一起种一小片长期备货。"
            ),
            min_width=350,
        ),
        Node(
            "ch7a", "mage_armor_alteration", "三系法师护甲与改衣台（插纤维教程）",
            items=[
                "ars_nouveau:alteration_table",
                "ars_nouveau:blank_thread",
                "ars_nouveau:arcanist_robes",
            ],
            icon="ars_nouveau:alteration_table",
            deps=["magebloom"],
            desc=(
                "新生魔艺护甲自带&b法力上限 + 回蓝 + 自动用魔力修耐久&r，并且分三套定位：\n"
                "·&d术士套（Sorcerer）&r：最高法力与回蓝，偏纯法爷；\n"
                "·&b秘术师套（Arcanist）&r：防御与法力均衡，综合最顺手；\n"
                "·&c战法师套（Battlemage）&r：高护甲韧性，偏近战法剑。\n\n"
                "&e护甲升阶与改衣台插槽教程&r：\n"
                "1、穿在身上的护甲可放进附魔装置用高阶材料升阶（1 阶→2 阶→3 阶），每次升阶都会解锁更高级的&a纤维槽位&r；\n"
                "2、把护甲右键放到&e改衣台&r上，右侧会露出 3 个槽位，把做好的各种&d魔法纤维&r（如修复、羽落、滑翔、高步、不死、法术强度、魔法容量等）右键插进槽位即可立即生效，随时可拆换！"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=390,
        ),
        Node(
            "ch7a", "mana_curios", "节魔之戒与魔力护身符（配装饰品）",
            items=[
                "ars_nouveau:ring_of_lesser_discount",
                "ars_nouveau:ring_of_greater_discount",
                "ars_nouveau:amulet_of_mana_boost",
                "ars_nouveau:amulet_of_mana_regen",
            ],
            icon="ars_nouveau:ring_of_greater_discount",
            deps=["mage_armor_alteration"],
            desc=(
                "装进 &eCurios 饰品栏&r 立刻生效的法师核心配饰：\n\n"
                "1、&b初等 / 高等节魔之戒&r：直接按固定值削减每次施法的法力消耗（两只戒指槽还能叠戴！），放高频小法术几乎零消耗；\n"
                "2、&d魔力提升护身符&r：大幅拉高最大法力上限，避免长链三阶法术蓝条不够放不出来；\n"
                "3、&a魔力再生护身符&r：直接拉高回蓝速度，挂机或连续战斗时体验极佳。"
            ),
            min_width=360,
        ),
        # ── 路线 4（y = 2.0）：六大魔法仆从与魔艺仓储 ──
        Node(
            "ch7a", "starbuncle", "星宝石兽（魔法物流分拣）",
            items=[
                "ars_nouveau:starbuncle_charm",
                "ars_nouveau:allow_scroll",
                "ars_nouveau:deny_scroll",
            ],
            icon="ars_nouveau:starbuncle_charm",
            deps=["apparatus"],
            desc=(
                "右键地面召唤星宝石兽，它是新生魔艺里最可爱的无线物流搬运工与掉落物拾取器：\n\n"
                "&e绑定步骤（支配之杖）&r：\n"
                "1、先右键&a起点箱子&r，再右键星宝石兽 → 设为「从这里取物」（可绑定多个起点）；\n"
                "2、先右键星宝石兽，再右键&b终点箱子&r → 设为「送到这里」（同样支持多终点）；\n"
                "3、&d精准过滤&r：把「允许 / 禁止」物品卷轴放到抄写台，右键放入要过滤的样本物品，再把卷轴右键贴到星宝石兽身上即可只搬/禁搬指定物品。\n\n"
                "&a小技巧&r：拿金粒喂星宝石兽或给它盖床，能帮它整理归位；潜行空手右键可回收成护符。"
            ),
            min_width=380,
        ),
        Node(
            "ch7a", "drygmy", "德格米与收容罐（无伤刷怪场）",
            items=[
                "ars_nouveau:drygmy_charm",
                "ars_nouveau:ritual_containment",
                "ars_nouveau:mob_jar",
            ],
            icon="ars_nouveau:drygmy_charm",
            deps=["starbuncle"],
            desc=(
                "不杀怪就能持续白嫖各种生物（甚至稀有怪/村民/敌对怪）战利品的终极牧场，&e搭建步骤&r：\n\n"
                "1、把&e德格米护符&r右键用到 1 块&a苔石&r上，苔石会变成「德格米石阵」；\n"
                "2、在石阵附近摆 1 个&b箱子&r（收战利品）与 1 罐&d魔源罐&r（供魔源）；\n"
                "3、&e用收容罐装怪（推荐）&r：在目标生物旁摆 1 座仪式火盆和 1 个空的&b收容罐&r，放入「收容」仪式石板并点燃，即可把怪完整装进罐子带回家排排摆在石阵 10 格内！\n"
                "4、&a增产秘诀&r：周围&e不同种类的生物越多&r，德格米幸福度越高、单轮掉落越丰厚；对着同一座石阵再右键更多德格米护符，还能让多只德格米一起加快产率。\n"
                "&c黑名单提醒&r：灾变八大首领、盖亚与原版 Boss 均已加入收容罐与德格米黑名单，无法装罐白嫖。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=390,
        ),
        Node(
            "ch7a", "whirlisprig", "风转草（多样性植物复制）",
            items=["ars_nouveau:whirlisprig_charm"],
            deps=["drygmy"],
            desc=(
                "把护符右键用到任意一朵&e花&r上，即可把它转化为「风转草之花」并召唤风转草精灵：\n\n"
                "1、在旁边 10 格内摆 1 个&b箱子&r和 1 罐&d魔源罐&r；\n"
                "2、在它周围 10 格范围里种上你想量产的原木、树叶、作物、蘑菇、法师之花、下界疣、紫颂花或珍稀花草；\n"
                "3、&a幸福度机制&r：周围&e植物与自然方块的种类越多样&r（每种摆 1~3 个就够，堆太多同一种反而降分），风转草越开心，复制速度与单次产量大幅提高。"
            ),
            min_width=370,
        ),
        Node(
            "ch7a", "wixie", "薇克精（自动合成与自动酿药）",
            items=["ars_nouveau:wixie_charm"],
            deps=["whirlisprig"],
            desc=(
                "把护符右键用到 1 口&e原版炼药锅&r上，会变成「薇克精坩埚」，一只顶两台自动机：\n\n"
                "1、&a自动合成&r：手持你想合成的成品右键坩埚设定配方，旁边摆好魔源罐与装原料的箱子，薇克精会自动从附近箱子抓料合成成品；\n"
                "2、&d自动酿药&r：对坩埚设定药水配方并接上药水罐，她会自动把水瓶或药水罐里的药水酿成各种高阶药水，再配合炼金魔源通道还能构成自循环产源！"
            ),
            min_width=370,
        ),
        Node(
            "ch7a", "amethyst_golem", "紫晶傀儡（自动紫水晶矿场）",
            items=["ars_nouveau:amethyst_golem_charm"],
            deps=["wixie"],
            desc=(
                "用&e唤醒仪式&r（或直接合出护符）召唤的紫晶小帮手，彻底解放魔源宝石原料：\n\n"
                "1、先用&e支配之杖&r把紫晶傀儡绑定到一个作为「家」的箱子；\n"
                "2、傀儡会自动把周围的普通紫水晶块转化为&d紫水晶母岩&r、主动催熟紫水晶簇，等长满后敲碎并把所有紫水晶碎片乖乖收进绑定的箱子里。"
            ),
            min_width=360,
        ),
        Node(
            "ch7a", "storage_lectern", "书龙与存储讲台（魔法终端仓储）",
            items=[
                "ars_nouveau:bookwyrm_charm",
                "ars_nouveau:storage_lectern",
            ],
            icon="ars_nouveau:storage_lectern",
            deps=["amethyst_golem"],
            desc=(
                "新生魔艺自带的「前期版魔法 AE 终端」，不耗电也不占频道：\n\n"
                "&e搭建步骤&r：\n"
                "1、把&e存储讲台&r摆出来，用&a书龙护符&r右键讲台召唤一只书龙（每只书龙可管理 8 个容器，可多招几只叠加上限）；\n"
                "2、手持&b支配之杖&r，先右键周围的箱子、抽屉管理器或「仓库」方块，再右键存储讲台完成绑定；\n"
                "3、右键讲台即可在一个带搜索栏、分类排序和内置合成格的界面里统一存取全部绑定容器！用&d展示框&r贴在箱子上还能给该箱设过滤优先级。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=390,
        ),
        # ── 路线 5（y = 4.0）：仪式火盆、魔艺酿药与实用瓶 ──
        Node(
            "ch7a", "ritual_brazier", "仪式火盆（仪式玩法大全）",
            items=["ars_nouveau:ritual_brazier"],
            deps=["pedestal"],
            desc=(
                "用来释放世界级大型魔法的祭坛，旁边放一罐魔源罐即可使用：\n\n"
                "&e启动流程&r：\n"
                "1、手持&e仪式石板&r右键火盆，石板会悬浮转动；\n"
                "2、部分仪式支持&b投入额外强化物&r改变效果（例如天气仪式丢青金石下雨/丢火药雷暴、挖掘仪式丢青金石变精准/丢红石变时运），具体在宝典查；\n"
                "3、最后&a空手右键火盆&r即可消耗魔源点燃仪式。\n\n"
                "&a必试仪式推荐&r：收容（抓怪装罐）、飞翔（范围内赋予创造飞行，耗魔源维持）、日出/月落、盛开（催化花草）、挑战（刷远古奇美拉 Boss）。"
            ),
            shape="gear", size=1.5, min_width=390,
        ),
        Node(
            "ch7a", "potion_system", "药水罐、混合器、烧瓶与散布器",
            items=[
                "ars_nouveau:potion_jar",
                "ars_nouveau:potion_melder",
                "ars_nouveau:potion_flask",
                "ars_nouveau:potion_diffuser",
            ],
            icon="ars_nouveau:potion_flask",
            deps=["ritual_brazier"],
            desc=(
                "新生魔艺把原版一次性的药水改造成可反复喝、可混合、可范围自动上 Buff 的神级体系：\n\n"
                "1、&b药水罐&r：单罐存 &e100 瓶&r 同种药水（手持药水右键倒进去，空瓶右键盛出来）；\n"
                "2、&d药水混合器&r：用支配之杖把 2 个不同药水罐绑进混合器、再绑出 1 个目标药水罐（需魔源），可以把两种药水合成&e一瓶同时生效的复合药水&r；\n"
                "3、&e药水烧瓶&r：对着药水罐右键灌满，可连喝 &e8 口&r 不耗玻璃瓶，还有「强化」「延长时效」两款进阶烧瓶；\n"
                "4、&a药水散布器&r：贴在药水罐上方，消耗魔源自动给附近玩家持续施加罐内药水效果，家里常驻力量/迅捷/抗火极爽。"
            ),
            min_width=390,
        ),
        Node(
            "ch7a", "utility_jars", "光之瓶与湮灭之瓶（冒险神器）",
            items=[
                "ars_nouveau:jar_of_light",
                "ars_nouveau:void_jar",
            ],
            icon="ars_nouveau:void_jar",
            deps=["potion_system"],
            desc=(
                "两只放在背包或副手就能省去无数麻烦的随身魔瓶：\n\n"
                "1、&e光之瓶&r：手持右键即可原地召唤一颗悬浮光球跟着你照明，下矿、探深海再也不怕黑；\n"
                "2、&d湮灭之瓶&r：在副手或背包右键开启后，把不想要的圆石、泥土、杂物放进过滤清单（在抄写台或直接右键配置），捡起时会自动销毁并&a直接转化成你的个人法力回复&r！"
            ),
            min_width=370,
        ),
    )
    pos = {
        "ars_hub": (-7.5, 0.0),
        # Track 1: Spellcasting & Weapons (y = -4.0)
        "scribes_table": (-4.5, -4.0),
        "novice": (-2.0, -4.0),
        "apprentice": (0.5, -4.0),
        "archmage": (3.0, -4.0),
        "spell_weapons": (5.5, -4.0),
        "enchanter_sword": (8.25, -4.0),
        # Track 2: Sourcelinks, Relays, Turrets & Portal (y = -2.0)
        "sourcelinks_mid": (-4.5, -2.0),
        "source_relays": (-1.5, -2.0),
        "spell_turrets": (1.5, -2.0),
        "warp_portal": (4.5, -2.0),
        # Track 3: Apparatus, Armor & Curios (y = 0.0)
        "arcane_core": (-4.5, 0.0),
        "pedestal": (-2.5, 0.0),
        "apparatus": (-0.25, 0.0),
        "magebloom": (2.25, 0.0),
        "mage_armor_alteration": (4.75, 0.0),
        "mana_curios": (7.25, 0.0),
        # Track 4: Six Magical Familiars / Workers & Storage (y = 2.0)
        "starbuncle": (-0.25, 2.0),
        "drygmy": (1.75, 2.0),
        "whirlisprig": (3.75, 2.0),
        "wixie": (5.75, 2.0),
        "amethyst_golem": (7.75, 2.0),
        "storage_lectern": (9.75, 2.0),
        # Track 5: Rituals, Potions & Utility Jars (y = 4.0)
        "ritual_brazier": (-2.5, 4.0),
        "potion_system": (0.25, 4.0),
        "utility_jars": (3.0, 4.0),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
