//package o41i.uwu.cap;
//
//import net.minecraft.world.item.ItemStack;
//import net.neoforged.neoforge.items.IItemHandler;
//import o41i.uwu.api_old.cap.iSource;
//import o41i.uwu.api_old.cap.iUniStack;
//import o41i.uwu.api_old.cap.iUniStorage;
//
//import java.util.ArrayList;
//import java.util.List;
//
//public class NeoForgeItemStorage implements iUniStorage<ItemStack> {
//    private final iSource<?> _source;
//    private final List<iUniStack<ItemStack>> _inventory = new ArrayList<>();
//
//    public NeoForgeItemStorage(iSource<?> source, IItemHandler handler) {
//        _source = source;
//
//        var end = handler.getSlots();
//        for (int i = 0; i < end; i++) {
//            final var index = i;
//            _inventory.add(new iUniStack<>() {
//                @Override
//                public ItemStack underlying() {
//                    return handler.getStackInSlot(index);
//                }
//
//                @Override
//                public long max() {
//                    return handler.getSlotLimit(index);
//                }
//
//                @Override
//                public long amount() {
//                    return handler.getStackInSlot(index).getCount();
//                }
//
//                @Override
//                public boolean isEmpty() {
//                    return handler.getStackInSlot(index).isEmpty();
//                }
//
//                @Override
//                public long extract(long amount, boolean simulate) {
//                    if (this.isEmpty())
//                        return 0;
//
//                    return handler.extractItem(index, (int) amount, simulate).getCount();
//                }
//
//                @Override
//                public long insert(iUniStack<ItemStack> resource, long amount, boolean simulate) {
//                    if (this.amount() >= this.max())
//                        return 0;
//
//                    return handler.insertItem(index, resource.underlying(), simulate).getCount();
//                }
//
//                @Override
//                public boolean same(iUniStack<? extends ItemStack> other) {
//                    return ItemStack.isSameItem(this.underlying(), other.underlying());
//                }
//            });
//        }
//    }
//
//    @Override
//    public iSource<?> source() {
//        return this._source;
//    }
//
//    @Override
//    public List<iUniStack<ItemStack>> inventory() {
//        return this._inventory;
//    }
//}
