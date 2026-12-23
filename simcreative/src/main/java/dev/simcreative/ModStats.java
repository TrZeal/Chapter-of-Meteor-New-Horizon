package dev.simcreative;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Custom vanilla statistics entries shown in the player's statistics screen. */
public final class ModStats {
    public static final DeferredRegister<ResourceLocation> CUSTOM_STATS =
            DeferredRegister.create(Registries.CUSTOM_STAT, SimCreativeMod.MODID);

    public static final DeferredHolder<ResourceLocation, ResourceLocation> LEARNED =
            stat("learned");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ACTIVATION_SUCCESS =
            stat("activation_success");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ACTIVATION_RESET =
            stat("activation_reset");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ACTIVATION_FAILED =
            stat("activation_failed");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ABILITY_WRITTEN =
            stat("ability_written");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ABILITY_FAILED =
            stat("ability_failed");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ITEMS_TAKEN =
            stat("items_taken");
    public static final DeferredHolder<ResourceLocation, ResourceLocation> BINDINGS =
            stat("bindings");

    private ModStats() { }

    private static DeferredHolder<ResourceLocation, ResourceLocation> stat(String name) {
        return CUSTOM_STATS.register(name,
                () -> ResourceLocation.fromNamespaceAndPath(SimCreativeMod.MODID, name));
    }

    public static void register(IEventBus modBus) {
        CUSTOM_STATS.register(modBus);
    }

    public static void award(ServerPlayer player, DeferredHolder<ResourceLocation, ResourceLocation> stat) {
        award(player, stat, 1);
    }

    public static void award(ServerPlayer player, DeferredHolder<ResourceLocation, ResourceLocation> stat, int amount) {
        if (amount <= 0) return;
        player.awardStat(Stats.CUSTOM.get(stat.get()), amount);
    }
}
