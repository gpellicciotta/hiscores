package com.pellicciotta.hiscores.server;

/**
 * The outcome of submitting a score.
 *
 * @param stored {@code true} when the score ranks within the game's cutoff and was persisted
 * @param rank the 1-based rank the score takes, or would take when it was not stored
 * @param scoreId the identifier of the stored score, or {@code null} when it was not stored
 */
public record AddScoreResult(boolean stored, int rank, Long scoreId) {
}
