package o41i.uwu.mixin;

import net.minecraft.server.MinecraftServer;
import o41i.uwu.network.WireNetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin implements WireNetworkManager.Owner {
    @Unique private final WireNetworkManager uwu$networks = new WireNetworkManager();

    @Override
    public WireNetworkManager uwu$networks() {
        return uwu$networks;
    }
}
