package com.brewpos.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** One selectable modifier: "Oat milk" +0.50, "NO cheese" +0.00 ... */
@Entity
public class ExtraOption {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private OptionGroup group;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    protected ExtraOption() {}

    ExtraOption(OptionGroup group, String name, BigDecimal price) {
        this.group = group;
        this.name = name;
        this.price = price;
    }

    public Long getId() { return id; }
    public OptionGroup getGroup() { return group; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public void setName(String name) { this.name = name; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
