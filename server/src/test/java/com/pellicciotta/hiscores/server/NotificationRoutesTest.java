package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.NotificationRepository.Notification;
import com.pellicciotta.hiscores.server.NotificationRepository.Source;
import com.pellicciotta.hiscores.server.NotificationRepository.Type;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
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
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotificationRoutesTest {
  /** The notifications in memory, with the rules of {@link NotificationRepository}. */
  static final class FakeNotificationStore implements NotificationRoutes.Store {
    final List<Notification> rows = new ArrayList<>();
    private final AuthTokenRoutesTest.MutableClock clock;
    private long nextId = 1;

    FakeNotificationStore(AuthTokenRoutesTest.MutableClock clock) {
      this.clock = clock;
    }

    Notification add(User user, Source source, String title, Instant creationTime) {
      Notification notification = new Notification(nextId++, user.id(), Type.INFO, source, title, "Body of " + title,
          "/#/games/2", creationTime, null);
      rows.add(notification);
      return notification;
    }

    @Override
    public List<Notification> list(long userId) {
      return rows.stream().filter(row -> row.userId() == userId)
          .sorted(Comparator.comparing(Notification::creationTime).thenComparingLong(Notification::id).reversed())
          .toList();
    }

    @Override
    public Notification markRead(long userId, long notificationId) {
      for (int i = 0; i < rows.size(); i++) {
        Notification row = rows.get(i);
        if (row.id() == notificationId && row.userId() == userId) {
          Notification read = row.readTime() != null ? row : new Notification(row.id(), row.userId(), row.type(),
              row.source(), row.title(), row.message(), row.actionUrl(), row.creationTime(), clock.instant());
          rows.set(i, read);
          return read;
        }
      }
      throw new NotificationRepository.NotificationNotFoundException(notificationId);
    }

    @Override
    public void discard(long userId, long notificationId) {
      if (!rows.removeIf(row -> row.id() == notificationId && row.userId() == userId)) {
        throw new NotificationRepository.NotificationNotFoundException(notificationId);
      }
    }

    @Override
    public int clearAll(long userId) {
      int before = rows.size();
      rows.removeIf(row -> row.userId() == userId);
      return before - rows.size();
    }
  }

  private RouteFixture fixture;
  private FakeNotificationStore store;
  private User hilde;
  private User otto;
  private Token hildeSession;
  private Token ottoSession;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    store = new FakeNotificationStore(fixture.clock);
    new NotificationRoutes(store).register(fixture.router);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
    ottoSession = fixture.addSession(otto, Duration.ofDays(30));
  }

  private Answer call(String method, String path, Token as) {
    return call(method, path, as, null);
  }

  private Answer call(String method, String path, Token as, String body) {
    return fixture.call(method, path, null, as == null ? Map.of() : RouteFixture.bearer(as), body);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status, answer.body.toString());
    assertEquals(code, answer.json().get("code").getAsString());
  }

  @Test
  void listsOnlyTheNotificationsOfTheCallerNewestFirst() {
    store.add(hilde, Source.SCORE_SUBMITTED, "Older", RouteFixture.START.minusSeconds(60));
    store.add(otto, Source.GAME_REMOVED, "Not yours", RouteFixture.START.minusSeconds(30));
    store.add(hilde, Source.SCORE_REMOVED, "Newer", RouteFixture.START);

    Answer answer = call("GET", "/api/notifications", hildeSession);

    assertEquals(200, answer.status);
    assertEquals(2, answer.array().size());
    assertEquals("Newer", answer.array().get(0).getAsJsonObject().get("title").getAsString());
    assertEquals("Older", answer.array().get(1).getAsJsonObject().get("title").getAsString());
  }

  @Test
  void rendersEveryFieldOfANotification() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score on Snake", RouteFixture.START);

    JsonObject json = call("GET", "/api/notifications", hildeSession).array().get(0).getAsJsonObject();

    assertEquals(stored.id(), json.get("id").getAsLong());
    assertEquals("New score on Snake", json.get("title").getAsString());
    assertEquals("Body of New score on Snake", json.get("message").getAsString());
    assertEquals("info", json.get("type").getAsString());
    assertEquals("score-submitted", json.get("source").getAsString());
    assertEquals("/#/games/2", json.get("action-url").getAsString());
    assertEquals("2026-12-01T10:00:00Z", json.get("creation-time").getAsString());
    assertTrue(json.get("read-time").isJsonNull());
    assertFalse(json.get("read").getAsBoolean());
  }

  @Test
  void rendersANullActionUrlAsNull() {
    store.rows.add(new Notification(50, hilde.id(), Type.WARNING, Source.ACCOUNT_DELETION_REMINDER, "Reminder",
        "Your account awaits deletion.", null, RouteFixture.START, null));

    JsonObject json = call("GET", "/api/notifications", hildeSession).array().get(0).getAsJsonObject();

    assertTrue(json.get("action-url").isJsonNull());
    assertEquals("warning", json.get("type").getAsString());
  }

  @Test
  void listsNothingForACallerWithoutNotifications() {
    store.add(otto, Source.GAME_REMOVED, "Not yours", RouteFixture.START);

    Answer answer = call("GET", "/api/notifications", hildeSession);

    assertEquals(200, answer.status);
    assertEquals(0, answer.array().size());
  }

  @Test
  void marksANotificationAsRead() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score", RouteFixture.START);
    fixture.clock.advance(Duration.ofMinutes(5));

    Answer answer = call("POST", "/api/notifications/" + stored.id() + "/read", hildeSession);

    assertEquals(200, answer.status, answer.body.toString());
    JsonObject json = answer.json();
    assertEquals(stored.id(), json.get("id").getAsLong());
    assertTrue(json.get("read").getAsBoolean());
    assertEquals("2026-12-01T10:05:00Z", json.get("read-time").getAsString());
    assertTrue(call("GET", "/api/notifications", hildeSession).array().get(0).getAsJsonObject().get("read").getAsBoolean());
  }

  @Test
  void markingAReadNotificationAgainKeepsItsReadTime() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score", RouteFixture.START);
    call("POST", "/api/notifications/" + stored.id() + "/read", hildeSession);
    fixture.clock.advance(Duration.ofMinutes(5));

    Answer answer = call("POST", "/api/notifications/" + stored.id() + "/read", hildeSession);

    assertEquals(200, answer.status);
    assertEquals("2026-12-01T10:00:00Z", answer.json().get("read-time").getAsString());
  }

  @Test
  void aForeignOrUnknownNotificationIsNotFoundWhenRead() {
    Notification foreign = store.add(otto, Source.GAME_REMOVED, "Not yours", RouteFixture.START);

    assertError(call("POST", "/api/notifications/" + foreign.id() + "/read", hildeSession), 404, "unknown-notification");
    assertError(call("POST", "/api/notifications/999/read", hildeSession), 404, "unknown-notification");
    assertEquals(null, store.rows.get(0).readTime());
  }

  @Test
  void discardsANotification() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score", RouteFixture.START);
    Notification kept = store.add(hilde, Source.SCORE_REMOVED, "Kept", RouteFixture.START);

    Answer answer = call("DELETE", "/api/notifications/" + stored.id(), hildeSession);

    assertEquals(200, answer.status, answer.body.toString());
    assertEquals("ok", answer.json().get("status").getAsString());
    assertEquals(List.of(kept), store.rows);
  }

  @Test
  void aForeignOrUnknownNotificationIsNotFoundWhenDiscarded() {
    Notification foreign = store.add(otto, Source.GAME_REMOVED, "Not yours", RouteFixture.START);

    assertError(call("DELETE", "/api/notifications/" + foreign.id(), hildeSession), 404, "unknown-notification");
    assertError(call("DELETE", "/api/notifications/999", hildeSession), 404, "unknown-notification");
    assertEquals(1, store.rows.size());
  }

  @Test
  void discardingTwiceIsNotFoundTheSecondTime() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score", RouteFixture.START);

    assertEquals(200, call("DELETE", "/api/notifications/" + stored.id(), hildeSession).status);
    assertError(call("DELETE", "/api/notifications/" + stored.id(), hildeSession), 404, "unknown-notification");
  }

  @Test
  void clearsEveryNotificationOfTheCallerOnly() {
    store.add(hilde, Source.SCORE_SUBMITTED, "One", RouteFixture.START);
    store.add(hilde, Source.SCORE_REMOVED, "Two", RouteFixture.START);
    store.add(otto, Source.GAME_REMOVED, "Not yours", RouteFixture.START);

    Answer answer = call("POST", "/api/notifications/clear-all", hildeSession);

    assertEquals(200, answer.status, answer.body.toString());
    assertEquals("ok", answer.json().get("status").getAsString());
    assertTrue(answer.json().get("message").getAsString().contains("2 notifications"), answer.body.toString());
    assertEquals(1, store.rows.size());
    assertEquals(otto.id(), store.rows.get(0).userId());
  }

  @Test
  void clearingNothingSucceeds() {
    Answer answer = call("POST", "/api/notifications/clear-all", ottoSession);

    assertEquals(200, answer.status);
    assertTrue(answer.json().get("message").getAsString().contains("0 notifications"), answer.body.toString());
  }

  @Test
  void clearingOneNotificationUsesTheSingular() {
    store.add(hilde, Source.SCORE_SUBMITTED, "One", RouteFixture.START);

    Answer answer = call("POST", "/api/notifications/clear-all", hildeSession);

    assertTrue(answer.json().get("message").getAsString().contains("1 notification "), answer.body.toString());
  }

  @Test
  void aNonNumericIdIsABadRequest() {
    assertEquals(400, call("POST", "/api/notifications/abc/read", hildeSession).status);
    assertEquals(400, call("DELETE", "/api/notifications/abc", hildeSession).status);
  }

  @Test
  void everyRouteRequiresASignedInCaller() {
    Notification stored = store.add(hilde, Source.SCORE_SUBMITTED, "New score", RouteFixture.START);

    assertError(call("GET", "/api/notifications", null), 401, "unauthorized");
    assertEquals(401, call("POST", "/api/notifications/" + stored.id() + "/read", null).status);
    assertEquals(401, call("DELETE", "/api/notifications/" + stored.id(), null).status);
    assertEquals(401, call("POST", "/api/notifications/clear-all", null).status);
    assertEquals(1, store.rows.size());
  }

  @Test
  void listsReadsAndDiscardsNotificationsThroughTheRunningServer(@TempDir Path tempDir) throws Exception {
    AuthTokenRoutesTest.MutableClock clock = new AuthTokenRoutesTest.MutableClock(Instant.now());
    AuthTokenRoutesTest.InMemoryStore auth = new AuthTokenRoutesTest.InMemoryStore(clock);
    User nora = auth.createUser(912L, "Nora", "nora@example.com", List.of("owner"), "UTC");
    User zed = auth.createUser(913L, "Zed", "zed@example.com", List.of("owner"), "UTC");
    String session = auth.createSession(nora.id(), clock.instant().plus(Duration.ofDays(30))).secret();
    FakeNotificationStore notifications = new FakeNotificationStore(clock);
    Notification first = notifications.add(nora, Source.SCORE_SUBMITTED, "First", clock.instant().minusSeconds(20));
    notifications.add(nora, Source.SCORE_REMOVED, "Second", clock.instant().minusSeconds(10));
    Notification foreign = notifications.add(zed, Source.GAME_REMOVED, "Not yours", clock.instant());
    int port;
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    ServerConfig config = new ServerConfig(port, "jdbc:mariadb://unused/hiscores", "hiscores", null,
        Files.createDirectories(tempDir.resolve("webapp")), Files.createDirectories(tempDir.resolve("admin")));
    HiscoresServer server = new HiscoresServer(config, () -> DatabaseStatus.UP, new AuthTokenRoutesTest.FakeGateway(),
        auth, notifications, clock);
    server.start();
    try {
      HttpClient http = HttpClient.newHttpClient();
      String base = "http://127.0.0.1:" + port + "/api/notifications";

      assertEquals(401, send(http, "GET", base, null).statusCode());
      HttpResponse<String> listed = send(http, "GET", base, session);
      assertEquals(200, listed.statusCode(), listed.body());
      JsonArray array = JsonParser.parseString(listed.body()).getAsJsonArray();
      assertEquals(2, array.size());
      assertEquals("Second", array.get(0).getAsJsonObject().get("title").getAsString());

      HttpResponse<String> read = send(http, "POST", base + "/" + first.id() + "/read", session);
      assertEquals(200, read.statusCode(), read.body());
      assertTrue(JsonParser.parseString(read.body()).getAsJsonObject().get("read").getAsBoolean());
      assertEquals(404, send(http, "POST", base + "/" + foreign.id() + "/read", session).statusCode());
      assertEquals(404, send(http, "DELETE", base + "/" + foreign.id(), session).statusCode());

      assertEquals(200, send(http, "DELETE", base + "/" + first.id(), session).statusCode());
      assertEquals(1, JsonParser.parseString(send(http, "GET", base, session).body()).getAsJsonArray().size());

      HttpResponse<String> cleared = send(http, "POST", base + "/clear-all", session);
      assertEquals(200, cleared.statusCode(), cleared.body());
      assertEquals(0, JsonParser.parseString(send(http, "GET", base, session).body()).getAsJsonArray().size());
      assertEquals(List.of(foreign), notifications.rows);
    }
    finally {
      server.stop();
    }
  }

  private static HttpResponse<String> send(HttpClient http, String method, String url, String bearer) throws Exception {
    HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).method(method,
        HttpRequest.BodyPublishers.noBody());
    if (bearer != null) {
      builder.header("Authorization", "Bearer " + bearer);
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void anAddScoreTokenIsNotARegisteredCaller() {
    Token share = fixture.addAddScore(1, "Snake");

    assertEquals(401, call("GET", "/api/notifications", share).status);
    assertEquals(401, call("POST", "/api/notifications/clear-all", share).status);
    assertEquals(401, call("POST", "/api/notifications/read", share, "{\"ids\": []}").status);
    assertEquals(401, call("POST", "/api/notifications/discard", share, "{\"ids\": []}").status);
  }

  @Test
  void batchMarkReadMarksOwnNotificationsAndReportsUnknownOrForeign() {
    Notification first = store.add(hilde, Source.SCORE_SUBMITTED, "First", RouteFixture.START);
    Notification second = store.add(hilde, Source.SCORE_REMOVED, "Second", RouteFixture.START);
    Notification foreign = store.add(otto, Source.GAME_REMOVED, "Foreign", RouteFixture.START);
    fixture.clock.advance(Duration.ofMinutes(5));

    String body = "{\"ids\": [" + first.id() + ", " + second.id() + ", " + foreign.id() + ", 999, " + first.id() + "]}";
    Answer answer = call("POST", "/api/notifications/read", hildeSession, body);

    assertEquals(200, answer.status, answer.body.toString());
    JsonArray read = answer.json().getAsJsonArray("read");
    JsonArray failed = answer.json().getAsJsonArray("failed");
    assertEquals(2, read.size());
    assertEquals(first.id(), read.get(0).getAsJsonObject().get("id").getAsLong());
    assertTrue(read.get(0).getAsJsonObject().get("read").getAsBoolean());
    assertEquals("2026-12-01T10:05:00Z", read.get(0).getAsJsonObject().get("read-time").getAsString());
    assertEquals(second.id(), read.get(1).getAsJsonObject().get("id").getAsLong());
    assertEquals(2, failed.size());
    assertEquals(foreign.id(), failed.get(0).getAsJsonObject().get("id").getAsLong());
    assertEquals("unknown-notification", failed.get(0).getAsJsonObject().get("code").getAsString());
    assertEquals(999L, failed.get(1).getAsJsonObject().get("id").getAsLong());
    assertEquals("unknown-notification", failed.get(1).getAsJsonObject().get("code").getAsString());
    assertEquals(null, store.rows.stream().filter(n -> n.id() == foreign.id()).findFirst().orElseThrow().readTime());
  }

  @Test
  void batchDiscardDiscardsOwnNotificationsAndReportsUnknownOrForeign() {
    Notification first = store.add(hilde, Source.SCORE_SUBMITTED, "First", RouteFixture.START);
    Notification kept = store.add(hilde, Source.SCORE_REMOVED, "Kept", RouteFixture.START);
    Notification foreign = store.add(otto, Source.GAME_REMOVED, "Foreign", RouteFixture.START);

    String body = "{\"ids\": [" + first.id() + ", " + foreign.id() + ", 999]}";
    Answer answer = call("POST", "/api/notifications/discard", hildeSession, body);

    assertEquals(200, answer.status, answer.body.toString());
    JsonArray discarded = answer.json().getAsJsonArray("discarded");
    JsonArray failed = answer.json().getAsJsonArray("failed");
    assertEquals(1, discarded.size());
    assertEquals(first.id(), discarded.get(0).getAsLong());
    assertEquals(2, failed.size());
    assertEquals(foreign.id(), failed.get(0).getAsJsonObject().get("id").getAsLong());
    assertEquals("unknown-notification", failed.get(0).getAsJsonObject().get("code").getAsString());
    assertEquals(999L, failed.get(1).getAsJsonObject().get("id").getAsLong());
    assertEquals(List.of(kept, foreign), store.rows);
  }

  @Test
  void batchRoutesValidateCredentialsAndBody() {
    for (String path : List.of("/api/notifications/read", "/api/notifications/discard")) {
      assertError(call("POST", path, null, "{\"ids\": []}"), 401, "unauthorized");
      assertError(call("POST", path, hildeSession, "{}"), 400, "invalid-body");
      assertError(call("POST", path, hildeSession, "{\"ids\": [0]}"), 400, "invalid-body");
      assertError(call("POST", path, hildeSession, "{\"ids\": [\"1\"]}"), 400, "invalid-body");
      assertError(call("POST", path, hildeSession, "{\"ids\": [], \"extra\": true}"), 400, "invalid-body");
      assertEquals(200, call("POST", path, hildeSession, "{\"ids\": []}").status);
    }
  }
}
