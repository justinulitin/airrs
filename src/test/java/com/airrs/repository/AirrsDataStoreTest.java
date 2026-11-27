package com.airrs.repository;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Confirms malformed JSON falls back to empty repositories rather than aborting startup.
 */
class AirrsDataStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void startsWithEmptyRepositoriesWhenTheDataFileIsCorrupt() throws Exception {
        Path dataFile = tempDir.resolve("airrs-data.json");
        Files.writeString(dataFile, "{ invalid json");

        AirrsDataStore store = new AirrsDataStore(dataFile);

        assertTrue(new ReportRepository(store).findAll().isEmpty());
        assertTrue(new UserRepository(store).findAll().isEmpty());
        assertTrue(new CommentRepository(store).findAll().isEmpty());
    }

    @Test
    void createsMissingParentDirectoriesWhenSaving() throws Exception {
        Path dataFile = tempDir.resolve("nested").resolve("airrs-data.json");
        AirrsDataStore store = new AirrsDataStore(dataFile);
        AirrsDataStore.StoredUser user = storedUser();

        store.saveUser(user);

        assertTrue(Files.isRegularFile(dataFile));
        assertTrue(Files.readString(dataFile).contains(user.userId));
    }

    @Test
    void rejectsDirectoryAsDataFileAndReportsPathAndCause() throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("not-a-file"));
        AirrsDataStore store = new AirrsDataStore(directory);

        AirrsDataStore.DataStoreException exception = assertThrows(
                AirrsDataStore.DataStoreException.class,
                () -> store.saveUser(storedUser()));

        assertTrue(exception.getMessage().contains(directory.toAbsolutePath().normalize().toString()));
        assertTrue(exception.getMessage().contains("directory"));
        assertTrue(exception.getCause() instanceof java.io.IOException);
        assertTrue(exception.getMessage().contains(exception.getCause().getClass().getSimpleName()));
        assertTrue(exception.getMessage().contains(exception.getCause().getMessage()));
        assertTrue(store.isEmpty());
    }

    private static AirrsDataStore.StoredUser storedUser() {
        AirrsDataStore.StoredUser user = new AirrsDataStore.StoredUser();
        user.userId = "test-user";
        user.username = "test-user";
        user.passwordHash = "not-a-real-password-hash";
        user.role = "ADMIN";
        return user;
    }
}
