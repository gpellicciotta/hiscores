package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ServerConfigTest {
  @Test
  void usesBuiltInDefaultsWhenNothingIsSet() {
    ServerConfig config = ServerConfig.resolve(List.of(), Map.of());

    assertEquals(8080, config.port());
    assertEquals("jdbc:mariadb://localhost:3306/hiscores", config.dbJdbcUrl());
    assertEquals("hiscores", config.dbUser());
    assertNull(config.dbPassword());
    assertEquals(Path.of("webapp/src"), config.webappDir());
    assertEquals(Path.of("admin"), config.adminDir());
  }

  @Test
  void environmentOverridesDefaults() {
    Map<String, String> env = Map.of("HISCORES_PORT", "9090", "HISCORES_DB_USER", "env-user", "HISCORES_WEBAPP_DIR", "site");

    ServerConfig config = ServerConfig.resolve(List.of(), env);

    assertEquals(9090, config.port());
    assertEquals("env-user", config.dbUser());
    assertEquals(Path.of("site"), config.webappDir());
  }

  @Test
  void commandLineOverridesEnvironmentInBothOptionForms() {
    Map<String, String> env = Map.of("HISCORES_PORT", "9090", "HISCORES_DB_USER", "env-user");

    ServerConfig config = ServerConfig.resolve(List.of("--port=7070", "--db-user", "cli-user"), env);

    assertEquals(7070, config.port());
    assertEquals("cli-user", config.dbUser());
  }

  @Test
  void treatsEmptyEnvironmentVariableAsUnset() {
    ServerConfig config = ServerConfig.resolve(List.of(), Map.of("HISCORES_PORT", "", "HISCORES_DB_PASSWORD", ""));

    assertEquals(8080, config.port());
    assertNull(config.dbPassword());
  }

  @Test
  void rejectsInvalidValuesAndUnknownOptions() {
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--port=abc"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--port=70000"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of(), Map.of("HISCORES_PORT", "0x50")));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--no-such-option=1"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--port"), Map.of()));
  }

  @Test
  void describeRedactsThePassword() {
    ServerConfig config = ServerConfig.resolve(List.of("--db-password=s3cret"), Map.of());

    String text = config.describe();

    assertFalse(text.contains("s3cret"));
    assertTrue(text.contains("db-password: ***"));
    assertTrue(text.contains("port: 8080"));
  }
}
