package o41i.uwu.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.UwuModCommon;
import o41i.uwu.item.WireProbeItem;
import o41i.uwu.wire.WireEntity;
import o41i.uwu.wire.WireShape;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class WireRenderer implements BlockEntityRenderer<WireEntity> {
    private static final ResourceLocation TEXTURE =
            UwuModCommon.rc("textures/block/item_wire.png");
    private final Map<WireShape, Vertex[]> meshes = new IdentityHashMap<>();

    public WireRenderer(BlockEntityRendererProvider.Context context) {}

    private boolean heldProbe(Player player) {
        if (player == null) return false;

        return Stream.of(player.getMainHandItem(), player.getOffhandItem())
                .anyMatch(x -> x.is(UwuModCommon.NetworkSetupItems) || x.getItem() instanceof WireProbeItem);

    }

    @Override
    public void render(WireEntity wire, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var player = Minecraft.getInstance().player;
        var probeHeld = heldProbe(player);
        float alpha = 0.0f;
        if (probeHeld) {
            float distance = (float) Math.sqrt(player.distanceToSqr(wire.getBlockPos().getCenter()));
            alpha = Math.max(0.0f, 1.0f - distance / UwuModCommon.CONFIG.wireProbRange.get());
        }
        VertexConsumer vertices = buffers.getBuffer(probeHeld
                ? RenderType.entityTranslucent(TEXTURE)
                : RenderType.entitySolid(TEXTURE));
        for (WireShape part : wire.visibleParts()) {
            for (Vertex vertex : meshes.computeIfAbsent(part, WireRenderer::bake)) {
                vertex.draw(pose.last(), vertices, light, overlay, alpha);
            }
        }
    }

    private static Vertex[] bake(WireShape part) {
        var mesh = new ArrayList<Vertex>();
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
                    mesh.add(vertex(leftEdge.relative(down, halfHeight), normal, part.face()));
                    mesh.add(vertex(rightEdge.relative(down, halfHeight), normal, part.face()));
                    mesh.add(vertex(rightEdge.relative(down, -halfHeight), normal, part.face()));
                }
            }
        }
        return mesh.toArray(Vertex[]::new);
    }

    private static double radius(AABB box, Direction axis) {
        return (box.max(axis.getAxis()) - box.min(axis.getAxis())) / 2;
    }

    private static Direction right(Direction normal) {
        return normal.getAxis().isVertical() ? Direction.EAST : normal.getCounterClockWise();
    }

    private static Direction down(Direction normal) {
        return switch (normal) {
            case UP -> Direction.SOUTH;
            case DOWN -> Direction.NORTH;
            default -> Direction.DOWN;
        };
    }

    private static float coordinate(Vec3 point, Direction axis) {
        float value = (float) point.get(axis.getAxis());
        return axis.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 1 - value;
    }

    private static Vertex vertex(Vec3 point, Direction normal, Direction support) {
        // Project both layers onto one 64px cross so splitting a bend into boxes never splits the artwork.
        Direction out = support.getOpposite();
        Direction across = right(out);
        float u = coordinate(point, across);
        float v = coordinate(point, down(out));
        if (normal.getAxis() != support.getAxis()) {
            // Side profile occupies the top-left 26 x 5 pixels, with room for overhanging bends.
            float along = normal.getAxis() == across.getAxis() ? v : u;
            u = (2 + 22 * along) / 64;
            v = 5f / 64 - coordinate(point, out);
        }
        return new Vertex((float) point.x, (float) point.y, (float) point.z, u, v, normal);
    }

    private record Vertex(float x, float y, float z, float u, float v, Direction normal) {
        void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, float alpha) {
            int color = alpha <= 0 ? 0xffffffff : ((int) (alpha * 255) << 24) | 0x00ffffff;
            buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v)
                    .setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}
