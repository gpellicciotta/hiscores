package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.support.http.Cookie;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import com.pellicciotta.support.http.StaticFileHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Serves a static web app: its files, {@code index.html} for extensionless routes, and a real 404 for unknown
 * paths with a file extension, so a service worker never caches the HTML fallback as CSS or JavaScript.
 * Entry files and extensionless routes carry {@code Cache-Control: no-cache}, and the MIME types of {@code ico},
 * {@code woff2}, and {@code webmanifest} files, which the base handler does not know, are set explicitly.
 *
 * <p>The web app at the site root also owns {@value #REVIEW_SESSION_PATH}. A review instance marks its
 * {@code index.html} with {@value #REVIEW_META}; {@code GET} on the path answers the start identifier, and {@code POST}
 * answers it with a new session of the reviewer, so each browser has its own session and its Sign out revokes only
 * that one. Outside a review instance the path answers 404.</p>
 */
public final class WebAppHandler implements HttpRequestHandler {
  /** The path that hands the review session to the web app of a review instance. */
  public static final String REVIEW_SESSION_PATH = "/__review/session";
  /** The tag that tells the web app it runs in a review instance. */
  public static final String REVIEW_META = "<meta name=\"hiscores-review\" content=\"on\">";

  private static final Set<String> NO_CACHE_FILES = Set.of("service-worker.js", "index.html", "manifest.webmanifest");
  private static final String HEAD_TAG = "<head>";

  private final Path baseDir;
  private final String urlPrefix;
  private final StaticFileHandler files;
  private final StaticFileHandler fallback;
  private final Supplier<String> reviewSessions;
  private final String startId = UUID.randomUUID().toString();

  /**
   * Creates the handler.
   *
   * @param baseDir the directory to serve files from
   * @param urlPrefix only serve requests under this prefix, or {@code null} for all requests
   */
  public WebAppHandler(Path baseDir, String urlPrefix) {
    this(baseDir, urlPrefix, null);
  }

  /** The answer when a review instance cannot open a session, such as when its seed session is gone. */
  private static final int SESSION_UNAVAILABLE = 503;

  /**
   * Creates the handler of a web app that may run in a review instance.
   *
   * @param baseDir the directory to serve files from
   * @param urlPrefix only serve requests under this prefix, or {@code null} for all requests; the review session
   *     belongs to the handler without a prefix
   * @param reviewSessions opens a new session of the reviewer and returns its Bearer value, or {@code null} when it
   *     cannot; {@code null} outside a review instance
   */
  public WebAppHandler(Path baseDir, String urlPrefix, Supplier<String> reviewSessions) {
    this.baseDir = baseDir;
    this.urlPrefix = urlPrefix;
    this.reviewSessions = urlPrefix == null ? reviewSessions : null;
    String dir = baseDir.toString();
    this.files = new StaticFileHandler(dir, List.of("index.html"), null, false, urlPrefix);
    this.fallback = new StaticFileHandler(dir, List.of("index.html"), "index.html", false, urlPrefix);
  }

  @Override
  public boolean handle(Request request, Response response) throws Exception {
    String method = request.getMethod();
    String path = request.getRequestURI();
    if (urlPrefix == null && path.equals(REVIEW_SESSION_PATH)) {
      answerReviewSession(request, response);
      return true;
    }
    if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
      return false;
    }
    if (!matchesPrefix(path)) {
      return false;
    }
    String name = path.substring(path.lastIndexOf('/') + 1);
    String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
    if (extension.isEmpty() || NO_CACHE_FILES.contains(name)) {
      response.setHeader("Cache-Control", "no-cache");
    }
    if (reviewSessions != null && servesRootIndex(path, extension)) {
      return writeReviewIndex(request, response);
    }
    Response wrapped = new MimeOverridingResponse(response, mimeTypeOf(extension));
    if (files.handle(request, wrapped)) {
      return true;
    }
    if (!extension.isEmpty()) {
      response.setHeader("Cache-Control", "no-cache");
      response.sendError(404, "Not found");
      return true;
    }
    return fallback.handle(request, wrapped);
  }

  private void answerReviewSession(Request request, Response response) throws IOException {
    response.setHeader("Cache-Control", "no-store");
    String method = request.getMethod();
    boolean read = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
    if (reviewSessions == null || (!read && !"POST".equalsIgnoreCase(method))) {
      response.sendError(reviewSessions == null ? 404 : 405, reviewSessions == null ? "Not found" : "Method not allowed");
      return;
    }
    JsonObject body = new JsonObject();
    body.addProperty("start-id", startId);
    if (!read) {
      String token = reviewSessions.get();
      if (token == null) {
        response.sendError(SESSION_UNAVAILABLE, "The review session is unavailable; run devops review start again");
        return;
      }
      body.addProperty("token", token);
    }
    write(request, response, "application/json; charset=utf-8", body.toString().getBytes(StandardCharsets.UTF_8));
  }

  /** Tells whether a path shows the root {@code index.html}: the root, the file itself, or an unknown route. */
  private boolean servesRootIndex(String path, String extension) {
    if (path.equals("/") || path.equals("/index.html")) {
      return true;
    }
    if (!extension.isEmpty()) {
      return false;
    }
    Path base = baseDir.toAbsolutePath().normalize();
    try {
      Path target = base.resolve(path.substring(1)).normalize();
      return !target.startsWith(base) || !Files.exists(target);
    }
    catch (InvalidPathException e) {
      return true;
    }
  }

  private boolean writeReviewIndex(Request request, Response response) throws IOException {
    Path index = baseDir.resolve("index.html");
    if (!Files.isRegularFile(index)) {
      return false;
    }
    String html = Files.readString(index, StandardCharsets.UTF_8);
    int head = html.indexOf(HEAD_TAG);
    String marked = head < 0 ? REVIEW_META + "\n" + html
        : html.substring(0, head + HEAD_TAG.length()) + "\n    " + REVIEW_META + html.substring(head + HEAD_TAG.length());
    write(request, response, "text/html; charset=utf-8", marked.getBytes(StandardCharsets.UTF_8));
    return true;
  }

  private static void write(Request request, Response response, String contentType, byte[] body) throws IOException {
    response.setStatus(200);
    response.setHeader("Content-Type", contentType);
    response.setContentLength(body.length);
    if (!"HEAD".equalsIgnoreCase(request.getMethod())) {
      response.getOutputStream().write(body);
    }
  }

  private boolean matchesPrefix(String path) {
    return urlPrefix == null || path.equals(urlPrefix) || path.startsWith(urlPrefix + "/");
  }

  private static String mimeTypeOf(String extension) {
    return switch (extension) {
      case "ico" -> "image/x-icon";
      case "woff2" -> "font/woff2";
      case "webmanifest" -> "application/manifest+json";
      default -> null;
    };
  }

  /** Replaces the Content-Type the base handler picks when this handler knows better. */
  private static final class MimeOverridingResponse implements Response {
    private final Response delegate;
    private final String mimeType;

    MimeOverridingResponse(Response delegate, String mimeType) {
      this.delegate = delegate;
      this.mimeType = mimeType;
    }

    @Override
    public void setStatus(int statusCode) {
      delegate.setStatus(statusCode);
    }

    @Override
    public void setHeader(String name, String value) {
      boolean override = mimeType != null && "Content-Type".equalsIgnoreCase(name);
      delegate.setHeader(name, override ? mimeType : value);
    }

    @Override
    public void setContentLength(int contentLength) {
      delegate.setContentLength(contentLength);
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
      return delegate.getOutputStream();
    }

    @Override
    public void addCookie(Cookie cookie) {
      delegate.addCookie(cookie);
    }

    @Override
    public void sendError(int statusCode, String message) throws IOException {
      delegate.sendError(statusCode, message);
    }
  }
}
