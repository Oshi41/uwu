package o41i.uwu.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.phys.Vec3;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.network.WireRoutes.Track;
import o41i.uwu.wire.WireGeometry;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.function.Consumer;

public final class WireProbeItem extends Item {
    private static Consumer<Track> clientSelection = track -> {
    };

    public WireProbeItem(Properties properties) {
        super(properties);
    }

    public static void onClientSelection(Consumer<Track> handler) {
        clientSelection = handler;
    }

    @Nullable
    public static Track clickedTrack(UseOnContext context) {
        var pos = context.getClickedPos();
        var state = context.getLevel().getBlockState(pos);
        if (!WireGeometry.isWire(state)) return null;
        var offset = context.getClickLocation().subtract(pos.getCenter());
        return MultifaceBlock.availableFaces(state).stream()
                .max(Comparator.comparingDouble(side -> offset.dot(Vec3.atLowerCornerOf(side.getNormal()))))
                .map(face -> new Track(pos.immutable(), face)).orElse(null);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !context.getItemInHand().is(this)) return InteractionResult.PASS;
        var track = clickedTrack(context);
        if (track == null) return InteractionResult.PASS;
        var level = context.getLevel();
        if (level.isClientSide()) {
            clientSelection.accept(track);
            return InteractionResult.SUCCESS;
        }

        var manager = iNetworkManager.get(level);
        var network = manager == null ? null : manager.fromWire(track.pos(), track.face());
        if (network == null) return InteractionResult.PASS;
        player.displayClientMessage(Component.translatable("message.uwu.wire_probe.network",
                network.id().name(), network.size()), false);
        return InteractionResult.CONSUME;
    }
}
