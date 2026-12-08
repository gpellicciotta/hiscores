package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.RouteFixture.Answer;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TokenAdminRoutesTest {
  private RouteFixture fixture;
  private User admin;
  private User hilde;
  private Token adminSession;
  private Token hildeSession;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30)); // token 1
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30)); // token 2
  }

  private Answer delete(String path, Token as) {
    return fixture.call("DELETE", path, null, as == null ? Map.of() : RouteFixture.bearer(as), null);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status);
    assertEquals(code, answer.json().get("code").getAsString());
  }

  private static JsonObject element(JsonArray tokens, long id) {
    for (int index = 0; index < tokens.size(); index++) {
      JsonObject token = tokens.get(index).getAsJsonObject();
      if (token.get("id").getAsLong() == id) {
        return token;
      }
    }
    throw new AssertionError("token " + id + " is not listed");
  }

  private static List<Long> ids(JsonArray tokens) {
    List<Long> ids = new ArrayList<>();
    tokens.forEach(token -> ids.add(token.getAsJsonObject().get("id").getAsLong()));
    return ids;
  }

  // --- list ---

  @Test
  void listNeedsASessionAndTheAdminRole() {
    assertError(fixture.get("/api/tokens", null, null), 401, "unauthorized");
    assertError(fixture.get("/api/tokens", null, hildeSession), 403, "forbidden");
  }

  @Test
  void listShowsSessionAndAddScoreTokensNewestFirstWithoutPasscodes() {
    fixture.addOneTimeCode(hilde); // token 3
    Token addScore = fixture.addAddScore(7, "Snake"); // token 4

    Answer answer = fixture.get("/api/tokens", null, adminSession);

    assertEquals(200, answer.status);
    assertEquals(List.of(addScore.id(), hildeSession.id(), adminSession.id()), ids(answer.array()));
  }

  @Test
  void aSessionTokenCarriesItsUserAndNoGame() {
    JsonObject token = element(fixture.get("/api/tokens", null, adminSession).array(), hildeSession.id());

    assertEquals("session", token.get("type").getAsString());
    assertEquals(hilde.id(), token.get("user-id").getAsLong());
    assertEquals("hilde@example.com", token.get("user-email").getAsString());
    assertEquals("Hilde Jansen", token.get("user-name").getAsString());
    assertTrue(token.get("game-id").isJsonNull());
    assertTrue(token.get("game-name").isJsonNull());
    assertEquals("2026-12-01T10:00:00Z", token.get("creation-time").getAsString());
    assertEquals("2026-12-01T10:00:00Z", token.get("last-activity-time").getAsString());
    assertEquals("2026-12-31T10:00:00Z", token.get("expiry-time").getAsString());
    assertFalse(token.get("expired").getAsBoolean());
  }

  @Test
  void anAddScoreTokenCarriesItsGameAndNoUser() {
    Token addScore = fixture.addAddScore(7, "Snake");

    JsonObject token = element(fixture.get("/api/tokens", null, adminSession).array(), addScore.id());

    assertEquals("add-score", token.get("type").getAsString());
    assertEquals(7, token.get("game-id").getAsLong());
    assertEquals("Snake", token.get("game-name").getAsString());
    assertTrue(token.get("user-id").isJsonNull());
    assertTrue(token.get("user-email").isJsonNull());
    assertTrue(token.get("user-name").isJsonNull());
    assertTrue(token.get("expiry-time").isJsonNull());
    assertFalse(token.get("expired").getAsBoolean());
  }

  @Test
  void noElementCarriesASecretOrAPasscode() {
    fixture.addOneTimeCode(hilde);
    fixture.addAddScore(7, "Snake");

    String body = fixture.get("/api/tokens", null, adminSession).body.toString();

    assertFalse(body.contains("secret"));
    assertFalse(body.contains("bearer-token"));
    assertFalse(body.contains("code"));
    assertFalse(body.contains(adminSession.secret()));
    assertFalse(body.contains(hildeSession.secret()));
  }

  @Test
  void currentMarksOnlyTheTokenOfTheRequest() {
    JsonArray tokens = fixture.get("/api/tokens", null, adminSession).array();

    assertTrue(element(tokens, adminSession.id()).get("current").getAsBoolean());
    assertFalse(element(tokens, hildeSession.id()).get("current").getAsBoolean());
  }

  @Test
  void expiredTokensAreListedAsExpired() {
    Token old = fixture.addSession(hilde, Duration.ofHours(1));
    fixture.clock.advance(Duration.ofHours(2));

    JsonArray tokens = fixture.get("/api/tokens", null, adminSession).array();

    JsonObject expired = element(tokens, old.id());
    assertTrue(expired.get("expired").getAsBoolean());
    assertEquals("2026-12-01T11:00:00Z", expired.get("expiry-time").getAsString());
    assertFalse(element(tokens, adminSession.id()).get("expired").getAsBoolean());
  }

  @Test
  void listPagesNewestFirstWithBookmarks() {
    for (int index = 0; index < 4; index++) {
      fixture.addSession(hilde, Duration.ofDays(30)); // tokens 3..6
    }

    JsonObject first = fixture.get("/api/tokens", "page=first&page-size=4", adminSession).json();
    assertEquals(List.of(6L, 5L, 4L, 3L), ids(first.getAsJsonArray("elements")));
    assertTrue(first.get("start-bookmark").isJsonNull());
    assertFalse(first.get("end-bookmark").isJsonNull());

    String next = "page=next&page-size=4&page-bookmark=" + first.get("end-bookmark").getAsString();
    JsonObject second = fixture.get("/api/tokens", next, adminSession).json();
    assertEquals(List.of(2L, 1L), ids(second.getAsJsonArray("elements")));
    assertTrue(second.get("end-bookmark").isJsonNull());
    assertFalse(second.get("start-bookmark").isJsonNull());

    String prev = "page=prev&page-size=4&page-bookmark=" + second.get("start-bookmark").getAsString();
    assertEquals(List.of(6L, 5L, 4L, 3L), ids(fixture.get("/api/tokens", prev, adminSession).json()
        .getAsJsonArray("elements")));

    JsonObject last = fixture.get("/api/tokens", "page=last&page-size=4", adminSession).json();
    assertEquals(List.of(4L, 3L, 2L, 1L), ids(last.getAsJsonArray("elements")));
    assertFalse(last.get("start-bookmark").isJsonNull());
    assertTrue(last.get("end-bookmark").isJsonNull());
  }

  @Test
  void pageSizeAboveTwoHundredIsRejected() {
    assertError(fixture.get("/api/tokens", "page=first&page-size=201", adminSession), 400, "invalid-parameter");
  }

  // --- revoke ---

  @Test
  void revokeNeedsTheAdminRole() {
    assertError(delete("/api/tokens/" + hildeSession.id(), null), 401, "unauthorized");
    assertError(delete("/api/tokens/" + adminSession.id(), hildeSession), 403, "forbidden");
    assertEquals(2, fixture.tokens.size());
  }

  @Test
  void revokeRemovesAnyTokenAndAnswersAResult() {
    Token addScore = fixture.addAddScore(7, "Snake");

    Answer session = delete("/api/tokens/" + hildeSession.id(), adminSession);
    Answer shared = delete("/api/tokens/" + addScore.id(), adminSession);

    assertEquals(200, session.status);
    assertEquals("ok", session.json().get("status").getAsString());
    assertEquals("Token #" + hildeSession.id() + " has been revoked", session.json().get("message").getAsString());
    assertEquals(200, shared.status);
    assertEquals(List.of(adminSession.id()), fixture.tokens.stream().map(Token::id).toList());
    assertEquals(401, fixture.get("/api/users/me", null, hildeSession).status);
  }

  @Test
  void revokeOfAnExpiredTokenWorks() {
    Token old = fixture.addSession(hilde, Duration.ofHours(1));
    fixture.clock.advance(Duration.ofHours(2));

    assertEquals(200, delete("/api/tokens/" + old.id(), adminSession).status);
  }

  @Test
  void anAdminWhoRevokesTheirOwnSessionIsSignedOutByTheNextRequest() {
    assertEquals(200, delete("/api/tokens/" + adminSession.id(), adminSession).status);

    assertError(fixture.get("/api/tokens", null, adminSession), 401, "unauthorized");
  }

  @Test
  void revokeOfAnUnknownTokenOrAPasscodeIsNotFound() {
    Token passcode = fixture.addOneTimeCode(hilde);

    assertError(delete("/api/tokens/999", adminSession), 404, "unknown-token");
    assertError(delete("/api/tokens/" + passcode.id(), adminSession), 404, "unknown-token");
    assertTrue(fixture.tokens.contains(passcode));
  }

  @Test
  void revokeWithAMalformedIdentifierIsRejected() {
    assertError(delete("/api/tokens/abc", adminSession), 400, "invalid-identifier");
  }
}
