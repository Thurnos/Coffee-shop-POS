package com.brewpos.service;

import static org.junit.jupiter.api.Assertions.*;

import com.brewpos.api.Dtos.CreateOrderRequest;
import com.brewpos.api.Dtos.LineRequest;
import com.brewpos.api.Dtos.SettingsRequest;
import com.brewpos.domain.Customer;
import com.brewpos.domain.CustomerOrder;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Enums.PrintTarget;
import com.brewpos.domain.Enums.Size;
import com.brewpos.domain.MenuItem;
import com.brewpos.domain.Shift;
import com.brewpos.repo.CustomerRepository;
import com.brewpos.repo.MenuItemRepository;
import com.brewpos.repo.PrintJobRepository;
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
    @Autowired PrintJobRepository printJobs;
    @Autowired StockService stock;
    @Autowired ShiftService shifts;
    @Autowired SettingsService settings;
    @Autowired TicketService tickets;

    private MenuItem item(String name) {
        return menu.findAll().stream().filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
    }

    private CreateOrderRequest request(String phone, boolean redeem, PaymentMethod pay, BigDecimal cash,
                                       LineRequest... lines) {
        return new CreateOrderRequest(OrderType.DINE_IN, "5", null, List.of(lines), 0, null, null,
                phone, "Test", redeem, pay, cash, null, null);
    }

    private CreateOrderRequest requestNoTickets(PaymentMethod pay, LineRequest... lines) {
        return new CreateOrderRequest(OrderType.TAKEAWAY, "Anna", null, List.of(lines), 0, null, null,
                null, null, false, pay, null, true, false);
    }

    @Test
    void orderQueuesOneTicketPerStationAndTheReceipt() {
        MenuItem latte = item("Latte"), club = item("Club sandwich");
        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CARD, null,
                new LineRequest(latte.getId(), null, null, null, 1),
                new LineRequest(club.getId(), null, null, null, 1)));
        var mine = printJobs.findAll().stream().filter(j -> o.getId().equals(j.getOrderId())).toList();
        assertEquals(3, mine.size());
        assertTrue(mine.stream().anyMatch(j -> j.getTarget() == PrintTarget.BARISTA));
        assertTrue(mine.stream().anyMatch(j -> j.getTarget() == PrintTarget.KITCHEN));
        assertTrue(mine.stream().anyMatch(j -> j.getTarget() == PrintTarget.RECEIPT));
        // kitchen slips never show prices
        assertTrue(mine.stream().filter(j -> j.getTarget() == PrintTarget.KITCHEN)
                .noneMatch(j -> j.getContent().contains("EUR")));
    }

    @Test
    void ticketsCanBeSwitchedOff() {
        MenuItem latte = item("Latte");
        CustomerOrder o = orders.create(requestNoTickets(PaymentMethod.CARD,
                new LineRequest(latte.getId(), null, null, null, 1)));
        var mine = printJobs.findAll().stream().filter(j -> o.getId().equals(j.getOrderId())).toList();
        assertEquals(1, mine.size());
        assertEquals(PrintTarget.RECEIPT, mine.get(0).getTarget());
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
    void trackedStockCountsDownSellsOutAndComesBackOnVoid() {
        MenuItem cake = item("Cheesecake slice");
        stock.set(cake.getId(), 2, 1);
        assertFalse(cake.isLowOnStock());

        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CARD, null,
                new LineRequest(cake.getId(), null, null, null, 2)));
        assertEquals(0, cake.getStockQuantity());
        assertFalse(cake.isAvailable(), "selling the last unit switches the item off");
        assertTrue(o.getLines().get(0).isStockDeducted());

        orders.voidOrder(o.getId());
        assertEquals(2, cake.getStockQuantity());
        assertTrue(cake.isAvailable(), "voiding brings it back on sale");
    }

    @Test
    void cannotSellMoreThanIsLeft() {
        MenuItem cake = item("Cheesecake slice");
        stock.set(cake.getId(), 1, 0);
        BusinessException e = assertThrows(BusinessException.class, () -> orders.create(request(null, false,
                PaymentMethod.CARD, null, new LineRequest(cake.getId(), null, null, null, 2))));
        assertEquals("Only 1 left of Cheesecake slice", e.getMessage());
    }

    @Test
    void itemsWithoutAStockNumberAreNeverCounted() {
        MenuItem espresso = item("Espresso");
        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CARD, null,
                new LineRequest(espresso.getId(), null, null, null, 3)));
        assertNull(espresso.getStockQuantity());
        assertTrue(espresso.isAvailable());
        assertFalse(o.getLines().get(0).isStockDeducted());
    }

    @Test
    void vatIsStoredAtSaleTimeAndShownOnTheReceipt() {
        settings.update(new SettingsRequest("Test Cafe", "1 Main St", null, "BG123", new BigDecimal("20"), "See you soon"));
        MenuItem club = item("Club sandwich");   // 6.90 including VAT -> 1.15 VAT
        CustomerOrder o = orders.create(request(null, false, PaymentMethod.CARD, null,
                new LineRequest(club.getId(), null, null, null, 1)));
        assertEquals(new BigDecimal("1.15"), o.getVatAmount());

        settings.update(new SettingsRequest("Test Cafe", "1 Main St", null, "BG123", BigDecimal.ZERO, "See you soon"));
        assertEquals(new BigDecimal("1.15"), o.getVatAmount(), "changing the rate later must not rewrite old sales");

        String receipt = tickets.receipt(o);
        assertTrue(receipt.contains("Test Cafe"));
        assertTrue(receipt.contains("1 Main St"));
        assertTrue(receipt.contains("VAT no. BG123"));
        assertTrue(receipt.contains("incl. VAT 20%"));
        assertTrue(receipt.contains("See you soon"));
    }

    @Test
    void shiftExpectedCashIsFloatPlusCashTakenIgnoringCardsAndVoids() {
        shifts.open(new BigDecimal("50.00"), "tester");
        MenuItem espresso = item("Espresso"), latte = item("Latte"), americano = item("Americano");

        orders.create(request(null, false, PaymentMethod.CASH, new BigDecimal("5.00"),            // cash taken: 2.20
                new LineRequest(espresso.getId(), null, null, null, 1)));
        orders.create(request(null, false, PaymentMethod.CARD, null,                              // card: not drawer cash
                new LineRequest(latte.getId(), null, null, null, 1)));
        CustomerOrder voided = orders.create(request(null, false, PaymentMethod.CASH, new BigDecimal("5.00"),
                new LineRequest(americano.getId(), null, null, null, 1)));
        orders.voidOrder(voided.getId());                                                         // voided: not counted

        Shift closed = shifts.close(new BigDecimal("52.00"), "all good", "tester");
        assertEquals(new BigDecimal("2.20"), closed.getCashSales());
        assertEquals(new BigDecimal("52.20"), closed.getExpectedCash());
        assertEquals(new BigDecimal("-0.20"), closed.getVariance());      // drawer is 20 cents short
        assertFalse(closed.isOpen());
        assertTrue(shifts.current().isEmpty());
    }

    @Test
    void onlyOneShiftCanBeOpenAndClosingNeedsAnOpenShift() {
        assertThrows(BusinessException.class, () -> shifts.close(new BigDecimal("1"), null, "tester"));
        shifts.open(new BigDecimal("10"), "tester");
        assertThrows(BusinessException.class, () -> shifts.open(new BigDecimal("10"), "tester"));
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
