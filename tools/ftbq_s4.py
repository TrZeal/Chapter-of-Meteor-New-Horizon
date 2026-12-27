"""Main Stage 4 (大学): Electric & Quantum Industry (MI LV -> MV -> HV -> Titanium -> Reactor -> Quantum Circuit)."""

from ftbq_core import Chapter, Node


def build_s4() -> Chapter:
    ch = Chapter(
        "s4",
        "04_uni_quantum_industry",
        "大学：电力与量子工业",
        "modern_industrialization:quantum_circuit",
        order_index=3,
        desc=(
            "借助高中的 AE2 自动合成网络，把现代工业化从低压（LV）一路推到中压（电子电路）、"
            "高压（数字电路）、电力高炉炼钛、核反应堆与量子电路。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s4", "lv_turbine", "低压电力（LV）",
            items=["modern_industrialization:lv_steam_turbine", "modern_industrialization:electric_furnace"],
            icon="modern_industrialization:lv_steam_turbine",
            deps=["s3:crafting_cpu", "s1:analog_circuit"],
            desc="钢锅炉蒸汽接进低压蒸汽涡轮机输出 LV 电力，注意核对进汽口、电缆输出面与 LV 电缆等级。",
            shape="hexagon", size=1.8, xp_reward=25, pos=(-8.25, 0.0),
        ),
        Node(
            "s4", "lv_line", "LV 电动加工线",
            items=[
                "modern_industrialization:electric_macerator",
                "modern_industrialization:electric_compressor",
                "modern_industrialization:electric_wiremill",
                "modern_industrialization:electric_cutting_machine",
                "modern_industrialization:electric_mixer",
            ],
            icon="modern_industrialization:electric_wiremill",
            deps=["lv_turbine"],
            desc="研磨、压缩、线材轧机、切割与搅拌全部换成电动版，贴上 AE2 样板供应器自动化处理板、线、杆、齿轮和合金粉。",
            shape="gear", size=1.5, pos=(-6.25, -1.75),
        ),
        Node(
            "s4", "lv_packers", "电动打包与拆包机",
            items=["modern_industrialization:electric_packer", "modern_industrialization:electric_unpacker"],
            icon="modern_industrialization:electric_packer",
            deps=["lv_turbine"],
            desc="打包机自动压双层锭、金属块与组合零件，拆包机把块拆回散料。",
            pos=(-6.25, 0.0),
        ),
        Node(
            "s4", "oil_diesel", "蒸馏室与柴油发电",
            items=[
                "modern_industrialization:distillery",
                "modern_industrialization:diesel_bucket",
                "modern_industrialization:lv_diesel_generator",
            ],
            icon="modern_industrialization:distillery",
            deps=["lv_turbine"],
            desc="分馏原油得到柴油和石化基础液体（做塑料与化工料必经），柴油发电机单机发电量高于蒸汽涡轮。",
            pos=(-6.25, 1.75),
        ),
        Node(
            "s4", "mv_turbine", "中压电网（MV）",
            items=["modern_industrialization:mv_steam_turbine", "modern_industrialization:turbo_machine_hull"],
            icon="modern_industrialization:mv_steam_turbine",
            deps=["lv_line", "lv_packers", "oil_diesel"],
            desc="升级中压蒸汽涡轮机（或中压柴油发电机）与中级机器框架，同步更换 MV 电缆或用变压器降压。",
            shape="gear", size=1.8, xp_reward=30, pos=(-4.25, 0.0),
        ),
        Node(
            "s4", "mv_chem", "化学反应釜与电解机",
            items=["modern_industrialization:chemical_reactor", "modern_industrialization:electrolyzer"],
            icon="modern_industrialization:chemical_reactor",
            deps=["mv_turbine"],
            desc="化工核心设备：合成塑料、酸液、炼钛前体（四氯化钛等），以及电解铝、氢、氧、氯。",
            pos=(-2.25, -1.25),
        ),
        Node(
            "s4", "electronic_circuit", "电子电路（MV）",
            items=["modern_industrialization:electronic_circuit"],
            deps=["mv_turbine"],
            desc="MI 第二级（MV）电路板（由模拟电路升级），研究生《权能纪元》的 &b创造资源单元 II&r 需要它。",
            shape="gear", size=1.5, pos=(-2.25, 1.25),
        ),
        Node(
            "s4", "hv_turbine", "高压电网（HV）",
            items=[
                "modern_industrialization:hv_steam_turbine",
                "modern_industrialization:advanced_machine_hull",
            ],
            icon="modern_industrialization:hv_steam_turbine",
            deps=["mv_chem", "electronic_circuit"],
            desc="升级高压发电与进阶机器框架，准备给电力高炉与高压机器供能。",
            shape="gear", size=1.8, xp_reward=30, pos=(-0.25, 0.0),
        ),
        Node(
            "s4", "ebf", "电力高炉",
            items=["modern_industrialization:electric_blast_furnace"],
            deps=["hv_turbine"],
            desc="高温多方块电炉，炼制 &a钛&r 与后期合金的必需设备。注意线圈等级，且运行中途断电会导致配方进度回退。",
            pos=(1.75, -1.25),
        ),
        Node(
            "s4", "digital_circuit", "数字电路（HV）",
            items=["modern_industrialization:digital_circuit"],
            deps=["hv_turbine"],
            desc="MI 第三级（HV）电路板（由电子电路升级），研究生《权能纪元》的 &b创造资源单元 III&r 需要它。",
            shape="gear", size=1.5, pos=(3.75, 1.75),
        ),
        Node(
            "s4", "titanium", "钛锭与钛板",
            items=["modern_industrialization:titanium_ingot", "modern_industrialization:titanium_plate"],
            icon="modern_industrialization:titanium_ingot",
            deps=["ebf"],
            desc="电力高炉淬炼出的轻盈硬金属，是铸造量子外壳与后期尖端器具的关键材料。",
            shape="gear", size=1.6, pos=(3.75, -1.25),
        ),
        Node(
            "s4", "implosion", "内爆压缩机",
            items=["modern_industrialization:implosion_compressor"],
            deps=["titanium"],
            desc="消耗工业 TNT 压制钨、铱等高密度材料，做量子外壳的前置设备。",
            pos=(5.75, -2.0),
        ),
        Node(
            "s4", "reactor", "核反应堆",
            items=["modern_industrialization:nuclear_reactor"],
            deps=["titanium"],
            desc="多方块核反应堆，用于后期高功率发电与核材料加工；摆燃料棒和散热/冷却组件前先算好热量。",
            pos=(5.75, -0.25),
        ),
        Node(
            "s4", "quantum_casing", "量子机器外壳",
            items=["modern_industrialization:quantum_machine_casing"],
            deps=["implosion", "reactor", "digital_circuit"],
            desc="能承受高能粒子与极端算力的顶级机壳，标志着工业产线正式踏入量子纪元。",
            shape="gear", size=1.8, xp_reward=25, pos=(7.75, 0.0),
        ),
        Node(
            "s4", "quantum_circuit", "量子电路",
            items=["modern_industrialization:quantum_circuit"],
            deps=["quantum_casing"],
            desc=(
                "现代工业化的算力巅峰。\n\n"
                "后续无论是研究生的高阶创造资源单元还是博士后的终局权能器具都会频繁需求，建议趁早挂进 AE2 自动合成产线。"
            ),
            shape="hexagon", size=2.2, xp_reward=40, pos=(10.25, 0.0),
        ),
        # ── 2 条侧边提示 ──
        Node(
            "s4", "tip_voltage", "电压等级隔离",
            check="明白",
            tip_of="mv_turbine", xp_reward=5, pos=(-4.25, -2.25),
            desc="&7MI 的 LV / MV / HV 电缆和能源仓按等级隔离，不能混接；升压时需更换对应电缆或加装变压器。",
        ),
        Node(
            "s4", "tip_ebf", "电力高炉别断电",
            check="明白",
            tip_of="ebf", xp_reward=5, pos=(1.75, -3.25),
            desc="&7电力高炉炼钛持续耗电高，供电不足会直接掉进度；接稳高压电网再批量投料。",
        ),
    )
    return ch
