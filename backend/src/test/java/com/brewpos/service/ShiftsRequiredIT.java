package com.brewpos.service;

import static org.junit.jupiter.api.Assertions.*;

import com.brewpos.api.Dtos.CreateOrderRequest;
import com.brewpos.api.Dtos.LineRequest;
import com.brewpos.domain.Enums.OrderType;
import com.brewpos.domain.Enums.PaymentMethod;
import com.brewpos.repo.MenuItemRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** With brew.shifts.required=true nobody can sell until a shift is open. */
@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:shiftreq;DB_CLOSE_DELAY=-1", "brew.shifts.required=true"})
@Transactional
class ShiftsRequiredIT {
    @Autowired OrderService orders;
    @Autowired ShiftService shifts;
    @Autowired MenuItemRepository menu;

    private CreateOrderRequest oneEspresso() {
        Long id = menu.findAll().stream().filter(m -> m.getName().equals("Espresso")).findFirst().orElseThrow().getId();
        return new CreateOrderRequest(OrderType.TAKEAWAY, "Anna", null,
                List.of(new LineRequest(id, null, null, null, 1)), 0, null, null, null, null, false,
                PaymentMethod.CARD, null, false, false);
    }

    @Test
    void salesAreRefusedUntilAShiftIsOpen() {
        BusinessException e = assertThrows(BusinessException.class, () -> orders.create(oneEspresso()));
        assertTrue(e.getMessage().contains("Open a shift"));
        shifts.open(new BigDecimal("20"), "tester");
        assertNotNull(orders.create(oneEspresso()).getId());
    }
}
