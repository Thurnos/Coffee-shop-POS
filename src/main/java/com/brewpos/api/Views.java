package com.brewpos.api;

import com.brewpos.api.Dtos.*;
import com.brewpos.domain.*;
import com.brewpos.service.LoyaltyTier;
import com.brewpos.service.PricingCalculator;
import java.math.BigDecimal;
import java.util.List;

/** Entity to DTO mapping. Call inside a transaction (some relations are lazy). */
public final class Views {
    private Views() {}

    public static MenuItemView of(MenuItem m) {
        return new MenuItemView(m.getId(), m.getName(), m.getCategory(), m.getBasePrice(), m.getEmoji(),
                m.getStation(), m.isSizeable(), m.isAvailable(),
                m.getOptionGroup() == null ? null : m.getOptionGroup().getCode(),
                m.getStockQuantity(), m.getLowStockThreshold());
    }

    public static OptionGroupView of(OptionGroup g) {
        return new OptionGroupView(g.getCode(), g.getName(),
                g.getOptions().stream().map(o -> new OptionView(o.getId(), o.getName(), o.getPrice())).toList());
    }

    public static OrderView of(CustomerOrder o) {
        List<LineView> lines = o.getLines().stream()
                .map(l -> new LineView(l.displayName(), l.getSizeCode(), l.getStation(), l.getQuantity(),
                        l.getUnitPrice(), PricingCalculator.money(l.lineTotal()), l.getExtras(), l.getSpecialRequest()))
                .toList();
        Customer c = o.getCustomer();
        BigDecimal toPay = o.getTotal().add(o.getTip());
        return new OrderView(o.getId(), o.getCreatedAt(), o.getStatus(), o.getType(), o.getTableOrName(),
                o.getNote(), lines, o.getSubtotal(), o.getDiscountPercent(), o.getPercentDiscount(),
                o.getCouponDiscount(), o.getTotal(), o.getTip(), toPay, o.getPaymentMethod(),
                o.getCashReceived(), o.getChangeGiven(),
                c == null ? null : c.getName(),
                c == null ? null : o.getPointsEarned(),
                c == null ? null : c.getPoints(),
                o.getCreatedBy(), o.getVoidedBy());
    }

    public static CustomerView of(Customer c, int pointsPerCoupon) {
        return new CustomerView(c.getPhone(), c.getName(), c.getPoints(), c.getTotalSpent(), c.getVisits(),
                LoyaltyTier.forSpent(c.getTotalSpent()).name(), c.getPoints() >= pointsPerCoupon);
    }
}
