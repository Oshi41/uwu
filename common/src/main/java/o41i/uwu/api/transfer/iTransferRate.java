package o41i.uwu.api.transfer;

public interface iTransferRate {
    long amount();
    default int tickDelay() {
        return 24;
    }
}
