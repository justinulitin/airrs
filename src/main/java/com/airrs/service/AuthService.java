package com.airrs.service;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.User;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.UserRepository;

/**
 * Authenticates staff through their repository-held BCrypt credentials and manages logout.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository, "User repository must not be null.");
    }

    public Optional<User> login(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null
                || rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            return Optional.empty();
        }
        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .filter(user -> user.login(rawPassword));
    }

    public void logout(User user) {
        Objects.requireNonNull(user, "User must not be null.").logout();
    }

    public void logoutById(String userId) {
        userRepository.findById(userId).ifPresent(User::logout);
    }

    public Authority createAuthorityAccount(
            Admin admin,
            String userId,
            String username,
            String rawPassword,
            String agency,
            String jurisdiction) {
        if (admin == null || !admin.hasPermission("create_authority_account")) {
            throw new UnauthorizedAccessException(
                    "An authenticated admin is required to create authority accounts.");
        }
        if (rawPassword == null || rawPassword.isBlank()
                || rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Temporary password must contain 1 to 72 UTF-8 bytes.");
        }
        String passwordHash = BCrypt.hashpw(rawPassword, BCrypt.gensalt());
        Authority authority = admin.createAuthorityAccount(
                userId, username, passwordHash, agency, jurisdiction);
        return (Authority) userRepository.save(authority, passwordHash);
    }
}
