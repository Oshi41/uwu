package o41i.uwu.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import o41i.uwu.UwuModCommon;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.api.source.BlockSource;

public final class WireProbeItem extends Item {
    public WireProbeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (context.getPlayer() == null) return InteractionResult.PASS;
        if (!context.getItemInHand().is(UwuModCommon.NetworkSetupItems) && !context.getItemInHand().is(this)) {
            return InteractionResult.PASS;
        }

        iNetwork network = findNetwork(level, context.getClickedPos());
        if (network == null) {
            return InteractionResult.PASS;
        }

        int nodes = 0;
        for (var ignored : network) nodes++;
        context.getPlayer().displayClientMessage(
                Component.translatable("message.uwu.wire_probe.network",
                        network.id().name(), nodes),
                false);
        return InteractionResult.CONSUME;
    }

    private iNetwork findNetwork(Level level, BlockPos pos) {
        iNetworkManager manager = iNetworkManager.get(level);
        if (manager == null) return null;

        iNetwork network = manager.fromSource(new BlockSource(level, pos)).findFirst().orElse(null);
        if (network != null) return network;

        for (Direction direction : Direction.values()) {
            network = manager.fromSource(new BlockSource(level, pos.relative(direction)))
                    .findFirst()
                    .orElse(null);
            if (network != null) return network;
        }
        return null;
    }
}
