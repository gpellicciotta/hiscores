package com.pellicciotta.hiscores.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Changes;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.support.http.Response;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The game routes of the REST API: {@code GET} and {@code POST} of {@code /api/games}, and {@code GET}, {@code PUT},
 * and {@code DELETE} of {@code /api/games/{{game-id}}}.
 *
 * <p>Anyone lists and reads games; a registered user creates one and owns it. The owner or an admin changes a game
 * with {@code PUT}, which either changes {@code name}, {@code description}, and {@code score-count}, or moves the game
 * to the recycle bin with {@code delete}, or takes it out with {@code undo-delete}. Single-game answers carry the
 * {@code revision} as a strong {@code ETag}, and a {@code PUT} with a stale {@code If-Match} changes nothing and
 * answers {@code 412 stale-revision}. A game in the recycle bin is visible to its owner and to admins only. An admin
 * deletes a game for good and, when the game is not their own, tells its owner with a {@code game-removed}
 * notification, also when the admin moves the game to the recycle bin.</p>
 */
public final class GameRoutes {
  private static final System.Logger LOG = System.getLogger(GameRoutes.class.getName());
  private static final int MAX_NAME_LENGTH = 100;
  private static final int MAX_DESCRIPTION_LENGTH = 1000;
  private static final int DEFAULT_SCORE_COUNT = 25;
  private static final Set<String> BODY_KEYS = Set.of("name", "description", "score-count", "delete", "undo-delete");
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
  private static final List<String> ADMIN = List.of(UserRepository.REALM_ADMIN);

  /** The games that the routes read and write. */
  public interface Store {
    /** Returns whether any game, including a deleted one, reserves the exact name. */
    boolean hasName(String name);

    /**
     * Finds a game, whether or not it is in the recycle bin.
     *
     * @param id the identifier
     * @return the game, or empty when none has it
     */
    Optional<Game> findById(long id);

    /**
     * Reads one page of the games outside the recycle bin, ordered by name.
     *
     * @param fetch the key range, order, and limit of the page; its bounds are game identifiers that stand for names
     * @param text keeps the games whose name contains it, ignoring case, or {@code null}
     * @param ownerId keeps the games of this owner, or {@code null}
     * @return the games in the order of the fetch
     */
    List<Game> pageGames(Paging.Fetch fetch, String text, Long ownerId);

    /**
     * Creates a game.
     *
     * @param ownerId the owner
     * @param name the name
     * @param description the description, or {@code null}
     * @param scoreCount the cutoff
     * @return the stored game
     * @throws GameRepository.DuplicateGameNameException when a game has the name
     */
    Game create(long ownerId, String name, String description, int scoreCount);

    /**
     * Changes the given fields of a game, and deletes the scores beyond a lowered cutoff.
     *
     * @param id the game
     * @param expectedRevision the revision the caller saw, or {@code null}
     * @param changes what to change
     * @return the updated game
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist
     * @throws GameRepository.StaleRevisionException when the revision is not the expected one
     * @throws GameRepository.DuplicateGameNameException when another game has the new name
     */
    Game update(long id, Long expectedRevision, Changes changes);

    /**
     * Moves a game to the recycle bin.
     *
     * @param id the game
     * @param expectedRevision the revision the caller saw, or {@code null}
     * @param time when the game is deleted
     * @return the updated game
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist
     * @throws GameRepository.StaleRevisionException when the revision is not the expected one
     * @throws GameRepository.AlreadyDeletedException when the game is in the recycle bin already
     */
    Game softDelete(long id, Long expectedRevision, Instant time);

    /**
     * Takes a game out of the recycle bin.
     *
     * @param id the game
     * @param expectedRevision the revision the caller saw, or {@code null}
     * @return the updated game
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist
     * @throws GameRepository.StaleRevisionException when the revision is not the expected one
     * @throws GameRepository.NotDeletedException when the game is not in the recycle bin
     */
    Game restore(long id, Long expectedRevision);

    /**
     * Deletes a game for good, with its scores and add-score tokens.
     *
     * @param id the game
     * @return whether a game was deleted
     */
    boolean deletePermanently(long id);

    /**
     * Tells the owner that an admin removed a game.
     *
     * @param ownerId the owner
     * @param gameName the name of the game
     * @param permanent whether the game is gone for good rather than in the recycle bin
     */
    void notifyGameRemoved(long ownerId, String gameName, boolean permanent);

    /**
     * Creates the store over the database repositories.
     *
     * @param games the game repository
     * @param notifications the notification repository
     * @return the store
     */
    static Store of(GameRepository games, NotificationRepository notifications) {
      return new Store() {
        @Override
        public boolean hasName(String name) {
          return games.hasName(name);
        }

        @Override
        public Optional<Game> findById(long id) {
          return games.findById(id);
        }

        @Override
        public List<Game> pageGames(Paging.Fetch fetch, String text, Long ownerId) {
          return games.page(fetch, text, ownerId);
        }

        @Override
        public Game create(long ownerId, String name, String description, int scoreCount) {
          return games.create(ownerId, name, description, scoreCount);
        }

        @Override
        public Game update(long id, Long expectedRevision, Changes changes) {
          return games.update(id, expectedRevision, changes);
        }

        @Override
        public Game softDelete(long id, Long expectedRevision, Instant time) {
          return games.softDelete(id, expectedRevision, time);
        }

        @Override
        public Game restore(long id, Long expectedRevision) {
          return games.restore(id, expectedRevision);
        }

        @Override
        public boolean deletePermanently(long id) {
          return games.deletePermanently(id);
        }

        @Override
        public void notifyGameRemoved(long ownerId, String gameName, boolean permanent) {
          if (permanent) {
            notifications.add(ownerId, NotificationRepository.Type.WARNING, NotificationRepository.Source.GAME_REMOVED,
                "Game deleted", "An administrator deleted your game " + gameName + " for good.", null);
          }
          else {
            notifications.add(ownerId, NotificationRepository.Type.WARNING, NotificationRepository.Source.GAME_REMOVED,
                "Game moved to the recycle bin", "An administrator moved your game " + gameName
                    + " to the recycle bin.", "/#/recycle-bin");
          }
        }
      };
    }
  }

  private final Store store;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param store the games
   * @param clock tells the current time, which becomes the {@code deletion-time} of a deleted game
   */
  public GameRoutes(Store store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the five routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/games", "List games", List.of(), this::list);
    router.register("POST", "/api/games", "Create a game", REGISTERED, this::create);
    router.register("GET", "/api/games/name-availability", "Check game name availability", REGISTERED, this::nameAvailability);
    router.register("GET", "/api/games/{{game-id}}", "Get one game", List.of(), this::get);
    router.register("PUT", "/api/games/{{game-id}}", "Update a game, move it to the recycle bin, or restore it",
        REGISTERED, this::update);
    router.register("DELETE", "/api/games/{{game-id}}", "Delete a game permanently", ADMIN, this::delete);
  }

  private void list(ApiRequest request, Response response) {
    Paging.Query query = Paging.parse(request, false);
    String text = request.queryParameter("q");
    Long ownerId = ownerFilter(request);
    List<Game> games = store.pageGames(query.fetch(), text == null || text.isEmpty() ? null : text, ownerId);
    ApiRouter.writeJson(response, 200, Paging.render(query, games, Game::id, GameRoutes::toJson));
  }

  private void nameAvailability(ApiRequest request, Response response) {
    Authenticator.requireRegistered(request.caller());
    String value = request.queryParameter("name");
    String name = value == null ? "" : value.strip();
    if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
      throw new ApiException(400, "invalid-parameter", "'name' must have 1 to " + MAX_NAME_LENGTH + " characters");
    }
    JsonObject result = new JsonObject();
    result.addProperty("available", !store.hasName(name));
    ApiRouter.writeJson(response, 200, result);
  }

  private void create(ApiRequest request, Response response) {
    Authenticator.requireRegistered(request.caller());
    JsonObject body = request.jsonBody();
    validateKeys(body);
    if (body.has("delete") || body.has("undo-delete")) {
      throw invalidBody("A new game cannot be deleted or restored");
    }
    if (!body.has("name")) {
      throw invalidBody("'name' is required");
    }
    String name = validName(body.get("name"));
    String description = body.has("description") ? validDescription(body.get("description")) : null;
    int scoreCount = body.has("score-count") ? validScoreCount(body.get("score-count")) : DEFAULT_SCORE_COUNT;
    try {
      Game game = store.create(request.caller().userId(), name, description, scoreCount);
      response.setHeader("ETag", etag(game));
      response.setHeader("Location", "/api/games/" + game.id());
      ApiRouter.writeJson(response, 201, toJson(game));
    }
    catch (GameRepository.DuplicateGameNameException e) {
      throw duplicateName();
    }
  }

  private void get(ApiRequest request, Response response) {
    Game game = visible(request.identifier("game-id"), request.caller());
    response.setHeader("ETag", etag(game));
    ApiRouter.writeJson(response, 200, toJson(game));
  }

  private void update(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("game-id");
    Game game = visible(id, caller);
    Authenticator.requireOwnerOrAdmin(caller, game.ownerId());
    Long expected = expectedRevision(request);
    JsonObject body = request.jsonBody();
    validateKeys(body);
    boolean delete = flag(body, "delete");
    boolean undoDelete = flag(body, "undo-delete");
    boolean hasFields = body.has("name") || body.has("description") || body.has("score-count");
    if (delete && undoDelete) {
      throw invalidBody("Send either 'delete' or 'undo-delete', not both");
    }
    if ((delete || undoDelete) && hasFields) {
      throw invalidBody("A body with 'delete' or 'undo-delete' holds no game fields");
    }
    if (!delete && !undoDelete && !hasFields) {
      throw invalidBody("The body holds no field to change");
    }
    try {
      Game updated;
      if (delete) {
        updated = store.softDelete(id, expected, clock.instant());
        notifyOwner(caller, updated, false);
      }
      else if (undoDelete) {
        updated = store.restore(id, expected);
      }
      else {
        updated = store.update(id, expected, changes(body));
      }
      response.setHeader("ETag", etag(updated));
      ApiRouter.writeJson(response, 200, toJson(updated));
    }
    catch (GameRepository.StaleRevisionException e) {
      writeStale(response, e.current());
    }
    catch (GameRepository.DuplicateGameNameException e) {
      throw duplicateName();
    }
    catch (GameRepository.AlreadyDeletedException e) {
      throw new ApiException(409, "already-deleted", "The game is in the recycle bin already");
    }
    catch (GameRepository.NotDeletedException e) {
      throw new ApiException(409, "not-deleted", "The game is not in the recycle bin");
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw unknownGame();
    }
  }

  private void delete(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    long id = request.identifier("game-id");
    Game game = store.findById(id).orElseThrow(GameRoutes::unknownGame);
    if (!store.deletePermanently(id)) {
      throw unknownGame();
    }
    notifyOwner(request.caller(), game, true);
    ApiRouter.writeJson(response, 200, ApiRouter.result("Game #" + id + " has been deleted"));
  }

  /** Finds a game that the caller may see: a game in the recycle bin is visible to its owner and to admins only. */
  private Game visible(long id, Caller caller) {
    Game game = store.findById(id).orElseThrow(GameRoutes::unknownGame);
    if (game.deletionTime() != null && !(caller.isAdmin() || caller.isRegistered() && caller.userId() == game.ownerId())) {
      throw unknownGame();
    }
    return game;
  }

  /** Tells the owner of a game that an admin who is not the owner removed it; a failure only gets logged. */
  private void notifyOwner(Caller caller, Game game, boolean permanent) {
    if (!caller.isAdmin() || caller.userId() == game.ownerId()) {
      return;
    }
    try {
      store.notifyGameRemoved(game.ownerId(), game.name(), permanent);
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "Could not notify the owner of game " + game.id(), e);
    }
  }

  private static void writeStale(Response response, Game current) {
    JsonObject body = new JsonObject();
    body.addProperty("status", "error");
    body.addProperty("code", "stale-revision");
    body.addProperty("message", "The game changed after the revision named in If-Match");
    body.add("details", JsonNull.INSTANCE);
    body.add("game", toJson(current));
    response.setHeader("ETag", etag(current));
    ApiRouter.writeJson(response, 412, body);
  }

  private Long ownerFilter(ApiRequest request) {
    String value = request.queryParameter("owner-id");
    if (value == null) {
      return null;
    }
    if (value.equals("me")) {
      Authenticator.requireRegistered(request.caller());
      return request.caller().userId();
    }
    try {
      long id = Long.parseLong(value);
      if (id > 0 && !value.startsWith("+")) {
        return id;
      }
    }
    catch (NumberFormatException ignored) {
      // Falls through to the error below.
    }
    throw new ApiException(400, "invalid-parameter", "'owner-id' must be a positive integer or me");
  }

  /** Reads {@code If-Match}: {@code null} for none or {@code *}, else the revision; a value that is no revision is -1. */
  private static Long expectedRevision(ApiRequest request) {
    String header = request.header("If-Match");
    if (header == null) {
      return null;
    }
    String value = header.strip();
    if (value.equals("*")) {
      return null;
    }
    boolean weak = value.startsWith("W/");
    String quoted = weak ? value.substring(2) : value;
    if (quoted.length() < 2 || !quoted.startsWith("\"") || !quoted.endsWith("\"")) {
      throw new ApiException(400, "invalid-parameter", "'If-Match' must be a revision such as \"4\"");
    }
    String revision = quoted.substring(1, quoted.length() - 1);
    if (weak || revision.isEmpty() || !revision.chars().allMatch(character -> character >= '0' && character <= '9')) {
      return -1L;
    }
    try {
      return Long.parseLong(revision);
    }
    catch (NumberFormatException e) {
      return -1L;
    }
  }

  private static Changes changes(JsonObject body) {
    String name = body.has("name") ? validName(body.get("name")) : null;
    boolean hasDescription = body.has("description");
    String description = hasDescription ? validDescription(body.get("description")) : null;
    Integer scoreCount = body.has("score-count") ? validScoreCount(body.get("score-count")) : null;
    return new Changes(name, hasDescription, description, scoreCount);
  }

  private static String validName(JsonElement element) {
    if (!isString(element)) {
      throw invalidBody("'name' must be a string");
    }
    String name = element.getAsString().strip();
    if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
      throw invalidBody("'name' must have 1 to " + MAX_NAME_LENGTH + " characters");
    }
    return name;
  }

  /** Reads a description; JSON {@code null} and an empty text both mean no description. */
  private static String validDescription(JsonElement element) {
    if (element.isJsonNull()) {
      return null;
    }
    if (!isString(element)) {
      throw invalidBody("'description' must be a string or null");
    }
    String description = element.getAsString().strip();
    if (description.length() > MAX_DESCRIPTION_LENGTH) {
      throw invalidBody("'description' must have at most " + MAX_DESCRIPTION_LENGTH + " characters");
    }
    return description.isEmpty() ? null : description;
  }

  private static int validScoreCount(JsonElement element) {
    if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
      try {
        int count = new BigDecimal(element.getAsString()).intValueExact();
        if (count >= HiscoreRepository.MIN_SCORE_COUNT && count <= HiscoreRepository.MAX_SCORE_COUNT) {
          return count;
        }
      }
      catch (ArithmeticException | NumberFormatException ignored) {
        // Falls through to the error below.
      }
    }
    throw invalidBody("'score-count' must be an integer from " + HiscoreRepository.MIN_SCORE_COUNT + " to "
        + HiscoreRepository.MAX_SCORE_COUNT);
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
    if (element == null) {
      return false;
    }
    if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean() && element.getAsBoolean()) {
      return true;
    }
    throw invalidBody("'" + key + "' must be true");
  }

  private static boolean isString(JsonElement element) {
    return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static ApiException unknownGame() {
    return new ApiException(404, "unknown-game", "No such game");
  }

  private static ApiException duplicateName() {
    return new ApiException(409, "duplicate-game-name", "Another game already has this name");
  }

  private static String etag(Game game) {
    return "\"" + game.revision() + "\"";
  }

  private static JsonObject toJson(Game game) {
    JsonObject json = new JsonObject();
    json.addProperty("id", game.id());
    json.addProperty("name", game.name());
    json.addProperty("description", game.description());
    json.addProperty("score-count", game.scoreCount());
    json.addProperty("owner-id", game.ownerId());
    json.addProperty("owner-name", game.ownerName());
    json.add("creation-time", ApiRouter.timestamp(game.creationTime()));
    json.add("last-update-time", ApiRouter.timestamp(game.lastUpdateTime()));
    json.add("deletion-time", ApiRouter.timestamp(game.deletionTime()));
    json.addProperty("revision", game.revision());
    return json;
  }
}
