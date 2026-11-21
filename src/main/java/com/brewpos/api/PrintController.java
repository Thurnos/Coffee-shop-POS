package com.brewpos.api;

import com.brewpos.api.Dtos.PrintJobView;
import com.brewpos.api.Dtos.PrinterView;
import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.PrintJob;
import com.brewpos.printing.PrintService;
import com.brewpos.printing.PrinterRegistry;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Owner-only printer diagnostics. */
@RestController
@RequestMapping("/api/print")
public class PrintController {
    private final PrintService printing;
    private final PrinterRegistry registry;

    public PrintController(PrintService printing, PrinterRegistry registry) {
        this.printing = printing;
        this.registry = registry;
    }

    /** Which driver each station uses. */
    @GetMapping("/printers")
    public List<PrinterView> printers() {
        return registry.all().entrySet().stream()
                .map(e -> new PrinterView(e.getKey(), e.getValue().describe())).toList();
    }

    /** Jobs in a given state (PENDING = still trying, FAILED = gave up, PRINTED = done). */
    @GetMapping("/jobs")
    public List<PrintJobView> jobs(@RequestParam(defaultValue = "FAILED") PrintStatus status) {
        return printing.list(status).stream().map(PrintController::view).toList();
    }

    @PostMapping("/jobs/{id}/retry")
    public PrintJobView retry(@PathVariable Long id) {
        return view(printing.retry(id));
    }

    @PostMapping("/test")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> test() {
        printing.enqueueTestPages();
        return Map.of("message", "Test pages queued");
    }

    private static PrintJobView view(PrintJob j) {
        return new PrintJobView(j.getId(), j.getOrderId(), j.getTarget(), j.getStatus(), j.getAttempts(),
                j.getLastError(), j.getCreatedAt());
    }
}
