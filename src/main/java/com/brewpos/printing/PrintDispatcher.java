package com.brewpos.printing;

import com.brewpos.config.PrintingProperties;
import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.Enums.PrintTarget;
import com.brewpos.domain.PrintJob;
import com.brewpos.repo.PrintJobRepository;
import java.nio.charset.Charset;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background worker: every second or so, prints whatever is waiting in the queue.
 * Not transactional on purpose, so slow printer I/O never holds a database transaction open.
 */
@Component
public class PrintDispatcher {
    private static final Logger log = LoggerFactory.getLogger(PrintDispatcher.class);

    private final PrintJobRepository jobs;
    private final PrinterRegistry printers;
    private final PrintingProperties props;
    private final Charset charset;

    public PrintDispatcher(PrintJobRepository jobs, PrinterRegistry printers, PrintingProperties props) {
        this.jobs = jobs;
        this.printers = printers;
        this.props = props;
        this.charset = Charset.forName(props.charset());   // fails at startup on a typo, not at 7 am
    }

    @Scheduled(fixedDelayString = "${brew.printing.poll-ms:1500}")
    public void drain() {
        if (!props.enabled()) return;
        // If one printer is unreachable, skip its other jobs this round so it cannot stall the rest.
        Set<PrintTarget> blocked = EnumSet.noneOf(PrintTarget.class);
        for (PrintJob job : jobs.findTop30ByStatusAndNextAttemptAtLessThanEqualOrderByIdAsc(PrintStatus.PENDING, Instant.now())) {
            if (blocked.contains(job.getTarget())) continue;
            try {
                printers.forTarget(job.getTarget()).print(job.getContent(), render(job));
                job.markPrinted();
            } catch (Exception e) {
                job.markAttemptFailed(e.getClass().getSimpleName() + ": " + e.getMessage(), props.maxAttempts());
                blocked.add(job.getTarget());
                log.warn("Print job {} to {} failed (attempt {}): {}", job.getId(), job.getTarget(), job.getAttempts(), e.toString());
            }
            jobs.save(job);
        }
    }

    /** Station tickets are printed bold and double height so they can be read at arm's length. */
    byte[] render(PrintJob job) {
        EscPos p = new EscPos(charset).init(props.codePage());
        boolean ticket = job.getTarget() != PrintTarget.RECEIPT;
        if (ticket) p.bold(true).doubleHeight(true);
        p.text(job.getContent());
        if (ticket) p.doubleHeight(false).bold(false);
        p.feed(3).cut();
        if (job.isOpenDrawer()) p.openDrawer();
        return p.bytes();
    }
}
