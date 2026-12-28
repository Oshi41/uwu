package o41i.uwu.transfer.item;

import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.transfer.iWireResource;

public final class ItemStackUniStack implements iUniStack<ItemStack> {
    private final ItemStack stack;

    public ItemStackUniStack(ItemStack stack) {
        this.stack = stack.copy();
    }

    @Override
    public iWireResource<ItemStack> resource() {
        return UwuModCommon.ItemResource.get();
    }

    @Override
    public ItemStack underlying() {
        return stack.copy();
    }

    @Override
    public long amount() {
        return stack.getCount();
    }

    @Override
    public long max() {
        return stack.getMaxStackSize();
    }

    @Override
    public iUniStack<ItemStack> copy() {
        return new ItemStackUniStack(stack);
    }
}
