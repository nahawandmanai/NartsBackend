package com.narts.backend.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin account when the users table is empty.
 * The credentials come from the ADMIN_EMAIL and ADMIN_PASSWORD environment variables, never from the code:
 * without ADMIN_PASSWORD no admin is created.
 */
@Component
public class UserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public UserSeeder(UserRepository users, PasswordEncoder passwordEncoder,
                      @Value("${app.admin.email}") String adminEmail,
                      @Value("${app.admin.password}") String adminPassword) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        if (adminPassword == null || adminPassword.isBlank()) {
            log.warn("No admin account created: set the ADMIN_PASSWORD environment variable to create one.");
            return;
        }
        if (adminPassword.length() < MIN_PASSWORD_LENGTH) {
            log.warn("No admin account created: ADMIN_PASSWORD must be at least {} characters.",
                    MIN_PASSWORD_LENGTH);
            return;
        }
        users.save(new User("Admin", adminEmail, null, null, passwordEncoder.encode(adminPassword), Role.ADMIN));
        log.info("Admin account {} created.", adminEmail);
    }
}
