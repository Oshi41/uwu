package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.registry.DataStorage;

public class UwuBlockEntities extends DataStorage<BlockEntityType<?>> {
    UwuBlockEntities() {
        super(iRegistry.createBuiltin(BuiltInRegistries.BLOCK_ENTITY_TYPE));
    }

    public final iRef<BlockEntityType<?>> WIRE = register("wire");
}
