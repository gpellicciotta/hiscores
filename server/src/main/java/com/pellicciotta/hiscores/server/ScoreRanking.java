package com.pellicciotta.hiscores.server;

import java.util.Comparator;
import java.util.List;

/**
 * The leaderboard ordering and cutoff rules of the data model: the highest score ranks first, equal scores rank the
 * oldest achievement first, then the oldest creation first, and the lowest identifier settles the remaining ties.
 * {@link HiscoreRepository} applies the same rules in SQL.
 */
public final class ScoreRanking {
  /** Orders entries from the best rank to the worst. */
  public static final Comparator<ScoreEntry> ORDER = Comparator
      .comparingLong(ScoreEntry::score).reversed()
      .thenComparing(ScoreEntry::achievementTime)
      .thenComparing(ScoreEntry::creationTime)
      .thenComparingLong(ScoreEntry::id);

  private ScoreRanking() {
  }

  /**
   * Returns the 1-based rank that a candidate takes among existing entries.
   *
   * @param existing the entries already on the leaderboard, in any order
   * @param candidate the entry to rank
   * @return one more than the number of existing entries that rank before the candidate
   */
  public static int rankOf(List<ScoreEntry> existing, ScoreEntry candidate) {
    return 1 + (int) existing.stream().filter(entry -> ORDER.compare(entry, candidate) < 0).count();
  }

  /**
   * Tells whether a rank lies within the cutoff.
   *
   * @param rank the 1-based rank
   * @param hiscoreCount the number of scores a game retains
   * @return {@code true} when the entry is retained
   */
  public static boolean qualifies(int rank, int hiscoreCount) {
    return rank <= hiscoreCount;
  }

  /**
   * Returns the entries a game retains.
   *
   * @param scores the entries, in any order
   * @param hiscoreCount the number of scores a game retains
   * @return the best {@code hiscoreCount} entries, best first
   * @throws IllegalArgumentException when {@code hiscoreCount} is negative
   */
  public static List<ScoreEntry> retained(List<ScoreEntry> scores, int hiscoreCount) {
    if (hiscoreCount < 0) {
      throw new IllegalArgumentException("hiscoreCount must not be negative");
    }
    return scores.stream().sorted(ORDER).limit(hiscoreCount).toList();
  }
}
