package o41i.uwu;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.TransferVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.iWireType;
import o41i.uwu.cap.FabricStack;
import o41i.uwu.cap.FabricStorage;
import o41i.uwu.cap.FabricWireType;
import org.jetbrains.annotations.Nullable;

public class UwuMod implements ModInitializer {

    @Override
    public void onInitialize() {
        UwuModCommon.init();

        UwuModCommon.WireTypes.ITEMS.register(() -> new FabricWireType<ItemStack, ItemVariant>() {
            @Override
            protected Storage<ItemVariant> getCap(Level level, BlockPos pos) {
                return ItemStorage.SIDED.find(level, pos, (Direction) null);
            }

            @Override
            protected FabricStorage<ItemStack, ItemVariant> impl(iSource<?> source, Storage<ItemVariant> storage) {
                return new FabricStorage<>(source, storage) {
                    @Override
                    protected iUniStack<ItemStack> create(Storage<ItemVariant> storage, StorageView<ItemVariant> view) {
                        return new FabricStack<>(storage, view) {
                            @Override
                            public ItemStack underlying() {
                                return view.getResource().toStack();
                            }

                            @Override
                            protected ItemVariant from(iUniStack<ItemStack> stack) {
                                return ItemVariant.of(stack.underlying());
                            }
                        };
                    }
                };
            }

            @Override
            public int color() {
                return 0;
            }
        });

        UwuModCommon.WireTypes.FLUIDS.register(() -> new FabricWireType<Fluid, FluidVariant>() {
            @Override
            public int color() {
                return 0;
            }

            @Override
            protected Storage<FluidVariant> getCap(Level level, BlockPos pos) {
                return FluidStorage.SIDED.find(level, pos, (Direction) null);
            }

            @Override
            protected FabricStorage<Fluid, FluidVariant> impl(iSource<?> source, Storage<FluidVariant> storage) {
                return new FabricStorage<>(source, storage) {
                    @Override
                    protected iUniStack<Fluid> create(Storage<FluidVariant> storage, StorageView<FluidVariant> view) {
                        return new FabricStack<>(storage, view) {
                            @Override
                            public Fluid underlying() {
                                return view.getResource().getFluid();
                            }

                            @Override
                            protected FluidVariant from(iUniStack<Fluid> stack) {
                                return FluidVariant.of(stack.underlying());
                            }
                        };
                    }
                };
            }
        });
    }
}
