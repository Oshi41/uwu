package o41i.uwu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.logging.Level;

// This class is part of the common project meaning it is shared between all supported loaders. Code written here can only
// import and access the vanilla codebase, libraries used by vanilla, and optionally third party libraries that provide
// common compatible binaries. This means common code can not directly use loader specific concepts such as Forge events
// however it will be compatible with all supported mod loaders.
public class CommonClass {

    public static void initCommon() {
        Constants.LOG.debug("Visiting initCommon");
    }

    public static void initClient() {
        Constants.LOG.debug("Visiting initClient");
    }

    public static void onChunkLoaded(Level level, ChunkPos chunk) {

    }

    public static void onChunkUnloaded(Level level, ChunkPos chunk) {

    }

    public static boolean shouldIntercept(Level level, BlockPos pos, BlockState state, Direction side, Player player) {
        return false;
    }
}
