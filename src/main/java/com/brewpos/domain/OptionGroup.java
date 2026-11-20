package com.brewpos.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/** A set of modifiers that menu items can share, e.g. "drink", "sandwich", "pastry". */
@Entity
public class OptionGroup {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ExtraOption> options = new ArrayList<>();

    protected OptionGroup() {}

    public OptionGroup(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public ExtraOption add(String optionName, String price) {
        ExtraOption o = new ExtraOption(this, optionName, new java.math.BigDecimal(price));
        options.add(o);
        return o;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public List<ExtraOption> getOptions() { return options; }
}
