package o41i.uwu.transfer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iWireResource;
import org.jetbrains.annotations.Nullable;

public final class ItemWireResource implements iWireResource<ItemStack> {
    @Override
    public ResourceLocation id() {
        return UwuModCommon.rc("item");
    }

    @Override
    public @Nullable iUniStorage<ItemStack> create(iSource<?> source) {
        var storage = UwuModCommon.Platform.itemStorage(source);
        return storage != null ? storage : ItemStackStorage.from(source);
    }
}
