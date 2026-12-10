package com.brewpos.api;

import com.brewpos.api.Dtos.CloseShiftRequest;
import com.brewpos.api.Dtos.OpenShiftRequest;
import com.brewpos.api.Dtos.ShiftView;
import com.brewpos.domain.Shift;
import com.brewpos.service.ShiftService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Cash-drawer shifts. Cashiers count the drawer "blind": they never see the expected amount or the difference,
 * only owners do. That keeps the count honest.
 */
@RestController
@RequestMapping("/api/shifts")
@Transactional
public class ShiftController {
    private final ShiftService shifts;

    public ShiftController(ShiftService shifts) {
        this.shifts = shifts;
    }

    /** 204 when no shift is open. */
    @GetMapping("/current")
    public ResponseEntity<ShiftView> current(Authentication auth) {
        return shifts.current().map(s -> ResponseEntity.ok(view(s, isOwner(auth))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftView open(@Valid @RequestBody OpenShiftRequest r, Authentication auth) {
        return view(shifts.open(r.openingFloat(), auth.getName()), isOwner(auth));
    }

    @PostMapping("/close")
    public ShiftView close(@Valid @RequestBody CloseShiftRequest r, Authentication auth) {
        return view(shifts.close(r.countedCash(), r.note(), auth.getName()), isOwner(auth));
    }

    /** Owner only (see SecurityConfig): recent shifts with their differences. */
    @GetMapping
    public List<ShiftView> history() {
        return shifts.recent().stream().map(s -> view(s, true)).toList();
    }

    private ShiftView view(Shift s, boolean owner) {
        var cashSales = s.getCashSales();
        var expected = s.getExpectedCash();
        var variance = s.getVariance();
        if (s.isOpen() && owner) {                        // live figures for the owner while the shift is running
            cashSales = shifts.cashSales(s.getOpenedAt(), Instant.now());
            expected = s.getOpeningFloat().add(cashSales);
        }
        if (!owner) { cashSales = null; expected = null; variance = null; }
        return new ShiftView(s.getId(), s.getOpenedAt(), s.getOpenedBy(), s.getOpeningFloat(), s.getClosedAt(),
                s.getClosedBy(), cashSales, expected, s.getCountedCash(), variance, s.getNote());
    }

    private static boolean isOwner(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_OWNER"));
    }
}
