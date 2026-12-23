"""Main Stage 3: Star-Net & Quantum Industry (Build full Arcane ME autocrafting -> Complete MI LV to Quantum)."""

from ftbq_core import Chapter, Node


def build_s3() -> Chapter:
    ch = Chapter(
        "s3",
        "03_me_and_quantum",
        "第三阶段：星网与量子工业",
        "modern_industrialization:quantum_circuit",
        order_index=2,
        desc=(
            "拉奥术线缆、搭 ME 仓储与自动合成 CPU 并炸出量子纠缠奇点；"
            "随后借助 AE2 自动合成把现代工业化从低压（LV）推到中压（电子电路）、高压（数字电路）、炼钛、核反应堆与量子电路。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        # ── 前半段：搭建奥术 ME 自动合成网络 ──
        Node(
            "s3", "arcane_cables", "奥术智能与致密线缆",
            items=["arcanegrid:arcane_smart_cable", "arcanegrid:arcane_dense_smart_cable"],
            icon="arcanegrid:arcane_smart_cable",
            deps=["s2:controller"],
            desc=(
                "普通 AE2 线缆无法铺设，需以 &d奥术智能线缆（8 频道）&r 与 &d致密线缆（32 频道）&r 织就星网。\n\n"
                "切记&c线缆本身也会占频道&r且小机器不传频道，尽量从控制器各面拉出致密主干；可用染料分色防串线，单根放合成格可洗回透明。"
            ),
            shape="hexagon", size=1.8, xp_reward=15, min_width=320,
        ),
        Node(
            "s3", "energy_and_fiber", "能源元件与石英纤维",
            items=["ae2:energy_cell", "ae2:quartz_fiber"],
            icon="ae2:energy_cell",
            deps=["arcane_cables"],
            desc="能源元件存 AE 电量防止高耗电掉网；石英纤维只传电不传频道，可正常贴在奥术线缆上隔离子网。",
        ),
        Node(
            "s3", "storage_terminal", "ME 驱动器与合成终端",
            items=["ae2:drive", "ae2:item_storage_cell_1k", "ae2:crafting_terminal"],
            icon="ae2:crafting_terminal",
            deps=["arcane_cables"],
            desc="驱动器（10 槽）插存储元件、奥术线缆贴合成终端，统一存取与合成网内物品。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "s3", "autocraft_pattern", "样板终端与样板供应器",
            items=["ae2:pattern_encoding_terminal", "ae2:blank_pattern", "ae2:pattern_provider"],
            icon="ae2:pattern_provider",
            deps=["storage_terminal"],
            desc="样板终端可写「合成样板」（配分子装配室）与「处理样板」（配 MI 机器/压印器），放进样板供应器即可自动推料收成品。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "s3", "crafting_cpu", "合成 CPU",
            items=[
                "ae2:crafting_unit",
                "ae2:crafting_accelerator",
                "ae2:crafting_monitor",
                "ae2:1k_crafting_storage",
            ],
            icon="ae2:1k_crafting_storage",
            deps=["autocraft_pattern"],
            desc="拼成长方体多方块（至少 1 块合成存储器），加并行处理单元提高并发步数、加显示面板查看卡料步骤。",
            shape="gear", size=1.7, xp_reward=20,
        ),
        Node(
            "s3", "wireless_ae", "无线合成终端",
            items=["ae2:wireless_access_point", "ae2:wireless_crafting_terminal"],
            icon="ae2:wireless_crafting_terminal",
            deps=["crafting_cpu"],
            desc="无线接入点插无线增幅卡扩大覆盖，将无线合成终端放进接入点绑定后可在范围内随时存取与下单。",
        ),
        Node(
            "s3", "entangled_singularity", "量子纠缠奇点",
            items=["ae2:quantum_entangled_singularity"],
            deps=["wireless_ae"],
            desc=(
                "以物质聚合器将海量杂物坍缩成奇点，再与末影粉一同爆破，便可得到一对跨越空间的 &d&n量子纠缠奇点&r。\n\n"
                "握住它即可提前迈入第四阶段《权能纪元》。"
            ),
            shape="hexagon", size=2.0, xp_reward=30,
        ),
        # ── 后半段：现代工业化电力线（LV → 量子电路） ──
        Node(
            "s3", "lv_turbine", "低压电力（LV）",
            items=["modern_industrialization:lv_steam_turbine", "modern_industrialization:electric_furnace"],
            icon="modern_industrialization:lv_steam_turbine",
            deps=["crafting_cpu", "s1:analog_circuit"],
            desc="钢锅炉蒸汽接进低压蒸汽涡轮机输出 LV 电力，注意核对进汽口、电缆输出面与 LV 电缆等级。",
            shape="hexagon", size=1.8, xp_reward=25,
        ),
        Node(
            "s3", "lv_line", "LV 电动加工线",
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
            shape="gear", size=1.5,
        ),
        Node(
            "s3", "lv_packers", "电动打包与拆包机",
            items=["modern_industrialization:electric_packer", "modern_industrialization:electric_unpacker"],
            icon="modern_industrialization:electric_packer",
            deps=["lv_turbine"],
            desc="打包机自动压双层锭、金属块与组合零件，拆包机把块拆回散料。",
        ),
        Node(
            "s3", "oil_diesel", "蒸馏室与柴油发电",
            items=[
                "modern_industrialization:distillery",
                "modern_industrialization:diesel_bucket",
                "modern_industrialization:lv_diesel_generator",
            ],
            icon="modern_industrialization:distillery",
            deps=["lv_turbine"],
            desc="分馏原油得到柴油和石化基础液体（做塑料与化工料必经），柴油发电机单机发电量高于蒸汽涡轮。",
        ),
        Node(
            "s3", "mv_turbine", "中压电网（MV）",
            items=["modern_industrialization:mv_steam_turbine", "modern_industrialization:turbo_machine_hull"],
            icon="modern_industrialization:mv_steam_turbine",
            deps=["lv_line", "lv_packers", "oil_diesel"],
            desc="升级中压蒸汽涡轮机（或中压柴油发电机）与中级机器框架，同步更换 MV 电缆或用变压器降压。",
            shape="gear", size=1.8, xp_reward=30,
        ),
        Node(
            "s3", "mv_chem", "化学反应釜与电解机",
            items=["modern_industrialization:chemical_reactor", "modern_industrialization:electrolyzer"],
            icon="modern_industrialization:chemical_reactor",
            deps=["mv_turbine"],
            desc="化工核心设备：合成塑料、酸液、炼钛前体（四氯化钛等），以及电解铝、氢、氧、氯。",
        ),
        Node(
            "s3", "electronic_circuit", "电子电路（MV）",
            items=["modern_industrialization:electronic_circuit"],
            deps=["mv_turbine"],
            desc="MI 第二级（MV）电路板（由模拟电路升级），第四阶段 &b创造资源单元 II&r 需要它。",
            shape="gear", size=1.5,
        ),
        Node(
            "s3", "hv_turbine", "高压电网（HV）",
            items=[
                "modern_industrialization:hv_steam_turbine",
                "modern_industrialization:advanced_machine_hull",
            ],
            icon="modern_industrialization:hv_steam_turbine",
            deps=["mv_chem", "electronic_circuit"],
            desc="升级高压发电与进阶机器框架，准备给电力高炉与高压机器供能。",
            shape="gear", size=1.8, xp_reward=30,
        ),
        Node(
            "s3", "digital_circuit", "数字电路（HV）",
            items=["modern_industrialization:digital_circuit"],
            deps=["hv_turbine"],
            desc="MI 第三级（HV）电路板（由电子电路升级），第四阶段 &b创造资源单元 III&r 需要它。",
            shape="gear", size=1.5,
        ),
        Node(
            "s3", "ebf", "电力高炉",
            items=["modern_industrialization:electric_blast_furnace"],
            deps=["hv_turbine"],
            desc="高温多方块电炉，炼制 &a钛&r 与后期合金的必需设备。注意线圈等级，且运行中途断电会导致配方进度回退。",
        ),
        Node(
            "s3", "titanium", "钛锭与钛板",
            items=["modern_industrialization:titanium_ingot", "modern_industrialization:titanium_plate"],
            icon="modern_industrialization:titanium_ingot",
            deps=["ebf"],
            desc="电力高炉淬炼出的轻盈硬金属，是铸造量子外壳与后期尖端器具的关键材料。",
            shape="gear", size=1.6,
        ),
        Node(
            "s3", "implosion", "内爆压缩机",
            items=["modern_industrialization:implosion_compressor"],
            deps=["titanium"],
            desc="消耗工业 TNT 压制钨、铱等高密度材料，做量子外壳的前置设备。",
        ),
        Node(
            "s3", "reactor", "核反应堆",
            items=["modern_industrialization:nuclear_reactor"],
            deps=["titanium"],
            desc="多方块核反应堆，用于后期高功率发电与核材料加工；摆燃料棒和散热/冷却组件前先算好热量。",
        ),
        Node(
            "s3", "quantum_casing", "量子机器外壳",
            items=["modern_industrialization:quantum_machine_casing"],
            deps=["implosion", "reactor", "digital_circuit"],
            desc="能承受高能粒子与极端算力的顶级机壳，标志着工业产线正式踏入量子纪元。",
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "s3", "quantum_circuit", "量子电路",
            items=["modern_industrialization:quantum_circuit"],
            deps=["quantum_casing"],
            desc=(
                "现代工业化的算力巅峰。\n\n"
                "后续无论是高阶创造资源单元还是终局权能器具都会频繁需求，建议趁早挂进 AE2 自动合成产线。"
            ),
            shape="hexagon", size=2.2, xp_reward=40,
        ),
        # ── 2 条侧边提示 ──
        Node(
            "s3", "tip_voltage", "电压等级隔离",
            check="明白",
            tip_of="mv_turbine", xp_reward=5,
            desc="&7MI 的 LV / MV / HV 电缆和能源仓按等级隔离，不能混接；升压时需更换对应电缆或加装变压器。",
        ),
        Node(
            "s3", "tip_ebf", "电力高炉别断电",
            check="明白",
            tip_of="ebf", xp_reward=5,
            desc="&7电力高炉炼钛持续耗电高，供电不足会直接掉进度；接稳高压电网再批量投料。",
        ),
    )
    pos = {
        "arcane_cables": (-9.5, -2.75),
        "energy_and_fiber": (-9.5, -0.5),
        "storage_terminal": (-7.5, -2.75),
        "autocraft_pattern": (-5.5, -2.75),
        "crafting_cpu": (-3.5, -2.75),
        "wireless_ae": (-1.5, -2.75),
        "entangled_singularity": (0.5, -2.75),
        "lv_turbine": (-4.5, 1.25),
        "lv_line": (-2.75, -0.25),
        "lv_packers": (-2.75, 1.25),
        "oil_diesel": (-2.75, 2.75),
        "mv_turbine": (-1.0, 1.25),
        "tip_voltage": (-1.0, -0.75),
        "mv_chem": (0.75, 0.25),
        "electronic_circuit": (0.75, 2.25),
        "hv_turbine": (2.5, 1.25),
        "ebf": (4.25, -0.25),
        "tip_ebf": (4.25, -2.0),
        "digital_circuit": (6.0, 2.5),
        "titanium": (6.0, -0.25),
        "implosion": (7.75, -1.25),
        "reactor": (7.75, 0.5),
        "quantum_casing": (9.5, 0.75),
        "quantum_circuit": (11.75, 0.75),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
