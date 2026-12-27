package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Bridges Ars Nouveau Source blocks (Source Jars, Creative Source Jars, all
 * Sourcelinks, Relays, Imbuement Chambers, ArcaneGrid Controller, Grand Infusion
 * Altar, and any block providing CapabilityRegistry.SOURCE_CAPABILITY or
 * ISourceTile) to CurvyMagic's virtual source fluid.
 *
 * Important defensive guarantees:
 * 1. Ars Nouveau's CreativeSourceJarTile overrides extractSource/receiveSource
 *    to return raw input without clamping, while Curvy Pipes probes tanks with
 *    drain(Integer.MAX_VALUE, SIMULATE). All requests and results are strictly
 *    clamped to [0, min(stored/capacity, maxExtract/maxReceive, MAX_SINGLE_OP)].
 * 2. Some third-party ISourceCap implementations (notably ArcaneGrid 1.0.0's
 *    ArcaneControllerBlockEntity$1) accidentally delegate getSourceCapacity()
 *    to ISourceCap.getMaxSource(), causing infinite recursion (StackOverflowError).
 *    Such broken capability classes are detected once, cached, and bypassed using
 *    the underlying BlockEntity's ISourceTile / getMaxSource() method.
 */
public final class ArsSourceBridge {
    private static final int MAX_SINGLE_OP = 1_000_000;
    private static final Set<Class<?>> BROKEN_CAPACITY_CAPS = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> BROKEN_SOURCE_CAPS = ConcurrentHashMap.newKeySet();
    private static final Set<Class<?>> BROKEN_RECEIVE_CAPS = ConcurrentHashMap.newKeySet();
    private static final Map<Class<?>, Optional<Method>> BE_MAX_SOURCE_METHODS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Optional<Method>> BE_GET_SOURCE_METHODS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Optional<Method>> BE_ADD_SOURCE_METHODS = new ConcurrentHashMap<>();

    private ArsSourceBridge() {}

    public static IFluidHandler tryCreate(ServerLevel level, BlockPos pos, Direction side) {
        try {
            BlockEntity be = level.getBlockEntity(pos);
            ISourceCap cap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, side);
            if (cap == null && side != null && be instanceof IMachineBlockEntity) {
                // Respect per-side IO.NONE on MBD2 machines: do not fall back to unsided capability
                return null;
            }
            if (cap == null && side != null) {
                cap = level.getCapability(CapabilityRegistry.SOURCE_CAPABILITY, pos, null);
            }
            if (cap != null) {
                return new SourceCapHandler(cap, be);
            }
            if (be instanceof ISourceTile tile) {
                return new SourceTileHandler(tile);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to resolve Ars Nouveau source capability at {}", pos, t);
        }
        return null;
    }

    private static int clampPositive(int value, int ceiling) {
        if (value <= 0 || ceiling <= 0) return 0;
        return Math.min(value, Math.min(ceiling, MAX_SINGLE_OP));
    }

    private static int invokeIntGetter(BlockEntity be, Map<Class<?>, Optional<Method>> cache, String methodName) {
        if (be == null) return -1;
        Optional<Method> opt = cache.computeIfAbsent(be.getClass(), cls -> {
            try {
                Method m = cls.getMethod(methodName);
                if (m.getReturnType() == int.class || m.getReturnType() == Integer.class) {
                    return Optional.of(m);
                }
            } catch (Throwable ignored) {
                // not present
            }
            return Optional.empty();
        });
        if (opt.isEmpty()) return -1;
        try {
            Object val = opt.get().invoke(be);
            return val instanceof Integer i ? i : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static final class SourceCapHandler implements IFluidHandler {
        private final ISourceCap cap;
        private final BlockEntity be;

        private SourceCapHandler(ISourceCap cap, BlockEntity be) {
            this.cap = cap;
            this.be = be;
        }

        private int safeCapacity() {
            Class<?> capCls = this.cap.getClass();
            if (!BROKEN_CAPACITY_CAPS.contains(capCls)) {
                try {
                    int c = this.cap.getSourceCapacity();
                    if (c > 0) {
                        return clampPositive(c, MAX_SINGLE_OP);
                    }
                } catch (StackOverflowError e) {
                    BROKEN_CAPACITY_CAPS.add(capCls);
                    CurvyMagicMod.LOGGER.warn(
                        "Detected recursive ISourceCap.getSourceCapacity() on {}; falling back to BlockEntity capacity",
                        capCls.getName()
                    );
                } catch (Throwable ignored) {
                    BROKEN_CAPACITY_CAPS.add(capCls);
                }
            }
            if (this.be instanceof ISourceTile tile) {
                try {
                    int c = tile.getMaxSource();
                    if (c > 0) return clampPositive(c, MAX_SINGLE_OP);
                } catch (Throwable ignored) {
                    // fall through
                }
            }
            int reflected = invokeIntGetter(this.be, BE_MAX_SOURCE_METHODS, "getMaxSource");
            if (reflected > 0) {
                return clampPositive(reflected, MAX_SINGLE_OP);
            }
            return MAX_SINGLE_OP;
        }

        private int safeSource() {
            Class<?> capCls = this.cap.getClass();
            if (!BROKEN_SOURCE_CAPS.contains(capCls)) {
                try {
                    return clampPositive(this.cap.getSource(), MAX_SINGLE_OP);
                } catch (StackOverflowError e) {
                    BROKEN_SOURCE_CAPS.add(capCls);
                    CurvyMagicMod.LOGGER.warn(
                        "Detected recursive ISourceCap.getSource() on {}; falling back to BlockEntity source",
                        capCls.getName()
                    );
                } catch (Throwable ignored) {
                    BROKEN_SOURCE_CAPS.add(capCls);
                }
            }
            if (this.be instanceof ISourceTile tile) {
                try {
                    return clampPositive(tile.getSource(), MAX_SINGLE_OP);
                } catch (Throwable ignored) {
                    // fall through
                }
            }
            int reflected = invokeIntGetter(this.be, BE_GET_SOURCE_METHODS, "getSource");
            return reflected > 0 ? clampPositive(reflected, MAX_SINGLE_OP) : 0;
        }

        private int safeMaxReceive() {
            try {
                return clampPositive(this.cap.getMaxReceive(), MAX_SINGLE_OP);
            } catch (Throwable ignored) {
                return 0;
            }
        }

        private int safeMaxExtract() {
            try {
                return clampPositive(this.cap.getMaxExtract(), MAX_SINGLE_OP);
            } catch (Throwable ignored) {
                return 0;
            }
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0) return FluidStack.EMPTY;
            try {
                int stored = safeSource();
                if (stored <= 0) {
                    // Support creative/virtual sources that report 0 stored but allow extraction.
                    if (this.cap.extractSource(1, true) > 0) {
                        return CurvyMagicMod.sourceStack(Math.max(1, safeCapacity()));
                    }
                    return FluidStack.EMPTY;
                }
                return CurvyMagicMod.sourceStack(stored);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error reading Ars Source tank", t);
                return FluidStack.EMPTY;
            }
        }

        @Override
        public int getTankCapacity(int tank) {
            if (tank != 0) return 0;
            try {
                return Math.max(1, safeCapacity());
            } catch (Throwable t) {
                return 1;
            }
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && CurvyMagicMod.isSourceFluid(stack);
        }

        private int fillViaBlockEntity(int request, FluidAction action) {
            if (this.be instanceof ISourceTile tile) {
                try {
                    if (!tile.canAcceptSource()) return 0;
                    int space = Math.max(0, tile.getMaxSource() - tile.getSource());
                    int toAdd = clampPositive(request, space);
                    if (toAdd <= 0) return 0;
                    if (action.simulate()) return toAdd;
                    int before = tile.getSource();
                    tile.addSource(toAdd, false);
                    int after = tile.getSource();
                    return clampPositive(after - before, toAdd);
                } catch (Throwable ignored) {
                    return 0;
                }
            }
            if (this.be == null) return 0;
            Optional<Method> addOpt = BE_ADD_SOURCE_METHODS.computeIfAbsent(this.be.getClass(), cls -> {
                try {
                    return Optional.of(cls.getMethod("addSource", int.class));
                } catch (Throwable ignored) {
                    return Optional.empty();
                }
            });
            if (addOpt.isEmpty()) return 0;
            try {
                int capVal = safeCapacity();
                int curVal = safeSource();
                int space = Math.max(0, capVal - curVal);
                int toAdd = clampPositive(request, space);
                if (toAdd <= 0) return 0;
                if (action.simulate()) return toAdd;
                addOpt.get().invoke(this.be, toAdd);
                int after = safeSource();
                return after > curVal ? clampPositive(after - curVal, toAdd) : toAdd;
            } catch (Throwable ignored) {
                return 0;
            }
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isSourceFluid(resource)) return 0;
            try {
                int capacity = safeCapacity();
                int maxRec = safeMaxReceive();
                int ceiling = maxRec > 0 ? Math.min(capacity, maxRec) : capacity;
                int request = clampPositive(resource.getAmount(), ceiling);
                if (request <= 0) return 0;

                Class<?> capCls = this.cap.getClass();
                if (BROKEN_RECEIVE_CAPS.contains(capCls)) {
                    return fillViaBlockEntity(request, action);
                }
                try {
                    // Avoid triggering unnecessary block updates on full SourceStorage blocks
                    if (action.execute() && this.cap.receiveSource(1, true) <= 0) {
                        return 0;
                    }
                    int accepted = this.cap.receiveSource(request, action.simulate());
                    return clampPositive(accepted, request);
                } catch (StackOverflowError e) {
                    BROKEN_RECEIVE_CAPS.add(capCls);
                    CurvyMagicMod.LOGGER.warn(
                        "Detected recursive ISourceCap.receiveSource() on {}; falling back to BlockEntity",
                        capCls.getName()
                    );
                    return fillViaBlockEntity(request, action);
                }
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error filling Ars Source cap", t);
                return 0;
            }
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isSourceFluid(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) return FluidStack.EMPTY;
            try {
                int stored = safeSource();
                int probeLimit = stored;
                if (probeLimit <= 0) {
                    if (this.cap.extractSource(1, true) <= 0) {
                        return FluidStack.EMPTY;
                    }
                    probeLimit = safeCapacity();
                }
                if (probeLimit <= 0) return FluidStack.EMPTY;
                int maxExt = safeMaxExtract();
                int ceiling = maxExt > 0 ? Math.min(probeLimit, maxExt) : probeLimit;
                int request = clampPositive(maxDrain, ceiling);
                if (request <= 0) return FluidStack.EMPTY;
                if (action.execute() && this.cap.extractSource(1, true) <= 0) {
                    return FluidStack.EMPTY;
                }
                int drained = this.cap.extractSource(request, action.simulate());
                drained = clampPositive(drained, request);
                return CurvyMagicMod.sourceStack(drained);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error draining Ars Source cap", t);
                return FluidStack.EMPTY;
            }
        }
    }

    private static final class SourceTileHandler implements IFluidHandler {
        private final ISourceTile tile;

        private SourceTileHandler(ISourceTile tile) {
            this.tile = tile;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0) return FluidStack.EMPTY;
            try {
                return CurvyMagicMod.sourceStack(clampPositive(this.tile.getSource(), MAX_SINGLE_OP));
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error reading Ars Source tile", t);
                return FluidStack.EMPTY;
            }
        }

        @Override
        public int getTankCapacity(int tank) {
            if (tank != 0) return 0;
            try {
                return Math.max(1, clampPositive(this.tile.getMaxSource(), MAX_SINGLE_OP));
            } catch (Throwable t) {
                return 1;
            }
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && CurvyMagicMod.isSourceFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isSourceFluid(resource)) return 0;
            try {
                if (!this.tile.canAcceptSource()) return 0;
                int space = Math.max(0, this.tile.getMaxSource() - this.tile.getSource());
                int toAdd = clampPositive(resource.getAmount(), space);
                if (toAdd <= 0) return 0;
                if (action.simulate()) {
                    return toAdd;
                }
                int before = this.tile.getSource();
                this.tile.addSource(toAdd, false);
                int after = this.tile.getSource();
                return clampPositive(after - before, toAdd);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error filling Ars Source tile", t);
                return 0;
            }
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isSourceFluid(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) return FluidStack.EMPTY;
            try {
                if (!this.tile.canProvideSource()) return FluidStack.EMPTY;
                int available = clampPositive(this.tile.getSource(), MAX_SINGLE_OP);
                int toRemove = clampPositive(maxDrain, available);
                if (toRemove <= 0) return FluidStack.EMPTY;
                if (action.simulate()) {
                    return CurvyMagicMod.sourceStack(toRemove);
                }
                int before = this.tile.getSource();
                this.tile.removeSource(toRemove, false);
                int after = this.tile.getSource();
                int actual = clampPositive(before - after, toRemove);
                return CurvyMagicMod.sourceStack(actual);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error draining Ars Source tile", t);
                return FluidStack.EMPTY;
            }
        }
    }
}
