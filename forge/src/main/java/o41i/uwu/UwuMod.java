package o41i.uwu;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.fml.common.Mod;
import o41i.uwu.wire.WireEntity;

@Mod(UwuModCommon.MOD_ID)
public class UwuMod {

    public UwuMod() {
        UwuModCommon.init();

        UwuModCommon.WireBlockEntity.register(() -> BlockEntityType.Builder
                .of(WireEntity::new, UwuModCommon.WireBlock.get())
                .build(null));
    }
}
