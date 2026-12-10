package com.brewpos.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.math.BigDecimal;

/** The shop's details, printed on receipts. A single row with id 1 (created by the first migration). */
@Entity
public class ShopSettings {
    public static final long ID = 1L;

    @Id
    private Long id = ID;

    @Column(nullable = false, length = 100)
    private String shopName = "BREW CAFE";

    @Column(length = 200)
    private String address;

    @Column(length = 40)
    private String phone;

    @Column(length = 40)
    private String vatNumber;

    /** Percent, e.g. 20.00. Zero switches the VAT line off. Menu prices are treated as VAT-inclusive. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate = BigDecimal.ZERO;

    @Column(nullable = false, length = 200)
    private String receiptFooter = "Thank you!";

    protected ShopSettings() {}

    public static ShopSettings defaults() { return new ShopSettings(); }

    public Long getId() { return id; }
    public String getShopName() { return shopName; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getVatNumber() { return vatNumber; }
    public BigDecimal getVatRate() { return vatRate; }
    public String getReceiptFooter() { return receiptFooter; }

    public void update(String shopName, String address, String phone, String vatNumber,
                       BigDecimal vatRate, String receiptFooter) {
        this.shopName = shopName;
        this.address = address;
        this.phone = phone;
        this.vatNumber = vatNumber;
        this.vatRate = vatRate;
        this.receiptFooter = receiptFooter;
    }
}
