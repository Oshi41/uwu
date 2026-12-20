package o41i.uwu.api.wire;

import com.google.common.collect.Multimap;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.uwu.api.data.iNBT;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.iNetwork;

import java.util.Map;

public interface iWireBlockEntity extends iNBT {
    iNetwork network();
    Map<ResourceLocation, iUniStorage<?>> capabilities();
    Multimap<Direction, ResourceLocation> connections();
}
