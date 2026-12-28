package o41i.uwu.client;

import com.google.common.collect.Sets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.wire.WireEntity;
import o41i.uwu.wire.WireShape;

import java.util.*;

/** Loaded, visible component for the probe. Retains no world, inventory handles or server state. */
record ClientNetwork(Map<BlockPos, List<WireShape>> wires, Map<BlockPos, VoxelShape> storages) {
    static final ClientNetwork EMPTY = new ClientNetwork(Map.of(), Map.of());

    Set<BlockPos> positions() {
        return Sets.union(wires.keySet(), storages.keySet());
    }

    static ClientNetwork capture(ClientLevel level, BlockPos target, Vec3 point) {
        if (!level.hasChunkAt(target) || !(level.getBlockEntity(target) instanceof WireEntity wire)) return EMPTY;
        var state = wire.getBlockState();
        var offset = point.subtract(target.getCenter());
        var face = MultifaceBlock.availableFaces(state).stream()
                .max(Comparator.comparingDouble(side -> offset.dot(Vec3.atLowerCornerOf(side.getNormal()))))
                .orElse(null);
        if (face == null) return EMPTY;

        var faces = new HashMap<BlockPos, Set<Direction>>();
        var contacts = new HashSet<BlockPos>();
        WireRoutes.visitConnected(level, state.getBlock(), new WireRoutes.Track(target, face), track -> {
            faces.computeIfAbsent(track.pos(), ignored -> EnumSet.noneOf(Direction.class)).add(track.face());
            track.contacts(contacts::add);
        });

        var wires = new HashMap<BlockPos, List<WireShape>>();
        faces.forEach((pos, reached) -> {
            if (level.getBlockEntity(pos) instanceof WireEntity member) {
                wires.put(pos, member.visibleParts().stream().filter(part -> reached.contains(part.face())).toList());
            }
        });
        var storages = new HashMap<BlockPos, VoxelShape>();
        for (var pos : contacts) {
            if (faces.containsKey(pos) || !level.hasChunkAt(pos)) continue;
            var endpoint = level.getBlockEntity(pos);
            if (endpoint == null || endpoint instanceof WireEntity) continue;
            if (UwuModCommon.wireStorages(new BlockSource(level, pos)).findAny().isPresent())
                storages.put(pos, level.getBlockState(pos).getShape(level, pos, CollisionContext.empty()));
        }
        return new ClientNetwork(Map.copyOf(wires), Map.copyOf(storages));
    }
}
