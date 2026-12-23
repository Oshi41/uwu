package o41i.uwu.network;

import net.minecraft.world.level.Level;

final class NetworkThread {
    private NetworkThread() {
    }

    static void requireServerThread(Level level) {
        if (level == null) return;
        if (level.isClientSide()) {
            throw new IllegalStateException("Network mutations require the server thread");
        }
        var server = level.getServer();
        if (server != null && !server.isSameThread()) {
            throw new IllegalStateException("Network mutations require the server thread");
        }
    }
}
