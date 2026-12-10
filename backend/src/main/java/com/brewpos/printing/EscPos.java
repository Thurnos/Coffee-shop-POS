package com.brewpos.printing;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;

/** Minimal ESC/POS command builder (the language almost every receipt printer speaks). */
public final class EscPos {
    private static final int ESC = 0x1B;
    private static final int GS = 0x1D;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final Charset charset;

    public EscPos(Charset charset) {
        this.charset = charset;
    }

    /** Reset the printer and select the character table (needed for accents and non-English letters). */
    public EscPos init(int codePage) {
        raw(ESC, 0x40);                 // ESC @  initialise
        raw(ESC, 0x74, codePage);       // ESC t n  select code page
        return this;
    }

    public EscPos text(String s) {
        byte[] b = s.getBytes(charset);   // characters the code page lacks become '?'
        out.writeBytes(b);
        return this;
    }

    public EscPos bold(boolean on) {
        return raw(ESC, 0x45, on ? 1 : 0);
    }

    /** Double-height text keeps the same number of characters per line, so tickets stay aligned but easy to read. */
    public EscPos doubleHeight(boolean on) {
        return raw(GS, 0x21, on ? 0x01 : 0x00);
    }

    public EscPos feed(int lines) {
        return raw(ESC, 0x64, lines);
    }

    /** Feed a little and partial-cut. */
    public EscPos cut() {
        return raw(GS, 0x56, 66, 3);
    }

    /** Pulse pin 2 to open a cash drawer plugged into the printer. */
    public EscPos openDrawer() {
        return raw(ESC, 0x70, 0, 25, 250);
    }

    public byte[] bytes() {
        return out.toByteArray();
    }

    private EscPos raw(int... b) {
        for (int v : b) out.write(v);
        return this;
    }
}
