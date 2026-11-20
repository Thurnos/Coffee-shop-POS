package com.brewpos.service;

import static org.junit.jupiter.api.Assertions.*;

import com.brewpos.api.Dtos.CreateOrderRequest;
import com.brewpos.api.Dtos.LineRequest;
import com.brewpos.domain.Customer;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Enums.Size;
import com.brewpos.domain.MenuItem;
import com.brewpos.repo.CustomerRepository;
import com.brewpos.repo.MenuItemRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Runs against an in-memory H2 database with the seeded menu. Each test rolls back. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:brewtest;DB_CLOSE_DELAY=-1")
@Transactional
class OrderServiceIT {
    @Autowired OrderService orders;
    @Autowired MenuItemRepository menu;
    @Autowired CustomerRepository customers;

    private MenuItem item(String name) {
        return menu.findAll().stream().filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
    }

    private CreateOrderRequest request(String phone, boolean redeem, PaymentMethod pay, BigDecimal cash,
                                       LineRequest... lines) {
        return new CreateOrderRequest(OrderType.DINE_IN, "5", null, List.of(lines), 0, null, null,
                phone, "Test", redeem, pay, cash);
    }

    @Test
    void largeLatteWithOatMilkIsPricedFromTheDatabase() {
        MenuItem latte = item("Latte");
        Long oat = latte.getOptionGroup().getOptions().stream()
                .filter(o -> o.getName().equals("Oat milk")).findFirst().orElseThrow().getId();
        // 3.80 base + 0.60 large + 0.50 oat = 4.90
        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CASH, new BigDecimal("5.00"),
                new LineRequest(latte.getId(), Size.LARGE, List.of(oat), null, 1)));
        assertEquals(new BigDecimal("4.90"), o.getTotal());
        assertEquals(new BigDecimal("0.10"), o.getChangeGiven());
    }

    @Test
    void cashShortfallIsRejected() {
        MenuItem espresso = item("Espresso");
        assertThrows(BusinessException.class, () -> orders.create(request(null, false, PaymentMethod.CASH,
                new BigDecimal("1.00"), new LineRequest(espresso.getId(), null, null, null, 1))));
    }

    @Test
    void loyaltyEarnRedeemAndVoidAreConsistent() {
        MenuItem club = item("Club sandwich");   // 6.90
        // Build up points: 10 x 6.90 = 69.00 -> 69 points as a MEMBER
        CustomerOrder big = orders.create(request("12345678", false, PaymentMethod.CARD, null,
                new LineRequest(club.getId(), null, null, null, 10)));
        Customer c = customers.findById("12345678").orElseThrow();
        assertEquals(69, c.getPoints());
        assertEquals(69, big.getPointsEarned());

        // Redeem the 50-point coupon on a 6.90 order: pays 1.90, earns 1 point, spends 50
        CustomerOrder small = orders.create(request("12345678", true, PaymentMethod.CARD, null,
                new LineRequest(club.getId(), null, null, null, 1)));
        assertEquals(new BigDecimal("1.90"), small.getTotal());
        assertEquals(69 - 50 + 1, c.getPoints());

        // Voiding the redeemed order gives the 50 points back and removes the earned point
        orders.voidOrder(small.getId());
        assertEquals(OrderStatus.VOIDED, small.getStatus());
        assertEquals(69, c.getPoints());
    }

    @Test
    void cannotRedeemWithoutEnoughPoints() {
        MenuItem espresso = item("Espresso");
        assertThrows(BusinessException.class, () -> orders.create(request("99998888", true, PaymentMethod.CARD,
                null, new LineRequest(espresso.getId(), null, null, null, 1))));
    }

    @Test
    void statusMovesForwardOnly() {
        MenuItem espresso = item("Espresso");
        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CARD, null,
                new LineRequest(espresso.getId(), null, null, null, 1)));
        assertEquals(OrderStatus.PREPARING, orders.advance(o.getId()).getStatus());
        assertEquals(OrderStatus.READY, orders.advance(o.getId()).getStatus());
        assertEquals(OrderStatus.DONE, orders.advance(o.getId()).getStatus());
        assertThrows(BusinessException.class, () -> orders.advance(o.getId()));
    }
}
