package o41i.uwu.api.wire;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uwu.api.cap.iSource;

import java.util.Collection;

public interface iWire<T> {
    iWireType<T> type();
    iSource<BlockEntity> wireCluster();
    iWireNetwork network();
    Collection<Direction> connections();
}
