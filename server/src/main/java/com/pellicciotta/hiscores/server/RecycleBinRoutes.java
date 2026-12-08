package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.HiscoreRepository.PurgeResult;
import com.pellicciotta.hiscores.server.HiscoreRepository.ScoreDetail;
import com.pellicciotta.support.http.Response;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The recycle bin routes of the REST API under {@code /api/recycle-bin}: list the deleted games and scores of the
 * caller, delete a game or a score for good, and empty the bin.
 *
 * <p>The bin of a caller holds the deleted games they own and the deleted scores of the games they own; a score of a
 * deleted game shows up with its game. Admins have a bin of their own too and delete the items of other owners through
 * the resource routes.</p>
 */
public final class RecycleBinRoutes {
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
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
     * Lists the scores in the recycle bin that belong to live games of an owner.
     *
     * @param ownerId the owner of the games
     * @return the scores with their {@code deletion-time}
     */
    List<ScoreDetail> deletedScores(long ownerId);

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
     * Deletes for good, in one transaction, the entries of an owner's recycle bin deleted before a time.
     *
     * @param ownerId the owner
     * @param before the exclusive upper bound of the {@code deletion-time}
     * @return how many games and scores were deleted
     */
    PurgeResult emptyRecycleBin(long ownerId, Instant before);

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
        public List<ScoreDetail> deletedScores(long ownerId) {
          return scores.deletedScores(ownerId);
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
        public PurgeResult emptyRecycleBin(long ownerId, Instant before) {
          return scores.emptyRecycleBin(ownerId, before);
        }
      };
    }
  }

  /** One item of the bin, ready to render. */
  private record Entry(String type, long id, long gameId, String description, Instant deletionTime) {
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
   * Registers the four routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/recycle-bin", "List the deleted games and scores of the caller", REGISTERED,
        this::list);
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
    Game game = store.findGame(id).filter(found -> found.deletionTime() == null || managesGame(caller, found))
        .orElseThrow(RecycleBinRoutes::unknownGame);
    if (game.ownerId() != caller.userId()) {
      throw forbidden();
    }
    if (game.deletionTime() == null) {
      throw notDeleted("The game is not in the recycle bin");
    }
    int scores;
    try {
      scores = store.purgeGame(id);
    }
    catch (HiscoreRepository.GameNotFoundException e) {
      throw store.findGame(id).isEmpty() ? unknownGame() : notDeleted("The game is not in the recycle bin");
    }
    ApiRouter.writeJson(response, 200, purged(new PurgeResult(1, scores)));
  }

  private void purgeScore(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("score-id");
    ScoreDetail score = store.findScore(id).orElseThrow(RecycleBinRoutes::unknownScore);
    Game game = store.findGame(score.gameId()).orElseThrow(RecycleBinRoutes::unknownScore);
    if ((score.deletionTime() != null || game.deletionTime() != null) && !managesGame(caller, game)) {
      throw unknownScore();
    }
    if (game.ownerId() != caller.userId()) {
      throw forbidden();
    }
    if (score.deletionTime() == null) {
      throw notDeleted("The score is not in the recycle bin");
    }
    try {
      store.purgeScore(id);
    }
    catch (HiscoreRepository.ScoreNotFoundException e) {
      throw store.findScore(id).isEmpty() ? unknownScore() : notDeleted("The score is not in the recycle bin");
    }
    ApiRouter.writeJson(response, 200, purged(new PurgeResult(0, 1)));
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

  private static ApiException forbidden() {
    return new ApiException(403, "forbidden", "Only the owner of the game deletes it or its scores for good here");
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
}
