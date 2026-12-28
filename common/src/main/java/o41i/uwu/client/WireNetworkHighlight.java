package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.api.wire.iWireProbe;
import o41i.uwu.network.WireRoutes.Track;
import o41i.uwu.util.UwuUtils;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;

public final class WireNetworkHighlight {
    private static Selection selection;
    private static ClientNetwork network = ClientNetwork.EMPTY;
    private static long revision;

    private WireNetworkHighlight() {
    }

    public static void select(@Nullable Track track) {
        clearSelection();
        if (track == null) return;

        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        if (player == null || !UwuUtils.isChunkLoaded(level, track.pos())) return;

        var blockEntity = level.getBlockEntity(track.pos());
        if (!iWireBlock.is(blockEntity) || !(blockEntity instanceof iWireBlockEntity wire)) return;
        var manager = iNetworkManager.get(level);
        if (manager == null) return;

        long range = UwuModCommon.CONFIG.wireProbRange.get();
        selection = new Selection(track, wire, player.position(), player.blockPosition(), range);
        refreshNetwork(level, manager);
    }

    public static void update() {
        var current = selection;
        if (current == null) return;

        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        long range = UwuModCommon.CONFIG.wireProbRange.get();
        if (level == null || player == null || !isSelectionValid(player, level, current, range)) {
            clearSelection();
            return;
        }

        var centerBlock = player.blockPosition();
        if (centerBlock.equals(current.centerBlock()) && range == current.range()) return;

        selection = new Selection(current.track(), current.anchor(), player.position(), centerBlock, range);
        var manager = iNetworkManager.get(level);
        if (manager != null)
            refreshNetwork(level, manager);
        else clearSelection();
    }

    static void networkChanged(iNetworkManager manager, Set<Track> changed) {
        var current = selection;
        var level = Minecraft.getInstance().level;
        if (current != null && changed.contains(current.track()) && level == manager.level())
            refreshNetwork(level, manager);
    }

    private static boolean isSelectionValid(Player player, ClientLevel level, Selection current, long range) {
        var pos = current.track().pos();
        if (!UwuUtils.isChunkLoaded(level, pos)) return false;

        BlockEntity blockEntity = level.getBlockEntity(pos);
        return iWireBlock.is(blockEntity)
                && blockEntity instanceof iWireBlockEntity wire
                && wire == current.anchor()
                && blockEntity.getLevel() == level
                && !blockEntity.isRemoved()
                && player.isHolding(iWireProbe::is)
                && player.distanceToSqr(pos.getCenter()) <= (double) range * range;
    }

    private static void refreshNetwork(ClientLevel level, iNetworkManager manager) {
        var current = selection;
        if (current == null) return;
        var tracks = manager.nodesNear(current.track(), current.center(), current.range());
        var next = ClientNetwork.capture(level, tracks, current.center(), current.range());
        if (next.wires().isEmpty()) {
            clearSelection();
            return;
        }
        if (!next.equals(network)) revision++;
        network = next;
    }

    public static BlockPos target() {
        return selection == null ? null : selection.track().pos();
    }

    static ClientNetwork network() {
        return network;
    }

    public static boolean isHighlighted(BlockPos pos) {
        return network.positions().contains(pos);
    }

    public static Set<BlockPos> positions() {
        return network.positions();
    }

    public static int color(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (UwuUtils.isChunkLoaded(level, pos)) {
            var blockEntity = level.getBlockEntity(pos);
            if (iWireBlock.is(blockEntity) && blockEntity instanceof iWireBlockEntity wire) {
                return resourceColor(wire);
            }
        }

        return resourceColor(Optional.ofNullable(selection)
                .map(Selection::anchor)
                .orElse(null));
    }

    private static int resourceColor(iWireBlockEntity wire) {
        return Optional.ofNullable(wire)
                .map(x -> x.connections().values())
                .flatMap(x -> x.stream().findFirst())
                .map(iWireResource::color)
                .orElse(UwuModCommon.ItemResource.get().color());
    }

    private static void clearSelection() {
        if (selection != null) revision++;
        selection = null;
        network = ClientNetwork.EMPTY;
    }

    public static long revision() {
        return revision;
    }

    private record Selection(Track track, iWireBlockEntity anchor, Vec3 center, BlockPos centerBlock, long range) {
    }
}
