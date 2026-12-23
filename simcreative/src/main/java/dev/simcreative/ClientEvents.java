package dev.simcreative;

import appeng.api.client.StorageCellModels;
import appeng.api.parts.PartModelsInternal;
import appeng.hooks.BuiltInModelHooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Client-only screen, model and color registrations. */
public final class ClientEvents {
    private static boolean initialized;

    private ClientEvents() { }

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        BuiltInModelHooks.addBuiltInModel(AuthorityDriveModel.ID, new AuthorityDriveModel());
        modBus.addListener(ClientEvents::commonSetup);
        modBus.addListener(ClientEvents::registerScreens);
        modBus.addListener(ClientEvents::registerItemColors);
        modBus.addListener(ClientEvents::registerRenderers);
        modBus.addListener(ClientEvents::registerGeometryLoaders);
    }

    private static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(CosmicTintModelLoader.ID, CosmicTintModelLoader.INSTANCE);
    }

    /**
     * DeferredHolder values are not bound while the mod constructor runs. The
     * drive-cell model table needs the registered disk items, so it must be
     * filled during common setup (after registration) rather than from init().
     */
    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            registerDriveCellModels();
            registerTerminalPartModels();
        });
    }

    /**
     * AE2 freezes its own part-model list during mod construction. Our cyan
     * terminal screen layers are separate models, so they are added to the same
     * mutable table before resource reload bakes it as CableBus part models.
     */
    private static void registerTerminalPartModels() {
        PartModelsInternal.getModels().addAll(AuthorityTerminalPart.getModelIds());
    }

    /**
     * Our disks reuse AE2's own drive-cell models. In an ME Drive those models
     * are placed inside the recessed slots by AE2's DriveBakedModel.
     */
    private static void registerDriveCellModels() {
        String[] tiers = {"1k", "4k", "16k", "64k", "256k"};
        for (int tier = 1; tier <= tiers.length; tier++) {
            ResourceLocation model = ResourceLocation.fromNamespaceAndPath(
                    "ae2", "block/drive/cells/" + tiers[tier - 1] + "_item_cell");
            StorageCellModels.registerModel(ModRegistry.generalDiskForTier(tier).get(), model);
        }
        StorageCellModels.registerModel(ModRegistry.ABILITY_UNIT.get(),
                ResourceLocation.fromNamespaceAndPath("ae2", "block/drive/cells/1k_item_cell"));
        // AE2's Creative Storage Cell is the canonical look for an all-items unit.
        StorageCellModels.registerModel(ModRegistry.CREATIVE_UNIT.get(),
                ResourceLocation.fromNamespaceAndPath("ae2", "block/drive/cells/creative_cell"));
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.PORT_MENU.get(), AuthorityPortScreen::new);
        event.register(ModRegistry.DRIVE_MENU.get(), AuthorityDriveScreen::new);
        event.register(ModRegistry.CREATIVE_MENU.get(), SimCreativeScreen::new);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DRIVE_BE.get(), AuthorityDriveRenderer::new);
    }

    private static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        // Same tint-index layout as AE2's terminal, with the green accent of
        // this mod. Every value is opaque: a zero alpha channel makes the
        // tinted item layers invisible in the inventory and in hand.
        event.register(ClientEvents::terminalItemColor, ModRegistry.TERMINAL_ITEM.get());
    }

    private static int terminalItemColor(ItemStack stack, int tintIndex) {
        return switch (tintIndex) {
            case 1 -> 0xFF479E4E;
            case 2 -> 0xFF5DCD66;
            case 3 -> 0xFFA3E3A8;
            case 4 -> 0xFF80D887;
            default -> -1;
        };
    }
}
