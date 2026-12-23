"""Chapter 6: PneumaticCraft (required technology gate)."""

from ftbq_core import Chapter, Node


def build_ch6() -> Chapter:
    ch = Chapter(
        "ch6",
        "02_pneumaticcraft",
        "第二章：气动与气压",
        "pneumaticcraft:air_compressor",
        order_index=1,
        desc=(
            "气动工艺主线：压力管道配方已改为需要 MI 钢机器外壳；印刷电路板（PCB）是制作 AE2 三台起步机器与奥术 ME 控制器的必需材料，"
            "并且奥术 ME 控制器开机需要持续 >4.5 bar 的稳定气压。"
        ),
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch6", "compressed_block", "压缩铁块",
            items=["pneumaticcraft:compressed_iron_block"],
            deps=["ch1:steel_casing"],
            desc=(
                "把铁块或铁锭丢在地上用 TNT 炸成压缩铁（会有一定损耗）。\n\n"
                "前期压力管道、压缩机和压力室都要用到它，后面有了压力室就可以无损压制。"
            ),
            shape="gear", size=1.6,
        ),
        Node(
            "ch6", "pressure_tube", "压力管道",
            items=["pneumaticcraft:pressure_tube"],
            deps=["compressed_block"],
            desc=(
                "基础 1 级输气管道（耐压上限 5.0 bar），也是合成空气压缩机和压力室气阀的原料。\n\n"
                "本包魔改：合成需要压缩铁锭 + 玻璃 + &aMI 钢机器外壳&r。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch6", "air", "空气压缩机",
            items=["pneumaticcraft:air_compressor"],
            deps=["pressure_tube"],
            desc="最基础的产气机器，烧煤炭或焦炭即可往压力管道内打气。注意不要超压（>5.0 bar 会炸）。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch6", "solar_compressor", "太阳能压缩机",
            items=["pneumaticcraft:solar_compressor"],
            deps=["air"],
            desc="靠阳光和温度产气的压缩机，露天放置即可运行，但温度过高时容易损坏，记得配散热。",
        ),
        Node(
            "ch6", "safety_tube_module", "安全阀管道模块",
            items=["pneumaticcraft:safety_tube_module"],
            deps=["pressure_tube"],
            desc=(
                "装在压力管道上后，气压接近 4.9 bar 时自动泄压，防止管道和 1 级设备爆炸。\n\n"
                "后面给 &d奥术 ME 控制器&r 供气（要求 >4.5 bar、上限 5.0 bar）时务必装上它或压力调节器。"
            ),
        ),
        Node(
            "ch6", "chamber_wall", "压力室墙壁",
            items=["pneumaticcraft:pressure_chamber_wall"],
            deps=["air"],
            desc="搭压力室用的外壳方块。最小规格为 3×3×3 空心立方体，八条棱必须用墙壁方块。",
        ),
        Node(
            "ch6", "chamber_glass", "压力室玻璃",
            items=["pneumaticcraft:pressure_chamber_glass"],
            deps=["chamber_wall"],
            desc="可替代压力室六个面中心位置的墙壁，方便直接看清内部加工情况。",
        ),
        Node(
            "ch6", "chamber_valve", "压力室气阀",
            items=["pneumaticcraft:pressure_chamber_valve"],
            deps=["chamber_wall"],
            desc="嵌在压力室墙壁上连接压力管道，用来往内部充气加压。",
        ),
        Node(
            "ch6", "chamber_interface", "压力室接口",
            items=["pneumaticcraft:pressure_chamber_interface"],
            deps=["chamber_wall"],
            desc="配合漏斗或管道自动进出物品，通常做一对（一个设输入、一个设输出），装卸时注意朝向。",
        ),
        Node(
            "ch6", "heat_sink", "散热片",
            items=["pneumaticcraft:heat_sink"],
            deps=["chamber_wall"],
            desc="贴在发热机器（如压缩机、高级热力设备）表面加速散热，防止过热掉效。",
        ),
        Node(
            "ch6", "vortex_tube", "涡流管",
            items=["pneumaticcraft:vortex_tube"],
            deps=["heat_sink"],
            desc="消耗压缩空气，一端产热、一端制冷。常用来给热力加工厂和炼油厂控温，另一端可贴散热片排废热。",
        ),
        Node(
            "ch6", "pressure_chamber", "压力室成型",
            check="搭好可充压的压力室",
            icon="pneumaticcraft:pressure_chamber_valve",
            deps=["chamber_glass", "chamber_valve", "chamber_interface"],
            desc="把墙壁、玻璃、气阀和接口围成密封的 3×3×3 以上空心结构并充气，即可压制空电路板、电容和晶体管。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch6", "empty_pcb", "空印刷电路板",
            items=["pneumaticcraft:empty_pcb"],
            deps=["pressure_chamber"],
            desc="在压力室内压制得到的空白电路板。先用紫外灯箱曝光提升蚀刻成功率，再放进蚀刻器。",
        ),
        Node(
            "ch6", "etching_tank", "蚀刻器",
            items=["pneumaticcraft:etching_tank"],
            deps=["pressure_chamber"],
            desc="倒入蚀刻酸后，把曝光好的空板蚀刻成未组装的印刷电路板；给蚀刻器加热可大幅加快蚀刻速度。",
        ),
        Node(
            "ch6", "unassembled_pcb", "未组装的印刷电路板",
            items=["pneumaticcraft:unassembled_pcb"],
            deps=["empty_pcb", "etching_tank"],
            desc="蚀刻完成后的半成品电路板，和电容、晶体管在工作台合成成品 PCB。",
        ),
        Node(
            "ch6", "capacitor", "电容",
            items=["pneumaticcraft:capacitor"],
            deps=["pressure_chamber"],
            desc="在压力室中压制出的电子元件，组装 PCB 需要用到它。",
        ),
        Node(
            "ch6", "transistor", "晶体管",
            items=["pneumaticcraft:transistor"],
            deps=["pressure_chamber"],
            desc="同样在压力室压制，配合电容把未组装板合成成品印刷电路板。",
        ),
        Node(
            "ch6", "pcb", "印刷电路板（PCB）",
            items=["pneumaticcraft:printed_circuit_board"],
            deps=["unassembled_pcb", "capacitor", "transistor"],
            desc=(
                "主线核心材料：&bAE2 三台起步机器&r 与 &d奥术 ME 控制器&r 的合成都必须用到它。\n\n"
                "做到这里即可和第三章《奥术双源》汇合进第四章；后面的无人机、装配台与升级模块可按需继续做。"
            ),
            shape="hexagon", size=2.0, xp_reward=25,
        ),
        Node(
            "ch6", "drone", "无人机",
            items=["pneumaticcraft:drone"],
            deps=["pcb"],
            desc="可通过拼图台编写程序执行搬运、采掘、战斗等任务，需用充气台充气后放出。",
        ),
        Node(
            "ch6", "drone_interface", "无人机接口",
            items=["pneumaticcraft:drone_interface"],
            deps=["drone"],
            desc="配合电脑或自动化设备向无人机下发指令、交互物品与流体的接口方块。",
        ),
        Node(
            "ch6", "logistics_drone", "物流无人机",
            items=["pneumaticcraft:logistics_drone"],
            deps=["drone_interface"],
            desc="无需编程，直接配合箱子上的物流框架就能自动在容器之间搬运物品和流体。",
        ),
        Node(
            "ch6", "collector_drone", "采集无人机",
            items=["pneumaticcraft:collector_drone"],
            deps=["drone_interface"],
            desc="放在容器上方即可自动拾取周围范围内的掉落物并存进容器。",
        ),
        Node(
            "ch6", "assembly_controller", "装配台控制器",
            items=["pneumaticcraft:assembly_controller"],
            deps=["pcb"],
            desc="精密装配流水线的中枢，用来生产高级压力管道，也能直接跳过蚀刻流程批量产出未组装 PCB。",
        ),
        Node(
            "ch6", "assembly_platform", "装配平台",
            items=["pneumaticcraft:assembly_platform"],
            deps=["assembly_controller"],
            desc="摆放待加工物品的平台，需紧贴装配台控制器与激光/钻头相邻摆放。",
        ),
        Node(
            "ch6", "assembly_laser", "装配激光",
            items=["pneumaticcraft:assembly_laser"],
            deps=["assembly_controller"],
            desc="装配台的激光加工头，制作高级压力管道与电路板程序时都要用到它。",
        ),
        Node(
            "ch6", "assembly_drill", "装配钻头",
            items=["pneumaticcraft:assembly_drill"],
            deps=["assembly_controller"],
            desc="装配台的钻孔加工头，和激光头按需配合对应程序运行。",
        ),
        Node(
            "ch6", "assembly_io_units", "装配台输入/输出机械臂",
            items=["pneumaticcraft:assembly_io_unit_import", "pneumaticcraft:assembly_io_unit_export"],
            deps=["assembly_platform", "assembly_laser", "assembly_drill"],
            desc="输入与输出机械臂分别负责把箱子里的原料放上平台、将成品取回容器，装齐后整套装配台即可自动运行。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch6", "advanced_tube", "高级压力管道",
            items=["pneumaticcraft:advanced_pressure_tube"],
            deps=["assembly_io_units"],
            desc="2 级高压管道（耐压 20 bar），需通过装配激光加工。配合调节器模块可给高压设备与多台气动机器供气。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "ch6", "jackhammer", "气动凿岩锤",
            items=["pneumaticcraft:jackhammer"],
            deps=["advanced_tube"],
            desc="充气后可高速连锁挖矿与开采整片方块，插上钻头与速度升级后效率很高。",
        ),
        Node(
            "ch6", "upgrade_matrix", "升级矩阵",
            items=["pneumaticcraft:upgrade_matrix"],
            deps=["pcb"],
            desc="在热力加工厂用熔融塑料与青金石制成，合成各类气动升级模块的基础材料。",
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch6", "charging_upgrade", "充气升级",
            items=["pneumaticcraft:charging_upgrade"],
            deps=["upgrade_matrix"],
            desc="装在充气台或气动护甲里，加快工具与护甲的充气速度。",
        ),
        Node(
            "ch6", "volume_upgrade", "容量升级",
            items=["pneumaticcraft:volume_upgrade"],
            deps=["charging_upgrade"],
            desc="提高气动机器或工具的储气容积，减少气压大起大落。",
        ),
        Node(
            "ch6", "magnet_upgrade", "磁铁升级",
            items=["pneumaticcraft:magnet_upgrade"],
            deps=["upgrade_matrix"],
            desc="自动吸附附近掉落物，可装在气动装备或全向漏斗等设备里。",
        ),
        Node(
            "ch6", "range_upgrade", "范围升级",
            items=["pneumaticcraft:range_upgrade"],
            deps=["magnet_upgrade"],
            desc="扩大磁铁、安全站、充气台等气动设备的作用半径。",
        ),
        Node(
            "ch6", "speed_upgrade", "速度升级",
            items=["pneumaticcraft:speed_upgrade"],
            deps=["upgrade_matrix"],
            desc="提升机器加工速度与产气速率，但也会成比例增加耗气量。",
        ),
        Node(
            "ch6", "inventory_upgrade", "物品栏升级",
            items=["pneumaticcraft:inventory_upgrade"],
            deps=["speed_upgrade"],
            desc="给无人机或支持扩展格子的气动设备增加物品栏位。",
        ),
        Node(
            "ch6", "tip_heat", "压缩机记得散热",
            check="了解热管理与散热片用法",
            tip_of="heat_sink", xp_reward=5,
            desc="压缩机温度越高效率越低；侧面贴散热片即可降温，涡流管可同时提供热源与冷源。",
        ),
        Node(
            "ch6", "tip_pcb", "PCB 用量较大",
            check="了解 PCB 的主线用途",
            tip_of="pcb", xp_reward=5,
            desc="AE2 三台起步机器与奥术 ME 控制器都需要 PCB，后期建议尽早用装配台量产。",
        ),
        Node(
            "ch6", "tip_arcane_pressure", "奥术控制器 4.5–5.0 bar 红线",
            check="了解奥术控制器的气压区间",
            tip_of="safety_tube_module", xp_reward=5,
            desc="奥术 ME 控制器是 1 级气压设备：低于 4.5 bar 直接停机，超过 5.0 bar 会炸。用安全阀或压力调节器稳在 4.6–4.9 bar 最稳妥。",
        ),
    )
    return ch
