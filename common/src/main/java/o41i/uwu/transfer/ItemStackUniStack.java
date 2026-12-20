package o41i.uwu.transfer;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.api.iUniStack;

public final class ItemStackUniStack implements iUniStack<ItemStack> {
    private final ItemStack stack;

    public ItemStackUniStack(ItemStack stack) {
        this.stack = stack.copy();
    }

    @Override
    public ResourceLocation resourceId() {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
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
