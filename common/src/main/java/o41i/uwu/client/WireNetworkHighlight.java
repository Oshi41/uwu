package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import o41i.uwu.UwuModCommon;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.wire.WireEntity;
import o41i.uwu.wire.WireShape;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class WireNetworkHighlight {
    private static final long REFRESH_INTERVAL_TICKS = 6;
    private static final int COLOR_ITEM = 0xBB7CFF7C;
    private static final int COLOR_FLUID = 0xBB5AB8FF;
    private static final int COLOR_ENERGY = 0xBBFFB05A;
    private static final int COLOR_REDSTONE = 0xBBFF6B6B;

    private static Level cachedLevel;
    private static BlockPos cachedTarget;
    private static Set<BlockPos> highlightedPositions = Set.of();
    private static Map<BlockPos, List<WireShape>> cachedShapes = Map.of();
    private static long lastRefreshTick = Long.MIN_VALUE;
    private static int highlightColor = COLOR_ITEM;
    private static long revision;

    private WireNetworkHighlight() {}

    public static void update() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        Level level = minecraft.level;
        if (level == null || !isHoldingProbe(player)) {
            clear();
            return;
        }

        HitResult hit = minecraft.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            clear();
            return;
        }

        BlockPos target = blockHit.getBlockPos();
        long tick = level.getGameTime();
        if (level == cachedLevel && target.equals(cachedTarget)
                && tick - lastRefreshTick < REFRESH_INTERVAL_TICKS) {
            return;
        }

        if (!(level.getBlockEntity(target) instanceof WireEntity wire)) {
            clear();
            return;
        }

        var network = new HashSet<>(wire.findConnectedNetworkPositions());
        network.add(target);
        Set<BlockPos> positions = Set.copyOf(network);
        Map<BlockPos, List<WireShape>> shapes = captureShapes(level, positions);
        int color = getTypeColor(wire);
        if (level != cachedLevel || !positions.equals(highlightedPositions)
                || !shapes.equals(cachedShapes) || color != highlightColor) {
            revision++;
        }

        cachedLevel = level;
        cachedTarget = target.immutable();
        lastRefreshTick = tick;
        highlightedPositions = positions;
        cachedShapes = shapes;
        highlightColor = color;
    }

    public static boolean isHighlighted(BlockPos pos) {
        return highlightedPositions.contains(pos);
    }

    public static Set<BlockPos> positions() {
        return highlightedPositions;
    }

    public static BlockPos target() {
        return cachedTarget;
    }

    public static int color() {
        return highlightColor;
    }

    public static long revision() {
        return revision;
    }

    private static boolean isHoldingProbe(Player player) {
        return player != null && Stream.of(player.getMainHandItem(), player.getOffhandItem())
                .anyMatch(stack -> stack.is(UwuModCommon.NetworkSetupItems)
                        || stack.getItem() instanceof WireProbeItem);
    }

    private static int getTypeColor(WireEntity wire) {
        String path = BuiltInRegistries.BLOCK.getKey(wire.getBlockState().getBlock()).getPath();
        if (path.contains("fluid")) return COLOR_FLUID;
        if (path.contains("energy")) return COLOR_ENERGY;
        if (path.contains("redstone")) return COLOR_REDSTONE;
        return COLOR_ITEM;
    }

    private static Map<BlockPos, List<WireShape>> captureShapes(Level level, Set<BlockPos> positions) {
        var shapes = new HashMap<BlockPos, List<WireShape>>();
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof WireEntity wire) {
                shapes.put(pos, List.copyOf(wire.visibleParts()));
            }
        }
        return Map.copyOf(shapes);
    }

    private static void clear() {
        if (cachedLevel != null || !highlightedPositions.isEmpty()) revision++;
        cachedLevel = null;
        cachedTarget = null;
        highlightedPositions = Set.of();
        cachedShapes = Map.of();
        lastRefreshTick = Long.MIN_VALUE;
        highlightColor = COLOR_ITEM;
    }
}
