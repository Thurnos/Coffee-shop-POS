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

    public static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
