package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

class UserRoutesTest {
  private RouteFixture fixture;
  private User admin;
  private User hilde;
  private User otto;
  private Token adminSession;
  private Token hildeSession;

  @BeforeEach
  void setUp() {
    fixture = new RouteFixture();
    admin = fixture.addUser("Ada Admin", "ada@example.com", true);
    hilde = fixture.addUser("Hilde Jansen", "hilde@example.com", false);
    otto = fixture.addUser("Otto", "otto@example.com", false);
    adminSession = fixture.addSession(admin, Duration.ofDays(30));
    hildeSession = fixture.addSession(hilde, Duration.ofDays(30));
  }

  private Answer put(String path, Token as, String body) {
    return fixture.call("PUT", path, null, as == null ? Map.of() : RouteFixture.bearer(as), body);
  }

  private Answer delete(String path, Token as) {
    return fixture.call("DELETE", path, null, as == null ? Map.of() : RouteFixture.bearer(as), null);
  }

  private void assertError(Answer answer, int status, String code) {
    assertEquals(status, answer.status);
    JsonObject body = answer.json();
    assertEquals("error", body.get("status").getAsString());
    assertEquals(code, body.get("code").getAsString());
  }

  // --- list ---

  @Test
  void listNeedsASessionAndTheAdminRole() {
    assertError(fixture.get("/api/users", null, null), 401, "unauthorized");
    assertError(fixture.get("/api/users", null, hildeSession), 403, "forbidden");
  }

  @Test
  void listReturnsEveryAccountByIdIncludingMarkedOnesWithTheUserAccountShape() {
    fixture.markForDeletion(otto.id(), RouteFixture.START);

    Answer answer = fixture.get("/api/users", null, adminSession);

    assertEquals(200, answer.status);
    JsonArray users = answer.array();
    assertEquals(3, users.size());
    assertEquals(List.of(1L, 2L, 3L), List.of(users.get(0).getAsJsonObject().get("id").getAsLong(),
        users.get(1).getAsJsonObject().get("id").getAsLong(), users.get(2).getAsJsonObject().get("id").getAsLong()));
    JsonObject first = users.get(0).getAsJsonObject();
    assertEquals("Ada Admin", first.get("name").getAsString());
    assertEquals("ada@example.com", first.get("email").getAsString());
    assertEquals("[\"owner\",\"admin\"]", first.get("realms").toString());
    assertEquals("UTC", first.get("timezone").getAsString());
    assertEquals("2026-12-01T10:00:00Z", first.get("creation-time").getAsString());
    assertEquals("2026-12-01T10:00:00Z", first.get("last-activity-time").getAsString());
    assertTrue(first.get("deletion-time").isJsonNull());
    assertTrue(first.has("auth-user-id"));
    assertEquals("2026-12-01T10:00:00Z", users.get(2).getAsJsonObject().get("deletion-time").getAsString());
  }

  // --- paging ---

  private void addUsers(int count) {
    for (int index = 0; index < count; index++) {
      fixture.addUser("Extra " + index, "extra" + index + "@example.com", false);
    }
  }

  private static List<Long> ids(JsonObject page) {
    List<Long> ids = new ArrayList<>();
    page.getAsJsonArray("elements").forEach(element -> ids.add(element.getAsJsonObject().get("id").getAsLong()));
    return ids;
  }

  private Answer page(String query) {
    return fixture.get("/api/users", query, adminSession);
  }

  @Test
  void firstPageHasNoStartBookmarkAndAnEndBookmarkWhenMoreFollow() {
    addUsers(4); // 7 users

    JsonObject page = page("page=first&page-size=3").json();

    assertEquals(List.of(1L, 2L, 3L), ids(page));
    assertEquals(3, page.get("page-size").getAsInt());
    assertTrue(page.get("start-bookmark").isJsonNull());
    assertFalse(page.get("end-bookmark").isJsonNull());
  }

  @Test
  void nextAndPrevWalkTheListWithOpaqueBookmarks() {
    addUsers(4); // 7 users
    JsonObject first = page("page=first&page-size=3").json();

    JsonObject second = page("page=next&page-size=3&page-bookmark=" + first.get("end-bookmark").getAsString()).json();
    assertEquals(List.of(4L, 5L, 6L), ids(second));
    assertFalse(second.get("start-bookmark").isJsonNull());
    assertFalse(second.get("end-bookmark").isJsonNull());

    JsonObject third = page("page=next&page-size=3&page-bookmark=" + second.get("end-bookmark").getAsString()).json();
    assertEquals(List.of(7L), ids(third));
    assertTrue(third.get("end-bookmark").isJsonNull());

    JsonObject back = page("page=prev&page-size=3&page-bookmark=" + third.get("start-bookmark").getAsString()).json();
    assertEquals(List.of(4L, 5L, 6L), ids(back));
    assertFalse(back.get("start-bookmark").isJsonNull());

    JsonObject backToFirst = page("page=prev&page-size=3&page-bookmark=" + back.get("start-bookmark").getAsString()).json();
    assertEquals(List.of(1L, 2L, 3L), ids(backToFirst));
    assertTrue(backToFirst.get("start-bookmark").isJsonNull());
  }

  @Test
  void lastPageHoldsTheFinalElementsAndNoEndBookmark() {
    addUsers(4); // 7 users

    JsonObject page = page("page=last&page-size=3").json();

    assertEquals(List.of(5L, 6L, 7L), ids(page));
    assertTrue(page.get("end-bookmark").isJsonNull());
    assertFalse(page.get("start-bookmark").isJsonNull());
  }

  @Test
  void aSingleShortPageHasNoBookmarks() {
    JsonObject page = page("page=first").json();

    assertEquals(List.of(1L, 2L, 3L), ids(page));
    assertEquals(50, page.get("page-size").getAsInt());
    assertTrue(page.get("start-bookmark").isJsonNull());
    assertTrue(page.get("end-bookmark").isJsonNull());
  }

  @Test
  void pageSizeAboveTwoHundredOrBelowOneIsRejected() {
    assertEquals(200, page("page=first&page-size=200").status);
    assertError(page("page=first&page-size=201"), 400, "invalid-parameter");
    assertError(page("page=first&page-size=0"), 400, "invalid-parameter");
    assertError(page("page-size=201"), 400, "invalid-parameter");
    assertError(page("page=first&page-size=many"), 400, "invalid-parameter");
  }

  @Test
  void unknownPageValueAndMissingOrMalformedBookmarkAreRejected() {
    assertError(page("page=middle"), 400, "invalid-parameter");
    assertError(page("page=next"), 400, "invalid-parameter");
    assertError(page("page=prev"), 400, "invalid-parameter");
    assertError(page("page=next&page-bookmark=not-a-bookmark"), 400, "invalid-parameter");
  }

  // --- get ---

  @Test
  void getReturnsTheOwnAccountThroughMeAndThroughTheIdentifier() {
    Answer byMe = fixture.get("/api/users/me", null, hildeSession);
    Answer byId = fixture.get("/api/users/" + hilde.id(), null, hildeSession);

    assertEquals(200, byMe.status);
    assertEquals("hilde@example.com", byMe.json().get("email").getAsString());
    assertEquals(byMe.json(), byId.json());
  }

  @Test
  void getOfAnotherAccountNeedsTheAdminRole() {
    assertError(fixture.get("/api/users/" + otto.id(), null, hildeSession), 403, "forbidden");
    assertEquals(200, fixture.get("/api/users/" + otto.id(), null, adminSession).status);
  }

  @Test
  void getWithoutSessionIsUnauthorizedAlsoForMe() {
    assertError(fixture.get("/api/users/" + hilde.id(), null, null), 401, "unauthorized");
    assertError(fixture.get("/api/users/me", null, null), 401, "unauthorized");
  }

  @Test
  void getOfAnUnknownAccountIsNotFoundForAnAdminAndForbiddenForOthers() {
    assertError(fixture.get("/api/users/999", null, adminSession), 404, "unknown-user");
    assertError(fixture.get("/api/users/999", null, hildeSession), 403, "forbidden");
  }

  @Test
  void getWithAMalformedIdentifierIsRejected() {
    assertError(fixture.get("/api/users/abc", null, adminSession), 400, "invalid-identifier");
    assertError(fixture.get("/api/users/0", null, adminSession), 400, "invalid-identifier");
  }

  // --- update ---

  @Test
  void updateChangesOnlyTheGivenFields() {
    Answer answer = put("/api/users/me", hildeSession, "{\"name\": \"Hilde J.\", \"timezone\": \"Europe/Brussels\"}");

    assertEquals(200, answer.status);
    JsonObject body = answer.json();
    assertEquals("Hilde J.", body.get("name").getAsString());
    assertEquals("Europe/Brussels", body.get("timezone").getAsString());
    assertEquals("hilde@example.com", body.get("email").getAsString());
    assertEquals("Hilde J.", fixture.user(hilde.id()).name());
  }

  @Test
  void updateChangesTheEmailAddress() {
    Answer answer = put("/api/users/" + hilde.id(), hildeSession, "{\"email\": \"hilde.j@example.com\"}");

    assertEquals(200, answer.status);
    assertEquals("hilde.j@example.com", fixture.user(hilde.id()).email());
  }

  @Test
  void adminUpdatesAnotherAccountButAUserCannot() {
    assertEquals(200, put("/api/users/" + otto.id(), adminSession, "{\"name\": \"Otto B.\"}").status);
    assertEquals("Otto B.", fixture.user(otto.id()).name());
    assertError(put("/api/users/" + otto.id(), hildeSession, "{\"name\": \"Hacked\"}"), 403, "forbidden");
    assertError(put("/api/users/" + otto.id(), null, "{\"name\": \"Hacked\"}"), 401, "unauthorized");
    assertEquals("Otto B.", fixture.user(otto.id()).name());
  }

  @Test
  void updateRejectsInvalidFieldsAndBodies() {
    String longName = "x".repeat(251);
    for (String body : List.of("{\"name\": \"\"}", "{\"name\": \"" + longName + "\"}", "{\"name\": 5}",
        "{\"email\": \"\"}", "{\"email\": \"no-at-sign\"}", "{\"timezone\": \"Mars/Olympus\"}", "{\"timezone\": \"+01:00\"}",
        "{}", "{\"nickname\": \"Hil\"}", "[]", "not json", "{\"name\": \"Hilde\", \"delete\": true}",
        "{\"delete\": false}", "{\"delete\": true, \"undo-delete\": true}", "{\"delete\": \"yes\"}",
        "{\"delete\": true, \"reason\": 5}", "{\"reason\": \"only a reason\"}")) {
      assertError(put("/api/users/me", hildeSession, body), 400, "invalid-body");
    }
    assertEquals("Hilde Jansen", fixture.user(hilde.id()).name());
    assertEquals("UTC", fixture.user(hilde.id()).timezone());
  }

  @Test
  void updateWithATakenEmailAddressIsAConflict() {
    assertError(put("/api/users/me", hildeSession, "{\"email\": \"otto@example.com\"}"), 409, "duplicate-email");
    assertEquals("hilde@example.com", fixture.user(hilde.id()).email());
  }

  @Test
  void updateOfAnUnknownAccountIsNotFoundForAnAdmin() {
    assertError(put("/api/users/999", adminSession, "{\"name\": \"Nobody\"}"), 404, "unknown-user");
  }

  // --- mark for deletion and undo ---

  @Test
  void deleteMarksTheAccountAndRevokesItsOtherSessions() {
    Token second = fixture.addSession(hilde, Duration.ofDays(30));
    Token ottoSession = fixture.addSession(otto, Duration.ofDays(30));

    Answer answer = put("/api/users/me", hildeSession, "{\"delete\": true, \"reason\": \"Requested by the user\"}");

    assertEquals(200, answer.status);
    assertEquals("2026-12-01T10:00:00Z", answer.json().get("deletion-time").getAsString());
    assertNotNull(fixture.user(hilde.id()).deletionTime());
    assertEquals(List.of(hildeSession.id()), fixture.sessionsOf(hilde).stream().map(Token::id).toList());
    assertTrue(fixture.tokens.stream().noneMatch(token -> token.id() == second.id()));
    assertTrue(fixture.tokens.stream().anyMatch(token -> token.id() == ottoSession.id()));
  }

  @Test
  void anAdminMarksAnotherAccountAndEndsAllItsSessions() {
    assertEquals(200, put("/api/users/" + hilde.id(), adminSession, "{\"delete\": true}").status);

    assertNotNull(fixture.user(hilde.id()).deletionTime());
    assertTrue(fixture.sessionsOf(hilde).isEmpty());
    assertEquals(401, fixture.get("/api/users/me", null, hildeSession).status);
  }

  @Test
  void anAdminCannotMarkTheirOwnAccount() {
    Answer answer = put("/api/users/me", adminSession, "{\"delete\": true}");

    assertError(answer, 409, "own-admin-account");
    assertNull(fixture.user(admin.id()).deletionTime());
  }

  @Test
  void aRepeatedDeleteIsAConflict() {
    put("/api/users/me", hildeSession, "{\"delete\": true}");

    assertError(put("/api/users/" + hilde.id(), adminSession, "{\"delete\": true}"), 409, "already-marked");
  }

  @Test
  void undoDeleteClearsTheMark() {
    put("/api/users/" + otto.id(), adminSession, "{\"delete\": true}");
    Token ottoSession = fixture.addSession(otto, Duration.ofDays(30));

    Answer answer = put("/api/users/me", ottoSession, "{\"undo-delete\": true, \"reason\": \"Deletion was a mistake\"}");

    assertEquals(200, answer.status);
    assertTrue(answer.json().get("deletion-time").isJsonNull());
    assertNull(fixture.user(otto.id()).deletionTime());
  }

  @Test
  void undoDeleteOfAnUnmarkedAccountIsAConflict() {
    assertError(put("/api/users/me", hildeSession, "{\"undo-delete\": true}"), 409, "not-marked");
  }

  // --- permanent delete ---

  @Test
  void permanentDeleteNeedsTheAdminRole() {
    assertError(delete("/api/users/" + otto.id(), null), 401, "unauthorized");
    assertError(delete("/api/users/" + otto.id(), hildeSession), 403, "forbidden");
    assertEquals(3, fixture.users.size());
  }

  @Test
  void permanentDeleteRemovesTheAccountAndAnswersAResult() {
    Answer answer = delete("/api/users/" + otto.id(), adminSession);

    assertEquals(200, answer.status);
    assertEquals("ok", answer.json().get("status").getAsString());
    assertEquals("User #" + otto.id() + " has been deleted", answer.json().get("message").getAsString());
    assertEquals(List.of(otto.id()), fixture.permanentlyDeleted);
    assertTrue(fixture.users.stream().noneMatch(user -> user.id() == otto.id()));
  }

  @Test
  void permanentDeleteWorksOnAMarkedAccount() {
    put("/api/users/" + otto.id(), adminSession, "{\"delete\": true}");

    assertEquals(200, delete("/api/users/" + otto.id(), adminSession).status);
  }

  @Test
  void anAdminCannotPermanentlyDeleteTheirOwnAccount() {
    assertError(delete("/api/users/me", adminSession), 409, "own-admin-account");
    assertError(delete("/api/users/" + admin.id(), adminSession), 409, "own-admin-account");
    assertTrue(fixture.permanentlyDeleted.isEmpty());
  }

  @Test
  void permanentDeleteOfAnUnknownAccountIsNotFound() {
    assertError(delete("/api/users/999", adminSession), 404, "unknown-user");
  }

  @Test
  void routesAreListedWithTheirRealms() {
    JsonArray routes = fixture.router.describe();

    String listed = routes.toString();
    assertTrue(listed.contains("\"/api/users\""));
    assertTrue(listed.contains("\"/api/users/{{user-id}}\""));
  }
}
