package com.pellicciotta.hiscores.server;

import com.pellicciotta.hiscores.server.GameRepository.Game;
import java.util.Locale;

/**
 * Tells users about events that concern them, as the notifications of the REST API define: a score that placed in a
 * game of the recipient, and a score of the recipient that someone moved to the recycle bin.
 *
 * <p>Implementations may fail; the routes treat a notification as best effort and log the failure.</p>
 */
public interface Notifier {
  /**
   * Tells the owner of a game that a score of someone else placed. Unread notifications of the same game merge into
   * one that counts the new scores.
   *
   * @param game the game that got the score
   * @param playerName the displayed name of the submitter
   * @param score the score value
   * @param rank the 1-based rank the score took
   */
  void scoreSubmitted(Game game, String playerName, long score, int rank);

  /**
   * Tells the player that the owner of the game or an admin moved their score to the recycle bin.
   *
   * @param playerId the registered player
   * @param gameName the name of the game
   * @param score the score value
   */
  void scoreRemoved(long playerId, String gameName, long score);

  /**
   * Creates a notifier that stores notifications.
   *
   * @param notifications the notification repository
   * @return the notifier
   */
  static Notifier of(NotificationRepository notifications) {
    return new Notifier() {
      @Override
      public void scoreSubmitted(Game game, String playerName, long score, int rank) {
        notifications.addScoreSubmitted(game.ownerId(), game.id(), game.name(), playerName, score, rank);
      }

      @Override
      public void scoreRemoved(long playerId, String gameName, long score) {
        notifications.add(playerId, NotificationRepository.Type.WARNING, NotificationRepository.Source.SCORE_REMOVED,
            "Score removed", String.format(Locale.US, "Your score of %,d on %s was moved to the recycle bin.", score,
                gameName), null);
      }
    };
  }
}
