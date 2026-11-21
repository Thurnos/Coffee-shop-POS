package com.brewpos.service;

import java.math.BigDecimal;

/** Loyalty tiers by lifetime spend. Placeholder numbers: tune them to your own margins. */
public enum LoyaltyTier {
    GOLD(new BigDecimal("300"), new BigDecimal("2")),
    SILVER(new BigDecimal("100"), new BigDecimal("1.5")),
    MEMBER(BigDecimal.ZERO, BigDecimal.ONE);

    public final BigDecimal minSpent;
    public final BigDecimal pointsPerEuro;

    LoyaltyTier(BigDecimal minSpent, BigDecimal pointsPerEuro) {
        this.minSpent = minSpent;
        this.pointsPerEuro = pointsPerEuro;
    }

    public static LoyaltyTier forSpent(BigDecimal totalSpent) {
        for (LoyaltyTier t : values()) {            // declared highest first
            if (totalSpent.compareTo(t.minSpent) >= 0) return t;
        }
        return MEMBER;
    }

    /** Whole points earned on an order total, rounded down. */
    public int pointsFor(BigDecimal orderTotal) {
        return orderTotal.multiply(pointsPerEuro).setScale(0, java.math.RoundingMode.DOWN).intValue();
    }
}
