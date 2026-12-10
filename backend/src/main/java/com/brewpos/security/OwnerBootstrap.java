package com.brewpos.security;

import com.brewpos.domain.Enums.Role;
import com.brewpos.domain.StaffUser;
import com.brewpos.repo.StaffUserRepository;
import java.security.SecureRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * On the very first start (no staff yet) creates the owner account "owner".
 * The password comes from BREW_OWNER_PASSWORD if set, otherwise a random one is printed ONCE in the log.
 * Either way the owner must choose a new password at first login.
 */
@Component
@Order(10)
public class OwnerBootstrap implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(OwnerBootstrap.class);
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKMNPQRSTUVWXYZ23456789";

    private final StaffUserRepository staff;
    private final PasswordEncoder encoder;
    private final String configuredPassword;

    public OwnerBootstrap(StaffUserRepository staff, PasswordEncoder encoder,
                          @Value("${brew.bootstrap.owner-password:}") String configuredPassword) {
        this.staff = staff;
        this.encoder = encoder;
        this.configuredPassword = configuredPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (staff.count() > 0) return;
        boolean generated = configuredPassword == null || configuredPassword.length() < 8;
        String password = generated ? randomPassword() : configuredPassword;
        staff.save(new StaffUser("owner", "Owner", encoder.encode(password), Role.OWNER, true));
        if (generated) {
            log.warn("=====================================================================");
            log.warn(" First start: created login  owner  with password  {}", password);
            log.warn(" You will be asked to change it at first login. This is shown only once.");
            log.warn("=====================================================================");
        } else {
            log.info("First start: created login 'owner' using BREW_OWNER_PASSWORD (must be changed at first login)");
        }
    }

    private static String randomPassword() {
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) sb.append(ALPHABET.charAt(r.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
