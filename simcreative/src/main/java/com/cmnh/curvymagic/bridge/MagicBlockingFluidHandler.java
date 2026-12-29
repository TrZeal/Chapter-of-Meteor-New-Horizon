package com.cmnh.curvymagic.bridge;

import com.cmnh.curvymagic.CurvyMagicMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Wraps ordinary fluid tanks/machines inside Curvy Pipes' FluidInv so that
 * internal virtual Mana and Source fluids can never be inserted into or
 * drained from normal fluid containers.
 */
public final class MagicBlockingFluidHandler implements IFluidHandler {
    private final IFluidHandler delegate;

    public MagicBlockingFluidHandler(IFluidHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public int getTanks() {
        return this.delegate.getTanks();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        FluidStack fs = this.delegate.getFluidInTank(tank);
        return CurvyMagicMod.isMagicFluid(fs) ? FluidStack.EMPTY : fs;
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.delegate.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (CurvyMagicMod.isMagicFluid(stack)) {
            return false;
        }
        return this.delegate.isFluidValid(tank, stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (CurvyMagicMod.isMagicFluid(resource)) {
            return 0;
        }
        return this.delegate.fill(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (CurvyMagicMod.isMagicFluid(resource)) {
            return FluidStack.EMPTY;
        }
        FluidStack drained = this.delegate.drain(resource, action);
        return CurvyMagicMod.isMagicFluid(drained) ? FluidStack.EMPTY : drained;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        FluidStack sim = this.delegate.drain(maxDrain, FluidAction.SIMULATE);
        if (CurvyMagicMod.isMagicFluid(sim)) {
            return FluidStack.EMPTY;
        }
        return this.delegate.drain(maxDrain, action);
    }
}
