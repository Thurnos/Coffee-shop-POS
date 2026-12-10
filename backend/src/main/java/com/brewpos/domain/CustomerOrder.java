package com.brewpos.domain;

import com.brewpos.domain.Enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** A sale. The database id doubles as the order number shown on tickets. */
@Entity
@Table(name = "orders")
public class CustomerOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.NEW;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderType type;

    /** Table number for dine-in, customer name for takeaway. */
    private String tableOrName;
    private String note;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(precision = 10, scale = 2) private BigDecimal subtotal;
    private int discountPercent;
    @Column(precision = 10, scale = 2) private BigDecimal percentDiscount;
    @Column(precision = 10, scale = 2) private BigDecimal couponDiscount;
    @Column(precision = 10, scale = 2) private BigDecimal total;
    @Column(precision = 10, scale = 2) private BigDecimal tip;

    /** VAT rate in force when the sale was made, and the VAT contained in the total (prices include VAT). */
    @Column(precision = 5, scale = 2) private BigDecimal vatRate = BigDecimal.ZERO;
    @Column(precision = 10, scale = 2) private BigDecimal vatAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;
    @Column(precision = 10, scale = 2) private BigDecimal cashReceived;
    @Column(precision = 10, scale = 2) private BigDecimal changeGiven;

    @ManyToOne(fetch = FetchType.LAZY)
    private Customer customer;
    private int pointsEarned;
    private int pointsRedeemed;
    /** Spend counted toward the customer's tier; remembered so a void can reverse it exactly. */
    @Column(precision = 10, scale = 2) private BigDecimal spentCredited;

    /** Staff usernames, for accountability. Null for orders made without a login (tests). */
    private String createdBy;
    private String voidedBy;

    public BigDecimal getVatRate() { return vatRate; }
    public BigDecimal getVatAmount() { return vatAmount; }
    public void setVat(BigDecimal rate, BigDecimal amount) { this.vatRate = rate; this.vatAmount = amount; }

    public String getCreatedBy() { return createdBy; }
    public String getVoidedBy() { return voidedBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public void setVoidedBy(String voidedBy) { this.voidedBy = voidedBy; }

    public Long getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public OrderStatus getStatus() { return status; }
    public OrderType getType() { return type; }
    public String getTableOrName() { return tableOrName; }
    public String getNote() { return note; }
    public List<OrderLine> getLines() { return lines; }
    public BigDecimal getSubtotal() { return subtotal; }
    public int getDiscountPercent() { return discountPercent; }
    public BigDecimal getPercentDiscount() { return percentDiscount; }
    public BigDecimal getCouponDiscount() { return couponDiscount; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getTip() { return tip; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public BigDecimal getCashReceived() { return cashReceived; }
    public BigDecimal getChangeGiven() { return changeGiven; }
    public Customer getCustomer() { return customer; }
    public int getPointsEarned() { return pointsEarned; }
    public int getPointsRedeemed() { return pointsRedeemed; }
    public BigDecimal getSpentCredited() { return spentCredited; }

    public void setStatus(OrderStatus status) { this.status = status; }
    public void setType(OrderType type) { this.type = type; }
    public void setTableOrName(String tableOrName) { this.tableOrName = tableOrName; }
    public void setNote(String note) { this.note = note; }
    public void setDiscountPercent(int discountPercent) { this.discountPercent = discountPercent; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; }
    public void setCashReceived(BigDecimal cashReceived) { this.cashReceived = cashReceived; }
    public void setChangeGiven(BigDecimal changeGiven) { this.changeGiven = changeGiven; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public void setPointsEarned(int pointsEarned) { this.pointsEarned = pointsEarned; }
    public void setPointsRedeemed(int pointsRedeemed) { this.pointsRedeemed = pointsRedeemed; }
    public void setSpentCredited(BigDecimal spentCredited) { this.spentCredited = spentCredited; }

    public void setAmounts(BigDecimal subtotal, BigDecimal percentDiscount, BigDecimal couponDiscount,
                           BigDecimal total, BigDecimal tip) {
        this.subtotal = subtotal;
        this.percentDiscount = percentDiscount;
        this.couponDiscount = couponDiscount;
        this.total = total;
        this.tip = tip;
    }
}
