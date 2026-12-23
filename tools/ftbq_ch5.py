"""Chapter 5: Oritech, Another Industrial Line (optional, aligned with real 1.2.14 recipes)."""

from ftbq_core import Chapter, Node


def build_ch5() -> Chapter:
    ch = Chapter(
        "ch5",
        "12_oritech",
        "Oritech：另一条工业线",
        "oritech:assembler_block",
        order_index=7,
        desc="经过发电强化的独立工业与主力发电线：加工、蒸汽/燃料/光伏发电、核反应堆、插件升级与动力装甲。",
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch5", "raw_nickel", "粗镍",
            items=["oritech:raw_nickel"],
            deps=["s3:lv_turbine"],
            desc="Oritech 前期最常用的基础矿石，烧成镍锭后即可开始造基础发电机和加工机。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch5", "nickel", "镍锭",
            items=["oritech:nickel_ingot"],
            deps=["raw_nickel"],
            desc="粗镍烧炼所得，基础发电机、马达和第一批多方块机器都要用到。",
        ),
        Node(
            "ch5", "raw_platinum", "粗铂",
            items=["oritech:raw_platinum"],
            deps=["raw_nickel"],
            desc="较稀有的深层金属矿，用于制作电炉与中后期高级合金。",
        ),
        Node(
            "ch5", "platinum", "铂锭",
            items=["oritech:platinum_ingot"],
            deps=["raw_platinum"],
            desc="粗铂烧炼或粉碎处理得到的铂锭。",
        ),
        Node(
            "ch5", "raw_uranium", "粗铀",
            items=["oritech:raw_uranium"],
            deps=["raw_nickel"],
            desc="放射性矿石，供后期 Oritech 核反应堆路线使用。",
        ),
        Node(
            "ch5", "uranium_crystal", "铀晶体",
            items=["oritech:uranium_crystal"],
            deps=["raw_uranium"],
            desc="粗铀加工得到的铀晶体，制作反应堆燃料棒的原料。",
        ),
        Node(
            "ch5", "raw_silicon", "粗硅",
            items=["oritech:raw_silicon"],
            deps=["raw_nickel"],
            desc="Oritech 的硅系原料，做电炉、储能和硅晶圆都要用到。",
        ),
        # ── 基础核心、供电与马达（所有多方块机器的真实起点） ──
        Node(
            "ch5", "core1", "原始机器核心",
            items=["oritech:machine_core_1"],
            deps=["nickel"],
            desc="搭建 Oritech 多方块机器用的基础核心方块，后期可原地替换为更高级的核心提速。",
        ),
        Node(
            "ch5", "motor", "马达",
            items=["oritech:motor"],
            deps=["nickel"],
            desc="驱动各类多方块工业机械的通用动力部件，磨粉机、铸造器、装配器和离心机都离不开它。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch5", "basic_gen", "基础发电机",
            items=["oritech:basic_generator_block"],
            deps=["nickel"],
            desc="烧固体燃料发FE电力（已整体加强奥瑞全系发电倍率），也是升级蒸汽机与燃料发电机的起点。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch5", "energy_pipe", "能量线缆",
            items=["oritech:energy_pipe"],
            deps=["basic_gen"],
            desc="用于串联发电机、储能与各台加工设备的能量导管。",
        ),
        Node(
            "ch5", "steam_engine", "蒸汽机",
            items=["oritech:steam_engine_block"],
            deps=["energy_pipe"],
            desc="由基础发电机升级而来，通入蒸汽即可稳定发电。",
        ),
        Node(
            "ch5", "small_storage", "便携能量存储",
            items=["oritech:small_storage_block"],
            deps=["energy_pipe"],
            desc="初级储电方块，用来存电和稳压。",
        ),
        # ── 第一批核心加工机 ──
        Node(
            "ch5", "pulverizer", "磨粉机",
            items=["oritech:pulverizer_block"],
            deps=["motor", "core1"],
            desc="将矿石和材料磨成粉，既能矿石增产，也是后续合金与晶圆的前置机器。",
        ),
        Node(
            "ch5", "powered_furnace", "电炉",
            items=["oritech:powered_furnace_block"],
            deps=["platinum", "raw_silicon"],
            desc="消耗电力的多方块熔炉，可插升级插件提速，适合接入自动化产线。",
        ),
        Node(
            "ch5", "foundry", "铸造器",
            items=["oritech:foundry_block"],
            deps=["motor", "core1"],
            desc="合金熔炼机，用来把两种金属熔成琥珀金、精金等 Oritech 专用合金。",
        ),
        Node(
            "ch5", "assembler", "装配器",
            items=["oritech:assembler_block"],
            deps=["pulverizer", "foundry"],
            desc="自动装配处理器、高级马达与机器零件的核心加工机。",
            shape="gear", size=1.7, xp_reward=20,
        ),
        # ── 中阶电路、离心、精炼与升级 ──
        Node(
            "ch5", "processing_unit", "处理器",
            items=["oritech:processing_unit"],
            deps=["assembler", "powered_furnace", "steam_engine"],
            desc="在装配器里合成的中阶核心芯片，解锁离心机、精炼厂、升级插件与高级机器。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "ch5", "centrifuge", "离心机",
            items=["oritech:centrifuge_block"],
            deps=["processing_unit"],
            desc="用来分离混合粉末或加装流体插件处理液体，加工硅晶圆和化工料都要靠它。",
        ),
        Node(
            "ch5", "silicon_wafer", "硅晶圆",
            items=["oritech:silicon_wafer"],
            deps=["centrifuge"],
            desc="通过离心机或原子锻炉制成，制作高级计算元件与精良机器核心的必需材料。",
        ),
        Node(
            "ch5", "refinery", "精炼厂",
            items=["oritech:refinery_block"],
            deps=["processing_unit"],
            desc="分馏原油与生物燃料，产出可供燃料发电机使用的液体燃料。",
        ),
        Node(
            "ch5", "fuel_gen", "燃料发电机",
            items=["oritech:fuel_generator_block"],
            deps=["refinery"],
            desc="消耗精炼厂产出的液体燃料，单机发电功率远高于基础发电机。",
        ),
        Node(
            "ch5", "solar_panel", "大型太阳能电池板",
            items=["oritech:big_solar_panel_block"],
            deps=["processing_unit"],
            desc="多方块光伏发电板，放露天即可在白天持续产电，免维护。",
        ),
        Node(
            "ch5", "large_storage", "大型能量存储",
            items=["oritech:large_storage_block"],
            deps=["processing_unit"],
            desc="大容量储电多方块，可给后期高耗电设备兜底。",
        ),
        Node(
            "ch5", "core3", "中级机器核心",
            items=["oritech:machine_core_3"],
            deps=["processing_unit"],
            desc="替换原始核心后可提高机器的基础速度与插件容量。",
        ),
        Node(
            "ch5", "core5", "精良机器核心",
            items=["oritech:machine_core_5"],
            deps=["core3", "silicon_wafer"],
            desc="进一步突破加工速度与插件槽位上限的精良机器核心。",
        ),
        Node(
            "ch5", "speed_addon", "速度升级插件",
            items=["oritech:machine_speed_addon"],
            deps=["processing_unit"],
            desc="接在机器插件口加快工作速度，但会提高单次耗电。",
        ),
        Node(
            "ch5", "efficiency_addon", "效率升级插件",
            items=["oritech:machine_efficiency_addon"],
            deps=["processing_unit"],
            desc="降低机器耗电量，常和速度插件搭配使用。",
        ),
        Node(
            "ch5", "yield_addon", "产量升级插件",
            items=["oritech:machine_yield_addon"],
            deps=["processing_unit"],
            desc="提高磨粉和部分加工配方的副产物产出率。",
        ),
        # ── 终阶超导体、终极核心与毕业玩具 ──
        Node(
            "ch5", "superconductor", "超导体",
            items=["oritech:superconductor"],
            deps=["core5", "speed_addon", "efficiency_addon", "yield_addon", "large_storage"],
            desc="Oritech 后期核心材料，终极机器核心、核反应堆与动力装甲都要用到。",
            shape="gear", size=1.8, xp_reward=30,
        ),
        Node(
            "ch5", "core7", "终极机器核心",
            items=["oritech:machine_core_7"],
            deps=["superconductor"],
            desc="最高规格的终极机器核心，可将多方块机器的运转效率推至极限。",
        ),
        Node(
            "ch5", "reactor_controller", "核反应堆控制器",
            items=["oritech:reactor_controller"],
            deps=["superconductor"],
            desc="Oritech 核反应堆的控制核心，搭建前注意留足冷却组件防止过热熔毁。",
        ),
        Node(
            "ch5", "reactor_wall", "反应堆墙",
            items=["oritech:reactor_wall"],
            deps=["reactor_controller"],
            desc="围成核反应堆堆芯的外壁方块。",
        ),
        Node(
            "ch5", "reactor_rod", "单反应堆棒",
            items=["oritech:reactor_rod"],
            deps=["reactor_wall"],
            desc="装入铀燃料粒后即可启动核反应堆发电。",
        ),
        Node(
            "ch5", "exo_chestplate", "外骨骼胸甲",
            items=["oritech:exo_chestplate"],
            deps=["superconductor"],
            desc="充能穿戴的动力护甲核心部件。",
        ),
        Node(
            "ch5", "exo_jetpack", "外骨骼喷气背包",
            items=["oritech:exo_jetpack"],
            deps=["exo_chestplate"],
            desc="带喷气推进功能的升级版外骨骼胸甲。",
        ),
        Node(
            "ch5", "portable_laser", "末影电磁炮",
            items=["oritech:portable_laser"],
            deps=["superconductor"],
            desc="消耗电力的手持高能激光工具，既能远程采矿也能打怪。",
            shape="gear", size=1.6, xp_reward=25,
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
