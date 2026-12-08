package com.pellicciotta.hiscores.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.GameRepository.Game;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.support.http.Response;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The add-score token routes of the REST API under {@code /api/games/{{game-id}}/add-score-tokens}: list, create, get,
 * revoke one, and revoke all.
 *
 * <p>Only the owner of the game or an admin manages its tokens. A game in the recycle bin is visible to its owner and
 * to admins only, as for the game routes. Every answer that shows a token includes its {@code bearer-token} secret, so
 * an owner can copy a sharing link again. The secret is never logged: these routes log nothing. The list and the
 * single-token routes skip tokens that have expired, since an expired token counts as missing.</p>
 */
public final class AddScoreTokenRoutes {
  private static final Set<String> BODY_KEYS = Set.of("expiry-time");
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);

  /** The games and tokens that the routes read and write. */
  public interface Store {
    /**
     * Finds a game, whether or not it is in the recycle bin.
     *
     * @param id the identifier
     * @return the game, or empty when none has it
     */
    Optional<Game> findGame(long id);

    /**
     * Reads one page of the unexpired tokens of a game, ordered by identifier.
     *
     * @param gameId the game
     * @param fetch the key range, order, and limit of the page
     * @return the tokens in the order of the fetch
     */
    List<Token> pageAddScore(long gameId, Paging.Fetch fetch);

    /**
     * Finds one unexpired token of a game.
     *
     * @param gameId the game
     * @param tokenId the token identifier
     * @return the token, or empty when the game has no such token
     */
    Optional<Token> findAddScore(long gameId, long tokenId);

    /**
     * Creates a token with a random secret.
     *
     * @param gameId the game the token submits scores to
     * @param expiryTime when the token stops working, or {@code null} for none
     * @return the stored token
     */
    Token createAddScore(long gameId, Instant expiryTime);

    /**
     * Deletes one token of a game, expired or not.
     *
     * @param gameId the game
     * @param tokenId the token identifier
     * @return whether a token was deleted
     */
    boolean revokeAddScore(long gameId, long tokenId);

    /**
     * Deletes every token of a game.
     *
     * @param gameId the game
     * @return the number of tokens deleted
     */
    int revokeAllAddScore(long gameId);

    /**
     * Creates the store over the database repositories.
     *
     * @param games the game repository
     * @param tokens the token repository
     * @return the store
     */
    static Store of(GameRepository games, TokenRepository tokens) {
      return new Store() {
        @Override
        public Optional<Game> findGame(long id) {
          return games.findById(id);
        }

        @Override
        public List<Token> pageAddScore(long gameId, Paging.Fetch fetch) {
          return tokens.pageAddScore(gameId, fetch);
        }

        @Override
        public Optional<Token> findAddScore(long gameId, long tokenId) {
          return tokens.findAddScore(gameId, tokenId);
        }

        @Override
        public Token createAddScore(long gameId, Instant expiryTime) {
          return tokens.createAddScore(gameId, expiryTime);
        }

        @Override
        public boolean revokeAddScore(long gameId, long tokenId) {
          return tokens.revokeAddScore(gameId, tokenId);
        }

        @Override
        public int revokeAllAddScore(long gameId) {
          return tokens.revokeAllAddScore(gameId);
        }
      };
    }
  }

  private final Store store;
  private final Clock clock;

  /**
   * Creates the routes.
   *
   * @param store the games and tokens
   * @param clock tells the current time, which an {@code expiry-time} must be later than
   */
  public AddScoreTokenRoutes(Store store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the five routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    String collection = "/api/games/{{game-id}}/add-score-tokens";
    router.register("GET", collection, "List the add-score tokens of a game", REGISTERED, this::list);
    router.register("POST", collection, "Create an add-score token", REGISTERED, this::create);
    router.register("GET", collection + "/{{token-id}}", "Get one add-score token", REGISTERED, this::get);
    router.register("DELETE", collection + "/{{token-id}}", "Revoke one add-score token", REGISTERED, this::revoke);
    router.register("DELETE", collection, "Revoke every add-score token of a game", REGISTERED, this::revokeAll);
  }

  private void list(ApiRequest request, Response response) {
    Game game = managedGame(request);
    Paging.Query query = Paging.parse(request, false);
    List<Token> tokens = store.pageAddScore(game.id(), query.fetch());
    ApiRouter.writeJson(response, 200, Paging.render(query, tokens, Token::id, AddScoreTokenRoutes::toJson));
  }

  private void create(ApiRequest request, Response response) {
    Game game = managedGame(request);
    JsonObject body = request.optionalJsonBody();
    for (String key : body.keySet()) {
      if (!BODY_KEYS.contains(key)) {
        throw invalidBody("Unknown field '" + key + "'");
      }
    }
    Instant expiryTime = expiryTime(body);
    Token token = store.createAddScore(game.id(), expiryTime);
    response.setHeader("Location", "/api/games/" + game.id() + "/add-score-tokens/" + token.id());
    ApiRouter.writeJson(response, 201, toJson(token));
  }

  private void get(ApiRequest request, Response response) {
    Game game = managedGame(request);
    long tokenId = request.identifier("token-id");
    Token token = store.findAddScore(game.id(), tokenId).orElseThrow(AddScoreTokenRoutes::unknownToken);
    ApiRouter.writeJson(response, 200, toJson(token));
  }

  private void revoke(ApiRequest request, Response response) {
    Game game = managedGame(request);
    long tokenId = request.identifier("token-id");
    if (!store.revokeAddScore(game.id(), tokenId)) {
      throw unknownToken();
    }
    response.setStatus(204);
  }

  private void revokeAll(ApiRequest request, Response response) {
    Game game = managedGame(request);
    store.revokeAllAddScore(game.id());
    response.setStatus(204);
  }

  /**
   * Finds the game of the path for a caller who manages its tokens. A game in the recycle bin is unknown to everyone
   * but its owner and admins.
   */
  private Game managedGame(ApiRequest request) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    Game game = store.findGame(request.identifier("game-id")).orElseThrow(AddScoreTokenRoutes::unknownGame);
    boolean owner = caller.userId() == game.ownerId();
    if (game.deletionTime() != null && !(caller.isAdmin() || owner)) {
      throw unknownGame();
    }
    Authenticator.requireOwnerOrAdmin(caller, game.ownerId());
    return game;
  }

  /** Reads {@code expiry-time}: a UTC offset timestamp later than now, or {@code null} for a token that never expires. */
  private Instant expiryTime(JsonObject body) {
    JsonElement element = body.get("expiry-time");
    if (element == null || element.isJsonNull()) {
      return null;
    }
    if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
      throw invalidBody("'expiry-time' must be a timestamp string or null");
    }
    Instant time;
    try {
      time = OffsetDateTime.parse(element.getAsString()).toInstant();
    }
    catch (DateTimeParseException e) {
      throw invalidBody("'expiry-time' must be an ISO-8601 timestamp with a UTC offset, such as 2027-01-01T00:00:00Z");
    }
    if (!time.isAfter(clock.instant())) {
      throw invalidBody("'expiry-time' must be later than now");
    }
    return time;
  }

  private static JsonObject toJson(Token token) {
    JsonObject json = new JsonObject();
    json.addProperty("id", token.id());
    json.addProperty("game-id", token.gameId());
    json.addProperty("bearer-token", token.secret());
    json.add("creation-time", ApiRouter.timestamp(token.creationTime()));
    json.add("last-activity-time", ApiRouter.timestamp(token.lastActivityTime()));
    json.add("expiry-time", ApiRouter.timestamp(token.expiryTime()));
    return json;
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static ApiException unknownGame() {
    return new ApiException(404, "unknown-game", "No such game");
  }

  private static ApiException unknownToken() {
    return new ApiException(404, "unknown-token", "No such token");
  }
}
