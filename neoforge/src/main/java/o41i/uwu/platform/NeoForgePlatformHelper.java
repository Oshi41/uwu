package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import o41i.uwu.UwuMod;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.ItemStackSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.cap.NeoForgeFluidAdapter;
import o41i.uwu.cap.NeoForgeItemStorage;
import o41i.uwu.events.CreateRegistryEvent;
import o41i.uwu.events.RegisterItemEvent;
import o41i.uwu.services.iPlatform;
import o41i.uwu.transfer.fluid.FluidKey;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Supplier;

public class NeoForgePlatformHelper implements iPlatform {

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerConfigReloadListener(Runnable listener) {
        UwuMod.MOD_BUS.addListener((ModConfigEvent.Reloading event) -> {
            if (event.getConfig().getModId().equals(o41i.uwu.UwuModCommon.MOD_ID)) listener.run();
        });
    }

    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    public String platform() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public <T, V extends T> Supplier<V> register(Supplier<Registry<T>> registry, ResourceLocation id, Supplier<V> createInstance) {
        return new RegisterItemEvent<>(registry, id, createInstance);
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
                handler = location.level().getCapability(Capabilities.ItemHandler.BLOCK, location, null);
            }
        } else if (source instanceof EntitySource<?> entitySource) {
            var entity = entitySource.get();
            if (entity != null) handler = entity.getCapability(Capabilities.ItemHandler.ENTITY);
        } else if (source instanceof ItemStackSource item) {
            var stack = item.get();
            if (stack != null) handler = stack.getCapability(Capabilities.ItemHandler.ITEM);
        }
        return handler == null ? null : new NeoForgeItemStorage(handler);
    }

    @Override
    public @Nullable iUniStorage<FluidKey> fluidStorage(iSource<?> source) {
        IFluidHandler handler = null;
        if (source instanceof BlockSource block) {
            var location = block.get();
            if (location != null && location.level() != null) {
                handler = location.level().getCapability(Capabilities.FluidHandler.BLOCK, location, null);
            }
        } else if (source instanceof EntitySource<?> entitySource) {
            var entity = entitySource.get();
            if (entity != null) handler = entity.getCapability(Capabilities.FluidHandler.ENTITY, null);
        } else if (source instanceof ItemStackSource item) {
            var stack = item.get();
            if (stack != null) handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        }
        return handler == null ? null : new NeoForgeFluidAdapter(handler);
    }
}
