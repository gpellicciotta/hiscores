package com.pellicciotta.hiscores.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pellicciotta.auth.client.RestBasedAuthService;
import com.pellicciotta.auth.client.TokenStore;
import com.pellicciotta.auth.service.model.ServiceException;
import com.pellicciotta.auth.service.rest.messages.AuthTokenValidationMessage;
import com.pellicciotta.support.http.HttpClient;
import com.pellicciotta.support.http.HttpMethod;
import java.io.IOException;

/** Asks Auth, the sign-in service, who an authorization code belongs to. */
@FunctionalInterface
public interface AuthGateway {
  /**
   * The account that Auth reports for an authorization code.
   *
   * @param authUserId the subject identifier in Auth
   * @param name the display name
   * @param email the primary email address
   * @param admin whether Auth reports the {@code admin} realm
   */
  record Identity(long authUserId, String name, String email, boolean admin) {
  }

  /** Signals that Auth did not accept an authorization code or could not be asked. */
  final class SignInRejectedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message what went wrong, safe to show to the client
     */
    public SignInRejectedException(String message) {
      super(message);
    }
  }

  /**
   * Validates an authorization code.
   *
   * @param authorizationCode the code that Auth redirected the browser with
   * @return the account the code belongs to
   * @throws SignInRejectedException when Auth does not accept the code
   */
  Identity validate(String authorizationCode);

  /**
   * Creates a gateway to the Auth service, as the ToDo's server does: {@code auth-client-java} validates the code for
   * this application, and the profile of the same code tells whether the account is an administrator.
   *
   * @param baseUrl the origin of Auth, such as {@code https://auth.pellicciotta.com}
   * @param appName the name of this application in Auth
   * @param appSecret the secret of this application in Auth
   * @return the gateway
   */
  static AuthGateway rest(String baseUrl, String appName, String appSecret) {
    return new RestAuthGateway(baseUrl, appName, appSecret);
  }

  /** The gateway to the real Auth service. */
  final class RestAuthGateway implements AuthGateway {
    private static final System.Logger LOG = System.getLogger(AuthGateway.class.getName());
    private static final String ADMIN_REALM = "admin";

    private final String baseUrl;
    private final String appName;
    private final String appSecret;

    private RestAuthGateway(String baseUrl, String appName, String appSecret) {
      this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
      this.appName = appName;
      this.appSecret = appSecret;
    }

    @Override
    public Identity validate(String authorizationCode) {
      if (appSecret == null || appSecret.isEmpty()) {
        throw new SignInRejectedException("This server has no Auth application secret");
      }
      AuthTokenValidationMessage validation;
      try {
        validation = new RestBasedAuthService(baseUrl + "/api", TokenStore.NONE)
            .validateAuthToken(authorizationCode, appName, appSecret);
      }
      catch (ServiceException e) {
        throw new SignInRejectedException("Auth did not accept this sign-in: " + e.getMessage());
      }
      if (validation == null || validation.user == null || !validation.granted) {
        throw new SignInRejectedException("Auth did not grant this sign-in");
      }
      return new Identity(validation.user.id, validation.user.name, validation.user.email,
          reportsAdmin(authorizationCode));
    }

    private boolean reportsAdmin(String authorizationCode) {
      try (HttpClient client = new HttpClient(HttpMethod.GET, baseUrl + "/api/users/me")) {
        client.setRequestHeader("Authorization", "Bearer " + authorizationCode);
        client.setAcceptHeader("application/json");
        client.connect();
        if (client.getResponseCode() != 200) {
          LOG.log(System.Logger.Level.WARNING, "Auth answered {0} for the profile; the account is not an administrator",
              client.getResponseCode());
          return false;
        }
        JsonObject profile = JsonParser.parseString(client.getResponseBody()).getAsJsonObject();
        if (profile.has("realms") && profile.get("realms").isJsonArray()) {
          for (JsonElement realm : profile.getAsJsonArray("realms")) {
            if (realm.isJsonPrimitive() && ADMIN_REALM.equalsIgnoreCase(realm.getAsString())) {
              return true;
            }
          }
        }
        return false;
      }
      catch (IOException | RuntimeException e) {
        LOG.log(System.Logger.Level.WARNING, "Could not read the Auth profile; the account is not an administrator", e);
        return false;
      }
    }
  }
}
