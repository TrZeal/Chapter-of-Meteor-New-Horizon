"""Main Chapter 6: Electric and Quantum Industry (Modern Industrialization LV -> Quantum)."""

from ftbq_core import Chapter, Node


def build_ch1b() -> Chapter:
    ch = Chapter(
        "ch1b",
        "06_electric_and_quantum",
        "第六章：电力与量子工业",
        "modern_industrialization:quantum_circuit",
        order_index=5,
        desc=(
            "搭好奥术 ME 自动合成后，正式推进现代工业化电力线：从低压（LV）蒸汽涡轮、中压（电子电路）、高压（数字电路）、"
            "电力高炉炼钛与核反应堆一路做到「量子电路」，供第七章五阶资源单元与终章第一/二梯队权能卡使用。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch1b", "lv_turbine", "低压蒸汽涡轮机",
            items=["modern_industrialization:lv_steam_turbine"],
            deps=["ch1:analog_circuit", "ch1:steel_boiler", "ch1:steel_furnace", "ch1:steam_quarry"],
            desc=(
                "把钢锅炉的蒸汽接入 &a低压蒸汽涡轮机&r 输出 LV 电力。\n\n"
                "注意核对进汽口、电缆输出面以及电缆的电压等级。"
            ),
            shape="hexagon", size=1.8, xp_reward=25,
        ),
        Node(
            "ch1b", "electric_furnace", "电炉",
            items=["modern_industrialization:electric_furnace"],
            deps=["lv_turbine"],
            desc="用电烧炼的基础机器，比蒸汽炉更快，也更容易配合自动输入输出与 AE2 样板。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch1b", "electric_macerator", "电动研磨机",
            items=["modern_industrialization:electric_macerator"],
            deps=["electric_furnace"],
            desc="用电磨矿和磨粉，接低压电缆即可工作，升级加速后速度提升明显。",
        ),
        Node(
            "ch1b", "electric_compressor", "电动压缩机",
            items=["modern_industrialization:electric_compressor"],
            deps=["electric_furnace"],
            desc="电动压板机，配合 AE2 样板供应器自动化压制各类金属板和环。",
        ),
        Node(
            "ch1b", "electric_packer", "电动打包机",
            items=["modern_industrialization:electric_packer"],
            deps=["electric_furnace"],
            desc="用来自动合成双层锭、金属块以及需要多件拼装的零件。",
        ),
        Node(
            "ch1b", "electric_unpacker", "电动拆包机",
            items=["modern_industrialization:electric_unpacker"],
            deps=["electric_packer"],
            desc="把块或打包好的材料拆回散料，常和打包机搭配做自动化。",
        ),
        Node(
            "ch1b", "electric_wiremill", "电动线材轧机",
            items=["modern_industrialization:electric_wiremill"],
            deps=["electric_furnace"],
            desc="专职拉制金属导线，中后期做电缆、线圈和电路板都大量依赖它。",
        ),
        Node(
            "ch1b", "electric_cutter", "电动切割机",
            items=["modern_industrialization:electric_cutting_machine"],
            deps=["electric_furnace"],
            desc="通水或润滑油切割杆、螺栓和齿轮，比手搓省大量金属。",
        ),
        Node(
            "ch1b", "electric_mixer", "电动搅拌机",
            items=["modern_industrialization:electric_mixer"],
            deps=["electric_furnace"],
            desc="混合金属粉与化工流体，合金配料和塑料前体都要经过它。",
        ),
        Node(
            "ch1b", "distillery", "蒸馏室",
            items=["modern_industrialization:distillery"],
            deps=["lv_turbine"],
            desc="把原油分馏成燃油和化工基础液体，后面建石油化工和柴油发电都靠它。",
        ),
        Node(
            "ch1b", "diesel", "柴油桶",
            items=["modern_industrialization:diesel_bucket"],
            deps=["distillery"],
            desc="原油加工得到的 &a柴油&r，热值远高于普通蒸汽路线，可直接供给柴油发电机。",
        ),
        Node(
            "ch1b", "lv_diesel", "低压柴油发电机",
            items=["modern_industrialization:lv_diesel_generator"],
            deps=["diesel"],
            desc="烧柴油产出 LV 电力，注意只能连接对应电压等级的电缆。",
        ),
        Node(
            "ch1b", "mv_turbine", "中压蒸汽涡轮机",
            items=["modern_industrialization:mv_steam_turbine"],
            deps=[
                "electric_macerator", "electric_compressor", "electric_unpacker",
                "electric_wiremill", "electric_cutter", "electric_mixer",
            ],
            desc="低压产线跑顺后升级中压（MV）发电，记得同步换上中压电缆并保证锅炉产汽充足。",
            shape="gear", size=1.8, xp_reward=30,
        ),
        Node(
            "ch1b", "turbo_hull", "中级机器框架",
            items=["modern_industrialization:turbo_machine_hull"],
            deps=["mv_turbine"],
            desc="中压机器的通用外壳，制作化学反应釜和电解机都需要它。",
        ),
        Node(
            "ch1b", "chemical_reactor", "化学反应釜",
            items=["modern_industrialization:chemical_reactor"],
            deps=["mv_turbine"],
            desc="化工核心机器，塑料、酸液、炼钛前体和高级电子原料都要在这里合成。",
        ),
        Node(
            "ch1b", "electrolyzer", "电解机",
            items=["modern_industrialization:electrolyzer"],
            deps=["mv_turbine"],
            desc="通电分解矿物粉与化合物，提取铝、氢、氧、氯等关键元素。",
        ),
        Node(
            "ch1b", "electronic_circuit", "电子电路（MV）",
            items=["modern_industrialization:electronic_circuit"],
            deps=["mv_turbine", "ch1:analog_circuit"],
            desc=(
                "现代工业化第二级（MV）电路板，由模拟电路升级合成。\n\n"
                "第七章的 &b创造资源单元 II&r 也需要它。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch1b", "mv_diesel", "中压柴油发电机",
            items=["modern_industrialization:mv_diesel_generator"],
            deps=["mv_turbine", "lv_diesel"],
            desc="输出中压电力的柴油发电机，油路稳了比纯堆锅炉更省空间。",
        ),
        Node(
            "ch1b", "hv_turbine", "高压蒸汽涡轮机",
            items=["modern_industrialization:hv_steam_turbine"],
            deps=["turbo_hull", "chemical_reactor", "electrolyzer", "mv_diesel"],
            desc="进入高压（HV）供电阶段，为电力高炉和大功率化工产线供能。",
            shape="gear", size=1.8, xp_reward=30,
        ),
        Node(
            "ch1b", "hv_diesel", "高压柴油发电机",
            items=["modern_industrialization:hv_diesel_generator"],
            deps=["hv_turbine"],
            desc="高压柴油发电方案，单机输出可观，适合直接挂在高压母线上。",
        ),
        Node(
            "ch1b", "advanced_hull", "进阶机器框架",
            items=["modern_industrialization:advanced_machine_hull"],
            deps=["hv_turbine"],
            desc="高压及以上机器的通用基座，电力高炉与内爆压缩机都要用到。",
        ),
        Node(
            "ch1b", "ebf", "电力高炉",
            items=["modern_industrialization:electric_blast_furnace"],
            deps=["hv_turbine"],
            desc="用电加热的高温多方块高炉，炼 &a钛&r 和后期特种合金必经设备。注意线圈等级与高压供电。",
        ),
        Node(
            "ch1b", "digital_circuit", "数字电路（HV）",
            items=["modern_industrialization:digital_circuit"],
            deps=["hv_turbine", "electronic_circuit"],
            desc=(
                "现代工业化第三级（HV）电路板，由电子电路升级而来。\n\n"
                "第七章的 &b创造资源单元 III&r 需要它作为核心电路。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch1b", "titanium_ingot", "钛锭",
            items=["modern_industrialization:titanium_ingot"],
            deps=["ebf", "advanced_hull"],
            desc="在电力高炉里炼出的 &a钛锭&r，后期机器框架、核能与终章材料都依赖它。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch1b", "titanium_plate", "钛板",
            items=["modern_industrialization:titanium_plate"],
            deps=["titanium_ingot"],
            desc="钛锭压成的 &a钛板&r，量子机壳与终章第二梯队「瞬掘权能卡（×8）」都要用到它。",
        ),
        Node(
            "ch1b", "implosion", "内爆压缩机",
            items=["modern_industrialization:implosion_compressor"],
            deps=["titanium_ingot"],
            desc="消耗工业 TNT 压制钨、铱等极高密度材料的多方块机器。",
        ),
        Node(
            "ch1b", "reactor", "核反应堆",
            items=["modern_industrialization:nuclear_reactor"],
            deps=["titanium_ingot"],
            desc="现代工业化后期主力发电与核废料加工装置，摆放燃料棒与冷却组件前务必查清布局。",
        ),
        Node(
            "ch1b", "quantum_casing", "量子机器外壳",
            items=["modern_industrialization:quantum_machine_casing"],
            deps=["titanium_plate", "implosion", "reactor"],
            desc="后期顶级机器机壳，合成量子电路和最终通用创造单元（×2）都要用到。",
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "ch1b", "quantum_circuit", "量子电路",
            items=["modern_industrialization:quantum_circuit"],
            deps=["quantum_casing", "digital_circuit"],
            desc=(
                "现代工业化主线的最高级电路板。\n\n"
                "第七章 &b创造资源单元 IV（×1）/ V（×2）&r、第九章 &b第一/二梯队六张权能卡（每张 ×4）&r "
                "以及最终 &d通用创造单元（×10）&r 都会消耗它，建议直接挂进 AE2 自动合成。"
            ),
            shape="hexagon", size=2.2, xp_reward=40,
        ),
        Node(
            "ch1b", "tip_voltage", "电压等级需严格匹配",
            check="了解不同电压电缆互不相通",
            tip_of="mv_turbine", xp_reward=5,
            desc="&7现代工业化的低压/中压/高压电缆和能源仓按等级隔离；升电压时要一起换对应电缆或加装变压器。",
        ),
        Node(
            "ch1b", "tip_ebf", "电力高炉别断电",
            check="了解电力高炉断电会回退进度",
            tip_of="ebf", xp_reward=5,
            desc="&7电力高炉炼钛持续耗电很高，中途供电不足会导致进度倒退；先接稳高压供电再批量下料。",
        ),
    )
    return ch
