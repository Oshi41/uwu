package o41i.uwu.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.shapes.VoxelShape;
import o41i.uwu.wire.WireEntity;
import o41i.uwu.wire.WireShape;

import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class WireRenderer implements BlockEntityRenderer<WireEntity> {
    private static final RenderType MATERIAL = RenderType.entitySolid(
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"));
    private static final int JACKET = 0xff351618;
    private static final int STRIPE = 0xffff2720;
    private static final Set<Direction> FACES = EnumSet.allOf(Direction.class);

    private final Map<VoxelShape, ModelPart.Cube[]> meshes = new IdentityHashMap<>();

    public WireRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(WireEntity wire, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        VertexConsumer vertices = buffers.getBuffer(MATERIAL);
        for (WireShape part : wire.visibleParts()) {
            draw(part.body(), pose.last(), vertices, light, overlay, JACKET);
            draw(part.stripe(), pose.last(), vertices, light, overlay, STRIPE);
        }
    }

    private void draw(VoxelShape shape, PoseStack.Pose pose, VertexConsumer vertices, int light, int overlay, int color) {
        for (var cube : meshes.computeIfAbsent(shape, WireRenderer::bake)) {
            cube.compile(pose, vertices, light, overlay, color);
        }
    }

    private static ModelPart.Cube[] bake(VoxelShape shape) {
        return shape.toAabbs().stream().map(box -> new ModelPart.Cube(0, 0,
                (float) box.minX * 16, (float) box.minY * 16, (float) box.minZ * 16,
                (float) box.getXsize() * 16, (float) box.getYsize() * 16, (float) box.getZsize() * 16,
                0, 0, 0, false, 64, 32, FACES)).toArray(ModelPart.Cube[]::new);
    }
}
