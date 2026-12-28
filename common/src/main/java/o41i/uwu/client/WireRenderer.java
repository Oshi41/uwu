package o41i.uwu.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.wire.iWireBlockEntity;
import o41i.uwu.wire.WireConnector;
import o41i.uwu.wire.WireShape;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public final class WireRenderer<T extends BlockEntity & iWireBlockEntity> implements BlockEntityRenderer<T> {

    private static final ResourceLocation TEXTURE =
            UwuModCommon.rc("textures/block/item_wire.png");
    private static final ResourceLocation FLUID_TEXTURE =
            UwuModCommon.rc("textures/block/fluid_wire.png");
    private static final int NORMAL_COLOR = 0xFFFFFFFF;
    private static final RenderType XRAY_LINES = new RenderType(
            "uwu:wire_network_xray",
            DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,
            256,
            false,
            false,
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.lineWidth(2.0F);
                RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
            },
            () -> {
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                RenderSystem.disableBlend();
            }) {};

    private final Map<WireShape, Vertex[]> meshes = new IdentityHashMap<>();
    private long outlineRevision = Long.MIN_VALUE;
    private List<ColoredLine> outlineMesh = List.of();

    public WireRenderer(BlockEntityRendererProvider.Context context) {}

    private static List<ColoredLine> bakeNetworkOutline(ClientNetwork network) {
        // A Set de-duplicates shared edges between adjacent highlighted wire shapes and
        // canonicalizes each segment so equal but reversed coordinates hash identically.
        var lines = new HashSet<ColoredLine>();
        network.wires().forEach((pos, parts) -> {
            int color = WireNetworkHighlight.color(pos);
            for (var part : parts) addShapeEdges(lines, part.body(), pos, color);
        });
        int terminalColor = WireNetworkHighlight.color(WireNetworkHighlight.target());
        network.storages().forEach((pos, shape) -> addShapeEdges(lines, shape, pos, terminalColor));
        return List.copyOf(lines);
    }

    private static boolean isOutlineAnchor(BlockEntity wire) {
        return wire.getBlockPos().equals(WireNetworkHighlight.target());
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull T blockEntity) {
        return isOutlineAnchor(blockEntity) || BlockEntityRenderer.super.shouldRenderOffScreen(blockEntity);
    }

    @Override
    public boolean shouldRender(@NotNull T blockEntity, @NotNull Vec3 cameraPos) {
        return isOutlineAnchor(blockEntity) || BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos);
    }

    // ========== baking (unchanged) ==========

    private static Vertex[] bake(WireShape part) {
        List<Vertex> mesh = new ArrayList<>();
        for (VoxelShape layer : new VoxelShape[]{part.body(), part.stripe()}) {
            for (AABB box : layer.toAabbs()) {
                for (Direction normal : Direction.values()) {
                    Vec3 center = box.getCenter().relative(normal, radius(box, normal));
                    Direction right = right(normal);
                    Direction down = down(normal);
                    Vec3 leftEdge = center.relative(right, -radius(box, right));
                    Vec3 rightEdge = center.relative(right, radius(box, right));
                    double halfHeight = radius(box, down);

                    mesh.add(vertex(leftEdge.relative(down, -halfHeight), normal, part.face()));
                    mesh.add(vertex(leftEdge.relative(down,  halfHeight), normal, part.face()));
                    mesh.add(vertex(rightEdge.relative(down, halfHeight), normal, part.face()));
                    mesh.add(vertex(rightEdge.relative(down, -halfHeight), normal, part.face()));
                }
            }
        }
        return mesh.toArray(Vertex[]::new);
    }

    private static void addShapeEdges(Set<ColoredLine> lines, VoxelShape shape, BlockPos pos, int color) {
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) ->
                lines.add(new ColoredLine(Line.of(pos.getX() + x1, pos.getY() + y1, pos.getZ() + z1,
                        pos.getX() + x2, pos.getY() + y2, pos.getZ() + z2), color)));
    }

    @Override
    public void render(T wire, float partialTick, @NotNull PoseStack pose,
                       @NotNull MultiBufferSource buffers, int light, int overlay) {
        var level = wire.getLevel();
        if (level == null) return;
        var connectors = WireConnector.attached(level, wire.getBlockPos(), wire.getBlockState());
        var registry = UwuModCommon.WireResourcesRegistry.vanilla();
        var slots = WireShape.Slot.forResources(registry == null ? Set.of() : registry.keySet());
        for (var resourceId : wire.wireResources()) {
            boolean item = resourceId.equals(UwuModCommon.ItemResource.id());
            boolean fluid = resourceId.equals(UwuModCommon.FluidResource.id());
            var slot = slots.get(resourceId);
            if (slot == null) continue;
            var resource = UwuModCommon.WireResourcesRegistry.get(resourceId);
            int color = item || fluid || resource == null ? NORMAL_COLOR
                    : 0xFF000000 | (resource.color() & 0xFFFFFF);
            VertexConsumer vertices = buffers.getBuffer(RenderType.entitySolid(fluid ? FLUID_TEXTURE : TEXTURE));
            for (Direction face : wire.wireFaces(resourceId)) {
                var directions = EnumSet.noneOf(Direction.class);
                for (var connector : connectors) {
                    if (connector.face() == face) directions.add(connector.direction());
                }
                WireShape part = WireShape.at(wire.getBlockState(), level, wire.getBlockPos(), face, directions, resourceId, slot);
                for (Vertex v : meshes.computeIfAbsent(part, WireRenderer::bake)) {
                    v.draw(pose.last(), vertices, light, overlay, color);
                }
            }
        }
        VertexConsumer connectorVertices = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        for (var connector : connectors) {
            for (Vertex v : meshes.computeIfAbsent(connector.shape(), WireRenderer::bake)) {
                v.draw(pose.last(), connectorVertices, light, overlay, NORMAL_COLOR);
            }
        }
        if (wire.getBlockPos().equals(WireNetworkHighlight.target())) {
            long revision = WireNetworkHighlight.revision();
            if (revision != outlineRevision) {
                outlineMesh = bakeNetworkOutline(WireNetworkHighlight.network());
                outlineRevision = revision;
            }
        }
        if (!outlineMesh.isEmpty() && wire.getBlockPos().equals(WireNetworkHighlight.target())) {
            VertexConsumer outlineVertices = buffers.getBuffer(XRAY_LINES);
            for (ColoredLine coloredLine : outlineMesh) {
                coloredLine.draw(pose.last(), outlineVertices, wire.getBlockPos());
            }
        }
    }

    private static double radius(AABB box, Direction axis) {
        return (box.max(axis.getAxis()) - box.min(axis.getAxis())) / 2.0;
    }

    private static Direction right(Direction normal) {
        return normal.getAxis().isVertical() ? Direction.EAST : normal.getCounterClockWise();
    }

    private static Direction down(Direction normal) {
        return switch (normal) {
            case UP   -> Direction.SOUTH;
            case DOWN -> Direction.NORTH;
            default   -> Direction.DOWN;
        };
    }

    private static float coordinate(Vec3 point, Direction axis) {
        float value = (float) point.get(axis.getAxis());
        return axis.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 1f - value;
    }

    private static Vertex vertex(Vec3 point, Direction normal, Direction support) {
        Direction out = support.getOpposite();
        Direction across = right(out);
        float u = coordinate(point, across);
        float v = coordinate(point, down(out));

        if (normal.getAxis() != support.getAxis()) {
            float along = normal.getAxis() == across.getAxis() ? v : u;
            u = (2 + 22 * along) / 64f;
            v = 5f / 64f - coordinate(point, out);
        }
        return new Vertex((float) point.x, (float) point.y, (float) point.z, u, v, normal);
    }

    private record Vertex(float x, float y, float z, float u, float v, Direction normal) {
        void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
            buffer.addVertex(pose, x, y, z)
                    .setColor(color)
                    .setUv(u, v)
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }

    private record ColoredLine(Line line, int color) {
        void draw(PoseStack.Pose pose, VertexConsumer buffer, BlockPos origin) {
            line.draw(pose, buffer, color, origin);
        }
    }

    private record Line(double x1, double y1, double z1, double x2, double y2, double z2) {
        private static Line of(double x1, double y1, double z1, double x2, double y2, double z2) {
            if (compare(x1, y1, z1, x2, y2, z2) <= 0) return new Line(x1, y1, z1, x2, y2, z2);
            return new Line(x2, y2, z2, x1, y1, z1);
        }

        private static int compare(double x1, double y1, double z1, double x2, double y2, double z2) {
            int result = Double.compare(x1, x2);
            if (result == 0) result = Double.compare(y1, y2);
            if (result == 0) result = Double.compare(z1, z2);
            return result;
        }

        void draw(PoseStack.Pose pose, VertexConsumer buffer, int color, BlockPos origin) {
            buffer.addVertex(pose, (float) (x1 - origin.getX()), (float) (y1 - origin.getY()),
                            (float) (z1 - origin.getZ()))
                    .setColor(color)
                    .setNormal(pose, 0, 1, 0);
            buffer.addVertex(pose, (float) (x2 - origin.getX()), (float) (y2 - origin.getY()),
                            (float) (z2 - origin.getZ()))
                    .setColor(color)
                    .setNormal(pose, 0, 1, 0);
        }
    }
}
