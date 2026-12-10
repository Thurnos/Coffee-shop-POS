package com.brewpos.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LoyaltyTierTest {
    @Test
    void tiersFollowLifetimeSpend() {
        assertEquals(LoyaltyTier.MEMBER, LoyaltyTier.forSpent(new BigDecimal("99.99")));
        assertEquals(LoyaltyTier.SILVER, LoyaltyTier.forSpent(new BigDecimal("100")));
        assertEquals(LoyaltyTier.GOLD, LoyaltyTier.forSpent(new BigDecimal("300")));
    }

    @Test
    void pointsAreRoundedDown() {
        assertEquals(12, LoyaltyTier.MEMBER.pointsFor(new BigDecimal("12.90")));
        assertEquals(19, LoyaltyTier.SILVER.pointsFor(new BigDecimal("13.00")));   // 19.5 -> 19
        assertEquals(26, LoyaltyTier.GOLD.pointsFor(new BigDecimal("13.00")));
    }
}
