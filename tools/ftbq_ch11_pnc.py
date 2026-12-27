"""Side Chapter: PneumaticCraft Advanced (Drones, Assembly Line & Upgrades — optional tutorial)."""

from ftbq_core import Chapter, Node


def build_ch11() -> Chapter:
    ch = Chapter(
        "ch11",
        "11_pneumatic_advanced",
        "气动进阶：无人机与装配线",
        "pneumaticcraft:assembly_controller",
        order_index=8,
        desc=(
            "气动工艺进阶实操教程：从装配台多方块摆法、20 bar 高压管线、热交换控温，"
            "到无人机充气编程与升级矩阵模块，手把手带你玩透气动体系。"
        ),
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch11", "pnc_hub", "气动进阶教程",
            check="开启",
            icon="pneumaticcraft:printed_circuit_board",
            deps=["s2:pcb"],
            desc=(
                "初中阶段已经走通压缩铁、压力室、塑料与蚀刻 PCB；到这里就可以解锁气动工艺真正的精髓：\n\n"
                "1、&e装配台流水线&r：跳过酸液蚀刻直出未组装 PCB，并加工 20 bar 高压管道；\n"
                "2、&b热管理&r：散热片与涡流管精准控温；\n"
                "3、&a无人机与升级模块&r：全自动物流搬运、采矿与效率强化。"
            ),
            shape="hexagon", size=1.8, xp_reward=10, min_width=340,
        ),
        # ── 路线 1：装配台流水线 & 高压管道 ──
        Node(
            "ch11", "assembly_controller", "装配台控制器",
            items=["pneumaticcraft:assembly_controller"],
            deps=["pnc_hub"],
            desc=(
                "装配流水线的总控中枢，通入压缩空气并放入对应的&e装配程序&r（钻孔程序、激光程序或钻孔与激光联合程序）即可运转。\n\n"
                "&e重要提示&r：控制器自身能把气压传给紧邻摆放的所有装配部件，但基础管线只耐 5 bar，建议在控制器里插上安全升级防止过压炸机。"
            ),
            shape="gear", size=1.5, min_width=320,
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
            desc=(
                "&e正确摆法&r：平台、激光头、钻头和机械臂必须与控制器或彼此&b直接相邻&r（水平或上下贴紧组成一块连续结构），且激光头和钻头都要挨着装配平台才能对平台上的零件作业。\n\n"
                "把钻孔与激光联合程序放进控制器后，钻头与激光头会自动依次完成全套加工，不用手动换程序。"
            ),
            min_width=340,
        ),
        Node(
            "ch11", "assembly_io", "装配台输入/输出机械臂",
            items=[
                "pneumaticcraft:assembly_io_unit_import",
                "pneumaticcraft:assembly_io_unit_export",
            ],
            icon="pneumaticcraft:assembly_io_unit_import",
            deps=["assembly_parts"],
            desc=(
                "同样紧贴装配平台摆放，并在两个机械臂的另一侧各放一个箱子（或接管道/AE2 样板供应器）：\n\n"
                "&a输入机械臂&r 自动从原料箱抓物摆上平台；加工完成后 &b输出机械臂&r 自动抓走成品放进输出箱。至此整套装配台即可全自动挂机，批量生产未组装 PCB 比酸洗快得多。"
            ),
            shape="gear", size=1.5, min_width=340,
        ),
        Node(
            "ch11", "advanced_tube", "高级压力管道（20 bar）",
            items=["pneumaticcraft:advanced_pressure_tube"],
            deps=["assembly_io"],
            desc=(
                "经装配激光烧制而成的 2 级高压管道，耐压从 5 bar 跃升至 &e20 bar&r，用来对接高级空气压缩机、高级液体压缩机和太阳能压缩机。\n\n"
                "&c防爆提醒&r：20 bar 管道不能直接捅进 5 bar 低压机器！必须在高压管和低压管交界处装一个&b压力调节管模块&r（给模块调红石信号控压，无信号时默认稳在 4.9 bar）。"
            ),
            shape="gear", size=1.6, xp_reward=20, min_width=340,
        ),
        Node(
            "ch11", "jackhammer", "气动凿岩锤",
            items=["pneumaticcraft:jackhammer"],
            deps=["advanced_tube"],
            desc=(
                "放进充气台充满高压空气后即可使用的高效采掘工具，手持按快捷键（或潜行滚轮）可切换单格、3×3、连锁矿脉等多种挖掘模式。\n\n"
                "同样可在充气台给凿岩锤插速度升级与高级钻头，配合挖掘速度加成清矿极快，且没电只需充气、永不损坏。"
            ),
            min_width=320,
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
            desc=(
                "气动工艺有一套真实的&e热力学系统&r，热管与方块接触面会实时导热：\n\n"
                "1、&b散热片&r：贴在压缩机侧面把废热排到空气里，温度越低压缩机产气效率越高；\n"
                "2、&6涡流管&r：通气后&c红端发热、蓝端制冷&r，给热力加工厂或炼油厂加热时一定要给蓝端贴散热片排冷，否则温差拉不开；\n"
                "3、&e太阳能压缩机&r：露天晒太阳免费产高压气，注意过热会损坏，同样要贴散热片。"
            ),
            min_width=340,
        ),
        # ── 路线 3：无人机家族 ──
        Node(
            "ch11", "drone", "可编程无人机",
            items=["pneumaticcraft:drone"],
            deps=["pnc_hub"],
            desc=(
                "气动工艺最强的万能助手：先在&e拼图台&r里把指令拼图块拼好并写入无人机（也可写进程序员/网络存储），再放进&b充气台&r充满气，最后右键地面放出。\n\n"
                "如果给充气台装上&a发配升级&r，无人机电量快耗尽时会自动飞回充气台自己补气再回去干活，可胜任收菜、倒液、刷怪、红石控制等几乎一切自动化。"
            ),
            min_width=340,
        ),
        Node(
            "ch11", "drone_interface", "无人机接口",
            items=["pneumaticcraft:drone_interface"],
            deps=["drone"],
            desc=(
                "用于让自动化系统或脚本动态与无人机交换物品、流体和状态的桥梁方块。\n\n"
                "搭配高阶程序拼图时，可以让单台无人机根据不同红石条件或库存信号实时切换任务。"
            ),
            min_width=300,
        ),
        Node(
            "ch11", "logistics_drones", "免编程：物流与采集无人机",
            items=["pneumaticcraft:logistics_drone", "pneumaticcraft:collector_drone"],
            icon="pneumaticcraft:logistics_drone",
            deps=["drone_interface"],
            desc=(
                "懒得写拼图程序就直接用这两款成品无人机：\n\n"
                "1、&e物流无人机&r：充气放出后，会自动扫描附近贴有&b物流框架&r（供应/请求/存储）的箱子和储罐并按需搬运；\n"
                "2、&a采集无人机&r：右键贴在箱子或抽屉管理器上方放出，会自动捡起周围 17×17×17 范围内的所有掉落物塞进下方容器，记得留一台带发配升级的充气台给它续气。"
            ),
            min_width=340,
        ),
        # ── 路线 4：升级矩阵与常用升级 ──
        Node(
            "ch11", "upgrade_matrix", "升级矩阵",
            items=["pneumaticcraft:upgrade_matrix"],
            deps=["pnc_hub"],
            desc=(
                "在热力加工厂里用青金石与熔融塑料加工而成，是所有气动升级模块的通用基板。\n\n"
                "几乎每台气动机器、充气台、气动护甲和无人机界面右侧都有 4 格升级槽，装上对应升级模块就能大幅改变性能。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=320,
        ),
        Node(
            "ch11", "upgrade_air", "充气与容量升级",
            items=["pneumaticcraft:charging_upgrade", "pneumaticcraft:volume_upgrade"],
            icon="pneumaticcraft:volume_upgrade",
            deps=["upgrade_matrix"],
            desc=(
                "1、&b充气升级&r：插进充气台可大幅加快给无人机、气动扳手、凿岩锤和气动护甲的充气速度；\n"
                "2、&e容量升级&r：直接扩大机器或管道容器的储气容积，让高压冲压更平缓，也大幅延长无人机单次续航时间。"
            ),
            min_width=320,
        ),
        Node(
            "ch11", "upgrade_utility", "磁铁与范围升级",
            items=["pneumaticcraft:magnet_upgrade", "pneumaticcraft:range_upgrade"],
            icon="pneumaticcraft:magnet_upgrade",
            deps=["upgrade_matrix"],
            desc=(
                "1、&d磁铁升级&r：装进气动胸甲或无人机可自动吸附周边掉落物与经验球；\n"
                "2、&a范围升级&r：装进气动护甲、发配充气台或扫描仪类设备后，可按堆叠数量成倍扩大作用半径。"
            ),
            min_width=320,
        ),
        Node(
            "ch11", "upgrade_work", "速度与物品栏升级",
            items=["pneumaticcraft:speed_upgrade", "pneumaticcraft:inventory_upgrade"],
            icon="pneumaticcraft:speed_upgrade",
            deps=["upgrade_matrix"],
            desc=(
                "1、&e速度升级&r：几乎所有气动机器和无人机都能插，最高堆叠 10 个，显著提速（同时会成倍增加耗气量，记得供气跟上）；\n"
                "2、&b物品栏升级&r：给无人机增加携带格数，物流无人机装满 35 格后一次就能拉走大半箱物资。"
            ),
            min_width=320,
        ),
    )
    return ch
