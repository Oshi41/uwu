package o41i.uwu.api.source;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

public class ItemStackSource extends iSource<ItemStack> {
    public static final String TYPE = "itemstack";

    private ItemStack identity;

    public ItemStackSource() {
        this(ItemStack.EMPTY);
    }

    public ItemStackSource(ItemStack stack) {
        identity = stack.copyWithCount(1);
        _ref.with(stack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(identity);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ItemStackSource other
                && ItemStack.isSameItemSameComponents(identity, other.identity);
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("type", TYPE);
        tag.put("item", get().saveOptional(registries));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        var result = ItemStack.parse(registries, tag.getCompound("item")).orElse(ItemStack.EMPTY);
        identity = result.copyWithCount(1);
        _ref.clear();
        this._ref.with(result);
    }
}
