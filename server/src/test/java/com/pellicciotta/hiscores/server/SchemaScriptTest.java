package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pellicciotta.support.sql.SqlScriptFileReader;
import com.pellicciotta.support.sql.VersionedSqlStatement;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SchemaScriptTest {
  private static final Pattern TABLE = Pattern.compile("CREATE TABLE IF NOT EXISTS `([^`]+)`");
  private static final Pattern QUOTED = Pattern.compile("`([^`]+)`");

  private static String script() {
    try (java.io.InputStream in = SchemaScriptTest.class.getResourceAsStream(SchemaManager.SETUP_SCRIPT)) {
      return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    }
    catch (java.io.IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static List<VersionedSqlStatement> statements() throws java.io.IOException {
    return new SqlScriptFileReader().readResource(SchemaManager.SETUP_SCRIPT);
  }

  @Test
  void createsEveryTableOfTheDataModel() {
    Matcher matcher = TABLE.matcher(script());
    java.util.Set<String> tables = new java.util.TreeSet<>();
    while (matcher.find()) {
      tables.add(matcher.group(1));
    }
    assertEquals(Set.of("versions", "users", "tokens", "games", "scores", "notifications"), tables);
  }

  @Test
  void everyIdentifierIsLowercaseKebabCase() {
    Matcher matcher = QUOTED.matcher(script());
    while (matcher.find()) {
      assertTrue(matcher.group(1).matches("[a-z]+(-[a-z]+)*"), "not kebab-case: " + matcher.group(1));
    }
  }

  @Test
  void everyTableUsesUtf8mb4Bin() {
    String[] tables = script().split("CREATE TABLE");
    for (int i = 1; i < tables.length; i++) {
      assertTrue(tables[i].contains("COLLATE=utf8mb4_bin"), "missing collation in: " + tables[i].substring(0, 40));
    }
  }

  @Test
  void everyStatementIsTaggedWithAVersionAndHasNoLeftoverComments() throws java.io.IOException {
    List<VersionedSqlStatement> statements = statements();
    assertTrue(statements.size() >= 7);
    statements.forEach(statement -> assertFalse(statement.getSqlStatement().contains("--"), statement.getSqlStatement()));
  }

  @Test
  void gamesCutoffIsConstrainedAndScoresHaveARankingIndex() {
    assertTrue(script().contains("CHECK (`score-count` BETWEEN 3 AND 1000)"));
    assertTrue(script().contains("CONSTRAINT `games-score-count-range` CHECK"));
    assertFalse(script().contains("hiscore-count"));
    assertTrue(script().contains("KEY `scores-ranking` (`game-id`, `score`, `achievement-time`, `creation-time`)"));
  }

  @Test
  void gamesHaveARevisionColumnDefaultingToOne() {
    assertTrue(script().contains("`revision`         INT           NOT NULL DEFAULT 1"));
  }

  @Test
  void notificationsCascadeFromUsersAndTypeTheirEnums() {
    String table = script().substring(script().indexOf("CREATE TABLE IF NOT EXISTS `notifications`"));
    assertTrue(table.contains("`type`          ENUM('info', 'warning') NOT NULL"));
    assertTrue(table.contains(
        "`source`        ENUM('score-submitted', 'score-removed', 'game-removed', 'account-deletion-reminder') NOT NULL"));
    assertTrue(table.contains("`title`         VARCHAR(250)  NOT NULL"));
    assertTrue(table.contains("`message`       VARCHAR(1000) NOT NULL"));
    assertTrue(table.contains("`action-url`    VARCHAR(250)  NULL"));
    assertTrue(table.contains("`read-time`     TIMESTAMP     NULL"));
    assertTrue(table.contains(
        "CONSTRAINT `notifications-user-fk` FOREIGN KEY (`user-id`) REFERENCES `users` (`id`) ON DELETE CASCADE"));
  }

  @Test
  void tokensHoldTheBearerSecretInAUniqueColumn() {
    String tokens = script().split("CREATE TABLE IF NOT EXISTS `tokens`")[1].split("ENGINE=InnoDB")[0];

    assertTrue(tokens.contains("`secret`"), tokens);
    assertTrue(tokens.contains("UNIQUE KEY `tokens-secret` (`secret`)"), tokens);
  }

  @Test
  void scoresRecordTheDeletingUserWithSetNullForeignKey() {
    String scores = script().split("CREATE TABLE IF NOT EXISTS `scores`")[1].split("ENGINE=InnoDB")[0];

    assertTrue(scores.contains("`deleted-by-user-id`"), scores);
    assertTrue(scores.contains("KEY `scores-deleted-by-user-id` (`deleted-by-user-id`)"), scores);
    assertTrue(scores.contains(
        "CONSTRAINT `scores-deleted-by-fk` FOREIGN KEY (`deleted-by-user-id`) REFERENCES `users` (`id`) ON DELETE SET NULL"),
        scores);
  }

  @Test
  void upgradeBaselineCreatesTheSameTablesAsSetup() throws java.io.IOException {
    List<String> setup = createTables(SchemaManager.SETUP_SCRIPT);
    List<String> upgrade = createTables(SchemaManager.UPGRADE_SCRIPT);

    assertEquals(6, setup.size());
    assertEquals(setup, upgrade, "setup-db.sql and upgrade-db.sql must create the same tables");
  }

  private static List<String> createTables(String resource) throws java.io.IOException {
    return new SqlScriptFileReader().readResource(resource).stream()
        .map(VersionedSqlStatement::getSqlStatement)
        .filter(statement -> statement.startsWith("CREATE TABLE"))
        .map(statement -> {
          Matcher matcher = TABLE.matcher(statement);
          assertTrue(matcher.find(), statement);
          return matcher.group(1);
        })
        .toList();
  }
}
