package o41i.uwu.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

public interface iSource<T> {
    T owner();

    static <T extends Entity> iSource<T> fromEntity(T entity) {
        return new iSource<T>() {
            @Override
            public T owner() {
                return entity;
            }

            @Override
            public int hashCode() {
                return Objects.hash(
                        entity.getUUID(),
                        entity.getType()
                );
            }

            @Override
            public boolean equals(Object obj) {
                return obj instanceof iSource<?> other
                        && other.owner() instanceof Entity e
                        && Objects.equals(e.getType(), entity.getType())
                        && Objects.equals(e.getUUID(), entity.getUUID());
            }
        };
    }

    static <T extends BlockEntity> iSource<T> fromBlockEntity(T entity) {
        return new iSource<T>() {
            @Override
            public T owner() {
                return entity;
            }

            @Override
            public int hashCode() {
                return Objects.hash(
                        entity.getBlockPos(),
                        entity.getType(),
                        entity.getLevel().dimension()
                );
            }

            @Override
            public boolean equals(Object obj) {
                return obj instanceof iSource<?> other
                        && other.owner() instanceof BlockEntity e
                        && Objects.equals(e.getType(), entity.getType())
                        && Objects.equals(e.getBlockPos(), entity.getBlockPos())
                        && Objects.equals(e.getLevel().dimension(), entity.getLevel().dimension());
            }
        };
    }

    static iSource<ItemStack> fromStack(ItemStack item) {
        return new iSource<ItemStack>() {
            @Override
            public ItemStack owner() {
                return item;
            }

            @Override
            public int hashCode() {
                return Objects.hash(
                        item.getItem(),
                        item.getCount()
                );
            }

            @Override
            public boolean equals(Object obj) {
                return obj instanceof iSource<?> other
                        && other.owner() instanceof ItemStack i
                        && ItemStack.isSameItemSameComponents(i, item);
            }
        };
    }
}
