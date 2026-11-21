package com.brewpos.api;

import com.brewpos.api.Dtos.OrderView;
import com.brewpos.api.Dtos.SalesSummary;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.service.ReportService;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Dates are ISO (2026-11-21) and default to today in the shop's time zone. */
@RestController
@RequestMapping("/api/reports")
@Transactional(readOnly = true)
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/summary")
    public SalesSummary summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate f = from == null ? reports.today() : from;
        return reports.summary(f, to == null ? f : to);
    }

    @GetMapping("/orders")
    public List<OrderView> orders(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate f = from == null ? reports.today() : from;
        return reports.ordersBetween(f, to == null ? f : to).stream().map(Views::of).toList();
    }

    /** Opens directly in Excel or Google Sheets. */
    @GetMapping(value = "/orders.csv", produces = "text/csv")
    public String csv(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate f = from == null ? reports.today() : from;
        StringBuilder sb = new StringBuilder("order,time,type,table_or_name,items,discount_pct,total,tip,payment,status\n");
        for (CustomerOrder o : reports.ordersBetween(f, to == null ? f : to)) {
            String items = o.getLines().stream().map(l -> l.getQuantity() + "x " + l.displayName())
                    .collect(Collectors.joining("; "));
            sb.append(o.getId()).append(',')
              .append(cell(o.getCreatedAt().toString())).append(',')
              .append(o.getType()).append(',')
              .append(cell(o.getTableOrName())).append(',')
              .append(cell(items)).append(',')
              .append(o.getDiscountPercent()).append(',')
              .append(o.getTotal()).append(',')
              .append(o.getTip()).append(',')
              .append(o.getPaymentMethod()).append(',')
              .append(o.getStatus()).append('\n');
        }
        return sb.toString();
    }

    /** Quote every text cell; also defuses spreadsheet formula injection from customer-typed names. */
    private static String cell(String s) {
        if (s == null) return "\"\"";
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
