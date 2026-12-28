package o41i.uwu.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.wire.iWireBlock;

import java.util.*;

/**
 * Rebuilds loaded wire components after a block or chunk change.
 *
 * <p>Seeds limit the traversal, but old network members are included when possible because
 * deleting a bridge removes the path needed to discover that components should split.</p>
 */
final class WireTopology {
    private final iNetworkManager manager;
    private final Map<ResourceLocation, WireRoutes> routes = new HashMap<>();
    private final Set<iNetwork> affected = new LinkedHashSet<>();
    private final Queue<BlockPos> pending = new ArrayDeque<>();

    WireTopology(iNetworkManager manager) {
        this.manager = manager;
    }

    // Visit every old member too. After a bridge disappears there is no path to the far side.
    private void include(iNetwork network) {
        if (!affected.add(network)) return;
        for (var source : network) {
            if (source instanceof BlockSource block && !network.faces(block).isEmpty())
                pending.add(BlockPos.of(block.get().asLong()));
        }
    }

    void rebuild(Set<BlockPos> seeds, Set<iNetwork> previous) {
        pending.addAll(seeds);
        previous.forEach(this::include);
        var parts = new ArrayList<Component>();
        while (!pending.isEmpty()) {
            var pos = pending.remove();
            for (var resource : manager.wireResources(pos)) {
                var routing = routes.computeIfAbsent(resource, key -> new WireRoutes(p -> manager.wireCell(p, key)));
                for (var face : routing.cell(pos).faces()) {
                    var start = new WireRoutes.Track(pos, face);
                    if (routing.visited(start)) continue;
                    var part = new Component(resource);
                    routing.walk(start, part::add);
                    parts.add(part);
                }
            }
        }

        // An old network can survive in only one component.  Give the largest part first
        // choice, preserving contiguous membership and preventing a single old network from
        // being duplicated across every resulting component.
        parts.sort(Comparator.comparingInt((Component part) -> part.wires.size()).reversed());
        var claimed = new HashMap<ResourceLocation, Set<iNetwork>>();
        var assignments = new LinkedHashMap<iNetwork, Map<ResourceLocation, Map<BlockSource, Set<Direction>>>>();
        var endpointAssignments = new HashMap<iNetwork, Set<BlockSource>>();
        var merged = new HashMap<iNetwork, iNetwork>();
        for (var part : parts) {
            var owners = new LinkedHashSet<iNetwork>();
            for (var network : part.owners) {
                while (merged.containsKey(network)) network = merged.get(network);
                owners.add(network);
            }
            part.owners.clear();
            part.owners.addAll(owners);
            var resourceClaims = claimed.computeIfAbsent(part.resource, ignored -> new HashSet<>());
            part.owners.removeAll(resourceClaims);
            if (part.owners.isEmpty()) {
                // A manually registered inventory may seed its first run, never bridge two runs.
                for (var endpoint : part.endpoints) {
                    for (var candidate : manager.fromSource(endpoint).toList()) {
                        if (!resourceClaims.contains(candidate) && !candidate.hasWires()) part.owners.add(candidate);
                    }
                    if (!part.owners.isEmpty()) break;
                }
            }
            if (part.owners.isEmpty())
                part.owners.add(Objects.requireNonNull(manager.create(part.wires.keySet().iterator().next().get())));
            var owner = manager.merge(part.owners);
            for (var previousOwner : part.owners) {
                if (previousOwner == owner) continue;
                merged.put(previousOwner, owner);
                var previousWires = assignments.remove(previousOwner);
                if (previousWires != null) previousWires.forEach((resource, wires) ->
                        assignments.computeIfAbsent(owner, ignored -> new HashMap<>()).computeIfAbsent(resource, ignored -> new LinkedHashMap<>()).putAll(wires));
                var previousEndpoints = endpointAssignments.remove(previousOwner);
                if (previousEndpoints != null)
                    endpointAssignments.computeIfAbsent(owner, ignored -> new LinkedHashSet<>()).addAll(previousEndpoints);
                claimed.values().forEach(set -> {
                    if (set.remove(previousOwner)) set.add(owner);
                });
            }
            resourceClaims.add(owner);
            assignments.computeIfAbsent(owner, ignored -> new HashMap<>()).computeIfAbsent(part.resource, ignored -> new LinkedHashMap<>()).putAll(part.wires);
            endpointAssignments.computeIfAbsent(owner, ignored -> new LinkedHashSet<>()).addAll(part.endpoints);
        }
        assignments.forEach((owner, wires) -> owner.reconcileResources(wires, endpointAssignments.get(owner)));
        affected.removeAll(assignments.keySet());
        affected.removeAll(merged.keySet());
        for (var orphan : affected) orphan.reconcileResources(Map.of(), Set.of());
        if (!parts.isEmpty()) manager.markDirty();
    }

    private final class Component {
        final ResourceLocation resource;
        final Map<BlockSource, Set<Direction>> wires = new LinkedHashMap<>();
        final Set<BlockSource> endpoints = new LinkedHashSet<>();
        final Set<iNetwork> owners = new LinkedHashSet<>();

        Component(ResourceLocation resource) {
            this.resource = resource;
        }

        void add(WireRoutes.Track track) {
            var source = new BlockSource(manager.level(), track.pos());
            wires.computeIfAbsent(source, ignored -> EnumSet.noneOf(Direction.class)).add(track.face());
            for (var owner : manager.fromSource(source).toList()) {
                include(owner);
                var faces = owner.faces(source, resource);
                if (faces.contains(track.face())) owners.add(owner);
            }
            track.contacts(pos -> {
                var state = manager.loadedState(pos);
                if (state != null && state.hasBlockEntity() && !iWireBlock.is(state))
                    endpoints.add(new BlockSource(manager.level(), pos));
            });
        }
    }
}
