package o41i.uwu.api.wire;

import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.wire.WireShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public interface iWireBlockEntity {
    @Nullable iNetwork network();

    Multimap<Direction, iWireResource<?>> connections();

    List<WireShape> visibleParts();

    void invalidateVisibleParts();

    /**
     * Occupied resources as a snapshot; distinct resources may share a face.
     */
    Set<ResourceLocation> wireResources();

    boolean hasWire(ResourceLocation resource, Direction face);

    default Set<Direction> wireFaces(ResourceLocation resource) {
        var faces = EnumSet.noneOf(Direction.class);
        for (var face : Direction.values()) {
            if (hasWire(resource, face)) faces.add(face);
        }
        return Set.copyOf(faces);
    }

    /**
     * Mutations must persist, synchronize and notify the network manager of topology changes.
     */
    void initializeWire(ResourceLocation resource, Direction face);

    boolean addWire(ResourceLocation resource, Direction face);

    boolean removeWire(ResourceLocation resource, Direction face);

    Set<BlockPos> findConnectedNetworkPositions();
}
