package o41i.uwu.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;

public class UwuUtils {
    public static boolean isChunkLoaded(@Nullable Level level, @Nullable BlockPos pos) {
        return level != null && pos != null
                && level.getChunkSource().hasChunk(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
    }

    @Nullable
    public static ResourceLocation getDim(Level level) {
        return Optional.ofNullable(level)
                .map(Level::dimension)
                .map(ResourceKey::location)
                .orElse(null);
    }

    public static ListTag asList(Collection<?> values) {
        ListTag tag = new ListTag();
        values.forEach(x -> tag.add(StringTag.valueOf(x.toString())));
        return tag;
    }
}
