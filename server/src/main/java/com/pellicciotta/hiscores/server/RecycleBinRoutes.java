package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.HiscoreRepository.PurgeResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.RestoreResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.ScoreDetail;
import com.pellicciotta.support.http.Response;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The recycle bin routes of the REST API under {@code /api/recycle-bin}: list the deleted games and scores of the
 * caller, restore or delete entries for good (one at a time or in batch), and empty the bin.
 *
 * <p>The bin of a caller holds the deleted games they own, the deleted scores of the live games they own, and any
 * score they submitted and deleted themselves on another owner's live game; a score of a deleted game shows up with
 * its game. Admins have a bin of their own too and manage the items of other owners through the resource routes.</p>
 */
public final class RecycleBinRoutes {
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
  private static final int MAX_BATCH_SIZE = 200;
  private static final Set<String> BATCH_KEYS = Set.of("entries");
  private static final Set<String> ENTRY_KEYS = Set.of("type", "id");
  private static final String BEFORE_MESSAGE =
      "'before' must be an ISO-8601 timestamp with a UTC offset, such as 2026-11-24T10:00:00Z";

  /** The games and scores that the routes read and delete. */
  public interface Store {
    /**
     * Finds a game, whether or not it is in the recycle bin.
     *
     * @param id the identifier
     * @return the game, or empty when none has it
     */
    Optional<Game> findGame(long id);

    /**
     * Finds a score by its identifier, whether or not it or its game is in the recycle bin.
     *
     * @param scoreId the identifier
     * @return the score, or empty when none has it
     */
    Optional<ScoreDetail> findScore(long scoreId);

    /**
     * Lists the games of an owner that are in the recycle bin.
     *
     * @param ownerId the owner
     * @return the games with their {@code deletion-time}
     */
    List<Game> deletedGames(long ownerId);

    /**
     * Lists the scores in the recycle bin that belong to live games of a user, or that the user submitted and deleted
     * on another owner's live game.
     *
     * @param userId the game owner or deleting player
     * @return the scores with their {@code deletion-time}
     */
    List<ScoreDetail> deletedScores(long userId);

    /**
     * Restores a game from the recycle bin together with its scores.
     *
     * @param gameId the game
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist or is not in the recycle bin
     */
    void restoreGame(long gameId);

    /**
     * Restores a score from the recycle bin when it still ranks within the cutoff of its game.
     *
     * @param scoreId the score
     * @return whether the score was restored, its rank, and how many lower scores it pruned
     * @throws HiscoreRepository.ScoreNotFoundException when the score does not exist or is not in the recycle bin
     * @throws HiscoreRepository.GameNotFoundException when the game of the score is in the recycle bin
     */
    RestoreResult restoreScore(long scoreId);

    /**
     * Deletes a game in the recycle bin for good, with its scores and add-score tokens.
     *
     * @param gameId the game
     * @return how many scores were deleted with it
     * @throws HiscoreRepository.GameNotFoundException when the game does not exist or is not in the recycle bin
     */
    int purgeGame(long gameId);

    /**
     * Deletes a score in the recycle bin for good.
     *
     * @param scoreId the score
     * @throws HiscoreRepository.ScoreNotFoundException when the score does not exist or is not in the recycle bin
     */
    void purgeScore(long scoreId);

    /**
     * Deletes for good, in one transaction, the entries of a user's recycle bin deleted before a time.
     *
     * @param userId the game owner or deleting player
     * @param before the exclusive upper bound of the {@code deletion-time}
     * @return how many games and scores were deleted
     */
    PurgeResult emptyRecycleBin(long userId, Instant before);

    /**
     * Creates the store over the database repositories.
     *
     * @param scores the score repository
     * @param games the game repository
     * @return the store
     */
    static Store of(HiscoreRepository scores, GameRepository games) {
      return new Store() {
        @Override
        public Optional<Game> findGame(long id) {
          return games.findById(id);
        }

        @Override
        public Optional<ScoreDetail> findScore(long scoreId) {
          return scores.findScore(scoreId);
        }

        @Override
        public List<Game> deletedGames(long ownerId) {
          return games.deletedGames(ownerId);
        }

        @Override
        public List<ScoreDetail> deletedScores(long userId) {
          return scores.deletedScores(userId);
        }

        @Override
        public void restoreGame(long gameId) {
          scores.restoreGame(gameId);
        }

        @Override
        public RestoreResult restoreScore(long scoreId) {
          return scores.restoreScore(scoreId);
        }

        @Override
        public int purgeGame(long gameId) {
          return scores.purgeGame(gameId);
        }

        @Override
        public void purgeScore(long scoreId) {
          scores.purgeScore(scoreId);
        }

        @Override
        public PurgeResult emptyRecycleBin(long userId, Instant before) {
          return scores.emptyRecycleBin(userId, before);
        }
      };
    }
  }

  /** One item of the bin, ready to render. */
  private record Entry(String type, long id, long gameId, String description, Instant deletionTime) {
  }

  /** One entry named in a batch request. */
  private record EntryRef(String type, long id) {
  }

  private final Store store;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param store the games and scores
   * @param clock tells the current time, which bounds {@code before} when the bin is emptied
   */
  public RecycleBinRoutes(Store store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the six routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/recycle-bin", "List the deleted games and scores of the caller", REGISTERED,
        this::list);
    router.register("POST", "/api/recycle-bin/restore", "Restore several recycle bin entries", REGISTERED,
        this::batchRestore);
    router.register("POST", "/api/recycle-bin/purge", "Delete several recycle bin entries for good", REGISTERED,
        this::batchPurge);
    router.register("DELETE", "/api/recycle-bin/games/{{game-id}}", "Delete a game from the recycle bin for good",
        REGISTERED, this::purgeGame);
    router.register("DELETE", "/api/recycle-bin/scores/{{score-id}}", "Delete a score from the recycle bin for good",
        REGISTERED, this::purgeScore);
    router.register("DELETE", "/api/recycle-bin", "Empty the recycle bin of the caller", REGISTERED, this::empty);
  }

  private void list(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    List<Entry> entries = new ArrayList<>();
    for (Game game : store.deletedGames(caller.userId())) {
      entries.add(new Entry("game", game.id(), game.id(), game.name(), game.deletionTime()));
    }
    for (ScoreDetail score : store.deletedScores(caller.userId())) {
      entries.add(new Entry("score", score.id(), score.gameId(), describe(score), score.deletionTime()));
    }
    entries.sort(Comparator.comparing(Entry::deletionTime).reversed().thenComparing(Entry::type)
        .thenComparing(Comparator.comparingLong(Entry::id).reversed()));
    JsonArray array = new JsonArray();
    for (Entry entry : entries) {
      JsonObject json = new JsonObject();
      json.addProperty("type", entry.type());
      json.addProperty("id", entry.id());
      json.addProperty("game-id", entry.gameId());
      json.addProperty("description", entry.description());
      json.add("deletion-time", ApiRouter.timestamp(entry.deletionTime()));
      json.add("purge-time", ApiRouter.timestamp(entry.deletionTime().plus(HiscoreRepository.RETENTION)));
      array.add(json);
    }
    ApiRouter.writeJson(response, 200, array);
  }

  private void purgeGame(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("game-id");
    int scores = purgeOneGame(caller, id);
    ApiRouter.writeJson(response, 200, purged(new PurgeResult(1, scores)));
  }

  private void purgeScore(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("score-id");
    purgeOneScore(caller, id);
    ApiRouter.writeJson(response, 200, purged(new PurgeResult(0, 1)));
  }

  private void batchRestore(ApiRequest request, Response response) {
    batch(request, response, true);
  }

  private void batchPurge(ApiRequest request, Response response) {
    batch(request, response, false);
  }

  private void batch(ApiRequest request, Response response, boolean restore) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    List<EntryRef> refs = parseEntries(request.jsonBody());
    int games = 0;
    int scores = 0;
    JsonArray succeeded = new JsonArray();
    JsonArray failed = new JsonArray();
    for (EntryRef ref : refs) {
      try {
        if ("game".equals(ref.type())) {
          if (restore) {
            restoreOneGame(caller, ref.id());
          }
          else {
            scores += purgeOneGame(caller, ref.id());
          }
          games++;
        }
        else {
          if (restore) {
            restoreOneScore(caller, ref.id());
          }
          else {
            purgeOneScore(caller, ref.id());
          }
          scores++;
        }
        succeeded.add(entryRefJson(ref));
      }
      catch (ApiException e) {
        failed.add(failedJson(ref, e));
      }
    }
    JsonObject result = new JsonObject();
    result.addProperty("games", games);
    result.addProperty("scores", scores);
    result.add(restore ? "restored" : "purged", succeeded);
    result.add("failed", failed);
    ApiRouter.writeJson(response, 200, result);
  }

  private void requireOwnedBinGame(Caller caller, long id) {
    Game game = store.findGame(id).filter(found -> found.deletionTime() == null || managesGame(caller, found))
        .orElseThrow(RecycleBinRoutes::unknownGame);
    if (game.ownerId() != caller.userId()) {
      throw forbidden();
    }
    if (game.deletionTime() == null) {
      throw notDeleted("The game is not in the recycle bin");
    }
  }

  private Game requireActionableBinScore(Caller caller, long id) {
    ScoreDetail score = store.findScore(id).orElseThrow(RecycleBinRoutes::unknownScore);
    Game game = store.findGame(score.gameId()).orElseThrow(RecycleBinRoutes::unknownScore);
    if (!canSeeScoreInBin(caller, game, score)) {
      throw unknownScore();
    }
    if (!canActOnBinScore(caller, game, score)) {
      throw forbidden();
    }
    if (score.deletionTime() == null) {
      throw notDeleted("The score is not in the recycle bin");
    }
    return game;
  }

  private void restoreOneGame(Caller caller, long id) {
    requireOwnedBinGame(caller, id);
    try {
      store.restoreGame(id);
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw store.findGame(id).isEmpty() ? unknownGame() : notDeleted("The game is not in the recycle bin");
    }
  }

  private void restoreOneScore(Caller caller, long id) {
    Game game = requireActionableBinScore(caller, id);
    if (game.deletionTime() != null) {
      throw gameDeleted();
    }
    RestoreResult result;
    try {
      result = store.restoreScore(id);
    }
    catch (HiscoreRepository.ScoreNotFoundException e) {
      throw store.findScore(id).isEmpty() ? unknownScore() : notDeleted("The score is not in the recycle bin");
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw gameDeleted();
    }
    if (!result.placed()) {
      throw new ApiException(409, "does-not-place", "The score no longer ranks within the top " + game.scoreCount()
          + " of the game and stays in the recycle bin", "It would rank " + result.rank());
    }
  }

  private int purgeOneGame(Caller caller, long id) {
    requireOwnedBinGame(caller, id);
    try {
      return store.purgeGame(id);
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw store.findGame(id).isEmpty() ? unknownGame() : notDeleted("The game is not in the recycle bin");
    }
  }

  private void purgeOneScore(Caller caller, long id) {
    requireActionableBinScore(caller, id);
    try {
      store.purgeScore(id);
    }
    catch (HiscoreRepository.ScoreNotFoundException e) {
      throw store.findScore(id).isEmpty() ? unknownScore() : notDeleted("The score is not in the recycle bin");
    }
  }

  private static boolean canSeeScoreInBin(Caller caller, Game game, ScoreDetail score) {
    if (game.deletionTime() != null) {
      return managesGame(caller, game);
    }
    if (score.deletionTime() != null) {
      return managesGame(caller, game) || deletedBySelf(caller, score);
    }
    return true;
  }

  private static boolean canActOnBinScore(Caller caller, Game game, ScoreDetail score) {
    if (game.ownerId() == caller.userId()) {
      return true;
    }
    if (game.deletionTime() != null) {
      return false;
    }
    if (score.deletionTime() != null) {
      return deletedBySelf(caller, score);
    }
    return score.playerId() != null && score.playerId() == caller.userId();
  }

  private static boolean deletedBySelf(Caller caller, ScoreDetail score) {
    return score.playerId() != null && score.playerId() == caller.userId()
        && score.deletedByUserId() != null && score.deletedByUserId() == caller.userId();
  }

  private static List<EntryRef> parseEntries(JsonObject body) {
    for (String key : body.keySet()) {
      if (!BATCH_KEYS.contains(key)) {
        throw invalidBody("Unknown field '" + key + "'");
      }
    }
    JsonElement entriesElement = body.get("entries");
    if (entriesElement == null || !entriesElement.isJsonArray()) {
      throw invalidBody("'entries' must be an array");
    }
    JsonArray array = entriesElement.getAsJsonArray();
    if (array.size() > MAX_BATCH_SIZE) {
      throw invalidBody("'entries' must hold at most " + MAX_BATCH_SIZE + " items");
    }
    Set<EntryRef> unique = new LinkedHashSet<>();
    for (JsonElement element : array) {
      if (!element.isJsonObject()) {
        throw invalidBody("Each entry must be an object with 'type' and 'id'");
      }
      JsonObject object = element.getAsJsonObject();
      for (String key : object.keySet()) {
        if (!ENTRY_KEYS.contains(key)) {
          throw invalidBody("Unknown entry field '" + key + "'");
        }
      }
      String type = parseType(object.get("type"));
      long id = parsePositiveId(object.get("id"));
      unique.add(new EntryRef(type, id));
    }
    return List.copyOf(unique);
  }

  private static String parseType(JsonElement element) {
    if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
      String value = element.getAsString();
      if ("game".equals(value) || "score".equals(value)) {
        return value;
      }
    }
    throw invalidBody("Each entry 'type' must be 'game' or 'score'");
  }

  private static long parsePositiveId(JsonElement element) {
    if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
      try {
        long id = new BigDecimal(element.getAsString()).longValueExact();
        if (id > 0) {
          return id;
        }
      }
      catch (ArithmeticException | NumberFormatException ignored) {
        // Falls through to the error below.
      }
    }
    throw invalidBody("Each entry 'id' must be a positive integer");
  }

  private static JsonObject entryRefJson(EntryRef ref) {
    JsonObject json = new JsonObject();
    json.addProperty("type", ref.type());
    json.addProperty("id", ref.id());
    return json;
  }

  private static JsonObject failedJson(EntryRef ref, ApiException error) {
    JsonObject json = entryRefJson(ref);
    json.addProperty("code", error.code());
    json.addProperty("message", error.getMessage());
    return json;
  }

  private void empty(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    Instant now = clock.instant();
    Instant before = parseBefore(request.queryParameter("before"), now);
    ApiRouter.writeJson(response, 200, purged(store.emptyRecycleBin(caller.userId(), before)));
  }

  /** Reads {@code before}: the receive time when absent, and never later than it. */
  private static Instant parseBefore(String value, Instant now) {
    if (value == null) {
      return now;
    }
    try {
      Instant before = OffsetDateTime.parse(value).toInstant();
      return before.isAfter(now) ? now : before;
    }
    catch (DateTimeParseException e) {
      throw new ApiException(400, "invalid-parameter", BEFORE_MESSAGE);
    }
  }

  private static String describe(ScoreDetail score) {
    NumberFormat format = NumberFormat.getIntegerInstance(Locale.US);
    return score.playerName() + " · " + format.format(score.score()) + " in " + score.gameName();
  }

  private static JsonObject purged(PurgeResult result) {
    JsonObject json = new JsonObject();
    json.addProperty("games", result.games());
    json.addProperty("scores", result.scores());
    return json;
  }

  /** Tells whether the caller sees a game in the recycle bin: only its owner and admins do. */
  private static boolean managesGame(Caller caller, Game game) {
    return caller.isAdmin() || caller.userId() == game.ownerId();
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static ApiException forbidden() {
    return new ApiException(403, "forbidden", "Only the owner of the game or the deleting player may act on this entry here");
  }

  private static ApiException unknownGame() {
    return new ApiException(404, "unknown-game", "No such game");
  }

  private static ApiException unknownScore() {
    return new ApiException(404, "unknown-score", "No such score");
  }

  private static ApiException notDeleted(String message) {
    return new ApiException(409, "not-deleted", message);
  }

  private static ApiException gameDeleted() {
    return new ApiException(409, "game-deleted", "The game of the score is in the recycle bin; restore the game first");
  }
}
