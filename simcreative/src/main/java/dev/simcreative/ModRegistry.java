package dev.simcreative;

import dev.simcreative.domain.AutoDomainGateBlock;
import dev.simcreative.domain.AutoDomainGateBlockEntity;
import dev.simcreative.domain.DomainBlocks;
import dev.simcreative.domain.DomainBotItem;
import dev.simcreative.domain.DomainGateBlockEntity;
import dev.simcreative.domain.DomainKeyItem;
import dev.simcreative.domain.DomainMemoryChipItem;
import dev.simcreative.domain.DomainProxyBlock;
import dev.simcreative.domain.DomainProxyBlockEntity;
import dev.simcreative.domain.DomainPylonBlockEntity;
import dev.simcreative.domain.DomainRewardLootEntry;
import dev.simcreative.domain.DomainSimulatorBlock;
import dev.simcreative.domain.DomainSimulatorBlockEntity;
import dev.simcreative.domain.DomainSimulatorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SimCreativeMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SimCreativeMod.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SimCreativeMod.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SimCreativeMod.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SimCreativeMod.MODID);
    public static final DeferredRegister<LootPoolEntryType> LOOT_POOL_ENTRIES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, SimCreativeMod.MODID);

    public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> DOMAIN_REWARD_LOOT_ENTRY = LOOT_POOL_ENTRIES.register(
            "domain_reward_pool", () -> new LootPoolEntryType(DomainRewardLootEntry.CODEC));

    public static final DeferredHolder<Block, DomainBlocks.DomainGateBlock> DOMAIN_GATE = BLOCKS.register("domain_gate",
            () -> new DomainBlocks.DomainGateBlock());
    public static final DeferredHolder<Block, AutoDomainGateBlock> AUTO_DOMAIN_GATE = BLOCKS.register("auto_domain_gate",
            () -> new AutoDomainGateBlock());
    public static final DeferredHolder<Block, DomainBlocks.DomainPylonBlock> DOMAIN_PYLON = BLOCKS.register("domain_pylon",
            () -> new DomainBlocks.DomainPylonBlock());
    public static final DeferredHolder<Block, DomainProxyBlock> DOMAIN_PROXY = BLOCKS.register("domain_proxy",
            () -> new DomainProxyBlock());
    public static final DeferredHolder<Block, DomainSimulatorBlock> DOMAIN_SIMULATOR = BLOCKS.register("domain_simulator",
            () -> new DomainSimulatorBlock());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DomainGateBlockEntity>> DOMAIN_GATE_BE = BLOCK_ENTITIES.register(
            "domain_gate", () -> BlockEntityType.Builder.of(DomainGateBlockEntity::new, DOMAIN_GATE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoDomainGateBlockEntity>> AUTO_DOMAIN_GATE_BE = BLOCK_ENTITIES.register(
            "auto_domain_gate", () -> BlockEntityType.Builder.of(AutoDomainGateBlockEntity::new, AUTO_DOMAIN_GATE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DomainPylonBlockEntity>> DOMAIN_PYLON_BE = BLOCK_ENTITIES.register(
            "domain_pylon", () -> BlockEntityType.Builder.of(DomainPylonBlockEntity::new, DOMAIN_PYLON.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DomainProxyBlockEntity>> DOMAIN_PROXY_BE = BLOCK_ENTITIES.register(
            "domain_proxy", () -> BlockEntityType.Builder.of(DomainProxyBlockEntity::new, DOMAIN_PROXY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DomainSimulatorBlockEntity>> DOMAIN_SIMULATOR_BE = BLOCK_ENTITIES.register(
            "domain_simulator", () -> BlockEntityType.Builder.of(DomainSimulatorBlockEntity::new, DOMAIN_SIMULATOR.get()).build(null));

    public static final DeferredHolder<Item, BlockItem> DOMAIN_GATE_ITEM = ITEMS.register("domain_gate",
            () -> new BlockItem(DOMAIN_GATE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> AUTO_DOMAIN_GATE_ITEM = ITEMS.register("auto_domain_gate",
            () -> new BlockItem(AUTO_DOMAIN_GATE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, DomainBotItem> DOMAIN_BOT = ITEMS.register("domain_bot",
            () -> new DomainBotItem(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item, BlockItem> DOMAIN_PYLON_ITEM = ITEMS.register("domain_pylon",
            () -> new BlockItem(DOMAIN_PYLON.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> DOMAIN_SIMULATOR_ITEM = ITEMS.register("domain_simulator",
            () -> new BlockItem(DOMAIN_SIMULATOR.get(), new Item.Properties()));
    public static final DeferredHolder<Item, DomainMemoryChipItem> DOMAIN_MEMORY_CHIP = ITEMS.register("domain_memory_chip",
            () -> new DomainMemoryChipItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, DomainKeyItem> DOMAIN_KEY_1 = domainKey(1);
    public static final DeferredHolder<Item, DomainKeyItem> DOMAIN_KEY_2 = domainKey(2);
    public static final DeferredHolder<Item, DomainKeyItem> DOMAIN_KEY_3 = domainKey(3);
    public static final DeferredHolder<Item, DomainKeyItem> DOMAIN_KEY_4 = domainKey(4);
    public static final DeferredHolder<Item, DomainKeyItem> DOMAIN_KEY_5 = domainKey(5);

    public static final DeferredHolder<Item, ModItems.AuthorityTerminalItem> TERMINAL_ITEM = ITEMS.register("authority_terminal",
            () -> new ModItems.AuthorityTerminalItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, ModItems.GeneralDiskItem> GENERAL_DISK_1 = generalDisk(1);
    public static final DeferredHolder<Item, ModItems.GeneralDiskItem> GENERAL_DISK_2 = generalDisk(2);
    public static final DeferredHolder<Item, ModItems.GeneralDiskItem> GENERAL_DISK_3 = generalDisk(3);
    public static final DeferredHolder<Item, ModItems.GeneralDiskItem> GENERAL_DISK_4 = generalDisk(4);
    public static final DeferredHolder<Item, ModItems.GeneralDiskItem> GENERAL_DISK_5 = generalDisk(5);
    public static final DeferredHolder<Item, ModItems.CreativeUnitItem> CREATIVE_UNIT = ITEMS.register("creative_unit",
            () -> new ModItems.CreativeUnitItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, ModItems.AbilityUnitItem> ABILITY_UNIT = ITEMS.register("ability_unit",
            () -> new ModItems.AbilityUnitItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_FLIGHT = module("module_flight", "flight");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_INVULNERABLE = module("module_invulnerable", "invulnerable");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_SATIETY = module("module_satiety", "satiety");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_INSTANT_MINE = module("module_instant_mine", "instant_mine");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_ARMAMENT = module("module_armament", "armament");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_PURITY = module("module_purity", "purity");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_REVIVAL = module("module_revival", "revival");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_INSIGHT = module("module_insight", "insight");
    public static final DeferredHolder<Item, ModItems.ModuleItem> MODULE_VOIDSTEP = module("module_voidstep", "voidstep");
    public static final DeferredHolder<Item, ModItems.BindingCardItem> BINDING_CARD = ITEMS.register("binding_card",
            () -> new ModItems.BindingCardItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, ModItems.PostdocCertificateItem> POSTDOC_CERTIFICATE = ITEMS.register("postdoc_certificate",
            () -> new ModItems.PostdocCertificateItem(new Item.Properties().stacksTo(1).fireResistant()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register("simcreative",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.simcreative"))
                    .icon(() -> new ItemStack(CREATIVE_UNIT.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(TERMINAL_ITEM.get());
                        output.accept(BINDING_CARD.get());
                        output.accept(GENERAL_DISK_1.get());
                        output.accept(GENERAL_DISK_2.get());
                        output.accept(GENERAL_DISK_3.get());
                        output.accept(GENERAL_DISK_4.get());
                        output.accept(GENERAL_DISK_5.get());
                        output.accept(CREATIVE_UNIT.get());
                        output.accept(POSTDOC_CERTIFICATE.get());
                        output.accept(ABILITY_UNIT.get());
                        output.accept(MODULE_FLIGHT.get());
                        output.accept(MODULE_INVULNERABLE.get());
                        output.accept(MODULE_SATIETY.get());
                        output.accept(MODULE_INSTANT_MINE.get());
                        output.accept(MODULE_ARMAMENT.get());
                        output.accept(MODULE_PURITY.get());
                        output.accept(MODULE_REVIVAL.get());
                        output.accept(MODULE_INSIGHT.get());
                        output.accept(MODULE_VOIDSTEP.get());
                        output.accept(DOMAIN_GATE_ITEM.get());
                        output.accept(AUTO_DOMAIN_GATE_ITEM.get());
                        output.accept(DOMAIN_BOT.get());
                        output.accept(DOMAIN_PYLON_ITEM.get());
                        output.accept(DOMAIN_SIMULATOR_ITEM.get());
                        output.accept(DOMAIN_MEMORY_CHIP.get());
                        output.accept(DOMAIN_KEY_1.get());
                        output.accept(DOMAIN_KEY_2.get());
                        output.accept(DOMAIN_KEY_3.get());
                        output.accept(DOMAIN_KEY_4.get());
                        output.accept(DOMAIN_KEY_5.get());
                    })
                    .build());

    public static final DeferredHolder<MenuType<?>, MenuType<SimCreativeMenu>> CREATIVE_MENU = MENUS.register("creative",
            () -> IMenuTypeExtension.create((windowId, inv, data) -> new SimCreativeMenu(windowId, inv)));
    public static final DeferredHolder<MenuType<?>, MenuType<DomainSimulatorMenu>> DOMAIN_SIMULATOR_MENU = MENUS.register("domain_simulator",
            () -> IMenuTypeExtension.create(DomainSimulatorMenu::new));

    private ModRegistry() { }

    private static DeferredHolder<Item, ModItems.GeneralDiskItem> generalDisk(int tier) {
        return ITEMS.register("general_disk_" + tier, () -> new ModItems.GeneralDiskItem(new Item.Properties().stacksTo(1), tier));
    }

    private static DeferredHolder<Item, DomainKeyItem> domainKey(int tier) {
        return ITEMS.register("domain_key_" + tier, () -> new DomainKeyItem(new Item.Properties().stacksTo(64), tier));
    }

    private static DeferredHolder<Item, ModItems.ModuleItem> module(String id, String ability) {
        return ITEMS.register(id, () -> new ModItems.ModuleItem(new Item.Properties().stacksTo(1), ability));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        CREATIVE_TABS.register(modBus);
        LOOT_POOL_ENTRIES.register(modBus);
        ModStats.register(modBus);
    }

    public static DeferredHolder<Item, ModItems.GeneralDiskItem> generalDiskForTier(int tier) {
        return switch (tier) {
            case 1 -> GENERAL_DISK_1;
            case 2 -> GENERAL_DISK_2;
            case 3 -> GENERAL_DISK_3;
            case 4 -> GENERAL_DISK_4;
            default -> GENERAL_DISK_5;
        };
    }
}
