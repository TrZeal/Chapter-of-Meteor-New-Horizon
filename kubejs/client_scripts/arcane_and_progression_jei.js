// 无尽催化剂、星穹秘境、三大秘术及全部衍生附属无配方/特殊获取物品的 JEI 说明页

RecipeViewerEvents.addInformation('item', function (event) {
    function addInfo(id, lines) {
        if (Item.exists(id)) {
            event.add(id, lines)
        }
    }

    function addGroupInfo(ids, lines) {
        ids.forEach(function (id) {
            addInfo(id, lines)
        })
    }

    // ──────────────────────────────────────────────────────────────────
    // 一、无尽催化剂与终局跨线大汇流核心材料
    // ──────────────────────────────────────────────────────────────────
    addInfo('avaritia:infinity_catalyst', [
        '【终焉工作台 9×9 无序合成 · 单炉直出 3 枚】',
        '汇聚全线 30 种终极结晶：基岩、水晶矩阵锭、中子素锭、寰宇肉丸、超级煲、终望珍珠、唱片碎片、永恒奇点、',
        '量子电路、反物质球、中子辐射控制电路、终极机器核心、超导体、极限粉碎轮、盖亚魂锭、操纵之精华、空气接口、究极锭、艾瑟金属锭、狱锻锭、',
        '奇迹锭、词条容器-神化级、纯粹黑暗、恶念白镴锭、贤者之石、炽金锭、深渊升级法球、原始精粹、黯淡聚晶与永堕灵魂符文。',
        '提示：可在 JEI 的「终焉工作台」分页直接查看完整 30 格配方与逐项点击查料。'
    ])

    addInfo('minecraft:bedrock', [
        '【基岩获取方式】',
        '可在无尽贪婪「中子态素压缩机」中批量压缩制成（详见 JEI 压缩机分页），用于终焉工作台合铸无尽催化剂。'
    ])

    addInfo('avaritia:eternal_singularity', [
        '【永恒奇点制作方式】',
        '在终焉工作台（9×9）中汇集各类金属与资源奇点无序合成；各单一奇点由中子态素压缩机压缩对应方块获得。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 二、星穹秘境、古遗物与莱特兰恶意（无配方掉落/结算产出）
    // ──────────────────────────────────────────────────────────────────
    addGroupInfo([
        'simcreative:domain_gate',
        'simcreative:domain_key_1',
        'simcreative:domain_key_2',
        'simcreative:domain_key_3',
        'simcreative:domain_key_4',
        'simcreative:domain_key_5'
    ], [
        '【星穹秘境 · 场内零掉落 · 战利品统归中央 Lootr 箱】',
        '1. 在据点放置「秘境之门」并右键打开大厅，选择古遗物秘境（I–V 阶）、首领征讨（全 25 本开放 III–V 阶）或星渊无尽。',
        '2. 五阶秘钥由前期至高中材料阶梯合成（终焉秘钥以星穹秘钥搭配奥瑞生物钢锭、气动印刷电路板、工程处理器与下界合金锭合成）；I–IV 阶在奥瑞装配器、V 阶在气动压力室合成可获得翻倍产量（4 枚）。',
        '3. 秘境内怪物与首领不掉落任何地面物品；清场后场地中央生成每人独立的 Lootr 战利品箱（30 秒领取倒计时），首次开箱消耗 1 枚对应秘钥即可领取完整古遗物套装、大量古遗物经验（24–64 份）、词条材料、恶意精粹/奇迹粉末/混沌锭与首领保底掉落（失败不扣秘钥）。'
    ])

    addGroupInfo([
        'simcreative:auto_domain_gate',
        'simcreative:domain_bot'
    ], [
        '【自动化秘境之门 & 秘境自动机器人 · 无人值守刷本】',
        '1. 在据点放下「自动化秘境之门」，并在大门周围 3 格内放置任意容器（箱子、木桶、精致存储、抽屉或接口均可）。',
        '2. 向附近容器放入「秘境自动机器人」（永不消耗）与对应阶位秘钥，右键大门选择古遗物秘境（I–V 阶）或首领征讨本（III–V 阶）并点击「启动自动刷本」。',
        '3. 机器人自动出征并将完整古遗物套装、大量古遗物经验、词条材料与首领掉落存入附近容器；放 2 台起稳定 3★ 满额掉落，最多 8 台并联提速；可选接入 FE 电网额外获得 2× 超频加速。'
    ])

    addGroupInfo([
        'simcreative:domain_memory_chip',
        'simcreative:domain_simulator'
    ], [
        '【星穹演武机 · 后期全自动模拟刷本】',
        '1. 将空白「秘境记忆芯片」带在背包中亲自通关任意古遗物秘境（I–V 阶）或首领征讨本（III–V 阶），芯片会自动刻录副本、阶位与通关星级。',
        '2. 将已刻录芯片（不消耗）放入「星穹演武机」，接入 FE 电网并自动输入对应阶位秘钥，即可挂机持续产出整套未鉴定古遗物、大量古遗物经验、词条材料与首领保底掉落。'
    ])

    var ARTIFACT_TIERS = ['1', '2', '3', '4', '5']
    ARTIFACT_TIERS.forEach(function (t) {
        addInfo('l2artifacts:artifact_experience_' + t, [
            '【古遗物经验获取方式】',
            '1. 星穹秘境战利品箱：通关对应阶位古遗物秘境在中央 Lootr 箱领取 24 / 36 / 48 份（III–V 阶首领本 32 / 48 / 64 份，星渊无尽最高 128 份）。',
            '2. 工业升阶与挂机：可在机械动力加热搅拌盆（1→2）与气动压力室（2→5）四合一升阶低阶古遗物经验，后期亦可用「自动化秘境之门 / 星穹演武机」全自动挂机产出。',
            '3. 分解转化：在莱特兰古遗物养成界面分解多余古遗物同样可获得对应品阶经验。'
        ])
        addInfo('l2artifacts:stat_container_' + t, [
            '【词条容器获取方式】',
            '1. 星穹秘境战利品箱：通关对应阶位古遗物秘境（1–2 枚）、III–V 阶首领本（1–2 枚）或星渊无尽后在中央 Lootr 箱领取。',
            '2. 合成升阶：支持 2 个低一阶词条容器无序合成高一阶，或拆分为低一阶容器；后期可通过「自动化秘境之门 / 星穹演武机」批量产出。'
        ])
        addInfo('l2artifacts:boost_main_' + t, [
            '【主词条充能水晶获取方式】',
            '通关对应阶位「星穹秘境」（古遗物秘境、III–V 阶首领本或星渊无尽）后于中央 Lootr 战利品箱领取，也可通过自动化秘境门/星穹演武机挂机获取。'
        ])
        addInfo('l2artifacts:boost_sub_' + t, [
            '【副词条充能水晶获取方式】',
            '通关对应阶位「星穹秘境」（古遗物秘境、III–V 阶首领本或星渊无尽）后于中央 Lootr 战利品箱领取，也可通过自动化秘境门/星穹演武机挂机获取。'
        ])
        addInfo('l2artifacts:random_' + t, [
            '【随机古遗物原胚获取方式】',
            '通关对应阶位「星穹秘境」（III–V 阶首领征讨、星渊无尽）于中央 Lootr 战利品箱领取，或由自动化秘境门/星穹演武机产出。'
        ])
    })

    addGroupInfo([
        'l2hostility:hostility_essence',
        'l2hostility:miracle_powder',
        'l2hostility:miracle_ingot'
    ], [
        '【恶意精粹、奇迹粉末与奇迹锭获取方式】',
        '莱特兰恶意词条与动态等级仅在「星穹秘境」内生效，且秘境内怪物不掉落地面战利品，全部产出统一汇聚于中央 Lootr 战利品箱：',
        '• 恶意精粹 / 奇迹粉末：通关 II–V 阶古遗物秘境、III–V 阶首领征讨或星渊无尽后直接从中央 Lootr 战利品箱领取（自动化秘境之门与星穹演武机亦会同步产出）。',
        '• 奇迹锭：以奇迹粉末、恶意精粹与混沌锭在工作台合成，是锻造无尽催化剂的终局材料之一。'
    ])

    addInfo('l2hostility:chaos_ingot', [
        '【混沌锭获取方式】',
        '1. 星穹秘境高阶战利品箱：通关 IV–V 阶首领征讨、V 阶古遗物秘境或星渊无尽 5 层以上后，直接从中央 Lootr 战利品箱领取（自动化秘境之门同步产出）。',
        '2. 工作台合成：以恶意宝珠、诅咒之瓶搭配莱特兰补充四大特殊素材合成。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 三、Alex 的洞穴 / 灾变 / 莫西 / 魔艺 / 神秘学首领专属掉落
    // ──────────────────────────────────────────────────────────────────
    addInfo('alexscaves:pure_darkness', [
        '【纯粹黑暗获取方式】',
        '1. 野外探索：前往 Alex 的洞穴「荒芜幽渊（Forlorn Hollows）」召唤并击败首领「遗弃者（The Forsaken）」掉落。',
        '2. 星穹秘境保底：在据点「秘境之门」通关 III–V 阶首领征讨本「遗弃者 · 荒芜幽渊」，开启中央 Lootr 战利品箱保底领取 2–4 份。'
    ])

    addInfo('alexscaves:tectonic_shard', [
        '【地质碎片获取方式】',
        '击败原始洞穴首领「暝煌龙」，或通关星穹秘境 III–V 阶首领本「暝煌龙 · 火山穹庭」保底获得 2–4 份。'
    ])

    addInfo('alexscaves:uranium', [
        '【毒化洞穴铀晶获取方式】',
        '1. 探索 Alex 的洞穴「毒化洞穴」开采铀矿石或击败首领「撼地斯拉」。',
        '2. 通关星穹秘境 III–V 阶首领本「撼地斯拉 · 核爆穹庭」保底获得 4–8 份。',
        '工业红利：可在通用机械富集仓直转 4× 黄饼，或在气动压力室配萤石与烈焰粉高压增殖 6× 黄饼。'
    ])

    addInfo('alexscaves:immortal_embryo', [
        '【不朽胚胎获取方式】',
        '击败深渊海沟巨兽「碎船兽」，或通关星穹秘境 III–V 阶首领本「碎船兽 · 深渊海沟」保底获得。'
    ])

    addGroupInfo([
        'cataclysm:void_core',
        'cataclysm:monstrous_horn',
        'cataclysm:ignitium_ingot',
        'cataclysm:witherite_ingot',
        'cataclysm:ancient_metal_ingot',
        'cataclysm:remnant_skull',
        'cataclysm:cursium_ingot',
        'cataclysm:lacrima',
        'cataclysm:essence_of_the_storm',
        'cataclysm:abyssal_egg',
        'cataclysm:tidal_claws'
    ], [
        '【灾变八大首领核心掉落】',
        '1. 野外征讨：用对应灾变之眼定位八大灾变首领殿堂并击败首领掉落。',
        '2. 星穹秘境保底：在据点「秘境之门」通关对应 III–V 阶首领征讨本，于中央 Lootr 战利品箱领取首领核心材料、对应首领唱片与整套对应品阶古遗物。',
        '3. 后期自动化：携带记忆芯片通关一次后，可插入「星穹演武机」全自动挂机稳定产出。'
    ])

    addGroupInfo([
        'mowziesmobs:wrought_axe',
        'mowziesmobs:ice_crystal',
        'mowziesmobs:sol_visage',
        'mowziesmobs:earthrend_gauntlet'
    ], [
        '【莫西怪物四大首领核心掉落】',
        '除在主世界对应群系探索击败钢铁守护者、霜冻巨兽、太阳鸟或通臂大师外，亦可通过据点「秘境之门」挑战对应 III–V 阶首领征讨本保底获得。'
    ])

    addInfo('ars_nouveau:wilden_tribute', [
        '【荒野贡品获取方式】',
        '使用新生魔艺「荒野召唤仪式」召唤并击败「荒野奇美拉」，或通关星穹秘境 III–V 阶首领本「荒野奇美拉 · 秘林仪庭」保底获得。'
    ])

    addInfo('occultism:marid_essence', [
        '【魔神精华获取方式】',
        '经神秘学仪式召唤并击败「未受缚的魔王」，或通关星穹秘境 III–V 阶首领本「未受缚的魔王 · 异界祭坛」保底获得。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 四、灵灾 Malum & 异律石 Malstone（精魂收割、枯萎与哭泣之井）
    // ──────────────────────────────────────────────────────────────────
    addGroupInfo([
        'malum:sacred_spirit',
        'malum:wicked_spirit',
        'malum:arcane_spirit',
        'malum:eldritch_spirit',
        'malum:aerial_spirit',
        'malum:aqueous_spirit',
        'malum:earthen_spirit',
        'malum:infernal_spirit'
    ], [
        '【灵灾精魂收割方式（无合成配方）】',
        '使用灵灾「粗铁镰刀 / 魂染钢镰刀」或灵灾法杖击杀生物，即可在击杀时爆出对应属性精魂（配合「灵魂袋」自动收纳）：',
        '• 圣洁：被动动物 / 村民  |  • 邪恶：僵尸、骷髅等敌对亡灵',
        '• 奥术：女巫、幻魔、施法者、末影人  |  • 诡秘：凋灵、守卫者、高阶异界生物',
        '• 炽炎：烈焰人、岩浆怪等下界生物  |  • 水泽：鱼类、鱿鱼、溺尸',
        '• 大地：史莱姆、苦力怕、洞穴生物  |  • 风灵：蝙蝠、幻翼、鸟类与空中生物'
    ])

    addGroupInfo([
        'malum:blighted_gunk',
        'malum:blighted_earth'
    ], [
        '【枯萎土壤与枯萎粘液获取与跨脉联动】',
        '1. 原生获取：在灵灾「灵魂祭坛」周围完成精魂注灵后，祭坛周边草方块/泥土会自然转化为枯萎土壤并滋生枯萎植物，挖掘收获枯萎粘液。',
        '2. 植魔魔力池增殖：配合「召唤催化器」消耗 3000 魔力可将枯萎粘液 1→2 增殖。',
        '3. 跨脉转化：放入诡厄「诅咒注入器」得 2× 灵质；放上灾变「紫水晶祭坛」赐福可净化为神圣精魂。'
    ])

    addGroupInfo([
        'malum:void_salts',
        'malum:malignant_lead',
        'malum:fused_consciousness'
    ], [
        '【灵灾 · 哭泣之井虚空垂怜转化】',
        '1. 前往主世界深板岩层探索自然生成的深黑石井结构「哭泣之井（Weeping Well）」。',
        '2. 将对应原料直接以掉落物形式投入井底虚空裂隙，井口会喷吐出转化后的虚空材料（详见 JEI 虚空垂怜分页）。',
        '3. 取得「恶念之铅」后，可在「奥瑞铸造炉」配魂染钢锭 1:1 直接翻倍熔铸出 2×「恶念白镴锭」。'
    ])

    addInfo('malum:malignant_pewter_ingot', [
        '【恶念白镴锭制作途径】',
        '1. 灵灾灵魂祭坛：以哭泣之井产出的「恶念之铅」配精魂注灵制成。',
        '2. 奥瑞铸造炉翻倍产线：1 恶念之铅 + 1 魂染钢锭直接熔铸产出 2× 恶念白镴锭。',
        '关键用途：量子机壳、异律石高阶饰品符文与终局无尽催化剂。'
    ])

    addInfo('malstone:eternal_fallen_soul', [
        '【永堕灵魂符文制作方式】',
        '在灵灾「符文工作台（Runic Workbench）」中，以「强化符文（malum:rune_of_bolstering）」+「魂钢构件（malstone:soul_steel_components）」雕琢制成。',
        '同时是终焉工作台合铸「无尽催化剂」的终局结晶之一。'
    ])

    addInfo('malstone:blade_dath', [
        '【锋刀誓言符文制作方式】',
        '在灵灾「符文工作台（Runic Workbench）」中，以「范围强化符文（malum:rune_of_radial_empowerment）」+ 6×「恶念白镴锭」雕琢制成。'
    ])

    addInfo('malstone:huge_soul', [
        '【白镴方体制作与用途】',
        '在灵灾「灵魂祭坛」中以 4 污秽岩石 + 恶念之铅 + 8 铁锭配合 32 大地精魂 + 16 诡秘精魂注灵制成。',
        '用途：既可作为异律石奇物，亦是终焉工作台（9×9）锻造「权能卡 · 不朽」的核心材料。'
    ])

    addInfo('malstone:soul_steel_components', [
        '【魂钢构件制作与工业反哺】',
        '在灵灾「灵魂祭坛」以 6 魂染钢锭 + 4 活性血肉 + 8 精炼灵魂石配合 24 邪恶精魂 + 12 奥术精魂注灵制成。',
        '工业红利：可在奥瑞装配器搭配强化碳板直出 2× 奥瑞 6 阶机器核心，也是雕琢「永堕灵魂符文」的必需材料。'
    ])

    addGroupInfo([
        'malstone:ring_of_authority',
        'malstone:white_arrow_blade',
        'malstone:soul_device',
        'malstone:martyrdom',
        'malstone:hungrier',
        'malstone:evil_engine',
        'malstone:extremely_dead',
        'malstone:weeping_immortal',
        'malstone:falling_well',
        'malstone:condenser',
        'malstone:corpse_cauldron',
        'malstone:chess_fell',
        'malstone:kill_the_gods',
        'malstone:die_abyss',
        'malstone:breaking_the_weapon',
        'malstone:breaking_the_life',
        'malstone:wallow_axe'
    ], [
        '【异律石奇物制作与哭泣之井充能】',
        '• 制作方式：通过灵灾「灵魂祭坛」精魂注灵或「符文工作台」雕琢而成（详见 JEI 灵灾对应分页）。',
        '• 充能激活：带有深渊/虚空充能词条的异律石饰品，可将其丢入灵灾「哭泣之井」或佩戴后跳入哭泣之井完成充能并解锁强力进阶效果。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 五、诡厄巫法 Goety + 诡厄灾变 + 诡厄铁魔法 + 诡厄敌意
    // ──────────────────────────────────────────────────────────────────
    addInfo('goety:ectoplasm', [
        '【灵质获取与跨脉联动】',
        '1. 原生获取：击杀幽灵、怨灵等灵体敌怪掉落，或经灵灾「精魂祭坛」用灵魂沙 + 咒灰 + 邪恶/碧水精魂直炼 3× 灵质。',
        '2. 跨脉增产：灵灾「枯萎粘液」投入诡厄「诅咒注入器」直出 2× 灵质；植魔「魔力池 + 召唤催化器」可 1→2 增殖；投入灵灾「哭泣之井」可转为虚空盐。',
        '3. 工业应用：可用于奥瑞铸造炉翻倍冶炼「诅咒金属锭」，或在机械动力加热搅拌盆（2×）与工业先锋化学溶解室（3×）炼制「稀有墨水」。'
    ])

    addInfo('goety:shadow_essence', [
        '【暗影精粹获取与跨脉联动】',
        '1. 野外与仪轨：击杀诡厄暗影系敌怪掉落；亦可经灵灾「精魂祭坛」（灵质 + 虚无板石 + 邪术/邪恶精魂）、诡厄「死灵火盆」（灵质 + 邪恶精魂 + 奥术源质）或向「哭泣之井」投入诅咒金属块直得 2× 暗影精粹。',
        '2. 莱特兰联动：将「诅咒液滴」放入诡厄「诅咒注入器」可直接炼成 2× 暗影精粹。',
        '3. 跨脉进阶：放上灾变「紫水晶祭坛」赐福可净化为铁魔法「神圣灵魂碎片」；工业侧用于奥瑞铸造炉冶炼「黑暗金属锭」，并在机械动力加热搅拌盆（2×）或工业先锋化学溶解室（3×）炼制「史诗墨水」。'
    ])

    addInfo('goety:philosophers_stone', [
        '【贤者之石制作方式】',
        '搭建诡厄巫法「黑暗祭坛」并放置附带充足灵魂能量的灵魂方舟/法器，在周围基座摆齐仪式原料后激活高阶仪式炼成（详见黑暗魔法书与 JEI 诡厄仪式分页）。'
    ])

    addGroupInfo([
        'goety:forbidden_scroll',
        'goety:haunting_scroll',
        'goety:warred_scroll',
        'goety:bygone_scroll',
        'goety:front_scroll',
        'goety:floral_scroll'
    ], [
        '【诡厄禁忌卷轴获取与解锁方式】',
        '探索诡厄地牢、亡灵墓穴、荒废高塔与击败诡厄Boss获得；手持右键阅读后即可在「黑暗魔法书」中解锁对应禁忌仪式配方（例如制作黯淡聚晶需先阅读禁书卷轴）。'
    ])

    addInfo('goety_cataclysm:abyss_essence', [
        '【渊没精华获取与增殖方式】',
        '1. 首次获取：必须击败灾变首领「利维坦」（含据点秘境之门 III–V 阶首领征讨本「利维坦 · 深渊汪洋」）。',
        '2. 后续增殖：获得首份后，可在工作台用哭泣黑曜石 + 黑曜石 1→2 增殖，或送入气动工艺「压力室」（3.5 bar）以 1 份变 3 份高效扩产。',
        '关键用途：终末工作台锻造「权能卡 · 踏虚」与诡厄深渊仆从转化仪式。'
    ])

    addInfo('goety_cataclysm:primordial_essence', [
        '【原始精粹制作与用途】',
        '工作台无序合成：远古金属块 + 镀层下界合金块 + 嗅探兽蛋 + 鹦鹉螺壳。',
        '用途：既可用于诡厄灾变远古遗魂转化仪式与终局「无尽催化剂」，亦可在奥瑞装配器配 1× 高级计算引擎原件、坚钢锭与处理单元产出 2× 高级计算引擎。'
    ])

    addInfo('goetyiron:tarnished_focus', [
        '【黯淡聚晶制作方式】',
        '1. 前置研究：需先阅读诡厄「禁书卷轴（Forbidden Scroll）」解锁禁忌仪式知识。',
        '2. 死灵祭坛仪式：在诡厄「死灵祭坛」中心放入「骨骸聚晶」，周围基座摆放黯淡王冠（地下墓穴亡灵术士掉落）、腐朽聚晶、奥术源质、黑暗金属锭、冰冻之骨、末影珍珠等材料并注入灵魂能量启动仪式。',
        '关键用途：装备魔杖可召唤铁魔法亡灵术士仆从，亦是终局「无尽催化剂」必备结晶。'
    ])

    addInfo('goetyiron:fiery_focus', [
        '【烈焰聚晶制作方式】',
        '需先阅读诡厄「作祟卷轴（Haunting Scroll）」，随后在诡厄「下界祭坛」摆齐材料并注入灵魂能量启动仪式制成；用于召唤铁魔法远古骑士仆从。'
    ])

    addGroupInfo([
        'goetyiron:deadking_core',
        'goetyiron:cryomancer_core',
        'goetyiron:pyromancer_core',
        'goetyiron:archevoker_core',
        'goetyiron:alchemist_core',
        'goetyiron:priest_core',
        'goetyiron:crimson_core',
        'goetyiron:fireboss_respawn'
    ], [
        '【诡厄铁魔法 · 巫师仆从魔力核心 / 返魂烬铃（无合成配方）】',
        '• 获取方式：你通过诡厄仪式转化或召唤的对应铁魔法巫师/首领仆从阵亡后，会自动掉落对应的魔力核心或返魂烬铃。',
        '• 复活方式：手持核心右键对应的基础生物（如死亡精华核心右键亡灵术士、冰术师核心右键冰术师、炎术师核心右键异教徒、炼金师核心右键猪灵、牧师核心右键村民等），即可立即复活该仆从。'
    ])

    addGroupInfo([
        'goetyhostility:cooled_magma_block',
        'goetyhostility:wildfire_statue',
        'goetyhostility:music_disc_wildfire',
        'goety:blazing_helm'
    ], [
        '【诡厄敌意 · 炽焰炼狱结构与野火战利品】',
        '• 野外探索：下界大型堡垒结构「炽焰炼狱（Raging Inferno）」可采集「冷却的岩浆块」并挑战首领「野火」。',
        '• 星穹秘境保底：在据点「秘境之门」通关 III–V 阶首领本「野火 · 炽焰炼狱」，于中央 Lootr 战利品箱保底领取烈焰头盔、4–8 个冷却的岩浆块与野火唱片。',
        '• 工业提纯：将「冷却的岩浆块」与灵质、烈焰粉投入机械动力加热搅拌盆（4×）或工业先锋化学溶解室（6×），可直接提纯出铁魔法「灰烬源质」。'
    ])

    addGroupInfo([
        'goety:unholy_blood',
        'goety:soul_ruby',
        'goety:void_echo',
        'goety:forbidden_fragment'
    ], [
        '【诡厄巫法四大首领核心掉落】',
        '除通过诡厄仪轨与遗迹挑战使徒、灾厄宰相、红石巨兽与末影守护者外，亦可在据点「秘境之门」挑战对应 III–V 阶首领征讨本，于中央 Lootr 战利品箱保底领取核心掉落与对应首领唱片。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 六、铁魔法 Iron's Spells + 灾变法术书 + 铁魔法遗物 Reliquified
    // ──────────────────────────────────────────────────────────────────
    addInfo('irons_spellbooks:arcane_essence', [
        '【奥术源质获取与跨脉联动】',
        '1. 原生途径：击杀铁魔法施法者、探索法师塔/地下墓穴宝箱，或在铁魔法「炼金坩埚」中溶解多余法术卷轴。',
        '2. 跨脉量产：灵灾「精魂祭坛」（紫水晶 + 青金石 + 奥术精魂 → 4×）、新生魔艺「灌注室」（魔源宝石 + 紫水晶 + 青金石 + 精制灵魂石 → 4×）、灾变「紫水晶祭坛」赐福魔源宝石，以及植魔「魔力池 + 召唤催化器」1→2 增殖。',
        '3. 命血转换：投入 1 级命血祭坛消耗 1000 LP 可凝为铁魔法「猩红精华瓶」。'
    ])

    addInfo('irons_spellbooks:cinder_essence', [
        '【灰烬源质获取与跨脉联动】',
        '1. 下界探索：探索铁魔法「远古城堡（Citadel）」宝箱与烈焰施法敌怪掉落。',
        '2. 灵灾精魂祭坛：4 烈焰粉 + 2 咒灰 + 8 狱火精魂直接灌注产出 2× 灰烬源质。',
        '3. 工业提纯：在机械动力加热搅拌盆（4×）或工业先锋化学溶解室（6×）投入「冷却的岩浆块（下界炽焰炼狱）+ 灵质 + 烈焰粉」直接产出灰烬源质。'
    ])

    addInfo('irons_spellbooks:blank_rune', [
        '【空白符文获取与跨脉雕符】',
        '1. 原生探索：翻找铁魔法法师塔、地下墓穴与秘术遗迹宝箱。',
        '2. 灵灾精魂祭坛直炼：4 污秽石 + 2 精制灵魂石 + 6 奥术精魂 + 4 大地精魂直接灌注产出 2× 空白符文。',
        '3. 灵灾符文工作台半价精雕：1 空白符文配 4 结晶珊瑚可直雕深渊符文，配 4 奥术齿轮直雕机械秘术符文，配莱特兰风暴核心/烈阳薄膜直雕 2× 雷电/神圣符文。'
    ])

    addInfo('irons_spellbooks:pyrium_ingot', [
        '【炽金锭获取方式】',
        '1. 下界探索铁魔法「远古城堡（Citadel）」金库宝箱概率开出，或通关星穹秘境 III–V 阶首领本「提洛斯回响 · 远古城堡」保底获得 1–2 枚。',
        '2. 奥瑞铸造炉冶炼：1× 下界合金锭 + 1× 灰烬源质直接熔铸出 2× 炽金锭（推荐主线批量制取方式）。',
        '关键用途：铁魔法顶级法杖锻造与终局「无尽催化剂」大汇流材料。'
    ])

    addGroupInfo([
        'irons_spellbooks:mithril_scrap',
        'irons_spellbooks:mithril_ingot'
    ], [
        '【秘银碎片与秘银锭获取方式】',
        '在深板岩层开采「秘银矿石」或探索铁魔法高阶遗迹获取秘银碎片；在「奥瑞铸造炉」内以 1 秘银碎片 + 1 奥术锭即可直接翻倍冶炼出 2× 秘银锭。'
    ])

    addInfo('irons_spellbooks:tarnished_helmet', [
        '【黯淡王冠获取方式】',
        '1. 星穹秘境保底：在据点「秘境之门」通关 III–V 阶首领本「死者之王 · 地下墓穴」，于中央 Lootr 战利品箱保底领取黯淡王冠、8–16 份奥术源质与死灵法书。',
        '2. 地下墓穴掉落：探索主世界地下结构「地下墓穴（Catacombs）」，击败其中的铁魔法「亡灵术士（Necromancer）」概率掉落。',
        '3. 诡厄死灵祭坛仪式：以铁头盔激活，周围摆齐 2 诅咒金属锭 + 2 灵质 + 2 奥术源质 + 2 骨头即可原生合成；是制作「黯淡聚晶」的关键材料。'
    ])

    addInfo('irons_spellbooks:frozen_bone', [
        '【冰封之骨获取方式】',
        '1. 遗迹探索：击败铁魔法冰霜系施法敌怪或开启冰霜遗迹、地下墓穴宝箱获得。',
        '2. 灵灾精魂祭坛直炼：4 骨头配 2 蓝冰（+ 6 碧水 + 4 邪恶精魂）产 2 枚；或配 2 莱特兰「坚冰」（+ 4 碧水 + 4 邪恶精魂）直接产出 4 枚。'
    ])

    addInfo('irons_spellbooks:dragonskin', [
        '【龙皮获取与三脉火盆秘术】',
        '除探索末地/高阶战利品外，可在诡厄「死灵火盆」投入龙息 + 疣猪皮 + 灵灾邪术精魂（1200 灵魂能量）直接炼成。'
    ])

    // ──────────────────────────────────────────────────────────────────
    // 七、莱特兰补充（L2Complements）全特殊战利品、神金与工具获取指南
    // ──────────────────────────────────────────────────────────────────
    addInfo('l2complements:cursed_droplet', [
        '【亡魂之泪获取与用途】',
        '1. 焚烧转化：将腐肉（1/15552）、灵魂沙/灵魂土（1/27648）、恶魂之泪（1/576）或下界之星（1/64）直接丢入岩浆或火焰焚烧有概率转化产出。',
        '2. 跨脉联动：投入诡厄「诅咒注入器」可直接炼成 2× 暗影精粹；亦是制作幻梦图腾、神金及高阶附魔的关键基底。'
    ])

    addInfo('l2complements:life_essence', [
        '【生命精华获取与用途】',
        '• 焚烧转化：将各类生熟肉类或鱼类（1/15552）或不死图腾（1/64）直接投入岩浆/火焰焚烧有概率析出。',
        '• 核心用途：用于合成「生命锭」（奥瑞铸造炉支持翻倍冶炼）、生命苹果/胡萝卜与幻梦图腾。'
    ])

    addInfo('l2complements:heirophant_green', [
        '【法皇之绿获取与用途】',
        '• 焚烧转化：将绿宝石（1/15552）或绿宝石块（1/1728）直接丢入岩浆/火焰焚烧有概率析出。',
        '• 核心用途：在锻造台搭配寒霜升级模板将「风雪法杖」升格为「凛冬权杖」，并用于法皇系强效附魔与强化。'
    ])

    addInfo('l2complements:soul_flame', [
        '【灵魂火种获取与跨脉联动】',
        '1. 特殊击杀掉落：击杀处于「魂火（Soul Burning）」状态下的恶魂掉落（可用「魂炎弹」或带魂炎效果的武器点燃恶魂后击杀）。',
        '2. 跨脉联动：投入诡厄「灵魂吸收器」可直接提供 80 点灵魂能量；亦用于永恒系装备与高阶锻造模板。'
    ])

    addInfo('l2complements:hard_ice', [
        '【告死寒霜获取与跨脉联动】',
        '1. 特殊击杀掉落：将溺尸困在细雪（Powder Snow）中令其被细雪冻死即可稳定掉落。',
        '2. 跨脉联动：在灵灾「精魂祭坛」配 4 根骨头与精魂直接灌注产出 4× 铁魔法「冰封之骨」；亦用于寒霜升级模板与风雪法杖。'
    ])

    addInfo('l2complements:storm_core', [
        '【烈空结晶获取与跨脉联动】',
        '1. 特殊击杀掉落：用爆炸伤害（TNT、末影水晶、爆炎弹或苦力怕爆炸等）炸死幻翼即可掉落。',
        '2. 跨脉联动：在灵灾「符文工作台」配 1 枚空白符文直接雕出 2× 铁魔法「雷电符文」；亦用于风暴法杖与空战装备。'
    ])

    addInfo('l2complements:sun_membrane', [
        '【逐日之翼获取与跨脉联动】',
        '1. 特殊击杀掉落：在世界建筑上限之上 200 格以上（主世界 y > 519）击杀正被阳光灼伤燃烧的幻翼掉落。',
        '2. 跨脉联动：在灵灾「符文工作台」配 1 枚空白符文直接雕出 2× 铁魔法「神圣符文」；亦可在锻造台将「狱火法杖」升格为「阳炎权杖」。'
    ])

    addInfo('l2complements:void_eye', [
        '【虚空之眼获取方式（高危注意）】',
        '• 特殊击杀掉落：在世界最低建筑高度以下 16 格（主世界 y < -80 或末地 y < -16）击杀已被激怒的末影人掉落。',
        '• 安全警告：身处虚空高度以下时持有虚空之眼会直接致死，请务必使用远程拾取、磁铁或先返回安全高度再回收！'
    ])

    addInfo('l2complements:guardian_eye', [
        '【守卫者之眼获取方式】',
        '• 特殊击杀掉落：用雷击（引雷三叉戟或雷系召唤闪电）击杀「远古守卫者」掉落。',
        '• 快捷技巧：可用「守卫者强化符文」直接右键普通守卫者将其转化为远古守卫者，无需满世界寻访海底神殿；是冶炼「海神锭」的核心材料。'
    ])

    addInfo('l2complements:force_field', [
        '【守护力场获取方式】',
        '• 特殊击杀掉落：用弹射物伤害（弓箭、弩箭或法术弹射物）完成对「凋灵」的最后一击掉落。',
        '• 实战提示：凋灵血量低于一半后免疫普通箭矢，可使用高伤单发狙击在半血前斩杀，或改用可穿透凋灵护盾的弹射物补刀。'
    ])

    addInfo('l2complements:blackstone_core', [
        '【黑石核心获取方式】',
        '• 特殊击杀掉落：击杀处于「禁锢（Incarceration）」状态下的「猪灵蛮兵」掉落（先朝其投掷「黑炎弹」施加禁锢再击杀）。',
        '• 快捷技巧：可用「猪灵强化符文」右键普通猪灵直接转化为猪灵蛮兵。'
    ])

    addInfo('l2complements:warden_bone_shard', [
        '【强化骨片获取方式】',
        '• 玩家亲自击杀「监守者（Warden）」掉落；用于冶炼「幽匿锭」（奥瑞铸造炉可翻倍）及合成远程音爆武器「音爆枪」。'
    ])

    addInfo('l2complements:resonant_feather', [
        '【共振之羽获取方式】',
        '• 让一只鸡承受监守者或「音爆枪」的音爆攻击并存活下来即可掉落。',
        '• 实战技巧：先向鸡投掷抗性提升或伤害吸收药水，再用音爆枪轻击即可稳定量产共振之羽。'
    ])

    addInfo('l2complements:explosion_shard', [
        '【破灭残片获取方式】',
        '• 玩家亲身承受单次至少 80 点的爆炸伤害并存活即可直接获得。',
        '• 实战技巧：穿戴高额护甲/爆炸保护/伤害吸收或开启护盾后近距离引爆末影水晶/高能爆炸物即可安全触发。'
    ])

    addGroupInfo([
        'l2complements:wind_capture_bottle',
        'l2complements:captured_wind'
    ], [
        '【捕风瓶与千风精华获取方式】',
        '• 合成「捕风瓶」放在背包或手中，当你在空中的移动速度超过 10 格/tick（200 格/秒）时，捕风瓶会自动转化为「千风精华」。',
        '• 触发建议：配合高推进鞘翅、烟花、钩爪或高速位移类奇物/权能在高空冲刺即可触发。'
    ])

    addInfo('l2complements:captured_shulker_bullet', [
        '【瓶中潜影弹获取方式】',
        '• 手持原版空玻璃瓶直接右键空中飞来的潜影贝导弹，即可将其装入瓶中获得；用于冶炼「潜影锭」与永恒系列升阶。'
    ])

    addInfo('l2complements:space_shard', [
        '【空间碎片获取说明】',
        '• 触发条件：在允许掉落的环境下，使用弓箭单次造成至少 16,384 点弹射物伤害获得（默认空间碎片属于极限彩蛋/创造级材料，不参与常规主线硬卡）。'
    ])

    addGroupInfo([
        'l2complements:guardian_rune',
        'l2complements:piglin_rune'
    ], [
        '【强化转化符文用法】',
        '• 守卫者强化符文：右键普通守卫者将其直接升格为「远古守卫者」（方便雷击刷取守卫者之眼）。',
        '• 猪灵强化符文：右键普通猪灵将其直接升格为「猪灵蛮兵」（方便黑炎弹禁锢刷取黑石核心）。'
    ])

    addGroupInfo([
        'l2complements:soul_fire_charge',
        'l2complements:black_fire_charge',
        'l2complements:strong_fire_charge'
    ], [
        '【莱特兰特殊火球用法（右键投掷）】',
        '• 魂炎弹：命中施加无视抗火的「魂火」灼烧（用于击杀恶魂掉落灵魂火种）。',
        '• 黑炎弹：命中施加「禁锢」定身效果（用于击杀猪灵蛮兵掉落黑石核心）。',
        '• 爆炎弹：命中引发 2 级破坏性爆炸（用于炸死幻翼掉落烈空结晶）。'
    ])

    addGroupInfo([
        'l2complements:totemic_gold_ingot',
        'l2complements:poseidite_ingot',
        'l2complements:shulkerate_ingot',
        'l2complements:sculkium_ingot',
        'l2complements:eternium_ingot'
    ], [
        '【莱特兰五大神金锭与奥瑞铸造炉翻倍产线】',
        '• 生命锭（回血/克制亡灵）、海神锭（水雨增幅/克制水生）、潜影锭（极高耐久/增距）、幽匿锭（消音/万用极速掘进）、永恒锭（永不损坏，需永恒升级模板在锻造台升格）。',
        '• 工业加速：前四种神金均可在「奥瑞铸造炉」配对应核心素材翻倍冶炼，省料高效；使用「材料替换锻造模版」可在锻造台保留附魔直接更换工具/护甲材质。'
    ])

    addInfo('l2complements:eternal_anvil', [
        '【永恒铁砧特性】',
        '所有修复、合书与重命名操作完全不消耗玩家经验等级，且产出装备不增加铁砧修复惩罚（永远不会出现「过于昂贵」）。'
    ])

    addInfo('l2complements:diffusion_wand', [
        '【结晶渗透法杖用法】',
        '手持右键已放置的钻石块、绿宝石块、青金石块、红石块或石英块，可将其扩散渗透到周围的石头/深板岩/下界岩内直接生成对应原矿（详见 JEI 结晶扩散分页）。'
    ])

    addGroupInfo([
        'l2complements:totem_of_dream',
        'l2complements:eternal_totem_of_dream',
        'l2complements:totem_of_the_sea',
        'l2complements:fragile_warp_stone',
        'l2complements:reinforced_warp_stone'
    ], [
        '【莱特兰图腾与传送石特性】',
        '• 幻梦图腾：免死回满血并立刻传回出生点（可挡虚空坠落），同时变为绑定事发坐标的「易碎的传送石」方便原路返回；「永恒幻梦图腾」可重复触发（冷却 120 秒）。',
        '• 海神图腾：支持堆叠，但仅在水中或雨天触发免死。',
        '• 坚固的传送石：右键记录坐标、再次右键传送（砂轮可清除坐标）。'
    ])

    addGroupInfo([
        'l2complements:sonic_shooter',
        'l2complements:hellfire_wand',
        'l2complements:winterstorm_wand',
        'l2complements:scepter_of_helios',
        'l2complements:scepter_of_boreas',
        'l2complements:eternal_upgrade_smithing_template',
        'l2complements:material_swap_smithing_template'
    ], [
        '【莱特兰法杖、音爆枪与锻造模板】',
        '• 音爆枪：长按右键蓄力发射穿透音爆（亦可用于击打带抗性的鸡获取共振之羽）。',
        '• 狱火法杖 → 阳炎权杖（焰升模板 + 逐日之翼）：蓄力扩张魔法火环；风雪法杖 → 凛冬权杖（霜升模板 + 法皇之绿）：推开敌怪并施加寒流。',
        '• 材料替换锻造模版：在锻造台将任意工具/护甲配对应金属块保留附魔直接换材；永恒升级模版配永恒锭将铁装升格为永不磨损的永恒装备。'
    ])

    addGroupInfo([
        'cataclysm:crystallized_coral',
        'cataclysm:crystallized_coral_fragments'
    ], [
        '【结晶珊瑚获取方式】',
        '前往灾变「沉没之城（Sunken City）」采集或击败深潜者系敌怪（亦可在星穹秘境「深渊亡魂之庭」与「利维坦 · 深渊汪洋」刷取）；8 份配空白符文可合成深渊符文。'
    ])

    addInfo('cataclysm:koboleton_bone', [
        '【骸龙骨获取方式】',
        '击败灾变诅咒金字塔中的狗头人（亦可在星穹秘境「赌徒兵策之庭」与「远古遗魂 · 诅咒金字塔」大量刷取）；可在奥瑞铸造炉配远古金属锭直出 2× 远古琥珀。'
    ])

    addInfo('irons_spellbooks:ruined_book', [
        '【破损古书获取与进阶用途】',
        '在地下墓穴、法师塔等铁魔法结构宝箱中获取；除用于合成法术书外，放入灾变「紫水晶祭坛」赐福可直接升华为「拉莱耶之书（深渊法术书）」。'
    ])

    addInfo('cataclysm_spellbooks:abyss_spell_book', [
        '【拉莱耶之书获取方式（紫水晶祭坛赐福）】',
        '无法在工作台合成：将铁魔法「破损古书（irons_spellbooks:ruined_book）」放入灾变「紫水晶祭坛（Altar of Amethyst）」进行赐福转化即可获得。'
    ])

    addInfo('cataclysm_spellbooks:blessed_crystallized_manuscript', [
        '【赐福结晶手稿获取方式（紫水晶祭坛赐福）】',
        '先探索灾变紫水晶蟹巢宝箱取得「结晶手稿」，再放入灾变「紫水晶祭坛」赐福转化而成。'
    ])

    addGroupInfo([
        'cataclysm_spellbooks:desert_spell_book',
        'cataclysm_spellbooks:hieroglyph_manuscript',
        'cataclysm_spellbooks:necklace_of_thoth'
    ], [
        '【远古遗魂专属法术掉落（无合成配方）】',
        '击败灾变沙漠金字塔首领「远古遗魂（Ancient Remnant）」额外战利品掉落（含据点秘境之门 III–V 阶首领征讨本「远古遗魂 · 诅咒金字塔」）。'
    ])

    addInfo('cataclysm_spellbooks:ancient_amber', [
        '【远古琥珀获取方式】',
        '1. 奥瑞铸造炉推荐路线：1× 远古金属锭 + 1× 骸龙骨直接熔铸出 2× 远古琥珀（无需销毁珍贵法术书）。',
        '2. 常规熔炼：将沙漠法术书、荒漠项链或生命十字章投入高炉烧炼转化。'
    ])

    addGroupInfo([
        'cataclysm_spellbooks:leviathans_blessing',
        'cataclysm_spellbooks:abyssal_manuscript'
    ], [
        '【利维坦专属法术掉落（无合成配方）】',
        '击败灾变沉没之城首领「利维坦（The Leviathan）」额外战利品掉落（含据点秘境之门 III–V 阶首领征讨本「利维坦 · 深渊汪洋」）。'
    ])

    addInfo('cataclysm_spellbooks:oracle_shulker_shell_script', [
        '【神谕潜影壳手稿获取方式（无合成配方）】',
        '击败灾变废墟堡垒首领「末影守卫（Ender Guardian）」额外战利品掉落（含星穹秘境 III–V 阶首领本）。'
    ])

    addInfo('cataclysm_spellbooks:encoded_print', [
        '【编码印记获取方式（无合成配方）】',
        '击败灾变灵魂锻炉首领「下界合金巨兽（Netherite Monstrosity）」额外战利品掉落（含星穹秘境 III–V 阶首领本）。'
    ])

    addInfo('cataclysm_spellbooks:burning_knowledge_fragment', [
        '【燃烧知识碎片获取方式（无合成配方）】',
        '击败烈焰竞技场的「焰魔狂战士」或「焰魔亡魂」掉落，集齐后可在工作台合成「燃烧手稿」。'
    ])

    addInfo('cataclysm_spellbooks:frozen_knowledge_fragment', [
        '【冰封知识碎片获取方式（无合成配方）】',
        '探索灾变「霜冻监狱（Frosted Prison）」结构宝箱开出，集齐后可在工作台合成「冰封石板」。'
    ])

    addInfo('cataclysm_spellbooks:strange_disc_fragment', [
        '【奇异唱片碎片获取方式（无合成配方）】',
        '击败古代工厂的「潜行者（The Prowler）」或「监视者（The Watcher）」掉落，用于合成「奇异唱片」与机械秘术「圆盘驱动器」。'
    ])

    addInfo('cataclysm_spellbooks:crystallized_manuscript', [
        '【结晶手稿获取方式（无合成配方）】',
        '探索灾变紫水晶蟹巢（Amethyst Nest）结构宝箱开出；放入「紫水晶祭坛」赐福可升阶为「赐福结晶手稿」。'
    ])

    addGroupInfo([
        'reliquified_irons_spells_and_spellbooks:bloody_voodoo_doll',
        'reliquified_irons_spells_and_spellbooks:cardiac_trap',
        'reliquified_irons_spells_and_spellbooks:cloak_of_the_bloody_feather',
        'reliquified_irons_spells_and_spellbooks:dimension_key',
        'reliquified_irons_spells_and_spellbooks:dragon_blood_vial',
        'reliquified_irons_spells_and_spellbooks:echo_glove',
        'reliquified_irons_spells_and_spellbooks:ender_bow',
        'reliquified_irons_spells_and_spellbooks:flask_of_the_red_mist',
        'reliquified_irons_spells_and_spellbooks:galaxy_devourer_diadem',
        'reliquified_irons_spells_and_spellbooks:hat_of_omniscience',
        'reliquified_irons_spells_and_spellbooks:immaterial_disperser',
        'reliquified_irons_spells_and_spellbooks:living_flesh',
        'reliquified_irons_spells_and_spellbooks:lunar_sextant',
        'reliquified_irons_spells_and_spellbooks:mask_of_hunger',
        'reliquified_irons_spells_and_spellbooks:mirror_of_transgression',
        'reliquified_irons_spells_and_spellbooks:pulsar_mantle',
        'reliquified_irons_spells_and_spellbooks:ring_of_blades',
        'reliquified_irons_spells_and_spellbooks:ring_of_elusiveness',
        'reliquified_irons_spells_and_spellbooks:sealed_claymore',
        'reliquified_irons_spells_and_spellbooks:sealed_rapier',
        'reliquified_irons_spells_and_spellbooks:sealed_sword',
        'reliquified_irons_spells_and_spellbooks:shadow_claws',
        'reliquified_irons_spells_and_spellbooks:sinner_crown',
        'reliquified_irons_spells_and_spellbooks:slicer'
    ], [
        '【铁魔法遗物 · 纯探索寻宝获取（无合成配方）】',
        '• 获取途径：属于 Relics 遗物体系，从世界各地遗迹宝箱、地牢战利品箱以及地下露营地「拟态宝箱（Mimic）」概率开出。',
        '• 养成方式：佩戴至对应 Curios 饰品槽后，触发遗物面板标明的专属经验来源即可积累经验升级词缀，并可在遗物界面消耗经验重铸更高星级。'
    ])
})
