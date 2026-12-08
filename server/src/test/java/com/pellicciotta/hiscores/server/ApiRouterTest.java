package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApiRouterTest {
  /** Collects what a handler wrote, so tests can assert on status, headers, and body. */
  static final class RecordedResponse {
    int status = 200;
    final Map<String, String> headers = new HashMap<>();
    final ByteArrayOutputStream body = new ByteArrayOutputStream();

    JsonObject json() {
      return JsonParser.parseString(body.toString(StandardCharsets.UTF_8)).getAsJsonObject();
    }
  }

  static Request request(String method, String uri, String query, String body) {
    return (Request) Proxy.newProxyInstance(Request.class.getClassLoader(), new Class<?>[] {Request.class},
        (proxy, call, args) -> switch (call.getName()) {
          case "getMethod" -> method;
          case "getRequestURI" -> uri;
          case "getQueryString" -> query;
          case "getInputStream" -> (InputStream) new ByteArrayInputStream(
              body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8));
          default -> throw new UnsupportedOperationException(call.getName());
        });
  }

  static Response response(RecordedResponse recorded) {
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

  private static RecordedResponse dispatch(ApiRouter router, String method, String uri) throws Exception {
    RecordedResponse recorded = new RecordedResponse();
    boolean handled = router.dispatch(request(method, uri, null, null), response(recorded));
    assertTrue(handled, "a path under /api is always handled");
    return recorded;
  }

  private static ApiRouter router(List<String> calls) {
    ApiRouter router = new ApiRouter();
    router.register("GET", "/api/games", "List games", List.of(),
        (request, response) -> calls.add("list-games"));
    router.register("POST", "/api/games", "Create a game", List.of("owner"),
        (request, response) -> calls.add("create-game"));
    router.register("GET", "/api/games/{{game-id}}", "Get one game", List.of(),
        (request, response) -> calls.add("get-game:" + request.pathParameter("game-id")));
    router.register("GET", "/api/games/{{game-id}}/scores/{{score-id}}", "Get one score", List.of(),
        (request, response) -> calls.add(
            "get-score:" + request.pathParameter("game-id") + "/" + request.pathParameter("score-id")));
    return router;
  }

  @Test
  void callsTheHandlerOfTheMatchingMethodAndPath() throws Exception {
    List<String> calls = new ArrayList<>();
    ApiRouter router = router(calls);

    dispatch(router, "GET", "/api/games");
    dispatch(router, "POST", "/api/games");

    assertEquals(List.of("list-games", "create-game"), calls);
  }

  @Test
  void extractsPlaceholderSegments() throws Exception {
    List<String> calls = new ArrayList<>();
    ApiRouter router = router(calls);

    dispatch(router, "GET", "/api/games/12");
    dispatch(router, "GET", "/api/games/12/scores/7");

    assertEquals(List.of("get-game:12", "get-score:12/7"), calls);
  }

  @Test
  void doesNotMatchAPlaceholderAgainstAnEmptyOrNestedSegment() throws Exception {
    ApiRouter router = router(new ArrayList<>());

    assertEquals(404, dispatch(router, "GET", "/api/games/").status);
    assertEquals(404, dispatch(router, "GET", "/api/games/12/scores").status);
    assertEquals(404, dispatch(router, "GET", "/api/games/12/scores/7/extra").status);
  }

  @Test
  void methodNamesAreCaseInsensitive() throws Exception {
    List<String> calls = new ArrayList<>();
    ApiRouter router = router(calls);

    dispatch(router, "get", "/api/games");

    assertEquals(List.of("list-games"), calls);
  }

  @Test
  void answersAnUnknownPathWithJsonNotFound() throws Exception {
    RecordedResponse recorded = dispatch(router(new ArrayList<>()), "GET", "/api/nope");

    assertEquals(404, recorded.status);
    assertEquals("application/json; charset=utf-8", recorded.headers.get("Content-Type"));
    JsonObject body = recorded.json();
    assertEquals("error", body.get("status").getAsString());
    assertEquals("not-found", body.get("code").getAsString());
    assertTrue(body.has("message"));
    assertTrue(body.get("details").isJsonNull());
  }

  @Test
  void answersAWrongMethodWithJsonMethodNotAllowedAndAnAllowHeader() throws Exception {
    RecordedResponse recorded = dispatch(router(new ArrayList<>()), "DELETE", "/api/games");

    assertEquals(405, recorded.status);
    assertEquals("method-not-allowed", recorded.json().get("code").getAsString());
    assertEquals("GET, POST", recorded.headers.get("Allow"));
  }

  @Test
  void ignoresPathsOutsideTheApi() throws Exception {
    ApiRouter router = router(new ArrayList<>());

    assertFalse(router.dispatch(request("GET", "/games", null, null), response(new RecordedResponse())));
    assertFalse(router.dispatch(request("GET", "/apiary", null, null), response(new RecordedResponse())));
  }

  @Test
  void writesAnApiExceptionAsTheErrorBody() throws Exception {
    ApiRouter router = new ApiRouter();
    router.register("GET", "/api/boom", "Fails", List.of(), (request, response) -> {
      throw new ApiException(403, "forbidden", "You need the admin realm", "realm: admin");
    });

    RecordedResponse recorded = dispatch(router, "GET", "/api/boom");

    assertEquals(403, recorded.status);
    JsonObject body = recorded.json();
    assertEquals("error", body.get("status").getAsString());
    assertEquals("forbidden", body.get("code").getAsString());
    assertEquals("You need the admin realm", body.get("message").getAsString());
    assertEquals("realm: admin", body.get("details").getAsString());
  }

  @Test
  void answersAnUnexpectedExceptionWithAnInternalErrorThatHidesTheCause() throws Exception {
    ApiRouter router = new ApiRouter();
    router.register("GET", "/api/boom", "Fails", List.of(), (request, response) -> {
      throw new IllegalStateException("secret jdbc:mariadb://host");
    });

    RecordedResponse recorded = dispatch(router, "GET", "/api/boom");

    assertEquals(500, recorded.status);
    assertEquals("internal-error", recorded.json().get("code").getAsString());
    assertFalse(recorded.body.toString(StandardCharsets.UTF_8).contains("secret"));
  }

  @Test
  void describesTheRoutesSortedByUriPatternThenMethod() {
    ApiRouter router = new ApiRouter();
    router.register("POST", "/api/games", "Create a game", List.of("owner"), (request, response) -> { });
    router.register("GET", "/api/games/{{game-id}}", "Get one game", List.of(), (request, response) -> { });
    router.register("GET", "/api", "Describe the API", List.of(), (request, response) -> { });
    router.register("GET", "/api/games", "List games", List.of(), (request, response) -> { });

    JsonArray routes = router.describe();

    assertEquals(4, routes.size());
    List<String> order = new ArrayList<>();
    for (int index = 0; index < routes.size(); index++) {
      JsonObject route = routes.get(index).getAsJsonObject();
      order.add(route.get("method").getAsString() + " " + route.get("uri-pattern").getAsString());
    }
    assertEquals(List.of("GET /api", "GET /api/games", "POST /api/games", "GET /api/games/{{game-id}}"), order);
    JsonObject create = routes.get(2).getAsJsonObject();
    assertEquals("Create a game", create.get("description").getAsString());
    assertEquals("owner", create.getAsJsonArray("realms").get(0).getAsString());
    assertEquals(0, routes.get(1).getAsJsonObject().getAsJsonArray("realms").size());
  }

  @Test
  void rejectsADuplicateRegistration() {
    ApiRouter router = new ApiRouter();
    router.register("GET", "/api/games", "List games", List.of(), (request, response) -> { });

    assertThrows(IllegalArgumentException.class,
        () -> router.register("get", "/api/games", "List games again", List.of(), (request, response) -> { }));
  }

  @Test
  void rejectsAPatternOutsideTheApiOrWithAnUnnamedPlaceholder() {
    ApiRouter router = new ApiRouter();

    assertThrows(IllegalArgumentException.class,
        () -> router.register("GET", "/games", "Outside", List.of(), (request, response) -> { }));
    assertThrows(IllegalArgumentException.class,
        () -> router.register("GET", "/api/games/{{}}", "Unnamed", List.of(), (request, response) -> { }));
  }

  @Test
  void leavesTheDetailsOfAnApiExceptionOptional() {
    ApiException exception = new ApiException(400, "invalid-body", "Bad body");

    assertNull(exception.details());
    assertEquals(400, exception.status());
    assertEquals("invalid-body", exception.code());
  }
}
