package o41i.uwu.cap;

import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class NeoForgeFluidStorage implements iUniStorage<Fluid> {
    private final iSource<?> _source;
    private final List<iUniStack<Fluid>> _inventory = new ArrayList<>();

    public NeoForgeFluidStorage(iSource<?> source, IFluidHandler handler) {
        _source = source;

        var max = handler.getTanks();
        for (int i = 0; i < max; i++) {
            final var index = i;
            this._inventory.add(new iUniStack<>() {
                @Override
                public Fluid underlying() {
                    return handler.getFluidInTank(index).getFluid();
                }

                @Override
                public long max() {
                    return handler.getTankCapacity(index);
                }

                @Override
                public long amount() {
                    return handler.getFluidInTank(index).getAmount();
                }

                @Override
                public boolean isEmpty() {
                    return handler.getFluidInTank(index).isEmpty();
                }

                @Override
                public boolean canShrink() {
                    return handler.drain(1, IFluidHandler.FluidAction.SIMULATE).getAmount() > 0;
                }

                @Override
                public long shrink(long amount) {
                    return handler.drain((int) amount, IFluidHandler.FluidAction.EXECUTE).getAmount();
                }

                @Override
                public boolean canGrow() {
                    return !isEmpty() && amount() < max()
                            && handler.fill(new FluidStack(underlying(), 1), IFluidHandler.FluidAction.SIMULATE) > 0;
                }

                @Override
                public long grow(long amount) {
                    return handler.fill(new FluidStack(this.underlying(), (int) amount), IFluidHandler.FluidAction.EXECUTE);
                }
            });
        }
    }

    @Override
    public iSource<?> source() {
        return _source;
    }

    @Override
    public Collection<iUniStack<Fluid>> inventory() {
        return _inventory;
    }
}
