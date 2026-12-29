package com.cmnh.curvymagic.bridge;

import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Combines multiple disjoint IFluidHandlers (for example, blocks like ArcaneGrid's
 * Arcane Controller that simultaneously accept Botania Mana and Ars Nouveau Source).
 */
public final class CompositeFluidHandler implements IFluidHandler {
    private final IFluidHandler[] handlers;
    private final int[] tankOffsets;
    private final int totalTanks;

    public CompositeFluidHandler(List<IFluidHandler> handlerList) {
        this.handlers = handlerList.toArray(new IFluidHandler[0]);
        this.tankOffsets = new int[this.handlers.length];
        int sum = 0;
        for (int i = 0; i < this.handlers.length; i++) {
            this.tankOffsets[i] = sum;
            sum += Math.max(0, this.handlers[i].getTanks());
        }
        this.totalTanks = sum;
    }

    private int handlerIndexForTank(int tank) {
        for (int i = this.handlers.length - 1; i >= 0; i--) {
            if (tank >= this.tankOffsets[i]) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public int getTanks() {
        return this.totalTanks;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank < 0 || tank >= this.totalTanks) return FluidStack.EMPTY;
        int idx = handlerIndexForTank(tank);
        return this.handlers[idx].getFluidInTank(tank - this.tankOffsets[idx]);
    }

    @Override
    public int getTankCapacity(int tank) {
        if (tank < 0 || tank >= this.totalTanks) return 0;
        int idx = handlerIndexForTank(tank);
        return this.handlers[idx].getTankCapacity(tank - this.tankOffsets[idx]);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (tank < 0 || tank >= this.totalTanks) return false;
        int idx = handlerIndexForTank(tank);
        return this.handlers[idx].isFluidValid(tank - this.tankOffsets[idx], stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return 0;
        int totalFilled = 0;
        int remaining = resource.getAmount();
        for (IFluidHandler h : this.handlers) {
            if (remaining <= 0) break;
            FluidStack attempt = resource.copyWithAmount(remaining);
            int filled = h.fill(attempt, action);
            if (filled > 0) {
                totalFilled += filled;
                remaining -= filled;
            }
        }
        return totalFilled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return FluidStack.EMPTY;
        int totalDrained = 0;
        int remaining = resource.getAmount();
        for (IFluidHandler h : this.handlers) {
            if (remaining <= 0) break;
            FluidStack drained = h.drain(resource.copyWithAmount(remaining), action);
            if (!drained.isEmpty()) {
                totalDrained += drained.getAmount();
                remaining -= drained.getAmount();
            }
        }
        return totalDrained > 0 ? resource.copyWithAmount(totalDrained) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        for (IFluidHandler h : this.handlers) {
            FluidStack drained = h.drain(maxDrain, action);
            if (!drained.isEmpty()) {
                return drained;
            }
        }
        return FluidStack.EMPTY;
    }
}
