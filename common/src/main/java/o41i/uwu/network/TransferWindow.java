package o41i.uwu.network;

import o41i.uwu.api.transfer.iTransferRate;

/** One rule's allowance for a destination, starting at its first successful move. */
final class TransferWindow {
    private long resetAt;
    private long used;

    long remaining(long tick, iTransferRate rate) {
        if (tick >= resetAt) used = 0;
        return rate.amount() <= used ? 0 : rate.amount() - used;
    }

    void charge(long tick, iTransferRate rate, long moved) {
        if (used == 0) resetAt = tick + Math.max(1, rate.tickDelay());
        used += moved;
    }
}
