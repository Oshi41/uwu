package o41i.uwu;

import net.fabricmc.api.ModInitializer;

public class UwuMod implements ModInitializer {

    @Override
    public void onInitialize() {
        UwuModCommon.init();

//        UwuModCommon.WireTypes.ITEMS.register(() -> new FabricWireType<ItemStack, ItemVariant>() {
//            @Override
//            protected Storage<ItemVariant> getCap(Level level, BlockPos pos) {
//                return ItemStorage.SIDED.find(level, pos, (Direction) null);
//            }
//
//            @Override
//            protected FabricStorage<ItemStack, ItemVariant> impl(iSource<?> source, Storage<ItemVariant> storage) {
//                return new FabricStorage<>(source, storage) {
//                    @Override
//                    protected iUniStack<ItemStack> create(Storage<ItemVariant> storage, StorageView<ItemVariant> view) {
//                        return new FabricStack<>(storage, view) {
//                            @Override
//                            public ItemStack underlying() {
//                                return view.getResource().toStack();
//                            }
//
//                            @Override
//                            protected ItemVariant from(iUniStack<ItemStack> stack) {
//                                return ItemVariant.of(stack.underlying());
//                            }
//                        };
//                    }
//                };
//            }
//
//            @Override
//            public int color() {
//                return 0;
//            }
//        });
//
//        UwuModCommon.WireTypes.FLUIDS.register(() -> new FabricWireType<Fluid, FluidVariant>() {
//            @Override
//            public int color() {
//                return 0;
//            }
//
//            @Override
//            protected Storage<FluidVariant> getCap(Level level, BlockPos pos) {
//                return FluidStorage.SIDED.find(level, pos, (Direction) null);
//            }
//
//            @Override
//            protected FabricStorage<Fluid, FluidVariant> impl(iSource<?> source, Storage<FluidVariant> storage) {
//                return new FabricStorage<>(source, storage) {
//                    @Override
//                    protected iUniStack<Fluid> create(Storage<FluidVariant> storage, StorageView<FluidVariant> view) {
//                        return new FabricStack<>(storage, view) {
//                            @Override
//                            public Fluid underlying() {
//                                return view.getResource().getFluid();
//                            }
//
//                            @Override
//                            protected FluidVariant from(iUniStack<Fluid> stack) {
//                                return FluidVariant.of(stack.underlying());
//                            }
//                        };
//                    }
//                };
//            }
//        });
    }
}
