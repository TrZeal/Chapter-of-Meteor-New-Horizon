package dev.simcreative;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only screen, model loader, and tooltip component registrations. */
public final class ClientEvents {
    private static boolean initialized;

    private ClientEvents() { }

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        modBus.addListener(ClientEvents::registerScreens);
        modBus.addListener(ClientEvents::registerGeometryLoaders);
        modBus.addListener(ClientEvents::registerTooltipComponents);
    }

    private static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(CosmicTintModelLoader.ID, CosmicTintModelLoader.INSTANCE);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.CREATIVE_MENU.get(), SimCreativeScreen::new);
    }

    private static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(DiskTooltipComponent.class, ClientDiskTooltipComponent::new);
    }
}
