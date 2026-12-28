package o41i.uwu.cap;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import o41i.uwu.transfer.ItemSlotAccess;
import o41i.uwu.transfer.item.ItemStackStorage;

public final class NeoForgeItemStorage extends ItemStackStorage {
    public NeoForgeItemStorage(IItemHandler handler) {
        super(new ItemSlotAccess() {
            @Override
            public int size() {
                return handler.getSlots();
            }

            @Override
            public ItemStack get(int slot) {
                return handler.getStackInSlot(slot);
            }

            @Override
            public ItemStack extract(int slot, int amount, boolean simulate) {
                return handler.extractItem(slot, amount, simulate);
            }

            @Override
            public ItemStack insert(int slot, ItemStack stack, boolean simulate) {
                return handler.insertItem(slot, stack, simulate);
            }
        });
    }
}
