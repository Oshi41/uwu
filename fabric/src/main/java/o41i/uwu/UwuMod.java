package o41i.uwu;

import net.fabricmc.api.ModInitializer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uwu.wire.WireEntity;

public class UwuMod implements ModInitializer {
    @Override
    public void onInitialize() {
        UwuModCommon.init();

        UwuModCommon.WireBlockEntity.register(() -> BlockEntityType.Builder
                .of(WireEntity::new, UwuModCommon.WireBlock.get())
                .build(null));
    }
}
