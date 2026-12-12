package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Serves a small web app through the real server, with and without the review session option. */
class WebAppHandlerTest {
  private static final String INDEX = "<!doctype html>\n<html lang=\"en\">\n<head>\n    <meta charset=\"utf-8\">\n"
      + "    <title>Test</title>\n</head>\n<body><main id=\"main\"></main></body>\n</html>\n";
  private static final String META = "<meta name=\"hiscores-review\" content=\"on\">";

  @TempDir
  Path tempDir;

  private final HttpClient http = HttpClient.newHttpClient();
  private final AuthTokenRoutesTest.MutableClock clock = new AuthTokenRoutesTest.MutableClock(Instant.now());
  private final AuthTokenRoutesTest.InMemoryStore store = new AuthTokenRoutesTest.InMemoryStore(clock);
  private HiscoresServer server;
  private int port;
  private UserRepository.User reviewer;
  private String seed;

  @BeforeEach
  void writeSite() throws IOException {
    Files.createDirectories(tempDir.resolve("webapp/js"));
    Files.writeString(tempDir.resolve("webapp/index.html"), INDEX);
    Files.writeString(tempDir.resolve("webapp/js/app.js"), "export const app = '<head>';\n");
    Files.createDirectories(tempDir.resolve("admin"));
    Files.writeString(tempDir.resolve("admin/index.html"), INDEX.replace("Test", "Admin"));
    reviewer = store.createUser(null, "Review User", "review@example.com", List.of("owner", "admin"), "UTC");
    seed = store.createSession(reviewer.id(), clock.instant().plus(Duration.ofDays(30))).secret();
  }

  @AfterEach
  void stopServer() {
    if (server != null) {
      server.stop();
    }
  }

  private void start(String reviewSessionToken) throws IOException {
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null,
        tempDir.resolve("webapp"), tempDir.resolve("admin")).withReviewSessionToken(reviewSessionToken);
    server = new HiscoresServer(config, () -> DatabaseStatus.UP, new AuthTokenRoutesTest.FakeGateway(), store, clock);
    server.start();
  }

  private HttpResponse<String> get(String path) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> send(String method, String path, String token) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
        .method(method, HttpRequest.BodyPublishers.noBody());
    if (token != null) {
      builder.header("Authorization", "Bearer " + token);
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private JsonObject openReviewSession() throws Exception {
    HttpResponse<String> response = send("POST", "/__review/session", null);
    assertEquals(200, response.statusCode(), response.body());
    return JsonParser.parseString(response.body()).getAsJsonObject();
  }

  private static String startIdOf(HttpResponse<String> response) {
    return JsonParser.parseString(response.body()).getAsJsonObject().get("start-id").getAsString();
  }

  @Test
  void withoutTheOptionTheReviewSessionPathAnswers404() throws Exception {
    start(null);
    int tokens = store.tokens().size();

    for (String method : List.of("GET", "POST")) {
      HttpResponse<String> response = send(method, "/__review/session", null);
      assertEquals(404, response.statusCode(), method);
      assertFalse(response.body().contains("token"), method);
    }
    assertEquals(tokens, store.tokens().size());
  }

  @Test
  void withoutTheOptionTheIndexIsServedUnchanged() throws Exception {
    start(null);

    for (String path : List.of("/", "/index.html", "/games/12")) {
      HttpResponse<String> response = get(path);
      assertEquals(200, response.statusCode(), path);
      assertEquals(INDEX, response.body(), path);
    }
  }

  @Test
  void withTheOptionGetAnswersTheStartIdAndOpensNoSession() throws Exception {
    start(seed);
    int tokens = store.tokens().size();

    HttpResponse<String> response = get("/__review/session");

    assertEquals(200, response.statusCode());
    assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertFalse(body.get("start-id").getAsString().isBlank());
    assertNull(body.get("token"));
    assertFalse(response.body().contains(seed));
    assertEquals(tokens, store.tokens().size());
  }

  @Test
  void withTheOptionPostOpensANewSessionOfTheReviewerEachTime() throws Exception {
    start(seed);

    JsonObject first = openReviewSession();
    JsonObject second = openReviewSession();

    String token = first.get("token").getAsString();
    assertNotEquals(seed, token);
    assertNotEquals(token, second.get("token").getAsString());
    assertEquals(startIdOf(get("/__review/session")), first.get("start-id").getAsString());
    assertEquals(reviewer.id(), store.findActiveBySecret(token).orElseThrow().userId());
  }

  @Test
  void signingOutRevokesOnlyThatBrowsersSessionSoAnotherBrowserStillSignsIn() throws Exception {
    start(seed);
    String signedOut = openReviewSession().get("token").getAsString();

    assertEquals(204, send("DELETE", "/api/auth-token", signedOut).statusCode());

    assertTrue(store.findActiveBySecret(signedOut).isEmpty());
    assertTrue(store.findActiveBySecret(seed).isPresent());
    String fresh = openReviewSession().get("token").getAsString();
    assertEquals(reviewer.id(), store.findActiveBySecret(fresh).orElseThrow().userId());
  }

  @Test
  void postAnswers503WhenTheSeedSessionIsGone() throws Exception {
    start("no-such-session");

    HttpResponse<String> response = send("POST", "/__review/session", null);

    assertEquals(503, response.statusCode());
    assertFalse(response.body().contains("no-such-session"));
  }

  @Test
  void theStartIdChangesAtEveryStart() throws Exception {
    start(seed);
    String first = startIdOf(get("/__review/session"));
    assertEquals(first, startIdOf(get("/__review/session")));
    server.stop();

    start(seed);
    String second = startIdOf(get("/__review/session"));

    assertNotEquals(first, second);
  }

  @Test
  void withTheOptionTheWebAppIndexCarriesTheReviewMetaTag() throws Exception {
    start(seed);

    for (String path : List.of("/", "/index.html", "/games/12")) {
      HttpResponse<String> response = get(path);
      assertEquals(200, response.statusCode(), path);
      assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("text/html"), path);
      assertEquals("no-cache", response.headers().firstValue("Cache-Control").orElse(""), path);
      String body = response.body();
      assertTrue(body.contains("<head>\n    " + META + "\n"), path);
      assertEquals(INDEX, body.replace("    " + META + "\n", ""), path);
      assertFalse(body.contains(seed), path);
    }
  }

  @Test
  void withTheOptionOtherFilesAndTheAdminConsoleAreServedUnchanged() throws Exception {
    start(seed);

    assertEquals("export const app = '<head>';\n", get("/js/app.js").body());
    assertEquals(404, get("/js/missing.js").statusCode());
    HttpResponse<String> admin = get("/admin/");
    assertEquals(200, admin.statusCode());
    assertFalse(admin.body().contains(META));
  }
}
