package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.HiscoreRepository.RestoreResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.ScoreDetail;
import com.pellicciotta.support.http.Response;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The score routes of the REST API: the ranked list, submit, get, move to the recycle bin, and restore under
 * {@code /api/games/{{game-id}}/scores}, and the scores of one user under {@code /api/users/{{user-id}}/scores}.
 *
 * <p>Anyone lists and reads scores. A score is submitted by the owner of the game, by an admin, or by the holder of
 * an {@code add-score} token of the game, sent as the Bearer token or, next to a session, in
 * {@code X-Add-Score-Token}. A signed-in submitter always becomes the {@code player-id}. A game or a score in the
 * recycle bin is visible to the owner of the game and to admins only; the list and the submit treat a game in the
 * recycle bin as unknown. Notifications are best effort: a failure gets logged and never fails the request.</p>
 */
public final class ScoreRoutes {
  private static final System.Logger LOG = System.getLogger(ScoreRoutes.class.getName());
  private static final int MAX_PLAYER_NAME_LENGTH = 250;
  private static final long MAX_SCORE = 9_007_199_254_740_991L;
  private static final int MAX_LIMIT = 1000;
  private static final Set<String> BODY_KEYS = Set.of("player-name", "score", "achievement-time");
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
  private static final DateTimeFormatter MILLIS =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

  /** The games, scores, and users that the routes read and write. */
  public interface Store {
    /**
     * Finds a game, whether or not it is in the recycle bin.
     *
     * @param id the identifier
     * @return the game, or empty when none has it
     */
    Optional<Game> findGame(long id);

    /**
     * Submits a score; it is stored when it ranks within the cutoff of the game.
     *
     * @param gameId the game
     * @param playerId the signed-in submitter, or {@code null}
     * @param playerName the displayed player name
     * @param score the score value
     * @param achievementTime when the score was achieved
     * @return whether the score was stored, and its rank
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist or is in the recycle bin
     */
    AddScoreResult addScore(long gameId, Long playerId, String playerName, long score, Instant achievementTime);

    /**
     * Lists the best scores of a game outside the recycle bin.
     *
     * @param gameId the game
     * @param limit the most scores to return
     * @return the scores, best first
     */
    List<ScoreEntry> topScores(long gameId, int limit);

    /**
     * Finds one score of a game, whether or not it is in the recycle bin.
     *
     * @param gameId the game
     * @param scoreId the score
     * @return the score with its current rank, which is {@code null} in the recycle bin; empty when the game has none
     */
    Optional<ScoreDetail> findScore(long gameId, long scoreId);

    /**
     * Moves a score to the recycle bin and records who deleted it.
     *
     * @param scoreId the score
     * @param deletedByUserId the user who deleted the score
     * @throws HiscoreRepository.ScoreNotFoundException when the score does not exist or is in the recycle bin already
     */
    void softDeleteScore(long scoreId, Long deletedByUserId);

    /**
     * Takes a score out of the recycle bin when it still places, and deletes the scores beyond the cutoff.
     *
     * @param scoreId the score
     * @return whether the score was restored, its rank, and how many scores it pushed out
     * @throws HiscoreRepository.ScoreNotFoundException when the score does not exist or is not in the recycle bin
     * @throws HiscoreRepository.GameNotFoundException when the game of the score is in the recycle bin
     */
    RestoreResult restoreScore(long scoreId);

    /**
     * Lists the kept scores of a user across games.
     *
     * @param userId the submitter
     * @return the scores ordered by game name, then from the best rank to the worst
     */
    List<ScoreDetail> scoresOfUser(long userId);

    /**
     * Tells whether a user exists.
     *
     * @param userId the user
     * @return {@code true} when an account has the identifier
     */
    boolean userExists(long userId);

    /**
     * Creates the store over the database repositories.
     *
     * @param scores the score repository
     * @param games the game repository
     * @param users the user repository
     * @return the store
     */
    static Store of(HiscoreRepository scores, GameRepository games, UserRepository users) {
      return new Store() {
        @Override
        public Optional<Game> findGame(long id) {
          return games.findById(id);
        }

        @Override
        public AddScoreResult addScore(long gameId, Long playerId, String playerName, long score,
            Instant achievementTime) {
          return scores.addScore(gameId, playerId, playerName, score, achievementTime);
        }

        @Override
        public List<ScoreEntry> topScores(long gameId, int limit) {
          return scores.topScores(gameId, limit);
        }

        @Override
        public Optional<ScoreDetail> findScore(long gameId, long scoreId) {
          return scores.findScore(gameId, scoreId);
        }

        @Override
        public void softDeleteScore(long scoreId, Long deletedByUserId) {
          scores.softDeleteScore(scoreId, deletedByUserId);
        }

        @Override
        public RestoreResult restoreScore(long scoreId) {
          return scores.restoreScore(scoreId);
        }

        @Override
        public List<ScoreDetail> scoresOfUser(long userId) {
          return scores.scoresOfUser(userId);
        }

        @Override
        public boolean userExists(long userId) {
          return users.findById(userId).isPresent();
        }
      };
    }
  }

  private final Store store;
  private final Notifier notifier;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param store the games, scores, and users
   * @param notifier tells game owners and players about scores
   * @param clock tells the current time, which bounds an {@code achievement-time}
   */
  public ScoreRoutes(Store store, Notifier notifier, Clock clock) {
    this.store = store;
    this.notifier = notifier;
    this.clock = clock;
  }

  /**
   * Registers the six routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    String collection = "/api/games/{{game-id}}/scores";
    router.register("GET", collection, "List the ranked top scores of a game", List.of(), this::list);
    router.register("POST", collection, "Submit a score to a game", List.of(), this::submit);
    router.register("GET", collection + "/{{score-id}}", "Get one score", List.of(), this::get);
    router.register("DELETE", collection + "/{{score-id}}", "Move a score to the recycle bin", REGISTERED,
        this::delete);
    router.register("POST", collection + "/{{score-id}}/restore", "Restore a score from the recycle bin", REGISTERED,
        this::restore);
    router.register("GET", "/api/users/{{user-id}}/scores", "List the scores of one user across games", REGISTERED,
        this::listOfUser);
  }

  private void list(ApiRequest request, Response response) {
    Game game = liveGame(request.identifier("game-id"));
    int limit = request.intQueryParameter("limit", game.scoreCount(), 1, MAX_LIMIT);
    List<ScoreEntry> entries = store.topScores(game.id(), limit);
    JsonArray scores = new JsonArray();
    for (int index = 0; index < entries.size(); index++) {
      ScoreEntry entry = entries.get(index);
      scores.add(toJson(new ScoreDetail(entry.id(), entry.gameId(), game.name(), entry.playerId(), entry.playerName(),
          entry.score(), index + 1, entry.achievementTime(), entry.creationTime(), null, null)));
    }
    ApiRouter.writeJson(response, 200, scores);
  }

  private void submit(ApiRequest request, Response response) {
    Caller caller = request.caller();
    if (!caller.isRegistered() && !caller.hasAddScoreToken()) {
      throw unauthorized();
    }
    Game game = liveGame(request.identifier("game-id"));
    authorizeSubmit(caller, game);
    JsonObject body = request.jsonBody();
    for (String key : body.keySet()) {
      if (!BODY_KEYS.contains(key)) {
        throw invalidBody("Unknown field '" + key + "'");
      }
    }
    String playerName = playerName(body, caller);
    long score = score(body);
    Instant achievementTime = achievementTime(body);
    Long playerId = caller.isRegistered() ? caller.userId() : null;
    AddScoreResult result;
    try {
      result = store.addScore(game.id(), playerId, playerName, score, achievementTime);
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw unknownGame();
    }
    if (!result.stored()) {
      JsonObject ignored = new JsonObject();
      ignored.addProperty("status", "ignored");
      ignored.addProperty("rank", result.rank());
      ignored.addProperty("score-count", game.scoreCount());
      ApiRouter.writeJson(response, 202, ignored);
      return;
    }
    long scoreId = result.scoreId();
    ScoreDetail stored = store.findScore(game.id(), scoreId).orElseGet(() -> new ScoreDetail(scoreId, game.id(),
        game.name(), playerId, playerName, score, result.rank(), achievementTime, clock.instant(), null, null));
    ScoreDetail created = new ScoreDetail(stored.id(), stored.gameId(), stored.gameName(), stored.playerId(),
        stored.playerName(), stored.score(), result.rank(), stored.achievementTime(), stored.creationTime(), null,
        null);
    if (playerId == null || playerId != game.ownerId()) {
      notifyOwner(game, playerName, score, result.rank());
    }
    response.setHeader("Location", "/api/games/" + game.id() + "/scores/" + scoreId);
    ApiRouter.writeJson(response, 201, toJson(created));
  }

  private void get(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Game game = visibleGame(request.identifier("game-id"), caller);
    ScoreDetail score = store.findScore(game.id(), request.identifier("score-id"))
        .orElseThrow(ScoreRoutes::unknownScore);
    if (score.deletionTime() != null && !managesGame(caller, game) && !deletedBySelf(caller, score)) {
      throw unknownScore();
    }
    ApiRouter.writeJson(response, 200, toJson(score));
  }

  private void delete(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    Game game = visibleGame(request.identifier("game-id"), caller);
    ScoreDetail score = store.findScore(game.id(), request.identifier("score-id"))
        .orElseThrow(ScoreRoutes::unknownScore);
    if (score.deletionTime() != null) {
      if (!managesGame(caller, game) && !deletedBySelf(caller, score)) {
        throw forbidden();
      }
      throw alreadyDeleted();
    }
    if (!managesGame(caller, game) && !isOwnScore(caller, score)) {
      throw forbidden();
    }
    try {
      store.softDeleteScore(score.id(), caller.userId());
    }
    catch (HiscoreRepository.ScoreNotFoundException e) {
      throw alreadyDeleted();
    }
    ScoreDetail deleted = store.findScore(game.id(), score.id()).orElseThrow(ScoreRoutes::unknownScore);
    if (score.playerId() != null && score.playerId() != caller.userId()) {
      notifyPlayer(score.playerId(), game, score.score());
    }
    ApiRouter.writeJson(response, 200, toJson(deleted));
  }

  private void restore(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    Game game = visibleGame(request.identifier("game-id"), caller);
    ScoreDetail score = store.findScore(game.id(), request.identifier("score-id"))
        .orElseThrow(ScoreRoutes::unknownScore);
    if (score.deletionTime() == null) {
      if (!managesGame(caller, game) && !isOwnScore(caller, score)) {
        throw forbidden();
      }
      throw new ApiException(409, "not-deleted", "The score is not in the recycle bin");
    }
    if (!managesGame(caller, game) && !deletedBySelf(caller, score)) {
      throw forbidden();
    }
    if (game.deletionTime() != null) {
      throw gameDeleted();
    }
    RestoreResult result;
    try {
      result = store.restoreScore(score.id());
    }
    catch (HiscoreRepository.ScoreNotFoundException e) {
      throw new ApiException(409, "not-deleted", "The score is not in the recycle bin");
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw gameDeleted();
    }
    if (!result.placed()) {
      throw new ApiException(409, "does-not-place", "The score no longer ranks within the top " + game.scoreCount()
          + " of the game and stays in the recycle bin", "It would rank " + result.rank());
    }
    ScoreDetail restored = store.findScore(game.id(), score.id()).orElseThrow(ScoreRoutes::unknownScore);
    ApiRouter.writeJson(response, 200, toJson(restored));
  }

  private void listOfUser(ApiRequest request, Response response) {
    Caller caller = request.caller();
    long userId = request.userId("user-id");
    Authenticator.requireSelfOrAdmin(caller, userId);
    if (!store.userExists(userId)) {
      throw new ApiException(404, "unknown-user", "No such user");
    }
    Paging.Query query = Paging.parse(request, false);
    List<ScoreDetail> fetched = slice(query, store.scoresOfUser(userId));
    ApiRouter.writeJson(response, 200, Paging.render(query, fetched, ScoreDetail::id, ScoreRoutes::toJson));
  }

  /**
   * Cuts the rows that one page needs from the complete list, in the order of the fetch: a page of the list ordered by
   * game name and rank has no identifier order, so the bookmark names the score at the edge of the page. Reads one row
   * more than the page size, so {@link Paging#render} sees whether more rows follow.
   */
  private static List<ScoreDetail> slice(Paging.Query query, List<ScoreDetail> all) {
    if (query.mode() == null) {
      return all;
    }
    int wanted = query.size() + 1;
    switch (query.mode()) {
      case FIRST -> {
        return all.subList(0, Math.min(wanted, all.size()));
      }
      case LAST -> {
        List<ScoreDetail> reversed = new ArrayList<>(all);
        Collections.reverse(reversed);
        return reversed.subList(0, Math.min(wanted, reversed.size()));
      }
      case NEXT -> {
        int from = indexOf(all, query.cursor()) + 1;
        return all.subList(from, Math.min(from + wanted, all.size()));
      }
      case PREV -> {
        int to = indexOf(all, query.cursor());
        List<ScoreDetail> before = new ArrayList<>(all.subList(0, to));
        Collections.reverse(before);
        return before.subList(0, Math.min(wanted, before.size()));
      }
      default -> throw new IllegalStateException("unknown page mode " + query.mode());
    }
  }

  private static int indexOf(List<ScoreDetail> all, long id) {
    for (int index = 0; index < all.size(); index++) {
      if (all.get(index).id() == id) {
        return index;
      }
    }
    throw new ApiException(400, "invalid-parameter", "'page-bookmark' names no score of this list");
  }

  /** Checks who may submit to a game: its owner, an admin, or the holder of one of its {@code add-score} tokens. */
  private static void authorizeSubmit(Caller caller, Game game) {
    if (caller.isRegistered() && (caller.isAdmin() || caller.userId() == game.ownerId())) {
      return;
    }
    if (!caller.hasAddScoreToken()) {
      throw forbidden();
    }
    Authenticator.requireAddScoreToken(caller, game.id());
  }

  /** Finds a game outside the recycle bin; a game in the recycle bin is unknown. */
  private Game liveGame(long id) {
    Game game = store.findGame(id).orElseThrow(ScoreRoutes::unknownGame);
    if (game.deletionTime() != null) {
      throw unknownGame();
    }
    return game;
  }

  /** Finds a game that the caller may see: a game in the recycle bin is visible to its owner and to admins only. */
  private Game visibleGame(long id, Caller caller) {
    Game game = store.findGame(id).orElseThrow(ScoreRoutes::unknownGame);
    if (game.deletionTime() != null && !managesGame(caller, game)) {
      throw unknownGame();
    }
    return game;
  }

  private static boolean managesGame(Caller caller, Game game) {
    return caller.isAdmin() || caller.isRegistered() && caller.userId() == game.ownerId();
  }

  private static boolean isOwnScore(Caller caller, ScoreDetail score) {
    return caller.isRegistered() && score.playerId() != null && score.playerId() == caller.userId();
  }

  private static boolean deletedBySelf(Caller caller, ScoreDetail score) {
    return isOwnScore(caller, score) && score.deletedByUserId() != null && score.deletedByUserId() == caller.userId();
  }

  private void notifyOwner(Game game, String playerName, long score, int rank) {
    try {
      notifier.scoreSubmitted(game, playerName, score, rank);
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "Could not notify the owner of game " + game.id(), e);
    }
  }

  private void notifyPlayer(long playerId, Game game, long score) {
    try {
      notifier.scoreRemoved(playerId, game.name(), score);
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.WARNING, "Could not notify the player of a score of game " + game.id(), e);
    }
  }

  /**
   * Reads {@code player-name}. A signed-in submitter may leave it out and gets the name of their account; a token
   * holder must send it.
   */
  private static String playerName(JsonObject body, Caller caller) {
    JsonElement element = body.get("player-name");
    if (element == null || element.isJsonNull()) {
      if (!caller.isRegistered()) {
        throw invalidBody("'player-name' is required");
      }
      String name = caller.user().name().strip();
      return name.length() > MAX_PLAYER_NAME_LENGTH ? name.substring(0, MAX_PLAYER_NAME_LENGTH) : name;
    }
    if (!isString(element)) {
      throw invalidBody("'player-name' must be a string");
    }
    String name = element.getAsString().strip();
    if (name.isEmpty() || name.length() > MAX_PLAYER_NAME_LENGTH) {
      throw invalidBody("'player-name' must have 1 to " + MAX_PLAYER_NAME_LENGTH + " characters");
    }
    return name;
  }

  /** Reads {@code score}: an integer within the safe range of JSON numbers. */
  private static long score(JsonObject body) {
    JsonElement element = body.get("score");
    if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
      try {
        long score = new BigDecimal(element.getAsString()).longValueExact();
        if (score >= -MAX_SCORE && score <= MAX_SCORE) {
          return score;
        }
      }
      catch (ArithmeticException | NumberFormatException ignored) {
        // Falls through to the error below.
      }
    }
    throw invalidBody("'score' must be an integer from -" + MAX_SCORE + " to " + MAX_SCORE);
  }

  /** Reads {@code achievement-time}: the receive time when absent, and never later than it. */
  private Instant achievementTime(JsonObject body) {
    Instant now = clock.instant();
    JsonElement element = body.get("achievement-time");
    if (element == null || element.isJsonNull()) {
      return now;
    }
    if (!isString(element)) {
      throw invalidBody("'achievement-time' must be a timestamp string or null");
    }
    Instant time;
    try {
      time = OffsetDateTime.parse(element.getAsString()).toInstant();
    }
    catch (DateTimeParseException e) {
      throw invalidBody(
          "'achievement-time' must be an ISO-8601 timestamp with a UTC offset, such as 2026-11-24T10:15:00Z");
    }
    return time.isAfter(now) ? now : time;
  }

  private static boolean isString(JsonElement element) {
    return element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
  }

  private static JsonObject toJson(ScoreDetail score) {
    JsonObject json = new JsonObject();
    json.addProperty("id", score.id());
    json.addProperty("game-id", score.gameId());
    json.addProperty("game-name", score.gameName());
    json.addProperty("player-id", score.playerId());
    json.addProperty("player-name", score.playerName());
    json.addProperty("score", score.score());
    json.addProperty("rank", score.rank());
    json.add("achievement-time", millis(score.achievementTime()));
    json.add("creation-time", millis(score.creationTime()));
    json.add("deletion-time", ApiRouter.timestamp(score.deletionTime()));
    return json;
  }

  private static JsonElement millis(Instant time) {
    return time == null ? JsonNull.INSTANCE : new JsonPrimitive(MILLIS.format(time));
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static ApiException unauthorized() {
    return new ApiException(401, "unauthorized", "Missing or invalid credentials");
  }

  private static ApiException forbidden() {
    return new ApiException(403, "forbidden", "The caller lacks the role this route needs");
  }

  private static ApiException unknownGame() {
    return new ApiException(404, "unknown-game", "No such game");
  }

  private static ApiException unknownScore() {
    return new ApiException(404, "unknown-score", "No such score");
  }

  private static ApiException alreadyDeleted() {
    return new ApiException(409, "already-deleted", "The score is in the recycle bin already");
  }

  private static ApiException gameDeleted() {
    return new ApiException(409, "game-deleted", "The game of the score is in the recycle bin; restore the game first");
  }
}
