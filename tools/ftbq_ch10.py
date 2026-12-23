"""Side Chapter: Practical Storage, Survival Tools & AE2 Cross-Mod Addons (optional)."""

from ftbq_core import Chapter, Node


def build_ch10() -> Chapter:
    ch = Chapter(
        "ch10",
        "10_storage_and_tools",
        "实用仓储与生存工具",
        "sophisticatedbackpacks:diamond_backpack",
        order_index=5,
        desc=(
            "精妙背包、精妙存储、储物抽屉、垃圾桶、火炬大师、结构罗盘，以及应用气动与应用 Oritech 的 AE2 联动件。"
        ),
        optional=True,
        default_shape="rsquare",
        bilateral=True,
    )
    ch.add(
        Node(
            "ch10", "storage_hub", "实用仓储与工具",
            check="开启",
            icon="sophisticatedbackpacks:backpack",
            deps=["s1:forge"],
            desc="背包、大箱子、抽屉墙、垃圾桶、防刷怪火炬与结构罗盘；建好奥术 ME 网络后还可以接应用气动和应用 Oritech。",
            shape="hexagon", size=1.8, xp_reward=10,
        ),
        # ── 分支 1：精妙背包 ──
        Node(
            "ch10", "backpack", "精妙背包",
            items=["sophisticatedbackpacks:backpack"],
            deps=["storage_hub"],
            desc=(
                "可穿戴在背部饰品栏并按快捷键随手开启，支持加装磁铁、喂食、合成与堆叠等实用升级；以强化箱子为内胆，远比寻常行囊结实耐装。"
            ),
            shape="gear", size=1.5,
        ),
        Node(
            "ch10", "iron_backpack", "铁制背包",
            items=["sophisticatedbackpacks:iron_backpack"],
            deps=["backpack"],
            desc="格子和升级槽都比基础背包多一档，前期最划算的升级。",
        ),
        Node(
            "ch10", "gold_backpack", "金制背包",
            items=["sophisticatedbackpacks:gold_backpack"],
            deps=["iron_backpack"],
            desc="进一步扩容格子与升级槽位。",
        ),
        Node(
            "ch10", "diamond_backpack", "钻石背包",
            items=["sophisticatedbackpacks:diamond_backpack"],
            deps=["gold_backpack"],
            desc="大容量随身背包，配合堆叠升级后下矿很久都装不满。",
        ),
        Node(
            "ch10", "netherite_backpack", "下界合金背包",
            items=["sophisticatedbackpacks:netherite_backpack"],
            deps=["diamond_backpack"],
            desc="防火耐烧、容量与升级槽均达顶配；在锻造台升级后，包内原有物品与升级模块均会完好保留。",
        ),
        Node(
            "ch10", "bp_magnet", "背包磁铁升级",
            items=["sophisticatedbackpacks:magnet_upgrade"],
            deps=["backpack"],
            desc="自动把附近掉落物直接吸进背包，支持开关与黑白名单过滤。",
        ),
        Node(
            "ch10", "bp_feeding", "背包喂食升级",
            items=["sophisticatedbackpacks:feeding_upgrade"],
            deps=["backpack"],
            desc="饥饿值下降时自动吃包里的食物，不用在快捷栏常备吃的。",
        ),
        Node(
            "ch10", "bp_crafting", "背包合成升级",
            items=["sophisticatedbackpacks:crafting_upgrade"],
            deps=["iron_backpack"],
            desc="给背包自带一个 3×3 合成台页签，野外随时合成。",
        ),
        Node(
            "ch10", "bp_stack", "背包堆叠升级 T1",
            items=["sophisticatedbackpacks:stack_upgrade_tier_1"],
            deps=["iron_backpack"],
            desc="让背包单格堆叠上限翻倍，多个堆叠升级还可以叠加生效。",
        ),
        # ── 分支 2：精妙存储 & 储物抽屉 ──
        Node(
            "ch10", "ss_iron_upgrade", "精妙存储：基础→铁升级",
            items=["sophisticatedstorage:basic_to_iron_tier_upgrade"],
            deps=["storage_hub"],
            desc="直接右键原版箱子或木桶即可原地升级成精妙铁箱，里面的物品不会掉落，还能插堆叠和压缩升级。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch10", "ss_diamond_upgrade", "精妙存储：基础→钻石升级",
            items=["sophisticatedstorage:basic_to_diamond_tier_upgrade"],
            deps=["ss_iron_upgrade"],
            desc="把基础箱子一步升为大容量钻石箱。",
        ),
        Node(
            "ch10", "ss_controller", "精妙存储控制器",
            items=["sophisticatedstorage:controller"],
            deps=["ss_iron_upgrade"],
            desc="把相连的整片精妙箱子/木桶汇总到一个接口，后期给它贴一个 AE2 存储总线就能当大型外挂仓库。",
        ),
        Node(
            "ch10", "drawer_compacting", "压缩抽屉（3层）",
            items=["storagedrawers:compacting_drawers_3"],
            deps=["storage_hub"],
            desc="自动在块、锭、粒三种形态之间实时互换，非常适合存常用金属和红石。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch10", "drawer_controller", "抽屉管理器",
            items=["storagedrawers:controller"],
            deps=["drawer_compacting"],
            desc="统一收发相连抽屉墙的所有物品，同样很适合接 AE2 存储总线。",
        ),
        Node(
            "ch10", "drawer_void", "抽屉虚空升级",
            items=["storagedrawers:void_upgrade"],
            deps=["drawer_compacting"],
            desc="抽屉存满后自动销毁溢出物品，避免采石场或刷怪塔堵死管道。",
        ),
        # ── 分支 3：垃圾桶 & 生存好物 ──
        Node(
            "ch10", "item_trash", "物品垃圾桶",
            items=["trashcans:item_trash_can"],
            deps=["storage_hub"],
            desc="自带过滤黑白名单的物品销毁箱，用来清理产线多余副产物。",
        ),
        Node(
            "ch10", "ultimate_trash", "终极垃圾桶",
            items=["trashcans:ultimate_trash_can"],
            deps=["item_trash"],
            desc="可同时销毁物品、流体和能量，一个方块处理各种多余废料。",
        ),
        Node(
            "ch10", "megatorch", "超级火把",
            items=["torchmaster:megatorch"],
            deps=["storage_hub"],
            desc="阻止大范围内自然刷出敌对生物（不影响刷怪笼），省得满基地插火把。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch10", "dreadlamp", "恐惧灯",
            items=["torchmaster:dreadlamp"],
            deps=["megatorch"],
            desc="阻止周围自然生成蝙蝠、鱿鱼等被动生物。",
        ),
        Node(
            "ch10", "explorers_compass", "结构罗盘",
            items=["explorerscompass:explorerscompass"],
            deps=["storage_hub"],
            desc="右键可按名称搜索并定位世界里的地下城与遗迹（含灾变建筑与地牢崛起等大型结构）。",
            shape="gear", size=1.5,
        ),
        # ── 分支 4：AE2 跨模组联动拓展（应用气动 & 应用 Oritech） ──
        Node(
            "ch10", "ap_pressure_if", "应用气动：ME 气压接口",
            items=["appliedpneumatics:me_pressure_interface_block"],
            deps=["storage_hub"],
            desc="做出奥术 ME 网络后可用，把气动工艺的压缩空气直接接入 ME 网络统一调度。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch10", "ap_air_cell", "1K ME 空气存储元件",
            items=["appliedpneumatics:air_cell_1k"],
            deps=["ap_pressure_if"],
            desc="在 ME 驱动器里存储压缩空气，配合 ME 气压接口和空气 P2P 给全基地供气。",
        ),
        Node(
            "ch10", "ap_air_p2p", "空气 P2P 通道",
            items=["appliedpneumatics:air_p2p_tunel"],
            deps=["ap_air_cell"],
            desc="通过奥术 ME 线缆远程传输气压，省去跨区拉长距离压力管的麻烦。",
        ),
        Node(
            "ch10", "ao_me_dock", "应用 Oritech：ME 扩展坞",
            items=["applied_oritech:me_dock"],
            deps=["storage_hub"],
            desc="如果同时游玩 Oritech 支线，可用它把 Oritech 机器直接接入 ME 网络。",
        ),
        Node(
            "ch10", "ao_pattern_addon", "ME 样板供应器插件",
            items=["applied_oritech:me_pattern_provider_addon"],
            deps=["ao_me_dock"],
            desc="作为插件直接贴在 Oritech 机器侧面，由 AE2 直接下发自动加工任务。",
        ),
    )
    pos = {
        "storage_hub": (0.0, 0.0),
        # 左翼：精妙存储、储物抽屉、垃圾桶、火炬大师、应用 Oritech
        "ss_iron_upgrade": (-2.5, -3.5),
        "ss_diamond_upgrade": (-4.5, -4.25),
        "ss_controller": (-4.5, -2.75),
        "drawer_compacting": (-2.5, -0.75),
        "drawer_controller": (-4.5, -1.25),
        "drawer_void": (-4.5, 0.25),
        "item_trash": (-2.5, 1.25),
        "ultimate_trash": (-4.5, 1.75),
        "megatorch": (-2.5, 2.75),
        "dreadlamp": (-4.5, 3.25),
        "ao_me_dock": (-1.25, 4.25),
        "ao_pattern_addon": (-3.25, 4.5),
        # 右翼：精妙背包 + 探索罗盘 + 应用气动
        "backpack": (2.5, -1.75),
        "iron_backpack": (4.25, -3.25),
        "gold_backpack": (5.75, -3.25),
        "diamond_backpack": (7.25, -3.25),
        "netherite_backpack": (8.75, -3.25),
        "bp_crafting": (4.25, -1.5),
        "bp_stack": (5.75, -1.75),
        "bp_magnet": (2.5, 0.0),
        "bp_feeding": (4.25, 0.0),
        "explorers_compass": (2.5, 2.0),
        "ap_pressure_if": (2.5, 3.75),
        "ap_air_cell": (4.25, 3.75),
        "ap_air_p2p": (5.75, 3.75),
    }
    for node in ch.nodes:
        node.pos = pos[node.key]
    return ch
