package com.brewpos.printing;

import com.brewpos.config.PrintingProperties;
import com.brewpos.config.PrintingProperties.PrinterConfig;
import com.brewpos.domain.Enums.PrintTarget;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Maps each target (receipt, barista, kitchen) to a driver, falling back to the receipt printer. */
@Component
public class PrinterRegistry {
    private final Map<PrintTarget, PrinterDriver> drivers = new EnumMap<>(PrintTarget.class);

    public PrinterRegistry(PrintingProperties props) {
        PrinterDriver fallback = build(props.printers().get("receipt"));
        for (PrintTarget t : PrintTarget.values()) {
            PrinterConfig cfg = props.printers().get(t.name().toLowerCase());
            drivers.put(t, cfg != null ? build(cfg) : fallback);
        }
    }

    public PrinterDriver forTarget(PrintTarget target) {
        return drivers.get(target);
    }

    public Map<PrintTarget, PrinterDriver> all() {
        return drivers;
    }

    private static PrinterDriver build(PrinterConfig cfg) {
        if (cfg == null) return new PrinterDriver.Log();
        return switch (cfg.type()) {
            case LOG -> new PrinterDriver.Log();
            case NETWORK -> {
                if (cfg.host() == null || cfg.host().isBlank()) throw new IllegalStateException("Network printer needs a host");
                yield new PrinterDriver.Network(cfg.host(), cfg.port());
            }
            case FILE -> {
                if (cfg.device() == null || cfg.device().isBlank()) throw new IllegalStateException("File printer needs a device");
                yield new PrinterDriver.File(cfg.device());
            }
        };
    }
}
