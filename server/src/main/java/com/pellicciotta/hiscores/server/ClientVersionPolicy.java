package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.Request;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimum client versions: a {@code Client-Version: {{client-name}}/{{client-version}}} header below the minimum of its
 * client name needs an upgrade. A missing or malformed header, or a client without a minimum, always passes.
 *
 * <p>Versions compare by their numeric {@code major.minor.patch}; a label such as {@code -pre} is ignored.</p>
 */
public final class ClientVersionPolicy {
  private static final Pattern VERSION = Pattern.compile("(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?(?:[-+].*)?");
  private static final Set<String> EXEMPT_PATHS = Set.of("/api", "/api/status", "/api/version", "/api/changelog");

  private final Map<String, String> minimums;

  /**
   * Creates the policy.
   *
   * @param minimums the minimum version per client name, such as {@code hiscores.webapp} to {@code 0.2.0}
   */
  public ClientVersionPolicy(Map<String, String> minimums) {
    this.minimums = Map.copyOf(minimums);
  }

  /**
   * Checks the {@code Client-Version} of a request.
   *
   * @param request the request
   * @return the {@code Upgrade} header value {@code {{client-name}}/{{minimum-version}}} when the client is below its
   *     minimum, or {@code null} when the request passes; {@code GET /api}, {@code /api/status}, {@code /api/version},
   *     and {@code /api/changelog} always pass
   */
  public String requiredUpgrade(Request request) {
    if (minimums.isEmpty() || isExempt(request)) {
      return null;
    }
    String header = request.getHeader("Client-Version");
    if (header == null) {
      return null;
    }
    int slash = header.indexOf('/');
    if (slash <= 0) {
      return null;
    }
    String name = header.substring(0, slash).trim();
    String minimum = minimums.get(name);
    int[] actual = parseVersion(header.substring(slash + 1).trim());
    if (minimum == null || actual == null) {
      return null;
    }
    return compare(actual, parseVersion(minimum)) < 0 ? name + "/" + minimum : null;
  }

  /**
   * Parses a version.
   *
   * @param text a version such as {@code 0.2.0} or {@code 0.1.0-pre}
   * @return the major, minor, and patch numbers, or {@code null} when the text is not a version
   */
  static int[] parseVersion(String text) {
    Matcher matcher = VERSION.matcher(text);
    if (!matcher.matches()) {
      return null;
    }
    try {
      int[] parts = new int[3];
      for (int index = 0; index < parts.length; index++) {
        String group = matcher.group(index + 1);
        parts[index] = group == null ? 0 : Integer.parseInt(group);
      }
      return parts;
    }
    catch (NumberFormatException e) {
      return null;
    }
  }

  private static int compare(int[] left, int[] right) {
    for (int index = 0; index < left.length; index++) {
      if (left[index] != right[index]) {
        return Integer.compare(left[index], right[index]);
      }
    }
    return 0;
  }

  private static boolean isExempt(Request request) {
    return "GET".equalsIgnoreCase(request.getMethod()) && EXEMPT_PATHS.contains(request.getRequestURI());
  }
}
