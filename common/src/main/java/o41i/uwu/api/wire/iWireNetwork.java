package o41i.uwu.api.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import o41i.uwu.api.cap.iUniStorage;
import o41i.uwu.api.wire.transfer.iTransfer;

import java.util.Collection;

/**
 * Represents a network of wires. Every single wire is part of a network.
 */
public interface iWireNetwork {
    // unique per whole server
    int id();

    // current active wires
    Collection<iWire<?>> wires();

    // storages attached to this network
    Collection<iUniStorage<?>> storages();

    // list of recent transfers
    Collection<iTransfer<?>> lastTransfers();

    // handling event on block update
    void onBlockUpdate(Level level, BlockPos pos);

    // handling event on chunk (un)load
    void onChunkChanged(Level level, ChunkPos chunk, boolean loaded);

    // handling tick event
    void tick();
}
