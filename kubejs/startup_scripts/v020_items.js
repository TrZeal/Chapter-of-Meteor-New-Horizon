// ============================================================================
// CMNH v0.2.0 核心进展与航天方案 B 专属物品注册（零外部越级直出）
// ============================================================================

StartupEvents.registry('item', function (event) {
    // 一、2222 七阶汇流与魔导核心件
    event.create('quantum_circuit')
        .displayName('量子电路')
        .rarity('epic')
        .maxStackSize(64)
        .tooltip('§b高阶工业与终局核心共用的量子级运算电路')

    event.create('quantum_casing')
        .displayName('量子机壳')
        .rarity('epic')
        .maxStackSize(64)
        .tooltip('§d融合感应外壳、七阶核心、魔导印制件与高阶秘术结晶的重型量子机壳')

    event.create('arcane_printed_matrix')
        .displayName('魔导印制件')
        .rarity('rare')
        .maxStackSize(64)
        .tooltip('§b强化钻石水晶与液态经验共制的魔导印制基板，用于量子机壳与计算引擎增产')

    event.create('four_phase_stardust')
        .displayName('四相星砂')
        .rarity('epic')
        .maxStackSize(64)
        .tooltip('§d融合魔源、魔力、精魂与石英灵脉的四相结晶，用于高级计算引擎增产')

    // 二、航天方案 B「两次汇流」专属组件
    event.create('ribbed_aluminum_skin')
        .displayName('带筋蒙皮')
        .rarity('uncommon')
        .maxStackSize(64)
        .tooltip('§7经金属冲压机成型的航空带筋铝蒙皮，用于火箭发动机壳体')

    event.create('lunar_coordinates')
        .displayName('月球坐标')
        .rarity('uncommon')
        .maxStackSize(16)
        .tooltip('§b由深空监听站解码外星信号取得的月球轨道坐标')

    event.create('avionics_module')
        .displayName('航电组件')
        .rarity('rare')
        .maxStackSize(16)
        .tooltip('§b集成五阶核心、气动 PCB、双层电容与月球坐标的火箭航电总成')

    event.create('lunar_martian_star_chart')
        .displayName('月火星图')
        .rarity('rare')
        .maxStackSize(1)
        .tooltip('§e汇集月球与火星实测数据的可复用星图，置入深空监听站可批量刻制导航片')

    event.create('stellar_navigation_wafer')
        .displayName('星际导航片')
        .rarity('rare')
        .maxStackSize(64)
        .tooltip('§b深空监听站刻制的星际导航芯片，接入七阶机器核心汇流装配')

    event.create('thermal_engine_liner')
        .displayName('耐热发动机衬板')
        .rarity('rare')
        .maxStackSize(64)
        .tooltip('§6经电弧炉熔合耐热金属与钢材制成的抗高温发动机内衬')

    event.create('mercury_focusing_lens')
        .displayName('水星集光镜')
        .rarity('rare')
        .maxStackSize(1)
        .tooltip('§e以水星岩样标定的高聚光镜片，置入星帆织造厂可使单批工时降至 80 刻')

    event.create('proxima_star_chart')
        .displayName('比邻星图')
        .rarity('epic')
        .maxStackSize(1)
        .tooltip('§d汇集金星与霜原星数据的可复用星图，置入深空监听站可校准永恒无尽控制电路')

    event.create('calibrated_infinity_circuit')
        .displayName('校准永恒无尽控制电路')
        .rarity('epic')
        .maxStackSize(16)
        .tooltip('§d经比邻星图在深空监听站校准后的终局响应控制电路')

    // 三、11.3 四阶魔法力场护盾（火箭裂隙穿行核心组件）
    event.create('magic_field_shield_1')
        .displayName('星纱魔法力场护盾 I')
        .rarity('uncommon')
        .maxStackSize(16)
        .tooltip('§b适配 1 阶火箭总装，每次发射在基站消耗 100 魔源激活裂隙力场')

    event.create('magic_field_shield_2')
        .displayName('月织魔法力场护盾 II')
        .rarity('uncommon')
        .maxStackSize(16)
        .tooltip('§b适配 2 阶火箭总装，每次发射在基站消耗 1,800 魔源激活裂隙力场')

    event.create('magic_field_shield_3')
        .displayName('赤曜魔法力场护盾 III')
        .rarity('rare')
        .maxStackSize(16)
        .tooltip('§6适配 3 阶火箭总装，每次发射在基站消耗 4,800 魔源激活裂隙力场')

    event.create('magic_field_shield_4')
        .displayName('霜冕魔法力场护盾 IV')
        .rarity('epic')
        .maxStackSize(16)
        .tooltip('§d适配 4 阶火箭总装，每次发射在基站消耗 16,000 魔源激活裂隙力场')
})
