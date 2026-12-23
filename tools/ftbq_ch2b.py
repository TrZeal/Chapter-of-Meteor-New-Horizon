"""Main Chapter 5: Arcane ME Network (Arcane Grid + AE2 storage, autocrafting & wireless)."""

from ftbq_core import Chapter, Node


def build_ch2b() -> Chapter:
    ch = Chapter(
        "ch2b",
        "05_arcane_me_network",
        "第五章：奥术 ME 网络",
        "arcanegrid:controller",
        order_index=4,
        desc=(
            "用魔源、魔力与 >4.5 bar 气压点亮「奥术 ME 控制器」，用「奥术智能/致密线缆」搭起存储、自动合成 CPU 和无线终端，"
            "最后做出量子纠缠奇点。"
        ),
        default_shape="diamond",
    )
    ch.add(
        Node(
            "ch2b", "certus", "赛特斯石英",
            items=["ae2:certus_quartz_crystal"],
            deps=["ch2a:charger", "ch2a:inscriber", "ch2a:acceptor", "ch2a:mysterious_cube"],
            desc="起步机器和四种压印模板已经齐备，先备足赛特斯石英、氟石与石英玻璃开始压处理器。",
            shape="hexagon", size=1.8, xp_reward=15,
        ),
        Node(
            "ch2b", "certus_dust", "赛特斯石英粉",
            items=["ae2:certus_quartz_dust"],
            deps=["certus"],
            desc="赛特斯石英磨成的粉，烧硅和合石英玻璃都要用到。",
        ),
        Node(
            "ch2b", "silicon", "硅",
            items=["ae2:silicon"],
            deps=["certus_dust"],
            desc="赛特斯石英粉烧炼得到硅，下一步进压印器压成印刻硅。",
        ),
        Node(
            "ch2b", "printed_silicon", "印刻硅",
            items=["ae2:printed_silicon"],
            deps=["silicon"],
            desc="合成逻辑、运算、工程三种处理器的公共底板。",
        ),
        Node(
            "ch2b", "logic_processor", "逻辑处理器",
            items=["ae2:logic_processor"],
            deps=["printed_silicon"],
            desc="基础处理器，驱动器、低阶存储组件和终端都要用。",
        ),
        Node(
            "ch2b", "calculation_processor", "运算处理器",
            items=["ae2:calculation_processor"],
            deps=["printed_silicon"],
            desc="中阶处理器，自动合成设备与高阶存储组件常用。",
        ),
        Node(
            "ch2b", "engineering_processor", "工程处理器",
            items=["ae2:engineering_processor"],
            deps=["printed_silicon"],
            desc="高阶处理器，奥术 ME 控制器、核心部件以及后期权能卡都会用到。",
        ),
        Node(
            "ch2b", "fluix_crystal", "氟石水晶",
            items=["ae2:fluix_crystal"],
            deps=["certus"],
            desc="充能赛特斯石英 + 红石 + 下界石英丢进水里合成。",
        ),
        Node(
            "ch2b", "fluix_dust", "氟石粉",
            items=["ae2:fluix_dust"],
            deps=["fluix_crystal"],
            desc="氟石水晶磨成的粉，核心件和后期组件常用。",
        ),
        Node(
            "ch2b", "quartz_glass", "石英玻璃",
            items=["ae2:quartz_glass"],
            deps=["certus"],
            desc="赛特斯石英粉与玻璃合成，AE2 与模拟创造全套硬件的通用材料。",
            xp_reward=15,
        ),
        Node(
            "ch2b", "controller", "奥术 ME 控制器",
            items=["arcanegrid:controller"],
            deps=["logic_processor", "calculation_processor", "engineering_processor", "quartz_glass", "fluix_crystal"],
            desc=(
                "原版 ME 控制器已禁用，需用 &b魔源宝石&r、&b魔力钢锭&r、&e印刷电路板&r 与 "
                "&a工程处理器 / 氟石 / 石英玻璃&r 合成 &d奥术 ME 控制器&r。\n\n"
                "开机条件：同时持续供给 &dArs 魔源&r（支配之杖连入）、&aBotania 魔力&r（发射器射入）和 "
                "&6气动气压 > 4.5 bar&r（≤5.0 bar 防炸），缺任意一项整网直接断电。\n\n"
                "&e频道机制改动&r：该控制器修改了原版频道规则——&c线缆本身也会单独计算频道&r，&c小机器无法传递频道&r（必须由线缆直接连接），"
                "且&b单个控制器每一面提供 32 个频道&r，布线时请提前规划好线缆与各面分配。"
            ),
            shape="hexagon", size=2.2, xp_reward=30, min_width=320,
        ),
        Node(
            "ch2b", "arcane_smart_cable", "奥术 ME 智能线缆",
            items=["arcanegrid:arcane_smart_cable"],
            deps=["controller"],
            desc=(
                "原版 AE2 线缆无法直接放置，需加魔源宝石与魔力钢合成为 &d奥术 ME 智能线缆&r（8 频道，支持 16 色染色）。\n\n"
                "注意：普通设备贴在一起不会自动连网或传频道，必须由奥术线缆分别接入。"
            ),
            shape="gear", size=1.6, xp_reward=15,
        ),
        Node(
            "ch2b", "arcane_dense_cable", "奥术 ME 致密智能线缆",
            items=["arcanegrid:arcane_dense_smart_cable"],
            deps=["arcane_smart_cable"],
            desc="四根奥术智能线缆加魔源宝石和魔力钢合成致密线缆，单根承载 32 频道，适合做控制器各面的主干。",
        ),
        Node(
            "ch2b", "quartz_fiber", "石英纤维",
            items=["ae2:quartz_fiber"],
            deps=["arcane_smart_cable"],
            desc="只传电力、不传频道的隔断件，用来拆分独立子网，可正常贴在奥术线缆上。",
        ),
        Node(
            "ch2b", "energy_cell", "能源元件",
            items=["ae2:energy_cell"],
            deps=["controller"],
            desc="给 ME 网络增加电量缓存，防止大额取物或自动合成瞬间拉垮网络。",
        ),
        Node(
            "ch2b", "dense_energy_cell", "致密能源元件",
            items=["ae2:dense_energy_cell"],
            deps=["energy_cell"],
            desc="更高容量的电量缓冲，多套合成 CPU 同时运转时很有用。",
        ),
        Node(
            "ch2b", "drive", "ME 驱动器",
            items=["ae2:drive"],
            deps=["arcane_smart_cable"],
            desc="可插 10 块存储元件，记得用奥术线缆直接连到网络。",
        ),
        Node(
            "ch2b", "cell1k", "1k ME 存储元件",
            items=["ae2:item_storage_cell_1k"],
            deps=["drive"],
            desc="基础物品存储盘（可存 63 种物品），插进 ME 驱动器即可开始集中存物。",
        ),
        Node(
            "ch2b", "terminal", "ME 终端",
            items=["ae2:terminal"],
            deps=["arcane_smart_cable"],
            desc="贴在奥术线缆上统一检索和存取网内全部物品。",
        ),
        Node(
            "ch2b", "crafting_terminal", "合成终端",
            items=["ae2:crafting_terminal"],
            deps=["terminal"],
            desc="自带 3×3 合成栏的终端，直接调用仓库里的材料合成。",
        ),
        Node(
            "ch2b", "pattern_terminal", "样板终端",
            items=["ae2:pattern_encoding_terminal"],
            deps=["crafting_terminal"],
            desc="用来把工作台配方或机器加工配方编码写进空白样板。",
        ),
        Node(
            "ch2b", "blank_pattern", "空白样板",
            items=["ae2:blank_pattern"],
            deps=["pattern_terminal"],
            desc="自动合成用的空白模板，后面给 MI 写全套产线会消耗很多，建议多备。",
        ),
        Node(
            "ch2b", "crafting_pattern", "合成样板",
            items=["ae2:crafting_pattern"],
            deps=["blank_pattern"],
            desc="编码工作台配方的样板，放进贴着分子装配室的样板供应器即可自动合成。",
        ),
        Node(
            "ch2b", "processing_pattern", "处理样板",
            items=["ae2:processing_pattern"],
            deps=["blank_pattern"],
            desc="编码外部机器配方的样板，用来控制压印器、现代工业化机器等自动加工。",
        ),
        Node(
            "ch2b", "provider", "ME 样板供应器",
            items=["ae2:pattern_provider"],
            deps=["crafting_pattern", "processing_pattern"],
            desc="把样板里的原料推送给相邻机器并回收成品，搭建现代工业化自动化产线的核心方块。",
            shape="gear", size=1.6,
        ),
        Node(
            "ch2b", "crafting_unit", "合成单元",
            items=["ae2:crafting_unit"],
            deps=["provider"],
            desc="拼装合成 CPU 多方块用的基础填充方块。",
        ),
        Node(
            "ch2b", "accelerator", "并行处理单元",
            items=["ae2:crafting_accelerator"],
            deps=["provider"],
            desc="装进合成 CPU 可增加同时派发的合成步骤数，加快复杂多步配方。",
        ),
        Node(
            "ch2b", "monitor", "显示面板",
            items=["ae2:crafting_monitor"],
            deps=["provider"],
            desc="实时显示合成 CPU 当前正在制作的物品，方便排查哪一步卡住。",
        ),
        Node(
            "ch2b", "crafting_storage1k", "1k 合成存储器",
            items=["ae2:1k_crafting_storage"],
            deps=["crafting_unit", "accelerator", "monitor"],
            desc="和合成单元、并行处理单元拼成长方体即可组成合成 CPU。自动合成跑起来后，推第六章《电力与量子工业》会省力很多。",
            shape="gear", size=1.6, xp_reward=20,
        ),
        Node(
            "ch2b", "wireless_ap", "无线接入点",
            items=["ae2:wireless_access_point"],
            deps=["crafting_storage1k"],
            desc="接入网络后提供无线信号覆盖，插无线增幅卡可扩大距离。",
            shape="gear", size=1.5,
        ),
        Node(
            "ch2b", "wireless_terminal", "无线终端",
            items=["ae2:wireless_terminal"],
            deps=["wireless_ap"],
            desc="放进无线接入点绑定后，在信号范围内随时打开仓库。",
        ),
        Node(
            "ch2b", "wireless_crafting", "无线合成终端",
            items=["ae2:wireless_crafting_terminal"],
            deps=["wireless_ap"],
            desc="带 3×3 合成栏的无线终端，出门跑图或扩建机房时随时合成。",
        ),
        Node(
            "ch2b", "entangled_singularity", "量子纠缠奇点",
            items=["ae2:quantum_entangled_singularity"],
            deps=["wireless_terminal", "wireless_crafting"],
            desc=(
                "用物质聚合器压出奇点，再和末影粉一起用 TNT 炸出一对 &d&n量子纠缠奇点&r。\n\n"
                "它解锁第七章《权能纪元》，也是创造资源单元 V、踏虚权能卡与通用创造单元的关键材料。"
            ),
            shape="hexagon", size=2.0, xp_reward=30,
        ),
        Node(
            "ch2b", "tip_arcane_rules", "奥术 ME 网络核心规则",
            check="了解奥术 ME 网络的能源与频道规则",
            tip_of="controller", icon="arcanegrid:controller", xp_reward=5,
            desc=(
                "① 无临时网络（0 频道），频道锁定默认模式；\n"
                "② 魔源 + 魔力 + >4.5 bar 气压缺一即停机；\n"
                "③ &e频道机制改动&r：单个控制器&b单面 32 频道&r，&c线缆也会单独算频道&r，且&c小机器/普通设备无法传递频道&r（必须由奥术线缆直连）。"
            ),
            min_width=300,
        ),
        Node(
            "ch2b", "tip_channels", "线缆频道与染色",
            check="了解奥术线缆的频道与染色规则",
            tip_of="arcane_smart_cable", icon="arcanegrid:arcane_dense_smart_cable", xp_reward=5,
            desc=(
                "控制器单面 32 频道；奥术智能线缆 8 频道、致密线缆 32 频道。\n\n"
                "注意：&c线缆本身也会单独算频道&r，且小机器无法传递频道，布线时尽量缩短分支并用致密线缆做主干。"
                "8 根透明线缆围 1 份染料即可染色防串线，单根放合成格可洗回透明。"
            ),
            min_width=300,
        ),
    )
    return ch
