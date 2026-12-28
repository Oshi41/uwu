package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import o41i.uwu.api.source.BlockSource;

import java.util.*;

import static o41i.uwu.wire.WireGeometry.isWire;

/**
 * Rebuilds loaded wire components after a block or chunk change.
 *
 * <p>Seeds limit the traversal, but old network members are included when possible because
 * deleting a bridge removes the path needed to discover that components should split.</p>
 */
final class WireTopology {
    private final NetworkManager manager;
    private final WireRoutes routes;
    private final Set<Network> affected = new LinkedHashSet<>();
    private final Queue<BlockPos> pending = new ArrayDeque<>();

    WireTopology(NetworkManager manager) {
        this.manager = manager;
        routes = new WireRoutes(manager::wireCell);
    }

    // Visit every old member too. After a bridge disappears there is no path to the far side.
    private void include(Network network) {
        if (!affected.add(network)) return;
        for (var source : network) {
            if (source instanceof BlockSource block && !network.faces(block).isEmpty())
                pending.add(BlockPos.of(block.get().asLong()));
        }
    }

    void rebuild(Set<BlockPos> seeds, Set<Network> previous) {
        pending.addAll(seeds);
        previous.forEach(this::include);
        var parts = new ArrayList<Component>();
        while (!pending.isEmpty()) {
            var pos = pending.remove();
            for (var face : routes.cell(pos).faces()) {
                var start = new WireRoutes.Track(pos, face);
                if (routes.visited(start)) continue;
                var part = new Component();
                routes.walk(start, part::add);
                parts.add(part);
            }
        }

        // An old network can survive in only one component.  Give the largest part first
        // choice, preserving contiguous membership and preventing a single old network from
        // being duplicated across every resulting component.
        parts.sort(Comparator.comparingInt((Component part) -> part.wires.size()).reversed());
        var claimed = new HashSet<Network>();
        for (var part : parts) {
            part.owners.removeAll(claimed);
            if (part.owners.isEmpty()) {
                // A manually registered inventory may seed its first run, never bridge two runs.
                for (var endpoint : part.endpoints) {
                    for (var candidate : manager.indexed(endpoint)) {
                        if (!claimed.contains(candidate) && !candidate.hasWires()) part.owners.add(candidate);
                    }
                    if (!part.owners.isEmpty()) break;
                }
            }
            var owner = part.owners.isEmpty()
                    ? manager.create(part.wires.keySet().iterator().next().get())
                    : manager.merge(part.owners);
            claimed.addAll(part.owners);
            claimed.add(owner);
            owner.reconcile(part.wires, part.endpoints);
        }
        affected.removeAll(claimed);
        for (var orphan : affected) orphan.reconcile(Map.of(), Set.of());
        if (!parts.isEmpty()) manager.setDirty();
    }

    private final class Component {
        final Map<BlockSource, Set<Direction>> wires = new LinkedHashMap<>();
        final Set<BlockSource> endpoints = new LinkedHashSet<>();
        final Set<Network> owners = new LinkedHashSet<>();

        void add(WireRoutes.Track track) {
            var source = new BlockSource(manager.level(), track.pos());
            wires.computeIfAbsent(source, ignored -> EnumSet.noneOf(Direction.class)).add(track.face());
            for (var owner : manager.indexed(source)) {
                include(owner);
                var faces = owner.faces(source);
                if (faces.isEmpty() || faces.contains(track.face())) owners.add(owner);
            }
            track.contacts(pos -> {
                var state = manager.loadedState(pos);
                if (state != null && state.hasBlockEntity() && !isWire(state))
                    endpoints.add(new BlockSource(manager.level(), pos));
            });
        }
    }
}
