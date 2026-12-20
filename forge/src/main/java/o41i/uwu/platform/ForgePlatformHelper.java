package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import o41i.uwu.events.CreateRegistryEvent;
import o41i.uwu.events.RegisterItemEvent;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.cap.ForgeItemStorage;
import o41i.uwu.services.iPlatform;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class ForgePlatformHelper implements iPlatform {
    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public String platform() {
        return "Forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance) {
        return new RegisterItemEvent<>(FMLJavaModLoadingContext.get().getModEventBus(), registry, id, createInstance);
    }

    @Override
    public <T> Supplier<Registry<T>> createRegistry(ResourceKey<? extends Registry<T>> key) {
        return new CreateRegistryEvent<>(key);
    }

    @Override
    public @Nullable iUniStorage<ItemStack> itemStorage(iSource<?> source) {
        IItemHandler handler = null;
        if (source instanceof BlockSource block) {
            var location = block.get();
            if (location != null && location.level() != null) {
                var entity = location.level().getBlockEntity(location);
                if (entity != null) handler = entity.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
            }
        } else if (source instanceof EntitySource<?> entitySource) {
            var entity = entitySource.get();
            if (entity != null) handler = entity.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
        }
        return handler == null ? null : new ForgeItemStorage(handler);
    }
}
