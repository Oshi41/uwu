//package o41i.uwu.cap;
//
//import net.minecraft.world.level.material.Fluid;
//import net.neoforged.neoforge.fluids.FluidStack;
//import net.neoforged.neoforge.fluids.capability.IFluidHandler;
//import o41i.uwu.api_old.cap.iSource;
//import o41i.uwu.api_old.cap.iUniStack;
//import o41i.uwu.api_old.cap.iUniStorage;
//
//import java.util.ArrayList;
//import java.util.List;
//import java.util.Objects;
//
//public class NeoForgeFluidStorage implements iUniStorage<Fluid> {
//    private final iSource<?> _source;
//    private final List<iUniStack<Fluid>> _inventory = new ArrayList<>();
//
//    public NeoForgeFluidStorage(iSource<?> source, IFluidHandler handler) {
//        _source = source;
//
//        var end = handler.getTanks();
//        for (int i = 0; i < end; i++) {
//            final var index = i;
//            this._inventory.add(new iUniStack<>() {
//                @Override
//                public Fluid underlying() {
//                    return handler.getFluidInTank(index).getFluid();
//                }
//
//                @Override
//                public long max() {
//                    return handler.getTankCapacity(index);
//                }
//
//                @Override
//                public long amount() {
//                    return handler.getFluidInTank(index).getAmount();
//                }
//
//                @Override
//                public boolean isEmpty() {
//                    return handler.getFluidInTank(index).isEmpty();
//                }
//
//                @Override
//                public long extract(long amount, boolean simulate) {
//                    if (isEmpty())
//                        return 0;
//
//                    var action = simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
//                    var result = handler.drain((int) amount, action);
//                    return result.getAmount();
//                }
//
//                @Override
//                public long insert(iUniStack<Fluid> resource, long amount, boolean simulate) {
//                    if (this.amount() >= this.max())
//                        return 0;
//
//                    var action = simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE;
//                    var stack = new FluidStack(resource.underlying(), (int) resource.amount());
//                    return handler.fill(stack, action);
//                }
//
//                @Override
//                public boolean same(iUniStack<? extends Fluid> other) {
//                    return Objects.equals(this.underlying(), other.underlying());
//                }
//            });
//        }
//    }
//
//    @Override
//    public iSource<?> source() {
//        return this._source;
//    }
//
//    @Override
//    public List<iUniStack<Fluid>> inventory() {
//        return this._inventory;
//    }
//}
