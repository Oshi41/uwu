package o41i.uwu;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import o41i.uwu.wire.WireEntity;

@Mod(UwuModCommon.MOD_ID)
public class UwuMod {
    public static IEventBus MOD_BUS;

    public UwuMod(IEventBus modBus) {
        MOD_BUS = modBus;
        UwuModCommon.init();

        UwuModCommon.WireBlockEntity.register(() -> BlockEntityType.Builder
                .of(WireEntity::new, UwuModCommon.WireBlock.get())
                .build(null));
    }
}
