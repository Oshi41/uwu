package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.UwuModCommon;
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
    private static final long REFRESH_INTERVAL_TICKS = 6;

    private static Selection selection;

    private WireNetworkHighlight() {
    }
    private static ClientNetwork network = ClientNetwork.EMPTY;
    private static long lastRefreshTick = Long.MIN_VALUE;
    private static long revision;

    public static void select(@Nullable Track track) {
        clearSelection();
        if (track == null) return;

        var level = Minecraft.getInstance().level;
        if (!UwuUtils.isChunkLoaded(level, track.pos())) return;

        var blockEntity = level.getBlockEntity(track.pos());
        if (!iWireBlock.is(blockEntity) || !(blockEntity instanceof iWireBlockEntity wire)) return;

        selection = new Selection(track, wire);
        update();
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

        long tick = level.getGameTime();
        if (network != ClientNetwork.EMPTY && tick - lastRefreshTick < REFRESH_INTERVAL_TICKS) return;

        lastRefreshTick = tick;
        var next = ClientNetwork.capture(level, current.track(), player.position(), range);
        if (next.wires().isEmpty()) {
            clearSelection();
            return;
        }

        if (!next.equals(network)) revision++;
        network = next;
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
                .map(x -> x.anchor)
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

    private record Selection(Track track, iWireBlockEntity anchor) {
    }
}
