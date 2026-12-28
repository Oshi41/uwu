package o41i.uwu.cap;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.transfer.fluid.FluidKey;
import o41i.uwu.transfer.fluid.FluidTransferResult;
import o41i.uwu.transfer.fluid.FluidUniStack;

import java.util.ArrayList;
import java.util.List;

public final class FabricFluidStorage implements iUniStorage<FluidKey> {
    private final Storage<FluidVariant> storage;

    public FabricFluidStorage(Storage<FluidVariant> storage) {
        this.storage = storage;
    }

    @Override
    public iWireResource<FluidKey> resource() {
        return UwuModCommon.FluidResource.get();
    }

    @Override
    public List<iUniStack<FluidKey>> stacks() {
        var result = new ArrayList<iUniStack<FluidKey>>();
        for (var view : storage.nonEmptyViews()) {
            var variant = view.getResource();
            if (!variant.isBlank() && view.getAmount() > 0) {
                result.add(new FluidUniStack(new FluidKey(variant.getFluid(), variant.getComponents()), view.getAmount()));
            }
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
        try (var transaction = Transaction.openOuter()) {
            for (var request : requests) {
                if (request.amount() <= 0) continue;
                var key = request.underlying();
                if (key.forgeTag() != null) continue;
                var variant = FluidVariant.of(key.fluid(), key.components());
                long amount = insert ? storage.insert(variant, request.amount(), transaction)
                        : storage.extract(variant, request.amount(), transaction);
                if (amount > 0) result.add(new FluidUniStack(key, amount));
            }
            if (!simulate) transaction.commit();
        }
        return new FluidTransferResult(result, simulate);
    }
}