package com.pellicciotta.hiscores.server;

/** Checks whether the database answers. */
@FunctionalInterface
public interface DatabaseProbe {
  /**
   * Runs the check.
   *
   * @return {@link DatabaseStatus#UP} when the database answers, else {@link DatabaseStatus#DOWN}
   */
  DatabaseStatus check();
}
