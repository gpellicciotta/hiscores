package com.pellicciotta.hiscores.server;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;
import com.pellicciotta.support.http.Request;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** A request that matched a route: its path placeholders, query parameters, and JSON body, with strict parsing. */
public final class ApiRequest {
  private static final Gson GSON = new Gson();

  private final Request request;
  private final Map<String, String> pathParameters;
  private final Caller caller;
  private Map<String, String> queryParameters;

  /**
   * Wraps a request.
   *
   * @param request the underlying HTTP request
   * @param pathParameters the values of the {@code {{placeholder}}} segments of the matched route, by name
   */
  public ApiRequest(Request request, Map<String, String> pathParameters) {
    this(request, pathParameters, Caller.ANONYMOUS);
  }

  /**
   * Wraps a request of an identified caller.
   *
   * @param request the underlying HTTP request
   * @param pathParameters the values of the {@code {{placeholder}}} segments of the matched route, by name
   * @param caller who sends the request
   */
  public ApiRequest(Request request, Map<String, String> pathParameters, Caller caller) {
    this.request = request;
    this.pathParameters = Map.copyOf(pathParameters);
    this.caller = caller;
  }

  /** Returns who sends the request; {@link Caller#ANONYMOUS} when it carries no credentials. */
  public Caller caller() {
    return caller;
  }

  /** Returns the HTTP method as sent, such as {@code GET}. */
  public String method() {
    return request.getMethod();
  }

  /** Returns the value of a request header, or {@code null} when the request does not send it. */
  public String header(String name) {
    return request.getHeader(name);
  }

  /** Returns the request path without the query string. */
  public String path() {
    return request.getRequestURI();
  }

  /** Returns the raw value of a placeholder segment, or {@code null} when the route has no such placeholder. */
  public String pathParameter(String name) {
    return pathParameters.get(name);
  }

  /**
   * Returns a placeholder segment as an identifier.
   *
   * @param name the placeholder name, such as {@code game-id}
   * @return the identifier, a positive integer
   * @throws ApiException {@code 400 invalid-identifier} when the segment is not a positive integer
   */
  public long identifier(String name) {
    String value = pathParameters.get(name);
    if (value != null && isDigits(value)) {
      try {
        long identifier = Long.parseLong(value);
        if (identifier > 0) {
          return identifier;
        }
      }
      catch (NumberFormatException ignored) {
        // Falls through to the error: the value exceeds the range of an identifier.
      }
    }
    throw new ApiException(400, "invalid-identifier", "'" + name + "' must be a positive integer");
  }

  /**
   * Returns a user placeholder segment as a user identifier; {@code me} stands for the signed-in caller.
   *
   * @param name the placeholder name, such as {@code user-id}
   * @return the user identifier
   * @throws ApiException {@code 401 unauthorized} when the segment is {@code me} and the caller has no session, or
   *     {@code 400 invalid-identifier} when it is neither {@code me} nor a positive integer
   */
  public long userId(String name) {
    if ("me".equals(pathParameters.get(name))) {
      Authenticator.requireRegistered(caller);
      return caller.userId();
    }
    return identifier(name);
  }

  /**
   * Returns the decoded value of a query parameter; the first value wins when it is repeated.
   *
   * @param name the parameter name
   * @return the value, an empty string for a parameter without a value, or {@code null} when it is absent
   */
  public String queryParameter(String name) {
    if (queryParameters == null) {
      queryParameters = parseQuery(request.getQueryString());
    }
    return queryParameters.get(name);
  }

  /**
   * Returns a query parameter as a bounded integer.
   *
   * @param name the parameter name
   * @param defaultValue the value when the parameter is absent
   * @param min the smallest accepted value
   * @param max the largest accepted value
   * @return the value or the default
   * @throws ApiException {@code 400 invalid-parameter} when the value is not an integer within the bounds
   */
  public int intQueryParameter(String name, int defaultValue, int min, int max) {
    String value = queryParameter(name);
    if (value == null) {
      return defaultValue;
    }
    try {
      int number = Integer.parseInt(value);
      if (number >= min && number <= max) {
        return number;
      }
    }
    catch (NumberFormatException ignored) {
      // Falls through to the error below.
    }
    throw new ApiException(400, "invalid-parameter",
        "'" + name + "' must be an integer from " + min + " to " + max);
  }

  /**
   * Parses the request body as a JSON object.
   *
   * @return the object
   * @throws ApiException {@code 400 invalid-body} when the body is missing, malformed, or not a single JSON object
   */
  public JsonObject jsonBody() {
    try {
      return parseObject(new InputStreamReader(request.getInputStream(), StandardCharsets.UTF_8));
    }
    catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Parses the request body as a JSON object, where a missing or blank body stands for an empty object.
   *
   * @return the object
   * @throws ApiException {@code 400 invalid-body} when the body is malformed or not a single JSON object
   */
  public JsonObject optionalJsonBody() {
    try {
      String text = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      return text.isBlank() ? new JsonObject() : parseObject(new StringReader(text));
    }
    catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static JsonObject parseObject(Reader source) throws IOException {
    try (JsonReader reader = new JsonReader(source)) {
      JsonElement element = GSON.getAdapter(JsonElement.class).read(reader);
      if (reader.peek() != JsonToken.END_DOCUMENT) {
        throw invalidBody("The body must hold a single JSON object");
      }
      if (element == null || !element.isJsonObject()) {
        throw invalidBody("The body must be a JSON object");
      }
      return element.getAsJsonObject();
    }
    catch (JsonParseException | IllegalStateException | EOFException | MalformedJsonException e) {
      throw invalidBody("The body is not valid JSON");
    }
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static boolean isDigits(String value) {
    if (value.isEmpty()) {
      return false;
    }
    for (int index = 0; index < value.length(); index++) {
      char character = value.charAt(index);
      if (character < '0' || character > '9') {
        return false;
      }
    }
    return true;
  }

  private static Map<String, String> parseQuery(String query) {
    Map<String, String> parameters = new LinkedHashMap<>();
    if (query == null || query.isEmpty()) {
      return parameters;
    }
    for (String pair : query.split("&")) {
      if (pair.isEmpty()) {
        continue;
      }
      int separator = pair.indexOf('=');
      String name = decode(separator < 0 ? pair : pair.substring(0, separator));
      String value = separator < 0 ? "" : decode(pair.substring(separator + 1));
      parameters.putIfAbsent(name, value);
    }
    return parameters;
  }

  private static String decode(String text) {
    try {
      return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }
    catch (IllegalArgumentException e) {
      throw new ApiException(400, "invalid-parameter", "The query string holds a malformed escape");
    }
  }
}
