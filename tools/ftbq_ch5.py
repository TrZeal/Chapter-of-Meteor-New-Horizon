"""Chapter 5: Oritech, Another Industrial Line (optional full tutorial, aligned with 1.2.14 & CMNH power buffs)."""

from ftbq_core import Chapter, Node


def build_ch5() -> Chapter:
    ch = Chapter(
        "ch5",
        "12_oritech",
        "Oritech：另一条工业线",
        "oritech:assembler_block",
        order_index=9,
        desc=(
            "本包已移除通用机械并整体加强了 Oritech 发电体系，使它成为全包 FE 电力主力。\n"
            "本章按真实科技树带你学会奥瑞多方块建机、核心原地升级、插件扩展槽、发电矩阵与核反应堆。"
        ),
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch5", "raw_nickel", "粗镍（奥瑞起点）",
            items=["oritech:raw_nickel"],
            deps=["s4:lv_turbine"],
            desc=(
                "奥瑞科技前期用量最大的基础金属矿，在主世界浅层至深层矿洞均能挖到。\n\n"
                "&e入门须知&r：奥瑞的绝大多数机器都是&b多方块结构&r——摆下机器主体方块后，周围会出现半透明虚影，只需往虚影位置塞入对应数量的「机器核心」即可成型。"
            ),
            shape="gear", size=1.6, min_width=340,
        ),
        Node(
            "ch5", "nickel", "镍锭",
            items=["oritech:nickel_ingot"],
            deps=["raw_nickel"],
            desc=(
                "粗镍直接烧炼获得，用来造第一批基础发电机、马达和原始机器核心。\n\n"
                "等磨粉机做好后，把粗矿先丢进磨粉机再烧炼即可实现矿石增产并收获额外副产物。"
            ),
            min_width=300,
        ),
        Node(
            "ch5", "raw_platinum", "粗铂",
            items=["oritech:raw_platinum"],
            deps=["raw_nickel"],
            desc=(
                "主要分布在深板岩层的稀有贵金属，也可作为部分高阶矿石粉碎时的副产物取得。\n\n"
                "前期攒几组粗铂，用来做电炉和后续高级合金。"
            ),
            min_width=300,
        ),
        Node(
            "ch5", "platinum", "铂锭",
            items=["oritech:platinum_ingot"],
            deps=["raw_platinum"],
            desc="粗铂烧炼或粉碎处理得到的铂锭，制作电炉、精良机器核心和核反应堆组件都要用到。",
            min_width=300,
        ),
        Node(
            "ch5", "raw_uranium", "粗铀",
            items=["oritech:raw_uranium"],
            deps=["raw_nickel"],
            desc="同样埋藏在深板岩层的放射性矿石，前期挖到记得先留好，后期走奥瑞核反应堆发巨量电力全靠它。",
            min_width=300,
        ),
        Node(
            "ch5", "uranium_crystal", "铀晶体",
            items=["oritech:uranium_crystal"],
            deps=["raw_uranium"],
            desc="粗铀经磨粉与进一步精炼得到的浓缩铀晶体，用来合成反应堆燃料粒与燃料棒。",
            min_width=300,
        ),
        Node(
            "ch5", "raw_silicon", "粗硅",
            items=["oritech:raw_silicon"],
            deps=["raw_nickel"],
            desc="奥瑞的电子工业基础原料，做电炉、初级储能以及后期离心机加工硅晶圆都离不开它。",
            min_width=300,
        ),
        # ── 基础核心、供电与马达（所有多方块机器的真实起点） ──
        Node(
            "ch5", "core1", "原始机器核心（多方块建机）",
            items=["oritech:machine_core_1"],
            deps=["nickel"],
            desc=(
                "&e建机教程&r：摆下磨粉机、铸造器等奥瑞机器后，右键机器查看需要几块核心，或者直接拿着核心对准主体方块右键，就会自动帮你填进虚影位置成型！\n\n"
                "&b原地升级&r：机器核心共有 1→7 阶，后期做出高阶核心后，直接拆换掉结构里的低阶核心就能在不拆主体的情况下提升整机速度与插件兼容。"
            ),
            min_width=340,
        ),
        Node(
            "ch5", "motor", "马达",
            items=["oritech:motor"],
            deps=["nickel"],
            desc="驱动奥瑞机械臂、磨盘与离心转鼓的通用动力部件；磨粉机、铸造器、装配器和离心机都需要它，建议一次性多备半组。",
            shape="gear", size=1.6, min_width=300,
        ),
        Node(
            "ch5", "basic_gen", "基础发电机（已强化）",
            items=["oritech:basic_generator_block"],
            deps=["nickel"],
            desc=(
                "烧煤炭、木炭、烈焰棒等固体燃料直接发 FE 电力。\n\n"
                "&a本包强化&r：为弥补通用机械移除后的发电缺口，奥瑞全系发电均已加强——基础发电机单机可达 &e96 FE/t&r，既能带动起步加工线，也是升级蒸汽机和燃料发电机的底座。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch5", "energy_pipe", "能量线缆（已提速）",
            items=["oritech:energy_pipe"],
            deps=["basic_gen"],
            desc=(
                "用来串联奥瑞发电机、储能方块与各类用电器，也兼容 AE2 能源接收器、星穹温室能量仓等所有 FE 设备。\n\n"
                "&a本包强化&r：普通能量线缆单管上限已拉高至 &e32,768 FE/t&r，前中期完全不用担心堵线，后期大功率核电再换超导体即可。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "steam_engine", "蒸汽机（3倍蒸汽强化）",
            items=["oritech:steam_engine_block"],
            deps=["energy_pipe"],
            desc=(
                "用基础发电机升级而成的多方块涡轮发电机，只需接入蒸汽（可用奥瑞蒸汽锅炉烧水，或直接接 MI 锅炉产出的蒸汽）即可稳定高功率发电。\n\n"
                "&a本包强化&r：蒸汽发电转化率已提升至 &e3 倍&r，给星穹温室、AE2 网络与中阶奥瑞产线供电性价比极高。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "small_storage", "便携能量存储",
            items=["oritech:small_storage_block"],
            deps=["energy_pipe"],
            desc=(
                "前期好用的电池缓冲箱，放在发电机和机器之间可削峰填谷，防止多台机器同时启动瞬间断电。\n\n"
                "破坏后内部电量会保留在物品上，还能带出去临时给野外设备供电。"
            ),
            min_width=300,
        ),
        # ── 第一批核心加工机 ──
        Node(
            "ch5", "pulverizer", "磨粉机",
            items=["oritech:pulverizer_block"],
            deps=["motor", "core1"],
            desc=(
                "第一台必造的奥瑞加工多方块：把粗矿石粉碎成双倍矿粉，并附带各种副产物粉（如铁粉附带镍、铜粉附带金等）。\n\n"
                "&e自动物流提示&r：奥瑞多方块成型后，机器任意一个外壳核心方块都能作为物品/能量接口，直接贴漏斗或管道就能收发。"
            ),
            min_width=340,
        ),
        Node(
            "ch5", "powered_furnace", "电炉",
            items=["oritech:powered_furnace_block"],
            deps=["platinum", "raw_silicon"],
            desc=(
                "纯烧 FE 电力的多方块熔炉，烧炼速度远高于原版熔炉，且能接速度与效率插件。\n\n"
                "紧贴磨粉机摆好后用物品管串起来，就组成了一套干净利落的自动双倍炼矿线。"
            ),
            min_width=300,
        ),
        Node(
            "ch5", "foundry", "铸造器",
            items=["oritech:foundry_block"],
            deps=["motor", "core1"],
            desc=(
                "奥瑞的合金熔炉：同时投入两种金属锭或粉，熔炼出琥珀金、精金、耐久钢、生物钢等奥瑞专属合金。\n\n"
                "所有中后期机器外壳、电路和超导体都要靠它先炼好合金。"
            ),
            min_width=300,
        ),
        Node(
            "ch5", "assembler", "装配器",
            items=["oritech:assembler_block"],
            deps=["pulverizer", "foundry"],
            desc=(
                "奥瑞最核心的部件制造机，自带 4 格输入槽，用来自动压制处理器、磁力线圈、高级马达与各类插件模块。\n\n"
                "&e扩展技巧&r：机器侧面带方形凹槽的面就是&b插件口&r，把速度/效率/产量插件紧贴凹槽摆放（甚至可用插件扩展器串联多个）即可生效。"
            ),
            shape="gear", size=1.7, xp_reward=20, min_width=340,
        ),
        # ── 中阶电路、离心、精炼与升级 ──
        Node(
            "ch5", "processing_unit", "处理器（中阶分水岭）",
            items=["oritech:processing_unit"],
            deps=["assembler", "powered_furnace", "steam_engine"],
            desc=(
                "在装配器里造出的中阶电子核心，拿到它就正式进入奥瑞中后期。\n\n"
                "由此同步解锁：&b离心机与硅晶圆&r、&6精炼厂与液体发电&r、&e大型光伏与大容量储能&r，以及整套&a升级插件&r。"
            ),
            shape="gear", size=1.6, xp_reward=20, min_width=320,
        ),
        Node(
            "ch5", "centrifuge", "离心机",
            items=["oritech:centrifuge_block"],
            deps=["processing_unit"],
            desc=(
                "既能把混合矿粉、泥块、下界残渣高速分离提纯，在插件口装上&b流体插件&r后还能进行液固混合离心。\n\n"
                "后期做硅晶圆、塑料与高级化工原料都离不开它，建议直接给它配一个流体插件。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "silicon_wafer", "硅晶圆",
            items=["oritech:silicon_wafer"],
            deps=["centrifuge"],
            desc="精密半导体基板，经离心或原子锻炉工艺产出，是制作精良机器核心、高级算力元件与大型光伏板的关键料。",
            min_width=300,
        ),
        Node(
            "ch5", "refinery", "精炼厂",
            items=["oritech:refinery_block"],
            deps=["processing_unit"],
            desc=(
                "多方块化工分馏塔，可以把原油或生物质原料裂解分馏成柴油、涡轮燃料等高热值液体燃料。\n\n"
                "&e搭塔提示&r：精炼厂往上叠加分馏模块层后能同时分离出多种产物，记得把副产物液体接罐或接终极垃圾桶防堵。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "fuel_gen", "燃料发电机",
            items=["oritech:fuel_generator_block"],
            deps=["refinery"],
            desc=(
                "燃烧精炼厂产出的柴油/涡轮燃料发出高功率 FE（本包已强化发电量），一台即可顶多台蒸汽机。\n\n"
                "同样支持在插件口外挂速度与效率插件进一步拉高功率与省油率。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "solar_panel", "大型太阳能电池板",
            items=["oritech:big_solar_panel_block"],
            deps=["processing_unit"],
            desc=(
                "铺在露天平地上的大型多方块光伏阵列，白天自动持续输出稳定 FE，完全零耗材、零维护。\n\n"
                "配合大型能量存储一起用，夜晚靠存电过渡，非常适合给独立分基地或星穹温室供电。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "large_storage", "大型能量存储",
            items=["oritech:large_storage_block"],
            deps=["processing_unit"],
            desc=(
                "多方块高压储电库，单座容量与充放电速率远高于便携储能，能轻松接住高阶发电机和核反应堆的爆发输出。\n\n"
                "在主电网干线上串一座大型储能，随时一眼掌握全基地电力盈亏。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "core3", "中级机器核心",
            items=["oritech:machine_core_3"],
            deps=["processing_unit"],
            desc=(
                "将多方块里的 1 阶原始核心替换成 3 阶中级核心，可立刻提高机器的基础处理速度并开放更多插件连接上限。\n\n"
                "注意：整台机器的规格以内部&e最低阶的核心&r为准，升级时记得把同一台机器里的核心全部换齐。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "core5", "精良机器核心",
            items=["oritech:machine_core_5"],
            deps=["core3", "silicon_wafer"],
            desc="中后期主力核心规格，大幅压缩单次加工耗时，并支持在插件链上串联大量速度与产量插件。",
            min_width=300,
        ),
        Node(
            "ch5", "speed_addon", "速度升级插件",
            items=["oritech:machine_speed_addon"],
            deps=["processing_unit"],
            desc=(
                "直接摆在奥瑞机器的插件口方块旁边即可生效（不需要打开 UI 塞槽位），加快机器运转速度，但也会同步增加单次耗电。\n\n"
                "如果插件口不够用，可以用&b插件扩展器&r向外拉一条扩展链挂十几个插件。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "efficiency_addon", "效率升级插件",
            items=["oritech:machine_efficiency_addon"],
            deps=["processing_unit"],
            desc=(
                "显著降低机器单次加工的 FE 消耗，并且可以和速度插件混挂在同一台机器上互相抵消高耗电。\n\n"
                "挂在燃料发电机或蒸汽机上还能降低燃料消耗，变相提升总发电量。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "yield_addon", "产量升级插件",
            items=["oritech:machine_yield_addon"],
            deps=["processing_unit"],
            desc=(
                "提高磨粉机、粉碎机与部分化工配方的额外产出和副产物触发率。\n\n"
                "优先给负责处理稀有矿石（铂、铀、铱等）的磨粉机装上，收益立竿见影。"
            ),
            min_width=300,
        ),
        # ── 终阶超导体、终极核心与毕业玩具 ──
        Node(
            "ch5", "superconductor", "超导体（终阶枢纽）",
            items=["oritech:superconductor"],
            deps=["core5", "speed_addon", "efficiency_addon", "yield_addon", "large_storage"],
            desc=(
                "奥瑞终阶核心材料，同时本身也是&b零电阻超高通量电力线缆&r，轻松承载核电级别的巨额 FE。\n\n"
                "做出超导体后，即可向终极机器核心、核反应堆与外骨骼动力套装四路毕业冲刺。"
            ),
            shape="gear", size=1.8, xp_reward=30, min_width=320,
        ),
        Node(
            "ch5", "core7", "终极机器核心",
            items=["oritech:machine_core_7"],
            deps=["superconductor"],
            desc="奥瑞最高规格的 7 阶机器核心，把多方块机器的基础倍率与插件容量上限推到极限，整条产线瞬间飞起。",
            min_width=300,
        ),
        Node(
            "ch5", "reactor_controller", "核反应堆控制器",
            items=["oritech:reactor_controller"],
            deps=["superconductor"],
            desc=(
                "奥瑞大型多方块核反应堆的总控核心，经本包强化后是全包最强的 FE 发电站。\n\n"
                "&c安全教程&r：反应堆内部热量过高会导致熔毁爆炸！堆芯内一定要在燃料棒周围配齐&b吸热器、热交换通风口与冷却元件&r，并在控制器中盯着温度曲线慢慢加燃料棒。"
            ),
            min_width=340,
        ),
        Node(
            "ch5", "reactor_wall", "反应堆墙",
            items=["oritech:reactor_wall"],
            deps=["reactor_controller"],
            desc=(
                "用来把反应堆堆芯完全封闭成矩形外壳的防辐射壁（正面可换反应堆玻璃观察内部），控制器、能量输出口和燃料输入口均嵌在墙面上。\n\n"
                "尺寸可在允许范围内自由做大，空间越大越容易塞进多组燃料棒与冷却阵。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "reactor_rod", "单反应堆棒",
            items=["oritech:reactor_rod"],
            deps=["reactor_wall"],
            desc=(
                "放进反应堆内部空间，并往里面通入铀燃料粒即可点火发电；紧邻摆放的多根燃料棒会互相产生中子脉冲增幅，发电量暴涨的同时发热量也会激增。\n\n"
                "新手建议先插单根配满冷却测试稳态温度，再逐步加双联或四联燃料棒。"
            ),
            min_width=340,
        ),
        Node(
            "ch5", "exo_chestplate", "外骨骼胸甲",
            items=["oritech:exo_chestplate"],
            deps=["superconductor"],
            desc="充入 FE 电力即可提供超高护甲与减伤的动力胸甲，电耗尽前耐久不会损坏，可直接放在奥瑞储能方块上快速充电。",
            min_width=300,
        ),
        Node(
            "ch5", "exo_jetpack", "外骨骼喷气背包",
            items=["oritech:exo_jetpack"],
            deps=["exo_chestplate"],
            desc=(
                "在外骨骼胸甲上整合高速喷气推进器，兼具高防御与灵活空战/建厂悬停体验。\n\n"
                "建议在按键设置里确认悬停模式开关，配合大电池或无线充电饰品基本告别地形限制。"
            ),
            min_width=320,
        ),
        Node(
            "ch5", "portable_laser", "末影电磁炮",
            items=["oritech:portable_laser"],
            deps=["superconductor"],
            desc=(
                "充能即可远程发射高能激光束的终局多功能工具，既能瞬掘远处的矿脉与障碍物，也能远距离输出高额伤害。\n\n"
                "无需弹药，只需定期在储能方块里补电即可无限复用。"
            ),
            shape="gear", size=1.6, xp_reward=25, min_width=300,
        ),
    )
    pos = {
        # 左侧起点：粗镍分三路（上：铀/铂/硅，中：加工线，下：发电线）
        "raw_nickel": (-9.5, 0.0),
        "raw_uranium": (-9.5, -3.75),
        "uranium_crystal": (-7.75, -3.75),
        "raw_platinum": (-7.5, -2.25),
        "platinum": (-5.75, -2.25),
        "raw_silicon": (-6.75, -1.0),
        "powered_furnace": (-3.25, -1.75),
        # 中路：镍 -> 核心/马达 -> 磨粉/铸造 -> 装配器
        "nickel": (-7.5, 1.0),
        "core1": (-5.75, 0.0),
        "motor": (-5.75, 1.75),
        "pulverizer": (-3.75, 0.0),
        "foundry": (-3.75, 1.75),
        "assembler": (-1.75, 1.0),
        # 下路：基础发电 -> 线缆 -> 蒸汽机/小储能
        "basic_gen": (-6.5, 3.75),
        "energy_pipe": (-4.5, 3.75),
        "steam_engine": (-2.25, 3.25),
        "small_storage": (-2.5, 4.75),
        # 中央枢纽：处理器
        "processing_unit": (0.25, 1.0),
        # 处理器扇出（从上到下整齐排列，上方为支线，下方收敛至超导体）
        "solar_panel": (0.25, -3.75),
        "refinery": (1.75, -3.75),
        "fuel_gen": (3.5, -3.75),
        "centrifuge": (2.5, -2.25),
        "silicon_wafer": (4.0, -2.25),
        "core3": (2.75, -0.75),
        "core5": (5.25, -1.5),
        "speed_addon": (3.25, 0.5),
        "efficiency_addon": (3.25, 2.0),
        "yield_addon": (3.25, 3.5),
        "large_storage": (3.25, 5.0),
        # 终阶枢纽：超导体 -> 四条终局分支
        "superconductor": (6.75, 1.0),
        "core7": (9.0, -1.75),
        "reactor_controller": (9.0, -0.25),
        "reactor_wall": (10.75, -0.25),
        "reactor_rod": (12.5, -0.25),
        "exo_chestplate": (9.0, 1.75),
        "exo_jetpack": (10.75, 1.75),
        "portable_laser": (9.0, 3.5),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
