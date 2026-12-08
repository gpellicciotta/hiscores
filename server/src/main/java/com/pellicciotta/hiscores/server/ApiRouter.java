package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Matches a method and a path against the registered routes and calls the handler of the match.
 *
 * <p>A pattern is a path under {@code /api}; a segment written {@code {{name}}} matches any one non-empty segment and
 * is read with {@link ApiRequest#pathParameter(String)}. A path without a route answers {@code 404 not-found}, and a
 * path whose routes use other methods answers {@code 405 method-not-allowed} with an {@code Allow} header, both as
 * JSON error bodies. Every failure of a handler is written as an error body too. With an {@link Authenticator}, each
 * matched request is authenticated first, and its route reads the caller with {@link ApiRequest#caller()}.
 */
public final class ApiRouter {
  private static final System.Logger LOG = System.getLogger(ApiRouter.class.getName());
  private static final String API_PREFIX = "/api";
  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-z][a-z0-9-]*)}}");

  /** The code of one route. */
  @FunctionalInterface
  public interface Route {
    /**
     * Handles a request that matched the route.
     *
     * @param request the request with its placeholder values
     * @param response where to write the answer, usually with {@link ApiRouter#writeJson}
     * @throws Exception any failure; an {@link ApiException} answers its own status, anything else answers 500
     */
    void handle(ApiRequest request, Response response) throws Exception;
  }

  private record Entry(String method, String uriPattern, String description, List<String> realms, List<String> segments,
      int literalCount, Route route) {
  }

  private final List<Entry> entries = new ArrayList<>();
  private final Authenticator authenticator;

  /** Creates a router that treats every caller as anonymous. */
  public ApiRouter() {
    this(null);
  }

  /**
   * Creates a router that identifies the caller of each request that matches a route.
   *
   * @param authenticator turns the credentials of a request into a {@link Caller}; a request with invalid
   *     credentials answers {@code 401 unauthorized} without calling the route
   */
  public ApiRouter(Authenticator authenticator) {
    this.authenticator = authenticator;
  }

  /**
   * Registers a route.
   *
   * @param method the HTTP method, in any case
   * @param uriPattern the path under {@code /api}, with {@code {{name}}} placeholder segments
   * @param description one sentence that tells what the route does
   * @param realms the realms of an account that may call it, or empty when it is public
   * @param route the code
   * @throws IllegalArgumentException when the pattern is malformed or the method and pattern are already registered
   */
  public synchronized void register(String method, String uriPattern, String description, List<String> realms,
      Route route) {
    String upperMethod = method.toUpperCase(Locale.ROOT);
    List<String> segments = parsePattern(uriPattern);
    for (Entry entry : entries) {
      if (entry.method.equals(upperMethod) && entry.uriPattern.equals(uriPattern)) {
        throw new IllegalArgumentException("Route already registered: " + upperMethod + " " + uriPattern);
      }
    }
    int literalCount = (int) segments.stream().filter(segment -> !PLACEHOLDER.matcher(segment).matches()).count();
    entries.add(new Entry(upperMethod, uriPattern, description, List.copyOf(realms), segments, literalCount, route));
  }

  /**
   * Describes every registered route for {@code GET /api}.
   *
   * @return objects with {@code method}, {@code uri-pattern}, {@code description}, and {@code realms}, sorted by
   *     {@code uri-pattern} and then by method
   */
  public synchronized JsonArray describe() {
    List<Entry> sorted = new ArrayList<>(entries);
    sorted.sort(Comparator.comparing(Entry::uriPattern).thenComparing(Entry::method));
    JsonArray routes = new JsonArray();
    for (Entry entry : sorted) {
      JsonObject route = new JsonObject();
      route.addProperty("method", entry.method);
      route.addProperty("uri-pattern", entry.uriPattern);
      route.addProperty("description", entry.description);
      JsonArray realms = new JsonArray();
      entry.realms.forEach(realms::add);
      route.add("realms", realms);
      routes.add(route);
    }
    return routes;
  }

  /**
   * Answers a request when its path is {@code /api} or below it.
   *
   * @param request the request
   * @param response the response
   * @return {@code false} when the path is outside the API, so another handler may answer; otherwise {@code true}
   */
  public boolean dispatch(Request request, Response response) {
    String path = request.getRequestURI();
    if (!path.equals(API_PREFIX) && !path.startsWith(API_PREFIX + "/")) {
      return false;
    }
    try {
      route(request, response, path);
    }
    catch (ApiException e) {
      writeError(response, e);
    }
    catch (Exception e) {
      LOG.log(System.Logger.Level.ERROR, "Unexpected failure of " + request.getMethod() + " " + path, e);
      writeError(response, new ApiException(500, "internal-error", "The server failed to handle the request"));
    }
    return true;
  }

  private void route(Request request, Response response, String path) throws Exception {
    String[] segments = path.split("/", -1);
    String method = request.getMethod().toUpperCase(Locale.ROOT);
    Entry best = null;
    Map<String, String> bestParameters = null;
    TreeSet<String> allowed = new TreeSet<>();
    List<Entry> snapshot;
    synchronized (this) {
      snapshot = List.copyOf(entries);
    }
    for (Entry entry : snapshot) {
      Map<String, String> parameters = match(entry, segments);
      if (parameters == null) {
        continue;
      }
      allowed.add(entry.method);
      if (entry.method.equals(method) && (best == null || entry.literalCount > best.literalCount)) {
        best = entry;
        bestParameters = parameters;
      }
    }
    if (best != null) {
      Caller caller = authenticator == null ? Caller.ANONYMOUS : authenticator.authenticate(request);
      best.route.handle(new ApiRequest(request, bestParameters, caller), response);
    }
    else if (allowed.isEmpty()) {
      throw new ApiException(404, "not-found", "No such API route");
    }
    else {
      response.setHeader("Allow", String.join(", ", allowed));
      throw new ApiException(405, "method-not-allowed", "Use " + String.join(" or ", allowed) + " on this route");
    }
  }

  private static Map<String, String> match(Entry entry, String[] pathSegments) {
    if (entry.segments.size() != pathSegments.length - 1) {
      return null;
    }
    Map<String, String> parameters = new HashMap<>();
    for (int index = 0; index < entry.segments.size(); index++) {
      String expected = entry.segments.get(index);
      String actual = pathSegments[index + 1];
      Matcher placeholder = PLACEHOLDER.matcher(expected);
      if (placeholder.matches()) {
        if (actual.isEmpty()) {
          return null;
        }
        parameters.put(placeholder.group(1), actual);
      }
      else if (!expected.equals(actual)) {
        return null;
      }
    }
    return parameters;
  }

  private static List<String> parsePattern(String uriPattern) {
    if (!uriPattern.equals(API_PREFIX) && !uriPattern.startsWith(API_PREFIX + "/")) {
      throw new IllegalArgumentException("Pattern must start with " + API_PREFIX + ": " + uriPattern);
    }
    List<String> segments = new ArrayList<>();
    for (String segment : uriPattern.substring(1).split("/", -1)) {
      boolean placeholder = PLACEHOLDER.matcher(segment).matches();
      if (segment.isEmpty() || !placeholder && (segment.contains("{") || segment.contains("}"))) {
        throw new IllegalArgumentException("Malformed pattern segment '" + segment + "' in " + uriPattern);
      }
      segments.add(segment);
    }
    return segments;
  }

  /**
   * Writes a JSON body with the content type and no-store caching of every API answer.
   *
   * @param response the response
   * @param status the HTTP status
   * @param body the JSON body
   */
  public static void writeJson(Response response, int status, JsonElement body) {
    byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
    try {
      response.setStatus(status);
      response.setHeader("Content-Type", "application/json; charset=utf-8");
      response.setHeader("Cache-Control", "no-store");
      response.setContentLength(bytes.length);
      response.getOutputStream().write(bytes);
    }
    catch (IOException e) {
      LOG.log(System.Logger.Level.DEBUG, "The client went away before the response was written", e);
    }
  }

  /**
   * Formats a point in time as the wire format of every timestamp: UTC ISO-8601 with a {@code Z} suffix and second
   * precision.
   *
   * @param time the time, or {@code null}
   * @return the text, or JSON {@code null} when there is no time
   */
  public static JsonElement timestamp(Instant time) {
    return time == null ? JsonNull.INSTANCE : new JsonPrimitive(time.truncatedTo(ChronoUnit.SECONDS).toString());
  }

  /**
   * Builds the {@code Result} object of a route that changes something and has nothing else to return.
   *
   * @param message what happened, such as {@code Token #91 has been revoked}
   * @return {@code {"status": "ok", "message": ...}}
   */
  public static JsonObject result(String message) {
    JsonObject body = new JsonObject();
    body.addProperty("status", "ok");
    body.addProperty("message", message);
    return body;
  }

  /**
   * Writes the error body {@code {"status": "error", "code": ..., "message": ..., "details": ...}}.
   *
   * @param response the response
   * @param error the failure to report
   */
  public static void writeError(Response response, ApiException error) {
    JsonObject body = new JsonObject();
    body.addProperty("status", "error");
    body.addProperty("code", error.code());
    body.addProperty("message", error.getMessage());
    JsonElement details = error.details() == null ? JsonNull.INSTANCE : new JsonPrimitive(error.details());
    body.add("details", details);
    writeJson(response, error.status(), body);
  }
}
