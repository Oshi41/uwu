package o41i.uwu;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.HashMap;
import java.util.Map;

public class ModCommon {
    private final Map<ResourceKey<?>, WritableRegistry<?>> owned = new HashMap<>();

    private <T> WritableRegistry<T> createDraft(ResourceKey<Registry<T>> registry) {
        var key = registry;
        return (WritableRegistry<T>) this.owned.computeIfAbsent(key,
                _1 -> new MappedRegistry<>(key, Lifecycle.stable()));
    }
    private <T> WritableRegistry<T> createDraft(String name) {
        return createDraft(ResourceKey.createRegistryKey(Constants.rc(name)));
    }

    public final WritableRegistry<Item> ItemsRegistry = createDraft(Registries.ITEM);
    public final WritableRegistry<Block> BlocksRegistry = createDraft(Registries.BLOCK);
    public final WritableRegistry<BlockEntityType<?>> BlockEntityRegistry = createDraft(Registries.BLOCK_ENTITY_TYPE);
    public final WritableRegistry<CreativeModeTab> CreativeTabRegistry = createDraft(Registries.CREATIVE_MODE_TAB);


}
