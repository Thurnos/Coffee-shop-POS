package com.brewpos.printing;

import com.brewpos.config.PrintingProperties;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.Enums.PrintTarget;
import com.brewpos.domain.Enums.Station;
import com.brewpos.domain.PrintJob;
import com.brewpos.repo.PrintJobRepository;
import com.brewpos.service.NotFoundException;
import com.brewpos.service.TicketService;
import com.brewpos.service.TicketService.Ticket;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Puts print jobs in the queue. Saving a job happens in the same transaction as the sale, so a sale
 * can never exist without its tickets, and a printer problem can never block or undo a sale.
 */
@Service
public class PrintService {
    private final PrintJobRepository jobs;
    private final TicketService tickets;
    private final PrintingProperties props;

    public PrintService(PrintJobRepository jobs, TicketService tickets, PrintingProperties props) {
        this.jobs = jobs;
        this.tickets = tickets;
        this.props = props;
    }

    /** Station tickets first (food and drinks start sooner), then the customer receipt. */
    @Transactional
    public void enqueueOrder(CustomerOrder o, boolean receipt, boolean stationTickets) {
        if (!props.enabled()) return;
        if (stationTickets) {
            for (Ticket t : tickets.stationTickets(o)) {
                PrintTarget target = t.station() == Station.BARISTA ? PrintTarget.BARISTA : PrintTarget.KITCHEN;
                jobs.save(new PrintJob(o.getId(), target, cap(t.text()), false));
            }
        }
        if (receipt) {
            boolean kick = props.openDrawerOnCash() && o.getPaymentMethod() == PaymentMethod.CASH;
            jobs.save(new PrintJob(o.getId(), PrintTarget.RECEIPT, cap(tickets.receipt(o)), kick));
        }
    }

    /** A slip too long for the database column would otherwise fail the whole sale. */
    private static String cap(String s) {
        return s.length() > 19000 ? s.substring(0, 19000) : s;
    }

    /** One short slip per printer, to check cabling and paper. */
    @Transactional
    public void enqueueTestPages() {
        for (PrintTarget t : PrintTarget.values()) {
            jobs.save(new PrintJob(null, t, "*** TEST PAGE ***\nPrinter: " + t + "\nIf you can read this,\nthe printer works.\n", false));
        }
    }

    @Transactional(readOnly = true)
    public List<PrintJob> list(PrintStatus status) {
        return jobs.findTop100ByStatusOrderByIdDesc(status);
    }

    @Transactional
    public PrintJob retry(Long id) {
        PrintJob j = jobs.findById(id).orElseThrow(() -> new NotFoundException("Print job " + id + " not found"));
        j.resetForRetry();
        return j;
    }
}
