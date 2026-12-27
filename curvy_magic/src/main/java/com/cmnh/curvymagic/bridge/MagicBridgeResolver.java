package com.cmnh.curvymagic.bridge;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Central resolver called exclusively from Curvy Pipes' FluidInv.resolve(...).
 * Supports Botania Mana, Ars Nouveau Source, normal Fluids, and composite blocks
 * (such as ArcaneGrid's Arcane Controller) simultaneously while isolating virtual
 * magic fluids from ordinary fluid tanks.
 */
public final class MagicBridgeResolver {
    private static final boolean BOTANIA_LOADED = ModList.get().isLoaded("botania");
    private static final boolean ARS_LOADED = ModList.get().isLoaded("ars_nouveau");

    private MagicBridgeResolver() {}

    @SuppressWarnings("unchecked")
    public static Object resolve(
        ServerLevel level,
        BlockCapability<?, ?> capability,
        BlockPos pos,
        Object context
    ) {
        try {
            Direction side = context instanceof Direction dir ? dir : null;

            IFluidHandler manaHandler = BOTANIA_LOADED
                ? BotaniaManaBridge.tryCreate(level, pos, side)
                : null;
            IFluidHandler sourceHandler = ARS_LOADED
                ? ArsSourceBridge.tryCreate(level, pos, side)
                : null;

            Object raw = level.getCapability((BlockCapability<Object, Object>) capability, pos, context);
            IFluidHandler normalHandler = raw instanceof IFluidHandler fluidHandler
                ? new MagicBlockingFluidHandler(fluidHandler)
                : null;

            // Fast path: 0 or 1 handler (avoids allocating a list in 99.9% of calls)
            if (manaHandler == null && sourceHandler == null) {
                return normalHandler;
            }
            if (sourceHandler == null && normalHandler == null) {
                return manaHandler;
            }
            if (manaHandler == null && normalHandler == null) {
                return sourceHandler;
            }

            List<IFluidHandler> combined = new ArrayList<>(3);
            if (manaHandler != null) combined.add(manaHandler);
            if (sourceHandler != null) combined.add(sourceHandler);
            if (normalHandler != null) combined.add(normalHandler);
            return new CompositeFluidHandler(combined);
        } catch (Throwable t) {
            com.cmnh.curvymagic.CurvyMagicMod.LOGGER.error("Unexpected error resolving CurvyMagic handler at {}", pos, t);
            return level.getCapability((BlockCapability<Object, Object>) capability, pos, context);
        }
    }
}
