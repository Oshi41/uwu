package o41i.uwu.network;

import com.google.common.collect.ImmutableListMultimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.NetworkKey;
import o41i.uwu.api.network.iRoutes;
import o41i.uwu.api.source.iSource;
import o41i.uwu.wire.WireGeometry.Cell;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

/** Index shared component lists, never the quadratic set of directed pairs. */
final class NetworkRoutes implements iRoutes {
    private record Membership(int order, List<List<Endpoint>> components) {}

    private final NetworkKey network;
    private final Map<Endpoint, Membership> members = new LinkedHashMap<>();
    private final Comparator<Endpoint> selectionOrder = Comparator.comparingInt(endpoint -> members.get(endpoint).order());
    private final ImmutableListMultimap<iSource<?>, Endpoint> bySource;
    private final ImmutableListMultimap<iUniStorage<?>, Endpoint> byStorage;
    private final ImmutableListMultimap<ResourceLocation, Endpoint> byResource;

    // Terminals arrive in selection order. A terminal may touch several disjoint components.
    NetworkRoutes(NetworkKey network, Function<ResourceLocation, WireRoutes> geometries, Map<BlockPos, List<Endpoint>> terminals) {
        this.network = network;
        for (var endpoints : terminals.values()) {
            for (var endpoint : endpoints) {
                members.put(endpoint, new Membership(members.size(), new ArrayList<>()));
            }
        }
        for (var resource : members.keySet().stream().map(endpoint -> endpoint.storage().resource().id()).distinct().toList()) {
            var geometry = geometries.apply(resource);
            for (var pos : terminals.keySet()) {
                collect(pos, geometry, terminals, resource);
                for (var side : Direction.values()) collect(pos.relative(side), geometry, terminals, resource);
            }
        }

        var sources = ImmutableListMultimap.<iSource<?>, Endpoint>builder();
        var storages = ImmutableListMultimap.<iUniStorage<?>, Endpoint>builder();
        var resources = ImmutableListMultimap.<ResourceLocation, Endpoint>builder();
        for (var endpoint : members.keySet()) {
            sources.put(endpoint.source(), endpoint);
            storages.put(endpoint.storage(), endpoint);
            resources.put(endpoint.storage().resource().id(), endpoint);
        }
        bySource = sources.build();
        byStorage = storages.build();
        byResource = resources.build();
    }

    static NetworkRoutes empty(NetworkKey network) {
        return new NetworkRoutes(network, resource -> new WireRoutes(pos -> Cell.CLOSED), Map.of());
    }

    private void collect(BlockPos pos, WireRoutes geometry, Map<BlockPos, List<Endpoint>> terminals, ResourceLocation resource) {
        for (var face : geometry.cell(pos).faces()) {
            var start = new WireRoutes.Track(pos, face);
            if (geometry.visited(start)) continue;
            var component = new HashSet<Endpoint>();
            geometry.walk(start, track -> track.contacts(contact ->
                    terminals.getOrDefault(contact, List.of()).stream().filter(endpoint -> resource.equals(endpoint.storage().resource().id())).forEach(component::add)));
            var compatible = new HashMap<ResourceLocation, List<Endpoint>>();
            for (var endpoint : component) {
                compatible.computeIfAbsent(endpoint.storage().resource().id(), ignored -> new ArrayList<>()).add(endpoint);
            }
            for (var group : compatible.values()) {
                if (group.size() < 2) continue;
                group.sort(selectionOrder);
                for (var endpoint : group) members.get(endpoint).components().add(group);
            }
        }
    }

    private Stream<Route> outgoing(Endpoint from) {
        var components = members.get(from).components();
        var destinations = components.stream().flatMap(List::stream);
        if (components.size() > 1) destinations = destinations.distinct().sorted(selectionOrder);
        return destinations.filter(to -> !from.storage().equals(to.storage())).map(to -> new Route(from, to));
    }

    @Override
    public NetworkKey network() {
        return network;
    }

    @Override
    public Stream<Route> all() {
        return members.keySet().stream().flatMap(this::outgoing);
    }

    @Override
    public Stream<Route> from(iSource<?> source) {
        return bySource.get(source).stream().flatMap(this::outgoing);
    }

    @Override
    public Stream<Route> from(iUniStorage<?> storage) {
        return byStorage.get(storage).stream().flatMap(this::outgoing);
    }

    @Override
    public Stream<Route> forResource(ResourceLocation resource) {
        return byResource.get(resource).stream().flatMap(this::outgoing);
    }
}
