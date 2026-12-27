package dev.simcreative;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SimCreativeMod.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SimCreativeMod.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SimCreativeMod.MODID);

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
                    })
                    .build());

    public static final DeferredHolder<MenuType<?>, MenuType<SimCreativeMenu>> CREATIVE_MENU = MENUS.register("creative",
            () -> IMenuTypeExtension.create((windowId, inv, data) -> new SimCreativeMenu(windowId, inv)));

    private ModRegistry() { }

    private static DeferredHolder<Item, ModItems.GeneralDiskItem> generalDisk(int tier) {
        return ITEMS.register("general_disk_" + tier, () -> new ModItems.GeneralDiskItem(new Item.Properties().stacksTo(1), tier));
    }

    private static DeferredHolder<Item, ModItems.ModuleItem> module(String id, String ability) {
        return ITEMS.register(id, () -> new ModItems.ModuleItem(new Item.Properties().stacksTo(1), ability));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        MENUS.register(modBus);
        CREATIVE_TABS.register(modBus);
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
