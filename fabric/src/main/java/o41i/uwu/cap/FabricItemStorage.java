package o41i.uwu.cap;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;

import java.util.ArrayList;
import java.util.Collection;

public class FabricItemStorage implements iUniStorage<ItemStack> {
    private final iSource<?> _source;
    private final ArrayList<iUniStack<ItemStack>> _inventory = new ArrayList<>();

    public FabricItemStorage(iSource<?> source, Storage<ItemVariant> storage) {
        this._source = source;

        for (StorageView<ItemVariant> view : storage) {
            this._inventory.add(new iUniStack<>() {
                @Override
                public ItemStack underlying() {
                    return view.getResource().toStack();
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
                    return storage.extract(view.getResource(), amount, Transaction.openOuter());
                }

                @Override
                public boolean canGrow() {
                    return storage.supportsInsertion() && this.max() < this.amount();
                }

                @Override
                public long grow(long amount) {
                    return storage.insert(view.getResource(), amount, Transaction.openOuter());
                }
            });
        }
    }

    @Override
    public iSource<?> source() {
        return this._source;
    }

    @Override
    public Collection<iUniStack<ItemStack>> inventory() {
        return this._inventory;
    }
}
