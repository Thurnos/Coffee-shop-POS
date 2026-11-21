package com.brewpos.domain;

import com.brewpos.domain.Enums.Station;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * One line of an order. Names and prices are copied at order time so that
 * later menu edits never change history or old receipts.
 */
@Entity
public class OrderLine {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private CustomerOrder order;

    @Column(nullable = false)
    private String itemName;

    /** "S", "M", "L" or null when the item has no sizes. */
    private String sizeCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Station station;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    private int quantity;

    @ElementCollection
    @CollectionTable(name = "order_line_extras")
    @Column(name = "extra")
    private List<String> extras = new ArrayList<>();

    /** Free-text request from the cashier, e.g. "less sugar". */
    private String specialRequest;

    /** Which menu item this was (no foreign key: deleting an item must not touch history). */
    private Long menuItemId;

    /** True when this sale took units out of stock, so a void knows to put them back. */
    private boolean stockDeducted;

    protected OrderLine() {}

    public OrderLine(CustomerOrder order, Long menuItemId, String itemName, String sizeCode, Station station,
                     BigDecimal unitPrice, int quantity, List<String> extras, String specialRequest) {
        this.order = order;
        this.menuItemId = menuItemId;
        this.itemName = itemName;
        this.sizeCode = sizeCode;
        this.station = station;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.extras = new ArrayList<>(extras);
        this.specialRequest = specialRequest;
    }

    public BigDecimal lineTotal() { return unitPrice.multiply(BigDecimal.valueOf(quantity)); }

    /** "Latte (L)" style display name. */
    public String displayName() { return sizeCode == null ? itemName : itemName + " (" + sizeCode + ")"; }

    public Long getMenuItemId() { return menuItemId; }
    public boolean isStockDeducted() { return stockDeducted; }
    public void markStockDeducted() { this.stockDeducted = true; }

    public Long getId() { return id; }
    public String getItemName() { return itemName; }
    public String getSizeCode() { return sizeCode; }
    public Station getStation() { return station; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public List<String> getExtras() { return extras; }
    public String getSpecialRequest() { return specialRequest; }
}
