package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.hiscores.server.AuthGateway.Identity;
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
        "/api/games/{{game-id}}/add-score-tokens/{{token-id}}", "/api/status",
        "/api/tokens", "/api/tokens/{{token-id}}", "/api/users", "/api/users/{{user-id}}", "/api/users/{{user-id}}",
        "/api/users/{{user-id}}", "/api/version"), patterns);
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
}
