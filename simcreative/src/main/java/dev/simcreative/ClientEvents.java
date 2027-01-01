package dev.simcreative;

import dev.simcreative.client.DisplaySpoofClientEvents;
import dev.simcreative.domain.AutoDomainGateRenderer;
import dev.simcreative.domain.DomainGateRenderer;
import dev.simcreative.domain.DomainPylonRenderer;
import dev.simcreative.domain.DomainSimulatorScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only screen, model loader, block entity renderer, and tooltip component registrations. */
public final class ClientEvents {
    private static boolean initialized;

    private ClientEvents() { }

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        modBus.addListener(ClientEvents::registerScreens);
        modBus.addListener(ClientEvents::registerGeometryLoaders);
        modBus.addListener(ClientEvents::registerTooltipComponents);
        modBus.addListener(ClientEvents::registerRenderers);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> UnitTierConfig.clearClientSnapshot());
        DisplaySpoofClientEvents.register();
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.DOMAIN_GATE_BE.get(), DomainGateRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.AUTO_DOMAIN_GATE_BE.get(), AutoDomainGateRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.DOMAIN_PYLON_BE.get(), DomainPylonRenderer::new);
    }

    private static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(CosmicTintModelLoader.ID, CosmicTintModelLoader.INSTANCE);
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.CREATIVE_MENU.get(), SimCreativeScreen::new);
        event.register(ModRegistry.DOMAIN_SIMULATOR_MENU.get(), DomainSimulatorScreen::new);
    }

    private static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(DiskTooltipComponent.class, ClientDiskTooltipComponent::new);
    }
}
