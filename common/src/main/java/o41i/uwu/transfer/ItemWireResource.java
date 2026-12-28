package o41i.uwu.transfer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iWireResource;
import org.jetbrains.annotations.Nullable;

public final class ItemWireResource implements iWireResource<ItemStack> {
    public static final int COLOR = 0xE60B4F3A;
    private final ResourceLocation id = UwuModCommon.rc("item");

    @Override
    public ResourceLocation id() {
        return this.id;
    }

    @Override
    public int color() {
        return COLOR;
    }

    @Override
    public @Nullable iUniStorage<ItemStack> create(iSource<?> source) {
        var storage = UwuModCommon.Platform.itemStorage(source);
        return storage != null ? storage : ItemStackStorage.from(source);
    }
}
