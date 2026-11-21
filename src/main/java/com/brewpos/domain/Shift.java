package com.brewpos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A cash-drawer session: someone opens it with a starting float, sells, then closes it by counting the cash.
 * The expected amount and the difference are worked out and stored at closing time.
 */
@Entity
public class Shift {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant openedAt = Instant.now();

    @Column(nullable = false)
    private String openedBy;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal openingFloat;

    private Instant closedAt;
    private String closedBy;

    @Column(precision = 10, scale = 2) private BigDecimal cashSales;
    @Column(precision = 10, scale = 2) private BigDecimal expectedCash;
    @Column(precision = 10, scale = 2) private BigDecimal countedCash;
    /** counted - expected: negative means the drawer is short. */
    @Column(precision = 10, scale = 2) private BigDecimal variance;

    private String note;

    protected Shift() {}

    public Shift(String openedBy, BigDecimal openingFloat) {
        this.openedBy = openedBy;
        this.openingFloat = openingFloat;
    }

    public void close(String by, BigDecimal cashSales, BigDecimal expected, BigDecimal counted, String note) {
        this.closedAt = Instant.now();
        this.closedBy = by;
        this.cashSales = cashSales;
        this.expectedCash = expected;
        this.countedCash = counted;
        this.variance = counted.subtract(expected);
        this.note = note;
    }

    public boolean isOpen() { return closedAt == null; }

    public Long getId() { return id; }
    public Instant getOpenedAt() { return openedAt; }
    public String getOpenedBy() { return openedBy; }
    public BigDecimal getOpeningFloat() { return openingFloat; }
    public Instant getClosedAt() { return closedAt; }
    public String getClosedBy() { return closedBy; }
    public BigDecimal getCashSales() { return cashSales; }
    public BigDecimal getExpectedCash() { return expectedCash; }
    public BigDecimal getCountedCash() { return countedCash; }
    public BigDecimal getVariance() { return variance; }
    public String getNote() { return note; }
}
