package o41i.uwu.cap;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.level.material.Fluid;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;

import java.util.ArrayList;
import java.util.Collection;

public class FabricFluidStorage implements iUniStorage<Fluid> {
    private final iSource<?> _source;
    private final ArrayList<iUniStack<Fluid>> _inventory = new ArrayList<>();

    public FabricFluidStorage(iSource<?> source, Storage<FluidVariant> storage) {
        _source = source;

        for (StorageView<FluidVariant> view : storage) {
            this._inventory.add(new iUniStack<>() {
                @Override
                public Fluid underlying() {
                    return view.getResource().getFluid();
                }

                @Override
                public long max() {
                    return view.getCapacity();
                }

                @Override
                public long amount() {
                    return view.getAmount();
                }

                @Override
                public boolean isEmpty() {
                    return view.isResourceBlank();
                }

                @Override
                public boolean canShrink() {
                    return storage.supportsExtraction() && this.amount() > 0;
                }

                @Override
                public long shrink(long amount) {
                    if (isEmpty()) return 0;
                    try (var transaction = Transaction.openOuter()) {
                        long moved = view.extract(view.getResource(), amount, transaction);
                        transaction.commit();
                        return moved;
                    }
                }

                @Override
                public boolean canGrow() {
                    return !isEmpty() && storage.supportsInsertion() && this.amount() < this.max();
                }

                @Override
                public long grow(long amount) {
                    if (isEmpty()) return 0;
                    try (var transaction = Transaction.openOuter()) {
                        long moved = storage.insert(view.getResource(), amount, transaction);
                        transaction.commit();
                        return moved;
                    }
                }
            });
        }
    }

    @Override
    public iSource<?> source() {
        return this._source;
    }

    @Override
    public Collection<iUniStack<Fluid>> inventory() {
        return this._inventory;
    }
}
