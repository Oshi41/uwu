package o41i.uwu.network;

import o41i.uwu.api.transfer.iTransferRate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TransferWindowTest {
    @Test
    void partialMovesShareOneWindowStartingAtFirstCommit() {
        var window = new TransferWindow();
        iTransferRate rate = () -> 20;
        assertEquals(20, window.remaining(0, rate));
        assertEquals(20, window.remaining(10, rate));
        window.charge(10, rate, 6);
        assertEquals(14, window.remaining(11, rate));
        window.charge(11, rate, 14);
        assertEquals(0, window.remaining(33, rate));
        assertEquals(20, window.remaining(34, rate));
    }
}
