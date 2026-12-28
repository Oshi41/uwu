package o41i.uwu.client;

import com.google.common.collect.Sets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.util.UwuUtils;
import o41i.uwu.wire.WireShape;

import java.util.*;

/**
 * Loaded, visible component for the probe. Retains no world, inventory handles or server state.
 */
record ClientNetwork(Map<BlockPos, List<WireShape>> wires, Map<BlockPos, VoxelShape> storages) {
    static final ClientNetwork EMPTY = new ClientNetwork(Map.of(), Map.of());

    Set<BlockPos> positions() {
        return Sets.union(wires.keySet(), storages.keySet());
    }

    static ClientNetwork capture(ClientLevel level, WireRoutes.Track selected, Vec3 center, double range) {
        var target = selected.pos();
        if (!UwuUtils.isChunkLoaded(level, target)) return EMPTY;
        var blockEntity = level.getBlockEntity(target);
        if (!iWireBlock.is(blockEntity)) return EMPTY;
        var faces = new HashMap<BlockPos, Set<Direction>>();
        var contacts = new HashSet<BlockPos>();
        WireRoutes.visitConnectedWithinRange(level, level.getBlockState(target).getBlock(), selected,
                center, range, track -> {
                    faces.computeIfAbsent(track.pos(), ignored -> EnumSet.noneOf(Direction.class)).add(track.face());
                    track.contacts(contacts::add);
                });

        var wires = new HashMap<BlockPos, List<WireShape>>();
        faces.forEach((pos, reached) -> {
            var member = level.getBlockEntity(pos);
            if (member instanceof iWireBlockEntity wireMember) {
                wires.put(pos, wireMember.visibleParts().stream()
                        .filter(part -> reached.contains(part.face())).toList());
            }
        });
        var storages = new HashMap<BlockPos, VoxelShape>();
        double rangeSquared = range * range;
        for (var pos : contacts) {
            if (faces.containsKey(pos)
                    || pos.getCenter().distanceToSqr(center) > rangeSquared
                    || !UwuUtils.isChunkLoaded(level, pos)) continue;
            var endpoint = level.getBlockEntity(pos);
            if (endpoint == null || iWireBlock.is(endpoint)) continue;
            var storage = UwuModCommon.wireStorages(new BlockSource(level, pos)).findFirst();
            if (storage.isPresent()) {
                storages.put(pos, level.getBlockState(pos).getShape(level, pos, CollisionContext.empty()));
            }
        }
        return new ClientNetwork(Map.copyOf(wires), Map.copyOf(storages));
    }
}
