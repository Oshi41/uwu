package o41i.uwu.cap;

import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.transfer.fluid.FluidKey;
import o41i.uwu.transfer.fluid.FluidTransferResult;
import o41i.uwu.transfer.fluid.FluidUniStack;

import java.util.ArrayList;
import java.util.List;

public final class NeoForgeFluidAdapter implements iUniStorage<FluidKey> {
    private static final long DROPLETS_PER_MB = 81;
    private final IFluidHandler handler;

    public NeoForgeFluidAdapter(IFluidHandler handler) {
        this.handler = handler;
    }

    @Override
    public iWireResource<FluidKey> resource() {
        return UwuModCommon.FluidResource.get();
    }

    @Override
    public List<iUniStack<FluidKey>> stacks() {
        var result = new ArrayList<iUniStack<FluidKey>>();
        for (int i = 0; i < handler.getTanks(); i++) {
            var stack = handler.getFluidInTank(i);
            if (!stack.isEmpty())
                result.add(new FluidUniStack(new FluidKey(stack.getFluid(), stack.getComponentsPatch()), stack.getAmount() * DROPLETS_PER_MB));
        }
        return List.copyOf(result);
    }

    @Override
    public FluidTransferResult extract(List<iUniStack<FluidKey>> requests, boolean simulate) {
        return transfer(requests, simulate, false);
    }

    @Override
    public FluidTransferResult insert(List<iUniStack<FluidKey>> requests, boolean simulate) {
        return transfer(requests, simulate, true);
    }

    private FluidTransferResult transfer(List<iUniStack<FluidKey>> requests, boolean simulate, boolean insert) {
        var result = new ArrayList<iUniStack<FluidKey>>();
        var action = simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
        for (var request : requests) {
            int amount = (int) Math.min(Integer.MAX_VALUE, Math.max(0, request.amount() / DROPLETS_PER_MB));
            if (amount == 0) continue;
            var key = request.underlying();
            if (key.forgeTag() != null) continue;
            var stack = new FluidStack(BuiltInRegistries.FLUID.wrapAsHolder(key.fluid()), amount, key.components());
            int moved = insert ? handler.fill(stack, action) : handler.drain(stack, action).getAmount();
            if (moved > 0) result.add(new FluidUniStack(key, moved * DROPLETS_PER_MB));
        }
        return new FluidTransferResult(result, simulate);
    }
}