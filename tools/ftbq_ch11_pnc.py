"""Side Chapter: PneumaticCraft Advanced (Drones, Assembly Line & Upgrades — optional)."""

from ftbq_core import Chapter, Node


def build_ch11() -> Chapter:
    ch = Chapter(
        "ch11",
        "11_pneumatic_advanced",
        "气动进阶：无人机与装配线",
        "pneumaticcraft:assembly_controller",
        order_index=6,
        desc="气动工艺的装配台流水线、高压管道、热管理、无人机与各类升级模块。",
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch11", "pnc_hub", "气动进阶",
            check="开启",
            icon="pneumaticcraft:printed_circuit_board",
            deps=["s2:pcb"],
            desc="第二阶段做完 PCB 后可在此按需推进装配台、热管理、无人机与升级模块。",
            shape="hexagon", size=1.8, xp_reward=10,
        ),
        # ── 路线 1：装配台流水线 & 高压管道 ──
        Node(
            "ch11", "assembly_controller", "装配台控制器",
            items=["pneumaticcraft:assembly_controller"],
            deps=["pnc_hub"],
            desc="精密装配流水线的中枢，用来生产高级压力管道，也能跳过蚀刻直接批量产出未组装 PCB。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch11", "assembly_parts", "装配平台、激光与钻头",
            items=[
                "pneumaticcraft:assembly_platform",
                "pneumaticcraft:assembly_laser",
                "pneumaticcraft:assembly_drill",
            ],
            icon="pneumaticcraft:assembly_laser",
            deps=["assembly_controller"],
            desc="平台、激光头与钻头紧贴装配台控制器摆放，按程序自动执行切割与钻孔。",
        ),
        Node(
            "ch11", "assembly_io", "装配台输入/输出机械臂",
            items=[
                "pneumaticcraft:assembly_io_unit_import",
                "pneumaticcraft:assembly_io_unit_export",
            ],
            icon="pneumaticcraft:assembly_io_unit_import",
            deps=["assembly_parts"],
            desc="分别负责从箱子抓取原料放上平台、把成品放回容器，装齐即可无人值守运转。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch11", "advanced_tube", "高级压力管道",
            items=["pneumaticcraft:advanced_pressure_tube"],
            deps=["assembly_io"],
            desc="2 级高压管道（耐压 20 bar），需通过装配激光烧制，配合压力调节器可给整片气动设备稳定供气。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "ch11", "jackhammer", "气动凿岩锤",
            items=["pneumaticcraft:jackhammer"],
            deps=["advanced_tube"],
            desc="充气后可高速连锁采矿与开采整片方块，插钻头与速度升级效率很高。",
        ),
        # ── 路线 2：热管理与太阳能 ──
        Node(
            "ch11", "heat_tools", "散热片、涡流管与太阳能压缩机",
            items=[
                "pneumaticcraft:heat_sink",
                "pneumaticcraft:vortex_tube",
                "pneumaticcraft:solar_compressor",
            ],
            icon="pneumaticcraft:vortex_tube",
            deps=["pnc_hub"],
            desc="散热片给压缩机降温防掉效；涡流管一端产热一端制冷，常用来给热力加工厂和炼油厂控温。",
        ),
        # ── 路线 3：无人机家族 ──
        Node(
            "ch11", "drone", "无人机",
            items=["pneumaticcraft:drone"],
            deps=["pnc_hub"],
            desc="可通过拼图台编程执行搬运、采掘、战斗等任务，需用充气台充气后放出。",
        ),
        Node(
            "ch11", "drone_interface", "无人机接口",
            items=["pneumaticcraft:drone_interface"],
            deps=["drone"],
            desc="配合电脑或自动化设备向无人机下发指令、交互物品与流体的接口方块。",
        ),
        Node(
            "ch11", "logistics_drones", "物流与采集无人机",
            items=["pneumaticcraft:logistics_drone", "pneumaticcraft:collector_drone"],
            icon="pneumaticcraft:logistics_drone",
            deps=["drone_interface"],
            desc="无需编程：物流无人机配合箱子上的物流框架自动搬运；采集无人机放容器上方自动捡取周围掉落物。",
        ),
        # ── 路线 4：升级矩阵与常用升级 ──
        Node(
            "ch11", "upgrade_matrix", "升级矩阵",
            items=["pneumaticcraft:upgrade_matrix"],
            deps=["pnc_hub"],
            desc="在热力加工厂塑形而成的通用升级基板，几乎所有气动升级模块都以它为核心。",
            shape="gear", size=1.5, xp_reward=15,
        ),
        Node(
            "ch11", "upgrade_air", "充气与容量升级",
            items=["pneumaticcraft:charging_upgrade", "pneumaticcraft:volume_upgrade"],
            icon="pneumaticcraft:volume_upgrade",
            deps=["upgrade_matrix"],
            desc="充气升级加快充气台/护甲补气；容量升级增大储气容积，减缓气压波动。",
        ),
        Node(
            "ch11", "upgrade_utility", "磁铁与范围升级",
            items=["pneumaticcraft:magnet_upgrade", "pneumaticcraft:range_upgrade"],
            icon="pneumaticcraft:magnet_upgrade",
            deps=["upgrade_matrix"],
            desc="磁铁升级自动吸附掉落物，范围升级扩大设备与工具的作用半径。",
        ),
        Node(
            "ch11", "upgrade_work", "速度与物品栏升级",
            items=["pneumaticcraft:speed_upgrade", "pneumaticcraft:inventory_upgrade"],
            icon="pneumaticcraft:speed_upgrade",
            deps=["upgrade_matrix"],
            desc="速度升级加快机器加工（同时增加耗气）；物品栏升级给无人机或气动设备扩容。",
        ),
    )
    return ch
