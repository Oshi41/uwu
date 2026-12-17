package o41i.uwu.api.transfer;

import net.minecraft.world.level.Level;
import o41i.uwu.api.iUniStack;
import o41i.uwu.api.iUniStorage;
import o41i.uwu.api.network.iNetwork;

import java.util.List;
import java.util.stream.Stream;

public interface iTransferRule<T> {
    // 1 step - FROM which storages we are allowed to take from
    Stream<iUniStorage<T>> from(Level level, iNetwork<T> network);

    // 2 step - WHAT are we allowed to take from these storages
    Stream<iUniStack<T>> what(iUniStorage<T> from);

    // 3 step - WHERE are we allowed to put these stacks
    Stream<iUniStorage<T>> where(Level level, iNetwork<T> network);

    // 4 step - HOW FAST should we transfer resources
    iTransferRate howFast(iUniStorage<T> where, List<iUniStack<T>> stacks);
}
