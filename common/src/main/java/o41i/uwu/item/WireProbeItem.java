package o41i.uwu.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.wire.iWireBlock;
import o41i.uwu.api.wire.iWireProbe;
import o41i.uwu.network.WireRoutes.Track;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

public final class WireProbeItem extends Item implements iWireProbe {
    public WireProbeItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static Track clickedTrack(UseOnContext context) {
        var pos = context.getClickedPos();
        var state = context.getLevel().getBlockState(pos);
        if (!iWireBlock.is(state)) return null;
        var offset = context.getClickLocation().subtract(pos.getCenter());
        return MultifaceBlock.availableFaces(state).stream()
                .max(Comparator.comparingDouble(side -> offset.dot(Vec3.atLowerCornerOf(side.getNormal()))))
                .map(face -> new Track(pos.immutable(), face)).orElse(null);
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !context.getItemInHand().is(this)) return InteractionResult.PASS;
        var track = clickedTrack(context);
        var level = context.getLevel();

        if (level.isClientSide()) {
            o41i.uwu.client.WireNetworkHighlight.select(track);
            return track == null ? InteractionResult.PASS : InteractionResult.SUCCESS;
        }

        if (track == null) return InteractionResult.PASS;
        var manager = iNetworkManager.get(level);
        var network = manager == null ? null : manager.fromWire(track.pos(), track.face());
        if (network == null) {
            player.displayClientMessage(Component.translatable("message.uwu.wire_probe.no_network"), false);
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.translatable("message.uwu.wire_probe.network",
                network.id().name(), network.activeSize()), false);
        return InteractionResult.CONSUME;
    }
}
