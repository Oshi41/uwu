//package o41i.uwu.cap;
//
//import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
//import net.fabricmc.fabric.api.transfer.v1.storage.TransferVariant;
//import net.minecraft.core.BlockPos;
//import net.minecraft.world.entity.Entity;
//import net.minecraft.world.level.Level;
//import net.minecraft.world.level.block.entity.BlockEntity;
//import o41i.uwu.api_old.cap.iSource;
//import o41i.uwu.api_old.cap.iUniStorage;
//import o41i.uwu.api_old.wire.iWireType;
//import org.jetbrains.annotations.Nullable;
//
//public abstract class FabricWireType<T, TCap extends TransferVariant<?>> implements iWireType<T> {
//
//    protected Storage<TCap> getCap(BlockEntity entity) {
//        if (entity != null && entity.getLevel() != null)
//            return this.getCap(entity.getLevel(), entity.getBlockPos());
//
//        return null;
//    }
//
//    protected Storage<TCap> getCap(Entity entity) {
//        if (entity != null && entity.level() != null)
//            return this.getCap(entity.level(), entity.blockPosition());
//
//        return null;
//    }
//
//    protected abstract Storage<TCap> getCap(Level level, BlockPos pos);
//
//    protected abstract FabricStorage<T, TCap> impl(iSource<?> source, Storage<TCap> storage);
//
//    @Override
//    public @Nullable iUniStorage<T> create(Entity entity) {
//        if (entity != null) {
//            var cap = this.getCap(entity);
//            if (cap != null) {
//                return this.impl(iSource.of(entity), cap);
//            }
//        }
//        return null;
//    }
//
//    @Override
//    public @Nullable iUniStorage<T> create(BlockEntity entity) {
//        if (entity != null) {
//            var cap = this.getCap(entity);
//            if (cap != null) {
//                return this.impl(iSource.of(entity), cap);
//            }
//        }
//        return null;
//    }
//
//    @Override
//    public @Nullable iUniStorage<T> create(Level level, BlockPos pos) {
//        if (level != null) {
//            var cap = this.getCap(level, pos);
//            if (cap != null) {
//                return this.impl(null, cap);
//            }
//        }
//        return null;
//    }
//}
