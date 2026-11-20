package com.brewpos.api;

import com.brewpos.api.Dtos.CustomerRequest;
import com.brewpos.api.Dtos.CustomerView;
import com.brewpos.domain.Customer;
import com.brewpos.repo.CustomerRepository;
import com.brewpos.service.BusinessException;
import com.brewpos.service.NotFoundException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
@Transactional
public class CustomerController {
    private final CustomerRepository customers;
    private final int pointsPerCoupon;

    public CustomerController(CustomerRepository customers,
                              @Value("${brew.loyalty.points-per-coupon}") int pointsPerCoupon) {
        this.customers = customers;
        this.pointsPerCoupon = pointsPerCoupon;
    }

    /** Members, biggest spenders first. */
    @GetMapping
    public List<CustomerView> list() {
        return customers.findAllByOrderByTotalSpentDesc().stream().map(c -> Views.of(c, pointsPerCoupon)).toList();
    }

    @GetMapping("/{phone}")
    public CustomerView get(@PathVariable String phone) {
        return Views.of(customers.findById(digits(phone))
                .orElseThrow(() -> new NotFoundException("No customer with that phone number")), pointsPerCoupon);
    }

    /** Find-or-create, used by the cashier's "Find" button. */
    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    public CustomerView findOrCreate(@Valid @RequestBody CustomerRequest r) {
        String phone = digits(r.phone());
        Customer c = customers.findById(phone).orElseGet(() -> customers.save(new Customer(phone,
                r.name() == null || r.name().isBlank() ? "Customer ..." + phone.substring(phone.length() - 4)
                        : r.name().trim())));
        return Views.of(c, pointsPerCoupon);
    }

    private static String digits(String raw) {
        String d = raw.replaceAll("\\D", "");
        if (d.length() < 4) throw new BusinessException("Phone number is too short");
        return d;
    }
}
