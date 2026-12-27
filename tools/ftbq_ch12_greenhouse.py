"""Side Chapter (Tech): Starlight Greenhouse & Mystical Agriculture (optional full tutorial)."""

from ftbq_core import Chapter, Node


def build_ch12() -> Chapter:
    ch = Chapter(
        "ch12",
        "13_starlight_greenhouse",
        "星穹温室与神秘农业",
        "mmcr:starlight_greenhouse_controller",
        order_index=10,
        desc=(
            "神秘农业与专属多方块「小型星穹温室」完整教程：从注魔祭坛炼制种子、"
            "5×4×5 雪屋温室搭建与一键终端使用，到 1–6 阶耕土提速增产与铜灯除锈维护。"
        ),
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch12", "ma_start", "活化水晶与下级精华（入门）",
            items=[
                "mysticalagriculture:prosperity_shard",
                "mysticalagriculture:inferium_essence",
                "mysticalagriculture:prosperity_seed_base",
            ],
            icon="mysticalagriculture:prosperity_seed_base",
            deps=["s1:analog_circuit"],
            desc=(
                "主世界地下、下界与末地都会生成&b活化水晶矿&r与&a下级精华矿&r（击杀敌对生物也会掉落少量下级精华）。\n\n"
                "先做一批&e活化种子基底&r，它是合成全部神秘农业资源种子的母胚；本包已禁用「种子再处理器」，后期自动化产精华请统一走本章的小型星穹温室。"
            ),
            shape="hexagon", size=1.8, xp_reward=15, min_width=340, pos=(-8.25, 0.0),
        ),
        Node(
            "ch12", "infusion_altar", "星穹注魔祭坛与注魔基座（3 层 15×15 圆形结构）",
            items=[
                "simcreative:grand_infusion_altar",
                "mysticalagriculture:infusion_pedestal",
            ],
            icon="simcreative:grand_infusion_altar",
            deps=["ma_start"],
            desc=(
                "本包已禁用原版注魔祭坛，改为 CMNHcore 定制的 &d3 层 15×15 圆形魔艺×植魔宏伟祭坛&r（共 205 格结构，80 tick 极速凝炼）：\n\n"
                "1、&e三层魔艺×植魔结构（JEI 按 R/U 可 3D 拖拽切层预览，世界内摆下主祭坛也会自动浮现 3D 虚影）&r：\n"
                "   ·底层 15×15：魔源石外环（32）+ 活石台阶（56）+ 魔源石马赛克柱基（8）；\n"
                "   ·中层 11×11：活石砖外缘（28）+ 魔源石小砖（20）+ 框边活石砖（8，托起 8 座注魔基座）；\n"
                "   ·顶层 7×7：活石（24）+ 魔源宝石块十字（8）+ 正中活化水晶块（1），四斜角各立 2 格活木原木 + 顶微光活木原木；\n"
                "2、&d双能量驱动（缺一不可）&r：每次注魔消耗 &d1,000 魔源&r（缓存 1 万，支持魔源中转器/自动抽 6 格内魔源罐/弯曲魔源管道）与 &b10,000 魔力&r（缓存 10 万，支持魔力发射器/顶部插火花/弯曲魔力管道）；\n"
                "3、&a启动与查错&r：潜行+空手右键祭坛可切换虚影并查最近缺失方块坐标；结构成型且双能充足后，潜行+空手右键、红石信号或神秘农业法杖均可启动（支持漏斗/管道自动化）。"
            ),
            shape="gear", size=1.6, xp_reward=20, min_width=380, pos=(-5.75, -1.75),
        ),
        Node(
            "ch12", "infusion_crystal", "注魔水晶与终极注魔水晶",
            items=[
                "mysticalagriculture:infusion_crystal",
                "mysticalagriculture:master_infusion_crystal",
            ],
            icon="mysticalagriculture:master_infusion_crystal",
            deps=["ma_start"],
            desc=(
                "合成台里放 4 份低阶精华围住注魔水晶，即可合成 1 份高一阶的精华（下级→初级→中级→高级→终极→究极）。\n\n"
                "普通注魔水晶只有 1000 次耐久；攒够 4 份终极精华升级为&d终极注魔水晶&r后永久不消耗耐久，适合直接写进 AE2 样板自动合成高阶精华。"
            ),
            shape="gear", size=1.5, xp_reward=20, min_width=320, pos=(-5.75, 1.75),
        ),
        Node(
            "ch12", "greenhouse_ctrl", "小型星穹温室控制器（结构教程）",
            items=["mmcr:starlight_greenhouse_controller"],
            deps=["infusion_altar", "infusion_crystal"],
            desc=(
                "本包定制的 5×4×5 原版雪屋半圆玻璃穹顶多方块：\n\n"
                "1、&e底座（第1层）&r：外圈为 MI 钢外壳与各类 MMCR 仓口，正面中央放控制器（屏幕朝外）；正中央 1 格倒&b水源&r，围着水源的 &e8 格铺耕土&r；\n"
                "2、&b穹顶（第2~4层）&r：MI 钢外壳立柱 + 任意玻璃收口，最顶正中央嵌 1 块&c未氧化未涂蜡的全新原版铜灯&r。\n\n"
                "&a使用要点&r：通电、供水并往物品输入总线放进种子（&a种子不消耗&r）即可连续收获精华；8 格耕土必须全部为&e同一阶位且处于湿润状态&r（贴水放置会自动秒湿润）。"
            ),
            shape="hexagon", size=2.0, xp_reward=25, min_width=360, pos=(-3.0, 0.0),
        ),
        Node(
            "ch12", "mmcr_ports", "温室基础仓口配置",
            items=[
                "mmcr:item_input_bus_tiny",
                "mmcr:item_output_bus_tiny",
                "mmcr:fluid_input_hatch_tiny",
                "mmcr:energy_input_hatch_tiny",
            ],
            icon="mmcr:item_input_bus_tiny",
            deps=["greenhouse_ctrl"],
            desc=(
                "温室底座外圈的 11 个底座格可以任意替换成 MMCR 仓口，最少需要各装一个：物品输入总线（放种子）、物品输出总线（收精华）、流体输入仓（接无限水）与能量输入仓（接 FE 供电）。\n\n"
                "&e避坑提醒&r：升级到高阶耕地或开 4 并行后耗电会飙升，微型能量仓输入上限不够时会停机，记得同步换高阶能量仓并接 Oritech 主力电网。"
            ),
            min_width=340, pos=(-0.25, -1.75),
        ),
        Node(
            "ch12", "mmcr_tools", "蓝图、一键终端与并行器",
            items=[
                "mmcr:blueprint",
                "mmcr:terminal",
                "mmcr:parallel_controller_normal",
            ],
            icon="mmcr:terminal",
            deps=["greenhouse_ctrl"],
            desc=(
                "1、&b蓝图 / JEI 预览&r：在 JEI 对温室控制器按 &eU&r 可 3D 逐层旋转查看方块摆法，把蓝图放进终端可锁定目标结构；\n"
                "2、&a终端一键搭建&r：手持终端右键控制器，可直接从背包、相连箱子或绑定的 AE2 网络一键摆完温室，换高阶耕地时也能一键批量替换；\n"
                "3、&e并行器&r：嵌在底座外圈任意仓口位，单座温室最高同时开 &e4 并行&r，一次能同时培育多种种子或让单一种子四倍狂产。"
            ),
            min_width=340, pos=(-0.25, 1.75),
        ),
        # ── 1–6 阶耕土阶位直推线 ──
        Node(
            "ch12", "soil_t1", "一阶：下级耕地",
            items=["mysticalagriculture:inferium_farmland"],
            deps=["mmcr_ports", "mmcr_tools"],
            desc=(
                "温室内部铺泥土或原版耕地时，只能培育小麦、胡萝卜、甘蔗、树苗等原版作物，放神秘农业种子不会启动。\n\n"
                "把内部 8 格全部换为&a下级耕地&r（右键耕地用精华升级或直接合成摆放），即可解锁全部 &e1 阶&r 精华种子（1.18× 速度、1.5× 产量、1.25× 耗电）。"
            ),
            shape="gear", size=1.6, xp_reward=15, min_width=340, pos=(2.5, 0.0),
        ),
        Node(
            "ch12", "watering_can", "精华洒水壶（可选）",
            items=["mysticalagriculture:inferium_watering_can"],
            deps=["soil_t1"],
            optional=True,
            desc=(
                "对着水源右键装满水后，按住右键即可大幅加速大范围露天农田、树苗与魔源浆果生长（潜行右键可开启自动持续洒水）。\n\n"
                "往高阶升级还能把单次覆盖面积扩大到 5×5 甚至更大。"
            ),
            min_width=320, pos=(2.5, 2.25),
        ),
        Node(
            "ch12", "soil_t2", "二阶：初级耕地",
            items=[
                "mysticalagriculture:prudentium_essence",
                "mysticalagriculture:prudentium_farmland",
            ],
            icon="mysticalagriculture:prudentium_farmland",
            deps=["soil_t1"],
            desc=(
                "将内部 8 格统一升级为&a初级耕地&r，解锁全部 &e2 阶&r 种子（煤炭、铁、红石、下界石英、铜、锡、硅等基础工业料），同时向下兼容 1 阶与原版作物。\n\n"
                "效率倍率升至：&b1.33× 速度、2.0× 产量、1.50× 耗电&r。"
            ),
            xp_reward=15, min_width=320, pos=(4.75, 0.0),
        ),
        Node(
            "ch12", "soil_t3", "三阶：中级耕地",
            items=[
                "mysticalagriculture:tertium_essence",
                "mysticalagriculture:tertium_farmland",
            ],
            icon="mysticalagriculture:tertium_farmland",
            deps=["soil_t2"],
            desc=(
                "内部 8 格全铺&6中级耕地&r，解锁全部 &e3 阶&r 种子（金、青金石、萤石、青铜、铅、银、赛特斯石英等）。\n\n"
                "效率倍率升至：&b1.54× 速度、2.5× 产量、2.00× 耗电&r。"
            ),
            xp_reward=20, min_width=320, pos=(6.75, 0.0),
        ),
        Node(
            "ch12", "soil_t4", "四阶：高级耕地",
            items=[
                "mysticalagriculture:imperium_essence",
                "mysticalagriculture:imperium_farmland",
            ],
            icon="mysticalagriculture:imperium_farmland",
            deps=["soil_t3"],
            desc=(
                "内部 8 格全铺&b高级耕地&r，解锁全部 &e4 阶&r 种子（钢、镍、琥珀金、末影珍珠、烈焰、福鲁伊克斯、荧光等中期核心料）。\n\n"
                "效率倍率升至：&b1.82× 速度、3.0× 产量、3.00× 耗电&r，此时建议把能源输入仓换到中阶以上。"
            ),
            xp_reward=25, min_width=320, pos=(8.75, 0.0),
        ),
        Node(
            "ch12", "soil_t5", "五阶：终极耕地",
            items=[
                "mysticalagriculture:supremium_essence",
                "mysticalagriculture:supremium_farmland",
            ],
            icon="mysticalagriculture:supremium_farmland",
            deps=["soil_t4"],
            desc=(
                "内部 8 格全铺&c终极耕地&r，解锁全部 &e5 阶&r 种子（钻石、绿宝石、下界合金、铂、铱、铀等稀有金属）。\n\n"
                "效率跃升至：&b2.50× 速度、4.0× 产量、4.00× 耗电&r；单轮 2 秒即可吐出 8 枚精华。"
            ),
            shape="gear", size=1.6, xp_reward=30, min_width=320, pos=(10.75, 0.0),
        ),
        Node(
            "ch12", "awakened_supremium", "觉醒精华与全能工具（可选）",
            items=[
                "mysticalagriculture:awakened_supremium_essence",
                "mysticalagradditions:awakened_supremium_paxel",
            ],
            icon="mysticalagradditions:awakened_supremium_paxel",
            deps=["soil_t5"],
            optional=True,
            desc=(
                "通过神秘农业的&e觉醒祭坛&r（四周摆 4 座精华容器灌入火/水/土/风四种精华）即可将终极精华升为觉醒精华。\n\n"
                "用来锻造自带模块槽的觉醒护甲，以及集镐、斧、锹于一体且超高挖掘等级的全能工具。"
            ),
            min_width=320, pos=(10.75, 2.25),
        ),
        Node(
            "ch12", "soil_t6", "六阶：究极耕地（毕业农田）",
            items=[
                "mysticalagradditions:insanium_essence",
                "mysticalagradditions:insanium_farmland",
            ],
            icon="mysticalagradditions:insanium_farmland",
            deps=["soil_t5"],
            desc=(
                "内部 8 格全部铺满&5究极耕地&r，解锁全部 &d6 阶&r 终极种子（下界之星、龙蛋、硝基水晶、盖亚之魂等）。\n\n"
                "效率拉满至：&b3.33× 速度、5.0× 产量、6.00× 耗电&r——单轮仅需 1.5 秒就能产出 &e10 枚精华&r，开 4 并行配合 AE2 存储总线彻底解放后期资源。"
            ),
            shape="hexagon", size=2.0, xp_reward=40, min_width=340, pos=(13.25, 0.0),
        ),
        # ── 2 条关键机制提示 ──
        Node(
            "ch12", "tip_copper_bulb", "顶部铜灯氧化与维护机制",
            check="明白",
            tip_of="greenhouse_ctrl", icon="minecraft:copper_bulb", xp_reward=5, pos=(-3.0, -2.5),
            desc=(
                "温室工作时顶部铜灯会自动亮起模拟补光，待机或停机时熄灭。\n\n"
                "&c维护机制&r：结构严格只认&e未氧化且未涂蜡&r的全新原版铜灯！一旦自然氧化变绿或被蜜脾涂蜡，温室会立刻判定失效停机并熄灯——拿斧头右键除锈或用自动化方块定期换灯即可恢复。"
            ),
            min_width=340,
        ),
        Node(
            "ch12", "tip_no_ae_press", "压印模板与再处理器防跳关说明",
            check="明白",
            tip_of="greenhouse_ctrl", icon="ae2:mysterious_cube", xp_reward=5, pos=(-3.0, 2.5),
            desc=(
                "1、神秘农业直接用精华合成 AE2 四种压印模板的配方已屏蔽，压印模板仍须在初中阶段靠外星唱片点化无瑕母岩获得；\n\n"
                "2、原版「种子再处理器」已全面禁用，所有种子自动化培育均由小型星穹温室承接。"
            ),
            min_width=320,
        ),
    )
    return ch
