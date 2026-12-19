package o41i.uwu;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import o41i.uwu.platform.NeoForgePlatformHelper;
import o41i.uwu.wire.WireEntity;

@Mod(UwuModCommon.MOD_ID)
public class UwuMod {
    public UwuMod(IEventBus eventBus) {
        ((NeoForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
        UwuModCommon.init();
    }

//        ((NeoForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
//        UwuModCommon.init();
//
//        UwuModCommon.WireTypes.ITEMS.register(() -> new iWireType<>() {
//            @Override
//            public int color() {
//                // todo green
//                return 0;
//            }
//
//            @Override
//            public @Nullable iUniStorage<ItemStack> create(Entity entity) {
//                if (entity != null) {
//                    var cap = entity.getCapability(Capabilities.ItemHandler.ENTITY);
//                    if (cap != null) {
//                        return new NeoForgeItemStorage(iSource.of(entity), cap);
//                    }
//                }
//
//                return null;
//            }
//
//
//            @Override
//            public @Nullable iUniStorage<ItemStack> create(Level level, BlockPos pos) {
//                if (level != null) {
//                    var cap = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, (Direction) null);
//                    if (cap != null) {
//                        return new NeoForgeItemStorage(iSource.of(level.getBlockEntity(pos)), cap);
//                    }
//                }
//
//                return null;
//            }
//        });
//
//        UwuModCommon.WireTypes.FLUIDS.register(() -> new iWireType<>() {
//            @Override
//            public int color() {
//                // todo implement
//                return 0;
//            }
//
//            @Override
//            public @Nullable iUniStorage<Fluid> create(Entity entity) {
//                if (entity != null) {
//                    var cap = entity.getCapability(Capabilities.FluidHandler.ENTITY, (Direction) null);
//                    if (cap != null) {
//                        return new NeoForgeFluidStorage(iSource.of(entity), cap);
//                    }
//                }
//
//                return null;
//            }
//
//            @Override
//            public @Nullable iUniStorage<Fluid> create(Level level, BlockPos pos) {
//                if (level != null) {
//                    var cap = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, (Direction) null);
//                    if (cap != null) {
//                        return new NeoForgeFluidStorage(iSource.of(level.getBlockEntity(pos)), cap);
//                    }
//                }
//
//                return null;
//            }
//        });
}
