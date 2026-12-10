package com.brewpos.domain;

import com.brewpos.domain.Enums.PrintStatus;
import com.brewpos.domain.Enums.PrintTarget;
import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;

/**
 * One slip waiting to be printed. Jobs are saved in the database, so a printer being off,
 * the Wi-Fi dropping or the server restarting never loses a ticket: the dispatcher keeps retrying.
 * The text is captured when the order is made, so a reprint matches the original even if the menu changed.
 */
@Entity
public class PrintJob {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null for test pages. */
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PrintTarget target;

    @Column(nullable = false, length = 20000)
    private String content;

    /** Pop the cash drawer after printing (cash sales, receipt printer only). */
    private boolean openDrawer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PrintStatus status = PrintStatus.PENDING;

    private int attempts;

    @Column(length = 300)
    private String lastError;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant nextAttemptAt = Instant.now();

    private Instant printedAt;

    protected PrintJob() {}

    public PrintJob(Long orderId, PrintTarget target, String content, boolean openDrawer) {
        this.orderId = orderId;
        this.target = target;
        this.content = content;
        this.openDrawer = openDrawer;
    }

    public void markPrinted() {
        status = PrintStatus.PRINTED;
        printedAt = Instant.now();
        lastError = null;
    }

    /** Retry with growing delays (5 s, 15 s, 45 s ...) until maxAttempts, then give up as FAILED. */
    public void markAttemptFailed(String error, int maxAttempts) {
        attempts++;
        lastError = error == null ? "Unknown error" : error.substring(0, Math.min(error.length(), 290));
        if (attempts >= maxAttempts) {
            status = PrintStatus.FAILED;
        } else {
            nextAttemptAt = Instant.now().plus(Duration.ofSeconds(5L * (long) Math.pow(3, attempts - 1)));
        }
    }

    public void resetForRetry() {
        status = PrintStatus.PENDING;
        attempts = 0;
        nextAttemptAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public PrintTarget getTarget() { return target; }
    public String getContent() { return content; }
    public boolean isOpenDrawer() { return openDrawer; }
    public PrintStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getPrintedAt() { return printedAt; }
}
