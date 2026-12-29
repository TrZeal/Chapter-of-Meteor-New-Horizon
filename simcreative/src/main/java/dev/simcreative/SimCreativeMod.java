package dev.simcreative;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(SimCreativeMod.MODID)
public class SimCreativeMod {
    public static final String MODID = "simcreative";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public SimCreativeMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        modBus.addListener(ModNetwork::register);
        modBus.addListener(SimCreativeMod::registerCapabilities);
        if (FMLEnvironment.dist.isClient()) ClientEvents.init(modBus);
        ModEvents.register();
        com.cmnh.curvymagic.CurvyMagicMod.init(modBus);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModRegistry.DOMAIN_SIMULATOR_BE.get(),
                (be, side) -> be.automationItemHandler());
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModRegistry.DOMAIN_SIMULATOR_BE.get(),
                (be, side) -> be.energyStorage());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModRegistry.AUTO_DOMAIN_GATE_BE.get(),
                (be, side) -> be.automationItemHandler());
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                ModRegistry.AUTO_DOMAIN_GATE_BE.get(),
                (be, side) -> be.energyStorage());
    }
}
