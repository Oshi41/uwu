package o41i.uwu.services;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Supplier;

public interface IPlatformHelper {

    /**
     * Gets the name of the current platform
     *
     * @return The name of the current platform.
     */
    String loaderName();

    /**
     * Checks if a mod with the given id is loaded.
     *
     * @param modId The mod to check if it is loaded.
     * @return True if the mod is loaded, false otherwise.
     */
    boolean isModLoaded(String modId);

    /**
     * Check if the game is currently in a development environment.
     *
     * @return True if in a development environment, false otherwise.
     */
    boolean isDev();

    /**
     * Creating bnrand new registry and push it to BuiltinRegistries.REGISTRIES
     * @param name
     * @return
     * @param <T> -
     */
    <T> ResourceKey<? extends Registry<T>> createRegistry(String name);

    /**
     * Carefuylly register single object
     */
    <T> DataRef<T> register(ResourceKey<T> key, Supplier<T> createInstance);
}
