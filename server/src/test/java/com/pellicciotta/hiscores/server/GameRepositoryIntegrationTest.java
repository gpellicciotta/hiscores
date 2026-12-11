package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.pellicciotta.hiscores.server.GameRepository.Changes;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against a MariaDB selected with HISCORES_TEST_DB_JDBC_URL; skipped when it is not set.
 * The test only adds rows with unique names, so it is safe on a shared development database.
 */
@Tag("slow")
class GameRepositoryIntegrationTest {
  private static final Instant T0 = Instant.parse("2026-03-01T10:00:00Z");

  private ConnectionSource source;
  private GameRepository repository;
  private HiscoreRepository hiscores;
  private UserRepository users;
  private long ownerId;

  @BeforeEach
  void setUp() throws SQLException {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    source = ConnectionSource.jdbc(url, System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores"),
        System.getenv("HISCORES_TEST_DB_PASSWORD"));
    try (Connection connection = source.open()) {
      new SchemaManager(connection).setup();
    }
    repository = new GameRepository(source);
    hiscores = new HiscoreRepository(source);
    users = new UserRepository(source);
    ownerId = newUser("Owner").id();
  }

  private UserRepository.User newUser(String name) {
    String unique = UUID.randomUUID().toString();
    return users.create(null, name + " " + unique, unique + "@example.com", List.of("owner"), "UTC");
  }

  private static String unique(String prefix) {
    return prefix + "-" + UUID.randomUUID();
  }

  private Game create(String name, int scoreCount) {
    return repository.create(ownerId, name, null, scoreCount);
  }

  private int count(String sql, Object... parameters) throws SQLException {
    try (Connection connection = source.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
      for (int i = 0; i < parameters.length; i++) {
        statement.setObject(i + 1, parameters[i]);
      }
      try (ResultSet rows = statement.executeQuery()) {
        rows.next();
        return rows.getInt(1);
      }
    }
  }

  private void addScores(long gameId, int... values) {
    for (int index = 0; index < values.length; index++) {
      hiscores.addScore(gameId, null, "Player " + index, values[index], T0.plusSeconds(index));
    }
  }

  @Test
  void nameAvailabilityIncludesDeletedGamesAndComparesExactly() {
    String name = unique("Snake");
    assertFalse(repository.hasName(name));
    Game game = create(name, 25);
    assertTrue(repository.hasName(name));
    assertFalse(repository.hasName(name.toLowerCase(java.util.Locale.ROOT)));
    repository.softDelete(game.id(), null, T0);
    assertTrue(repository.hasName(name));
  }

  @Test
  void createStoresTheGameWithItsOwnerAndRevisionOne() {
    String name = unique("Snake");

    Game game = repository.create(ownerId, name, "Arcade", 10);

    assertTrue(game.id() > 0);
    assertEquals(name, game.name());
    assertEquals("Arcade", game.description());
    assertEquals(10, game.scoreCount());
    assertEquals(ownerId, game.ownerId());
    assertTrue(game.ownerName().startsWith("Owner "));
    assertEquals(1, game.revision());
    assertNull(game.deletionTime());
    assertNotNull(game.creationTime());
    assertEquals(game, repository.findById(game.id()).orElseThrow());
    assertTrue(repository.findById(Long.MAX_VALUE).isEmpty());
  }

  @Test
  void createRejectsADuplicateNameExactlyAndIncludingDeletedGames() {
    String name = unique("Snake");
    Game first = create(name, 25);

    assertThrows(GameRepository.DuplicateGameNameException.class, () -> create(name, 25));
    assertNotNull(create(name.toUpperCase(), 25));
    repository.softDelete(first.id(), null, T0);
    assertThrows(GameRepository.DuplicateGameNameException.class, () -> create(name, 25));
  }

  @Test
  void updateChangesTheGivenFieldsAndIncrementsTheRevision() {
    Game game = create(unique("Snake"), 25);
    String renamed = unique("Renamed");

    Game updated = repository.update(game.id(), null, new Changes(renamed, true, "New text", 10));

    assertEquals(renamed, updated.name());
    assertEquals("New text", updated.description());
    assertEquals(10, updated.scoreCount());
    assertEquals(2, updated.revision());
    assertEquals(ownerId, updated.ownerId());

    Game kept = repository.update(game.id(), null, new Changes(null, false, null, null));
    assertEquals(renamed, kept.name());
    assertEquals("New text", kept.description());
    assertEquals(3, kept.revision());

    Game cleared = repository.update(game.id(), null, new Changes(null, true, null, null));
    assertNull(cleared.description());
  }

  @Test
  void updateWithAStaleRevisionChangesNothingAndReportsTheCurrentGame() {
    Game game = create(unique("Snake"), 25);
    repository.update(game.id(), 1L, new Changes(null, false, null, 20));

    GameRepository.StaleRevisionException stale = assertThrows(GameRepository.StaleRevisionException.class,
        () -> repository.update(game.id(), 1L, new Changes(null, false, null, 5)));

    assertEquals(2, stale.current().revision());
    assertEquals(20, stale.current().scoreCount());
    assertEquals(20, repository.findById(game.id()).orElseThrow().scoreCount());
  }

  @Test
  void updateRejectsADuplicateNameOfAnotherGameAndAnUnknownGame() {
    Game other = create(unique("Pong"), 25);
    Game game = create(unique("Snake"), 25);

    assertThrows(GameRepository.DuplicateGameNameException.class,
        () -> repository.update(game.id(), null, new Changes(other.name(), false, null, null)));
    assertEquals(game.name(),
        repository.update(game.id(), null, new Changes(game.name(), false, null, null)).name());
    assertThrows(HiscoreRepository.GameNotFoundException.class,
        () -> repository.update(Long.MAX_VALUE, null, new Changes("X", false, null, null)));
  }

  @Test
  void aLowerScoreCountPrunesTheLowestScoresAndARaisedOneKeepsThemAll() {
    Game game = create(unique("Snake"), 10);
    addScores(game.id(), 10, 50, 40, 30, 20, 60);

    repository.update(game.id(), null, new Changes(null, false, null, 20));
    assertEquals(6, hiscores.topScores(game.id(), 100).size());

    repository.update(game.id(), null, new Changes(null, false, null, 4));

    assertEquals(List.of(60L, 50L, 40L, 30L), hiscores.topScores(game.id(), 100).stream().map(ScoreEntry::score).toList());
  }

  @Test
  void softDeleteAndRestoreSetTheMarkAndIncrementTheRevision() {
    Game game = create(unique("Snake"), 25);
    Instant time = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    Game deleted = repository.softDelete(game.id(), null, time);

    assertEquals(time, deleted.deletionTime());
    assertEquals(2, deleted.revision());
    assertThrows(GameRepository.AlreadyDeletedException.class, () -> repository.softDelete(game.id(), null, time));

    Game restored = repository.restore(game.id(), null);

    assertNull(restored.deletionTime());
    assertEquals(3, restored.revision());
    assertThrows(GameRepository.NotDeletedException.class, () -> repository.restore(game.id(), null));
    assertThrows(HiscoreRepository.GameNotFoundException.class, () -> repository.softDelete(Long.MAX_VALUE, null, time));
  }

  @Test
  void softDeleteAndRestoreCheckTheRevision() {
    Game game = create(unique("Snake"), 25);

    assertThrows(GameRepository.StaleRevisionException.class, () -> repository.softDelete(game.id(), 9L, T0));
    assertNull(repository.findById(game.id()).orElseThrow().deletionTime());
    repository.softDelete(game.id(), 1L, T0);
    assertThrows(GameRepository.StaleRevisionException.class, () -> repository.restore(game.id(), 1L));
  }

  @Test
  void pageListsLiveGamesByNameFilteredByTextIgnoringCaseAndOwner() {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    Game charlie = create("Charlie " + tag, 25);
    Game alpha = create("alpha " + tag, 25);
    Game bravo = create("Bravo " + tag, 25);
    UserRepository.User other = newUser("Other");
    Game foreign = repository.create(other.id(), "Delta " + tag, null, 25);
    repository.softDelete(bravo.id(), null, T0);

    List<Game> mine = repository.page(new Paging.Query(null, 50, 0, false).fetch(), tag.toUpperCase(), ownerId);
    List<Game> all = repository.page(new Paging.Query(null, 50, 0, false).fetch(), tag, null);

    // The names compare exactly (utf8mb4_bin), so the capitals come before "alpha".
    assertEquals(List.of(charlie.id(), alpha.id()), mine.stream().map(Game::id).toList());
    assertEquals(List.of(charlie.id(), foreign.id(), alpha.id()), all.stream().map(Game::id).toList());
  }

  @Test
  void pageWalksByNameWithIdBookmarks() {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    Game delta = create("D " + tag, 25);
    Game alpha = create("A " + tag, 25);
    Game charlie = create("C " + tag, 25);
    Game bravo = create("B " + tag, 25);

    List<Game> first = repository.page(new Paging.Query(Paging.Mode.FIRST, 2, 0, false).fetch(), tag, null);
    assertEquals(List.of(alpha.id(), bravo.id(), charlie.id()), first.stream().map(Game::id).toList());

    List<Game> next = repository.page(new Paging.Query(Paging.Mode.NEXT, 2, bravo.id(), false).fetch(), tag, null);
    assertEquals(List.of(charlie.id(), delta.id()), next.stream().map(Game::id).toList());

    List<Game> prev = repository.page(new Paging.Query(Paging.Mode.PREV, 2, charlie.id(), false).fetch(), tag, null);
    assertEquals(List.of(bravo.id(), alpha.id()), prev.stream().map(Game::id).toList());

    List<Game> last = repository.page(new Paging.Query(Paging.Mode.LAST, 2, 0, false).fetch(), tag, null);
    assertEquals(List.of(delta.id(), charlie.id(), bravo.id()), last.stream().map(Game::id).toList());
  }

  @Test
  void pageTreatsLikeWildcardsInTheTextLiterally() {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    Game percent = create("100% " + tag, 25);
    create("1000 " + tag, 25);

    List<Game> found = repository.page(new Paging.Query(null, 50, 0, false).fetch(), "100% " + tag, null);

    assertEquals(List.of(percent.id()), found.stream().map(Game::id).toList());
  }

  @Test
  void deletePermanentlyRemovesTheGameItsScoresAndItsAddScoreTokens() throws SQLException {
    Game game = create(unique("Snake"), 25);
    addScores(game.id(), 10, 20, 30);
    TokenRepository tokens = new TokenRepository(source);
    tokens.createAddScore(game.id(), null);
    Game keep = create(unique("Keep"), 25);
    addScores(keep.id(), 5);

    assertTrue(repository.deletePermanently(game.id()));

    assertTrue(repository.findById(game.id()).isEmpty());
    assertEquals(0, count("SELECT COUNT(*) FROM `scores` WHERE `game-id` = ?", game.id()));
    assertEquals(0, count("SELECT COUNT(*) FROM `tokens` WHERE `type` = 'add-score' "
        + "AND JSON_VALUE(`data`, '$.\"game-id\"') = ?", Long.toString(game.id())));
    assertEquals(1, count("SELECT COUNT(*) FROM `scores` WHERE `game-id` = ?", keep.id()));
    assertFalse(repository.deletePermanently(game.id()));
  }

  @Test
  void deletePermanentlyAlsoRemovesAGameInTheRecycleBin() {
    Game game = create(unique("Snake"), 25);
    repository.softDelete(game.id(), null, T0);

    assertTrue(repository.deletePermanently(game.id()));
    assertTrue(repository.findById(game.id()).isEmpty());
  }
}
