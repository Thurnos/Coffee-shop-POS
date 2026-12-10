package com.brewpos.service;

import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Shift;
import com.brewpos.repo.OrderRepository;
import com.brewpos.repo.ShiftRepository;
import com.brewpos.repo.ShopSettingsRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cash-drawer shifts. Open with a starting float, close by counting the cash.
 * Expected cash = float + cash taken (including cash tips) since the shift opened, not counting voided orders.
 * Cash sales are worked out at closing time: a cash order voided AFTER the shift was closed does not change
 * that shift's stored figures.
 */
@Service
public class ShiftService {
    private final ShiftRepository shifts;
    private final OrderRepository orders;
    private final ShopSettingsRepository gate;

    public ShiftService(ShiftRepository shifts, OrderRepository orders, ShopSettingsRepository gate) {
        this.shifts = shifts;
        this.orders = orders;
        this.gate = gate;
    }

    @Transactional(readOnly = true)
    public Optional<Shift> current() {
        return shifts.findFirstByClosedAtIsNullOrderByIdDesc();
    }

    @Transactional
    public Shift open(BigDecimal openingFloat, String by) {
        gate.lockRow();                                   // one open/close at a time
        current().ifPresent(s -> {
            throw new BusinessException("A shift is already open (opened by " + s.getOpenedBy() + ")");
        });
        return shifts.save(new Shift(by == null ? "unknown" : by, PricingCalculator.money(openingFloat)));
    }

    @Transactional
    public Shift close(BigDecimal countedCash, String note, String by) {
        gate.lockRow();
        Shift s = current().orElseThrow(() -> new BusinessException("There is no open shift to close"));
        BigDecimal cash = cashSales(s.getOpenedAt(), Instant.now());
        BigDecimal expected = PricingCalculator.money(s.getOpeningFloat().add(cash));
        s.close(by == null ? "unknown" : by, cash, expected, PricingCalculator.money(countedCash),
                note == null || note.isBlank() ? null : note.trim());
        return s;
    }

    /** Cash taken between two moments: total plus tip of every non-voided cash order (= cash received minus change). */
    @Transactional(readOnly = true)
    public BigDecimal cashSales(Instant from, Instant to) {
        BigDecimal sum = BigDecimal.ZERO;
        for (CustomerOrder o : orders.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to)) {
            if (o.getStatus() != OrderStatus.VOIDED && o.getPaymentMethod() == PaymentMethod.CASH) {
                sum = sum.add(o.getTotal()).add(o.getTip());
            }
        }
        return PricingCalculator.money(sum);
    }

    @Transactional(readOnly = true)
    public List<Shift> recent() {
        return shifts.findTop60ByOrderByIdDesc();
    }
}
