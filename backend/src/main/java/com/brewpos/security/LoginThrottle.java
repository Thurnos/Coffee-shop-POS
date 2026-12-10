package com.brewpos.security;

import com.brewpos.repo.StaffUserRepository;
import java.time.Duration;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Locks an account for 5 minutes after 5 wrong passwords in a row. */
@Component
public class LoginThrottle {
    static final int MAX_ATTEMPTS = 5;
    static final Duration LOCK_FOR = Duration.ofMinutes(5);

    private final StaffUserRepository staff;

    public LoginThrottle(StaffUserRepository staff) {
        this.staff = staff;
    }

    @EventListener
    @Transactional
    public void onBadPassword(AuthenticationFailureBadCredentialsEvent e) {
        staff.findByUsername(e.getAuthentication().getName().trim().toLowerCase())
             .ifPresent(u -> u.registerFailure(MAX_ATTEMPTS, LOCK_FOR));
    }

    @EventListener
    @Transactional
    public void onSuccess(AuthenticationSuccessEvent e) {
        staff.findByUsername(e.getAuthentication().getName().trim().toLowerCase())
             .ifPresent(u -> u.resetFailures());
    }
}
