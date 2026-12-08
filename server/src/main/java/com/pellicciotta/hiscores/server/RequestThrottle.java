package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.http.Request;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * A per-client-address request limit with fixed one-minute windows: the first request of an address opens a window,
 * and requests beyond the limit inside it are refused until the window ends.
 */
public final class RequestThrottle {
  private static final long WINDOW_MILLIS = 60_000;
  private static final String UNKNOWN_ADDRESS = "unknown";

  private record Window(long start, int count) {
  }

  private final int limit;
  private final LongSupplier clockMillis;
  private final Map<String, Window> windows = new HashMap<>();
  private long lastSweep;

  /**
   * Creates the throttle.
   *
   * @param limitPerMinute the requests an address may make in one window
   * @param clockMillis the current time in milliseconds, from any fixed origin
   */
  public RequestThrottle(int limitPerMinute, LongSupplier clockMillis) {
    this.limit = limitPerMinute;
    this.clockMillis = clockMillis;
    this.lastSweep = clockMillis.getAsLong();
  }

  /**
   * Counts a request.
   *
   * @param address the client address
   * @return {@code 0} when the request may proceed, otherwise the whole seconds until the window ends
   */
  public synchronized long check(String address) {
    long now = clockMillis.getAsLong();
    if (now - lastSweep >= WINDOW_MILLIS) {
      windows.values().removeIf(window -> now - window.start >= WINDOW_MILLIS);
      lastSweep = now;
    }
    Window window = windows.get(address);
    if (window == null || now - window.start >= WINDOW_MILLIS) {
      windows.put(address, new Window(now, 1));
      return 0;
    }
    if (window.count < limit) {
      windows.put(address, new Window(window.start, window.count + 1));
      return 0;
    }
    long remaining = WINDOW_MILLIS - (now - window.start);
    return (remaining + 999) / 1000;
  }

  /**
   * Finds the address a request counts against: the first {@code X-Forwarded-For} entry, set by the proxy in front of
   * the server. The HTTP layer does not expose the socket address, so a request without that header shares one
   * {@code unknown} address with every other such request.
   *
   * @param request the request
   * @return the client address
   */
  public static String clientAddress(Request request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null) {
      String first = forwarded.split(",", 2)[0].trim();
      if (!first.isEmpty()) {
        return first;
      }
    }
    return UNKNOWN_ADDRESS;
  }
}
