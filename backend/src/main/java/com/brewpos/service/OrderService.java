package com.brewpos.service;

import com.brewpos.api.Dtos.CreateOrderRequest;
import com.brewpos.api.Dtos.LineRequest;
import com.brewpos.api.Views;
import com.brewpos.domain.*;
import com.brewpos.domain.Enums.OrderStatus;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.domain.Enums.Size;
import com.brewpos.repo.CustomerRepository;
import com.brewpos.repo.MenuItemRepository;
import com.brewpos.printing.PrintService;
import com.brewpos.repo.OrderRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates, advances and voids orders. Prices ALWAYS come from the database,
 * never from the client, so a tampered request cannot change what something costs.
 */
@Service
public class OrderService {
    private final OrderRepository orders;
    private final MenuItemRepository menu;
    private final CustomerRepository customers;
    private final EventBroadcaster events;
    private final PrintService printing;
    private final StockService stock;
    private final ShiftService shifts;
    private final SettingsService settings;
    private final boolean shiftsRequired;
    private final int pointsPerCoupon;
    private final BigDecimal couponValue;

    public OrderService(OrderRepository orders, MenuItemRepository menu, CustomerRepository customers,
                        EventBroadcaster events, PrintService printing, StockService stock,
                        ShiftService shifts, SettingsService settings,
                        @Value("${brew.shifts.required:false}") boolean shiftsRequired,
                        @Value("${brew.loyalty.points-per-coupon}") int pointsPerCoupon,
                        @Value("${brew.loyalty.coupon-value}") BigDecimal couponValue) {
        this.orders = orders;
        this.menu = menu;
        this.customers = customers;
        this.events = events;
        this.printing = printing;
        this.stock = stock;
        this.shifts = shifts;
        this.settings = settings;
        this.shiftsRequired = shiftsRequired;
        this.pointsPerCoupon = pointsPerCoupon;
        this.couponValue = couponValue;
    }

    @Transactional
    public CustomerOrder create(CreateOrderRequest req) {
        if (shiftsRequired && shifts.current().isEmpty()) {
            throw new BusinessException("Open a shift (Shift tab) before taking orders");
        }
        // Lock every item involved, in id order (so two sales cannot deadlock), BEFORE reading its stock.
        req.lines().stream().map(LineRequest::menuItemId).distinct().sorted().forEach(id ->
                menu.lockById(id).orElseThrow(() -> new BusinessException("Unknown menu item " + id)));

        CustomerOrder order = new CustomerOrder();
        order.setType(req.type());
        order.setTableOrName(blankToNull(req.tableOrName()));
        order.setNote(blankToNull(req.note()));
        order.setCreatedBy(currentUsername());

        BigDecimal subtotal = BigDecimal.ZERO;
        for (LineRequest lr : req.lines()) {
            OrderLine line = buildLine(order, lr);
            order.getLines().add(line);
            subtotal = subtotal.add(line.lineTotal());
        }
        boolean menuChanged = stock.deduct(order.getLines());

        Customer customer = resolveCustomer(req);
        boolean redeem = req.redeemCoupon();
        if (redeem) {
            if (customer == null) throw new BusinessException("Enter the customer's phone number to redeem a coupon");
            if (customer.getPoints() < pointsPerCoupon) {
                throw new BusinessException("Not enough points: " + pointsPerCoupon + " needed, customer has "
                        + customer.getPoints());
            }
        }

        int discount = req.discountPercent() == null ? 0 : req.discountPercent();
        var price = PricingCalculator.calculate(subtotal, discount,
                redeem ? couponValue : BigDecimal.ZERO, req.tipPercent(), req.tipAmount());
        order.setDiscountPercent(discount);
        order.setAmounts(price.subtotal(), price.percentDiscount(), price.couponDiscount(), price.total(), price.tip());
        var vatRate = settings.get().getVatRate();
        order.setVat(vatRate, PricingCalculator.vatIncluded(price.total(), vatRate));

        order.setPaymentMethod(req.paymentMethod());
        if (req.paymentMethod() == PaymentMethod.CASH) {
            BigDecimal received = req.cashReceived();
            if (received == null || received.compareTo(price.toPay()) < 0) {
                throw new BusinessException("Cash received is less than the amount due (" + price.toPay() + ")");
            }
            order.setCashReceived(PricingCalculator.money(received));
            order.setChangeGiven(PricingCalculator.money(received.subtract(price.toPay())));
        }

        if (customer != null) {
            // Tier is judged on spend BEFORE this order, same as the prototype.
            int earned = LoyaltyTier.forSpent(customer.getTotalSpent()).pointsFor(price.total());
            int redeemed = redeem ? pointsPerCoupon : 0;
            customer.addPoints(earned - redeemed);
            customer.addSpent(price.total());
            customer.addVisits(1);
            order.setCustomer(customer);
            order.setPointsEarned(earned);
            order.setPointsRedeemed(redeemed);
            order.setSpentCredited(price.total());
            customers.save(customer);
        }

        CustomerOrder saved = orders.save(order);
        // Slips go into the print queue inside this same transaction; a printer fault can never undo the sale.
        printing.enqueueOrder(saved, !Boolean.FALSE.equals(req.printReceipt()), !Boolean.FALSE.equals(req.printTickets()));
        events.publishAfterCommit("order", Views.of(saved));
        if (menuChanged) events.publishAfterCommit("menu", "changed");
        return saved;
    }

    @Transactional
    public CustomerOrder advance(Long id) {
        CustomerOrder o = get(id);
        OrderStatus next = switch (o.getStatus()) {
            case NEW -> OrderStatus.PREPARING;
            case PREPARING -> OrderStatus.READY;
            case READY -> OrderStatus.DONE;
            case DONE, VOIDED -> throw new BusinessException("Order #" + id + " is already " + o.getStatus());
        };
        o.setStatus(next);
        events.publishAfterCommit("order", Views.of(o));
        return o;
    }

    /** Voiding removes the order from sales and undoes its loyalty effects. */
    @Transactional
    public CustomerOrder voidOrder(Long id) {
        CustomerOrder o = get(id);
        if (o.getStatus() == OrderStatus.VOIDED) throw new BusinessException("Order #" + id + " is already voided");
        o.setStatus(OrderStatus.VOIDED);
        o.setVoidedBy(currentUsername());
        Customer c = o.getCustomer();
        if (c != null) {
            c.addPoints(-o.getPointsEarned() + o.getPointsRedeemed());
            if (o.getSpentCredited() != null) c.addSpent(o.getSpentCredited().negate());
            c.addVisits(-1);
            customers.save(c);
        }
        if (stock.restore(o.getLines())) events.publishAfterCommit("menu", "changed");
        events.publishAfterCommit("order", Views.of(o));
        return o;
    }

    @Transactional(readOnly = true)
    public CustomerOrder get(Long id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Order #" + id + " not found"));
    }

    /** Orders still being worked on, oldest first (the barista/kitchen queue). */
    @Transactional(readOnly = true)
    public List<CustomerOrder> openQueue() {
        return orders.findByStatusInOrderByCreatedAtAsc(
                EnumSet.of(OrderStatus.NEW, OrderStatus.PREPARING, OrderStatus.READY));
    }

    // ---------- helpers ----------

    private OrderLine buildLine(CustomerOrder order, LineRequest lr) {
        MenuItem item = menu.findById(lr.menuItemId())
                .orElseThrow(() -> new BusinessException("Unknown menu item " + lr.menuItemId()));
        if (!item.isAvailable()) throw new BusinessException(item.getName() + " is currently unavailable");

        Size size = null;
        BigDecimal unit = item.getBasePrice();
        if (item.isSizeable()) {
            size = lr.size() == null ? Size.MEDIUM : lr.size();
            unit = unit.add(size.priceDelta);
        } else if (lr.size() != null) {
            throw new BusinessException(item.getName() + " does not come in sizes");
        }

        List<String> extras = new ArrayList<>();
        if (lr.optionIds() != null) {
            OptionGroup group = item.getOptionGroup();
            if (group == null && !lr.optionIds().isEmpty()) {
                throw new BusinessException(item.getName() + " has no extras");
            }
            for (Long optionId : lr.optionIds()) {
                ExtraOption opt = group.getOptions().stream()
                        .filter(x -> x.getId().equals(optionId)).findFirst()
                        .orElseThrow(() -> new BusinessException(
                                "Option " + optionId + " is not available for " + item.getName()));
                unit = unit.add(opt.getPrice());
                extras.add(opt.getName());
            }
        }
        return new OrderLine(order, item.getId(), item.getName(), size == null ? null : size.code, item.getStation(),
                PricingCalculator.money(unit), lr.quantity(), extras, blankToNull(lr.specialRequest()));
    }

    private Customer resolveCustomer(CreateOrderRequest req) {
        if (req.customerPhone() == null || req.customerPhone().isBlank()) return null;
        String phone = req.customerPhone().replaceAll("\\D", "");
        if (phone.length() < 4) throw new BusinessException("Phone number is too short");
        return customers.findById(phone).orElseGet(() -> {
            String name = req.customerName() == null || req.customerName().isBlank()
                    ? "Customer ..." + phone.substring(phone.length() - 4) : req.customerName().trim();
            return customers.save(new Customer(phone, name));
        });
    }

    /** Username of the logged-in staff member, or null outside a web request (tests, scheduled jobs). */
    private static String currentUsername() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken ? null : a.getName();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
