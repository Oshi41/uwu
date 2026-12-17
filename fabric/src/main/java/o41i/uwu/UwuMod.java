package o41i.uwu;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.cap.FabricItemStorage;
import org.jetbrains.annotations.Nullable;

public class UwuMod implements ModInitializer {

    @Override
    public void onInitialize() {
        UwuModCommon.init();
        UwuModCommon.WireTypes.registry.register(UwuModCommon.rc("item"), () -> new iWireType<ItemStack>() {
            @Override
            public int color() {
                return 0;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(Entity entity) {
                if (entity instanceof Player player) {
                    var cap = PlayerInventoryStorage.of(player);
                    return new FabricItemStorage(iSource.of(player), cap);
                }
                return null;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(BlockEntity entity) {
                if (entity != null && entity.getLevel() != null) {
                    var cap = ItemStorage.SIDED.find(entity.getLevel(), entity.getBlockPos(), (Direction) null);
                    if (cap != null)
                        return new FabricItemStorage(iSource.of(entity), cap);
                }
                return null;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(Level level, BlockPos pos) {
                return null;
            }
        });
    }
}
