package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RequestPoliciesTest {
  @TempDir
  Path tempDir;

  private HiscoresServer server;

  @AfterEach
  void stopServer() {
    if (server != null) {
      server.stop();
    }
  }

  /** What a handler wrote to a response. */
  static final class Recorded {
    int status = 200;
    final Map<String, String> headers = new HashMap<>();
    final ByteArrayOutputStream body = new ByteArrayOutputStream();

    JsonObject json() {
      return JsonParser.parseString(body.toString(StandardCharsets.UTF_8)).getAsJsonObject();
    }
  }

  static Request request(String method, String uri, Map<String, String> headers) {
    return (Request) Proxy.newProxyInstance(Request.class.getClassLoader(), new Class<?>[] {Request.class},
        (proxy, call, args) -> switch (call.getName()) {
          case "getMethod" -> method;
          case "getRequestURI" -> uri;
          case "getQueryString" -> null;
          case "getHeader" -> headers.get((String) args[0]);
          case "getInputStream" -> (InputStream) new ByteArrayInputStream(new byte[0]);
          default -> throw new UnsupportedOperationException(call.getName());
        });
  }

  static Response response(Recorded recorded) {
    return (Response) Proxy.newProxyInstance(Response.class.getClassLoader(), new Class<?>[] {Response.class},
        (proxy, call, args) -> {
          switch (call.getName()) {
            case "setStatus" -> recorded.status = (Integer) args[0];
            case "setHeader" -> recorded.headers.put((String) args[0], (String) args[1]);
            case "setContentLength" -> { }
            case "getOutputStream" -> {
              return (OutputStream) recorded.body;
            }
            default -> throw new UnsupportedOperationException(call.getName());
          }
          return null;
        });
  }

  // CorsPolicy

  @Test
  void corsEchoesAListedOriginAndAddsVaryOrigin() {
    CorsPolicy cors = new CorsPolicy(List.of("https://hiscores.example", "http://localhost:8080"));
    Recorded recorded = new Recorded();

    cors.applyHeaders(request("GET", "/api/version", Map.of("Origin", "http://localhost:8080")), response(recorded));

    assertEquals("http://localhost:8080", recorded.headers.get("Access-Control-Allow-Origin"));
    assertEquals("Origin", recorded.headers.get("Vary"));
    assertEquals("ETag, Upgrade, Retry-After", recorded.headers.get("Access-Control-Expose-Headers"));
    assertNull(recorded.headers.get("Access-Control-Allow-Credentials"));
  }

  @Test
  void corsOmitsAllowOriginForAnUnlistedOrOmittedOriginButStillVaries() {
    CorsPolicy cors = new CorsPolicy(List.of("https://hiscores.example"));
    Recorded unlisted = new Recorded();
    Recorded none = new Recorded();

    cors.applyHeaders(request("GET", "/api/version", Map.of("Origin", "https://evil.example")), response(unlisted));
    cors.applyHeaders(request("GET", "/api/version", Map.of()), response(none));

    assertNull(unlisted.headers.get("Access-Control-Allow-Origin"));
    assertEquals("Origin", unlisted.headers.get("Vary"));
    assertNull(none.headers.get("Access-Control-Allow-Origin"));
    assertEquals("Origin", none.headers.get("Vary"));
  }

  @Test
  void corsPreflightAnswers204WithMethodsAndHeadersForAListedOrigin() {
    CorsPolicy cors = new CorsPolicy(List.of("https://hiscores.example"));
    Recorded recorded = new Recorded();
    Request request = request("OPTIONS", "/api/games", Map.of("Origin", "https://hiscores.example",
        "Access-Control-Request-Method", "PUT"));

    assertTrue(cors.isPreflight(request));
    cors.applyHeaders(request, response(recorded));
    cors.answerPreflight(request, response(recorded));

    assertEquals(204, recorded.status);
    assertEquals("https://hiscores.example", recorded.headers.get("Access-Control-Allow-Origin"));
    assertEquals("GET, POST, PUT, DELETE, OPTIONS", recorded.headers.get("Access-Control-Allow-Methods"));
    assertEquals("Authorization, Content-Type, If-Match, Client-Version, X-Add-Score-Token",
        recorded.headers.get("Access-Control-Allow-Headers"));
    assertEquals(0, recorded.body.size());
  }

  @Test
  void corsPreflightForAnUnlistedOriginAnswers204WithoutAllowHeaders() {
    CorsPolicy cors = new CorsPolicy(List.of("https://hiscores.example"));
    Recorded recorded = new Recorded();
    Request request = request("OPTIONS", "/api/games", Map.of("Origin", "https://evil.example"));

    cors.applyHeaders(request, response(recorded));
    cors.answerPreflight(request, response(recorded));

    assertEquals(204, recorded.status);
    assertNull(recorded.headers.get("Access-Control-Allow-Origin"));
    assertNull(recorded.headers.get("Access-Control-Allow-Methods"));
  }

  @Test
  void corsOnlyTreatsOptionsAsAPreflight() {
    CorsPolicy cors = new CorsPolicy(List.of());

    assertTrue(cors.isPreflight(request("OPTIONS", "/api/games", Map.of())));
    assertFalse(cors.isPreflight(request("GET", "/api/games", Map.of())));
  }

  // ClientVersionPolicy

  @Test
  void clientVersionBelowTheMinimumRequiresAnUpgrade() {
    ClientVersionPolicy policy = new ClientVersionPolicy(Map.of("hiscores.webapp", "0.2.0"));

    assertEquals("hiscores.webapp/0.2.0", policy.requiredUpgrade(
        request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/0.1.9"))));
    assertEquals("hiscores.webapp/0.2.0", policy.requiredUpgrade(
        request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/0.1.10-pre"))));
  }

  @Test
  void clientVersionAtOrAboveTheMinimumPasses() {
    ClientVersionPolicy policy = new ClientVersionPolicy(Map.of("hiscores.webapp", "0.2.0"));

    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/0.2.0"))));
    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/0.10.0"))));
    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/1.0.0"))));
  }

  @Test
  void clientVersionPassesWhenMissingMalformedOrWithoutAMinimum() {
    ClientVersionPolicy policy = new ClientVersionPolicy(Map.of("hiscores.webapp", "0.2.0"));

    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of())));
    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "garbage"))));
    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "hiscores.webapp/x.y"))));
    assertNull(policy.requiredUpgrade(request("GET", "/api/games", Map.of("Client-Version", "other.client/0.0.1"))));
  }

  @Test
  void clientVersionNeverBlocksTheExemptRoutes() {
    ClientVersionPolicy policy = new ClientVersionPolicy(Map.of("hiscores.webapp", "9.0.0"));
    Map<String, String> old = Map.of("Client-Version", "hiscores.webapp/0.1.0");

    for (String path : List.of("/api", "/api/status", "/api/version", "/api/changelog")) {
      assertNull(policy.requiredUpgrade(request("GET", path, old)), path);
    }
    assertEquals("hiscores.webapp/9.0.0", policy.requiredUpgrade(request("POST", "/api/status", old)));
    assertEquals("hiscores.webapp/9.0.0", policy.requiredUpgrade(request("GET", "/api/games", old)));
  }

  // RequestThrottle

  @Test
  void throttleAllowsTheLimitThenRejectsWithTheSecondsToWait() {
    AtomicLong now = new AtomicLong(1_000);
    RequestThrottle throttle = new RequestThrottle(3, now::get);

    assertEquals(0, throttle.check("1.2.3.4"));
    assertEquals(0, throttle.check("1.2.3.4"));
    assertEquals(0, throttle.check("1.2.3.4"));
    now.addAndGet(20_000);
    assertEquals(40, throttle.check("1.2.3.4"));
  }

  @Test
  void throttleCountsEachAddressSeparatelyAndResetsAfterTheWindow() {
    AtomicLong now = new AtomicLong(0);
    RequestThrottle throttle = new RequestThrottle(1, now::get);

    assertEquals(0, throttle.check("a"));
    assertTrue(throttle.check("a") > 0);
    assertEquals(0, throttle.check("b"));
    now.set(59_999);
    assertTrue(throttle.check("a") > 0);
    now.set(60_000);
    assertEquals(0, throttle.check("a"));
    assertTrue(throttle.check("a") > 0);
  }

  @Test
  void clientAddressUsesTheFirstForwardedForEntryOrASharedFallback() {
    assertEquals("203.0.113.5", RequestThrottle.clientAddress(
        request("GET", "/api", Map.of("X-Forwarded-For", "203.0.113.5, 10.0.0.1"))));
    assertEquals("unknown", RequestThrottle.clientAddress(request("GET", "/api", Map.of())));
  }

  // ApiHandler and HiscoresServer

  private HttpClient http = HttpClient.newHttpClient();
  private int port;

  private void start(List<String> origins, int limit, Map<String, String> minimums) throws IOException {
    Path webapp = Files.createDirectories(tempDir.resolve("webapp"));
    Files.writeString(webapp.resolve("index.html"), "<html></html>");
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null, webapp,
        tempDir.resolve("no-admin"), origins, limit, minimums);
    server = new HiscoresServer(config, () -> DatabaseStatus.UP);
    server.start();
  }

  private HttpResponse<String> send(String method, String path, String... headers) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
        .method(method, HttpRequest.BodyPublishers.noBody());
    for (int i = 0; i < headers.length; i += 2) {
      builder.header(headers[i], headers[i + 1]);
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void aRequestFromAListedOriginGetsTheCorsHeaders() throws Exception {
    start(List.of("https://hiscores.example"), 1000, Map.of());

    HttpResponse<String> response = send("GET", "/api/version", "Origin", "https://hiscores.example");

    assertEquals(200, response.statusCode());
    assertEquals("https://hiscores.example", response.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    assertEquals("Origin", response.headers().firstValue("Vary").orElse(null));
  }

  @Test
  void aPreflightGets204WithoutCredentialsAndWithTheAllowedMethods() throws Exception {
    start(List.of("https://hiscores.example"), 1000, Map.of());

    HttpResponse<String> response = send("OPTIONS", "/api/games", "Origin", "https://hiscores.example",
        "Access-Control-Request-Method", "POST");

    assertEquals(204, response.statusCode());
    assertEquals("GET, POST, PUT, DELETE, OPTIONS", response.headers().firstValue("Access-Control-Allow-Methods").orElse(null));
    assertTrue(response.headers().firstValue("Access-Control-Allow-Credentials").isEmpty());
  }

  @Test
  void aClientVersionBelowTheMinimumGets426WithAnUpgradeHeader() throws Exception {
    start(List.of(), 1000, Map.of("hiscores.webapp", "0.2.0"));

    HttpResponse<String> response = send("GET", "/api/games", "Client-Version", "hiscores.webapp/0.1.0");

    assertEquals(426, response.statusCode());
    assertEquals("hiscores.webapp/0.2.0", response.headers().firstValue("Upgrade").orElse(null));
    JsonObject body = JsonParser.parseString(response.body()).getAsJsonObject();
    assertEquals("error", body.get("status").getAsString());
    assertEquals("upgrade-required", body.get("code").getAsString());
  }

  @Test
  void anOldClientStillReachesTheExemptRoutes() throws Exception {
    start(List.of(), 1000, Map.of("hiscores.webapp", "9.0.0"));

    assertEquals(200, send("GET", "/api/version", "Client-Version", "hiscores.webapp/0.1.0").statusCode());
    assertEquals(200, send("GET", "/api", "Client-Version", "hiscores.webapp/0.1.0").statusCode());
    assertEquals(200, send("GET", "/api/status", "Client-Version", "hiscores.webapp/0.1.0").statusCode());
  }

  @Test
  void theThrottleAnswers429WithRetryAfterAndCorsHeaders() throws Exception {
    start(List.of("https://hiscores.example"), 2, Map.of());

    assertEquals(200, send("GET", "/api/version", "X-Forwarded-For", "198.51.100.7").statusCode());
    assertEquals(200, send("GET", "/api/version", "X-Forwarded-For", "198.51.100.7").statusCode());
    HttpResponse<String> limited = send("GET", "/api/version", "X-Forwarded-For", "198.51.100.7",
        "Origin", "https://hiscores.example");

    assertEquals(429, limited.statusCode());
    assertTrue(Integer.parseInt(limited.headers().firstValue("Retry-After").orElse("0")) > 0);
    assertEquals("https://hiscores.example", limited.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    assertEquals("too-many-requests", JsonParser.parseString(limited.body()).getAsJsonObject().get("code").getAsString());
    assertEquals(200, send("GET", "/api/version", "X-Forwarded-For", "198.51.100.8").statusCode());
  }

  @Test
  void theThrottleAndPoliciesLeaveStaticFilesAlone() throws Exception {
    start(List.of(), 1, Map.of("hiscores.webapp", "9.0.0"));

    assertEquals(200, send("GET", "/", "Client-Version", "hiscores.webapp/0.1.0").statusCode());
    assertEquals(200, send("GET", "/", "Client-Version", "hiscores.webapp/0.1.0").statusCode());
  }
}
