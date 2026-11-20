package com.brewpos.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PricingCalculatorTest {
    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    void noDiscountNoTip() {
        var r = PricingCalculator.calculate(d("10.00"), 0, BigDecimal.ZERO, null, null);
        assertEquals(d("10.00"), r.total());
        assertEquals(d("0.00"), r.tip());
        assertEquals(d("10.00"), r.toPay());
    }

    @Test
    void percentDiscountThenCouponThenTipOnDiscountedTotal() {
        // 20.00 - 10% (2.00) - coupon 5.00 = 13.00; 10% tip = 1.30
        var r = PricingCalculator.calculate(d("20.00"), 10, d("5.00"), d("10"), null);
        assertEquals(d("2.00"), r.percentDiscount());
        assertEquals(d("5.00"), r.couponDiscount());
        assertEquals(d("13.00"), r.total());
        assertEquals(d("1.30"), r.tip());
        assertEquals(d("14.30"), r.toPay());
    }

    @Test
    void couponCannotMakeTotalNegative() {
        var r = PricingCalculator.calculate(d("3.00"), 0, d("5.00"), null, null);
        assertEquals(d("0.00"), r.total());
        assertEquals(d("3.00"), r.couponDiscount());   // only the part actually used
    }

    @Test
    void customTipAmountWinsOverPercent() {
        var r = PricingCalculator.calculate(d("10.00"), 0, BigDecimal.ZERO, d("15"), d("2.00"));
        assertEquals(d("2.00"), r.tip());
    }

    @Test
    void rejectsDiscountOver100() {
        assertThrows(IllegalArgumentException.class,
                () -> PricingCalculator.calculate(d("10"), 101, BigDecimal.ZERO, null, null));
    }
}
