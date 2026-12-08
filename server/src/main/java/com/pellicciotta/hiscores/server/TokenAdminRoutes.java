package com.pellicciotta.hiscores.server;

import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.TokenRepository.Listing;
import com.pellicciotta.hiscores.server.TokenRepository.Token;
import com.pellicciotta.support.http.Response;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * The admin token routes of the REST API: {@code GET /api/tokens} and {@code DELETE /api/tokens/{{token-id}}}. Their
 * request and response shapes are those of the ToDo's server.
 *
 * <p>The list shows the session and {@code add-score} tokens of all users and games, newest first, expired ones
 * included. It never shows a secret or a one-time passcode, and it marks the token of the request as {@code current}.
 * The delete revokes any such token at once.</p>
 */
public final class TokenAdminRoutes {
  private static final List<String> ADMIN = List.of(UserRepository.REALM_ADMIN);

  /** The tokens that the routes read and write. */
  public interface Store {
    /**
     * Reads one page of the session and {@code add-score} tokens, ordered by identifier, expired ones included.
     *
     * @param fetch the key range, order, and limit of the page
     * @return the rows in the order of the fetch, without secrets
     */
    List<Listing> pageTokens(Paging.Fetch fetch);

    /**
     * Deletes one session or {@code add-score} token, expired or not.
     *
     * @param id the token identifier
     * @return whether a token was deleted
     */
    boolean revokeToken(long id);

    /**
     * Finds a session or {@code add-score} token that has not expired.
     *
     * @param secret the Bearer value
     * @return the token, or empty when none matches
     */
    Optional<Token> findActiveBySecret(String secret);

    /**
     * Creates the store over the token repository.
     *
     * @param tokens the token repository
     * @return the store
     */
    static Store of(TokenRepository tokens) {
      return new Store() {
        @Override
        public List<Listing> pageTokens(Paging.Fetch fetch) {
          return tokens.page(fetch);
        }

        @Override
        public boolean revokeToken(long id) {
          return tokens.revokeListed(id);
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
   * @param store the tokens
   * @param clock tells the current time, which decides whether a token is listed as expired
   */
  public TokenAdminRoutes(Store store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Registers the two routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/tokens", "List every session and add-score token", ADMIN, this::list);
    router.register("DELETE", "/api/tokens/{{token-id}}", "Revoke any token by identifier", ADMIN, this::revoke);
  }

  private void list(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    Paging.Query query = Paging.parse(request, true);
    List<Listing> rows = store.pageTokens(query.fetch());
    long currentId = currentTokenId(request);
    ApiRouter.writeJson(response, 200,
        Paging.render(query, rows, row -> row.token().id(), row -> toJson(row, currentId)));
  }

  private void revoke(ApiRequest request, Response response) {
    Authenticator.requireAdmin(request.caller());
    long id = request.identifier("token-id");
    if (!store.revokeToken(id)) {
      throw new ApiException(404, "unknown-token", "No such token");
    }
    ApiRouter.writeJson(response, 200, ApiRouter.result("Token #" + id + " has been revoked"));
  }

  /** Returns the identifier of the token that the request uses, or 0 when none matches. */
  private long currentTokenId(ApiRequest request) {
    String secret = Authenticator.bearerSecret(request.header("Authorization"));
    if (secret == null || secret.isEmpty()) {
      return 0;
    }
    return store.findActiveBySecret(secret).map(Token::id).orElse(0L);
  }

  private JsonObject toJson(Listing row, long currentId) {
    Token token = row.token();
    JsonObject json = new JsonObject();
    json.addProperty("id", token.id());
    json.addProperty("type", token.type().wire());
    json.addProperty("user-id", token.userId());
    json.addProperty("user-email", row.userEmail());
    json.addProperty("user-name", row.userName());
    json.addProperty("game-id", row.gameId());
    json.addProperty("game-name", row.gameName());
    json.addProperty("current", token.id() == currentId);
    json.add("creation-time", ApiRouter.timestamp(token.creationTime()));
    json.add("last-activity-time", ApiRouter.timestamp(token.lastActivityTime()));
    json.add("expiry-time", ApiRouter.timestamp(token.expiryTime()));
    json.addProperty("expired", token.isExpiredAt(clock.instant()));
    return json;
  }
}
