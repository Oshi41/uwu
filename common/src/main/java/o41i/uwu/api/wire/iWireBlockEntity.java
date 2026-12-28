package o41i.uwu.api.wire;

import com.google.common.collect.Multimap;
import net.minecraft.core.Direction;
import o41i.uwu.api.network.iNetwork;
import o41i.uwu.api.transfer.iWireResource;
import o41i.uwu.wire.WireShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public interface iWireBlockEntity {
    @Nullable iNetwork network();

    Multimap<Direction, iWireResource<?>> connections();

    List<WireShape> visibleParts();
}
