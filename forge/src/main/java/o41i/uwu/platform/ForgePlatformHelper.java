package o41i.uwu.platform;

import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.NewRegistryEvent;
import net.minecraftforge.registries.RegistryBuilder;
import o41i.uwu.Constants;
import o41i.uwu.services.IPlatformHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;

public class ForgePlatformHelper implements IPlatformHelper {

    @Override
    public String loaderName() {
        return "Forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public boolean isDev() {
        return !FMLLoader.isProduction();
    }

    @Override
    public <T> WritableRegistry<T> createRegistry(ResourceKey<? extends Registry<T>> key) {
        // todo can return WritableRegistry only after NewRegistryEvent fired
        // todo that means we can skip lots of registry creation before registry

        var result = DeferredRegister.create(key, Constants.MOD_ID);

        result.makeRegistry()

        return result;
    }
}
