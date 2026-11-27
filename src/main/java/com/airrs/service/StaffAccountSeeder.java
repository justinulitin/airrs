package com.airrs.service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Component;

import com.airrs.model.Authority;
import com.airrs.repository.UserRepository;

/**
 * Creates an optional first authority account from operator-provided environment credentials.
 */
@Component
public class StaffAccountSeeder implements ApplicationRunner {

    private static final System.Logger LOGGER = System.getLogger(StaffAccountSeeder.class.getName());

    private final UserRepository userRepository;
    private final String username;
    private final String password;
    private final String agency;
    private final String jurisdiction;

    public StaffAccountSeeder(
            UserRepository userRepository,
            @Value("${AIRRS_SEED_AUTHORITY_USERNAME:}") String username,
            @Value("${AIRRS_SEED_AUTHORITY_PASSWORD:}") String password,
            @Value("${AIRRS_SEED_AUTHORITY_AGENCY:Campus Security}") String agency,
            @Value("${AIRRS_SEED_AUTHORITY_JURISDICTION:Campus Security}") String jurisdiction) {
        this.userRepository = userRepository;
        this.username = username;
        this.password = password;
        this.agency = agency;
        this.jurisdiction = jurisdiction;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            LOGGER.log(System.Logger.Level.INFO,
                    "Authority seed is disabled; set AIRRS_SEED_AUTHORITY_USERNAME and "
                            + "AIRRS_SEED_AUTHORITY_PASSWORD to create one.");
            return;
        }
        if (userRepository.findByUsername(username).isPresent()) {
            return;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Seed authority password must not exceed 72 UTF-8 bytes.");
        }
        String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt());
        userRepository.save(
                new Authority(UUID.randomUUID().toString(), username, passwordHash, agency, jurisdiction),
                passwordHash);
        LOGGER.log(System.Logger.Level.INFO, "Seed authority account was created for the configured username.");
    }
}
