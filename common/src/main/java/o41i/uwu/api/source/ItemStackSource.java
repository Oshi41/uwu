package o41i.uwu.api.source;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

public class ItemStackSource extends iSource<ItemStack> {
    public static final String TYPE = "itemstack";
    static {
        iSource.Loaders.put(TYPE, (tag, registries, server) -> {
            var r = new ItemStackSource();
            r.loadAdditional(tag, registries, server);
            return r;
        });
    }

    public ItemStackSource() {
        this(ItemStack.EMPTY);
    }

    public ItemStackSource(ItemStack stack) {
        this._ref.with(stack);
    }

    @Override
    public int hashCode() {
        return this.get().hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof iSource<?> other
                && other.get() instanceof ItemStack stack) {
            return ItemStack.isSameItemSameComponents(stack, this.get());
        }

        return false;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("type", TYPE);
        tag.put("item", this.get().save(registries, new CompoundTag()));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        var result = ItemStack.parse(registries, tag.getCompound("item")).orElse(ItemStack.EMPTY);
        this._ref.clear();
        this._ref.with(result);
    }
}
