package com.pellicciotta.hiscores.server;

import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;

/**
 * Who sends a request: nobody (a public caller), a registered user, the holder of an {@code add-score} token, or a
 * user who also presents that token.
 *
 * @param user the signed-in user, or {@code null}
 * @param addScoreToken the {@code add-score} token the request presents, or {@code null}
 */
public record Caller(User user, Token addScoreToken) {
  /** The caller of a request without credentials. */
  public static final Caller ANONYMOUS = new Caller(null, null);

  /** Returns whether a user session authenticated the request. */
  public boolean isRegistered() {
    return user != null;
  }

  /** Returns whether the caller is a registered user with the {@code admin} realm. */
  public boolean isAdmin() {
    return user != null && user.isAdmin();
  }

  /** Returns whether the request presents an {@code add-score} token. */
  public boolean hasAddScoreToken() {
    return addScoreToken != null;
  }

  /**
   * Returns the identifier of the registered user.
   *
   * @return the user identifier
   * @throws IllegalStateException when the caller is not registered
   */
  public long userId() {
    if (user == null) {
      throw new IllegalStateException("the caller is not registered");
    }
    return user.id();
  }

  /**
   * Returns the game of the presented {@code add-score} token.
   *
   * @return the game identifier
   * @throws IllegalStateException when the request presents no such token
   */
  public long addScoreGameId() {
    if (addScoreToken == null) {
      throw new IllegalStateException("the caller presents no add-score token");
    }
    return addScoreToken.gameId();
  }
}
