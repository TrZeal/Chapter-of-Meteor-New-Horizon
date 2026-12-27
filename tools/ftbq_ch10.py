"""Side Chapter: Practical Storage, Survival Tools & AE2 Cross-Mod Addons (optional tutorial)."""

from ftbq_core import Chapter, Node


def build_ch10() -> Chapter:
    ch = Chapter(
        "ch10",
        "10_storage_and_tools",
        "实用仓储与生存工具",
        "sophisticatedbackpacks:diamond_backpack",
        order_index=7,
        desc=(
            "本支线按实用功能分为四路教程：精妙背包与升级、精妙存储与储物抽屉外挂仓库、"
            "垃圾桶/防刷怪/结构罗盘等生存基建，以及应用气动与应用 Oritech 的 AE2 跨模组接法。"
        ),
        optional=True,
        default_shape="rsquare",
        bilateral=True,
    )
    ch.add(
        Node(
            "ch10", "storage_hub", "实用仓储与工具教程",
            check="开启",
            icon="sophisticatedbackpacks:backpack",
            deps=["s1:forge"],
            desc=(
                "这一章全是帮基地减负的实用模组教程，从开荒一直用到大后期，四条分支互不阻塞。\n\n"
                "&e左翼&r：基地仓库（精妙存储、抽屉墙、垃圾桶、防刷怪灯、应用 Oritech）；\n"
                "&b右翼&r：随身与探索（精妙背包全系、结构罗盘、应用气动）。"
            ),
            shape="hexagon", size=1.8, xp_reward=10, min_width=320,
        ),
        # ── 分支 1：精妙背包 ──
        Node(
            "ch10", "backpack", "精妙背包入门",
            items=["sophisticatedbackpacks:backpack"],
            deps=["storage_hub"],
            desc=(
                "打开人物饰品栏（Curios）将背包放进&e背部槽位&r，即可按快捷键（默认 &bB&r）随时隔空打开，无需占快捷栏。\n\n"
                "手持背包潜行右键地面还能直接摆出来当普通箱子用，支持漏斗和管道读写；背包界面右侧为升级槽，装入升级后点开对应小页签即可细调过滤规则。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch10", "iron_backpack", "铁制背包",
            items=["sophisticatedbackpacks:iron_backpack"],
            deps=["backpack"],
            desc=(
                "将基础背包升级为铁制背包，容量扩充至 54 格、升级槽增至 2 个。\n\n"
                "&e保留机制&r：所有精妙背包在合成升阶时，包内原有物品、记忆格和已安装的升级都会完整继承，不需要先把东西倒出来。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "gold_backpack", "金制背包",
            items=["sophisticatedbackpacks:gold_backpack"],
            deps=["iron_backpack"],
            desc=(
                "容量增至 81 格、升级槽增至 3 个，适合同时塞进磁铁、喂食与堆叠三件套。\n\n"
                "背包左上角的小锁按钮可以锁定记忆槽位，整理背包或一键存箱时常用工具不会被误搬走。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "diamond_backpack", "钻石背包",
            items=["sophisticatedbackpacks:diamond_backpack"],
            deps=["gold_backpack"],
            desc=(
                "容量达到 108 格、升级槽 5 个，足以装下整套下矿与跑图物资。\n\n"
                "配合堆叠升级后单格可堆数百上千个同类矿物，长时间探地牢也不用频繁回城清包。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "netherite_backpack", "下界合金背包",
            items=["sophisticatedbackpacks:netherite_backpack"],
            deps=["diamond_backpack"],
            desc=(
                "120 格顶配容量与 7 个升级槽，且背包物品本体&a防火耐岩浆&r，哪怕意外阵亡在熔岩旁也不会烧毁整包家当。\n\n"
                "在锻造台升级同样完整保留原有物资与升级配置；本包还内置了「更多精妙堆叠」和「背倍加」，后期可继续往高倍堆叠冲。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "bp_magnet", "背包磁铁升级",
            items=["sophisticatedbackpacks:magnet_upgrade"],
            deps=["backpack"],
            desc=(
                "装入背包升级槽后，会自动把周围一定范围内的掉落物直接吸进背包。\n\n"
                "&e实用设置&r：点开右侧磁铁页签，可切换白名单/黑名单，还能勾选「仅吸背包已有物品」避免把圆石和泥土塞满背包；在快捷键设置里可绑一键开关。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "bp_feeding", "背包喂食升级",
            items=["sophisticatedbackpacks:feeding_upgrade"],
            deps=["backpack"],
            desc=(
                "饥饿值下降到足够吃下包内食物时自动进食，再也不用占快捷栏位。\n\n"
                "记得在右侧页签设置黑名单过滤掉腐肉、蜘蛛眼或生肉，以免误吃减益食物；升级为高级喂食升级后还能在低血量时优先吃高饱和食物回血。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "bp_crafting", "背包合成升级",
            items=["sophisticatedbackpacks:crafting_upgrade"],
            deps=["iron_backpack"],
            desc=(
                "在背包界面右侧多出一个随身 3×3 工作台页签，野外随时搓工具、压矿块或查 JEI 一键填入配方。\n\n"
                "合成台里放着的材料关闭背包时不会掉出来，可以长期当临时缓存格用。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "bp_stack", "背包堆叠升级 T1",
            items=["sophisticatedbackpacks:stack_upgrade_tier_1"],
            deps=["iron_backpack"],
            desc=(
                "将背包每一格的堆叠上限翻倍（64→128），并且&e多个堆叠升级按乘法叠加&r。\n\n"
                "注意：如果把超大堆叠的物品直接拆下堆叠升级，系统会阻止拆出直到格子内数量降回上限以内，防止物品丢失。"
            ),
            min_width=320,
        ),
        # ── 分支 2：精妙存储 & 储物抽屉 ──
        Node(
            "ch10", "ss_iron_upgrade", "精妙存储：原地升阶箱子",
            items=["sophisticatedstorage:basic_to_iron_tier_upgrade"],
            deps=["storage_hub"],
            desc=(
                "直接拿着升阶组件右键世界里已摆好的原版箱子或木桶，即可&a原地无损升级&r成精妙铁箱/铁木桶，箱内物品不会掉落。\n\n"
                "精妙容器和精妙背包共用同一套升级思路，支持加装堆叠、自动压缩、过滤、漏斗和虚空销毁等插件，且能用胶带打包整箱搬家。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch10", "ss_diamond_upgrade", "精妙存储：钻石阶位",
            items=["sophisticatedstorage:basic_to_diamond_tier_upgrade"],
            deps=["ss_iron_upgrade"],
            desc=(
                "一步将基础箱子升成 108 格大容量钻石容器并开放 4 个升级槽。\n\n"
                "单格箱子就能顶四五个原版大箱，且木桶形态顶部被方块压住也能照常打开，贴墙叠放非常省空间。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "ss_controller", "精妙存储控制器",
            items=["sophisticatedstorage:controller"],
            deps=["ss_iron_upgrade"],
            desc=(
                "精妙仓库的核心总口：所有与控制器直接相连（或通过存储链接远程绑定）的精妙箱子、木桶和有限木桶都会被汇成同一个大容器。\n\n"
                "&b推荐用法&r：中期做出 AE2 后，直接给存储控制器贴一个&e高优先级 AE2 存储总线&r，整面精妙箱墙瞬间变成廉价又超大的 ME 外挂硬盘。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "drawer_compacting", "压缩抽屉（3层）",
            items=["storagedrawers:compacting_drawers_3"],
            deps=["storage_hub"],
            desc=(
                "放进金属锭、红石、煤炭或绿宝石后，会自动按 9:1 实时折算成&e块、锭、粒&r三档，拿哪一档都不用手动合或拆。\n\n"
                "&e操作指南&r：左键取 1 个、潜行左键取 1 组、右键存 1 组、双击右键把背包里所有同类物品一口气存进去；用抽屉钥匙锁定后空了也不会串格。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch10", "drawer_controller", "抽屉管理器",
            items=["storagedrawers:controller"],
            deps=["drawer_compacting"],
            desc=(
                "自动扫描周围相连的整片抽屉与修剪方块（通过修剪块可以隔墙或拐角延伸），把所有抽屉统一暴露在一个接口上。\n\n"
                "&b接入 AE2&r：给抽屉管理器贴一个高优先级存储总线，并把所有常用大宗矿物、农作物与精华抽屉上锁，既省 ME 磁盘类型数，又能直观看到库存。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "drawer_void", "抽屉虚空升级",
            items=["storagedrawers:void_upgrade"],
            deps=["drawer_compacting"],
            desc=(
                "手持右键装进抽屉后，一旦该抽屉存满，继续送入的多余物品会被自动销毁而不会卡住上游。\n\n"
                "星穹温室、刷怪塔、采石机和 MI 副产物产线强烈建议给对应抽屉装上虚空升级，防止某一种产物爆仓把整条产线顶死。"
            ),
            min_width=320,
        ),
        # ── 分支 3：垃圾桶 & 生存好物 ──
        Node(
            "ch10", "item_trash", "物品垃圾桶",
            items=["trashcans:item_trash_can"],
            deps=["storage_hub"],
            desc=(
                "右键打开界面可直接扔废品，也能接管道把产线多余副产物直接销毁。\n\n"
                "界面内自带&e白名单/黑名单过滤槽&r，建议在接自动化管道前先设好白名单，避免配置失误把珍贵成品整箱清空。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "ultimate_trash", "终极垃圾桶",
            items=["trashcans:ultimate_trash_can"],
            deps=["item_trash"],
            desc=(
                "集物品、流体与能量销毁于一体，单方块即可同时处理废气、废水、溢流电力与废料。\n\n"
                "支持按物品和流体分别设置过滤器，也能调整最大电量销毁速率，用来给蒸汽或化工副产物泄压非常省事。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "megatorch", "超级火把",
            items=["torchmaster:megatorch"],
            deps=["storage_hub"],
            desc=(
                "摆下后会以自身为中心阻止大范围内（默认半径 64 格球体）自然刷出敌对生物，基地建筑再也不用满地插火把破坏美观。\n\n"
                "&e注意事项&r：它只阻止「自然刷怪」，不会影响刷怪笼、袭击、召唤仪式或灾变 Boss，刷怪塔照常运作。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch10", "dreadlamp", "恐惧灯",
            items=["torchmaster:dreadlamp"],
            deps=["megatorch"],
            desc=(
                "专门阻止大范围内自然刷新蝙蝠、鱿鱼、发光鱿鱼等被动生物。\n\n"
                "建地下工厂、海景基地或大型矿洞时放一盏，能省去满屋子乱飞的蝙蝠和卡顿实体。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "explorers_compass", "结构罗盘",
            items=["explorerscompass:explorerscompass"],
            deps=["storage_hub"],
            desc=(
                "手持右键打开搜索框，输入结构英文或中文关键词即可直接定位当前维度内最近的遗迹、地牢或灾变建筑。\n\n"
                "选中后指针实时指向目标方向并在屏幕左上角显示距离与坐标，找古代工厂、烈焰竞技场、下界堡垒和各类地牢必备。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        # ── 分支 4：AE2 跨模组联动拓展（应用气动 & 应用 Oritech） ──
        Node(
            "ch10", "ap_pressure_if", "应用气动：ME 气压接口",
            items=["appliedpneumatics:me_pressure_interface_block"],
            deps=["storage_hub"],
            desc=(
                "建好奥术 ME 网络后可用：把气动压力管直接接到 ME 气压接口，压缩空气就能像流体一样存入或取自 ME 网络。\n\n"
                "在接口界面里设定目标压强与容积，当网络存有空气元件时会自动把整套气动设备稳压在安全区间内，不用到处拉高压管。"
            ),
            shape="gear", size=1.5, min_width=320,
        ),
        Node(
            "ch10", "ap_air_cell", "1K ME 空气存储元件",
            items=["appliedpneumatics:air_cell_1k"],
            deps=["ap_pressure_if"],
            desc=(
                "放进 AE2 ME 驱动器即可把大量压缩空气数字化存储起来，从 1K 一路可升至 256M。\n\n"
                "搭配压气机持续往网络里打气，就相当于给全基地建了一座永不爆炸的中央储气库。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "ap_air_p2p", "空气 P2P 通道",
            items=["appliedpneumatics:air_p2p_tunel"],
            deps=["ap_air_cell"],
            desc=(
                "贴在 ME 线缆上，用记忆卡将输入端（接压气机侧）绑定到多个输出端（接用气机器侧），即可借 ME 线缆零损耗跨区传气压。\n\n"
                "注意：输出端仍需符合该机器的耐压上限，给低压机器供气时记得搭配压力调节管模块防爆。"
            ),
            min_width=320,
        ),
        Node(
            "ch10", "ao_me_dock", "应用 Oritech：ME 扩展坞",
            items=["applied_oritech:me_dock"],
            deps=["storage_hub"],
            desc=(
                "用于打通 Oritech 与 AE2 的专用桥接方块：装在 Oritech 机器的插件口上，即可让机器直接接入 ME 电网与物品/流体总线。\n\n"
                "走奥瑞工业线时，用它能省掉大量外挂缓冲箱和转接管道。"
            ),
            min_width=300,
        ),
        Node(
            "ch10", "ao_pattern_addon", "ME 样板供应器插件",
            items=["applied_oritech:me_pattern_provider_addon"],
            deps=["ao_me_dock"],
            desc=(
                "直接贴在 Oritech 机器的插件接口上并连上 ME 线缆，即可作为该机器专属的 ME 样板供应器。\n\n"
                "把磨粉、铸造、装配、离心等处理样板放进去后，AE2 终端直接下单即可自动发料并回收成品，不需要额外摆普通样板供应器。"
            ),
            min_width=320,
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
