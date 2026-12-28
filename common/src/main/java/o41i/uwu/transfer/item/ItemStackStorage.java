package o41i.uwu.transfer.item;

import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.source.EntitySource;
import o41i.uwu.api.source.ItemStackSource;
import o41i.uwu.api.source.iSource;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.transfer.ItemSlotAccess;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class ItemStackStorage implements iUniStorage<ItemStack> {
    private final ItemSlotAccess slots;

    public ItemStackStorage(ItemSlotAccess slots) {
        this.slots = slots;
    }

    @Override
    public iWireResource<ItemStack> resource() {
        return UwuModCommon.ItemResource.get();
    }

    @Nullable
    public static ItemStackStorage from(iSource<?> source) {
        return switch (source) {
            case BlockSource block -> {
                var location = block.get();
                if (location == null || location.level() == null) yield null;
                BlockEntity entity = location.level().getBlockEntity(location);
                yield entity instanceof Container container ? of(container) : null;
            }
            case EntitySource<?> entitySource -> fromEntity(entitySource.get());
            case ItemStackSource item -> item.get() == null || item.get().isEmpty() ? null : of(item.get());
            default -> null;
        };
    }

    public static ItemStackStorage of(Container container) {
        return new ItemStackStorage(new ItemSlotAccess() {
            @Override
            public int size() {
                return container.getContainerSize();
            }

            @Override
            public ItemStack get(int slot) {
                return container.getItem(slot);
            }

            @Override
            public ItemStack extract(int slot, int amount, boolean simulate) {
                var existing = container.getItem(slot);
                if (existing.isEmpty() || amount <= 0) return ItemStack.EMPTY;
                int count = Math.min(amount, existing.getCount());
                if (simulate) return existing.copyWithCount(count);

                var extracted = container.removeItem(slot, count);
                if (!extracted.isEmpty()) container.setChanged();
                return extracted;
            }

            @Override
            public ItemStack insert(int slot, ItemStack offered, boolean simulate) {
                if (offered.isEmpty() || !container.canPlaceItem(slot, offered)) return offered;

                var existing = container.getItem(slot);
                if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, offered)) return offered;
                int limit = Math.min(container.getMaxStackSize(), offered.getMaxStackSize());
                if (!existing.isEmpty()) limit = Math.min(limit, existing.getMaxStackSize());
                int accepted = Math.min(offered.getCount(), Math.max(0, limit - existing.getCount()));
                if (accepted <= 0) return offered;

                if (!simulate) {
                    var updated = existing.isEmpty() ? offered.copyWithCount(accepted) : existing.copy();
                    if (!existing.isEmpty()) updated.grow(accepted);
                    container.setItem(slot, updated);
                    container.setChanged();
                }
                return offered.copyWithCount(offered.getCount() - accepted);
            }
        });
    }

    public static ItemStackStorage of(ItemStack stack) {
        return ofMutableStack(() -> stack, ignored -> {}, false);
    }

    public static ItemStackStorage of(ItemEntity entity) {
        return ofMutableStack(entity::getItem, entity::setItem, true);
    }

    private static ItemStackStorage ofMutableStack(Supplier<ItemStack> get, Consumer<ItemStack> set,
                                                   boolean replaceEmpty) {
        return new ItemStackStorage(new ItemSlotAccess() {
            @Override
            public int size() {
                return 1;
            }

            @Override
            public ItemStack get(int slot) {
                return slot == 0 ? get.get() : ItemStack.EMPTY;
            }

            @Override
            public ItemStack extract(int slot, int amount, boolean simulate) {
                var existing = get(slot);
                if (existing.isEmpty() || amount <= 0) return ItemStack.EMPTY;
                int count = Math.min(amount, existing.getCount());
                var extracted = existing.copyWithCount(count);
                if (!simulate) {
                    if (count == existing.getCount() && replaceEmpty) set.accept(ItemStack.EMPTY);
                    else {
                        existing.shrink(count);
                        if (replaceEmpty) set.accept(existing);
                    }
                }
                return extracted;
            }

            @Override
            public ItemStack insert(int slot, ItemStack offered, boolean simulate) {
                if (slot != 0 || offered.isEmpty()) return offered;
                var existing = get(0);
                if (existing.isEmpty()) {
                    if (!replaceEmpty) return offered;
                    int accepted = Math.min(offered.getCount(), offered.getMaxStackSize());
                    if (!simulate) {
                        set.accept(offered.copyWithCount(accepted));
                    }
                    return offered.copyWithCount(offered.getCount() - accepted);
                }
                if (!ItemStack.isSameItemSameComponents(existing, offered)) return offered;

                int accepted = Math.min(offered.getCount(),
                        Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                if (accepted <= 0) return offered;
                if (!simulate) {
                    existing.grow(accepted);
                    set.accept(existing);
                }
                return offered.copyWithCount(offered.getCount() - accepted);
            }
        });
    }

    private static ItemStackStorage fromEntity(@Nullable Entity entity) {
        if (entity instanceof ItemEntity itemEntity) return of(itemEntity);
        if (entity instanceof Player player) return of(player.getInventory());
        if (entity instanceof Container container) return of(container);
        return null;
    }

    @Override
    public List<iUniStack<ItemStack>> stacks() {
        var result = new ArrayList<iUniStack<ItemStack>>();
        for (int slot = 0; slot < slots.size(); slot++) {
            var stack = slots.get(slot);
            if (!stack.isEmpty()) result.add(new ItemStackUniStack(stack));
        }
        return List.copyOf(result);
    }

    @Override
    public ItemTransferResult extract(List<iUniStack<ItemStack>> toExtract, boolean simulate) {
        var transferred = new ArrayList<iUniStack<ItemStack>>();
        for (var request : toExtract) {
            var requested = request.underlying();
            if (requested.isEmpty() || request.amount() <= 0) continue;
            int remaining = (int) Math.min(request.amount(), Integer.MAX_VALUE);
            for (int slot = 0; slot < slots.size() && remaining > 0; slot++) {
                var existing = slots.get(slot);
                if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, requested)) continue;

                var extracted = slots.extract(slot, remaining, simulate);
                if (extracted.isEmpty()) continue;
                transferred.add(new ItemStackUniStack(extracted));
                remaining -= extracted.getCount();
            }
        }
        return new ItemTransferResult(transferred, simulate);
    }

    @Override
    public ItemTransferResult insert(List<iUniStack<ItemStack>> toInsert, boolean simulate) {
        var transferred = new ArrayList<iUniStack<ItemStack>>();
        for (var request : toInsert) {
            var requested = request.underlying();
            if (requested.isEmpty() || request.amount() <= 0) continue;
            int remaining = (int) Math.min(request.amount(), Integer.MAX_VALUE);
            for (int slot = 0; slot < slots.size() && remaining > 0; slot++) {
                var offered = requested.copyWithCount(remaining);
                var remainder = slots.insert(slot, offered, simulate);
                int accepted = offered.getCount() - remainder.getCount();
                if (accepted <= 0) continue;

                transferred.add(new ItemStackUniStack(offered.copyWithCount(accepted)));
                remaining -= accepted;
            }
        }
        return new ItemTransferResult(transferred, simulate);
    }
}
