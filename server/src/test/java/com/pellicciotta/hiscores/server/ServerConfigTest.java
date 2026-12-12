package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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
  void requestPolicySettingsDefaultToNoOriginsNoMinimumsAnd120RequestsAMinute() {
    ServerConfig config = ServerConfig.resolve(List.of(), Map.of());

    assertEquals(List.of(), config.corsAllowedOrigins());
    assertEquals(120, config.rateLimitPerMinute());
    assertEquals(Map.of(), config.minClientVersions());
  }

  @Test
  void requestPolicySettingsParseFromTheEnvironmentAndCommandLine() {
    Map<String, String> env = Map.of(
        "HISCORES_CORS_ALLOWED_ORIGINS", "https://a.example, http://localhost:8080",
        "HISCORES_RATE_LIMIT_PER_MINUTE", "30",
        "HISCORES_MIN_CLIENT_VERSIONS", "hiscores.webapp=0.2.0,hiscores.admin=0.1.1");

    ServerConfig config = ServerConfig.resolve(List.of("--rate-limit-per-minute", "60"), env);

    assertEquals(List.of("https://a.example", "http://localhost:8080"), config.corsAllowedOrigins());
    assertEquals(60, config.rateLimitPerMinute());
    assertEquals(Map.of("hiscores.webapp", "0.2.0", "hiscores.admin", "0.1.1"), config.minClientVersions());
  }

  @Test
  void rejectsInvalidRequestPolicySettings() {
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--rate-limit-per-minute=0"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--rate-limit-per-minute=x"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--min-client-versions=nope"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of("--min-client-versions=a=x.y"), Map.of()));
  }

  @Test
  void authSettingsDefaultToTheProductionAuthAndResolveFromTheEnvironment() {
    ServerConfig defaults = ServerConfig.resolve(List.of(), Map.of());

    assertEquals("https://auth.pellicciotta.com", defaults.authBaseUrl());
    assertEquals("hiscores", defaults.authAppName());
    assertNull(defaults.authAppSecret());

    ServerConfig custom = ServerConfig.resolve(List.of("--auth-app-name=hiscores-test"),
        Map.of("HISCORES_AUTH_BASE_URL", "http://localhost:9000", "HISCORES_AUTH_APP_SECRET", "app-s3cret"));

    assertEquals("http://localhost:9000", custom.authBaseUrl());
    assertEquals("hiscores-test", custom.authAppName());
    assertEquals("app-s3cret", custom.authAppSecret());
    assertFalse(custom.describe().contains("app-s3cret"));
    assertTrue(custom.describe().contains("auth-app-secret: ***"));
  }

  @Test
  void describeRedactsThePassword() {
    ServerConfig config = ServerConfig.resolve(List.of("--db-password=s3cret"), Map.of());

    String text = config.describe();

    assertFalse(text.contains("s3cret"));
    assertTrue(text.contains("db-password: ***"));
    assertTrue(text.contains("port: 8080"));
  }

  @Test
  void reviewSessionTokenDefaultsToNoneAndResolvesFromTheEnvironmentAndCommandLine() {
    assertNull(ServerConfig.resolve(List.of(), Map.of()).reviewSessionToken());
    assertEquals("env-review",
        ServerConfig.resolve(List.of(), Map.of("HISCORES_REVIEW_SESSION_TOKEN", "env-review")).reviewSessionToken());
    assertEquals("cli-review", ServerConfig.resolve(List.of("--review-session-token=cli-review"),
        Map.of("HISCORES_REVIEW_SESSION_TOKEN", "env-review")).reviewSessionToken());
  }

  @Test
  void reviewSessionTokenIsRefusedInProduction() {
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(
        List.of("--review-session-token=review", "--environment=production"), Map.of()));
    assertThrows(IllegalArgumentException.class, () -> ServerConfig.resolve(List.of(),
        Map.of("HISCORES_REVIEW_SESSION_TOKEN", "review", "HISCORES_ENVIRONMENT", "production")));
    assertEquals("production", ServerConfig.resolve(List.of("--environment=production"), Map.of()).environment());
  }

  @Test
  void startRefusesTheReviewSessionTokenInProductionWithExitCode2() {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ByteArrayOutputStream err = new ByteArrayOutputStream();

    int code = Cli.run(new String[] {"start", "--review-session-token=review-s3cret", "--environment=production"},
        Map.of(), new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));

    assertEquals(Cli.EXIT_USAGE, code);
    String error = err.toString(StandardCharsets.UTF_8);
    assertTrue(error.contains("review-session-token"), error);
    assertFalse(error.contains("review-s3cret"), error);
    assertEquals("", out.toString(StandardCharsets.UTF_8));
  }

  @Test
  void describeHidesTheReviewSessionToken() {
    String unset = ServerConfig.resolve(List.of(), Map.of()).describe();
    String set = ServerConfig.resolve(List.of("--review-session-token=review-s3cret"), Map.of()).describe();

    assertTrue(unset.contains("review-session-token: <unset>"), unset);
    assertTrue(set.contains("review-session-token: ***"), set);
    assertFalse(set.contains("review-s3cret"), set);
  }
}
