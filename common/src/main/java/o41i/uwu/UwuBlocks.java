package o41i.uwu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import o41i.uwu.api.registry.iRef;
import o41i.uwu.api.registry.iRegistry;
import o41i.uwu.registry.DataStorage;

public class UwuBlocks extends DataStorage<Block> {
    UwuBlocks() {
        super(iRegistry.createBuiltin(BuiltInRegistries.BLOCK));
    }

    public final iRef<Block> WIRE = register("wire");
}
