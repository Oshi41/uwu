package o41i.uwu.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import o41i.uwu.api.wire.iWireBlockEntity;

public final class WireVisualCache {
    private WireVisualCache() {
    }

    public static void blockChanged(Level level, BlockPos pos) {
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) > 2) continue;
                    var target = pos.offset(x, y, z);
                    if (level.hasChunkAt(target) && level.getBlockEntity(target) instanceof iWireBlockEntity wire)
                        wire.invalidateVisibleParts();
                }
            }
        }
    }

    public static void chunkChanged(Level level, ChunkPos pos) {
        for (int x = pos.x - 1; x <= pos.x + 1; x++) {
            for (int z = pos.z - 1; z <= pos.z + 1; z++) {
                if (!(level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk))
                    continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof iWireBlockEntity wire) wire.invalidateVisibleParts();
                }
            }
        }
    }
}