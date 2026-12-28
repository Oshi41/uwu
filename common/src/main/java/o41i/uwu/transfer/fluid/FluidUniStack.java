package o41i.uwu.transfer.fluid;

import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.transfer.iWireResource;

// Amounts are droplets: 81,000 per bucket and 81 per millibucket.
public record FluidUniStack(FluidKey underlying, long amount) implements iUniStack<FluidKey> {
    @Override
    public iWireResource<FluidKey> resource() {
        return UwuModCommon.FluidResource.get();
    }

    @Override
    public long max() {
        return Long.MAX_VALUE;
    }

    @Override
    public iUniStack<FluidKey> copy() {
        return new FluidUniStack(underlying, amount);
    }
}