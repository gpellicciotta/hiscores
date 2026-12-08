package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.AuthGateway.Identity;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.TokenRepository.Type;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Cookie;
import com.pellicciotta.support.http.Response;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The sign-in routes of the REST API: {@code GET /api/auth-token/callback}, {@code POST /api/auth-token}, and
 * {@code DELETE /api/auth-token}. Their request and response shapes are those of the ToDo's server.
 *
 * <p>The callback validates the authorization code with Auth, creates the user on the first sign-in, refreshes
 * {@code name} and {@code email}, adds the {@code admin} realm when Auth reports it, and answers a one-time passcode
 * that works once for {@value #PASSCODE_MINUTES} minutes. The passcode, sent as Basic credentials, opens a session of
 * {@value #SESSION_DAYS} days, which the {@code remember-me} cookie carries too. The delete revokes the session.</p>
 */
public final class AuthTokenRoutes {
  /** The name of the cookie that holds the session token. */
  public static final String REMEMBER_ME_COOKIE = "remember-me";
  /** How long a one-time passcode works, in minutes. */
  public static final long PASSCODE_MINUTES = 5;
  /** How long a session lasts, in days. */
  public static final long SESSION_DAYS = 30;

  private static final String DEFAULT_TIMEZONE = "UTC";
  private static final int SESSION_COOKIE_SECONDS = (int) Duration.ofDays(SESSION_DAYS).toSeconds();

  /** The users and tokens that sign-in reads and writes. */
  public interface Store {
    /**
     * Finds the user of an Auth account.
     *
     * @param authUserId the subject identifier in Auth
     * @return the user, or empty when the account never signed in
     */
    Optional<User> findUserByAuthUserId(long authUserId);

    /**
     * Finds a user by email address.
     *
     * @param email the address
     * @return the user, or empty when none has it
     */
    Optional<User> findUserByEmail(String email);

    /**
     * Finds a user by identifier.
     *
     * @param id the identifier
     * @return the user, or empty when none has it
     */
    Optional<User> findUserById(long id);

    /**
     * Creates a user.
     *
     * @param authUserId the subject identifier in Auth
     * @param name the display name
     * @param email the email address
     * @param realms the realms
     * @param timezone the preferred IANA time zone
     * @return the stored user
     * @throws UserRepository.DuplicateUserException when the email address or the Auth identity is taken
     */
    User createUser(Long authUserId, String name, String email, List<String> realms, String timezone);

    /**
     * Changes the name and the email address of a user.
     *
     * @param id the user
     * @param name the display name
     * @param email the email address
     * @return the updated user
     * @throws UserRepository.DuplicateUserException when another user has the email address
     */
    User updateProfile(long id, String name, String email);

    /**
     * Adds a realm to a user, keeping the others.
     *
     * @param id the user
     * @param realm the realm
     * @return the updated user
     */
    User addRealm(long id, String realm);

    /**
     * Creates a one-time passcode.
     *
     * @param userId the user who signs in
     * @param expiryTime when the passcode stops working
     * @return the stored token, whose {@code data} is the passcode
     */
    Token createOneTimeCode(long userId, Instant expiryTime);

    /**
     * Uses a one-time passcode.
     *
     * @param userId the user who signs in
     * @param code the passcode
     * @return whether it was valid; it is then gone
     */
    boolean consumeOneTimeCode(long userId, String code);

    /**
     * Creates a session token.
     *
     * @param userId the signed-in user
     * @param expiryTime when the session ends
     * @return the stored token
     */
    Token createSession(long userId, Instant expiryTime);

    /**
     * Finds a session or {@code add-score} token that has not expired.
     *
     * @param secret the Bearer value
     * @return the token, or empty when none matches
     */
    Optional<Token> findActiveBySecret(String secret);

    /**
     * Deletes a token.
     *
     * @param id the token identifier
     * @return whether a token was deleted
     */
    boolean revoke(long id);

    /**
     * Counts the sessions that have not expired.
     *
     * @return the number of signed-in sessions
     */
    long countActiveSessions();

    /**
     * Creates the store over the database repositories.
     *
     * @param users the user repository
     * @param tokens the token repository
     * @return the store
     */
    static Store of(UserRepository users, TokenRepository tokens) {
      return new Store() {
        @Override
        public Optional<User> findUserByAuthUserId(long authUserId) {
          return users.findByAuthUserId(authUserId);
        }

        @Override
        public Optional<User> findUserByEmail(String email) {
          return users.findByEmail(email);
        }

        @Override
        public Optional<User> findUserById(long id) {
          return users.findById(id);
        }

        @Override
        public User createUser(Long authUserId, String name, String email, List<String> realms, String timezone) {
          return users.create(authUserId, name, email, realms, timezone);
        }

        @Override
        public User updateProfile(long id, String name, String email) {
          return users.updateProfile(id, name, email);
        }

        @Override
        public User addRealm(long id, String realm) {
          return users.addRealm(id, realm);
        }

        @Override
        public Token createOneTimeCode(long userId, Instant expiryTime) {
          return tokens.createOneTimeCode(userId, expiryTime);
        }

        @Override
        public boolean consumeOneTimeCode(long userId, String code) {
          return tokens.consumeOneTimeCode(userId, code);
        }

        @Override
        public Token createSession(long userId, Instant expiryTime) {
          return tokens.createSession(userId, expiryTime);
        }

        @Override
        public Optional<Token> findActiveBySecret(String secret) {
          return tokens.findActiveBySecret(secret);
        }

        @Override
        public boolean revoke(long id) {
          return tokens.revoke(id);
        }

        @Override
        public long countActiveSessions() {
          return tokens.countActiveSessions();
        }
      };
    }
  }

  private final AuthGateway gateway;
  private final Store store;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param gateway validates authorization codes with Auth
   * @param store the users and tokens
   * @param clock tells the current time, which sets the expiry of passcodes and sessions
   */
  public AuthTokenRoutes(AuthGateway gateway, Store store, Clock clock) {
    this.gateway = gateway;
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the three routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/auth-token/callback", "Complete a sign-in with an Auth authorization code",
        List.of(), this::callback);
    router.register("POST", "/api/auth-token", "Exchange a one-time passcode for a 30-day session token",
        List.of(), this::openSession);
    router.register("DELETE", "/api/auth-token", "Revoke the current session token, which signs the user out",
        List.of(UserRepository.REALM_OWNER), this::signOut);
  }

  private void callback(ApiRequest request, Response response) {
    String code = request.queryParameter("authorization-code");
    if (code == null || code.isBlank()) {
      throw new ApiException(400, "missing-authorization-code", "The 'authorization-code' parameter is required");
    }
    Identity identity;
    try {
      identity = gateway.validate(code);
    }
    catch (AuthGateway.SignInRejectedException e) {
      throw new ApiException(403, "sign-in-failed", "Sign-in failed", e.getMessage());
    }
    User user;
    try {
      user = signedInUser(identity);
    }
    catch (UserRepository.DuplicateUserException e) {
      throw new ApiException(403, "sign-in-failed", "Sign-in failed",
          "Another account already uses this email address");
    }
    Token passcode = store.createOneTimeCode(user.id(), clock.instant().plus(PASSCODE_MINUTES, ChronoUnit.MINUTES));
    JsonObject body = new JsonObject();
    body.addProperty("email", user.email());
    body.addProperty("one-time-passcode", passcode.data());
    ApiRouter.writeJson(response, 200, body);
  }

  /** Creates the user on the first sign-in; each sign-in refreshes the profile and adds the admin realm. */
  private User signedInUser(Identity identity) {
    Optional<User> existing = store.findUserByAuthUserId(identity.authUserId());
    if (existing.isEmpty()) {
      List<String> realms = identity.admin()
          ? List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN)
          : List.of(UserRepository.REALM_OWNER);
      return store.createUser(identity.authUserId(), identity.name(), identity.email(), realms, DEFAULT_TIMEZONE);
    }
    User user = existing.get();
    if (!user.name().equals(identity.name()) || !user.email().equals(identity.email())) {
      user = store.updateProfile(user.id(), identity.name(), identity.email());
    }
    if (identity.admin() && !user.isAdmin()) {
      user = store.addRealm(user.id(), UserRepository.REALM_ADMIN);
    }
    return user;
  }

  private void openSession(ApiRequest request, Response response) {
    String authorization = request.header("Authorization");
    Token session = null;
    User user = null;
    if (isScheme(authorization, "bearer") && request.caller().isRegistered()) {
      session = sessionOf(authorization).orElse(null);
      user = request.caller().user();
    }
    else if (isScheme(authorization, "basic")) {
      user = passcodeUser(authorization);
      if (user != null) {
        session = store.createSession(user.id(), clock.instant().plus(SESSION_DAYS, ChronoUnit.DAYS));
      }
    }
    if (session == null || user == null) {
      throw new ApiException(401, "invalid-passcode", "The passcode is unknown, used, or expired");
    }
    response.addCookie(Cookie.createPersistentCookie(REMEMBER_ME_COOKIE, session.secret(), SESSION_COOKIE_SECONDS)
        .setPath("/").setHttpOnly(true));
    JsonObject body = new JsonObject();
    body.addProperty("id", session.id());
    body.addProperty("user-id", user.id());
    body.addProperty("email", user.email());
    body.addProperty("bearer-token", session.secret());
    body.addProperty("expiration-time", session.expiryTime() == null ? null : session.expiryTime().toString());
    ApiRouter.writeJson(response, 200, body);
  }

  /** Returns the user whose email and passcode the Basic credentials carry, or {@code null}; the passcode is spent. */
  private User passcodeUser(String authorization) {
    String decoded;
    try {
      String encoded = authorization.strip().substring("basic".length()).strip();
      decoded = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
    }
    catch (IllegalArgumentException e) {
      return null;
    }
    int colon = decoded.indexOf(':');
    if (colon <= 0) {
      return null;
    }
    String email = decoded.substring(0, colon);
    String passcode = decoded.substring(colon + 1);
    Optional<User> user = store.findUserByEmail(email);
    if (user.isEmpty() || passcode.isEmpty() || !store.consumeOneTimeCode(user.get().id(), passcode)) {
      return null;
    }
    return user.get();
  }

  private void signOut(ApiRequest request, Response response) {
    Authenticator.requireRegistered(request.caller());
    sessionOf(request.header("Authorization")).ifPresent(session -> store.revoke(session.id()));
    response.addCookie(Cookie.createUndoCookie(REMEMBER_ME_COOKIE, "/"));
    response.setStatus(204);
  }

  private Optional<Token> sessionOf(String authorization) {
    if (!isScheme(authorization, "bearer")) {
      return Optional.empty();
    }
    String secret = authorization.strip().substring("bearer".length()).strip();
    return store.findActiveBySecret(secret).filter(token -> token.type() == Type.SESSION);
  }

  private static boolean isScheme(String authorization, String scheme) {
    if (authorization == null) {
      return false;
    }
    String value = authorization.strip();
    return value.toLowerCase(Locale.ROOT).startsWith(scheme)
        && (value.length() == scheme.length() || Character.isWhitespace(value.charAt(scheme.length())));
  }
}
