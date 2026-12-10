package com.brewpos.printing;

import static org.junit.jupiter.api.Assertions.*;

import com.brewpos.config.PrintingProperties;
import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.Enums.PrintTarget;
import com.brewpos.domain.PrintJob;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EscPosTest {
    private static final Charset CP858 = Charset.forName("CP858");

    @Test
    void commandsAreTheStandardEscPosBytes() {
        byte[] b = new EscPos(CP858).init(19).text("A").cut().openDrawer().bytes();
        assertArrayEquals(new byte[] {
                0x1B, 0x40,             // ESC @
                0x1B, 0x74, 19,         // ESC t 19
                0x41,                   // A
                0x1D, 0x56, 66, 3,      // partial cut
                0x1B, 0x70, 0, 25, (byte) 250   // drawer pulse
        }, b);
    }

    @Test
    void euroSignSurvivesCp858() {
        byte[] b = new EscPos(CP858).text("€").bytes();
        assertEquals(1, b.length);
        assertEquals((byte) 0xD5, b[0]);
    }

    private static PrintDispatcher dispatcher() {
        var props = new PrintingProperties(true, "CP858", 19, 42, false, 5, 1500, Map.of());
        return new PrintDispatcher(null, new PrinterRegistry(props), props);
    }

    /** True if the byte sequence appears anywhere (ints are compared as bytes, so 250 means 0xFA). */
    private static boolean contains(byte[] hay, int... needle) {
        outer:
        for (int i = 0; i <= hay.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != (byte) needle[j]) continue outer;
            return true;
        }
        return false;
    }

    @Test
    void ticketsArePrintedBoldAndDoubleHeightReceiptsAreNot() {
        byte[] ticket = dispatcher().render(new PrintJob(1L, PrintTarget.BARISTA, "1x Latte\n", false));
        byte[] receipt = dispatcher().render(new PrintJob(1L, PrintTarget.RECEIPT, "TOTAL\n", false));
        assertTrue(contains(ticket, (byte) 0x1D, 0x21, 0x01));      // GS ! 1 double height
        assertFalse(contains(receipt, (byte) 0x1D, 0x21, 0x01));
        assertTrue(contains(receipt, (byte) 0x1D, 0x56, 66, 3));    // both end with a cut
        assertFalse(contains(receipt, (byte) 0x1B, 0x70));          // no drawer pulse unless asked
    }

    @Test
    void cashSaleReceiptOpensTheDrawer() {
        byte[] b = dispatcher().render(new PrintJob(1L, PrintTarget.RECEIPT, "TOTAL\n", true));
        assertTrue(contains(b, (byte) 0x1B, 0x70, 0, 25, (byte) 250));
    }

    @Test
    void failedJobsRetryThenGiveUp() {
        PrintJob j = new PrintJob(1L, PrintTarget.KITCHEN, "x", false);
        j.markAttemptFailed("printer off", 3);
        assertEquals(PrintStatus.PENDING, j.getStatus());
        assertTrue(j.getNextAttemptAt().isAfter(j.getCreatedAt()));
        j.markAttemptFailed("printer off", 3);
        j.markAttemptFailed("printer off", 3);
        assertEquals(PrintStatus.FAILED, j.getStatus());
        j.resetForRetry();
        assertEquals(PrintStatus.PENDING, j.getStatus());
        assertEquals(0, j.getAttempts());
    }
}
