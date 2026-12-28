package o41i.uwu.api.network;

import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.source.iSource;

import java.util.stream.Stream;

/**
 * Read-only reachability snapshot for one network. Each route is directed and stays
 * within a resource category. Query the network again after modifying the world.
 */
public interface iRoutes {
    record Endpoint(iSource<?> source, iUniStorage<?> storage) {}

    record Route(Endpoint from, Endpoint to) {
        public ResourceLocation resource() {
            return from.storage().resource().id();
        }
    }

    NetworkKey network();
    Stream<Route> all();
    Stream<Route> from(iSource<?> source);
    Stream<Route> from(iUniStorage<?> storage);
    Stream<Route> forResource(ResourceLocation resource);
}
