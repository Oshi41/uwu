package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import o41i.uwu.UwuModCommon;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.wire.WireEntity;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

public final class WireNetworkHighlight {
    private static final long REFRESH_INTERVAL_TICKS = 6;
    private static final int COLOR_ITEM = 0xE67CFF7C;
    private static final int COLOR_FLUID = 0xE65AB8FF;
    private static final int COLOR_ENERGY = 0xE6FFB05A;
    private static final int COLOR_REDSTONE = 0xE6FF6B6B;

    private static Level cachedLevel;
    private static BlockPos cachedTarget;
    private static BlockPos cachedLookedAt;
    private static ClientNetwork network = ClientNetwork.EMPTY;
    private static long lastRefreshTick = Long.MIN_VALUE;
    private static int highlightColor = COLOR_ITEM;
    private static long revision;

    private WireNetworkHighlight() {}

    public static void update() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (level == null || !isHoldingProbe(player)) {
            clear();
            return;
        }

        HitResult hit = minecraft.hitResult;
        BlockPos lookedAt = hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                ? blockHit.getBlockPos()
                : null;
        long tick = level.getGameTime();
        if (level == cachedLevel && Objects.equals(lookedAt, cachedLookedAt)
                && tick - lastRefreshTick < REFRESH_INTERVAL_TICKS) {
            return;
        }

        long range = UwuModCommon.CONFIG.wireProbRange.get();
        double rangeSquared = (double) range * range;
        BlockPos target = null;
        if (lookedAt != null && level.getBlockEntity(lookedAt) instanceof WireEntity
                && player.distanceToSqr(lookedAt.getCenter()) <= rangeSquared) {
            target = lookedAt;
        }
        if (target == null) target = findNearestWire(level, player, range, rangeSquared);
        var next = target == null ? ClientNetwork.EMPTY : ClientNetwork.capture(level, target,
                target.equals(lookedAt) ? hit.getLocation() : player.getEyePosition());
        if (next.wires().isEmpty()) {
            clearSelection();
        } else {
            int color = getTypeColor(level, next.wires().keySet());
            if (level != cachedLevel || !next.equals(network) || color != highlightColor) revision++;
            network = next;
            cachedTarget = target.immutable();
            highlightColor = color;
        }
        cachedLevel = level;
        cachedLookedAt = lookedAt == null ? null : lookedAt.immutable();
        lastRefreshTick = tick;
    }

    private static BlockPos findNearestWire(ClientLevel level, Player player, long range, double rangeSquared) {
        int minChunkX = Math.floorDiv((int) Math.floor(player.getX() - range), 16);
        int maxChunkX = Math.floorDiv((int) Math.floor(player.getX() + range), 16);
        int minChunkZ = Math.floorDiv((int) Math.floor(player.getZ() - range), 16);
        int maxChunkZ = Math.floorDiv((int) Math.floor(player.getZ() + range), 16);
        BlockPos nearest = null;
        double nearestDistance = rangeSquared;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                var chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof WireEntity wire)) continue;
                    double distance = player.distanceToSqr(wire.getBlockPos().getCenter());
                    if (distance <= nearestDistance) {
                        nearest = wire.getBlockPos().immutable();
                        nearestDistance = distance;
                    }
                }
            }
        }
        return nearest;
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

    private static int getTypeColor(Level level, Set<BlockPos> positions) {
        for (BlockPos pos : positions) {
            if (!(level.getBlockEntity(pos) instanceof WireEntity wire)) continue;
            String path = BuiltInRegistries.BLOCK.getKey(wire.getBlockState().getBlock()).getPath();
            if (path.contains("fluid")) return COLOR_FLUID;
            if (path.contains("energy")) return COLOR_ENERGY;
            if (path.contains("redstone")) return COLOR_REDSTONE;
            return COLOR_ITEM;
        }
        return COLOR_ITEM;
    }

    private static void clearSelection() {
        if (cachedTarget != null) revision++;
        cachedTarget = null;
        network = ClientNetwork.EMPTY;
        highlightColor = COLOR_ITEM;
    }

    private static void clear() {
        clearSelection();
        cachedLevel = null;
        cachedLookedAt = null;
        lastRefreshTick = Long.MIN_VALUE;
    }
}
