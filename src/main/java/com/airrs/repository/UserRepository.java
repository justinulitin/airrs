package com.airrs.repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.Role;
import com.airrs.model.User;

/**
 * Keeps responder and administrator accounts in memory while persisting BCrypt hashes only.
 */
@Repository
public class UserRepository {

    private static final System.Logger LOGGER = System.getLogger(UserRepository.class.getName());

    private final AirrsDataStore dataStore;
    private final ArrayList<User> users = new ArrayList<>();
    private final HashMap<String, User> byUsername = new HashMap<>();
    private final HashMap<String, AirrsDataStore.StoredUser> storedById = new HashMap<>();

    public UserRepository(AirrsDataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "AIRRS data store must not be null.");
        loadUsers();
    }

    public synchronized User save(User user, String passwordHash) {
        Objects.requireNonNull(user, "User must not be null.");
        String normalizedUsername = normalize(user.getUsername());
        User existing = byUsername.get(normalizedUsername);
        if (existing != null && !existing.getUserId().equals(user.getUserId())) {
            throw new IllegalArgumentException("Username is already assigned to another account.");
        }

        AirrsDataStore.StoredUser previous = storedById.get(user.getUserId());
        String hash = passwordHash == null && previous != null ? previous.passwordHash : passwordHash;
        if (hash == null) {
            throw new IllegalArgumentException("A BCrypt password hash is required for a new account.");
        }
        User validatedUser = withPasswordHash(user, hash);
        validatedUser.setEnabled(user.isEnabled());
        AirrsDataStore.StoredUser stored = toStoredUser(validatedUser, hash);
        dataStore.saveUser(stored);

        users.removeIf(existingUser -> existingUser.getUserId().equals(user.getUserId()));
        byUsername.entrySet().removeIf(entry -> entry.getValue().getUserId().equals(user.getUserId()));
        users.add(validatedUser);
        byUsername.put(normalizedUsername, validatedUser);
        storedById.put(user.getUserId(), stored);
        return validatedUser;
    }

    public synchronized Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byUsername.get(normalize(username)));
    }

    public synchronized Optional<User> findById(String userId) {
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        return users.stream().filter(user -> user.getUserId().equals(userId)).findFirst();
    }

    public synchronized List<User> findAll() {
        return List.copyOf(users);
    }

    private void loadUsers() {
        try {
            for (AirrsDataStore.StoredUser stored : dataStore.users()) {
                User user = fromStoredUser(stored);
                user.setEnabled(stored.enabled);
                String key = normalize(user.getUsername());
                if (byUsername.putIfAbsent(key, user) != null) {
                    throw new IllegalArgumentException("JSON data contains duplicate usernames.");
                }
                users.add(user);
                storedById.put(user.getUserId(), stored);
            }
        } catch (IllegalArgumentException | NullPointerException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Stored user accounts are invalid; starting the user repository empty.");
            users.clear();
            byUsername.clear();
            storedById.clear();
            dataStore.clearUsers();
        }
    }

    private static User fromStoredUser(AirrsDataStore.StoredUser stored) {
        Role role = Role.valueOf(stored.role);
        if (role == Role.AUTHORITY) {
            return new Authority(
                    stored.userId, stored.username, stored.passwordHash, stored.agency, stored.jurisdiction);
        }
        return new Admin(stored.userId, stored.username, stored.passwordHash);
    }

    private static User withPasswordHash(User user, String passwordHash) {
        if (user instanceof Authority authority) {
            return new Authority(
                    authority.getUserId(),
                    authority.getUsername(),
                    passwordHash,
                    authority.getAgency(),
                    authority.getJurisdiction());
        }
        if (user instanceof Admin admin) {
            return new Admin(admin.getUserId(), admin.getUsername(), passwordHash);
        }
        throw new IllegalArgumentException("Only Authority and Admin accounts can be stored.");
    }

    private static AirrsDataStore.StoredUser toStoredUser(User user, String passwordHash) {
        AirrsDataStore.StoredUser stored = new AirrsDataStore.StoredUser();
        stored.userId = user.getUserId();
        stored.username = user.getUsername();
        stored.passwordHash = passwordHash;
        stored.role = user.getRole().name();
        stored.enabled = user.isEnabled();
        if (user instanceof Authority authority) {
            stored.agency = authority.getAgency();
            stored.jurisdiction = authority.getJurisdiction();
        }
        return stored;
    }

    private static String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
