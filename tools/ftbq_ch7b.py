"""Side Chapter: Botania Complete Mastery Tutorial (26 quests, optional)."""

from ftbq_core import Chapter, Node


def build_ch7b() -> Chapter:
    ch = Chapter(
        "ch7b",
        "14_botania",
        "植物魔法：花语与魔力",
        "botania:terrasteel_ingot",
        order_index=13,
        desc=(
            "植物魔法从入门到毕业全套实操教程：涵盖辞典 3D 虚影与刷花、中/高阶产魔花与自动投料、"
            "实用功能花与双催化器、复合魔力透镜、符文祭坛与火花网络、泰拉钢与精灵门贸易、"
            "魔力附魔台、植物酿造、多媒体仓储，以及盖亚 I/II 召唤与六大圣遗物。"
        ),
        optional=True,
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch7b", "botania_hub", "植物魔法完全教程",
            check="开启",
            icon="botania:lexica_botania",
            deps=["s2:manasteel"],
            desc=(
                "初中阶段已经走通花药台、白雏菊、火红莲、发射器、魔力池与魔力钢；本章把植物魔法完整拆成四条实操路线：\n\n"
                "1、&a产魔进阶与自动投料（顶排）&r：辞典虚影、中/高阶产魔花选型与花格箱+沙漏自动供料；\n"
                "2、&b功能花、催化器与透镜（中上）&r：吸物/摆块/催熟/烧炉/变矿功能花、炼金与炼造催化器、复合透镜；\n"
                "3、&e主轴进阶（中排）&r：魔力珍珠/钻石 → 符文祭坛 → 火花四升级 → 泰拉凝聚 → 精灵门贸易 → 盖亚 Boss；\n"
                "4、&d魔力神装与终盘系统（底排）&r：魔力手镜、饰品、植物酿造、免耗书魔力附魔、泰拉神镐、多媒体仓储与圣遗物。\n\n"
                "&e森林法杖基本功&r：对空气&a潜行右键&r切换「绑定模式 / 功能模式」；绑定模式下先潜行右键发魔方（产魔花/发射器），再潜行右键目标（发射器/魔力池）。\n"
                "&b本包贴士&r：搬运魔力除了火花与发射器，也能直接用「物流管网」章的&b弯曲魔力管道&r抽送魔力池。"
            ),
            shape="hexagon", size=1.8, pos=(-8.0, 0.0), min_width=390,
        ),
        # ── 路线 1（y = -4.5）：辞典基础、进阶产魔花与自动投料 ──
        Node(
            "ch7b", "lexica_basics", "辞典虚影、采花袋与花药台技巧",
            items=[
                "botania:lexica_botania",
                "botania:flower_pouch",
                "botania:floral_fertilizer",
            ],
            icon="botania:flower_pouch",
            deps=["botania_hub"],
            desc=(
                "玩植物魔法效率翻倍的三件入门小神器与隐藏操作：\n\n"
                "1、&a植物魔法辞典（3D 虚影）&r：多方块页面点右下角「查看」→「放置预览」，可直接把透明 3D 结构投在地上照着摆，再也不会摆错泰拉板、精灵门或盖亚阵；\n"
                "2、&d采花袋&r：放在背包里捡起神秘花时自动收纳，不占格子，右键可存取全部 16 色神秘花；\n"
                "3、&e花肥&r：对草方块右键直接长出随机神秘花，缺色花瓣不用满世界跑；\n"
                "4、&b花药台连搓秘技&r：刚用花药台做完一朵花后，重新灌水并&e空手右键花药台&r，会自动从背包补入上一次完全相同的花瓣，批量做花极快！"
            ),
            min_width=390,
        ),
        Node(
            "ch7b", "gen_flora_mid", "中阶产魔花（告别火红莲）",
            items=[
                "botania:gourmaryllis",
                "botania:munchdew",
                "botania:thermalily",
                "botania:rosa_arcana",
            ],
            icon="botania:gourmaryllis",
            deps=["lexica_basics"],
            desc=(
                "火红莲单朵产魔慢，中后期请立刻换装高产魔花（记得用森林法杖绑定到魔力发射器，且发射器射速跟不上时会堵魔！）：\n\n"
                "1、&e彼方兰（吃交替食物）&r：吃掉地上食物产大量魔力，&c绝对不能连续喂同一种食物&r（连喂同种收益暴跌甚至归零），用沙漏或双投料器轮流丢两种高饱食度食物，产魔效率极高；\n"
                "2、&a咀叶花（啃树叶）&r：自动吃掉周围 8 格内树叶产魔（不掉树苗，适合配自动树场）；\n"
                "3、&c炽玫瑰（吞岩浆）&r：吸周围岩浆源产海量魔力，吸完会进入长达数分钟的冷却，冷却期间再放岩浆会被白白吞掉；\n"
                "4、&d阿卡纳蔷薇（吸经验）&r：直接把站在旁边的玩家经验条或经验球转化成魔力，刷怪塔旁必备。"
            ),
            shape="gear", size=1.4, xp_reward=15, min_width=390,
        ),
        Node(
            "ch7b", "gen_flora_high", "高阶产魔花（工业级暴产）",
            items=[
                "botania:entropinnyum",
                "botania:kekimurus",
                "botania:spectrolus",
            ],
            icon="botania:entropinnyum",
            deps=["gen_flora_mid"],
            desc=(
                "后期需要成池成池的魔力做泰拉钢、SS 级泰拉镐或常开精灵门时，选这三朵天花板产魔花：\n\n"
                "1、&c热爆花（吞 TNT）&r：完整吸收即将引爆的 TNT 爆炸（不炸方块）并一口气产 &e6,500 Mana&r！注意&c必须等它肚子里魔力排空再炸下一颗&r，否则直接真炸家（配合精灵/盖亚发射器 + 速度强度透镜瞬间抽空）；\n"
                "2、&e贪食花（吃蛋糕）&r：自动一口口吃掉附近摆好的原版蛋糕，稳定安静、每块蛋糕产魔极高，非常适合用自动化流水线做蛋糕投喂；\n"
                "3、&d斑斓花（吃 16 色羊毛）&r：必须严格按白→橙→品红…→黑的顺序依次吃 16 色羊毛，配合自动剪羊机产魔夸张。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=390,
        ),
        Node(
            "ch7b", "auto_drop_tools", "花格箱、悬浮沙漏与魔力风箱",
            items=[
                "botania:open_crate",
                "botania:hovering_hourglass",
                "botania:manatide_bellows",
            ],
            icon="botania:hovering_hourglass",
            deps=["gen_flora_high"],
            desc=(
                "植物魔法原汁原味的红石自动化三件套：\n\n"
                "1、&e花格箱&r：往里面塞入物品（漏斗或管道）会立刻&a笔直掉在正下方一格&r，不乱飞！在花格箱下方放木压力板连红石回漏斗，就是最经典的火红莲防浪费自动投煤机；\n"
                "2、&b悬浮沙漏&r：右键往里塞沙子设置精准倒计时（普通沙=1 秒/个、红沙=10 秒/个、灵魂沙=1 分钟/个），每倒完一轮发出一次红石脉冲，定时喂彼方兰、热爆花神级好用；\n"
                "3、&a魔力风箱&r：紧贴熔炉或符文祭坛/魔力池摆放，给它红石信号或魔力就能成倍加速熔炼与魔力传递。"
            ),
            min_width=390,
        ),
        # ── 路线 2（y = -2.5）：功能花、双催化器与魔力透镜 ──
        Node(
            "ch7b", "func_flora_farm", "实用功能花（吸物、摆块、催熟与烧炉）",
            items=[
                "botania:hopperhock",
                "botania:rannuncarpus",
                "botania:agricarnation",
                "botania:exoflame",
            ],
            icon="botania:hopperhock",
            deps=["botania_hub"],
            desc=(
                "功能花不产魔，放在魔力池旁消耗少量魔力（部分零耗魔）提供各种自动魔法；所有功能花还能与微光蘑菇合为「迷你版」缩小范围：\n\n"
                "1、&a漏斗花（零耗魔吸物）&r：把掉落物吸进紧邻的箱子/抽屉；给箱子贴&e物品展示框&r即可过滤物品，用森林法杖右键漏斗花可在「只捡框内/排除框内/全捡」间切换（接魔力池可扩大范围）；\n"
                "2、&b手掌花（自动放方块）&r：捡起地上的方块并摆在周围与&e花脚下垫块相同材质&r的方块上方（常用来自动摆蛋糕给贪食花或自动摆石头给白雏菊）；\n"
                "3、&e田园康乃馨&r：消耗少量魔力高速催熟周围 11×11 作物与树苗；\n"
                "4、&c冶炼火&r：用魔力给周围原版熔炉直接供热并大幅提速，从此熔炉不用煤。"
            ),
            min_width=390,
        ),
        Node(
            "ch7b", "func_flora_res", "资源功能花（粘土、刷花与凝矿）",
            items=[
                "botania:clayconia",
                "botania:jaded_amaranthus",
                "botania:orechid",
            ],
            icon="botania:orechid",
            deps=["func_flora_farm"],
            desc=(
                "把魔力直接变成稀缺矿物的三朵实用功能花（注：聚宝花已为平衡探索饰品而禁用）：\n\n"
                "1、&b粘土花&r：耗魔把周围的沙子瞬间变成粘土球掉落；\n"
                "2、&d翡翠苋&r：耗魔在周围草地上自动生长随机 16 色神秘花，配合漏斗花与收割法术实现花瓣自由；\n"
                "3、&e凝矿兰&r：消耗大量魔力把周围的&a普通石头直接转化为各种主世界矿石&r（下界版为凝矿兰·炽焰，把下界岩变下界矿），可搭出全自动魔力造矿机。"
            ),
            min_width=380,
        ),
        Node(
            "ch7b", "catalysts", "炼金催化器与炼造催化器（魔力池下置）",
            items=[
                "botania:alchemy_catalyst",
                "botania:conjuration_catalyst",
            ],
            icon="botania:alchemy_catalyst",
            deps=["func_flora_res"],
            desc=(
                "这两块催化器&e必须正正摆在魔力池正下方紧贴的一格&r，放好后魔力池底面会显现花纹，丢进魔力池的物品将解锁全新魔法：\n\n"
                "1、&e炼金催化器（等价转化）&r：把一种物品变成另一种，例如腐肉→皮革、火药→燧石、各类树苗互相循环转换、末影珍珠→烈焰棒、圆石→沙子、下界疣→红石等；\n"
                "2、&d炼造催化器（耗魔翻倍复制）&r：需开启精灵门后制作，丢进 1 份红石、萤石、石英、煤炭、灵魂沙、草方块、树叶或雪球，直接耗魔&a1 变 2 无限增殖&r！"
            ),
            shape="gear", size=1.4, xp_reward=15, min_width=380,
        ),
        Node(
            "ch7b", "mana_lenses", "魔力透镜与复合透镜（发射器进阶）",
            items=[
                "botania:mana_lens",
                "botania:velocity_lens",
                "botania:potency_lens",
                "botania:bore_lens",
                "botania:magnetizing_lens",
            ],
            icon="botania:potency_lens",
            deps=["catalysts"],
            desc=(
                "右键装在魔力发射器正面出口（空手右键取下），彻底改变魔力光束的性能：\n\n"
                "1、&b速度透镜&r：大幅加快光束飞行速度并缩短发魔间隔，&a装完发射器立刻变快&r；\n"
                "2、&e强度透镜&r：单发光束携带魔力量翻倍（传输吞吐暴涨）；\n"
                "3、&c挖掘透镜&r：光束打中的方块直接被挖掘成掉落物（造全自动刷石机、白雏菊活木活石自动收割机神器）；\n"
                "4、&d磁化透镜&r：光束在靠近魔力池时自动拐弯吸附，不怕射偏。\n\n"
                "&a核心进阶（复合透镜）&r：在合成台放 &e2 个不同透镜 + 1 个粘液球&r，可以融合成同时具备两种效果的复合透镜！日常供魔最推荐&b速度+强度复合透镜&r。"
            ),
            min_width=390,
        ),
        # ── 路线 3（y = 0.0）：主轴——珍珠/钻石 → 符文 → 火花 → 泰拉钢 → 精灵门 → 盖亚 ──
        Node(
            "ch7b", "mana_pearl", "魔力珍珠",
            items=["botania:mana_pearl"],
            deps=["botania_hub"],
            desc=(
                "按 &eQ&r 把末影珍珠直接丢进有魔力的魔力池，闪光一响即刻浸润成魔力珍珠。\n\n"
                "它是元素符文、精灵门相关器材以及凝聚泰拉钢的常备消耗料，建议一次多浸几颗备着。"
            ),
            min_width=320,
        ),
        Node(
            "ch7b", "mana_diamond", "魔力钻石",
            items=["botania:mana_diamond"],
            deps=["botania_hub"],
            desc=(
                "同样丢进魔力池即可浸润成魔力钻石（整块钻石块也能直接丢进去浸成魔力钻石块）。\n\n"
                "&e充放方向技巧&r：若想把魔力石板或魔力之戒里的魔力倒进魔力池（或反过来抽魔），用森林法杖功能模式&a潜行右键魔力池&r，看到箭头指向即代表充放方向切换成功。"
            ),
            min_width=340,
        ),
        Node(
            "ch7b", "runic_altar", "符文祭坛（操作与省料机制）",
            items=["botania:runic_altar"],
            deps=["mana_pearl", "mana_diamond"],
            desc=(
                "所有元素、季节与七宗罪符文的合成台，&e完整步骤&r：\n\n"
                "1、用魔力发射器瞄准祭坛供魔（也可接本包的&b弯曲魔力管道&r直接供魔）；\n"
                "2、把配方材料右键摆上（或 Q 丢到祭坛上），此时祭坛开始吸魔，拿森林法杖瞄准能看到蓝色圆环进度；\n"
                "3、进度蓄满并冒出白色电火花后，往祭坛顶上丢 &e1 块活石&r，再用&a森林法杖右键祭坛&r即刻锻造完成。\n\n"
                "&a省料机制&r：用低阶符文做高阶符文（如春夏秋冬或七宗罪符文）时，原低阶符文会在锻造完成后&e原样返还&r，不用重复做！刚做完也能空手右键祭坛自动补放上一套材料。"
            ),
            shape="gear", size=1.6, xp_reward=15, min_width=380,
        ),
        Node(
            "ch7b", "mana_spark", "火花与四种火花升级（大流量无线网）",
            items=[
                "botania:mana_spark",
                "botania:spark_augment_dominant",
                "botania:spark_augment_recessive",
                "botania:spark_augment_dispersive",
                "botania:spark_augment_isolated",
            ],
            icon="botania:mana_spark",
            deps=["runic_altar"],
            desc=(
                "普通发射器传魔太慢，泰拉凝聚与大型魔力池阵列全靠&e火花&r（无线 1,000 Mana/t，半径 12 格）：\n\n"
                "右键把火花插在魔力池和泰拉凝聚板正上方即可自动组网；再往火花上右键安装&b四种火花升级&r可精确调度魔力流向：\n"
                "·&e聚集（Dominant）&r：主动把周边普通池的魔力吸进当前池（适合泰拉专用池或蓄魔主池）；\n"
                "·&a扩散（Recessive）&r：主动把当前池的魔力推给周边其他所有池（适合产魔花直连的接收池）；\n"
                "·&d弥散（Dispersive）&r：自动给附近玩家背包里的魔力工具、护甲和戒指充魔；\n"
                "·&7隔绝（Isolated）&r：拒绝与普通火花互通，适合独立专用魔力池。\n\n"
                "&b拆卸提示&r：森林法杖潜行右键火花可拆下升级，再次潜行右键拆下火花本体。"
            ),
            shape="gear", size=1.4, xp_reward=15, min_width=390,
        ),
        Node(
            "ch7b", "terra_plate", "泰拉凝聚板（3×3 底座摆法）",
            items=["botania:terrestrial_agglomeration_plate"],
            deps=["mana_spark"],
            desc=(
                "凝聚泰拉钢的多方块底座，&e必须严格摆成 3×3 棋盘格&r：\n\n"
                "·底座 4 个角摆 &b4 块青金石块&r；\n"
                "·底座正中与四条边中点摆 &e5 块活石&r（呈十字形）；\n"
                "·把&a泰拉凝聚板&r正正放在中央活石顶上。\n\n"
                "最后在凝聚板顶上插 1 枚&e火花&r，并在 12 格内的满魔力池上也插火花（或直接拿弯曲魔力管道接入凝聚板）即可高速供魔。"
            ),
            min_width=360,
        ),
        Node(
            "ch7b", "terrasteel_ingot", "泰拉钢锭（半池凝聚避坑）",
            items=["botania:terrasteel_ingot"],
            deps=["terra_plate"],
            desc=(
                "确认相连的魔力池至少备足 &e半池魔力（500,000 Mana）&r 后，同时往泰拉凝聚板上丢下：\n"
                "1 块魔力钢锭 + 1 颗魔力珍珠 + 1 颗魔力钻石。\n\n"
                "&c三大避坑提醒&r：\n"
                "1、绿色粒子汇聚期间&e不要走近把材料捡起来&r，否则已抽走的魔力直接白费；\n"
                "2、若魔力不够半池会半途停住，掉落物超过 5 分钟会刷没，务必蓄够再丢；\n"
                "3、给凝聚板连 2~3 个插满火花的魔力池同时供魔，几秒就能凝完一整块。"
            ),
            shape="gear", size=1.7, xp_reward=25, min_width=370,
        ),
        Node(
            "ch7b", "elven_gateway", "精灵门核心（搭建与解锁辞典）",
            items=[
                "botania:elven_gateway_core",
                "botania:natura_pylon",
            ],
            icon="botania:elven_gateway_core",
            deps=["terrasteel_ingot"],
            desc=(
                "通往亚尔夫海姆精灵世界的贸易之门，&e搭建步骤&r：\n\n"
                "1、竖起一圈 5×5 空心门框：底边正中央放&a精灵门核心&r，其余用活木搭建，并在左中、右中、顶中三处换成&e3 块发光活木&r（直接用辞典 3D 虚影对位最省心）；\n"
                "2、在门框周围 11×11 范围内摆至少 &b2 个装满魔力的魔力池&r，每个魔力池正上方各放 1 座&a自然水晶&r；\n"
                "3、用森林法杖右键精灵门核心开启！开门瞬间会抽走一批魔力，维持期间也会微弱耗魔，魔力池见底时门会自动熄灭。\n\n"
                "&e开门第一件事&r：把你的《植物魔法辞典》按 Q 丢进门里一次，精灵会立刻退还一本&d带完整精灵知识的升级版辞典&r！"
            ),
            shape="gear", size=1.6, xp_reward=20, min_width=390,
        ),
        Node(
            "ch7b", "elementium_ingot", "源质钢与精灵贸易全清单",
            items=[
                "botania:elementium_ingot",
                "botania:dragonstone",
                "botania:pixie_dust",
                "botania:dreamwood_log",
            ],
            icon="botania:elementium_ingot",
            deps=["elven_gateway"],
            desc=(
                "站在开启的精灵门前按 &eQ&r 往绿色光幕里丢料，精灵会瞬间把换回的成品抛出来：\n\n"
                "·&d2 块魔力钢锭&r → &d1 块源质钢锭&r（务必成双丢入，单丢 1 块不会退回）；\n"
                "·&b1 颗魔力钻石&r → &b1 颗龙石&r；\n"
                "·&e1 颗魔力珍珠&r → &e1 份精灵尘&r；\n"
                "·&a1 块活木&r → &a1 块梦之木&r；\n"
                "·&f1 块魔力玻璃&r → &f1 块精灵玻璃&r；\n"
                "·&b1 块魔力石英&r → &b1 块精灵石英&r。\n\n"
                "&c切记&r：别往门里乱丢面包（会有惊喜爆炸）或非贸易品，非贸易品直接吃掉不退！"
            ),
            min_width=380,
        ),
        Node(
            "ch7b", "gaia_ingot", "盖亚魂锭（盖亚 I/II 召唤与攻略）",
            items=[
                "botania:gaia_pylon",
                "botania:gaia_ingot",
            ],
            icon="botania:gaia_ingot",
            deps=["elementium_ingot"],
            desc=(
                "植物魔法的终极 Boss 试炼，&e仪式场地搭法（强烈建议开辞典 3D 虚影照摆）&r：\n\n"
                "1、先清出一块半径至少 &e12 格的平坦圆形场地&r，地面不能有坑洞、水池或高于地面的遮挡物（否则召唤报错）；\n"
                "2、在场地正中央搭一座激活的&e原版信标&r（至少 1 层 3×3 金属底座）；\n"
                "3、以信标为中心，在四个斜角偏移 &b(±4, +1, ±4)&r 的位置各摆 1 座&d盖亚水晶&r（共 4 座）。\n\n"
                "&a分阶段挑战&r：\n"
                "·&e盖亚守护者 I&r：手持 1 块&a泰拉钢锭&r潜行右键信标召唤，击败获得盖亚之魂；\n"
                "·&d盖亚守护者 II&r：合出&d盖亚魂锭&r后再潜行右键信标召唤，难度大增（会放紫色瘴气、刷怪波次与魔力弹幕，建议带好抗凋零/回血精酿与强力护甲），击败掉落大量盖亚之魂与&e命运骰子&r！"
            ),
            shape="hexagon", size=1.8, xp_reward=35, min_width=390,
        ),
        # ── 路线 4 左段（y = 2.5）：便携魔力、饰品、植物酿造与魔力附魔 ──
        Node(
            "ch7b", "mana_portable", "魔力石板、魔力之戒与魔力手镜",
            items=[
                "botania:mana_tablet",
                "botania:band_of_mana",
                "botania:greater_band_of_mana",
                "botania:mana_mirror",
            ],
            icon="botania:mana_mirror",
            deps=["botania_hub"],
            desc=(
                "植物魔法的工具、法杖、饰品和护甲都直接从你背包/饰品栏里抽魔（还能自动修耐久！），便携蓄魔分三档：\n\n"
                "1、&b魔力石板 / 魔力之戒&r：丢进魔力池吸满半池魔力（50 万 Mana）随身带着用；\n"
                "2、&e高级魔力之戒&r：容量暴涨至 &a2 整池（200 万 Mana）&r，装饰品栏不占背包；\n"
                "3、&d魔力手镜（毕业神物）&r：拿着手镜&a潜行右键家里任意一座满魔力池&r完成绑定，之后只要那座池子所在区块保持加载，你放在背包里的手镜就会&e实时远程直连抽魔&r，永远不用回家充魔！"
            ),
            min_width=390,
        ),
        Node(
            "ch7b", "botania_baubles", "实用饰品与天翼族之冠（飞行）",
            items=[
                "botania:ring_of_magnetization",
                "botania:sojournors_sash",
                "botania:globetrotters_sash",
                "botania:flugel_tiara",
            ],
            icon="botania:flugel_tiara",
            deps=["mana_portable"],
            desc=(
                "全都能直接放进 &eCurios 饰品栏&r 生效的口碑饰品：\n\n"
                "1、&b磁化指环&r：自动吸附周边掉落物（潜行时暂停吸附，防止把花药台或泰拉板上的料吸走；也可在地面摆「抗磁花」划禁吸区）；\n"
                "2、&a旅居者 / 环游者腰带&r：大幅加移速、加跳高并附带自动跨格，升级环游者后跑图飞快；\n"
                "3、&d天翼族之冠&r：用精灵门材料与盖亚之魂锻造的&e创造式飞行饰品&r，消耗少量背包魔力提供持续飞行与双击前进冲刺（注意上方飞行能量条，落地瞬间秒回满）。"
            ),
            min_width=390,
        ),
        Node(
            "ch7b", "botanical_brewery", "植物酿造台、精酿烧瓶与熏香盘",
            items=[
                "botania:botanical_brewery",
                "botania:incense_plate",
                "botania:incense_stick",
            ],
            icon="botania:botanical_brewery",
            deps=["botania_baubles"],
            desc=(
                "耗魔把普通材料酿成能连喝多口的特制精酿，或做成全基地常驻的光环熏香：\n\n"
                "1、&b植物酿造台&r：用发射器供魔，右键放入容器（小瓶 4 口 / 精灵烧瓶 6 口 / 熏香棒 / 坠饰）与对应配方原料，即可酿出力量、抗火、迅捷、急迫、血色（高回血）、虚空（抗击退）等强力药效；\n"
                "2、&e熏香盘 + 熏香&r：把酿好效果的熏香棒插在熏香盘上，拿&c打火石右键点燃&r，即可在周围 30 格大范围内给玩家持续施加长达 1 小时以上的基地常驻 Buff！"
            ),
            min_width=380,
        ),
        Node(
            "ch7b", "mana_enchanter", "魔力附魔台（不耗附魔书无限附魔）",
            items=["botania:mana_enchanter"],
            deps=["botanical_brewery"],
            desc=(
                "植物魔法最香的黑科技多方块之一——&e给装备打上附魔书的附魔，但附魔书完全不消耗！&r\n\n"
                "&e搭建与使用步骤（开辞典 3D 虚影照摆）&r：\n"
                "1、用黑曜石、花与 6 座魔法水晶搭好对称附魔阵，在正中央放 1 块&b青金石块&r；\n"
                "2、拿森林法杖右键青金石块，它就会化身为&d魔力附魔台&r；\n"
                "3、在附近摆好带火花的魔力池供魔；先右键把要附魔的装备放到台上，再把想打上的&e一本或多本附魔书丢到台周围地上&r，最后拿森林法杖右键附魔台启动——吸完魔后所有附魔一次性全打上去，地上的附魔书还能全部捡回来复用！"
            ),
            shape="gear", size=1.4, xp_reward=20, min_width=390,
        ),
        # ── 路线 4 右段（y = 2.5）：泰拉神装、精灵/盖亚发射器、多媒体网与盖亚圣遗物 ──
        Node(
            "ch7b", "terra_gear", "泰拉粉碎者（升 SS 级）与泰拉之刃",
            items=[
                "botania:terra_shatterer",
                "botania:terra_blade",
            ],
            icon="botania:terra_shatterer",
            deps=["terrasteel_ingot"],
            desc=(
                "泰拉钢锻造的两件传世神兵：\n\n"
                "1、&a泰拉粉碎者（可养成巨型矿镐）&r：把它&e直接丢进满魔力的魔力池&r里持续充魔即可升级（D → C → B → A → S → &dSS 级&r），手持潜行右键开启范围模式后最高可一次挖出 &e9×9&r 巨型隧道（装上托尔之戒还能变 9×9×9 立体清空！）；\n"
                "2、&b泰拉之刃&r：自带远程魔力剑气，挥剑同时射出一道穿透绿光，清怪安全又解压，且消耗背包魔力自动修耐久。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=380,
        ),
        Node(
            "ch7b", "elven_spreader", "精灵与盖亚魔力发射器",
            items=[
                "botania:elven_mana_spreader",
                "botania:gaia_mana_spreader",
            ],
            icon="botania:elven_mana_spreader",
            deps=["elven_gateway"],
            desc=(
                "普通发射器单发仅 160 Mana，后期高产魔花和奥术 ME 控制器必须换这两款高阶发射器：\n\n"
                "1、&a精灵魔力发射器&r：梦之木制成，单发提升至 &e240 Mana&r，无损耗射程大幅拉长，给奥术 ME 控制器稳定供魔极佳；\n"
                "2、&d盖亚魔力发射器&r：龙石 + 盖亚之魂制成，单发高达 &e640 Mana&r（装上速度+强度复合透镜几乎瞬间抽干热爆花），是植物魔法最高吞吐的光束发射器。"
            ),
            min_width=370,
        ),
        Node(
            "ch7b", "corporea_net", "多媒体网络（喊话取物无线仓储）",
            items=[
                "botania:corporea_spark",
                "botania:master_corporea_spark",
                "botania:corporea_index",
                "botania:corporea_funnel",
            ],
            icon="botania:corporea_index",
            deps=["elementium_ingot"],
            desc=(
                "植物魔法独树一帜的纯魔法无线物流与仓储网络，不耗电也不耗魔力：\n\n"
                "1、&d主媒体火花&r：每个网络摆 1 枚作为中枢，其余每个想接入网络的箱子、抽屉或仓库顶上都插 1 枚&b普通多媒体火花&r（相邻 8 格自动连成整张网）；\n"
                "2、&e多媒体索引&r：插上火花后，只要站在它附近打开聊天栏直接输入数量和物品名（例如「64 铁锭」或「半组 圆石」），网内物品会瞬间凭空掉到你脚下！\n"
                "3、&a多媒体漏斗&r：贴上展示框、给一次红石脉冲即可按量从全网自动抽取指定物品塞进下方容器，用来给花药台、符文祭坛自动补料极强。"
            ),
            shape="gear", size=1.4, xp_reward=20, min_width=390,
        ),
        Node(
            "ch7b", "gaia_relics", "命运骰子与六大盖亚圣遗物",
            items=["botania:dice_of_fate"],
            deps=["gaia_ingot"],
            desc=(
                "击败&d盖亚守护者 II&r后获得的「命运骰子」，手持右键掷出即可随机开出一件&e永久绑定玩家且永不重复&r的终极圣遗物（共 6 件，全齐后骰子不可再开）：\n\n"
                "1、&c奥丁之戒&r：直接增加 10 颗心最大生命上限，并免疫火焰、溺水、窒息、饥饿与摔落伤害；\n"
                "2、&e托尔之戒&r：大幅扩大泰拉粉碎者的范围挖掘尺寸（SS 级直接变立体挖矿）；\n"
                "3、&7洛基之戒&r（多人防卡服已禁用）；\n"
                "4、&a无限果&r：耗魔无限回饱食度；&d王者之钥&r：召唤王之财宝漫天剑雨；&5芙鲁格尔之眼&r：跨点瞬移神器。"
            ),
            shape="hexagon", size=1.6, xp_reward=35, min_width=390,
        ),
    )
    pos = {
        "botania_hub": (-8.0, 0.0),
        # Track 1: Lexica, Generating Flora & Automation (y = -4.5)
        "lexica_basics": (-5.0, -4.5),
        "gen_flora_mid": (-2.25, -4.5),
        "gen_flora_high": (0.5, -4.5),
        "auto_drop_tools": (3.25, -4.5),
        # Track 2: Functional Flora, Catalysts & Lenses (y = -2.5)
        "func_flora_farm": (-5.0, -2.5),
        "func_flora_res": (-2.25, -2.5),
        "catalysts": (0.5, -2.5),
        "mana_lenses": (3.25, -2.5),
        # Track 3: Main Progression Spine (y = 0.0)
        "mana_pearl": (-5.25, -0.9),
        "mana_diamond": (-5.25, 0.9),
        "runic_altar": (-3.0, 0.0),
        "mana_spark": (-0.75, 0.0),
        "terra_plate": (1.25, 0.0),
        "terrasteel_ingot": (3.25, 0.0),
        "elven_gateway": (5.5, 0.0),
        "elementium_ingot": (7.75, 0.0),
        "gaia_ingot": (10.25, 0.0),
        # Track 4 Left: Portable Mana, Baubles, Brewery & Enchanter (y = 2.5)
        "mana_portable": (-5.0, 2.5),
        "botania_baubles": (-2.5, 2.5),
        "botanical_brewery": (0.0, 2.5),
        "mana_enchanter": (2.0, 2.5),
        # Track 4 Right: Late-Game Drops Straight Below Hubs (y = 2.5)
        "terra_gear": (3.75, 2.5),
        "elven_spreader": (5.75, 2.5),
        "corporea_net": (8.0, 2.5),
        "gaia_relics": (10.25, 2.5),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
