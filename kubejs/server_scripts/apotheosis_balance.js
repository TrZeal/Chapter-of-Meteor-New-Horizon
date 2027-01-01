// ============================================================================
// Apotheosis (神化) 平衡与词缀/宝石管控 —— 纯 KubeJS 服务端虚拟数据包实现
// ----------------------------------------------------------------------------
// 特点：
// 1. 不依赖存档内 world/datapacks/，直接随 kubejs/server_scripts/ 在单人与独立
//    服务端自动生效，并支持 /reload 热重载；
// 2. Placebo DynamicRegistry 会在玩家进服与 /reload 时自动将服务端词缀/宝石定义
//    同步至全部客户端，无需客户端额外放数据包；
// 3. 调整内容：
//    - 禁用胸甲创造飞行词缀 (apotheosis:armor/attribute/unbound)
//    - 下调当前生命百分比伤害 (giant_slaying) 与残血斩杀阈值 (executing)
//    - 下调战利品大爆发连滚次数 (festive) 与弓抢夺词缀等级 (ranged/prosperous)
//    - 将战神宝石 (core/warlord) 与护卫宝石 (core/guardian) 设为单件装备唯一 (unique: true)
// ============================================================================

ServerEvents.generateData('last', event => {
    // 1. 彻底禁用胸甲神话词缀「不受约束 / 伊卡洛斯」（neoforge:creative_flight）
    //    保留博士阶「权能卡·翔空」作为终局永久创造飞核心。
    event.json('apotheosis:affixes/armor/attribute/unbound', {
        'neoforge:conditions': [
            { type: 'neoforge:false' }
        ]
    });

    // 2A. 下压近战词缀「屠巨 / 巨人打击」（当前生命值百分比伤害）
    //     原版：史诗 10%-20% / 神话 10%-25% -> 调整为：史诗 2%-4% / 神话 3%-6%
    event.json('apotheosis:affixes/melee/attribute/giant_slaying', {
        type: 'apotheosis:attribute',
        attribute: 'apothic_attributes:current_hp_damage',
        categories: ['apotheosis:melee_weapon'],
        definition: {
            affix_type: 'stat',
            exclusive_set: [],
            weights: {
                pinnacle: {
                    quality: 0.75,
                    weight: 15
                }
            }
        },
        operation: 'add_value',
        values: {
            'apotheosis:epic': {
                min: 0.02,
                max: 0.04
            },
            'apotheosis:mythic': {
                min: 0.03,
                max: 0.06
            }
        }
    });

    // 2B. 下压近战词缀「行刑 / 刽子手」（低于血线直接处决）
    //     原版：史诗 10%-20% / 神话 15%-25% -> 调整为：史诗 5%-8% / 神话 6%-10%
    event.json('apotheosis:affixes/melee/executing', {
        type: 'apotheosis:executing',
        categories: ['apotheosis:melee_weapon', 'apotheosis:trident'],
        definition: {
            affix_type: 'ability',
            exclusive_set: [],
            weights: {
                quality: 0.1,
                weight: 25
            }
        },
        values: {
            'apotheosis:epic': {
                min: 0.05,
                max: 0.08
            },
            'apotheosis:mythic': {
                min: 0.06,
                max: 0.10
            }
        }
    });

    // 3A. 下调近战词缀「节庆 / 派对」（战利品表连滚爆发）
    //     原版：20 倍连滚 -> 调整为：史诗 3 倍 / 神话 4 倍
    event.json('apotheosis:affixes/melee/festive', {
        type: 'apotheosis:festive',
        categories: ['apotheosis:melee_weapon', 'apotheosis:trident'],
        definition: {
            affix_type: 'basic_effect',
            exclusive_set: [],
            weights: {
                quality: 0.1,
                weight: 25
            }
        },
        values: {
            'apotheosis:epic': {
                chance: {
                    min: 0.02,
                    max: 0.04,
                    step: 0.005
                },
                rolls: 3
            },
            'apotheosis:mythic': {
                chance: {
                    min: 0.03,
                    max: 0.05,
                    step: 0.005
                },
                rolls: 4
            }
        }
    });

    // 3B. 下压弓词缀「繁荣 / 寻宝者」（附带抢夺等级）
    //     原版：史诗 6-8 / 神话 8-10 -> 调整为：史诗 2-3 / 神话 3-4
    event.json('apotheosis:affixes/ranged/enchantment/prosperous', {
        type: 'apotheosis:enchantment',
        categories: ['apotheosis:bow'],
        definition: {
            affix_type: 'ability',
            exclusive_set: [],
            weights: {
                quality: 0.1,
                weight: 25
            }
        },
        enchantment: 'minecraft:looting',
        values: {
            'apotheosis:epic': {
                min: 2.0,
                max: 3.0,
                step: 0.5
            },
            'apotheosis:mythic': {
                min: 3.0,
                max: 4.0,
                step: 0.5
            }
        }
    });

    // 4A. 战神宝石（暴伤/生命/总攻/力量）：设为单件装备唯一 (unique: true)
    //     防止多孔武器无脑插 3-4 颗叠加 210%-280% 暴伤。
    event.json('apotheosis:gems/core/warlord', {
        type: 'apotheosis:gem',
        unique: true,
        weights: {
            quality: 0.1,
            weight: 100
        },
        bonuses: [
            {
                type: 'apotheosis:attribute',
                attribute: 'apothic_attributes:crit_damage',
                gem_class: {
                    key: 'weapons',
                    types: ['apotheosis:melee_weapon', 'apotheosis:bow']
                },
                operation: 'add_multiplied_base',
                values: {
                    cracked: 0.1,
                    chipped: 0.2,
                    flawed: 0.35,
                    normal: 0.45,
                    flawless: 0.55,
                    perfect: 0.7
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'minecraft:generic.max_health',
                gem_class: 'apotheosis:chestplate',
                operation: 'add_multiplied_base',
                values: {
                    cracked: 0.05,
                    chipped: 0.1,
                    flawed: 0.15,
                    normal: 0.2,
                    flawless: 0.25,
                    perfect: 0.35
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'minecraft:generic.attack_damage',
                gem_class: 'apotheosis:helmet',
                operation: 'add_multiplied_total',
                values: {
                    cracked: 0.05,
                    chipped: 0.1,
                    flawed: 0.125,
                    normal: 0.15,
                    flawless: 0.175,
                    perfect: 0.225
                }
            },
            {
                type: 'apotheosis:mob_effect',
                gem_class: 'apotheosis:trident',
                mob_effect: 'minecraft:strength',
                stack_on_reapply: true,
                stacking_limit: 5,
                target: 'arrow_self',
                values: {
                    flawless: {
                        duration: 200,
                        amplifier: 0,
                        cooldown: 40
                    },
                    perfect: {
                        duration: 200,
                        amplifier: 1,
                        cooldown: 40
                    }
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'goety:spell_potency',
                gem_class: {
                    key: 'dark_wand',
                    types: ['goety_apotheosis:dark_wand']
                },
                operation: 'add_value',
                values: {
                    cracked: 0.25,
                    chipped: 1,
                    flawed: 2,
                    normal: 3,
                    flawless: 4,
                    perfect: 5
                }
            }
        ]
    });

    // 4B. 护卫宝石（护甲/轻武器 30% 吸血）：设为单件装备唯一 (unique: true)
    //     防止多孔武器无脑叠出 60%-120% 吸血站撸无敌。
    event.json('apotheosis:gems/core/guardian', {
        type: 'apotheosis:gem',
        unique: true,
        weights: {
            quality: 0.1,
            weight: 100
        },
        bonuses: [
            {
                type: 'apotheosis:attribute',
                attribute: 'minecraft:generic.armor',
                gem_class: {
                    key: 'core_armor',
                    types: ['apotheosis:chestplate', 'apotheosis:leggings']
                },
                operation: 'add_value',
                values: {
                    cracked: 0.5,
                    chipped: 1.0,
                    flawed: 2.5,
                    normal: 4.0,
                    flawless: 6.0,
                    perfect: 8.0
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'apothic_attributes:life_steal',
                gem_class: {
                    key: 'light_weapon',
                    types: ['apotheosis:melee_weapon', 'apotheosis:trident']
                },
                operation: 'add_value',
                values: {
                    cracked: 0.05,
                    chipped: 0.1,
                    flawed: 0.15,
                    normal: 0.2,
                    flawless: 0.25,
                    perfect: 0.3
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'minecraft:generic.armor',
                gem_class: 'apotheosis:shield',
                operation: 'add_multiplied_total',
                values: {
                    cracked: 0.05,
                    chipped: 0.1,
                    flawed: 0.2,
                    normal: 0.25,
                    flawless: 0.3,
                    perfect: 0.45
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'goety:spell_duration',
                gem_class: {
                    key: 'dark_wand',
                    types: ['goety_apotheosis:dark_wand']
                },
                operation: 'add_value',
                values: {
                    cracked: 1,
                    chipped: 2,
                    flawed: 3,
                    normal: 4,
                    flawless: 5,
                    perfect: 6
                }
            }
        ]
    });

    // 5. 修复 Goety 3.2.4 覆写 apotheosis:gems/the_nether/inferno 漏掉条件导致的启动报错：
    //    原文件引用未安装的 apothic_enchanting:berserkers_fury 导致整颗「炽狱宝石」解析失败。
    //    此处保留炽狱宝石全部原版数值，仅将胸甲附魔替换为原版火焰保护 (minecraft:fire_protection)。
    event.json('apotheosis:gems/the_nether/inferno', {
        type: 'apotheosis:gem',
        constraints: {
            dimensions: ['minecraft:the_nether']
        },
        min_purity: 'flawed',
        unique: true,
        weights: {
            ascent: { quality: 2.0, weight: 50 },
            summit: { quality: 2.0, weight: 50 },
            pinnacle: { quality: 2.0, weight: 50 }
        },
        bonuses: [
            {
                type: 'apotheosis:mob_effect',
                gem_class: {
                    key: 'light_weapon',
                    types: ['apotheosis:melee_weapon', 'apotheosis:trident']
                },
                mob_effect: 'apothic_attributes:detonation',
                target: 'attack_target',
                values: {
                    flawless: { duration: 80, amplifier: 0, cooldown: 1200 },
                    perfect: { duration: 80, amplifier: 1, cooldown: 1200 }
                }
            },
            {
                type: 'apotheosis:enchantment',
                enchantment: 'minecraft:fire_protection',
                gem_class: 'apotheosis:chestplate',
                values: {
                    flawed: 1,
                    normal: 1,
                    flawless: 2,
                    perfect: 2
                }
            },
            {
                type: 'apotheosis:enchantment',
                enchantment: 'minecraft:efficiency',
                gem_class: 'apotheosis:breaker',
                values: {
                    flawed: 1,
                    normal: 2,
                    flawless: 3,
                    perfect: 4
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'apothic_attributes:fire_damage',
                gem_class: 'apotheosis:helmet',
                operation: 'add_multiplied_total',
                values: {
                    flawed: 0.5,
                    normal: 0.625,
                    flawless: 0.75,
                    perfect: 0.9
                }
            },
            {
                type: 'apotheosis:attribute',
                attribute: 'goety:nether_potency',
                gem_class: {
                    key: 'dark_wand',
                    types: ['goety_apotheosis:dark_wand']
                },
                operation: 'add_value',
                values: {
                    cracked: 0.25,
                    chipped: 1,
                    flawed: 2,
                    normal: 3,
                    flawless: 4,
                    perfect: 5
                }
            }
        ]
    });
});
