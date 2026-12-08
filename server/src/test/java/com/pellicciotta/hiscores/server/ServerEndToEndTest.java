package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.hiscores.server.AuthGateway.Identity;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerEndToEndTest {
  @TempDir
  Path tempDir;

  private HiscoresServer server;
  private int port;
  private final HttpClient http = HttpClient.newHttpClient();

  @BeforeEach
  void startServer() throws IOException {
    Path webapp = Files.createDirectories(tempDir.resolve("webapp"));
    Files.writeString(webapp.resolve("index.html"), "<html><body>WEBAPP</body></html>");
    Files.writeString(webapp.resolve("app.js"), "export const x = 1;");
    Files.writeString(webapp.resolve("font.woff2"), "font");
    Files.writeString(webapp.resolve("manifest.webmanifest"), "{}");
    Path admin = Files.createDirectories(tempDir.resolve("admin"));
    Files.writeString(admin.resolve("index.html"), "<html><body>ADMIN</body></html>");
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null, webapp, admin);
    server = new HiscoresServer(config, () -> DatabaseStatus.UP);
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop();
  }

  private HttpResponse<String> get(String path) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void versionEndpointReturnsTheServerVersion() throws Exception {
    HttpResponse<String> response = get("/api/version");

    assertEquals(200, response.statusCode());
    assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals(Info.version(), body.get("version").getAsString());
  }

  @Test
  void statusEndpointReportsHealthUptimeAndDatabase() throws Exception {
    HttpResponse<String> response = get("/api/status");

    assertEquals(200, response.statusCode());
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals("ok", body.get("status").getAsString());
    assertTrue(body.get("uptime-seconds").getAsLong() >= 0);
    assertEquals("up", body.getAsJsonObject("database").get("status").getAsString());
  }

  @Test
  void statusEndpointIsDegradedWhenTheDatabaseIsDown() throws Exception {
    server.stop();
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null,
        tempDir.resolve("webapp"), tempDir.resolve("admin"));
    server = new HiscoresServer(config, () -> DatabaseStatus.DOWN);
    server.start();

    JsonObject body = JsonParser.parseString(get("/api/status").body()).getAsJsonObject();

    assertEquals("degraded", body.get("status").getAsString());
    assertEquals("down", body.getAsJsonObject("database").get("status").getAsString());
  }

  @Test
  void unknownApiPathsReturnJsonNotFoundInsteadOfTheSpa() throws Exception {
    HttpResponse<String> response = get("/api/nope");

    assertEquals(404, response.statusCode());
    assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals("error", body.get("status").getAsString());
    assertEquals("not-found", body.get("code").getAsString());
  }

  @Test
  void aWrongMethodReturnsJsonMethodNotAllowedWithAnAllowHeader() throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/version"))
        .POST(HttpRequest.BodyPublishers.noBody()).build();

    HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

    assertEquals(405, response.statusCode());
    assertEquals("GET", response.headers().firstValue("Allow").orElse(""));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals("error", body.get("status").getAsString());
    assertEquals("method-not-allowed", body.get("code").getAsString());
  }

  @Test
  void apiIndexListsTheVersionAndEveryRouteSortedByUriPattern() throws Exception {
    HttpResponse<String> response = get("/api");

    assertEquals(200, response.statusCode());
    assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals(Info.version(), body.get("version").getAsString());
    JsonArray routes = body.getAsJsonArray("api-end-points");
    List<String> patterns = new ArrayList<>();
    for (JsonElement element : routes) {
      JsonObject route = element.getAsJsonObject();
      patterns.add(route.get("uri-pattern").getAsString());
      assertFalse(route.get("description").getAsString().isBlank());
      assertTrue(route.get("realms").isJsonArray());
    }
    assertEquals(List.of("/api", "/api/auth-token", "/api/auth-token", "/api/auth-token/callback", "/api/games",
        "/api/games", "/api/games/{{game-id}}", "/api/games/{{game-id}}", "/api/games/{{game-id}}",
        "/api/games/{{game-id}}/add-score-tokens", "/api/games/{{game-id}}/add-score-tokens",
        "/api/games/{{game-id}}/add-score-tokens", "/api/games/{{game-id}}/add-score-tokens/{{token-id}}",
        "/api/games/{{game-id}}/add-score-tokens/{{token-id}}", "/api/games/{{game-id}}/scores",
        "/api/games/{{game-id}}/scores", "/api/games/{{game-id}}/scores/{{score-id}}",
        "/api/games/{{game-id}}/scores/{{score-id}}", "/api/games/{{game-id}}/scores/{{score-id}}/restore",
        "/api/notifications", "/api/notifications/clear-all", "/api/notifications/{{notification-id}}",
        "/api/notifications/{{notification-id}}/read", "/api/recycle-bin", "/api/recycle-bin",
        "/api/recycle-bin/games/{{game-id}}", "/api/recycle-bin/scores/{{score-id}}", "/api/status", "/api/tokens",
        "/api/tokens/{{token-id}}", "/api/users", "/api/users/{{user-id}}", "/api/users/{{user-id}}",
        "/api/users/{{user-id}}", "/api/users/{{user-id}}/scores", "/api/version"), patterns);
    assertEquals("GET", routes.get(0).getAsJsonObject().get("method").getAsString());
  }

  @Test
  void servesTheWebAppAtTheRootWithSpaFallback() throws Exception {
    assertTrue(get("/").body().contains("WEBAPP"));
    assertTrue(get("/games/12").body().contains("WEBAPP"));
    assertEquals("export const x = 1;", get("/app.js").body());
    assertEquals(404, get("/missing.css").statusCode());
  }

  @Test
  void setsMimeTypesThatTheBaseHandlerDoesNotKnow() throws Exception {
    assertEquals("font/woff2", get("/font.woff2").headers().firstValue("Content-Type").orElse(""));
    assertEquals("application/manifest+json", get("/manifest.webmanifest").headers().firstValue("Content-Type").orElse(""));
    assertEquals("no-cache", get("/manifest.webmanifest").headers().firstValue("Cache-Control").orElse(""));
  }

  @Test
  void servesTheAdminAppUnderAdmin() throws Exception {
    assertTrue(get("/admin").body().contains("ADMIN"));
    assertTrue(get("/admin/").body().contains("ADMIN"));
    assertTrue(get("/admin/users").body().contains("ADMIN"));
  }

  private HttpResponse<String> send(String method, String path, String authorization) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
        .method(method, HttpRequest.BodyPublishers.noBody());
    if (authorization != null) {
      builder.header("Authorization", authorization);
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  /** Replaces the server with one whose Auth is a fake that knows one account and whose users live in memory. */
  private AuthTokenRoutesTest.MutableClock startSignInServer() throws Exception {
    server.stop();
    AuthTokenRoutesTest.MutableClock clock = new AuthTokenRoutesTest.MutableClock(Instant.now());
    AuthTokenRoutesTest.InMemoryStore store = new AuthTokenRoutesTest.InMemoryStore(clock);
    AuthTokenRoutesTest.FakeGateway gateway = new AuthTokenRoutesTest.FakeGateway();
    gateway.identities.put("good-code", new Identity(912, "Hilde Jansen", "hilde@example.com", false));
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null,
        tempDir.resolve("webapp"), tempDir.resolve("admin"));
    server = new HiscoresServer(config, () -> DatabaseStatus.UP, gateway, store, clock);
    server.start();
    return clock;
  }

  @Test
  void signsInThroughTheCallbackTheExchangeAndSignsOut() throws Exception {
    startSignInServer();

    HttpResponse<String> callback = get("/api/auth-token/callback?authorization-code=good-code");
    assertEquals(200, callback.statusCode());
    JsonObject passcode = JsonParser.parseString(callback.body()).getAsJsonObject();
    assertEquals("hilde@example.com", passcode.get("email").getAsString());

    String basic = Base64.getEncoder().encodeToString(
        ("hilde@example.com:" + passcode.get("one-time-passcode").getAsString()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    HttpResponse<String> exchange = send("POST", "/api/auth-token", "Basic " + basic);
    assertEquals(200, exchange.statusCode());
    JsonObject session = JsonParser.parseString(exchange.body()).getAsJsonObject();
    String token = session.get("bearer-token").getAsString();
    String cookie = exchange.headers().firstValue("Set-Cookie").orElse("");
    assertTrue(cookie.startsWith("remember-me=" + token), cookie);
    assertTrue(cookie.contains("Path=/"), cookie);
    assertTrue(cookie.contains("Max-Age=" + Duration.ofDays(30).toSeconds()), cookie);

    HttpResponse<String> again = send("POST", "/api/auth-token", "Bearer " + token);
    assertEquals(200, again.statusCode());
    assertEquals(token, JsonParser.parseString(again.body()).getAsJsonObject().get("bearer-token").getAsString());

    HttpResponse<String> signedOut = send("DELETE", "/api/auth-token", "Bearer " + token);
    assertEquals(204, signedOut.statusCode());
    assertTrue(signedOut.headers().firstValue("Set-Cookie").orElse("").startsWith("remember-me="));

    HttpResponse<String> afterwards = send("DELETE", "/api/auth-token", "Bearer " + token);
    assertEquals(401, afterwards.statusCode());
    assertEquals("unauthorized", JsonParser.parseString(afterwards.body()).getAsJsonObject().get("code").getAsString());
  }

  @Test
  void aRejectedCodeAndAReusedPasscodeAnswerTheirErrors() throws Exception {
    startSignInServer();

    HttpResponse<String> rejected = get("/api/auth-token/callback?authorization-code=bad-code");
    assertEquals(403, rejected.statusCode());
    assertEquals("sign-in-failed", JsonParser.parseString(rejected.body()).getAsJsonObject().get("code").getAsString());
    assertEquals(400, get("/api/auth-token/callback").statusCode());

    JsonObject passcode = JsonParser.parseString(get("/api/auth-token/callback?authorization-code=good-code").body())
        .getAsJsonObject();
    String basic = "Basic " + Base64.getEncoder().encodeToString(
        ("hilde@example.com:" + passcode.get("one-time-passcode").getAsString()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    assertEquals(200, send("POST", "/api/auth-token", basic).statusCode());
    HttpResponse<String> reused = send("POST", "/api/auth-token", basic);
    assertEquals(401, reused.statusCode());
    assertEquals("invalid-passcode", JsonParser.parseString(reused.body()).getAsJsonObject().get("code").getAsString());
  }

  @Test
  void anUnknownBearerTokenAnswersUnauthorizedEvenOnAPublicRoute() throws Exception {
    startSignInServer();

    assertEquals(401, send("GET", "/api/version", "Bearer unknown").statusCode());
  }

  private HttpResponse<String> sendJson(String method, String path, String bearer, String body) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
        .header("Content-Type", "application/json")
        .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
    if (bearer != null) {
      builder.header("Authorization", "Bearer " + bearer);
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static JsonObject object(HttpResponse<String> response) {
    return JsonParser.parseString(response.body()).getAsJsonObject();
  }

  @Test
  void submitsListsDeletesAndRestoresAScoreThroughTheRunningServer() throws Exception {
    server.stop();
    AuthTokenRoutesTest.MutableClock clock = new AuthTokenRoutesTest.MutableClock(Instant.now());
    AuthTokenRoutesTest.InMemoryStore auth = new AuthTokenRoutesTest.InMemoryStore(clock);
    User hilde = auth.createUser(912L, "Hilde Jansen", "hilde@example.com", List.of("owner"), "UTC");
    String session = auth.createSession(hilde.id(), clock.instant().plus(Duration.ofDays(30))).secret();
    ScoreRoutesTest.FakeScoreStore scores = new ScoreRoutesTest.FakeScoreStore(auth::users, clock);
    long gameId = scores.addGame(hilde, "Snake", null, 3).id();
    auth.tokens().add(new Token(900, Type.ADD_SCORE, null, "share-secret", "{\"game-id\": " + gameId + "}",
        clock.instant(), clock.instant(), null));
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null,
        tempDir.resolve("webapp"), tempDir.resolve("admin"));
    server = new HiscoresServer(config, () -> DatabaseStatus.UP, new AuthTokenRoutesTest.FakeGateway(), auth, scores,
        new ScoreRoutesTest.FakeNotifier(), clock);
    server.start();
    String path = "/api/games/" + gameId + "/scores";

    HttpResponse<String> kept = sendJson("POST", path, "share-secret", "{\"score\": 400, \"player-name\": \"Nora\"}");
    assertEquals(201, kept.statusCode(), kept.body());
    long scoreId = object(kept).get("id").getAsLong();
    assertEquals(path + "/" + scoreId, kept.headers().firstValue("Location").orElse(""));
    assertEquals(201, sendJson("POST", path, session, "{\"score\": 300}").statusCode());
    assertEquals(201, sendJson("POST", path, "share-secret", "{\"score\": 200, \"player-name\": \"Zed\"}").statusCode());
    HttpResponse<String> ignored = sendJson("POST", path, "share-secret", "{\"score\": 1, \"player-name\": \"Late\"}");
    assertEquals(202, ignored.statusCode());
    assertEquals("ignored", object(ignored).get("status").getAsString());
    assertEquals(401, sendJson("POST", path, null, "{\"score\": 1, \"player-name\": \"No\"}").statusCode());

    JsonArray ranked = JsonParser.parseString(get(path).body()).getAsJsonArray();
    assertEquals(3, ranked.size());
    assertEquals("Nora", ranked.get(0).getAsJsonObject().get("player-name").getAsString());
    assertEquals("Hilde Jansen", ranked.get(1).getAsJsonObject().get("player-name").getAsString());
    assertEquals(3, ranked.get(2).getAsJsonObject().get("rank").getAsInt());
    assertEquals(1, JsonParser.parseString(get(path + "?limit=1").body()).getAsJsonArray().size());

    HttpResponse<String> mine = sendJson("GET", "/api/users/me/scores", session, null);
    assertEquals(200, mine.statusCode(), mine.body());
    assertEquals(1, JsonParser.parseString(mine.body()).getAsJsonArray().size());

    assertEquals(401, sendJson("DELETE", path + "/" + scoreId, "share-secret", null).statusCode());
    HttpResponse<String> deleted = sendJson("DELETE", path + "/" + scoreId, session, null);
    assertEquals(200, deleted.statusCode(), deleted.body());
    assertTrue(object(deleted).get("rank").isJsonNull());
    assertFalse(object(deleted).get("deletion-time").isJsonNull());
    assertEquals(404, get(path + "/" + scoreId).statusCode());
    assertEquals(200, sendJson("GET", path + "/" + scoreId, session, null).statusCode());
    assertEquals(409, sendJson("DELETE", path + "/" + scoreId, session, null).statusCode());
    assertEquals(2, JsonParser.parseString(get(path).body()).getAsJsonArray().size());

    HttpResponse<String> restored = sendJson("POST", path + "/" + scoreId + "/restore", session, null);
    assertEquals(200, restored.statusCode(), restored.body());
    assertEquals(1, object(restored).get("rank").getAsInt());
    assertEquals(3, JsonParser.parseString(get(path).body()).getAsJsonArray().size());
    assertEquals(409, sendJson("POST", path + "/" + scoreId + "/restore", session, null).statusCode());
  }
}
