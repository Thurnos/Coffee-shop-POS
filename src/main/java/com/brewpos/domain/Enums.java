package com.brewpos.domain;

import java.math.BigDecimal;

/** Small shared enums. Kept in one file because each is tiny. */
public final class Enums {
    private Enums() {}

    public enum Station { BARISTA, KITCHEN }

    public enum OrderType { DINE_IN, TAKEAWAY }

    public enum OrderStatus { NEW, PREPARING, READY, DONE, VOIDED }

    public enum PaymentMethod { CASH, CARD }

    /** OWNER: everything. CASHIER: sell, customers, sold-out toggle. BARISTA: queue only. */
    public enum Role { OWNER, CASHIER, BARISTA }

    /** Which physical printer a job goes to. */
    public enum PrintTarget { RECEIPT, BARISTA, KITCHEN }

    public enum PrintStatus { PENDING, PRINTED, FAILED }

    /** Cup sizes. MEDIUM is the base price. */
    public enum Size {
        SMALL("S", "250 ml", new BigDecimal("-0.40")),
        MEDIUM("M", "350 ml", BigDecimal.ZERO),
        LARGE("L", "450 ml", new BigDecimal("0.60"));

        public final String code;
        public final String volume;
        public final BigDecimal priceDelta;

        Size(String code, String volume, BigDecimal priceDelta) {
            this.code = code;
            this.volume = volume;
            this.priceDelta = priceDelta;
        }
    }
}
