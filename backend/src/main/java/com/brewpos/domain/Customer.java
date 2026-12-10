package com.brewpos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** Loyalty member, identified by phone number (digits only). */
@Entity
public class Customer {
    @Id
    private String phone;

    @Column(nullable = false)
    private String name;

    private int points;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalSpent = BigDecimal.ZERO;

    private int visits;

    protected Customer() {}

    public Customer(String phone, String name) {
        this.phone = phone;
        this.name = name;
    }

    public String getPhone() { return phone; }
    public String getName() { return name; }
    public int getPoints() { return points; }
    public BigDecimal getTotalSpent() { return totalSpent; }
    public int getVisits() { return visits; }
    public void setName(String name) { this.name = name; }

    /** Balance never goes below zero, even when a void reverses points already spent. */
    public void addPoints(int delta) { this.points = Math.max(0, this.points + delta); }
    public void addSpent(BigDecimal delta) { this.totalSpent = this.totalSpent.add(delta); }
    public void addVisits(int delta) { this.visits += delta; }
}
