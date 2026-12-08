package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.app.Version;

/**
 * The versions of the database schema, oldest first.
 *
 * <p>Every entry matches a {@code -- <X.Y>} tagged block in {@code sql/mysql/upgrade-db.sql}. {@link SchemaManager}
 * matches each name against those tags to decide which statements an upgrade runs, and
 * {@code VersionsSqlTagCoverageTest} fails when the entries and the tags drift apart.</p>
 */
public final class Versions {
  /** The baseline: every schema change before the first release is folded into it. */
  public static final Version V0_1 = new Version("0.1",
      "Initial schema with users, tokens, games, scores, and notifications");

  private Versions() {
  }

  /**
   * Lists the schema versions that this build can upgrade through.
   *
   * @return the versions, oldest first
   */
  public static Version[] getSupportedVersions() {
    return new Version[] {V0_1};
  }

  /**
   * Returns the schema version that this build expects.
   *
   * @return the newest supported version
   */
  public static Version getCodebaseVersion() {
    Version[] versions = getSupportedVersions();
    return versions[versions.length - 1];
  }
}
