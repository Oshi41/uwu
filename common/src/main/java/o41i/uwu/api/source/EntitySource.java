package o41i.uwu.api.source;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Objects;
import java.util.UUID;

public class EntitySource<T extends Entity> extends iSource<T> {
    public static final String TYPE = "entity";
    static {
        iSource.Loaders.put(TYPE, (tag, registries, server) -> {
            var r = new EntitySource<>();
            r.loadAdditional(tag, registries, server);
            return r;
        });
    }

    private UUID uuid;
    private EntityType<?> type;

    public EntitySource(T entity) {
        this.uuid = entity.getUUID();
        this.type = entity.getType();
        this._ref.with(entity);
    }

    public EntitySource() {
    }

    @Override
    public int hashCode() {
        return Objects.hash(uuid, type);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof EntitySource<?> es) {
            return Objects.equals(uuid, es.uuid)
                    && Objects.equals(type, es.type);
        }

        if (obj instanceof iSource<?> other
                && other.get() instanceof Entity e) {
            return Objects.equals(uuid, e.getUUID())
                    && Objects.equals(type, e.getType());
        }

        return false;
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("type", TYPE);
        tag.putUUID("uuid", uuid);
        tag.putString("entity", type.toString());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries, MinecraftServer server) {
        uuid = tag.getUUID("uuid");
        type = EntityType.byString(tag.getString("entity"))
                .orElseThrow(() -> new IllegalStateException("Unknown entity type: " + tag.getString("type")));

        this._ref.clear();
        this._ref.with(() -> {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(uuid) instanceof Entity e
                        && Objects.equals(e.getType(), type)) {
                    return (T) e;
                }
            }

            return null;
        });
    }
}
