package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SchemaScriptTest {
  private static final Pattern TABLE = Pattern.compile("CREATE TABLE IF NOT EXISTS `([^`]+)`");
  private static final Pattern QUOTED = Pattern.compile("`([^`]+)`");

  private static String script() {
    return SchemaInstaller.script();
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
  void statementsSplitOnSemicolonsAndIgnoreComments() {
    List<String> statements = SchemaInstaller.statements("-- a; comment\nCREATE TABLE a (x INT);\n\nINSERT INTO a VALUES (1);\n");
    assertEquals(List.of("CREATE TABLE a (x INT)", "INSERT INTO a VALUES (1)"), statements);
  }

  @Test
  void scriptHasStatementsAndNoLeftoverComments() {
    List<String> statements = SchemaInstaller.statements(script());
    assertTrue(statements.size() >= 6);
    statements.forEach(statement -> assertFalse(statement.contains("--"), statement));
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
}
