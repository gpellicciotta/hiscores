package com.pellicciotta.hiscores.server;

import java.time.Instant;

/**
 * One leaderboard entry.
 *
 * @param id the score identifier
 * @param gameId the game the score belongs to
 * @param playerId the authenticated submitter, or {@code null} for an anonymous score
 * @param playerName the displayed player name
 * @param score the numeric score value
 * @param achievementTime when the score was achieved, with millisecond precision
 * @param creationTime when the server recorded the score, with millisecond precision
 */
public record ScoreEntry(long id, long gameId, Long playerId, String playerName, long score, Instant achievementTime,
    Instant creationTime) {
}
