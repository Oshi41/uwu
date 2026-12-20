package o41i.uwu.api.source;

import net.minecraft.world.entity.Entity;

import java.util.Objects;

public record EntitySource<T extends Entity>(T src) implements iSource<T> {

    @Override
    public T owner() {
        return src;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.owner().getUUID(), this.owner().getType());
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof iSource<?> other
                && other.owner() instanceof Entity e
                && Objects.equals(e.getUUID(), this.owner().getUUID())
                && Objects.equals(e.getType(), this.owner().getType());
    }
}
