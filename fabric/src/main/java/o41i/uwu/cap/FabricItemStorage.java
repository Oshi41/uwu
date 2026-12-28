package o41i.uwu.cap;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.transfer.item.ItemStackUniStack;
import o41i.uwu.transfer.item.ItemTransferResult;

import java.util.ArrayList;
import java.util.List;

public final class FabricItemStorage implements iUniStorage<ItemStack> {
    private final Storage<ItemVariant> storage;

    public FabricItemStorage(Storage<ItemVariant> storage) {
        this.storage = storage;
    }

    @Override
    public iWireResource<ItemStack> resource() {
        return UwuModCommon.ItemResource.get();
    }

    @Override
    public List<iUniStack<ItemStack>> stacks() {
        var result = new ArrayList<iUniStack<ItemStack>>();
        for (StorageView<ItemVariant> view : storage.nonEmptyViews()) {
            long amount = view.getAmount();
            if (amount > 0 && !view.isResourceBlank()) {
                result.add(new ItemStackUniStack(view.getResource().toStack((int) Math.min(amount, Integer.MAX_VALUE))));
            }
        }
        return List.copyOf(result);
    }

    @Override
    public ItemTransferResult extract(List<iUniStack<ItemStack>> toExtract, boolean simulate) {
        var transferred = new ArrayList<iUniStack<ItemStack>>();
        if (!storage.supportsExtraction()) return new ItemTransferResult(transferred, simulate);

        for (var request : toExtract) {
            var stack = request.underlying();
            if (stack.isEmpty() || request.amount() <= 0) continue;

            var transaction = Transaction.openOuter();
            try {
                long extracted = storage.extract(ItemVariant.of(stack),
                        Math.min(request.amount(), Integer.MAX_VALUE), transaction);
                if (!simulate) transaction.commit();
                if (extracted > 0) {
                    transferred.add(new ItemStackUniStack(stack.copyWithCount((int) extracted)));
                }
            } finally {
                transaction.close();
            }
        }
        return new ItemTransferResult(transferred, simulate);
    }

    @Override
    public ItemTransferResult insert(List<iUniStack<ItemStack>> toInsert, boolean simulate) {
        var transferred = new ArrayList<iUniStack<ItemStack>>();
        if (!storage.supportsInsertion()) return new ItemTransferResult(transferred, simulate);

        for (var request : toInsert) {
            var stack = request.underlying();
            if (stack.isEmpty() || request.amount() <= 0) continue;

            var transaction = Transaction.openOuter();
            try {
                long inserted = storage.insert(ItemVariant.of(stack),
                        Math.min(request.amount(), Integer.MAX_VALUE), transaction);
                if (!simulate) transaction.commit();
                if (inserted > 0) {
                    transferred.add(new ItemStackUniStack(stack.copyWithCount((int) inserted)));
                }
            } finally {
                transaction.close();
            }
        }
        return new ItemTransferResult(transferred, simulate);
    }
}
