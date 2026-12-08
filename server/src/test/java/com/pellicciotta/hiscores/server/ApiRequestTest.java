package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApiRequestTest {
  private static ApiRequest apiRequest(String query, String body, Map<String, String> pathParameters) {
    return new ApiRequest(ApiRouterTest.request("POST", "/api/games/12", query, body), pathParameters);
  }

  private static ApiException failure(Runnable action) {
    return assertThrows(ApiException.class, action::run);
  }

  @Test
  void parsesAPositiveIntegerIdentifier() {
    ApiRequest request = apiRequest(null, null, Map.of("game-id", "12"));

    assertEquals(12L, request.identifier("game-id"));
  }

  @Test
  void rejectsMalformedIdentifiersWithInvalidIdentifier() {
    for (String value : new String[] {"0", "-3", "abc", "1.5", "+4", " 7", "007x", "99999999999999999999", ""}) {
      ApiRequest request = apiRequest(null, null, Map.of("game-id", value));

      ApiException error = failure(() -> request.identifier("game-id"));

      assertEquals(400, error.status(), value);
      assertEquals("invalid-identifier", error.code(), value);
    }
  }

  @Test
  void readsAndDecodesQueryParameters() {
    ApiRequest request = apiRequest("name=Space%20Invaders&limit=25&empty=&flag", null, Map.of());

    assertEquals("Space Invaders", request.queryParameter("name"));
    assertEquals("25", request.queryParameter("limit"));
    assertEquals("", request.queryParameter("empty"));
    assertEquals("", request.queryParameter("flag"));
    assertNull(request.queryParameter("missing"));
  }

  @Test
  void usesTheFirstValueOfARepeatedQueryParameter() {
    assertEquals("a", apiRequest("x=a&x=b", null, Map.of()).queryParameter("x"));
  }

  @Test
  void readsAQueryParameterWhenThereIsNoQueryString() {
    assertNull(apiRequest(null, null, Map.of()).queryParameter("x"));
  }

  @Test
  void readsABoundedIntegerQueryParameter() {
    assertEquals(50, apiRequest(null, null, Map.of()).intQueryParameter("page-size", 50, 1, 200));
    assertEquals(200, apiRequest("page-size=200", null, Map.of()).intQueryParameter("page-size", 50, 1, 200));
  }

  @Test
  void rejectsAnOutOfRangeOrNonNumericIntegerQueryParameterWithInvalidParameter() {
    for (String query : new String[] {"page-size=201", "page-size=0", "page-size=abc", "page-size="}) {
      ApiRequest request = apiRequest(query, null, Map.of());

      ApiException error = failure(() -> request.intQueryParameter("page-size", 50, 1, 200));

      assertEquals(400, error.status(), query);
      assertEquals("invalid-parameter", error.code(), query);
    }
  }

  @Test
  void parsesAJsonObjectBody() {
    JsonObject body = apiRequest(null, "{\"name\": \"Tetris\", \"score-count\": 10}", Map.of()).jsonBody();

    assertEquals("Tetris", body.get("name").getAsString());
    assertEquals(10, body.get("score-count").getAsInt());
  }

  @Test
  void rejectsAMissingMalformedOrNonObjectBodyWithInvalidBody() {
    String[] bodies = {null, "", "   ", "{", "{\"a\": }", "{a: 1}", "[1, 2]", "\"text\"", "42", "{} {}", "{\"a\": 1} x"};
    for (String body : bodies) {
      ApiRequest request = apiRequest(null, body, Map.of());

      ApiException error = failure(request::jsonBody);

      assertEquals(400, error.status(), String.valueOf(body));
      assertEquals("invalid-body", error.code(), String.valueOf(body));
    }
  }

  @Test
  void anOptionalBodyMayBeMissingOrBlank() {
    for (String body : new String[] {null, "", "  \n"}) {
      assertTrue(apiRequest(null, body, Map.of()).optionalJsonBody().isEmpty(), String.valueOf(body));
    }
    assertEquals(1, apiRequest(null, "{\"a\": 1}", Map.of()).optionalJsonBody().get("a").getAsInt());
  }

  @Test
  void anOptionalBodyThatIsPresentMustBeAJsonObject() {
    for (String body : new String[] {"{", "[1]", "42", "{} {}"}) {
      ApiException error = failure(apiRequest(null, body, Map.of())::optionalJsonBody);

      assertEquals("invalid-body", error.code(), body);
    }
  }

  @Test
  void exposesPathParametersAndTheMethod() {
    ApiRequest request = apiRequest(null, null, Map.of("game-id", "12"));

    assertEquals("12", request.pathParameter("game-id"));
    assertEquals("POST", request.method());
    assertEquals("/api/games/12", request.path());
  }
}
