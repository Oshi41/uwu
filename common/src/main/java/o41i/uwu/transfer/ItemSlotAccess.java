package o41i.uwu.transfer;

import net.minecraft.world.item.ItemStack;

public interface ItemSlotAccess {
    int size();

    ItemStack get(int slot);

    ItemStack extract(int slot, int amount, boolean simulate);

    ItemStack insert(int slot, ItemStack stack, boolean simulate);
}
