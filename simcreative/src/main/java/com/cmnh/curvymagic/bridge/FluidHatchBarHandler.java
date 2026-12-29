package com.cmnh.curvymagic.bridge;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.lowdragmc.mbd2.common.machine.definition.config.event.MachineUIEvent;
import com.lowdragmc.mbd2.common.trait.ITrait;
import com.lowdragmc.mbd2.common.trait.fluid.FluidTankCapabilityTrait;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Handles direct fluid container fill/drain interactions when clicking the
 * {@code fluid_bar_click_zone} inside {@code cmnh:fluid_input_hatch}.
 *
 * <p>Operates directly on the hatch's internal {@code storages[0]} tank so
 * fluid filter rules (blocking virtual mana/source) remain enforced while
 * allowing players to both insert and extract fluids regardless of external
 * pipe {@code CapabilityIO = IO.IN} settings.</p>
 */
public final class FluidHatchBarHandler {
    public static final ResourceLocation FLUID_HATCH_ID =
        ResourceLocation.fromNamespaceAndPath("cmnh", "fluid_input_hatch");
    public static final String ID_CLICK_ZONE = "fluid_bar_click_zone";

    private static boolean registered = false;

    private FluidHatchBarHandler() {}

    public static void registerEvents() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(FluidHatchBarHandler::onMachineUI);
    }

    private static void onMachineUI(MachineUIEvent event) {
        MBDMachine machine = event.machine;
        UI ui = event.ui;
        if (machine == null || ui == null) return;
        if (!com.cmnh.curvymagic.sideconfig.HatchSideConfigManager.isFluidInputHatchId(machine.getDefinition().id())) return;

        ui.selectId(ID_CLICK_ZONE).findFirst().ifPresent(zone ->
            zone.addServerEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button != 0 && e.button != 1) return;
                if (!(event.player instanceof ServerPlayer sp)) return;
                handleClick(machine, sp, e.button);
            })
        );
    }

    private static void handleClick(MBDMachine machine, ServerPlayer sp, int button) {
        ItemStack carried = sp.containerMenu.getCarried();
        if (carried.isEmpty()) return;

        ITrait trait = machine.getTraitByName("fluid_in");
        if (!(trait instanceof FluidTankCapabilityTrait ft) || ft.storages == null || ft.storages.length == 0) {
            return;
        }
        IFluidHandler tank = ft.storages[0];
        if (tank == null) return;

        ItemStack single = carried.copyWithCount(1);
        FluidActionResult result;
        if (button == 1) {
            // Right-click: prioritize draining tank into container, fallback to emptying container into tank
            result = FluidUtil.tryFillContainer(single, tank, Integer.MAX_VALUE, sp, true);
            if (!result.isSuccess()) {
                result = FluidUtil.tryEmptyContainer(single, tank, Integer.MAX_VALUE, sp, true);
            }
        } else {
            // Left-click: prioritize emptying container into tank, fallback to draining tank into container
            result = FluidUtil.tryEmptyContainer(single, tank, Integer.MAX_VALUE, sp, true);
            if (!result.isSuccess()) {
                result = FluidUtil.tryFillContainer(single, tank, Integer.MAX_VALUE, sp, true);
            }
        }

        if (!result.isSuccess()) return;

        ItemStack out = result.getResult();
        if (carried.getCount() == 1) {
            sp.containerMenu.setCarried(out);
        } else {
            carried.shrink(1);
            sp.containerMenu.setCarried(carried);
            if (!out.isEmpty()) {
                ItemHandlerHelper.giveItemToPlayer(sp, out);
            }
        }

        ft.onContentsChanged();
        machine.notifyBlockUpdate();
        sp.containerMenu.broadcastChanges();
    }
}
