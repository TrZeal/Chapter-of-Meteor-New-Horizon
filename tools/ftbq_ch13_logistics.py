"""Side Chapter (Tech): Logistics, Pipes & Network Routing (optional full tutorial)."""

from ftbq_core import Chapter, Node


def build_ch13() -> Chapter:
    ch = Chapter(
        "ch13",
        "12_logistics",
        "物流管网与调度",
        "curvy_pipes:medium_item_pipe",
        order_index=11,
        desc=(
            "全包物流系统手把手教程：弯曲管道（含本包专属植物魔法魔力管与新生魔艺魔源管）、"
            "MI 同格产线管、奥瑞超导与无人机、气动物流框架、魔法搬运，以及 AE2 总线与 P2P 汇流。"
        ),
        optional=True,
        default_shape="rsquare",
    )
    ch.add(
        Node(
            "ch13", "logistics_hub", "物流管网总览",
            check="了解",
            icon="curvy_pipes:medium_item_pipe",
            deps=["s1:forge"],
            desc=(
                "本包没有无脑万能单格管，而是保留了四套风格迥异且各有所长的物流体系：\n\n"
                "1、&b顶排·弯曲管道&r：自由曲线走线、单格叠多根，并额外支持植物魔法魔力与新生魔艺魔源；\n"
                "2、&e中上·工业管网&r：MI 同格三合一产线管、奥瑞超导与远程无人机；\n"
                "3、&6中下·气动物流&r：全向漏斗、物流框架与暗管模块；\n"
                "4、&d底排·魔法与 ME&r：存储讲台、军团网络到 AE2 总线与 P2P 总网。"
            ),
            shape="hexagon", size=1.9, xp_reward=10, min_width=360, pos=(-7.5, 0.0),
        ),
        # ── 第一线（顶排 y = -3.0）：Curvy Pipes 弯曲管道 + Curvy Magic 魔法管道 ──
        Node(
            "ch13", "curvy_basics", "弯曲管道起步（操作教程）",
            items=[
                "curvy_pipes:small_item_pipe",
                "curvy_pipes:small_fluid_pipe",
                "curvy_pipes:small_energy_pipe",
            ],
            icon="curvy_pipes:small_item_pipe",
            deps=["logistics_hub"],
            desc=(
                "&e拉管操作&r：手持管道对准起始容器右键起笔，移动准星右键沿途加弯折节点，最后对着目标容器右键收尾；按住 &bShift&r 或看屏幕提示可微调网格吸附与分叉。\n\n"
                "&a接口设置&r：铺好后空手右键管口节点即可打开配置界面——切换&e抽取（向外推）/拉取（向内吸）/被动&r，设置黑白名单、正则 ID 过滤、轮询间隔，还能填&b定额（Reg.）&r让目标容器始终精准保持指定数量。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=360, pos=(-4.5, -3.0),
        ),
        Node(
            "ch13", "tip_curvy_controls", "弯曲管道进阶技巧",
            check="明白",
            tip_of="curvy_basics", icon="curvy_pipes:small_fluid_pipe", xp_reward=5, pos=(-4.5, -5.25),
            desc=(
                "1、&b透明展示&r：拿着玻璃右键任意弯曲物品管，可切换透明/不透明，亲眼看到物资沿弧线飞驰；\n"
                "2、&e单格多管&r：只要管径不互相穿透，细管可以多根并排穿过同一个方块空隙，布线极其整洁；\n"
                "3、&d副手弯曲 AE2&r：把任意原版 AE2 线缆（玻璃/包层/智能/致密/石英纤维）拿在&e副手&r右键放置，可直接拉出弯曲版 ME 线缆，频道与着色机制完全一致。"
            ),
            min_width=340,
        ),
        Node(
            "ch13", "curvy_redstone", "弯曲红石线缆",
            items=["curvy_pipes:redstone_cable"],
            deps=["curvy_basics"],
            desc=(
                "弯曲管道自带的信号线，沿着曲线传导弱充能红石信号且&e内部永不衰减&r（只有接入原版红石粉时才减 1）。\n\n"
                "可以紧贴物品管和能量管走同一个拐角，给注魔祭坛、机器红石启停和定量报警拉线非常顺手。"
            ),
            min_width=320,
            pos=(-2.0, -3.0),
        ),
        Node(
            "ch13", "curvy_upgrades", "大口径高速管网（5档换算）",
            items=[
                "curvy_pipes:medium_item_pipe",
                "curvy_pipes:medium_fluid_pipe",
                "curvy_pipes:medium_energy_pipe",
            ],
            icon="curvy_pipes:medium_energy_pipe",
            deps=["curvy_redstone"],
            desc=(
                "所有弯曲管道都分为&e微型（Ø0.1）→小型（Ø0.2）→中型（Ø0.4）→大型（Ø0.8）→巨型（Ø1.6）&r五档，每升一档吞吐量翻 10 倍。\n\n"
                "4 根低阶可无损合 1 根高阶，1 根高阶也能随时拆回 4 根低阶；而且不同口径的同系管道之间可以直接分叉相连，干线用粗管、支线分细管。"
            ),
            min_width=340,
            pos=(0.5, -3.0),
        ),
        Node(
            "ch13", "curvy_mana", "弯曲魔力管道（植物魔法专用）",
            items=[
                "curvy_pipes:small_mana_pipe",
                "curvy_pipes:medium_mana_pipe",
            ],
            icon="curvy_pipes:medium_mana_pipe",
            deps=["curvy_upgrades"],
            desc=(
                "本包专属附属（Curvy Magic）新增的植物魔法弯曲管，同样支持五档 4:1 升阶（速率 100→500→2,500→10,000→50,000 Mana/t）。\n\n"
                "&b用法教程&r：把两端接上设备后，右键输出端（如产能花、魔力池、发射器）设为&e抽取&r，接收端保持&e被动&r即可瞬间传魔；支持魔力池、发射器、产能/功能花、符文祭坛、泰拉凝聚板、魔力通量场与奥术控制器，且严格隔离不会泄漏到普通储罐。"
            ),
            shape="gear", size=1.4, xp_reward=20, min_width=360, pos=(3.25, -4.0),
        ),
        Node(
            "ch13", "curvy_source", "弯曲魔源管道（新生魔艺专用）",
            items=[
                "curvy_pipes:small_source_pipe",
                "curvy_pipes:medium_source_pipe",
            ],
            icon="curvy_pipes:medium_source_pipe",
            deps=["curvy_upgrades"],
            desc=(
                "本包专属附属（Curvy Magic）新增的新生魔艺弯曲管，同样支持五档 4:1 升阶（速率 25→100→500→2,000→10,000 Source/t）。\n\n"
                "&d用法教程&r：直连魔源罐、五类魔源通道、中继器、灌注室与奥术控制器，把供应侧接口设为&e抽取&r即可稳定输送魔源；省去满基地架中继光束，也不会和普通流体储罐或魔力池混流。"
            ),
            shape="gear", size=1.4, xp_reward=20, min_width=360, pos=(3.25, -2.0),
        ),
        # ── 第二线（中上排 y = -0.75）：MI 与奥瑞工业管网 ──
        Node(
            "ch13", "mi_pipes", "MI 同格产线管（扳手教程）",
            items=[
                "modern_industrialization:item_pipe",
                "modern_industrialization:fluid_pipe",
                "modern_industrialization:wrench",
            ],
            icon="modern_industrialization:item_pipe",
            deps=["logistics_hub"],
            desc=(
                "现代工业化最精妙的紧凑物流：&e同一方块内可并存最多 3 根不同管道&r（例如 1 物品管 + 1 流体管 + 1 线缆，或不同颜色的同种管道）。\n\n"
                "&b扳手操作&r：用扳手右键接口可切输入/输出/双向，空手右键物品管接口可打开过滤白名单与优先级；给管道染色后不同颜色永不串接，非常适合高密度化工厂排管。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=360, pos=(-4.5, -0.75),
        ),
        Node(
            "ch13", "oritech_pipes", "奥瑞管道与超导干线",
            items=[
                "oritech:item_pipe",
                "oritech:fluid_pipe",
                "oritech:superconductor",
            ],
            icon="oritech:item_pipe",
            deps=["mi_pipes"],
            desc=(
                "奥瑞自带的轻量物/液导管，用扳手或空手潜行右键管口即可切换抽取端并装上马达提速。\n\n"
                "输电干线方面，后期换上&b超导体&r可无损耗承载核反应堆级别的超大 FE 功率，直接串联全基地高压负载。"
            ),
            min_width=320,
            pos=(-2.0, -0.75),
        ),
        Node(
            "ch13", "oritech_drone", "奥瑞无人机端口（跨区货运）",
            items=["oritech:drone_port_block"],
            deps=["oritech_pipes"],
            desc=(
                "在两座相距甚远的矿场、温室或分基地各摆 1 座无人机端口，并用&e目标指示器&r绑定起终点坐标。\n\n"
                "通电后无人机自动按批次往返装卸大宗物品与流体，省去跨几百格拉管子或铺区块加载干线的麻烦。"
            ),
            xp_reward=20, min_width=320, pos=(0.5, -0.75),
        ),
        # ── 第三线（中下排 y = 1.25）：气动工艺漏斗与物流网络 ──
        Node(
            "ch13", "pnc_hoppers", "全向漏斗与液体漏斗",
            items=[
                "pneumaticcraft:omnidirectional_hopper",
                "pneumaticcraft:liquid_hopper",
            ],
            icon="pneumaticcraft:omnidirectional_hopper",
            deps=["logistics_hub"],
            desc=(
                "气动工艺最被低估的早期神器：&e无需通气即可工作&r，支持上下左右任意朝向输入与输出（用气动扳手旋转入口与出口方向）。\n\n"
                "打开界面可插&b速度升级&r做到每刻整组吞吐，插&a发射器升级&r还能直接往世界丢物品或抽地面水源，做魔力池投料和自动化产线极好用。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=340, pos=(-4.5, 1.25),
        ),
        Node(
            "ch13", "pnc_logistics_frames", "气动物流框架（声明式配货）",
            items=[
                "pneumaticcraft:logistics_configurator",
                "pneumaticcraft:logistics_frame_passive_provider",
                "pneumaticcraft:logistics_frame_requester",
            ],
            icon="pneumaticcraft:logistics_frame_requester",
            deps=["pnc_hoppers"],
            desc=(
                "把不同颜色的物流框架直接贴在箱子、抽屉或储罐侧面，再用&b物流配置器&r右键框架设定物品/流体过滤与定量：\n\n"
                "· &c被动供应框架&r：供外部按需来取；&5主动供应框架&r：主动把存货清往存储箱；\n"
                "· &9请求框架&r：缺货时主动呼叫供应端补齐；&e存储框架&r：充当网络仓库。\n"
                "配好后只需放出物流无人机或接上物流管道模块，整套仓储便自动运转。"
            ),
            min_width=360,
            pos=(-2.0, 1.25),
        ),
        Node(
            "ch13", "pnc_logistics_module", "物流管道模块（暗管调度）",
            items=[
                "pneumaticcraft:logistics_module",
                "pneumaticcraft:logistics_frame_storage",
            ],
            icon="pneumaticcraft:logistics_module",
            deps=["pnc_logistics_frames"],
            desc=(
                "右键装在气动压力管上并贴紧容器，即可直接通过相连的压力管网络执行所有物流框架的物品与流体调度，无需无人机满屋子飞。\n\n"
                "用物流配置器右键管道模块可以切换不同颜色频道，同一根压力管网络里还能隔离多套独立物流。"
            ),
            xp_reward=20, min_width=340, pos=(0.5, 1.25),
        ),
        # ── 第四线（底排 y = 3.25）：魔法搬运与 AE2 总网汇流 ──
        Node(
            "ch13", "magic_ars_logistics", "存储讲台与折跃魔源中转",
            items=[
                "ars_nouveau:storage_lectern",
                "ars_nouveau:relay_warp",
            ],
            icon="ars_nouveau:storage_lectern",
            deps=["logistics_hub"],
            desc=(
                "憋出 AE2 之前最舒服的魔法中枢：\n\n"
                "1、&d存储讲台&r：对着讲台用书龙护符召唤书龙，再用支配之杖把讲台绑定到周边箱子/木桶，即可在一个带搜索栏与合成格的界面里统一存取整片仓库；\n"
                "2、&5折跃型魔源中转器&r：用支配之杖成对绑定后，可无视距离甚至跨维度点对点传输魔源（距离越远有少量损耗）。"
            ),
            shape="gear", size=1.5, xp_reward=15, min_width=360, pos=(-4.5, 3.25),
        ),
        Node(
            "ch13", "magic_botania_logistics", "漏斗花与军团索引网络",
            items=[
                "botania:hopperhock",
                "botania:corporea_spark",
                "botania:corporea_index",
            ],
            icon="botania:corporea_index",
            deps=["magic_ars_logistics"],
            desc=(
                "1、&a漏斗花&r：种在箱子旁即可自动拾取周围掉落物塞进紧邻容器（供魔后范围翻倍），往箱子上挂展示框即可当白名单/黑名单分拣机，用森林法杖右键切换过滤模式；\n\n"
                "2、&d军团网络&r：在主箱放 1 个主军团火花、其它箱子放普通军团火花（同色自动成网），旁边放一座&e军团索引&r——站在旁边聊天栏直接打「64 铁锭」即可隔空把物品召唤到脚下。"
            ),
            min_width=360,
            pos=(-2.0, 3.25),
        ),
        Node(
            "ch13", "ae2_bus_hub", "ME 总线与 P2P 汇流（终极总网）",
            items=[
                "ae2:storage_bus",
                "ae2:import_bus",
                "ae2:export_bus",
                "ae2:me_p2p_tunnel",
            ],
            icon="ae2:me_p2p_tunnel",
            deps=["magic_botania_logistics"],
            desc=(
                "中后期全基地的统一物流骨架：\n\n"
                "· &b存储总线&r：贴在抽屉管理器、精妙存储控制器上，直接把整片外挂仓纳进 ME（记得调高优先级）；\n"
                "· &a输入/输出总线&r：对接机器自动收货与供料，插加速卡与容量卡大幅扩流；\n"
                "· &eME P2P 通道&r：贴在控制器侧面用记忆卡绑定远端输出口，1 条频道即可打包运送 32 条频道，再配合&d副手弯曲 ME 线缆&r，整个基地管网清爽又高效。"
            ),
            shape="hexagon", size=1.7, xp_reward=25, min_width=360, pos=(0.5, 3.25),
        ),
    )
    return ch
