package com.airrs.model;

import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.security.crypto.bcrypt.BCrypt;

import com.airrs.model.exception.UnauthorizedAccessException;

/**
 * Holds shared staff credentials and login state so role subclasses share one authentication rule.
 */
public abstract class User {

    private static final Pattern BCRYPT_HASH =
            Pattern.compile("^\\$2[aby]\\$(?:0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}$");

    private final String userId;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private boolean loggedIn;
    private boolean enabled = true;

    protected User(String userId, String username, String passwordHash, Role role) {
        this.userId = requireText(userId, "User ID");
        this.username = requireText(username, "Username");
        if (passwordHash == null || !BCRYPT_HASH.matcher(passwordHash).matches()) {
            throw new IllegalArgumentException("Password hash must be a valid BCrypt hash.");
        }
        this.passwordHash = passwordHash;
        this.role = Objects.requireNonNull(role, "Role must not be null.");
    }

    public final boolean login(String rawPassword) {
        loggedIn = rawPassword != null && BCrypt.checkpw(rawPassword, passwordHash);
        return loggedIn;
    }

    public final void logout() {
        loggedIn = false;
    }

    public abstract boolean hasPermission(String action);

    public final String getUserId() {
        return userId;
    }

    public final String getUsername() {
        return username;
    }

    public final Role getRole() {
        return role;
    }

    public final boolean isLoggedIn() {
        return loggedIn;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            loggedIn = false;
        }
    }

    protected final boolean isAuthenticated() {
        return loggedIn;
    }

    protected final void requirePermission(String action) {
        if (!hasPermission(action)) {
            throw new UnauthorizedAccessException("User is not authorized to perform: " + action);
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}
