package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CliTest {
  private final ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
  private final ByteArrayOutputStream errBytes = new ByteArrayOutputStream();

  private int run(String... args) {
    return Cli.run(args, Map.of(), new PrintStream(outBytes, true, StandardCharsets.UTF_8), new PrintStream(errBytes, true, StandardCharsets.UTF_8));
  }

  private String out() {
    return outBytes.toString(StandardCharsets.UTF_8);
  }

  private String err() {
    return errBytes.toString(StandardCharsets.UTF_8);
  }

  @Test
  void versionPrintsNameVersionAndCopyright() {
    assertEquals(0, run("version"));
    assertTrue(out().startsWith("Hiscores v"), out());
    assertTrue(out().contains("Copyright (c)"), out());
  }

  @Test
  void helpListsEveryActionAndOption() {
    assertEquals(0, run("help"));
    for (String word : new String[] {"start", "version", "test-db-connectivity", "upgrade-repository", "--port", "HISCORES_PORT", "--db-password"}) {
      assertTrue(out().contains(word), "help lacks " + word);
    }
  }

  @Test
  void noActionShowsHelp() {
    assertEquals(0, run());
    assertTrue(out().contains("usage:"), out());
  }

  @Test
  void unknownActionExitsWithTwo() {
    assertEquals(2, run("frobnicate"));
    assertTrue(err().contains("unknown action 'frobnicate'"), err());
  }

  @Test
  void invalidOptionExitsWithTwo() {
    assertEquals(2, run("start", "--port=abc"));
    assertTrue(err().contains("port"), err());
  }

  @Test
  void dbConnectivityFailureExitsWithOneWithoutLeakingThePassword() {
    // Port 1 refuses connections, so the probe fails fast.
    assertEquals(1, run("test-db-connectivity", "--db-jdbc-url=jdbc:mariadb://127.0.0.1:1/hiscores", "--db-password=s3cret"));
    assertTrue(err().contains("Database connection failed"), err());
    assertTrue(!err().contains("s3cret") && !out().contains("s3cret"));
  }

  @Test
  void upgradeRepositoryFailureExitsWithOneWithoutLeakingThePassword() {
    assertEquals(1, run("upgrade-repository", "--db-jdbc-url=jdbc:mariadb://127.0.0.1:1/hiscores", "--db-password=s3cret"));
    assertTrue(err().contains("could not be upgraded"), err());
    assertTrue(!err().contains("s3cret") && !out().contains("s3cret"));
  }

  @Test
  void upgradeRepositoryRejectsInvalidOptionsWithTwo() {
    assertEquals(2, run("upgrade-repository", "--port=abc"));
    assertTrue(err().contains("port"), err());
  }
}
