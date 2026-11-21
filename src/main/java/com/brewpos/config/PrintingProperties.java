package com.brewpos.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Printing settings (application.yml, prefix brew.printing).
 *
 * <pre>
 * brew.printing.printers.receipt: { type: NETWORK, host: 192.168.1.50, port: 9100 }
 * brew.printing.printers.barista: { type: NETWORK, host: 192.168.1.51 }
 * brew.printing.printers.kitchen: { type: FILE, device: /dev/usb/lp0 }
 * </pre>
 * A station without its own printer falls back to the "receipt" printer; with none configured, slips go to the log.
 */
@ConfigurationProperties(prefix = "brew.printing")
public record PrintingProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("CP858") String charset,           // Java charset used to encode text
        @DefaultValue("19") int codePage,                // matching ESC t number on the printer (19 = CP858 on Epson-style models)
        @DefaultValue("42") int width,                   // characters per line: 42 for 80 mm paper, 32 for 58 mm
        @DefaultValue("false") boolean openDrawerOnCash,
        @DefaultValue("5") int maxAttempts,
        @DefaultValue("1500") long pollMs,
        Map<String, PrinterConfig> printers) {

    public PrintingProperties {
        printers = printers == null ? Map.of() : printers;
    }

    public enum Type { LOG, NETWORK, FILE }

    public record PrinterConfig(@DefaultValue("LOG") Type type, String host, @DefaultValue("9100") int port, String device) {}
}
