package o41i.uwu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.RegisterGameTestsEvent;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.cap.ForgeFluidStorage;
import o41i.uwu.cap.ForgeItemStorage;
import o41i.uwu.platform.ForgePlatformHelper;
import org.jetbrains.annotations.Nullable;

@Mod(UwuModCommon.MOD_ID)
public class UwuMod {

    public UwuMod() {
        var eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ((ForgePlatformHelper) UwuModCommon.Platform).bind(eventBus);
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
                    var cap = entity.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve();
                    if (cap.isPresent()) {
                        return new ForgeItemStorage(iSource.of(entity), cap.get());
                    }
                }

                return null;
            }

            @Override
            public @Nullable iUniStorage<ItemStack> create(BlockEntity entity) {
                if (entity != null && entity.getLevel() != null) {
                    var cap = entity.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve();
                    if (cap.isPresent()) {
                        return new ForgeItemStorage(iSource.of(entity), cap.get());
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
                // todo implement
                return 0;
            }

            @Override
            public @Nullable iUniStorage<Fluid> create(Entity entity) {
                return null;
            }

            @Override
            public @Nullable iUniStorage<Fluid> create(BlockEntity entity) {
                if (entity != null) {
                    var cap = entity.getCapability(ForgeCapabilities.FLUID_HANDLER).resolve();
                    if (cap.isEmpty()) {
                        cap = entity.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().map(x -> (IFluidHandler) x);
                    }

                    if (cap.isPresent()) {
                        return new ForgeFluidStorage(iSource.of(entity), cap.get());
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
