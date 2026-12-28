package o41i.uwu.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import o41i.uwu.api.network.iNetworkManager;
import o41i.uwu.client.ClientNetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin implements iNetworkManager.iNetworkManagerOwner {
    @Unique
    private iNetworkManager uwu$_network;

    @Override
    public iNetworkManager uwu$networkManager() {
        if (uwu$_network == null)
            uwu$_network = new ClientNetworkManager((ClientLevel) (Object) this);
        return uwu$_network;
    }
}
