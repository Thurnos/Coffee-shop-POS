package com.brewpos.domain;

import com.brewpos.domain.Enums.Role;
import jakarta.persistence.*;
import java.time.Duration;
import java.time.Instant;

/** A person who can log in. Passwords are stored only as BCrypt hashes. */
@Entity
public class StaffUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Always lower-case. */
    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String displayName;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    private boolean active = true;
    private boolean mustChangePassword;
    private int failedAttempts;
    private Instant lockedUntil;

    protected StaffUser() {}

    public StaffUser(String username, String displayName, String passwordHash, Role role, boolean mustChangePassword) {
        this.username = username.trim().toLowerCase();
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
        this.mustChangePassword = mustChangePassword;
    }

    public boolean isLocked() { return lockedUntil != null && lockedUntil.isAfter(Instant.now()); }

    public void registerFailure(int maxAttempts, Duration lockFor) {
        failedAttempts++;
        if (failedAttempts >= maxAttempts) {
            lockedUntil = Instant.now().plus(lockFor);
            failedAttempts = 0;
        }
    }

    public void resetFailures() { failedAttempts = 0; lockedUntil = null; }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public boolean isActive() { return active; }
    public boolean isMustChangePassword() { return mustChangePassword; }

    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public void setRole(Role role) { this.role = role; }
    public void setActive(boolean active) { this.active = active; }
    public void setPasswordHash(String hash, boolean mustChange) {
        this.passwordHash = hash;
        this.mustChangePassword = mustChange;
    }
}
