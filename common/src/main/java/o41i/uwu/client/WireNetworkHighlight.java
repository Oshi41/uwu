package o41i.uwu.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.network.WireRoutes;
import o41i.uwu.wire.WireEntity;
import o41i.uwu.wire.WireShape;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
    private static Set<BlockPos> highlightedPositions = Set.of();
    private static Map<BlockPos, List<WireShape>> cachedShapes = Map.of();
    private static Map<BlockPos, List<AABB>> cachedStorageShapes = Map.of();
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
        if (target == null) {
            clearSelection();
            cachedLevel = level;
            cachedLookedAt = lookedAt == null ? null : lookedAt.immutable();
            lastRefreshTick = tick;
            return;
        }

        Set<BlockPos> wirePositions = resolveNetworkPositions(level, target);
        if (wirePositions.isEmpty()) {
            clearSelection();
            cachedLevel = level;
            cachedLookedAt = lookedAt == null ? null : lookedAt.immutable();
            lastRefreshTick = tick;
            return;
        }

        Set<BlockPos> positions = includeConnectedStorages(level, target, wirePositions);
        Map<BlockPos, List<WireShape>> shapes = captureShapes(level, positions);
        Map<BlockPos, List<AABB>> storageShapes = captureStorageShapes(level, positions);
        int color = getTypeColor(level, positions);
        if (level != cachedLevel || !positions.equals(highlightedPositions)
                || !shapes.equals(cachedShapes) || !storageShapes.equals(cachedStorageShapes)
                || color != highlightColor) {
            revision++;
        }

        cachedLevel = level;
        cachedTarget = target.immutable();
        cachedLookedAt = lookedAt == null ? null : lookedAt.immutable();
        lastRefreshTick = tick;
        highlightedPositions = positions;
        cachedShapes = shapes;
        cachedStorageShapes = storageShapes;
        highlightColor = color;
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

    /**
     * Resolves every wire position belonging to the network the targeted block is part of.
     * The target does not have to be a wire itself: aiming at a chest/machine that is a
     * node of a network must still highlight that network's wires.
     */
    private static Set<BlockPos> resolveNetworkPositions(Level level, BlockPos target) {
        var positions = new HashSet<BlockPos>();

        // 1. Direct hit on a wire block entity: collect its connected wire positions.
        if (level.getBlockEntity(target) instanceof WireEntity wire) {
            positions.addAll(wire.findConnectedNetworkPositions());
            positions.add(target);
            if (!positions.isEmpty()) return Set.copyOf(positions);
        }

        // 2. Ask the common network manager which network the target (or a neighbour) belongs to.
        iNetworkManager manager = iNetworkManager.get(level);
        if (manager != null) {
            iNetwork network = manager.fromSource(new BlockSource(level, target)).findFirst().orElse(null);
            if (network == null) {
                for (Direction direction : Direction.values()) {
                    network = manager.fromSource(
                            new BlockSource(level, target.relative(direction))).findFirst().orElse(null);
                    if (network != null) break;
                }
            }
            if (network != null) {
                for (var source : network) {
                    if (source instanceof BlockSource block) {
                        BlockPos pos = block.get();
                        if (level.getBlockEntity(pos) instanceof WireEntity) positions.add(pos);
                    }
                }
                if (!positions.isEmpty()) return Set.copyOf(positions);
            }
        }

        // 3. Fallback: scan the six neighbours for wire block entities and expand each one.
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = target.relative(direction);
            if (level.getBlockEntity(neighbour) instanceof WireEntity wire) {
                positions.addAll(wire.findConnectedNetworkPositions());
                positions.add(neighbour);
            }
        }
        return Set.copyOf(positions);
    }

    private static Set<BlockPos> includeConnectedStorages(Level level, BlockPos target,
                                                           Set<BlockPos> wirePositions) {
        var highlighted = new HashSet<>(wirePositions);
        if (!(level.getBlockEntity(target) instanceof WireEntity wire)) return Set.copyOf(highlighted);

        for (BlockPos contact : WireRoutes.contactPositions(
                level, wirePositions, wire.getBlockState().getBlock())) {
            BlockEntity endpoint = level.getBlockEntity(contact);
            if (endpoint != null && !(endpoint instanceof WireEntity)
                    && UwuModCommon.wireStorages(new BlockSource(level, contact)).findAny().isPresent()) {
                highlighted.add(contact.immutable());
            }
        }
        return Set.copyOf(highlighted);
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

    private static Map<BlockPos, List<WireShape>> captureShapes(Level level, Set<BlockPos> positions) {
        var shapes = new HashMap<BlockPos, List<WireShape>>();
        for (BlockPos pos : positions) {
            if (level.getBlockEntity(pos) instanceof WireEntity wire) {
                shapes.put(pos, List.copyOf(wire.visibleParts()));
            }
        }
        return Map.copyOf(shapes);
    }

    private static Map<BlockPos, List<AABB>> captureStorageShapes(Level level, Set<BlockPos> positions) {
        var shapes = new HashMap<BlockPos, List<AABB>>();
        for (BlockPos pos : positions) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null || entity instanceof WireEntity) continue;
            var shape = level.getBlockState(pos).getShape(level, pos, CollisionContext.empty());
            if (!shape.isEmpty()) shapes.put(pos, List.copyOf(shape.toAabbs()));
        }
        return Map.copyOf(shapes);
    }

    private static void clearSelection() {
        if (cachedTarget != null || !highlightedPositions.isEmpty()) revision++;
        cachedTarget = null;
        highlightedPositions = Set.of();
        cachedShapes = Map.of();
        cachedStorageShapes = Map.of();
        highlightColor = COLOR_ITEM;
    }

    private static void clear() {
        clearSelection();
        cachedLevel = null;
        cachedLookedAt = null;
        lastRefreshTick = Long.MIN_VALUE;
    }
}