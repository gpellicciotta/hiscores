package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import java.util.List;
import java.util.Locale;

/**
 * Cross-origin rules of the API: a request from a listed origin gets that origin echoed in
 * {@code Access-Control-Allow-Origin}, every API answer carries {@code Vary: Origin}, and a preflight {@code OPTIONS}
 * request answers {@code 204 No Content} without credentials.
 */
public final class CorsPolicy {
  private static final String METHODS = "GET, POST, PUT, DELETE, OPTIONS";
  private static final String REQUEST_HEADERS = "Authorization, Content-Type, If-Match, Client-Version, X-Add-Score-Token";
  private static final String EXPOSED_HEADERS = "ETag, Upgrade, Retry-After";
  private static final String PREFLIGHT_MAX_AGE_SECONDS = "600";

  private final List<String> allowedOrigins;

  /**
   * Creates the policy.
   *
   * @param allowedOrigins the origins allowed to call the API from a browser, such as {@code https://hiscores.example}
   */
  public CorsPolicy(List<String> allowedOrigins) {
    this.allowedOrigins = List.copyOf(allowedOrigins);
  }

  /**
   * Adds {@code Vary: Origin} and, for a listed origin, the headers that let the browser read the answer.
   *
   * @param request the request
   * @param response the response
   */
  public void applyHeaders(Request request, Response response) {
    response.setHeader("Vary", "Origin");
    if (allowedOrigin(request) != null) {
      response.setHeader("Access-Control-Allow-Origin", allowedOrigin(request));
      response.setHeader("Access-Control-Expose-Headers", EXPOSED_HEADERS);
    }
  }

  /**
   * Tells whether a request is a preflight, which every {@code OPTIONS} request under the API is treated as.
   *
   * @param request the request
   * @return {@code true} for an {@code OPTIONS} request
   */
  public boolean isPreflight(Request request) {
    return "OPTIONS".equals(request.getMethod().toUpperCase(Locale.ROOT));
  }

  /**
   * Answers a preflight with {@code 204}; a listed origin also gets the allowed methods and headers.
   *
   * @param request the preflight request
   * @param response the response
   */
  public void answerPreflight(Request request, Response response) {
    if (allowedOrigin(request) != null) {
      response.setHeader("Access-Control-Allow-Methods", METHODS);
      response.setHeader("Access-Control-Allow-Headers", REQUEST_HEADERS);
      response.setHeader("Access-Control-Max-Age", PREFLIGHT_MAX_AGE_SECONDS);
    }
    response.setStatus(204);
  }

  private String allowedOrigin(Request request) {
    String origin = request.getHeader("Origin");
    return origin != null && allowedOrigins.contains(origin) ? origin : null;
  }
}
