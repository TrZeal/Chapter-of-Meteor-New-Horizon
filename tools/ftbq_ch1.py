"""Main Chapter 1: Steam and Steel (Modern Industrialization early game)."""

from ftbq_core import Chapter, Node


def build_ch1() -> Chapter:
    ch = Chapter(
        "ch1",
        "01_steam_and_steel",
        "第一章：蒸汽与钢铁",
        "modern_industrialization:forge_hammer",
        order_index=0,
        desc=(
            "现代工业化开局：从锻压台、焦炉和青铜蒸汽机器起步，用蒸汽高炉炼出钢锭与钢机器外壳，"
            "并做出第一代模拟电路（LV）。拿到钢机器外壳后，可并行开启第二章《气动与气压》与第三章《奥术双源》。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch1", "forge", "锻压台与铁锤",
            items=["modern_industrialization:forge_hammer", "modern_industrialization:iron_hammer"],
            icon="modern_industrialization:forge_hammer",
            desc=(
                "&7&n锻压台&r 和 &7&n铁锤&r 是 &a现代工业化&r 前期手搓零件的必需工具，用来把锭加工成板、粉、杆和齿轮。\n\n"
                "&7铁锤放进锻压台左侧槽位后能提高部分配方的额外产出。"
            ),
            shape="hexagon", size=1.8,
        ),
        Node(
            "ch1", "double_iron", "铁双层锭",
            items=["modern_industrialization:iron_double_ingot"],
            deps=["forge"],
            desc="两块铁锭在锻压台合成一块 &a铁双层锭&r，用来进一步加工成铁板和机壳零件。",
        ),
        Node(
            "ch1", "iron_plate", "铁板",
            items=["modern_industrialization:iron_plate"],
            deps=["double_iron"],
            desc="用铁双层锭锻压得到 &a铁板&r，早期锅炉和机器都需要它。",
        ),
        Node(
            "ch1", "coke_oven", "焦炉",
            items=["modern_industrialization:coke_oven"],
            deps=["forge"],
            desc="多方块 &6焦炉&r 用来把煤烧成焦炭。搭建时手持 &e扳手&r 可以预览完整结构和仓口位置。",
        ),
        Node(
            "ch1", "coke", "焦炭",
            items=["modern_industrialization:coke"],
            deps=["coke_oven"],
            desc="焦炉烧出的 &a焦炭&r 燃烧时间比煤炭长得多，适合长期供给蒸汽锅炉，也是蒸汽高炉炼钢的燃料。",
        ),
        Node(
            "ch1", "bronze_ingot", "青铜锭",
            items=["modern_industrialization:bronze_ingot"],
            deps=["forge"],
            desc="铜粉与锡粉按比例混合烧炼得到 &a青铜锭&r，青铜机器与蒸汽管道的基础金属。",
        ),
        Node(
            "ch1", "bronze_plate", "青铜板",
            items=["modern_industrialization:bronze_plate"],
            deps=["bronze_ingot"],
            desc="青铜双层锭压成 &a青铜板&r，制作青铜机器外壳的主要材料。",
        ),
        Node(
            "ch1", "bronze_casing", "青铜机器外壳",
            items=["modern_industrialization:bronze_machine_casing"],
            deps=["bronze_plate"],
            desc="早期青铜机器的通用机壳，做多台蒸汽设备时建议多备几套。",
        ),
        Node(
            "ch1", "bronze_boiler", "青铜锅炉",
            items=["modern_industrialization:bronze_boiler"],
            deps=["bronze_casing", "coke", "iron_plate"],
            desc=(
                "消耗水与燃料产出蒸汽，为青铜机器供能。\n\n"
                "务必先通水再点火，断水会导致空烧浪费燃料。"
            ),
            shape="gear", size=1.8, xp_reward=20,
        ),
        Node(
            "ch1", "bronze_furnace", "青铜炉",
            items=["modern_industrialization:bronze_furnace"],
            deps=["bronze_boiler"],
            desc="蒸汽驱动的熔炉，烧炼速度比原版熔炉更快，通蒸汽即可运行。",
        ),
        Node(
            "ch1", "bronze_macerator", "青铜研磨机",
            items=["modern_industrialization:bronze_macerator"],
            deps=["bronze_boiler"],
            desc="把矿石和金属锭磨成粉，前期增产矿石与配制青铜粉、钢粉都要用它。",
        ),
        Node(
            "ch1", "bronze_compressor", "青铜压缩机",
            items=["modern_industrialization:bronze_compressor"],
            deps=["bronze_boiler"],
            desc="用蒸汽直接把锭压成板、环等零件，替代前期手动在锻压台反复敲打。",
        ),
        Node(
            "ch1", "bronze_cutter", "青铜切割机",
            items=["modern_industrialization:bronze_cutting_machine"],
            deps=["bronze_boiler"],
            desc="通水（或润滑油）后可把金属切成杆、螺栓、齿轮等零件，大幅省下机壳材料。",
        ),
        Node(
            "ch1", "bronze_pump", "青铜水泵",
            items=["modern_industrialization:bronze_water_pump"],
            deps=["bronze_boiler"],
            desc="周围有水源即可自动抽水，用流体管道连到锅炉后就不必手动提水桶。",
        ),
        Node(
            "ch1", "steel_ingot", "钢锭",
            items=["modern_industrialization:steel_ingot"],
            deps=["bronze_furnace", "bronze_macerator", "bronze_compressor", "bronze_cutter", "bronze_pump"],
            desc=(
                "搭好蒸汽高炉后，把未烧炼的钢粉烧成 &a钢锭&r。\n\n"
                "蒸汽高炉耗汽较高，建议配齐多台青铜锅炉和水泵。"
            ),
            shape="gear", size=1.8, xp_reward=25,
        ),
        Node(
            "ch1", "steel_hammer", "钢锤",
            items=["modern_industrialization:steel_hammer"],
            deps=["steel_ingot"],
            desc="更高一级的锤子，耐久更高，放在锻压台里同样能提升加工产出。",
        ),
        Node(
            "ch1", "steel_casing", "钢机器外壳",
            items=["modern_industrialization:steel_machine_casing"],
            deps=["steel_ingot"],
            desc=(
                "本包前期的关键节点：第二章《气动与气压》的压力管道配方需要它，"
                "拿到后即可同时解锁第二章与第三章《奥术双源》。"
            ),
            shape="hexagon", size=1.8, xp_reward=25,
        ),
        Node(
            "ch1", "steel_boiler", "钢锅炉",
            items=["modern_industrialization:steel_boiler"],
            deps=["steel_casing"],
            desc="产汽量比青铜锅炉更高，适合给钢机器、采石场和第六章的低压蒸汽涡轮机供汽。",
        ),
        Node(
            "ch1", "steel_furnace", "钢炉",
            items=["modern_industrialization:steel_furnace"],
            deps=["steel_casing"],
            desc="更快的蒸汽熔炉，配合蒸汽产线处理大批量基础烧炼。",
        ),
        Node(
            "ch1", "steam_drill", "蒸汽采矿手钻",
            items=["modern_industrialization:steam_mining_drill"],
            deps=["steel_ingot"],
            desc="吃水与固体燃料（如焦炭）的采矿工具，默认按 &eY&r 切换 3×3 挖掘，潜行右键切换精准采集。",
        ),
        Node(
            "ch1", "steam_quarry", "蒸汽采石场",
            items=["modern_industrialization:steam_quarry"],
            deps=["steam_drill", "steel_casing"],
            desc="放入钻头后消耗蒸汽自动产出各类矿石和石料，用来解决中后期基础矿物消耗。",
        ),
        Node(
            "ch1", "analog_circuit", "模拟电路（LV）",
            items=["modern_industrialization:analog_circuit"],
            deps=["steel_casing"],
            desc=(
                "现代工业化的第一级电路板，第六章低压蒸汽涡轮机与第七章 &b创造资源单元 I&r 都要用到它。\n\n"
                "建议先去推第二至第五章把奥术 ME 自动合成搭起来，再回第六章做电力与量子工业。"
            ),
            shape="hexagon", size=1.8, xp_reward=25,
        ),
        Node(
            "ch1", "tip_hammer", "锻压台配锤子",
            check="了解锻压台与锤子的用法",
            tip_of="forge", xp_reward=5,
            desc="&7在锻压台左侧放入铁锤或钢锤可以解锁更多低损耗配方，省下前期不少金属锭。",
        ),
        Node(
            "ch1", "tip_water", "锅炉供水提醒",
            check="了解锅炉需持续供水",
            tip_of="bronze_boiler", xp_reward=5,
            desc="&7锅炉需要持续进水才会产汽；早点接上青铜水泵和流体管道最省事。",
        ),
    )
    return ch
