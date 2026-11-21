package com.brewpos.printing;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A way of getting bytes to one physical printer. */
public interface PrinterDriver {
    /** @param plainText readable version of the slip (used by the log driver); @param escPos what real printers get. */
    void print(String plainText, byte[] escPos) throws IOException;

    /** Short description for the status screen. */
    String describe();

    /** Development driver: writes the slip to the application log. Needs no hardware. */
    final class Log implements PrinterDriver {
        private static final Logger log = LoggerFactory.getLogger("brewpos.printer");

        @Override public void print(String plainText, byte[] escPos) {
            log.info("\n----- PRINT (log printer) -----\n{}\n-------------------------------", plainText);
        }

        @Override public String describe() { return "LOG (no printer, slips appear in the server log)"; }
    }

    /** Ethernet / Wi-Fi printers listen for raw ESC/POS on TCP port 9100. */
    final class Network implements PrinterDriver {
        private final String host;
        private final int port;

        public Network(String host, int port) {
            this.host = host;
            this.port = port;
        }

        @Override public void print(String plainText, byte[] escPos) throws IOException {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 3000);   // fail fast when the printer is off
                s.setSoTimeout(3000);
                OutputStream o = s.getOutputStream();
                o.write(escPos);
                o.flush();
            }
        }

        @Override public String describe() { return "NETWORK " + host + ":" + port; }
    }

    /**
     * USB printers on Linux appear as /dev/usb/lp0; a printer shared on Windows can be written as
     * \\computer\ShareName. Bluetooth printers paired as a serial port (COM5, /dev/rfcomm0) also work.
     */
    final class File implements PrinterDriver {
        private final String device;

        public File(String device) {
            this.device = device;
        }

        @Override public void print(String plainText, byte[] escPos) throws IOException {
            try (FileOutputStream f = new FileOutputStream(device, true)) {
                f.write(escPos);
                f.flush();
            }
        }

        @Override public String describe() { return "FILE " + device; }
    }
}
