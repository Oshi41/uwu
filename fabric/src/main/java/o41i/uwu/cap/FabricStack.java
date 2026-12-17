//package o41i.uwu.cap;
//
//import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
//import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
//import net.fabricmc.fabric.api.transfer.v1.storage.TransferVariant;
//import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
//import o41i.uwu.api_old.cap.iUniStack;
//
//import java.util.Objects;
//
//public abstract class FabricStack<T, TCap extends TransferVariant<?>> implements iUniStack<T> {
//    private final Storage<TCap> storage;
//    private final StorageView<TCap> view;
//
//    public FabricStack(Storage<TCap> storage, StorageView<TCap> view) {
//        this.storage = storage;
//        this.view = view;
//    }
//
//    protected abstract TCap from(iUniStack<T> stack);
//
//    @Override
//    public long max() {
//        return this.view.getCapacity();
//    }
//
//    @Override
//    public long amount() {
//        return this.view.getAmount();
//    }
//
//    @Override
//    public boolean isEmpty() {
//        return this.view.isResourceBlank();
//    }
//
//    @Override
//    public long extract(long amount, boolean simulate) {
//        if (!this.storage.supportsExtraction())
//            return 0;
//
//        if (this.isEmpty())
//            return 0;
//
//        if (!simulate) {
//            var tr = Transaction.openOuter();
//
//            try {
//                var result = this.storage.extract(this.view.getResource(), amount, tr);
//                tr.commit();
//                return result;
//            } catch (Exception e) {
//                tr.abort();
//            } finally {
//                tr.close();
//            }
//        }
//
//        return 0;
//    }
//
//    @Override
//    public long insert(iUniStack<T> resource, long amount, boolean simulate) {
//        if (!this.storage.supportsInsertion() || resource.isEmpty())
//            return 0;
//
//        if (this.amount() >= this.max())
//            return 0;
//
//        if (!this.isEmpty() && !resource.same(this))
//            return 0;
//
//        if (!simulate) {
//            var tr = Transaction.openOuter();
//
//            try {
//                var result = this.storage.insert(this.from(resource), amount, tr);
//                tr.commit();
//                return result;
//            } catch (Exception e) {
//                tr.abort();
//            } finally {
//                tr.close();
//            }
//        }
//
//        return 0;
//    }
//
//    @Override
//    public boolean same(iUniStack<? extends T> other) {
//        if (!Objects.equals(this.underlying(), other.underlying()))
//            return false;
//
//        if (other instanceof FabricStack<?, ?> stack) {
//            if (!this.view.getResource().componentsMatch(stack.view.getResource().getComponents()))
//                return false;
//        }
//
//        return true;
//    }
//}
