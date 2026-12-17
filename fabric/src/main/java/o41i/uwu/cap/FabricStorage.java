//package o41i.uwu.cap;
//
//import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
//import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
//import net.fabricmc.fabric.api.transfer.v1.storage.TransferVariant;
//import o41i.uwu.api_old.cap.iSource;
//import o41i.uwu.api_old.cap.iUniStack;
//import o41i.uwu.api_old.cap.iUniStorage;
//
//import java.util.ArrayList;
//import java.util.List;
//
//public abstract class FabricStorage<T, TCap extends TransferVariant<?>> implements iUniStorage<T> {
//    private final iSource<?> source;
//    private final List<iUniStack<T>> inventory = new ArrayList<>();
//
//    public FabricStorage(iSource<?> source, Storage<TCap> storage) {
//        this.source = source;
//
//        for (var view : storage) {
//            inventory.add(this.create(storage, view));
//        }
//    }
//
//    protected abstract iUniStack<T> create(Storage<TCap> storage, StorageView<TCap> view);
//
//    @Override
//    public iSource<?> source() {
//        return this.source;
//    }
//
//    @Override
//    public List<iUniStack<T>> inventory() {
//        return this.inventory;
//    }
//}
