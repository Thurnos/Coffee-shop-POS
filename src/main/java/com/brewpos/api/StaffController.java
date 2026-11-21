package com.brewpos.api;

import com.brewpos.api.Dtos.*;
import com.brewpos.domain.Enums.Role;
import com.brewpos.domain.StaffUser;
import com.brewpos.repo.StaffUserRepository;
import com.brewpos.service.BusinessException;
import com.brewpos.service.NotFoundException;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Owner-only staff management. There is no way to delete a person; deactivate them so history keeps their name. */
@RestController
@RequestMapping("/api/staff")
@Transactional
public class StaffController {
    private final StaffUserRepository staff;
    private final PasswordEncoder encoder;

    public StaffController(StaffUserRepository staff, PasswordEncoder encoder) {
        this.staff = staff;
        this.encoder = encoder;
    }

    @GetMapping
    public List<StaffView> list() {
        return staff.findAllByOrderByUsernameAsc().stream().map(StaffController::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffView create(@Valid @RequestBody CreateStaffRequest r) {
        String username = r.username().trim().toLowerCase();
        if (staff.findByUsername(username).isPresent()) throw new BusinessException("That username is taken");
        // New staff must pick their own password at first login.
        return view(staff.save(new StaffUser(username, r.displayName().trim(), encoder.encode(r.password()),
                r.role(), true)));
    }

    @PutMapping("/{id}")
    public StaffView update(@PathVariable Long id, @Valid @RequestBody UpdateStaffRequest r, Principal me) {
        StaffUser u = find(id);
        boolean losesOwnerPower = u.getRole() == Role.OWNER && u.isActive() && (r.role() != Role.OWNER || !r.active());
        if (losesOwnerPower) {
            if (u.getUsername().equals(me.getName())) throw new BusinessException("You cannot demote or deactivate yourself");
            if (staff.countByRoleAndActiveTrue(Role.OWNER) <= 1) throw new BusinessException("There must always be one active owner");
        }
        u.setDisplayName(r.displayName().trim());
        u.setRole(r.role());
        u.setActive(r.active());
        return view(u);
    }

    /** The person must choose their own password again at next login. */
    @PostMapping("/{id}/reset-password")
    public StaffView resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest r) {
        StaffUser u = find(id);
        u.setPasswordHash(encoder.encode(r.newPassword()), true);
        u.resetFailures();
        return view(u);
    }

    private StaffUser find(Long id) {
        return staff.findById(id).orElseThrow(() -> new NotFoundException("Staff member " + id + " not found"));
    }

    private static StaffView view(StaffUser u) {
        return new StaffView(u.getId(), u.getUsername(), u.getDisplayName(), u.getRole(), u.isActive());
    }
}
