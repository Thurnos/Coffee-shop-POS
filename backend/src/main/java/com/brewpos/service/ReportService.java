package com.brewpos.service;

import com.brewpos.api.Dtos.SalesSummary;
import com.brewpos.api.Dtos.TopItem;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.OrderLine;
import com.brewpos.repo.OrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final OrderRepository orders;
    private final ZoneId zone;

    public ReportService(OrderRepository orders, @Value("${brew.timezone:Europe/Sofia}") String zone) {
        this.orders = orders;
        this.zone = ZoneId.of(zone);
    }

    public LocalDate today() { return LocalDate.now(zone); }

    /** Orders for whole days from..to inclusive, newest first (includes voided ones, flagged by status). */
    @Transactional(readOnly = true)
    public List<CustomerOrder> ordersBetween(LocalDate from, LocalDate to) {
        return orders.findByCreatedAtBetweenOrderByCreatedAtDesc(
                from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant());
    }

    /** Sales for whole days from..to inclusive, in the shop's time zone. Voided orders are excluded from revenue. */
    @Transactional(readOnly = true)
    public SalesSummary summary(LocalDate from, LocalDate to) {
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<CustomerOrder> all = orders.findByCreatedAtBetweenOrderByCreatedAtDesc(start, end);

        BigDecimal revenue = BigDecimal.ZERO, cash = BigDecimal.ZERO, card = BigDecimal.ZERO;
        BigDecimal discounts = BigDecimal.ZERO, tips = BigDecimal.ZERO, vat = BigDecimal.ZERO;
        int count = 0, voided = 0;
        List<BigDecimal> byHour = new ArrayList<>();
        for (int h = 0; h < 24; h++) byHour.add(BigDecimal.ZERO);
        Map<String, Long> sold = new HashMap<>();

        for (CustomerOrder o : all) {
            if (o.getStatus() == OrderStatus.VOIDED) { voided++; continue; }
            count++;
            revenue = revenue.add(o.getTotal());
            if (o.getPaymentMethod() == PaymentMethod.CASH) cash = cash.add(o.getTotal());
            else card = card.add(o.getTotal());
            discounts = discounts.add(o.getPercentDiscount()).add(o.getCouponDiscount());
            tips = tips.add(o.getTip());
            vat = vat.add(o.getVatAmount());
            int hour = o.getCreatedAt().atZone(zone).getHour();
            byHour.set(hour, byHour.get(hour).add(o.getTotal()));
            for (OrderLine l : o.getLines()) sold.merge(l.getItemName(), (long) l.getQuantity(), Long::sum);
        }

        List<TopItem> top = sold.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(5).map(e -> new TopItem(e.getKey(), e.getValue())).toList();
        BigDecimal avg = count == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        return new SalesSummary(from.toString(), to.toString(), count, voided, revenue, avg, cash, card,
                discounts, tips, vat, byHour, top);
    }
}
