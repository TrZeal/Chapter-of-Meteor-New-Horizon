"""Main Stage 1 (小学): Forge, Steam, Steel & First Circuit."""

from ftbq_core import Chapter, Node


def build_s1() -> Chapter:
    ch = Chapter(
        "s1",
        "01_primary_steel",
        "小学：荒野与钢铁",
        "modern_industrialization:forge_hammer",
        order_index=0,
        desc=(
            "锻压台与焦炉起步，搭青铜蒸汽机器并用蒸汽高炉炼出钢锭与钢机器外壳，做出模拟电路（LV）。"
            "拿到钢机器外壳即可升入初中。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "s1", "forge", "锻压台与铁锤",
            items=["modern_industrialization:forge_hammer", "modern_industrialization:iron_hammer"],
            icon="modern_industrialization:forge_hammer",
            desc=(
                "用锻压台把金属锭加工成双层锭、板、粉、杆和齿轮。\n\n"
                "&7铁锤放入锻压台左侧槽位后可启用低损耗配方，省下前期金属锭。"
            ),
            shape="hexagon", size=1.8,
        ),
        Node(
            "s1", "iron_plate", "铁板",
            items=["modern_industrialization:iron_plate"],
            deps=["forge"],
            desc="在锻压台上将铁锻打成 &a铁板&r，它是锅炉、蒸汽机器与强化箱子的基本骨架。",
        ),
        Node(
            "s1", "coke", "焦炉与焦炭",
            items=["modern_industrialization:coke_oven", "modern_industrialization:coke"],
            icon="modern_industrialization:coke_oven",
            deps=["forge"],
            desc="多方块 &6焦炉&r（手持 MI 扳手对准控制器可看结构预览，记得配物品输入/输出仓），烧煤产出 &a焦炭&r 与焦炉煤油。",
        ),
        Node(
            "s1", "bronze_casing", "青铜机器外壳",
            items=["modern_industrialization:bronze_ingot", "modern_industrialization:bronze_machine_casing"],
            icon="modern_industrialization:bronze_machine_casing",
            deps=["forge"],
            desc="铜锡相融成青铜，由此铸成的 &a青铜机器外壳&r 是整套蒸汽工坊的基石。",
        ),
        Node(
            "s1", "bronze_boiler", "青铜锅炉",
            items=["modern_industrialization:bronze_boiler"],
            deps=["iron_plate", "coke", "bronze_casing"],
            desc="消耗水与固体燃料（推荐焦炭）产蒸汽，蒸汽可经流体管道或直接贴靠输给青铜机器。先通水再放燃料，断水只烧燃料不产汽。",
            shape="gear", size=1.8, xp_reward=20,
        ),
        Node(
            "s1", "bronze_pump", "青铜水泵",
            items=["modern_industrialization:bronze_water_pump"],
            deps=["bronze_boiler"],
            desc="四周贴紧水源方块并通入蒸汽即可持续抽水，用流体管道接回锅炉自动补水。",
        ),
        Node(
            "s1", "bronze_macerator", "青铜研磨机",
            items=["modern_industrialization:bronze_macerator"],
            deps=["bronze_boiler"],
            desc="把粗矿与金属锭磨成粉（粗矿增产 1.5 倍），配青铜粉和未烧炼钢粉都要用它。",
        ),
        Node(
            "s1", "bronze_compressor", "青铜压缩机",
            items=["modern_industrialization:bronze_compressor"],
            deps=["bronze_boiler"],
            desc="直接把锭压成板和环，替代锻压台手敲，效率更高且不耗锤子耐久。",
        ),
        Node(
            "s1", "bronze_cutter", "青铜切割机",
            items=["modern_industrialization:bronze_cutting_machine"],
            deps=["bronze_boiler"],
            desc="通蒸汽 + 少量水（或润滑油）把金属切成杆、螺栓和齿轮，比手搓省料。",
        ),
        Node(
            "s1", "bronze_furnace", "青铜炉",
            items=["modern_industrialization:bronze_furnace"],
            deps=["bronze_boiler"],
            desc="蒸汽驱动熔炉，耗蒸汽代替煤炭，速度高于原版熔炉。",
        ),
        Node(
            "s1", "steel_ingot", "钢锭",
            items=["modern_industrialization:steel_ingot"],
            deps=["bronze_pump", "bronze_macerator", "bronze_compressor", "bronze_cutter", "bronze_furnace"],
            desc=(
                "用耐火砖搭蒸汽高炉（需物品输入/输出仓与流体输入仓，手持扳手看预览），把未烧炼钢粉烧成 &a钢锭&r。\n\n"
                "高炉耗汽较高，建议配多台青铜锅炉持续供汽。"
            ),
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "s1", "steel_casing", "钢机器外壳",
            items=["modern_industrialization:steel_machine_casing"],
            deps=["steel_ingot"],
            desc=(
                "跨过蒸汽高炉的门槛，&a钢机器外壳&r不仅支撑起更强劲的工业机械，也是通往气动管网与初中课程的钥匙。"
            ),
            shape="hexagon", size=2.0, xp_reward=25,
        ),
        Node(
            "s1", "steel_boiler", "钢锅炉",
            items=["modern_industrialization:steel_boiler"],
            deps=["steel_casing"],
            desc="单机产汽量翻倍，供钢机器、采石场和大学阶段的低压蒸汽涡轮机使用。",
        ),
        Node(
            "s1", "steam_quarry", "蒸汽采矿手钻与采石场",
            items=["modern_industrialization:steam_mining_drill", "modern_industrialization:steam_quarry"],
            icon="modern_industrialization:steam_quarry",
            deps=["steel_boiler"],
            desc="手钻装水与焦炭使用：按 &eY&r 切 3×3 挖掘，潜行右键切精准采集；多方块蒸汽采石场放入青铜/钢钻头消耗蒸汽持续产矿。",
        ),
        Node(
            "s1", "reinforced_chest", "强化箱子与橡胶片（可选）",
            items=["modern_industrialization:rubber_sheet", "pneumaticcraft:reinforced_chest"],
            icon="pneumaticcraft:reinforced_chest",
            deps=["steel_casing"],
            optional=True,
            desc=(
                "抗爆耐炸的坚固储物箱，配以柔韧的 &a橡胶片&r，正好用来缝制随身携带的精妙背包（背包升级见支线《实用仓储与生存工具》）。"
            ),
        ),
        Node(
            "s1", "analog_circuit", "模拟电路（LV）",
            items=["modern_industrialization:analog_circuit"],
            deps=["steel_casing"],
            desc="现代工业化的第一代电路板，有了它就能向低压电力进发，也可前往科技支线《星穹温室与神秘农业》搭建自动作物温室。",
            shape="hexagon", size=1.8, xp_reward=25,
        ),
        Node(
            "s1", "tip_hammer", "锻压台配锤子",
            check="明白",
            tip_of="forge", xp_reward=5,
            desc="&7铁锤或钢锤放进锻压台左侧槽位可解锁低损耗配方；锤子本身不作为合成材料消耗。",
        ),
        Node(
            "s1", "tip_water", "锅炉供水",
            check="明白",
            tip_of="bronze_boiler", xp_reward=5,
            desc="&7锅炉必须持续进水才能产汽，建议早点接青铜水泵和流体管道。",
        ),
    )
    pos = {
        "forge": (-7.0, 0.0),
        "tip_hammer": (-7.0, -2.25),
        "iron_plate": (-5.0, -1.5),
        "coke": (-5.0, 0.0),
        "bronze_casing": (-5.0, 1.5),
        "bronze_boiler": (-3.0, 0.0),
        "tip_water": (-3.0, -2.25),
        "bronze_pump": (-1.0, -3.0),
        "bronze_macerator": (-1.0, -1.5),
        "bronze_compressor": (-1.0, 0.0),
        "bronze_cutter": (-1.0, 1.5),
        "bronze_furnace": (-1.0, 3.0),
        "steel_ingot": (1.0, 0.0),
        "steel_casing": (3.5, 0.0),
        "steel_boiler": (5.75, -1.75),
        "steam_quarry": (7.75, -1.75),
        "reinforced_chest": (5.75, 0.0),
        "analog_circuit": (5.75, 1.75),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
