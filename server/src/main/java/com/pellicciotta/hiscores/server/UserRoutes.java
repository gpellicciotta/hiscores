package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.hiscores.server.UserRepository.User;
import com.pellicciotta.support.http.Response;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The user routes of the REST API: {@code GET /api/users}, {@code GET}, {@code PUT}, and {@code DELETE} of
 * {@code /api/users/{{user-id}}}. Their request and response shapes are those of the ToDo's server.
 *
 * <p>An admin lists and deletes accounts; a user or an admin reads and updates one account, where {@code me} stands
 * for the caller. A {@code PUT} either changes {@code name}, {@code email}, and {@code timezone}, or marks the account
 * for deletion with {@code delete}, or clears the mark with {@code undo-delete}. Marking revokes the other sessions of
 * the account; an admin cannot mark or delete their own account.</p>
 */
public final class UserRoutes {
  private static final int MAX_NAME_LENGTH = 250;
  private static final int MAX_EMAIL_LENGTH = 250;
  private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+");
  private static final Set<String> FIELDS = Set.of("name", "email", "timezone");
  private static final Set<String> BODY_KEYS = Set.of("name", "email", "timezone", "delete", "undo-delete", "reason");
  private static final List<String> SELF_OR_ADMIN = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
  private static final List<String> ADMIN = List.of(UserRepository.REALM_ADMIN);

  /** The users and tokens that the routes read and write. */
  public interface Store {
    /**
     * Finds a user by identifier.
     *
     * @param id the identifier
     * @return the user, or empty when none has it
     */
    Optional<User> findById(long id);

    /**
     * Reads one page of users ordered by identifier, including those marked for deletion.
     *
     * @param fetch the key range, order, and limit of the page
     * @return the users in the order of the fetch
     */
    List<User> pageUsers(Paging.Fetch fetch);

    /**
     * Changes the given fields of a user.
     *
     * @param id the user
     * @param name the new name, or {@code null} to keep it
     * @param email the new email address, or {@code null} to keep it
     * @param timezone the new IANA time zone, or {@code null} to keep it
     * @return the updated user
     * @throws UserRepository.UserNotFoundException when the user does not exist
     * @throws UserRepository.DuplicateUserException when another user has the email address
     */
    User updateAccount(long id, String name, String email, String timezone);

    /**
     * Marks an account for deletion.
     *
     * @param id the user
     * @param time when the account is marked
     * @return {@code false} when the account was already marked
     */
    boolean markForDeletion(long id, Instant time);

    /**
     * Clears the deletion mark of an account.
     *
     * @param id the user
     * @return {@code false} when the account is not marked
     */
    boolean undoDeletion(long id);

    /**
     * Deletes the session tokens of a user except one.
     *
     * @param userId the user
     * @param keepTokenId the token to keep, or {@code 0} for none
     * @return the number of sessions deleted
     */
    int revokeSessionsExcept(long userId, long keepTokenId);

    /**
     * Deletes an account for good, with its games, scores of those games, notifications, and tokens. Scores of other
     * games keep their {@code player-name} and lose their {@code player-id}.
     *
     * @param id the user
     * @return whether an account was deleted
     */
    boolean deletePermanently(long id);

    /**
     * Finds a session or {@code add-score} token that has not expired.
     *
     * @param secret the Bearer value
     * @return the token, or empty when none matches
     */
    Optional<Token> findActiveBySecret(String secret);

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
        public Optional<User> findById(long id) {
          return users.findById(id);
        }

        @Override
        public List<User> pageUsers(Paging.Fetch fetch) {
          return users.page(fetch);
        }

        @Override
        public User updateAccount(long id, String name, String email, String timezone) {
          return users.updateAccount(id, name, email, timezone);
        }

        @Override
        public boolean markForDeletion(long id, Instant time) {
          return users.markForDeletion(id, time);
        }

        @Override
        public boolean undoDeletion(long id) {
          return users.undoDeletion(id);
        }

        @Override
        public int revokeSessionsExcept(long userId, long keepTokenId) {
          return tokens.revokeSessionsExcept(userId, keepTokenId);
        }

        @Override
        public boolean deletePermanently(long id) {
          return users.deletePermanently(id);
        }

        @Override
        public Optional<Token> findActiveBySecret(String secret) {
          return tokens.findActiveBySecret(secret);
        }
      };
    }
  }

  private final Store store;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param store the users and tokens
   * @param clock tells the current time, which becomes the {@code deletion-time} of a marked account
   */
  public UserRoutes(Store store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the four routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/users", "List user accounts", ADMIN, this::list);
    router.register("GET", "/api/users/{{user-id}}", "Get one user account", SELF_OR_ADMIN, this::get);
    router.register("PUT", "/api/users/{{user-id}}", "Update an account, mark it for deletion, or undo that",
        SELF_OR_ADMIN, this::update);
    router.register("DELETE", "/api/users/{{user-id}}", "Delete an account permanently", ADMIN, this::delete);
  }

  private void list(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    Paging.Query query = Paging.parse(request, false);
    List<User> users = store.pageUsers(query.fetch());
    ApiRouter.writeJson(response, 200, Paging.render(query, users, User::id, UserRoutes::toJson));
  }

  private void get(ApiRequest request, Response response) {
    long id = request.userId("user-id");
    Authenticator.requireSelfOrAdmin(request.caller(), id);
    ApiRouter.writeJson(response, 200, toJson(find(id)));
  }

  private void update(ApiRequest request, Response response) {
    long id = request.userId("user-id");
    Authenticator.requireSelfOrAdmin(request.caller(), id);
    JsonObject body = request.jsonBody();
    boolean delete = flag(body, "delete");
    boolean undoDelete = flag(body, "undo-delete");
    validateKeys(body);
    if (delete && undoDelete) {
      throw invalidBody("Send either 'delete' or 'undo-delete', not both");
    }
    if (body.has("reason") && !body.get("reason").isJsonNull() && !isString(body.get("reason"))) {
      throw invalidBody("'reason' must be a string");
    }
    boolean hasFields = FIELDS.stream().anyMatch(field -> value(body, field) != null);
    if (delete || undoDelete) {
      if (hasFields) {
        throw invalidBody("A body with 'delete' or 'undo-delete' holds no profile fields");
      }
      User user = find(id);
      if (delete) {
        markForDeletion(request, user);
      }
      else if (!store.undoDeletion(id)) {
        throw new ApiException(409, "not-marked", "The account is not marked for deletion");
      }
      ApiRouter.writeJson(response, 200, toJson(find(id)));
      return;
    }
    if (!hasFields) {
      throw invalidBody("The body holds no field to change");
    }
    String name = value(body, "name") == null ? null : validName(value(body, "name"));
    String email = value(body, "email") == null ? null : validEmail(value(body, "email"));
    String timezone = value(body, "timezone") == null ? null : validTimezone(value(body, "timezone"));
    find(id);
    try {
      ApiRouter.writeJson(response, 200, toJson(store.updateAccount(id, name, email, timezone)));
    }
    catch (UserRepository.DuplicateUserException e) {
      throw new ApiException(409, "duplicate-email", "Another account already uses this email address");
    }
    catch (UserRepository.UserNotFoundException e) {
      throw unknownUser();
    }
  }

  private void markForDeletion(ApiRequest request, User user) {
    Caller caller = request.caller();
    if (caller.isAdmin() && caller.userId() == user.id()) {
      throw new ApiException(409, "own-admin-account", "An admin cannot mark their own account for deletion");
    }
    if (!store.markForDeletion(user.id(), clock.instant())) {
      throw new ApiException(409, "already-marked", "The account is already marked for deletion");
    }
    store.revokeSessionsExcept(user.id(), currentSessionId(request));
  }

  private void delete(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    long id = request.userId("user-id");
    User user = find(id);
    if (request.caller().userId() == user.id()) {
      throw new ApiException(409, "own-admin-account", "An admin cannot delete their own account");
    }
    if (!store.deletePermanently(id)) {
      throw unknownUser();
    }
    ApiRouter.writeJson(response, 200, ApiRouter.result("User #" + id + " has been deleted"));
  }

  private User find(long id) {
    return store.findById(id).orElseThrow(UserRoutes::unknownUser);
  }

  /** Returns the identifier of the session that the request uses, or 0 when there is none. */
  private long currentSessionId(ApiRequest request) {
    String secret = Authenticator.bearerSecret(request.header("Authorization"));
    if (secret == null || secret.isEmpty()) {
      return 0;
    }
    return store.findActiveBySecret(secret).map(Token::id).orElse(0L);
  }

  private static ApiException unknownUser() {
    return new ApiException(404, "unknown-user", "No such user");
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static void validateKeys(JsonObject body) {
    for (String key : body.keySet()) {
      if (!BODY_KEYS.contains(key)) {
        throw invalidBody("Unknown field '" + key + "'");
      }
    }
  }

  /** Reads a boolean flag that must be {@code true} when present. */
  private static boolean flag(JsonObject body, String key) {
    JsonElement element = body.get(key);
    if (element == null || element.isJsonNull()) {
      return false;
    }
    if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean() && element.getAsBoolean()) {
      return true;
    }
    throw invalidBody("'" + key + "' must be true");
  }

  /** Reads a string field; {@code null} when it is absent or null. */
  private static String value(JsonObject body, String key) {
    JsonElement element = body.get(key);
    if (element == null || element.isJsonNull()) {
      return null;
    }
    if (!isString(element)) {
      throw invalidBody("'" + key + "' must be a string");
    }
    return element.getAsString();
  }

  private static boolean isString(JsonElement element) {
    return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
  }

  private static String validName(String name) {
    String stripped = name.strip();
    if (stripped.isEmpty() || stripped.length() > MAX_NAME_LENGTH) {
      throw invalidBody("'name' must have 1 to " + MAX_NAME_LENGTH + " characters");
    }
    return stripped;
  }

  private static String validEmail(String email) {
    String stripped = email.strip();
    if (stripped.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(stripped).matches()) {
      throw invalidBody("'email' must be an email address of at most " + MAX_EMAIL_LENGTH + " characters");
    }
    return stripped;
  }

  private static String validTimezone(String timezone) {
    if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
      throw invalidBody("'timezone' must be an IANA time zone, such as Europe/Amsterdam");
    }
    return timezone;
  }

  private static JsonObject toJson(User user) {
    JsonObject json = new JsonObject();
    json.addProperty("id", user.id());
    json.addProperty("name", user.name());
    json.addProperty("email", user.email());
    JsonArray realms = new JsonArray();
    user.realms().forEach(realms::add);
    json.add("realms", realms);
    json.addProperty("timezone", user.timezone());
    json.add("creation-time", ApiRouter.timestamp(user.creationTime()));
    json.add("last-activity-time", ApiRouter.timestamp(user.lastActivityTime()));
    json.add("deletion-time", ApiRouter.timestamp(user.deletionTime()));
    json.addProperty("auth-user-id", user.authUserId());
    return json;
  }
}
