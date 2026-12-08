package com.pellicciotta.hiscores.server;

import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Request;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Turns the credentials of a request into a {@link Caller} and enforces the roles of a route.
 *
 * <p>{@code Authorization: Bearer {{token}}} carries a session token or an {@code add-score} token, and
 * {@code X-Add-Score-Token} carries the {@code add-score} token of a signed-in user. A request without credentials is
 * a public caller. Credentials that are present but unknown, expired, of the wrong type, or of a user that no longer
 * exists answer {@code 401 unauthorized}, on public routes too, so a client learns that its session has ended. Other
 * schemes, such as {@code Basic} of the sign-in route, are left to their route.</p>
 *
 * <p>The {@code require} methods apply the roles of the REST API: a caller without the needed credentials gets
 * {@code 401 unauthorized}, and a caller that has them but lacks the role gets {@code 403 forbidden}.</p>
 */
public final class Authenticator {
  private static final String BEARER = "bearer";

  /** Finds the session or {@code add-score} token of a secret. */
  @FunctionalInterface
  public interface TokenLookup {
    /**
     * Finds a token.
     *
     * @param secret the Bearer value
     * @return the token, or {@code null} when none matches
     */
    Token findBySecret(String secret);
  }

  /** Finds a user. */
  @FunctionalInterface
  public interface UserLookup {
    /**
     * Finds a user.
     *
     * @param id the user identifier
     * @return the user, or {@code null} when none has this identifier
     */
    User findById(long id);
  }

  private final TokenLookup tokens;
  private final UserLookup users;
  private final Clock clock;

  /**
   * Creates an authenticator over the repositories.
   *
   * @param tokenRepository finds the tokens
   * @param userRepository finds the users
   */
  public Authenticator(TokenRepository tokenRepository, UserRepository userRepository) {
    this(secret -> tokenRepository.findActiveBySecret(secret).orElse(null),
        id -> userRepository.findById(id).orElse(null), Clock.systemUTC());
  }

  /**
   * Creates an authenticator.
   *
   * @param tokens finds a token by its secret
   * @param users finds a user by identifier
   * @param clock tells the current time, which decides whether a token has expired
   */
  public Authenticator(TokenLookup tokens, UserLookup users, Clock clock) {
    this.tokens = tokens;
    this.users = users;
    this.clock = clock;
  }

  /**
   * Identifies the caller of a request.
   *
   * @param request the request
   * @return the caller; {@link Caller#ANONYMOUS} when the request has no credentials
   * @throws ApiException {@code 401 unauthorized} when a credential is invalid
   */
  public Caller authenticate(Request request) {
    User user = null;
    Token addScore = null;
    String secret = bearerSecret(request.getHeader("Authorization"));
    if (secret != null) {
      Token token = activeToken(secret);
      if (token.type() == Type.SESSION && token.userId() != null) {
        user = users.findById(token.userId());
        if (user == null) {
          throw unauthorized();
        }
      }
      else if (token.type() == Type.ADD_SCORE) {
        addScore = token;
      }
      else {
        throw unauthorized();
      }
    }
    String header = request.getHeader("X-Add-Score-Token");
    if (header != null) {
      Token token = activeToken(header.strip());
      if (token.type() != Type.ADD_SCORE) {
        throw unauthorized();
      }
      addScore = token;
    }
    return user == null && addScore == null ? Caller.ANONYMOUS : new Caller(user, addScore);
  }

  /**
   * Requires a registered user.
   *
   * @param caller the caller
   * @throws ApiException {@code 401 unauthorized} when the caller has no session
   */
  public static void requireRegistered(Caller caller) {
    if (!caller.isRegistered()) {
      throw unauthorized();
    }
  }

  /**
   * Requires an administrator.
   *
   * @param caller the caller
   * @throws ApiException {@code 401 unauthorized} without a session, or {@code 403 forbidden} without the admin realm
   */
  public static void requireAdmin(Caller caller) {
    requireRegistered(caller);
    if (!caller.isAdmin()) {
      throw forbidden();
    }
  }

  /**
   * Requires the user that the route addresses.
   *
   * @param caller the caller
   * @param userId the addressed user
   * @throws ApiException {@code 401 unauthorized} without a session, or {@code 403 forbidden} for another user
   */
  public static void requireSelf(Caller caller, long userId) {
    requireRegistered(caller);
    if (caller.userId() != userId) {
      throw forbidden();
    }
  }

  /**
   * Requires the addressed user or an administrator.
   *
   * @param caller the caller
   * @param userId the addressed user
   * @throws ApiException {@code 401 unauthorized} without a session, or {@code 403 forbidden} for another user
   */
  public static void requireSelfOrAdmin(Caller caller, long userId) {
    requireRegistered(caller);
    if (caller.userId() != userId && !caller.isAdmin()) {
      throw forbidden();
    }
  }

  /**
   * Requires the user who owns a game.
   *
   * @param caller the caller
   * @param ownerUserId the owner of the game
   * @throws ApiException {@code 401 unauthorized} without a session, or {@code 403 forbidden} for another user
   */
  public static void requireOwner(Caller caller, long ownerUserId) {
    requireSelf(caller, ownerUserId);
  }

  /**
   * Requires the owner of a game or an administrator.
   *
   * @param caller the caller
   * @param ownerUserId the owner of the game
   * @throws ApiException {@code 401 unauthorized} without a session, or {@code 403 forbidden} for another user
   */
  public static void requireOwnerOrAdmin(Caller caller, long ownerUserId) {
    requireSelfOrAdmin(caller, ownerUserId);
  }

  /**
   * Requires an {@code add-score} token of a game.
   *
   * @param caller the caller
   * @param gameId the game
   * @throws ApiException {@code 401 unauthorized} without a token, or {@code 403 forbidden} for another game's token
   */
  public static void requireAddScoreToken(Caller caller, long gameId) {
    if (!caller.hasAddScoreToken()) {
      throw unauthorized();
    }
    if (caller.addScoreGameId() != gameId) {
      throw forbidden();
    }
  }

  private Token activeToken(String secret) {
    Instant now = clock.instant();
    Token token = secret.isEmpty() ? null : tokens.findBySecret(secret);
    if (token == null || token.isExpiredAt(now)) {
      throw unauthorized();
    }
    return token;
  }

  /** Returns the secret of a Bearer header, {@code null} for no or another scheme; an empty Bearer value fails. */
  private static String bearerSecret(String authorization) {
    if (authorization == null) {
      return null;
    }
    String value = authorization.strip();
    int space = value.indexOf(' ');
    String scheme = space < 0 ? value : value.substring(0, space);
    if (!scheme.toLowerCase(Locale.ROOT).equals(BEARER)) {
      return null;
    }
    return space < 0 ? "" : value.substring(space + 1).strip();
  }

  private static ApiException unauthorized() {
    return new ApiException(401, "unauthorized", "Missing or invalid credentials");
  }

  private static ApiException forbidden() {
    return new ApiException(403, "forbidden", "The caller lacks the role this route needs");
  }
}
