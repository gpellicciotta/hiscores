package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Serves the checked-out Admin Console and web app through the real server, as production does. */
class AdminAppServingTest {
  private static final Pattern URL_ATTRIBUTE = Pattern.compile("(?:src|href)=\"([^\"]+)\"");

  private HiscoresServer server;
  private int port;
  private final HttpClient http = HttpClient.newHttpClient();

  @BeforeEach
  void startServer() throws IOException {
    Path root = Path.of(System.getProperty("hiscores.repo.root"));
    try (ServerSocket socket = new ServerSocket(0)) {
      port = socket.getLocalPort();
    }
    ServerConfig config = new ServerConfig(
        port, "jdbc:mariadb://unused/hiscores", "hiscores", null, root.resolve("webapp/src"), root.resolve("admin"));
    server = new HiscoresServer(config, () -> DatabaseStatus.UP);
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop();
  }

  private HttpResponse<String> get(String path) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void servesTheAdminPageWithAndWithoutTheTrailingSlash() throws Exception {
    for (String path : List.of("/admin", "/admin/", "/admin/users", "/admin/users/42")) {
      HttpResponse<String> response = get(path);
      assertEquals(200, response.statusCode(), path);
      assertTrue(response.body().contains("id=\"admin-root\""), path);
    }
  }

  @Test
  void servesEveryFileTheAdminPageLoadsAsTheRightType() throws Exception {
    List<String> urls = new ArrayList<>();
    Matcher matcher = URL_ATTRIBUTE.matcher(get("/admin/").body());
    while (matcher.find()) {
      urls.add(matcher.group(1));
    }
    assertFalse(urls.isEmpty());
    for (String url : urls) {
      assertEquals(200, get(url).statusCode(), url);
    }
    assertTrue(get("/admin/js/main.js").headers().firstValue("Content-Type").orElse("").contains("javascript"));
    assertTrue(get("/admin/css/style.css").headers().firstValue("Content-Type").orElse("").contains("css"));
  }

  @Test
  void servesTheNeutralLookAndTheSharedWebAppModules() throws Exception {
    assertEquals(200, get("/admin/vendor/design/looks/neutral/index.css").statusCode());
    assertEquals(200, get("/admin/vendor/design/looks/neutral/icons.svg").statusCode());
    assertEquals(200, get("/admin/vendor/design/js/admin-console.js").statusCode());
    // The Admin Console imports the sign-in and API modules of the web app from the site root.
    assertEquals(200, get("/js/auth.js").statusCode());
    assertEquals(200, get("/js/api.js").statusCode());
  }

  @Test
  void answersAMissingAdminFileWithA404InsteadOfThePage() throws Exception {
    HttpResponse<String> response = get("/admin/js/missing.js");
    assertEquals(404, response.statusCode());
    assertFalse(response.body().contains("admin-root"));
  }
}
