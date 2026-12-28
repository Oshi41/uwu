package o41i.uwu.wire;

import com.google.common.collect.ImmutableSetMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.network.WireRoutes;

import java.util.*;

public final class WireEntity extends BlockEntity implements iWireBlockEntity {
    private long lastSample = Long.MIN_VALUE;
    private BlockState lastState;
    private List<Direction> faces;
    private List<WireShape> parts;
    private List<WireShape> view;

    public WireEntity(BlockPos pos, BlockState state) {
        super(UwuModCommon.WireBlockEntity.get(), pos, state);
    }

    @Override
    public iNetwork network() {
        return Optional.ofNullable(this.getLevel())
                .map(iNetworkManager::get)
                .flatMap(x -> x.fromSource(new BlockSource(this.getLevel(), this.getBlockPos())).findFirst())
                .orElse(null);
    }

    @Override
    public Multimap<Direction, iWireResource<?>> connections() {
        var level = this.getLevel();
        var network = network();
        if (level == null || network == null) return ImmutableSetMultimap.of();

        var connections = ImmutableSetMultimap.<Direction, iWireResource<?>>builder();
        for (var direction : Direction.values()) {
            var adjacent = new BlockSource(level, this.getBlockPos().relative(direction));
            network.storages(adjacent)
                    .map(iUniStorage::resource)
                    .forEach(resource -> connections.put(direction, resource));
        }
        return connections.build();
    }

    public Set<BlockPos> findConnectedNetworkPositions() {
        return this.getLevel() == null ? Set.of()
                : WireRoutes.connectedPositions(this.getLevel(), this.getBlockPos(), getBlockState().getBlock());
    }

    /**
     * Sample visible wires at most once per tick, including diagonal neighbors across convex bends.
     */
    public List<WireShape> visibleParts() {
        if (this.getLevel() == null) return List.of();
        BlockState state = getBlockState();
        long now = this.getLevel().getGameTime();
        if (lastState != state) {
            faces = List.copyOf(MultifaceBlock.availableFaces(state));
            parts = new ArrayList<>(faces.size());
            view = Collections.unmodifiableList(parts);
            lastState = state;
        } else if (lastSample == now) {
            return view;
        }
        parts.clear();
        List<WireConnector> connectors = WireConnector.attached(this.getLevel(), this.getBlockPos(), state);
        for (Direction face : faces) {
            var directions = new HashSet<Direction>();
            for (WireConnector connector : connectors) {
                if (connector.face() == face) directions.add(connector.direction());
            }
            parts.add(WireShape.at(state, this.getLevel(), this.getBlockPos(), face, directions));
            for (WireConnector connector : connectors) {
                if (connector.face() == face) parts.add(connector.shape());
            }
        }
        lastSample = now;
        return view;
    }
}
