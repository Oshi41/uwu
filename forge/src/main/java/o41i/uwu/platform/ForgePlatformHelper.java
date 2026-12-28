package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.items.IItemHandler;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.cap.ForgeFluidAdapter;
import o41i.uwu.cap.ForgeItemStorage;
import o41i.uwu.events.CreateRegistryEvent;
import o41i.uwu.events.RegisterItemEvent;
import o41i.uwu.services.iPlatform;
import o41i.uwu.transfer.fluid.FluidKey;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Supplier;

public class ForgePlatformHelper implements iPlatform {
    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerConfigReloadListener(Runnable listener) {
        FMLJavaModLoadingContext.get().getModEventBus().addListener((ModConfigEvent.Reloading event) -> {
            if (event.getConfig().getModId().equals(o41i.uwu.UwuModCommon.MOD_ID)) listener.run();
        });
    }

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

    @Override
    public @Nullable iUniStorage<FluidKey> fluidStorage(iSource<?> source) {
        IFluidHandler handler = null;
        if (source instanceof BlockSource block) {
            var location = block.get();
            if (location != null && location.level() != null) {
                var entity = location.level().getBlockEntity(location);
                if (entity != null) handler = entity.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
            }
        } else if (source instanceof EntitySource<?> entitySource) {
            var entity = entitySource.get();
            if (entity != null) handler = entity.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
        }
        return handler == null ? null : new ForgeFluidAdapter(handler);
    }
}
