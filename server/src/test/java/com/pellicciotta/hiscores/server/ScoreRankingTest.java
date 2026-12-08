package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScoreRankingTest {
  private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

  private static ScoreEntry entry(long id, long score, long achievedSeconds, long createdSeconds) {
    return new ScoreEntry(id, 1L, null, "p" + id, score, T0.plusSeconds(achievedSeconds), T0.plusSeconds(createdSeconds));
  }

  @Test
  void higherScoreRanksFirst() {
    List<ScoreEntry> scores = new ArrayList<>(List.of(entry(1, 10, 0, 0), entry(2, 30, 0, 0), entry(3, 20, 0, 0)));
    scores.sort(ScoreRanking.ORDER);
    assertEquals(List.of(2L, 3L, 1L), scores.stream().map(ScoreEntry::id).toList());
  }

  @Test
  void equalScoresRankOldestAchievementFirst() {
    List<ScoreEntry> scores = new ArrayList<>(List.of(entry(1, 10, 50, 0), entry(2, 10, 5, 0), entry(3, 10, 20, 0)));
    scores.sort(ScoreRanking.ORDER);
    assertEquals(List.of(2L, 3L, 1L), scores.stream().map(ScoreEntry::id).toList());
  }

  @Test
  void equalScoreAndAchievementRankOldestCreationFirst() {
    List<ScoreEntry> scores = new ArrayList<>(List.of(entry(1, 10, 5, 90), entry(2, 10, 5, 10), entry(3, 10, 5, 40)));
    scores.sort(ScoreRanking.ORDER);
    assertEquals(List.of(2L, 3L, 1L), scores.stream().map(ScoreEntry::id).toList());
  }

  @Test
  void fullTiesRankLowestIdFirst() {
    List<ScoreEntry> scores = new ArrayList<>(List.of(entry(3, 10, 5, 5), entry(1, 10, 5, 5), entry(2, 10, 5, 5)));
    scores.sort(ScoreRanking.ORDER);
    assertEquals(List.of(1L, 2L, 3L), scores.stream().map(ScoreEntry::id).toList());
  }

  @Test
  void rankOfCountsEntriesThatSortBeforeTheCandidate() {
    List<ScoreEntry> ranked = List.of(entry(1, 30, 0, 0), entry(2, 20, 0, 0), entry(3, 10, 0, 0));
    assertEquals(1, ScoreRanking.rankOf(ranked, entry(9, 31, 0, 0)));
    assertEquals(2, ScoreRanking.rankOf(ranked, entry(9, 25, 0, 0)));
    assertEquals(4, ScoreRanking.rankOf(ranked, entry(9, 5, 0, 0)));
  }

  @Test
  void rankOfBreaksScoreTiesByAchievementThenCreationTime() {
    List<ScoreEntry> ranked = List.of(entry(1, 20, 10, 0), entry(2, 20, 30, 0));
    assertEquals(1, ScoreRanking.rankOf(ranked, entry(9, 20, 5, 99)));
    assertEquals(2, ScoreRanking.rankOf(ranked, entry(9, 20, 20, 99)));
    assertEquals(3, ScoreRanking.rankOf(ranked, entry(9, 20, 30, 99)));
  }

  @Test
  void rankOfIsOneForAnEmptyBoard() {
    assertEquals(1, ScoreRanking.rankOf(List.of(), entry(9, 1, 0, 0)));
  }

  @Test
  void qualifiesWhenRankIsWithinTheCutoff() {
    assertTrue(ScoreRanking.qualifies(1, 3));
    assertTrue(ScoreRanking.qualifies(3, 3));
    assertFalse(ScoreRanking.qualifies(4, 3));
  }

  @Test
  void retainedKeepsTheTopScoresInOrder() {
    List<ScoreEntry> scores = new ArrayList<>();
    for (long id = 1; id <= 6; id++) {
      scores.add(entry(id, id * 10, 0, 0));
    }
    Collections.shuffle(scores, new java.util.Random(7));
    assertEquals(List.of(6L, 5L, 4L), ScoreRanking.retained(scores, 3).stream().map(ScoreEntry::id).toList());
  }

  @Test
  void retainedKeepsEverythingBelowTheCutoff() {
    assertEquals(2, ScoreRanking.retained(List.of(entry(1, 1, 0, 0), entry(2, 2, 0, 0)), 5).size());
  }

  @Test
  void retainedCutsATieAtTheBoundaryDeterministically() {
    List<ScoreEntry> scores = List.of(entry(1, 50, 0, 0), entry(2, 10, 30, 0), entry(3, 10, 20, 0), entry(4, 10, 40, 0));
    assertEquals(List.of(1L, 3L), ScoreRanking.retained(scores, 2).stream().map(ScoreEntry::id).toList());
  }

  @Test
  void retainedRejectsANegativeCutoff() {
    assertThrows(IllegalArgumentException.class, () -> ScoreRanking.retained(List.of(), -1));
  }
}
