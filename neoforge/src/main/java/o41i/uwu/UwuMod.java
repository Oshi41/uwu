package o41i.uwu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.cap.NeoForgeFluidStorage;
import o41i.uwu.cap.NeoForgeItemStorage;
import o41i.uwu.platform.NeoForgePlatformHelper;
import org.jetbrains.annotations.Nullable;

@Mod(UwuModCommon.MOD_ID)
@GameTestHolder
public class UwuMod {
    public UwuMod(IEventBus eventBus) {
        ((NeoForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
        UwuModCommon.init();

        UwuModCommon.WireTypes.ITEMS.register(() -> new iWireType<>() {
            @Override
            public int color() {
                // todo green
                return 0;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(Entity entity) {
                if (entity != null) {
                    var cap = entity.getCapability(Capabilities.ItemHandler.ENTITY);
                    if (cap != null) {
                        return new NeoForgeItemStorage(iSource.of(entity), cap);
                    }
                }

                return null;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(BlockEntity entity) {
                if (entity != null && entity.getLevel() != null) {
                    var cap = entity.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, entity.getBlockPos(), (Direction) null);
                    if (cap != null) {
                        return new NeoForgeItemStorage(iSource.of(entity), cap);
                    }
                }

                return null;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(Level level, BlockPos pos) {
                return null;
            }
        });

        UwuModCommon.WireTypes.FLUIDS.register(() -> new iWireType<>() {
            @Override
            public int color() {
                // todo impl
                return 0;
            }

            @Override
            public @Nullable iUniStorage<Fluid> create(Entity entity) {
                return null;
            }

            @Override
            public @Nullable iUniStorage<Fluid> create(BlockEntity entity) {
                if (entity != null && entity.getLevel() != null) {
                    var cap = entity.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, entity.getBlockPos(), (Direction) null);
                    if (cap != null) {
                        return new NeoForgeFluidStorage(iSource.of(entity), cap);
                    }
                }

                return null;
            }

            @Override
            public @Nullable iUniStorage<Fluid> create(Level level, BlockPos pos) {
                return null;
            }
        });
    }
}
