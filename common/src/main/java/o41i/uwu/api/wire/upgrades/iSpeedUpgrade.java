package o41i.uwu.api.wire.upgrades;

import o41i.uwu.api.wire.iWire;

public interface iSpeedUpgrade {

    // how much can transfer per single operation
    long maxTransfer(iWire<?> wire);

    // ticks delay between operations
    int tickDelay(iWire<?> wire);
}
