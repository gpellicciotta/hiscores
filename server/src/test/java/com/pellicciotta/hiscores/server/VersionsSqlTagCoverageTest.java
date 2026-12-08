package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pellicciotta.support.app.Version;
import com.pellicciotta.support.sql.SqlScriptFileReader;
import com.pellicciotta.support.sql.VersionedSqlStatement;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Guards against {@link Versions#getSupportedVersions()} drifting from the {@code -- <X.Y>} tagged blocks of the
 * scripts. It parses text only, needs no database, and so always runs.
 */
class VersionsSqlTagCoverageTest {
  private static final Pattern TAG = Pattern.compile("--\\s*<([0-9]+\\.[0-9]+)>");
  private static final List<String> SCRIPTS = List.of(SchemaManager.SETUP_SCRIPT, SchemaManager.UPGRADE_SCRIPT, SchemaManager.DROP_SCRIPT);

  private static String read(String resource) throws IOException {
    try (InputStream in = Versions.class.getResourceAsStream(resource)) {
      assertNotNull(in, "missing resource " + resource);
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static Set<Version> taggedVersions(String resource) throws IOException {
    Set<Version> tagged = new LinkedHashSet<>();
    Matcher matcher = TAG.matcher(read(resource));
    while (matcher.find()) {
      tagged.add(new Version(matcher.group(1)));
    }
    return tagged;
  }

  @Test
  void everyTaggedUpgradeVersionHasASupportedVersionEntry() throws IOException {
    Set<Version> tagged = taggedVersions(SchemaManager.UPGRADE_SCRIPT);
    assertFalse(tagged.isEmpty(), "upgrade-db.sql needs at least one '-- <X.Y>' tag");
    Set<Version> supported = new LinkedHashSet<>(Arrays.asList(Versions.getSupportedVersions()));
    for (Version version : tagged) {
      assertTrue(supported.contains(version), "upgrade-db.sql tags <" + version + "> but Versions has no entry for it");
    }
  }

  @Test
  void everySupportedVersionHasATaggedUpgradeBlock() throws IOException {
    Set<Version> tagged = taggedVersions(SchemaManager.UPGRADE_SCRIPT);
    for (Version version : Versions.getSupportedVersions()) {
      assertTrue(tagged.contains(version), "Versions lists " + version + " but upgrade-db.sql has no '-- <" + version + ">' block");
    }
  }

  @Test
  void codebaseVersionIsTheNewestSupportedAndTaggedVersion() throws IOException {
    Version newestTag = taggedVersions(SchemaManager.UPGRADE_SCRIPT).stream().max(Version::compareTo).orElseThrow();
    assertEquals(newestTag, Versions.getCodebaseVersion());
    assertEquals(new Version("0.1"), Versions.getCodebaseVersion());
  }

  @Test
  void supportedVersionsAreStrictlyAscending() {
    Version[] versions = Versions.getSupportedVersions();
    for (int i = 1; i < versions.length; i++) {
      assertTrue(versions[i - 1].compareTo(versions[i]) < 0, versions[i - 1] + " must precede " + versions[i]);
    }
  }

  @Test
  void everySupportedVersionHasReleaseNotes() {
    for (Version version : Versions.getSupportedVersions()) {
      assertTrue(version.getReleaseNotes().length > 0, "no release notes for " + version);
    }
  }

  @Test
  void everyScriptParsesAndHoldsOnlyTaggedStatements() throws IOException {
    for (String script : SCRIPTS) {
      List<VersionedSqlStatement> statements = new SqlScriptFileReader().readResource(script);
      assertFalse(statements.isEmpty(), script + " holds no statements");
      for (VersionedSqlStatement statement : statements) {
        assertTrue(statement.getVersion().compareTo(Versions.getCodebaseVersion()) <= 0,
            script + " tags a version newer than the codebase: " + statement.getVersion());
      }
    }
  }

  @Test
  void scriptsNeverSwitchDatabase() throws IOException {
    Pattern use = Pattern.compile("(?im)^\\s*USE\\s+\\S+");
    for (String script : SCRIPTS) {
      Matcher matcher = use.matcher(read(script));
      assertFalse(matcher.find(), script + " must not switch database: the JDBC URL selects it");
    }
  }

  @Test
  void setupRecordsTheCodebaseVersionAsTheOnlyActiveVersion() throws IOException {
    String setup = read(SchemaManager.SETUP_SCRIPT);
    assertTrue(setup.contains("INTO `versions`"), "setup-db.sql must record the version");
    assertTrue(setup.contains("'" + Versions.getCodebaseVersion().getVersionString() + "'"), "setup-db.sql must record the codebase version");
    assertTrue(setup.contains("`deletion-time` = CURRENT_TIMESTAMP WHERE `version` NOT IN ('" + Versions.getCodebaseVersion().getVersionString() + "')"),
        "setup-db.sql must retire other versions");
  }

  @Test
  void everyUpgradeBlockRecordsItsVersion() throws IOException {
    String upgrade = read(SchemaManager.UPGRADE_SCRIPT);
    for (Version version : Versions.getSupportedVersions()) {
      assertTrue(upgrade.contains("INTO `versions`") && upgrade.contains("'" + version.getVersionString() + "'"),
          "upgrade-db.sql must insert version " + version);
      assertTrue(upgrade.contains("WHERE `version` NOT IN ('" + version.getVersionString() + "')"),
          "upgrade-db.sql must retire versions other than " + version);
    }
  }

  @Test
  void dropScriptDropsEveryTableAndIsTolerantOfMissingOnes() throws IOException {
    String drop = read(SchemaManager.DROP_SCRIPT);
    for (String table : new String[] {"notifications", "scores", "games", "tokens", "users", "versions"}) {
      assertTrue(drop.contains("DROP TABLE IF EXISTS `" + table + "`;"), "drop-db.sql must drop " + table);
    }
    assertTrue(drop.indexOf("`scores`") < drop.indexOf("`games`") && drop.indexOf("`games`") < drop.indexOf("`users`"),
        "drop-db.sql must drop dependent tables first");
  }
}
