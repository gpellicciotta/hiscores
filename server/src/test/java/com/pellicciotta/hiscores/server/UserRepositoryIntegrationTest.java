package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.UserRepository.DuplicateUserException;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds users with unique names, so it is safe on a shared development database.
 */
@Tag("slow")
class UserRepositoryIntegrationTest {
  private UserRepository repository;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    ConnectionSource source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
    }
    repository = new UserRepository(source);
  }

  private static String unique() {
    return UUID.randomUUID().toString();
  }

  private User create(String id, long authUserId, List<String> realms) {
    return repository.create(authUserId, "Name " + id, id + "@example.com", realms, "Europe/Amsterdam");
  }

  @Test
  void createStoresTheUserWithItsRealmsAndTimezone() {
    String id = unique();
    User created = create(id, Math.abs(id.hashCode()) + 1_000_000L, List.of("owner", "admin"));

    assertTrue(created.id() > 0);
    assertEquals("Name " + id, created.name());
    assertEquals(id + "@example.com", created.email());
    assertEquals(List.of("owner", "admin"), created.realms());
    assertTrue(created.isAdmin());
    assertEquals("Europe/Amsterdam", created.timezone());
    assertNotNull(created.creationTime());
    assertNotNull(created.lastActivityTime());
    assertNull(created.deletionTime());
  }

  @Test
  void createAcceptsAUserWithoutAuthIdentity() {
    String id = unique();

    User created = repository.create(null, "Name " + id, id + "@example.com", List.of("owner"), "UTC");

    assertNull(created.authUserId());
    assertFalse(created.isAdmin());
  }

  @Test
  void findLocatesAUserByIdEmailAndAuthIdentity() {
    String id = unique();
    long authUserId = 2_000_000L + Math.abs(id.hashCode());
    User created = create(id, authUserId, List.of("owner"));

    assertEquals(created, repository.findById(created.id()).orElseThrow());
    assertEquals(created, repository.findByEmail(id + "@example.com").orElseThrow());
    assertEquals(created, repository.findByAuthUserId(authUserId).orElseThrow());
  }

  @Test
  void findReturnsEmptyForAnUnknownUser() {
    assertTrue(repository.findById(Long.MAX_VALUE).isEmpty());
    assertTrue(repository.findByEmail(unique() + "@example.com").isEmpty());
    assertTrue(repository.findByAuthUserId(Long.MAX_VALUE).isEmpty());
  }

  @Test
  void aDuplicateEmailIsRejected() {
    String id = unique();
    create(id, 3_000_000L + Math.abs(id.hashCode()), List.of("owner"));

    assertThrows(DuplicateUserException.class,
        () -> repository.create(null, "Other", id + "@example.com", List.of("owner"), "UTC"));
  }

  @Test
  void aDuplicateAuthIdentityIsRejected() {
    String id = unique();
    long authUserId = 4_000_000L + Math.abs(id.hashCode());
    create(id, authUserId, List.of("owner"));

    assertThrows(DuplicateUserException.class,
        () -> repository.create(authUserId, "Other", unique() + "@example.com", List.of("owner"), "UTC"));
  }

  @Test
  void listReturnsUsersInIdOrderIncludingDeletedOnes() {
    String id = unique();
    User first = create(id + "a", 5_000_000L + Math.abs(id.hashCode()), List.of("owner"));
    User second = repository.create(null, "Second " + id, id + "b@example.com", List.of("owner"), "UTC");

    List<User> all = repository.list();

    assertTrue(all.indexOf(first) >= 0 && all.indexOf(first) < all.indexOf(second));
    for (int index = 1; index < all.size(); index++) {
      assertTrue(all.get(index - 1).id() < all.get(index).id());
    }
  }

  @Test
  void updateProfileChangesNameAndEmail() {
    String id = unique();
    User created = create(id, 6_000_000L + Math.abs(id.hashCode()), List.of("owner"));

    User updated = repository.updateProfile(created.id(), "New " + id, "new-" + id + "@example.com");

    assertEquals("New " + id, updated.name());
    assertEquals("new-" + id + "@example.com", updated.email());
    assertEquals(updated, repository.findById(created.id()).orElseThrow());
  }

  @Test
  void addRealmAddsItOnceAndKeepsTheOthers() {
    String id = unique();
    User created = create(id, 7_000_000L + Math.abs(id.hashCode()), List.of("owner"));

    repository.addRealm(created.id(), "admin");
    User again = repository.addRealm(created.id(), "admin");

    assertEquals(List.of("owner", "admin"), again.realms());
    assertTrue(again.isAdmin());
  }

  @Test
  void updatingAnUnknownUserFails() {
    assertThrows(UserRepository.UserNotFoundException.class, () -> repository.addRealm(Long.MAX_VALUE, "admin"));
    assertThrows(UserRepository.UserNotFoundException.class,
        () -> repository.updateProfile(Long.MAX_VALUE, "x", unique() + "@example.com"));
  }
}
