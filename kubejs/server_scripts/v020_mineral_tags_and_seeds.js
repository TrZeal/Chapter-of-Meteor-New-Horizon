// ============================================================================
// CMNH v0.2.0 新增模组基础矿物全量矿辞打通 + 13 种神秘农业新精华合成配方
//   - 物品标签 (ServerEvents.tags('item')) 与方块标签 (ServerEvents.tags('block')) 双同步
//   - 只增不删，绝不破坏既有四钢 #c:ingots/steel 互通逻辑
//   - 严守 Mekanism 核聚变隔离：绝不将 tfmg:crushed_raw_lithium 混入 #c:dusts/lithium
//   - 补齐 13 种 MysticalCustomization 新增矿产精华的工作台产物合成配方（支持 /reload）
// ============================================================================

(function () {
    var $ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var $BuiltInRegistries = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')

    // ── 方块与物品双标签同步表（所有矿石与存储块同时写入 item 与 block 标签）──
    var DUAL_ORE_AND_BLOCK_TAGS = [
        // 1. 焦煤块
        ['tfmg:coal_coke_block', ['c:storage_blocks', 'c:storage_blocks/coal_coke']],
        ['immersiveengineering:coke', ['c:storage_blocks', 'c:storage_blocks/coal_coke']],

        // 5. 黑石英矿与黑石英块
        ['actuallyadditions:black_quartz_ore', ['c:ores', 'c:ores/black_quartz']],
        ['actuallyadditions:black_quartz_block', ['c:storage_blocks', 'c:storage_blocks/black_quartz']],

        // 6. Ad Astra 11 种行星原版矿石
        ['ad_astra:glacio_coal_ore', ['c:ores', 'c:ores/coal']],
        ['ad_astra:venus_coal_ore', ['c:ores', 'c:ores/coal']],
        ['ad_astra:glacio_copper_ore', ['c:ores', 'c:ores/copper']],
        ['ad_astra:glacio_iron_ore', ['c:ores', 'c:ores/iron']],
        ['ad_astra:mars_iron_ore', ['c:ores', 'c:ores/iron']],
        ['ad_astra:mercury_iron_ore', ['c:ores', 'c:ores/iron']],
        ['ad_astra:moon_iron_ore', ['c:ores', 'c:ores/iron']],
        ['ad_astra:glacio_lapis_ore', ['c:ores', 'c:ores/lapis']],
        ['ad_astra:mars_diamond_ore', ['c:ores', 'c:ores/diamond']],
        ['ad_astra:venus_diamond_ore', ['c:ores', 'c:ores/diamond']],
        ['ad_astra:venus_gold_ore', ['c:ores', 'c:ores/gold']],

        // 6. Ad Astra 专属行星矿石与存储块
        ['ad_astra:moon_desh_ore', ['c:ores', 'c:ores/desh']],
        ['ad_astra:deepslate_desh_ore', ['c:ores', 'c:ores/desh']],
        ['ad_astra:mars_ostrum_ore', ['c:ores', 'c:ores/ostrum']],
        ['ad_astra:deepslate_ostrum_ore', ['c:ores', 'c:ores/ostrum']],
        ['ad_astra:venus_calorite_ore', ['c:ores', 'c:ores/calorite']],
        ['ad_astra:deepslate_calorite_ore', ['c:ores', 'c:ores/calorite']],
        ['ad_astra:moon_ice_shard_ore', ['c:ores', 'c:ores/ice_shard']],
        ['ad_astra:mars_ice_shard_ore', ['c:ores', 'c:ores/ice_shard']],
        ['ad_astra:glacio_ice_shard_ore', ['c:ores', 'c:ores/ice_shard']],
        ['ad_astra:deepslate_ice_shard_ore', ['c:ores', 'c:ores/ice_shard']],
        ['ad_astra:moon_cheese_ore', ['c:ores', 'c:ores/cheese']],
        ['ad_astra:etrium_block', ['c:storage_blocks', 'c:storage_blocks/etrium']],
        ['ad_astra:desh_block', ['c:storage_blocks', 'c:storage_blocks/desh']],
        ['ad_astra:raw_desh_block', ['c:storage_blocks', 'c:storage_blocks/raw_desh']],
        ['ad_astra:ostrum_block', ['c:storage_blocks', 'c:storage_blocks/ostrum']],
        ['ad_astra:raw_ostrum_block', ['c:storage_blocks', 'c:storage_blocks/raw_ostrum']],
        ['ad_astra:calorite_block', ['c:storage_blocks', 'c:storage_blocks/calorite']],
        ['ad_astra:raw_calorite_block', ['c:storage_blocks', 'c:storage_blocks/raw_calorite']],
        ['ad_astra:steel_block', ['c:storage_blocks', 'c:storage_blocks/steel']],

        // 7. Embers 余烬矿石与存储块
        ['embers:lead_ore', ['c:ores', 'c:ores/lead']],
        ['embers:deepslate_lead_ore', ['c:ores', 'c:ores/lead']],
        ['embers:silver_ore', ['c:ores', 'c:ores/silver']],
        ['embers:deepslate_silver_ore', ['c:ores', 'c:ores/silver']],
        ['embers:lead_block', ['c:storage_blocks', 'c:storage_blocks/lead']],
        ['embers:raw_lead_block', ['c:storage_blocks', 'c:storage_blocks/raw_lead']],
        ['embers:silver_block', ['c:storage_blocks', 'c:storage_blocks/silver']],
        ['embers:raw_silver_block', ['c:storage_blocks', 'c:storage_blocks/raw_silver']],
        ['embers:dawnstone_block', ['c:storage_blocks', 'c:storage_blocks/dawnstone']],
        ['embers:mithril_block', ['c:storage_blocks', 'c:storage_blocks/mithril']],

        // 7. Immersive Engineering 矿石与存储块
        ['immersiveengineering:ore_aluminum', ['c:ores', 'c:ores/aluminum']],
        ['immersiveengineering:deepslate_ore_aluminum', ['c:ores', 'c:ores/aluminum']],
        ['immersiveengineering:ore_lead', ['c:ores', 'c:ores/lead']],
        ['immersiveengineering:deepslate_ore_lead', ['c:ores', 'c:ores/lead']],
        ['immersiveengineering:ore_nickel', ['c:ores', 'c:ores/nickel']],
        ['immersiveengineering:deepslate_ore_nickel', ['c:ores', 'c:ores/nickel']],
        ['immersiveengineering:ore_silver', ['c:ores', 'c:ores/silver']],
        ['immersiveengineering:deepslate_ore_silver', ['c:ores', 'c:ores/silver']],
        ['immersiveengineering:ore_uranium', ['c:ores', 'c:ores/uranium']],
        ['immersiveengineering:deepslate_ore_uranium', ['c:ores', 'c:ores/uranium']],
        ['immersiveengineering:storage_aluminum', ['c:storage_blocks', 'c:storage_blocks/aluminum']],
        ['immersiveengineering:storage_lead', ['c:storage_blocks', 'c:storage_blocks/lead']],
        ['immersiveengineering:storage_nickel', ['c:storage_blocks', 'c:storage_blocks/nickel']],
        ['immersiveengineering:storage_silver', ['c:storage_blocks', 'c:storage_blocks/silver']],
        ['immersiveengineering:storage_uranium', ['c:storage_blocks', 'c:storage_blocks/uranium']],
        ['immersiveengineering:storage_steel', ['c:storage_blocks', 'c:storage_blocks/steel']],
        ['immersiveengineering:storage_electrum', ['c:storage_blocks', 'c:storage_blocks/electrum']],
        ['immersiveengineering:storage_constantan', ['c:storage_blocks', 'c:storage_blocks/constantan']],
        ['immersiveengineering:raw_block_aluminum', ['c:storage_blocks', 'c:storage_blocks/raw_aluminum']],
        ['immersiveengineering:raw_block_lead', ['c:storage_blocks', 'c:storage_blocks/raw_lead']],
        ['immersiveengineering:raw_block_nickel', ['c:storage_blocks', 'c:storage_blocks/raw_nickel']],
        ['immersiveengineering:raw_block_silver', ['c:storage_blocks', 'c:storage_blocks/raw_silver']],
        ['immersiveengineering:raw_block_uranium', ['c:storage_blocks', 'c:storage_blocks/raw_uranium']],

        // 7. TFMG 特色矿石与存储块（天然硫磺矿、铝土矿、方铅矿、锂/铸铁/铅/镍/铝块）
        ['tfmg:bauxite', ['c:ores', 'c:ores/bauxite']],
        ['tfmg:galena', ['c:ores', 'c:ores/galena']],
        ['tfmg:sulfur', ['c:ores', 'c:ores/sulfur']],
        ['tfmg:lithium_ore', ['c:ores', 'c:ores/lithium']],
        ['tfmg:deepslate_lithium_ore', ['c:ores', 'c:ores/lithium']],
        ['tfmg:lead_ore', ['c:ores', 'c:ores/lead']],
        ['tfmg:deepslate_lead_ore', ['c:ores', 'c:ores/lead']],
        ['tfmg:nickel_ore', ['c:ores', 'c:ores/nickel']],
        ['tfmg:deepslate_nickel_ore', ['c:ores', 'c:ores/nickel']],
        ['tfmg:lithium_block', ['c:storage_blocks', 'c:storage_blocks/lithium']],
        ['tfmg:raw_lithium_block', ['c:storage_blocks', 'c:storage_blocks/raw_lithium']],
        ['tfmg:cast_iron_block', ['c:storage_blocks', 'c:storage_blocks/cast_iron']],
        ['tfmg:aluminum_block', ['c:storage_blocks', 'c:storage_blocks/aluminum']],
        ['tfmg:lead_block', ['c:storage_blocks', 'c:storage_blocks/lead']],
        ['tfmg:raw_lead_block', ['c:storage_blocks', 'c:storage_blocks/raw_lead']],
        ['tfmg:nickel_block', ['c:storage_blocks', 'c:storage_blocks/nickel']],
        ['tfmg:raw_nickel_block', ['c:storage_blocks', 'c:storage_blocks/raw_nickel']]
    ]

    // ── 纯物品标签同步表（锭 / 粒 / 板 / 杆 / 宝石 / 粉 / 塑料 / 橡胶 / 焦煤 / 硅 / 矿渣）──
    var ITEM_ONLY_TAGS = [
        // 1. 焦煤
        ['tfmg:coal_coke', ['c:coal_coke', 'c:gems/coal_coke', 'minecraft:coals']],
        ['immersiveengineering:coal_coke', ['c:coal_coke', 'c:gems/coal_coke']],
        ['tfmg:coal_coke_dust', ['c:dusts', 'c:dusts/coal_coke']],

        // 2. 塑料 & 橡胶（保留 tfmg:plastic_sheet 原有 #c:ingots/plastic 不删）
        ['industrialforegoing:plastic', ['c:plastics', 'c:plates/plastic']],
        ['tfmg:plastic_sheet', ['c:plastics', 'c:plates/plastic']],
        ['pneumaticcraft:plastic', ['c:plastics', 'c:plates/plastic']],
        ['oritech:plastic_sheet', ['c:plastics', 'c:plates/plastic']],
        ['industrialforegoing:dryrubber', ['c:rubbers', 'c:rubber', 'c:ingots/rubber']],
        ['tfmg:rubber_sheet', ['c:rubbers', 'c:rubber', 'c:ingots/rubber']],

        // 3. 硅
        ['tfmg:silicon_ingot', ['c:silicon', 'c:ingots', 'c:ingots/silicon']],
        ['ae2:silicon', ['c:silicon']],
        ['enderio:silicon', ['c:silicon']],

        // 4. 矿渣 & 硝石
        ['tfmg:slag', ['c:slag']],
        ['immersiveengineering:slag', ['c:slag']],
        ['tfmg:nitrate_dust', ['c:dusts', 'c:dusts/saltpeter', 'c:dusts/niter', 'c:dusts/nitrate']],
        ['immersiveengineering:dust_saltpeter', ['c:dusts', 'c:dusts/saltpeter', 'c:dusts/niter', 'c:dusts/nitrate']],

        // 5. 石英粉 & 黑石英
        ['actuallyadditions:dust_quartz', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['actuallyadditions:dust_quartz_black', ['c:dusts', 'c:dusts/black_quartz']],
        ['enderio:powdered_quartz', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['mekanism:dust_quartz', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['neovitae:quartz_dust', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['oritech:quartz_dust', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['ae2:nether_quartz_dust', ['c:dusts', 'c:dusts/quartz', 'c:dusts/nether_quartz']],
        ['actuallyadditions:black_quartz', ['c:gems', 'c:gems/black_quartz']],

        // 6. Ad Astra 寒冰碎片、艾特里姆全套与戴斯/紫金/炽热金属/钢顶层补齐
        ['ad_astra:ice_shard', ['c:gems', 'c:gems/ice_shard']],
        ['ad_astra:etrium_ingot', ['c:ingots', 'c:ingots/etrium']],
        ['ad_astra:etrium_nugget', ['c:nuggets', 'c:nuggets/etrium']],
        ['ad_astra:etrium_plate', ['c:plates', 'c:plates/etrium']],
        ['ad_astra:etrium_rod', ['c:rods', 'c:rods/etrium']],
        ['ad_astra:desh_ingot', ['c:ingots', 'c:ingots/desh']],
        ['ad_astra:raw_desh', ['c:raw_materials', 'c:raw_materials/desh']],
        ['ad_astra:desh_nugget', ['c:nuggets', 'c:nuggets/desh']],
        ['ad_astra:desh_plate', ['c:plates', 'c:plates/desh']],
        ['ad_astra:ostrum_ingot', ['c:ingots', 'c:ingots/ostrum']],
        ['ad_astra:raw_ostrum', ['c:raw_materials', 'c:raw_materials/ostrum']],
        ['ad_astra:ostrum_nugget', ['c:nuggets', 'c:nuggets/ostrum']],
        ['ad_astra:ostrum_plate', ['c:plates', 'c:plates/ostrum']],
        ['ad_astra:calorite_ingot', ['c:ingots', 'c:ingots/calorite']],
        ['ad_astra:raw_calorite', ['c:raw_materials', 'c:raw_materials/calorite']],
        ['ad_astra:calorite_nugget', ['c:nuggets', 'c:nuggets/calorite']],
        ['ad_astra:calorite_plate', ['c:plates', 'c:plates/calorite']],
        // 仅补顶层 c:ingots，不动既有四钢 #c:ingots/steel 互通逻辑
        ['ad_astra:steel_ingot', ['c:ingots']],
        ['ad_astra:steel_nugget', ['c:nuggets', 'c:nuggets/steel']],
        ['ad_astra:steel_plate', ['c:plates', 'c:plates/steel']],
        ['ad_astra:steel_rod', ['c:rods', 'c:rods/steel']],

        // 7. Embers 余烬矿物
        ['embers:ember_shard', ['c:gems', 'c:gems/ember']],
        ['embers:ember_crystal', ['c:gems', 'c:gems/ember_crystal']],
        ['embers:ember_grit', ['c:dusts', 'c:dusts/ember']],
        ['embers:raw_lead', ['c:raw_materials', 'c:raw_materials/lead']],
        ['embers:raw_silver', ['c:raw_materials', 'c:raw_materials/silver']],
        ['embers:lead_ingot', ['c:ingots', 'c:ingots/lead']],
        ['embers:lead_nugget', ['c:nuggets', 'c:nuggets/lead']],
        ['embers:lead_plate', ['c:plates', 'c:plates/lead']],
        ['embers:silver_ingot', ['c:ingots', 'c:ingots/silver']],
        ['embers:silver_nugget', ['c:nuggets', 'c:nuggets/silver']],
        ['embers:silver_plate', ['c:plates', 'c:plates/silver']],
        ['embers:dawnstone_ingot', ['c:ingots', 'c:ingots/dawnstone']],
        ['embers:dawnstone_nugget', ['c:nuggets', 'c:nuggets/dawnstone']],
        ['embers:dawnstone_plate', ['c:plates', 'c:plates/dawnstone']],
        ['embers:mithril_ingot', ['c:ingots', 'c:ingots/mithril']],
        ['embers:mithril_nugget', ['c:nuggets', 'c:nuggets/mithril']],
        ['embers:mithril_plate', ['c:plates', 'c:plates/mithril']],

        // 7. Immersive Engineering 原矿/锭/粒/板/粉
        ['immersiveengineering:raw_aluminum', ['c:raw_materials', 'c:raw_materials/aluminum']],
        ['immersiveengineering:raw_lead', ['c:raw_materials', 'c:raw_materials/lead']],
        ['immersiveengineering:raw_nickel', ['c:raw_materials', 'c:raw_materials/nickel']],
        ['immersiveengineering:raw_silver', ['c:raw_materials', 'c:raw_materials/silver']],
        ['immersiveengineering:raw_uranium', ['c:raw_materials', 'c:raw_materials/uranium']],
        ['immersiveengineering:ingot_aluminum', ['c:ingots', 'c:ingots/aluminum']],
        ['immersiveengineering:ingot_lead', ['c:ingots', 'c:ingots/lead']],
        ['immersiveengineering:ingot_nickel', ['c:ingots', 'c:ingots/nickel']],
        ['immersiveengineering:ingot_silver', ['c:ingots', 'c:ingots/silver']],
        ['immersiveengineering:ingot_uranium', ['c:ingots', 'c:ingots/uranium']],
        ['immersiveengineering:ingot_steel', ['c:ingots']],
        ['immersiveengineering:ingot_electrum', ['c:ingots', 'c:ingots/electrum']],
        ['immersiveengineering:ingot_constantan', ['c:ingots', 'c:ingots/constantan']],
        ['immersiveengineering:ingot_hop_graphite', ['c:ingots', 'c:ingots/hop_graphite']],
        ['immersiveengineering:nugget_aluminum', ['c:nuggets', 'c:nuggets/aluminum']],
        ['immersiveengineering:nugget_lead', ['c:nuggets', 'c:nuggets/lead']],
        ['immersiveengineering:nugget_nickel', ['c:nuggets', 'c:nuggets/nickel']],
        ['immersiveengineering:nugget_silver', ['c:nuggets', 'c:nuggets/silver']],
        ['immersiveengineering:nugget_uranium', ['c:nuggets', 'c:nuggets/uranium']],
        ['immersiveengineering:nugget_steel', ['c:nuggets', 'c:nuggets/steel']],
        ['immersiveengineering:nugget_electrum', ['c:nuggets', 'c:nuggets/electrum']],
        ['immersiveengineering:nugget_constantan', ['c:nuggets', 'c:nuggets/constantan']],
        ['immersiveengineering:plate_aluminum', ['c:plates', 'c:plates/aluminum']],
        ['immersiveengineering:plate_lead', ['c:plates', 'c:plates/lead']],
        ['immersiveengineering:plate_nickel', ['c:plates', 'c:plates/nickel']],
        ['immersiveengineering:plate_silver', ['c:plates', 'c:plates/silver']],
        ['immersiveengineering:plate_uranium', ['c:plates', 'c:plates/uranium']],
        ['immersiveengineering:plate_steel', ['c:plates', 'c:plates/steel']],
        ['immersiveengineering:plate_electrum', ['c:plates', 'c:plates/electrum']],
        ['immersiveengineering:plate_constantan', ['c:plates', 'c:plates/constantan']],
        ['immersiveengineering:plate_hop_graphite', ['c:plates', 'c:plates/hop_graphite']],
        ['immersiveengineering:dust_aluminum', ['c:dusts', 'c:dusts/aluminum']],
        ['immersiveengineering:dust_lead', ['c:dusts', 'c:dusts/lead']],
        ['immersiveengineering:dust_nickel', ['c:dusts', 'c:dusts/nickel']],
        ['immersiveengineering:dust_silver', ['c:dusts', 'c:dusts/silver']],
        ['immersiveengineering:dust_uranium', ['c:dusts', 'c:dusts/uranium']],
        ['immersiveengineering:dust_steel', ['c:dusts', 'c:dusts/steel']],
        ['immersiveengineering:dust_electrum', ['c:dusts', 'c:dusts/electrum']],
        ['immersiveengineering:dust_constantan', ['c:dusts', 'c:dusts/constantan']],
        ['immersiveengineering:dust_hop_graphite', ['c:dusts', 'c:dusts/hop_graphite']],
        ['immersiveengineering:dust_coke', ['c:dusts', 'c:dusts/coal_coke']],

        // 7. TFMG 特色粉末、锂（绝不混入 c:dusts/lithium）与金属/硫磺粉
        ['tfmg:bauxite_powder', ['c:dusts', 'c:dusts/bauxite']],
        ['tfmg:raw_lithium', ['c:raw_materials', 'c:raw_materials/lithium']],
        ['tfmg:lithium_ingot', ['c:ingots', 'c:ingots/lithium']],
        ['tfmg:lithium_nugget', ['c:nuggets', 'c:nuggets/lithium']],
        ['tfmg:cast_iron_ingot', ['c:ingots', 'c:ingots/cast_iron']],
        ['tfmg:cast_iron_nugget', ['c:nuggets', 'c:nuggets/cast_iron']],
        ['tfmg:cast_iron_sheet', ['c:plates', 'c:plates/cast_iron']],
        ['tfmg:aluminum_ingot', ['c:ingots', 'c:ingots/aluminum']],
        ['tfmg:aluminum_nugget', ['c:nuggets', 'c:nuggets/aluminum']],
        ['tfmg:aluminum_sheet', ['c:plates', 'c:plates/aluminum']],
        ['tfmg:raw_lead', ['c:raw_materials', 'c:raw_materials/lead']],
        ['tfmg:lead_ingot', ['c:ingots', 'c:ingots/lead']],
        ['tfmg:lead_nugget', ['c:nuggets', 'c:nuggets/lead']],
        ['tfmg:lead_sheet', ['c:plates', 'c:plates/lead']],
        ['tfmg:raw_nickel', ['c:raw_materials', 'c:raw_materials/nickel']],
        ['tfmg:nickel_ingot', ['c:ingots', 'c:ingots/nickel']],
        ['tfmg:nickel_nugget', ['c:nuggets', 'c:nuggets/nickel']],
        ['tfmg:nickel_sheet', ['c:plates', 'c:plates/nickel']],
        ['tfmg:sulfur_dust', ['c:dusts', 'c:dusts/sulfur']],
        ['immersiveengineering:dust_sulfur', ['c:dusts', 'c:dusts/sulfur']],
        ['mekanism:dust_sulfur', ['c:dusts', 'c:dusts/sulfur']]
    ]

    function applyTagTable(event, table, existsFn) {
        for (var i = 0; i < table.length; i++) {
            var id = table[i][0]
            var tags = table[i][1]
            if (!existsFn(id)) continue
            for (var j = 0; j < tags.length; j++) {
                event.add(tags[j], id)
            }
        }
    }

    ServerEvents.tags('item', function (event) {
        var checkItem = function (id) { return Item.exists(id) }
        applyTagTable(event, DUAL_ORE_AND_BLOCK_TAGS, checkItem)
        applyTagTable(event, ITEM_ONLY_TAGS, checkItem)
    })

    ServerEvents.tags('block', function (event) {
        var checkBlock = function (id) {
            return $BuiltInRegistries.BLOCK.containsKey($ResourceLocation.parse(id))
        }
        applyTagTable(event, DUAL_ORE_AND_BLOCK_TAGS, checkBlock)
    })

    // =========================================================================
    // 模块 B：13 种 MysticalCustomization 新增矿产精华的工作台产物合成配方
    //   统一采用神秘农业标准 8 精华围圈（EEE / E E / EEE），逐项 Item.exists 守卫
    // =========================================================================
    ServerEvents.recipes(function (event) {
        var ESSENCE_RECIPES = [
            // 2 阶
            ['black_quartz', 'actuallyadditions:black_quartz', null, 6],
            ['cast_iron', 'tfmg:cast_iron_ingot', null, 4],
            ['coal_coke', 'immersiveengineering:coal_coke', 'tfmg:coal_coke', 6],
            // 3 阶
            ['lithium', 'tfmg:lithium_ingot', null, 4],
            ['plastic', 'industrialforegoing:plastic', 'tfmg:plastic_sheet', 4],
            ['dawnstone', 'embers:dawnstone_ingot', null, 4],
            ['ember_shard', 'embers:ember_shard', null, 6],
            ['ice_shard', 'ad_astra:ice_shard', null, 6],
            // 4 阶
            ['desh', 'ad_astra:desh_ingot', null, 3],
            ['pink_slime', 'industrialforegoing:pink_slime_ingot', null, 2],
            // 5 阶
            ['ostrum', 'ad_astra:ostrum_ingot', null, 3],
            ['calorite', 'ad_astra:calorite_ingot', null, 2],
            ['etrium', 'ad_astra:etrium_ingot', null, 2]
        ]

        for (var i = 0; i < ESSENCE_RECIPES.length; i++) {
            var spec = ESSENCE_RECIPES[i]
            var cropId = spec[0]
            var primaryOut = spec[1]
            var fallbackOut = spec[2]
            var count = spec[3]
            var essenceId = 'mysticalagriculture:' + cropId + '_essence'
            var outId = Item.exists(primaryOut) ? primaryOut : (fallbackOut && Item.exists(fallbackOut) ? fallbackOut : null)
            if (!outId || !Item.exists(essenceId)) continue

            event.shaped(count + 'x ' + outId, [
                'EEE',
                'E E',
                'EEE'
            ], {
                E: essenceId
            }).id('cmnh:mystical_essence/' + cropId)
        }
    })
})()
