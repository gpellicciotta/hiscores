package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.Cookie;
import com.pellicciotta.support.http.HttpRequestHandler;
import com.pellicciotta.support.http.Request;
import com.pellicciotta.support.http.Response;
import com.pellicciotta.support.http.StaticFileHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Serves a static web app: its files, {@code index.html} for extensionless routes, and a real 404 for unknown
 * paths with a file extension, so a service worker never caches the HTML fallback as CSS or JavaScript.
 * Entry files and extensionless routes carry {@code Cache-Control: no-cache}, and the MIME types of {@code ico},
 * {@code woff2}, and {@code webmanifest} files, which the base handler does not know, are set explicitly.
 */
public final class WebAppHandler implements HttpRequestHandler {
  private static final Set<String> NO_CACHE_FILES = Set.of("service-worker.js", "index.html", "manifest.webmanifest");

  private final String urlPrefix;
  private final StaticFileHandler files;
  private final StaticFileHandler fallback;

  /**
   * Creates the handler.
   *
   * @param baseDir the directory to serve files from
   * @param urlPrefix only serve requests under this prefix, or {@code null} for all requests
   */
  public WebAppHandler(Path baseDir, String urlPrefix) {
    this.urlPrefix = urlPrefix;
    String dir = baseDir.toString();
    this.files = new StaticFileHandler(dir, List.of("index.html"), null, false, urlPrefix);
    this.fallback = new StaticFileHandler(dir, List.of("index.html"), "index.html", false, urlPrefix);
  }

  @Override
  public boolean handle(Request request, Response response) throws Exception {
    String method = request.getMethod();
    if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
      return false;
    }
    String path = request.getRequestURI();
    if (!matchesPrefix(path)) {
      return false;
    }
    String name = path.substring(path.lastIndexOf('/') + 1);
    String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
    if (extension.isEmpty() || NO_CACHE_FILES.contains(name)) {
      response.setHeader("Cache-Control", "no-cache");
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
