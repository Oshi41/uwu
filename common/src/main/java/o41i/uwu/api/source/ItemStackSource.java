package o41i.uwu.api.source;

import net.minecraft.world.item.ItemStack;

public record ItemStackSource(ItemStack stack) implements iSource<ItemStack> {
    public ItemStackSource {
        // The caller can change components after this source becomes a multimap key.
        stack = stack.copy();
    }

    @Override
    public ItemStack owner() {
        return stack;
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(this.owner());
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ItemStackSource other
                && ItemStack.isSameItemSameComponents(other.owner(), this.owner());
    }
}
