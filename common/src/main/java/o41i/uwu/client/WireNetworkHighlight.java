package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import o41i.uwu.UwuModCommon;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.network.WireRoutes.Track;
import o41i.uwu.wire.WireEntity;

import java.util.Set;

public final class WireNetworkHighlight {
    private static final long REFRESH_INTERVAL_TICKS = 6;
    private static final int COLOR_ITEM = 0xE67CFF7C;
    private static final int COLOR_FLUID = 0xE65AB8FF;
    private static final int COLOR_ENERGY = 0xE6FFB05A;
    private static final int COLOR_REDSTONE = 0xE6FF6B6B;

    private static Track selected;
    private static WireEntity anchor;
    private static ClientNetwork network = ClientNetwork.EMPTY;
    private static long lastRefreshTick = Long.MIN_VALUE;
    private static int highlightColor = COLOR_ITEM;
    private static long revision;

    private WireNetworkHighlight() {}

    public static void select(Track track) {
        clearSelection();
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getBlockEntity(track.pos()) instanceof WireEntity wire)) return;
        selected = track;
        anchor = wire;
        update();
    }

    public static void update() {
        if (selected == null) return;
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        long range = UwuModCommon.CONFIG.wireProbRange.get();
        if (level == null || player == null || anchor.getLevel() != level || anchor.isRemoved()
                || !player.isHolding(stack -> stack.getItem() instanceof WireProbeItem)
                || player.distanceToSqr(selected.pos().getCenter()) > (double) range * range
                || !level.hasChunkAt(selected.pos()) || level.getBlockEntity(selected.pos()) != anchor) {
            clearSelection();
            return;
        }

        long tick = level.getGameTime();
        // Reuse the client snapshot between probes; only topology changes or elapsed refresh
        // ticks justify another world traversal.
        if (network != ClientNetwork.EMPTY && tick - lastRefreshTick < REFRESH_INTERVAL_TICKS) return;
        lastRefreshTick = tick;
        var next = ClientNetwork.capture(level, selected);
        if (next.wires().isEmpty()) {
            clearSelection();
            return;
        }
        if (!next.equals(network)) revision++;
        network = next;
        highlightColor = getTypeColor(anchor);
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

    public static BlockPos target() {
        return selected == null ? null : selected.pos();
    }

    public static int color() {
        return highlightColor;
    }

    public static long revision() {
        return revision;
    }

    private static int getTypeColor(WireEntity wire) {
        String path = BuiltInRegistries.BLOCK.getKey(wire.getBlockState().getBlock()).getPath();
        if (path.contains("fluid")) return COLOR_FLUID;
        if (path.contains("energy")) return COLOR_ENERGY;
        if (path.contains("redstone")) return COLOR_REDSTONE;
        return COLOR_ITEM;
    }

    private static void clearSelection() {
        if (selected != null) revision++;
        selected = null;
        anchor = null;
        network = ClientNetwork.EMPTY;
        highlightColor = COLOR_ITEM;
    }
}
