"""Main Stage 2 (初中): Road to AE — Parallel Prep (Arcane Sources + Pneumatic PCB + Cataclysm Disc -> Arcane ME Controller)."""

from ftbq_core import Chapter, Node


def build_s2() -> Chapter:
    ch = Chapter(
        "s2",
        "02_middle_road_to_ae",
        "初中：蓄能憋网",
        "arcanegrid:controller",
        order_index=1,
        desc=(
            "常规 ME 控制器与普通线缆已无法使用。想要点亮「奥术 ME 控制器」，"
            "需同时集齐魔源、魔力、气动高压与灾变九曲的余响。"
        ),
        default_shape="diamond",
    )
    ch.add(
        Node(
            "s2", "hub", "憋 AE 前置清单",
            check="确认",
            icon="kubejs:alien_music_disc",
            deps=["s1:steel_casing"],
            desc=(
                "四条路线可以并行推进，最终一同汇向 &d奥术 ME 控制器&r：\n\n"
                "• &d魔源线&r：魔源宝石、魔源罐、中转器与支配之杖，为控制器源源不断输送魔源\n"
                "• &a魔力线&r：白雏菊、火红莲、发射器与魔力池，凝练魔力钢并持续发射魔力光束\n"
                "• &e气动线&r：压缩铁、安全阀、压力室与 PCB，把气压稳稳托在 4.5 bar 以上\n"
                "• &5灾变线&r：讨伐八位首领集齐九张唱片，锻出外星唱片并唤出神秘方块"
            ),
            shape="hexagon", size=2.0, xp_reward=15, min_width=340,
        ),
        # ── 路线 1：新生魔艺（魔源 Source） ──
        Node(
            "s2", "imbuement", "灌注室与魔源宝石",
            items=["ars_nouveau:imbuement_chamber", "ars_nouveau:source_gem"],
            icon="ars_nouveau:source_gem",
            deps=["hub"],
            desc="放入青金石或紫水晶碎片即可自动灌注 &d魔源宝石&r；无魔源也能慢速工作，旁边放魔源罐会快很多。奥术控制器与线缆都要用到它。",
        ),
        Node(
            "s2", "source_jar", "魔源罐与农艺魔源通道",
            items=["ars_nouveau:source_jar", "ars_nouveau:agronomic_sourcelink"],
            icon="ars_nouveau:source_jar",
            deps=["imbuement"],
            desc="单罐容量 10,000 魔源；农艺魔源通道摆在作物、树苗或魔源浆果旁自动产魔源（需要更高产率可用火山魔源通道烧燃料）。",
            shape="gear", size=1.5, xp_reward=15,
        ),
        Node(
            "s2", "source_transfer", "魔源中转器与支配之杖",
            items=["ars_nouveau:relay", "ars_nouveau:dominion_wand"],
            icon="ars_nouveau:dominion_wand",
            deps=["source_jar"],
            desc="中转器负责长距离转发魔源；用 &d支配之杖&r 先右键魔源罐/中转器、再右键奥术 ME 控制器即可持续补魔源（控制器缓存 10,000，消耗 1/tick）。",
        ),
        # ── 路线 2：植物魔法（魔力 Mana） ──
        Node(
            "s2", "pure_daisy", "花药台与白雏菊",
            items=["botania:petal_apothecary", "botania:pure_daisy"],
            icon="botania:pure_daisy",
            deps=["hub"],
            desc="花药台注水酿出白雏菊；将原木或石头紧贴它围成一圈，静候片刻便会蜕变为活木与活石。",
        ),
        Node(
            "s2", "wand_endoflame", "森林法杖、火红莲与发射器",
            items=["botania:wand_of_the_forest", "botania:endoflame", "botania:mana_spreader"],
            icon="botania:wand_of_the_forest",
            deps=["pure_daisy"],
            desc=(
                "森林法杖潜行右键切换「绑定模式 / 功能模式」；火红莲吃掉落的煤炭/木炭产魔（每次只吃 1 个，可用花格箱 + 木压力板自动投料）。\n\n"
                "绑定模式下先潜行右键魔力发射器，再潜行右键魔力池或奥术 ME 控制器（光束路径不能挡方块，控制器缓存 10,000，消耗 1/tick）。"
            ),
        ),
        Node(
            "s2", "manasteel", "魔力池与魔力钢锭",
            items=["botania:mana_pool", "botania:manasteel_ingot"],
            icon="botania:manasteel_ingot",
            deps=["wand_endoflame"],
            desc="把铁锭丢进存有魔力的魔力池得到 &b魔力钢锭&r，合成奥术 ME 控制器与所有奥术线缆都要用到它。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        # ── 路线 3：气动工艺（PCB 与安全供气） ──
        Node(
            "s2", "compressed_iron", "压缩铁与压力管道",
            items=["pneumaticcraft:compressed_iron_block", "pneumaticcraft:pressure_tube"],
            icon="pneumaticcraft:pressure_tube",
            deps=["hub"],
            desc=(
                "把铁丢在地上以爆炸锤炼成压缩铁（略有损耗，建好压力室后即可无损压制），"
                "再借助钢机器外壳拉出第一代压力管道（耐压上限 5.0 bar）。"
            ),
        ),
        Node(
            "s2", "air_and_safety", "空气压缩机与安全阀",
            items=["pneumaticcraft:air_compressor", "pneumaticcraft:safety_tube_module"],
            icon="pneumaticcraft:air_compressor",
            deps=["compressed_iron"],
            desc=(
                "空气压缩机烧固体燃料打气（过热掉效，可用散热片降温）。\n\n"
                "&e安全阀管道模块&r在 4.9 bar 时自动泄压防炸；给奥术 ME 控制器供气（>4.5 bar 开机、>5.0 bar 会炸）时务必装上它或压力调节器。"
            ),
        ),
        Node(
            "s2", "pressure_chamber", "压力室结构",
            items=[
                "pneumaticcraft:pressure_chamber_wall",
                "pneumaticcraft:pressure_chamber_glass",
                "pneumaticcraft:pressure_chamber_valve",
                "pneumaticcraft:pressure_chamber_interface",
            ],
            icon="pneumaticcraft:pressure_chamber_valve",
            deps=["air_and_safety"],
            desc="至少 3×3×3 空心立方体，八条棱必须用墙壁；六个面中心可装玻璃、气阀（接压力管充气）与一对接口（一进一出，注意朝向）。",
            shape="gear", size=1.5,
        ),
        Node(
            "s2", "pcb_parts", "空板、紫外曝光与蚀刻",
            items=[
                "pneumaticcraft:empty_pcb",
                "pneumaticcraft:uv_light_box",
                "pneumaticcraft:etching_tank",
                "pneumaticcraft:capacitor",
                "pneumaticcraft:transistor",
            ],
            icon="pneumaticcraft:etching_tank",
            deps=["pressure_chamber"],
            desc=(
                "在压力室压出空印刷电路板、电容与晶体管；空板放进 &e紫外灯箱&r 曝光到高成功率后，"
                "送进装有蚀刻酸的 &e蚀刻器&r（加热蚀刻更快）得到未组装电路板。"
            ),
        ),
        Node(
            "s2", "pcb", "印刷电路板（PCB）",
            items=["pneumaticcraft:printed_circuit_board"],
            deps=["pcb_parts"],
            desc="装配完成的 &e印刷电路板&r 是点亮高级电子设备与奥术中枢的精密核心。无人机与装配台等玩法见支线《气动进阶》。",
            shape="gear", size=1.7, xp_reward=25,
        ),
        # ── 路线 4：灾变九唱片 → 外星唱片 → AE 起步三机 & 神秘方块 ──
        Node(
            "s2", "boss_discs_a", "灾变首领唱片（一）",
            items=[
                "cataclysm:music_disc_ancient_remnant",
                "cataclysm:music_disc_ender_guardian",
                "cataclysm:music_disc_maledictus",
                "cataclysm:music_disc_the_harbinger",
            ],
            icon="cataclysm:music_disc_the_harbinger",
            deps=["hub"],
            desc=(
                "分别讨伐沙漠诅咒金字塔「远古遗魂」、末地废墟要塞「末影守卫」、冰霜监狱「咒翼灵骸」与古代工厂「先驱者」。\n\n"
                "每位灾变首领被击败后都会 &a100% 必定掉落&r 专属唱片；寻迹可借助结构罗盘或灾变寻路之眼。"
            ),
        ),
        Node(
            "s2", "boss_discs_b", "灾变首领唱片（二）",
            items=[
                "cataclysm:music_disc_ignis",
                "cataclysm:music_disc_netherite_monstrosity",
                "cataclysm:music_disc_scylla",
                "cataclysm:music_disc_the_leviathan",
            ],
            icon="cataclysm:music_disc_ignis",
            deps=["hub"],
            desc="分别击败下界烈焰竞技场「焰魔」、下界灵魂锻炉「下界合金巨兽」、风暴神殿「斯库拉」、沉没之城「利维坦」，同样 &a100% 必掉&r。",
        ),
        Node(
            "s2", "cataclysmfarer", "第九张：灾变远航者",
            items=["cataclysm:music_disc_the_cataclysmfarer"],
            deps=["boss_discs_a", "boss_discs_b"],
            desc="亲手击败全部八位灾变首领后自动赠予的纪念唱片（若背包已满会掉落在脚下）。每位冒险者仅此一张，切记妥善收好。",
            shape="gear", size=1.5, xp_reward=25,
        ),
        Node(
            "s2", "alien_disc", "外星唱片",
            items=["kubejs:alien_music_disc"],
            deps=["cataclysmfarer"],
            desc=(
                "九首灾变乐章融铸而成的 &d&n外星唱片&r，放入点唱机可聆听《逆星丿辰 - 深空静电》。\n\n"
                "1. 锻造 AE2 充能器、压印器与能源接收器时 &a不会消耗唱片&r；\n"
                "2. 手持它右键 &7无瑕的赛特斯石英母岩&r（普通母岩无效）：&a75%&r 震碎母岩并完好保留唱片，&c25%&r 消耗唱片将其点化为神秘方块。"
            ),
            shape="hexagon", size=2.0, xp_reward=30, min_width=320,
        ),
        Node(
            "s2", "ae_starters", "AE2 起步三机",
            items=["ae2:charger", "ae2:inscriber", "ae2:energy_acceptor"],
            icon="ae2:inscriber",
            deps=["alien_disc", "pcb"],
            desc="充能、压印与纳能三台基础设备，借外星唱片共鸣与气动电路成型（锻造时外星唱片完好保留）。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "s2", "mysterious_cube", "神秘方块",
            items=["ae2:mysterious_cube"],
            deps=["alien_disc"],
            desc=(
                "天外陨石已无迹可寻，唯有手持外星唱片点化「无瑕的赛特斯石英母岩」方能按 75/25 概率唤出神秘方块。\n\n"
                "普通镐敲碎会掉落全部 4 种压印模板与 AE2 指南；精准采集则完整带走方块本身。"
            ),
            shape="gear", size=1.6, xp_reward=25,
        ),
        # ── 四线汇聚 → 处理器 → 奥术 ME 控制器 ──
        Node(
            "s2", "processors", "三种处理器与基础材料",
            items=[
                "ae2:logic_processor",
                "ae2:calculation_processor",
                "ae2:engineering_processor",
                "ae2:fluix_crystal",
                "ae2:quartz_glass",
            ],
            icon="ae2:engineering_processor",
            deps=["ae_starters", "mysterious_cube"],
            desc="压印出逻辑、运算、工程三枚处理器，再备好氟石水晶与石英玻璃，便能着手构筑星网核心。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "s2", "controller", "奥术 ME 控制器",
            items=["arcanegrid:controller"],
            deps=["source_transfer", "manasteel", "processors"],
            desc=(
                "统御整座星网的奥术中枢——普通 ME 控制器已无法运转，唯此核心可用。\n\n"
                "&e三能共鸣&r：同时供给 &dArs 魔源&r（1/tick）、&aBotania 魔力&r（1/tick）与 &6气动气压 > 4.5 bar&r（≤5.0 bar 防炸），缺一即整网断电。\n\n"
                "&e频道法则&r：无临时网络（0 频道）；&b单个控制器单面提供 32 频道&r，&c线缆本身也会单独算频道&r，且&c小机器无法传递频道&r（必须由奥术线缆直连）。"
            ),
            shape="hexagon", size=2.2, xp_reward=40, min_width=340,
        ),
        # ── 3 条核心避坑侧边提示 ──
        Node(
            "s2", "tip_pressure", "控制器 4.5–5.0 bar 气压线",
            check="明白",
            tip_of="air_and_safety", icon="pneumaticcraft:safety_tube_module", xp_reward=5,
            desc="奥术 ME 控制器低于 4.5 bar 直接停机，超过 5.0 bar 会爆炸；串接安全阀或压力调节器稳在 4.6–4.9 bar。",
        ),
        Node(
            "s2", "tip_disc_order", "先做三台起步机，再点母岩",
            check="明白",
            tip_of="alien_disc", icon="ae2:flawless_budding_quartz", xp_reward=5,
            desc="做充能器/压印器/能源接收器不耗外星唱片；右键无瑕母岩有 25% 几率消耗唱片变成神秘方块，顺序别反。",
        ),
        Node(
            "s2", "tip_channels", "奥术控制器频道规则",
            check="明白",
            tip_of="controller", icon="arcanegrid:arcane_dense_smart_cable", xp_reward=5,
            desc=(
                "① 无临时网络（0 频道），不能跳过控制器直接拉网；\n"
                "② 单个控制器&b单面 32 频道&r；\n"
                "③ &c线缆本身也会单独占频道&r，且&c小机器/普通设备无法传递频道&r，设备之间必须由奥术线缆直连。"
            ),
            min_width=300,
        ),
    )
    pos = {
        "hub": (-7.5, 0.0),
        "imbuement": (-4.5, -3.75),
        "source_jar": (-0.25, -3.75),
        "source_transfer": (4.0, -3.75),
        "pure_daisy": (-4.5, -2.0),
        "wand_endoflame": (-0.25, -2.0),
        "manasteel": (4.0, -2.0),
        "compressed_iron": (-5.25, 0.75),
        "air_and_safety": (-3.25, 0.75),
        "tip_pressure": (-3.25, -0.75),
        "pressure_chamber": (-1.25, 0.75),
        "pcb_parts": (0.5, 0.75),
        "pcb": (2.25, 0.75),
        "boss_discs_a": (-5.25, 2.25),
        "boss_discs_b": (-5.25, 3.75),
        "cataclysmfarer": (-3.25, 3.0),
        "alien_disc": (-1.0, 3.0),
        "tip_disc_order": (-1.0, 4.75),
        "ae_starters": (4.0, 1.5),
        "mysterious_cube": (4.0, 3.5),
        "processors": (6.0, 2.5),
        "controller": (7.75, -0.5),
        "tip_channels": (10.0, -0.5),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
