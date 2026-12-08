package com.pellicciotta.hiscores.server;

/** The reachability of the database, as reported by {@code GET /api/status}. */
public enum DatabaseStatus {
  /** A connection was made and a query ran. */
  UP("up"),
  /** The connection or query failed. */
  DOWN("down");

  private final String wireName;

  DatabaseStatus(String wireName) {
    this.wireName = wireName;
  }

  /**
   * Returns the lower-case name used in JSON payloads.
   *
   * @return {@code up} or {@code down}
   */
  public String wireName() {
    return wireName;
  }
}
