package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import vazkii.botania.api.block_entity.FunctionalFlowerBlockEntity;
import vazkii.botania.api.block_entity.GeneratingFlowerBlockEntity;
import vazkii.botania.api.mana.ManaCollector;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.api.mana.ManaReceiver;
import vazkii.botania.api.mana.ManaSpreader;
import vazkii.botania.api.mana.spark.ManaSparkAttachable;
import vazkii.botania.common.block.block_entity.AvatarBlockEntity;
import vazkii.botania.common.block.block_entity.BotanicalBreweryBlockEntity;
import vazkii.botania.common.block.block_entity.LifeImbuerBlockEntity;
import vazkii.botania.common.block.block_entity.RunicAltarBlockEntity;
import vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import vazkii.botania.common.block.block_entity.mana.PowerGeneratorBlockEntity;
import vazkii.botania.common.block.mana.ManaPoolBlock;

/**
 * Bridges Botania Mana blocks (Pools, Spreaders, Generating/Functional Flowers,
 * Runic Altar, Terra Plate, Enchanter, Brewery, Avatar, Life Imbuer, Fluxfield,
 * ArcaneGrid Controller, and generic ManaReceivers) to CurvyMagic's virtual mana fluid.
 */
public final class BotaniaManaBridge {
    private static final String ARCANE_CONTROLLER_CLASS = "top.purpletears.arcanegrid.ArcaneControllerBlockEntity";
    private static volatile Method arcaneGetMaxSourceMethod;
    private static volatile boolean arcaneMethodLookedUp;

    private BotaniaManaBridge() {}

    public static IFluidHandler tryCreate(ServerLevel level, BlockPos pos, Direction side) {
        try {
            return tryCreateInternal(level, pos, side);
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to resolve Botania Mana capability at {}", pos, t);
            return null;
        }
    }

    private static IFluidHandler tryCreateInternal(ServerLevel level, BlockPos pos, Direction side) {
        BlockEntity be = level.getBlockEntity(pos);

        // 1. Generating flowers (source-only: Endoflame, Hydroangeas, Kekimurus, etc.)
        if (be instanceof GeneratingFlowerBlockEntity genFlower) {
            return new GeneratingFlowerHandler(genFlower);
        }

        // 2. Functional flowers (sink-only: Orechid, Hopperhock, Agricarnation, etc.)
        if (be instanceof FunctionalFlowerBlockEntity funcFlower) {
            return new FunctionalFlowerHandler(funcFlower);
        }

        // 3. Standard Botania ManaReceiver lookup (Pools, Spreaders, Altars, Plates, etc.)
        ManaReceiver receiver = ManaReceiver.LOOKUP.find(level, pos, side);
        if (receiver == null && side != null && be instanceof IMachineBlockEntity) {
            // Respect per-side IO.NONE on MBD2 machines: do not fall back to unsided lookup
            return null;
        }
        if (receiver == null && side != null) {
            receiver = ManaReceiver.LOOKUP.find(level, pos, null);
        }
        if (receiver == null && be instanceof ManaReceiver direct) {
            receiver = direct;
        }
        if (receiver == null) {
            return null;
        }

        boolean creativePool = be instanceof ManaPoolBlockEntity
            && be.getBlockState().getBlock() instanceof ManaPoolBlock mp
            && mp.creative;
        boolean canExtract = creativePool
            || receiver instanceof ManaPool
            || receiver instanceof ManaSpreader;

        return new ManaReceiverHandler(level, pos, side, be, receiver, creativePool, canExtract);
    }

    private static int getArcaneControllerMaxMana(BlockEntity be) {
        if (!arcaneMethodLookedUp) {
            try {
                arcaneGetMaxSourceMethod = be.getClass().getMethod("getMaxSource");
            } catch (Throwable ignored) {
                arcaneGetMaxSourceMethod = null;
            }
            arcaneMethodLookedUp = true;
        }
        Method m = arcaneGetMaxSourceMethod;
        if (m != null) {
            try {
                Object val = m.invoke(be);
                if (val instanceof Integer i && i > 0) {
                    return i;
                }
            } catch (Throwable ignored) {
                // fall through
            }
        }
        return 10_000;
    }

    private static final class GeneratingFlowerHandler implements IFluidHandler {
        private final GeneratingFlowerBlockEntity flower;

        private GeneratingFlowerHandler(GeneratingFlowerBlockEntity flower) {
            this.flower = flower;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? CurvyMagicMod.manaStack(this.flower.getMana()) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? Math.max(1, this.flower.getMaxMana()) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && CurvyMagicMod.isManaFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isManaFluid(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0) return FluidStack.EMPTY;
            int current = this.flower.getMana();
            if (current <= 0) return FluidStack.EMPTY;
            int drained = Math.min(maxDrain, current);
            if (action.execute() && drained > 0) {
                this.flower.addMana(-drained);
                this.flower.setChanged();
            }
            return CurvyMagicMod.manaStack(drained);
        }
    }

    private static final class FunctionalFlowerHandler implements IFluidHandler {
        private final FunctionalFlowerBlockEntity flower;

        private FunctionalFlowerHandler(FunctionalFlowerBlockEntity flower) {
            this.flower = flower;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? CurvyMagicMod.manaStack(this.flower.getMana()) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? Math.max(1, this.flower.getMaxMana()) : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && CurvyMagicMod.isManaFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isManaFluid(resource)) return 0;
            int space = Math.max(0, this.flower.getMaxMana() - this.flower.getMana());
            int accepted = Math.min(resource.getAmount(), space);
            if (action.execute() && accepted > 0) {
                this.flower.addMana(accepted);
                this.flower.setChanged();
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private static final class ManaReceiverHandler implements IFluidHandler {
        private final ServerLevel level;
        private final BlockPos pos;
        private final Direction side;
        private final BlockEntity be;
        private final ManaReceiver receiver;
        private final boolean creativePool;
        private final boolean canExtract;

        private ManaReceiverHandler(
            ServerLevel level,
            BlockPos pos,
            Direction side,
            BlockEntity be,
            ManaReceiver receiver,
            boolean creativePool,
            boolean canExtract
        ) {
            this.level = level;
            this.pos = pos;
            this.side = side;
            this.be = be;
            this.receiver = receiver;
            this.creativePool = creativePool;
            this.canExtract = canExtract;
        }

        private int computeCapacity() {
            if (this.receiver instanceof ManaHatchBridge.ManaHatchReceiver hatch) {
                return hatch.getMaxMana();
            }
            if (this.receiver instanceof ManaPool pool) {
                return Math.max(1, pool.getMaxMana());
            }
            if (this.receiver instanceof ManaCollector collector) {
                return Math.max(1, collector.getMaxMana());
            }
            if (this.be instanceof RunicAltarBlockEntity altar) {
                return Math.max(1, altar.manaToGet);
            }
            if (this.be instanceof BotanicalBreweryBlockEntity brewery) {
                return Math.max(1, brewery.getManaCost());
            }
            if (this.be instanceof AvatarBlockEntity) {
                return 6400;
            }
            if (this.be instanceof LifeImbuerBlockEntity) {
                return 160;
            }
            if (this.be instanceof PowerGeneratorBlockEntity) {
                IEnergyStorage fe = this.level.getCapability(Capabilities.EnergyStorage.BLOCK, this.pos, this.side);
                return fe != null ? Math.max(1, fe.getMaxEnergyStored() / 10) : 1280;
            }
            if (this.be != null && ARCANE_CONTROLLER_CLASS.equals(this.be.getClass().getName())) {
                return getArcaneControllerMaxMana(this.be);
            }
            if (this.receiver instanceof ManaSparkAttachable attachable) {
                int space = Math.max(0, attachable.getAvailableSpaceForMana());
                int cur = Math.max(0, this.receiver.getCurrentMana());
                long sum = (long) cur + (long) space;
                return sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.max(1L, sum);
            }
            return Math.max(10_000, this.receiver.getCurrentMana());
        }

        private int computeAvailableSpace() {
            if (this.creativePool) {
                return 0;
            }
            if (this.receiver.isFull() || !this.receiver.canReceiveManaFromBursts()) {
                return 0;
            }
            if (this.receiver instanceof ManaHatchBridge.ManaHatchReceiver hatch) {
                return Math.max(0, hatch.getMaxMana() - hatch.getCurrentMana());
            }
            if (this.receiver instanceof ManaPool pool) {
                int remaining = pool.getMaxMana() - pool.getCurrentMana();
                if (remaining > 0) {
                    return remaining;
                }
                // Mana Pool sitting on a Mana Void: isFull() is false even at cap, allowing excess voiding.
                return Math.max(1, pool.getMaxMana());
            }
            if (this.receiver instanceof ManaCollector collector) {
                return Math.max(0, collector.getMaxMana() - collector.getCurrentMana());
            }
            if (this.be instanceof RunicAltarBlockEntity altar) {
                return altar.manaToGet > 0 ? Math.max(0, altar.manaToGet - altar.getCurrentMana()) : 0;
            }
            if (this.be instanceof BotanicalBreweryBlockEntity brewery) {
                int cost = brewery.getManaCost();
                return cost > 0 ? Math.max(0, cost - brewery.getCurrentMana()) : 0;
            }
            if (this.be instanceof AvatarBlockEntity) {
                return Math.max(0, 6400 - this.receiver.getCurrentMana());
            }
            if (this.be instanceof LifeImbuerBlockEntity) {
                return Math.max(0, 160 - this.receiver.getCurrentMana());
            }
            if (this.be instanceof PowerGeneratorBlockEntity) {
                IEnergyStorage fe = this.level.getCapability(Capabilities.EnergyStorage.BLOCK, this.pos, this.side);
                if (fe != null) {
                    return Math.max(0, (fe.getMaxEnergyStored() - fe.getEnergyStored()) / 10);
                }
                return 1280;
            }
            if (this.be != null && ARCANE_CONTROLLER_CLASS.equals(this.be.getClass().getName())) {
                return Math.max(0, getArcaneControllerMaxMana(this.be) - this.receiver.getCurrentMana());
            }
            if (this.receiver instanceof ManaSparkAttachable attachable) {
                return Math.max(0, attachable.getAvailableSpaceForMana());
            }
            return 1000;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank != 0) return FluidStack.EMPTY;
            if (this.creativePool) {
                return CurvyMagicMod.manaStack(computeCapacity());
            }
            return CurvyMagicMod.manaStack(Math.max(0, this.receiver.getCurrentMana()));
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? computeCapacity() : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && CurvyMagicMod.isManaFluid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isManaFluid(resource)) return 0;
            int space = computeAvailableSpace();
            if (space <= 0) return 0;
            int accepted = Math.min(resource.getAmount(), space);
            if (accepted <= 0) return 0;
            if (action.execute()) {
                this.receiver.receiveMana(accepted);
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!CurvyMagicMod.isManaFluid(resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!this.canExtract || maxDrain <= 0) return FluidStack.EMPTY;
            try {
                if (this.creativePool) {
                    int cap = Math.min(computeCapacity(), 1_000_000);
                    return CurvyMagicMod.manaStack(Math.min(maxDrain, cap));
                }
                int current = Math.max(0, this.receiver.getCurrentMana());
                if (current <= 0) return FluidStack.EMPTY;
                int drained = Math.min(maxDrain, current);
                if (action.execute() && drained > 0) {
                    this.receiver.receiveMana(-drained);
                }
                return CurvyMagicMod.manaStack(drained);
            } catch (Throwable t) {
                CurvyMagicMod.LOGGER.error("Error draining Botania Mana at {}", this.pos, t);
                return FluidStack.EMPTY;
            }
        }
    }
}
