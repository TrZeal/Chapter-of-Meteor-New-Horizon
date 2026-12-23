package dev.simcreative;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(SimCreativeMod.MODID)
public class SimCreativeMod {
    public static final String MODID = "simcreative";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public SimCreativeMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        modBus.addListener(ModNetwork::register);
        if (FMLEnvironment.dist.isClient()) ClientEvents.init(modBus);
        ModEvents.register();
    }
}
