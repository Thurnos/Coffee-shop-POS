package com.brewpos.api;

import com.brewpos.api.Dtos.ChangePasswordRequest;
import com.brewpos.api.Dtos.ConfigView;
import com.brewpos.api.Dtos.LoginResponse;
import com.brewpos.domain.StaffUser;
import com.brewpos.repo.StaffUserRepository;
import com.brewpos.service.BusinessException;
import com.brewpos.service.SettingsService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.security.Principal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Login and logout themselves are handled by Spring Security (see SecurityConfig). */
@RestController
@RequestMapping("/api/auth")
@Transactional
public class AuthController {
    private final StaffUserRepository staff;
    private final PasswordEncoder encoder;
    private final SettingsService settings;
    private final boolean shiftsRequired;
    private final int pointsPerCoupon;
    private final BigDecimal couponValue;

    public AuthController(StaffUserRepository staff, PasswordEncoder encoder, SettingsService settings,
                          @Value("${brew.shifts.required:false}") boolean shiftsRequired,
                          @Value("${brew.loyalty.points-per-coupon}") int pointsPerCoupon,
                          @Value("${brew.loyalty.coupon-value}") BigDecimal couponValue) {
        this.staff = staff;
        this.encoder = encoder;
        this.settings = settings;
        this.shiftsRequired = shiftsRequired;
        this.pointsPerCoupon = pointsPerCoupon;
        this.couponValue = couponValue;
    }

    /** Shop settings the screens need (coupon rules, name), so the page never hard-codes them. */
    @GetMapping("/config")
    public ConfigView config() {
        return new ConfigView(settings.get().getShopName(), pointsPerCoupon, couponValue, shiftsRequired);
    }

    /** Who am I? The page calls this on load to decide between the login screen and the app. */
    @GetMapping("/me")
    public LoginResponse me(Principal principal) {
        StaffUser u = current(principal);
        return new LoginResponse(u.getUsername(), u.getDisplayName(), u.getRole(), u.isMustChangePassword());
    }

    @PostMapping("/change-password")
    public LoginResponse changePassword(Principal principal, @Valid @RequestBody ChangePasswordRequest r) {
        StaffUser u = current(principal);
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash())) {
            throw new BusinessException("Current password is wrong");
        }
        if (r.currentPassword().equals(r.newPassword())) {
            throw new BusinessException("Choose a different password from the current one");
        }
        u.setPasswordHash(encoder.encode(r.newPassword()), false);
        return new LoginResponse(u.getUsername(), u.getDisplayName(), u.getRole(), false);
    }

    private StaffUser current(Principal p) {
        return staff.findByUsername(p.getName()).orElseThrow(() -> new BusinessException("Unknown user"));
    }
}
