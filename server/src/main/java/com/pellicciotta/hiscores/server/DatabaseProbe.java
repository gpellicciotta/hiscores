package com.pellicciotta.hiscores.server;

import java.util.Optional;

/** Checks whether the database answers. */
@FunctionalInterface
public interface DatabaseProbe {
  /**
   * Runs the check.
   *
   * @return {@link DatabaseStatus#UP} when the database answers, else {@link DatabaseStatus#DOWN}
   */
  DatabaseStatus check();

  /**
   * Returns the schema version that the last {@link #check()} found active in the database.
   *
   * @return the version, or empty when the database was down, has no schema, or marks no single version as active
   */
  default Optional<String> activeVersion() {
    return Optional.empty();
  }
}
