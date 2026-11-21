package com.brewpos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure money maths, no Spring or database, so it is trivial to unit test.
 *
 * <pre>
 * total  = max(0, subtotal - subtotal * discount% - coupon)
 * tip    = custom amount if given, otherwise total * tip%
 * toPay  = total + tip
 * </pre>
 * Tips are not part of revenue: they are reported separately.
 */
public final class PricingCalculator {
    private PricingCalculator() {}

    public record Result(BigDecimal subtotal, BigDecimal percentDiscount, BigDecimal couponDiscount,
                         BigDecimal total, BigDecimal tip, BigDecimal toPay) {}

    public static Result calculate(BigDecimal subtotal, int discountPercent, BigDecimal coupon,
                                   BigDecimal tipPercent, BigDecimal tipAmount) {
        if (discountPercent < 0 || discountPercent > 100) {
            throw new IllegalArgumentException("Discount must be between 0 and 100 percent");
        }
        subtotal = money(subtotal);
        BigDecimal percentDiscount = money(subtotal.multiply(BigDecimal.valueOf(discountPercent))
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        BigDecimal afterPercent = subtotal.subtract(percentDiscount);
        // The coupon can never push the total below zero.
        BigDecimal appliedCoupon = coupon.min(afterPercent).max(BigDecimal.ZERO);
        BigDecimal total = money(afterPercent.subtract(appliedCoupon));

        BigDecimal tip;
        if (tipAmount != null && tipAmount.signum() > 0) {
            tip = money(tipAmount);
        } else if (tipPercent != null && tipPercent.signum() > 0) {
            tip = money(total.multiply(tipPercent).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        } else {
            tip = money(BigDecimal.ZERO);
        }
        return new Result(subtotal, percentDiscount, money(appliedCoupon), total, tip, money(total.add(tip)));
    }

    /**
     * The VAT contained in a VAT-inclusive amount: {@code total * rate / (100 + rate)}.
     * Example: a 12.00 sale at 20% contains 2.00 of VAT. A rate of zero (or none) means no VAT line.
     */
    public static BigDecimal vatIncluded(BigDecimal total, BigDecimal ratePercent) {
        if (ratePercent == null || ratePercent.signum() <= 0) return money(BigDecimal.ZERO);
        return money(total.multiply(ratePercent)
                .divide(BigDecimal.valueOf(100).add(ratePercent), 4, RoundingMode.HALF_UP));
    }

    public static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
