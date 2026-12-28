package o41i.uwu.wire;

import com.google.common.collect.ImmutableSetMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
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
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class WireEntity extends BlockEntity implements iWireBlockEntity {
    private Map<ResourceLocation, EnumSet<Direction>> wires;
    private BlockState lastState;
    private List<WireShape> view;

    public WireEntity(BlockPos pos, BlockState state) {
        super(UwuModCommon.WireBlockEntity.get(), pos, state);
    }

    private void ensureWires() {
        if (wires != null) return;
        wires = new HashMap<>();
        var legacy = EnumSet.noneOf(Direction.class);
        legacy.addAll(MultifaceBlock.availableFaces(getBlockState()));
        if (!legacy.isEmpty()) wires.put(UwuModCommon.ItemResource.id(), legacy);
    }

    @Override
    public Set<ResourceLocation> wireResources() {
        ensureWires();
        return Set.copyOf(wires.keySet());
    }

    @Override
    public boolean hasWire(ResourceLocation resource, Direction face) {
        ensureWires();
        var faces = wires.get(resource);
        return faces != null && faces.contains(face);
    }

    public void initializeWire(ResourceLocation resource, Direction face) {
        wires = new HashMap<>();
        wires.put(resource, EnumSet.of(face));
        wiresChanged();
    }

    public boolean addWire(ResourceLocation resource, Direction face) {
        ensureWires();
        if (!wires.computeIfAbsent(resource, ignored -> EnumSet.noneOf(Direction.class)).add(face)) return false;
        wiresChanged();
        return true;
    }

    public boolean removeWire(ResourceLocation resource, Direction face) {
        ensureWires();
        var faces = wires.get(resource);
        if (faces == null || !faces.remove(face)) return false;
        if (faces.isEmpty()) wires.remove(resource);
        wiresChanged();
        return true;
    }

    private void wiresChanged() {
        setChanged();
        invalidateVisibleParts();
        if (level != null) {
            WireVisualCache.blockChanged(level, worldPosition);
            var manager = iNetworkManager.get(level);
            if (manager != null) manager.onWireTopologyChanged(worldPosition);
            if (!level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        ensureWires();
        var data = new CompoundTag();
        wires.forEach((resource, faces) -> {
            int mask = 0;
            for (var face : faces) mask |= 1 << face.ordinal();
            data.putInt(resource.toString(), mask);
        });
        tag.put("wires", data);
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        wires = null;
        if (tag.contains("wires", 10)) {
            wires = new HashMap<>();
            var data = tag.getCompound("wires");
            for (var key : data.getAllKeys()) {
                var resource = ResourceLocation.tryParse(key);
                if (resource == null) continue;
                var faces = EnumSet.noneOf(Direction.class);
                int mask = data.getInt(key);
                for (var face : Direction.values()) if ((mask & (1 << face.ordinal())) != 0) faces.add(face);
                if (!faces.isEmpty()) wires.put(resource, faces);
            }
        }
        invalidateVisibleParts();
        if (level != null) WireVisualCache.blockChanged(level, worldPosition);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag(HolderLookup.@NotNull Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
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
        if (level == null) return ImmutableSetMultimap.of();
        var manager = iNetworkManager.get(level);
        if (manager == null) return ImmutableSetMultimap.of();

        var connections = ImmutableSetMultimap.<Direction, iWireResource<?>>builder();
        var source = new BlockSource(level, this.getBlockPos());
        for (var direction : Direction.values()) {
            var adjacent = new BlockSource(level, this.getBlockPos().relative(direction));
            manager.fromSource(source)
                    .filter(network -> network.contacts(source, adjacent))
                    .flatMap(network -> network.storages(adjacent))
                    .map(iUniStorage::resource)
                    .forEach(resource -> connections.put(direction, resource));
        }
        return connections.build();
    }

    public Set<BlockPos> findConnectedNetworkPositions() {
        return this.getLevel() == null ? Set.of()
                : WireRoutes.connectedPositions(this.getLevel(), this.getBlockPos(), getBlockState().getBlock());
    }

    @Override
    public void invalidateVisibleParts() {
        view = null;
    }

    public List<WireShape> visibleParts() {
        if (this.getLevel() == null) return List.of();
        BlockState state = getBlockState();
        if (view != null && lastState == state) return view;
        var faces = MultifaceBlock.availableFaces(state);
        var parts = new ArrayList<WireShape>(faces.size());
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
        lastState = state;
        view = List.copyOf(parts);
        return view;
    }
}
