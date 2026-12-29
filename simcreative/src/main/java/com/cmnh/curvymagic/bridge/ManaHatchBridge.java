package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import com.cmnh.curvymagic.nailong.NailongControllerManager;
import com.cmnh.curvymagic.sideconfig.HatchSideConfigManager;
import com.lowdragmc.mbd2.api.blockentity.IMachineBlockEntity;
import com.lowdragmc.mbd2.api.capability.recipe.IO;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import vazkii.botania.api.mana.ManaReceiver;
import vazkii.botania.api.neoforge.BotaniaNeoForgeCapabilities;

/**
 * Registers native Botania {@link ManaReceiver} capability on CMNH's MBD2
 * Starlight Mana Input Hatch ({@code cmnh:mana_input_hatch}) and both Nailong
 * multiblock controllers ({@code cmnh:chubby_nailong_controller},
 * {@code cmnh:muscular_nailong_controller}) so Mana Spreaders, Wand of the
 * Forest bindings, and CurvyMagic Mana Pipes feed their internal Mana tank directly.
 */
public final class ManaHatchBridge {
    public static final ResourceLocation MANA_HATCH_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "mana_input_hatch");

    private static final List<ResourceLocation> MANA_RECEIVER_TARGETS = List.of(
        MANA_HATCH_ID,
        ResourceLocation.fromNamespaceAndPath("cmnh", "mv_mana_input_hatch"),
        ResourceLocation.fromNamespaceAndPath("cmnh", "hv_mana_input_hatch"),
        ResourceLocation.fromNamespaceAndPath("cmnh", "ev_mana_input_hatch"),
        HatchSideConfigManager.ID_INPUT_ASSEMBLY,
        HatchSideConfigManager.ID_MV_INPUT_ASSEMBLY,
        HatchSideConfigManager.ID_HV_INPUT_ASSEMBLY,
        HatchSideConfigManager.ID_EV_INPUT_ASSEMBLY,
        NailongControllerManager.ID_CHUBBY,
        NailongControllerManager.ID_MUSCULAR
    );

    private ManaHatchBridge() {}

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        try {
            BlockCapability<ManaReceiver, Direction> cap =
                BotaniaNeoForgeCapabilities.getBlockApiLookupById(ManaReceiver.LOOKUP);
            if (cap == null) {
                CurvyMagicMod.LOGGER.warn("Botania ManaReceiver capability lookup was null; skipping CMNH bindings.");
                return;
            }
            for (ResourceLocation targetId : MANA_RECEIVER_TARGETS) {
                BlockEntityType<?> beType = BuiltInRegistries.BLOCK_ENTITY_TYPE
                    .getOptional(targetId)
                    .orElse(null);
                if (beType == null) {
                    CurvyMagicMod.LOGGER.debug("BlockEntityType {} not present, skipping Botania ManaReceiver hook.", targetId);
                    continue;
                }
                boolean isSideManagedHatch = HatchSideConfigManager.isManaInputHatchId(targetId);
                event.registerBlockEntity(cap, beType, (be, side) -> {
                    if (isSideManagedHatch
                        && side != null
                        && be instanceof IMachineBlockEntity mbe
                        && mbe.getMetaMachine() instanceof MBDMachine machine
                        && HatchSideConfigManager.getSideIO(machine, side) == IO.NONE) {
                        return null;
                    }
                    return new ManaHatchReceiver(be, side, isSideManagedHatch);
                });
                CurvyMagicMod.LOGGER.info("Registered native Botania ManaReceiver capability on {}", targetId);
            }
        } catch (Throwable t) {
            CurvyMagicMod.LOGGER.error("Failed to register Botania ManaReceiver capabilities on CMNH blocks", t);
        }
    }

    public static final class ManaHatchReceiver implements ManaReceiver {
        private final BlockEntity be;
        private final Direction side;
        private final boolean checkSideConfig;

        public ManaHatchReceiver(BlockEntity be, Direction side, boolean checkSideConfig) {
            this.be = be;
            this.side = side;
            this.checkSideConfig = checkSideConfig;
        }

        private IO resolveSideIO() {
            if (!this.checkSideConfig || this.side == null) return IO.BOTH;
            if (this.be instanceof IMachineBlockEntity mbe && mbe.getMetaMachine() instanceof MBDMachine machine) {
                return HatchSideConfigManager.getSideIO(machine, this.side);
            }
            return IO.BOTH;
        }

        private FluidTankCapabilityTrait resolveManaTrait() {
            if (this.be != null && !this.be.isRemoved()
                && this.be instanceof IMachineBlockEntity mbe
                && mbe.getMetaMachine() instanceof MBDMachine machine) {
                ITrait trait = machine.getTraitByName("mana_in");
                if (trait instanceof FluidTankCapabilityTrait ft
                    && ft.storages != null && ft.storages.length > 0 && ft.storages[0] != null) {
                    return ft;
                }
            }
            return null;
        }

        private IFluidHandler resolveFluidHandler() {
            FluidTankCapabilityTrait ft = resolveManaTrait();
            if (ft != null) {
                return ft.storages[0];
            }
            Level level = this.be.getLevel();
            if (level == null || this.be.isRemoved()) return null;
            BlockPos pos = this.be.getBlockPos();
            if (this.side != null) {
                IFluidHandler sided = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, this.side);
                if (sided != null) return sided;
            }
            return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        }

        public int getMaxMana() {
            IFluidHandler handler = resolveFluidHandler();
            if (handler == null || handler.getTanks() <= 0) return 200_000;
            return Math.max(1, handler.getTankCapacity(0));
        }

        @Override
        public Level getManaReceiverLevel() {
            return this.be.getLevel();
        }

        @Override
        public BlockPos getManaReceiverPos() {
            return this.be.getBlockPos();
        }

        @Override
        public int getCurrentMana() {
            IFluidHandler handler = resolveFluidHandler();
            if (handler == null || handler.getTanks() <= 0) return 0;
            FluidStack fs = handler.getFluidInTank(0);
            return CurvyMagicMod.isManaFluid(fs) ? Math.max(0, fs.getAmount()) : 0;
        }

        @Override
        public boolean isFull() {
            return getCurrentMana() >= getMaxMana();
        }

        @Override
        public void receiveMana(int mana) {
            if (mana == 0) return;
            IO sideIO = resolveSideIO();
            if (mana > 0 && !sideIO.support(IO.IN)) return;
            if (mana < 0 && !sideIO.support(IO.OUT)) return;
            FluidTankCapabilityTrait ft = resolveManaTrait();
            IFluidHandler handler = ft != null ? ft.storages[0] : resolveFluidHandler();
            if (handler == null) return;
            int changed;
            if (mana > 0) {
                changed = handler.fill(CurvyMagicMod.manaStack(mana), IFluidHandler.FluidAction.EXECUTE);
            } else {
                FluidStack drained = handler.drain(CurvyMagicMod.manaStack(-mana), IFluidHandler.FluidAction.EXECUTE);
                changed = drained.isEmpty() ? 0 : drained.getAmount();
            }
            if (changed > 0 && ft != null) {
                ft.onContentsChanged();
            }
        }

        @Override
        public boolean canReceiveManaFromBursts() {
            return resolveSideIO().support(IO.IN);
        }
    }
}
