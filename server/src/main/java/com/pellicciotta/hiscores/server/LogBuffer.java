package com.pellicciotta.hiscores.server;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * The recent log entries of the server, held in memory for {@code GET /api/logs}.
 *
 * <p>The buffer has a fixed capacity, and an entry beyond it pushes out the oldest one. It is a {@link Handler}, so
 * {@link #install()} makes it receive everything that the server logs through {@code System.Logger}. It never stores a
 * secret: every text is redacted first, replacing each registered secret and the value of any {@code Bearer} header.</p>
 */
public final class LogBuffer extends Handler {
  private static final Pattern BEARER = Pattern.compile("(?i)(Bearer\\s+)[^\\s,;\"']+");
  private static final String MASK = "***";

  /** How bad a log entry is, from the least to the most severe. */
  public enum Severity {
    /** Detail for developers. */
    DEBUG("debug"),
    /** A normal event. */
    INFO("info"),
    /** Something unexpected that the server handled. */
    WARNING("warning"),
    /** A failure. */
    ERROR("error");

    private final String wire;

    Severity(String wire) {
      this.wire = wire;
    }

    /**
     * Returns the name on the wire.
     *
     * @return the lower-case name
     */
    public String wire() {
      return wire;
    }

    /**
     * Reads a name from the wire.
     *
     * @param text the name
     * @return the severity
     * @throws IllegalArgumentException when the name is not a severity
     */
    public static Severity fromWire(String text) {
      for (Severity severity : values()) {
        if (severity.wire.equals(text)) {
          return severity;
        }
      }
      throw new IllegalArgumentException("Unknown severity: " + text);
    }

    static Severity of(Level level) {
      int value = level.intValue();
      if (value >= Level.SEVERE.intValue()) {
        return ERROR;
      }
      if (value >= Level.WARNING.intValue()) {
        return WARNING;
      }
      return value >= Level.INFO.intValue() ? INFO : DEBUG;
    }
  }

  /**
   * One log entry.
   *
   * @param id the number of the entry, which rises with every entry the buffer receives
   * @param creationTime when the entry was logged
   * @param severity how bad it is
   * @param logger the name of the logger, which is empty for an unnamed one
   * @param message the redacted message
   */
  public record Entry(long id, Instant creationTime, Severity severity, String logger, String message) {
  }

  private final int capacity;
  private final ArrayDeque<Entry> entries = new ArrayDeque<>();
  private final Set<String> secrets = new CopyOnWriteArraySet<>();
  private long lastId;

  /**
   * Creates an empty buffer.
   *
   * @param capacity the most entries it holds
   * @throws IllegalArgumentException when the capacity is below 1
   */
  public LogBuffer(int capacity) {
    if (capacity < 1) {
      throw new IllegalArgumentException("capacity must be positive");
    }
    this.capacity = capacity;
  }

  /**
   * Makes the buffer receive what the server logs, until {@link #uninstall()}.
   */
  public void install() {
    Logger.getLogger("").addHandler(this);
  }

  /** Stops the buffer from receiving what the server logs. */
  public void uninstall() {
    Logger.getLogger("").removeHandler(this);
  }

  /**
   * Registers a value that must never appear in an entry.
   *
   * @param secret the value; blank values are ignored
   */
  public void addSecret(String secret) {
    if (secret != null && !secret.isBlank()) {
      secrets.add(secret);
    }
  }

  /**
   * Adds an entry, pushing out the oldest one when the buffer is full.
   *
   * @param severity how bad it is
   * @param logger the name of the logger
   * @param message the message
   */
  public void add(Severity severity, String logger, String message) {
    String cleanLogger = redact(logger == null ? "" : logger);
    String cleanMessage = redact(message == null ? "" : message);
    synchronized (this) {
      entries.addLast(new Entry(++lastId, Instant.now(), severity, cleanLogger, cleanMessage));
      while (entries.size() > capacity) {
        entries.removeFirst();
      }
    }
  }

  /**
   * Reads entries, filtered and cut like a page.
   *
   * @param fetch the identifier range, the direction, and the limit
   * @param minimum the least severe entries to keep, or {@code null} for all
   * @param text text that the logger or the message must contain, ignoring case, or {@code null} for all
   * @return the entries in the order of the fetch
   */
  public List<Entry> page(Paging.Fetch fetch, Severity minimum, String text) {
    List<Entry> snapshot;
    synchronized (this) {
      snapshot = new ArrayList<>(entries);
    }
    String needle = text == null || text.isEmpty() ? null : text.toLowerCase(Locale.ROOT);
    Comparator<Entry> order = Comparator.comparingLong(Entry::id);
    return snapshot.stream()
        .filter(entry -> fetch.after() == null || entry.id() > fetch.after())
        .filter(entry -> fetch.before() == null || entry.id() < fetch.before())
        .filter(entry -> minimum == null || entry.severity().compareTo(minimum) >= 0)
        .filter(entry -> needle == null || entry.logger().toLowerCase(Locale.ROOT).contains(needle)
            || entry.message().toLowerCase(Locale.ROOT).contains(needle))
        .sorted(fetch.descending() ? order.reversed() : order)
        .limit(fetch.limit())
        .toList();
  }

  @Override
  public void publish(LogRecord record) {
    if (record == null) {
      return;
    }
    StringBuilder message = new StringBuilder(formatMessage(record));
    if (record.getThrown() != null) {
      message.append(": ").append(record.getThrown().getClass().getSimpleName());
      if (record.getThrown().getMessage() != null) {
        message.append(": ").append(record.getThrown().getMessage());
      }
    }
    add(Severity.of(record.getLevel()), record.getLoggerName(), message.toString());
  }

  @Override
  public void flush() {
    // Nothing is buffered outside the entries.
  }

  @Override
  public void close() {
    uninstall();
  }

  private String formatMessage(LogRecord record) {
    try {
      return new java.util.logging.SimpleFormatter().formatMessage(record);
    }
    catch (RuntimeException e) {
      return String.valueOf(record.getMessage());
    }
  }

  private String redact(String text) {
    String clean = text;
    for (String secret : secrets) {
      clean = clean.replace(secret, MASK);
    }
    return BEARER.matcher(clean).replaceAll("$1" + MASK);
  }
}
