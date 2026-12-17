package o41i.uwu.cap;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import o41i.uwu.api.cap.iSource;
import o41i.uwu.api.cap.iUniStack;
import o41i.uwu.api.cap.iUniStorage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;

public class NeoForgeItemStorage implements iUniStorage<ItemStack> {
    private final iSource<?> _source;
    private final ArrayList<iUniStack<ItemStack>> _inventory;

    private static ArrayList<iUniStack<ItemStack>> createFrom(IItemHandler cap) {
        var res = new ArrayList<iUniStack<ItemStack>>();

        for (int i = 0; i < cap.getSlots(); i++) {
            final var index = i;
            res.add(new iUniStack<>() {
                @Override
                public ItemStack underlying() {
                    return cap.getStackInSlot(index);
                }

                @Override
                public long max() {
                    return cap.getSlotLimit(index);
                }

                @Override
                public long amount() {
                    return this.underlying().getCount();
                }

                @Override
                public boolean isEmpty() {
                    return this.underlying().isEmpty();
                }

                @Override
                public boolean canShrink() {
                    return !cap.extractItem(index, 1, true).isEmpty();
                }

                @Override
                public long shrink(long amount) {
                    return cap.extractItem(index, (int) amount, false).getCount();
                }

                @Override
                public boolean canGrow() {
                    return !cap.insertItem(index,
                            this.underlying().getItem().getDefaultInstance(),
                            true).isEmpty();
                }

                @Override
                public long grow(long amount) {
                    var toAdd = new ItemStack(this.underlying().getItem(), (int) amount);
                    return cap.insertItem(index, toAdd, false).getCount();
                }
            });
        }


        return res;
    }

    public NeoForgeItemStorage(iSource<?> src, IItemHandler cap) {
        this._source = Objects.requireNonNull(src);
        this._inventory = createFrom(Objects.requireNonNull(cap));
    }


    @Override
    public iSource<?> source() {
        return this._source;
    }

    @Override
    public Collection<iUniStack<ItemStack>> inventory() {
        return _inventory;
    }
}
