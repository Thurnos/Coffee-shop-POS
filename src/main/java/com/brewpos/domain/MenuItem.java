package com.brewpos.domain;

import com.brewpos.domain.Enums.Station;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
public class MenuItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal basePrice;

    private String emoji;

    /** Which ticket this item prints on. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Station station;

    /** Offers S/M/L cup sizes. */
    private boolean sizeable;

    private boolean available = true;

    /** Optional modifier set (null = no modifiers). */
    @ManyToOne(fetch = FetchType.EAGER)
    private OptionGroup optionGroup;

    /** Units left. Null means stock is not tracked for this item. */
    private Integer stockQuantity;

    /** "Running low" warning level; only meaningful when stock is tracked. */
    private int lowStockThreshold;

    protected MenuItem() {}

    public MenuItem(String name, String category, String basePrice, String emoji,
                    Station station, boolean sizeable, OptionGroup optionGroup) {
        this.name = name;
        this.category = category;
        this.basePrice = new BigDecimal(basePrice);
        this.emoji = emoji;
        this.station = station;
        this.sizeable = sizeable;
        this.optionGroup = optionGroup;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public BigDecimal getBasePrice() { return basePrice; }
    public String getEmoji() { return emoji; }
    public Station getStation() { return station; }
    public boolean isSizeable() { return sizeable; }
    public boolean isAvailable() { return available; }
    public OptionGroup getOptionGroup() { return optionGroup; }

    public void setName(String name) { this.name = name; }
    public void setCategory(String category) { this.category = category; }
    public void setBasePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public void setStation(Station station) { this.station = station; }
    public void setSizeable(boolean sizeable) { this.sizeable = sizeable; }
    public void setAvailable(boolean available) { this.available = available; }
    public void setOptionGroup(OptionGroup optionGroup) { this.optionGroup = optionGroup; }

    public Integer getStockQuantity() { return stockQuantity; }
    public int getLowStockThreshold() { return lowStockThreshold; }
    public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }
    public void setLowStockThreshold(int lowStockThreshold) { this.lowStockThreshold = lowStockThreshold; }
    public boolean isStockTracked() { return stockQuantity != null; }
    public boolean isLowOnStock() { return stockQuantity != null && stockQuantity <= lowStockThreshold; }
}
