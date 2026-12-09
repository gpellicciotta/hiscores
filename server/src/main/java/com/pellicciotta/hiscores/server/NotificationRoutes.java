package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.NotificationRepository.Notification;
import com.pellicciotta.support.http.Response;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The notification routes of the REST API under {@code /api/notifications}: list, mark as read, discard, batch mark
 * read, batch discard, and discard all.
 *
 * <p>A caller sees and changes only their own notifications; an unknown identifier and the identifier of another
 * user's notification both answer {@code 404 unknown-notification} (or appear in {@code failed} with that code for
 * batch calls), so the routes do not reveal which exist.</p>
 */
public final class NotificationRoutes {
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);
  private static final int MAX_BATCH_SIZE = 200;
  private static final Set<String> BATCH_KEYS = Set.of("ids");

  /** The notifications that the routes read and change. */
  public interface Store {
    /**
     * Lists the notifications of a user, newest first.
     *
     * @param userId the recipient
     * @return the notifications
     */
    List<Notification> list(long userId);

    /**
     * Marks a notification as read; one that is already read keeps its read time.
     *
     * @param userId the recipient
     * @param notificationId the notification
     * @return the updated notification
     * @throws NotificationRepository.NotificationNotFoundException when the user has no such notification
     */
    Notification markRead(long userId, long notificationId);

    /**
     * Deletes one notification.
     *
     * @param userId the recipient
     * @param notificationId the notification
     * @throws NotificationRepository.NotificationNotFoundException when the user has no such notification
     */
    void discard(long userId, long notificationId);

    /**
     * Deletes every notification of a user.
     *
     * @param userId the recipient
     * @return how many notifications were deleted
     */
    int clearAll(long userId);

    /**
     * Creates the store over the database repository.
     *
     * @param notifications the notification repository
     * @return the store
     */
    static Store of(NotificationRepository notifications) {
      return new Store() {
        @Override
        public List<Notification> list(long userId) {
          return notifications.list(userId);
        }

        @Override
        public Notification markRead(long userId, long notificationId) {
          return notifications.markRead(userId, notificationId);
        }

        @Override
        public void discard(long userId, long notificationId) {
          notifications.discard(userId, notificationId);
        }

        @Override
        public int clearAll(long userId) {
          return notifications.clearAll(userId);
        }
      };
    }
  }

  private final Store store;

  /**
   * Creates the routes.
   *
   * @param store the notifications
   */
  public NotificationRoutes(Store store) {
    this.store = store;
  }

  /**
   * Registers the six routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/notifications", "List the notifications of the caller", REGISTERED, this::list);
    router.register("POST", "/api/notifications/read", "Mark several notifications as read", REGISTERED,
        this::batchMarkRead);
    router.register("POST", "/api/notifications/discard", "Discard several notifications", REGISTERED,
        this::batchDiscard);
    router.register("POST", "/api/notifications/{{notification-id}}/read", "Mark one notification as read", REGISTERED,
        this::markRead);
    router.register("DELETE", "/api/notifications/{{notification-id}}", "Discard one notification", REGISTERED,
        this::discard);
    router.register("POST", "/api/notifications/clear-all", "Discard every notification of the caller", REGISTERED,
        this::clearAll);
  }

  private void list(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    JsonArray array = new JsonArray();
    for (Notification notification : store.list(caller.userId())) {
      array.add(render(notification));
    }
    ApiRouter.writeJson(response, 200, array);
  }

  private void markRead(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("notification-id");
    try {
      ApiRouter.writeJson(response, 200, render(store.markRead(caller.userId(), id)));
    }
    catch (NotificationRepository.NotificationNotFoundException e) {
      throw unknownNotification();
    }
  }

  private void discard(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    long id = request.identifier("notification-id");
    try {
      store.discard(caller.userId(), id);
    }
    catch (NotificationRepository.NotificationNotFoundException e) {
      throw unknownNotification();
    }
    ApiRouter.writeJson(response, 200, ApiRouter.result("Notification #" + id + " has been discarded"));
  }

  private void clearAll(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    int count = store.clearAll(caller.userId());
    String message = count == 1 ? "1 notification has been discarded" : count + " notifications have been discarded";
    ApiRouter.writeJson(response, 200, ApiRouter.result(message));
  }

  private void batchMarkRead(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    List<Long> ids = parseIds(request.jsonBody());
    JsonArray read = new JsonArray();
    JsonArray failed = new JsonArray();
    for (long id : ids) {
      try {
        read.add(render(store.markRead(caller.userId(), id)));
      }
      catch (NotificationRepository.NotificationNotFoundException e) {
        failed.add(failedJson(id));
      }
    }
    JsonObject result = new JsonObject();
    result.add("read", read);
    result.add("failed", failed);
    ApiRouter.writeJson(response, 200, result);
  }

  private void batchDiscard(ApiRequest request, Response response) {
    Caller caller = request.caller();
    Authenticator.requireRegistered(caller);
    List<Long> ids = parseIds(request.jsonBody());
    JsonArray discarded = new JsonArray();
    JsonArray failed = new JsonArray();
    for (long id : ids) {
      try {
        store.discard(caller.userId(), id);
        discarded.add(id);
      }
      catch (NotificationRepository.NotificationNotFoundException e) {
        failed.add(failedJson(id));
      }
    }
    JsonObject result = new JsonObject();
    result.add("discarded", discarded);
    result.add("failed", failed);
    ApiRouter.writeJson(response, 200, result);
  }

  private static List<Long> parseIds(JsonObject body) {
    for (String key : body.keySet()) {
      if (!BATCH_KEYS.contains(key)) {
        throw invalidBody("Unknown field '" + key + "'");
      }
    }
    JsonElement idsElement = body.get("ids");
    if (idsElement == null || !idsElement.isJsonArray()) {
      throw invalidBody("'ids' must be an array");
    }
    JsonArray array = idsElement.getAsJsonArray();
    if (array.size() > MAX_BATCH_SIZE) {
      throw invalidBody("'ids' must hold at most " + MAX_BATCH_SIZE + " identifiers");
    }
    Set<Long> unique = new LinkedHashSet<>();
    for (JsonElement element : array) {
      unique.add(parsePositiveId(element));
    }
    return List.copyOf(unique);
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
    throw invalidBody("Each identifier in 'ids' must be a positive integer");
  }

  private static JsonObject failedJson(long id) {
    JsonObject json = new JsonObject();
    json.addProperty("id", id);
    json.addProperty("code", "unknown-notification");
    json.addProperty("message", "No such notification");
    return json;
  }

  private static ApiException invalidBody(String message) {
    return new ApiException(400, "invalid-body", message);
  }

  private static JsonObject render(Notification notification) {
    JsonObject json = new JsonObject();
    json.addProperty("id", notification.id());
    json.addProperty("title", notification.title());
    json.addProperty("message", notification.message());
    json.addProperty("type", notification.type().wire());
    json.addProperty("source", notification.source().wire());
    json.addProperty("action-url", notification.actionUrl());
    json.add("creation-time", ApiRouter.timestamp(notification.creationTime()));
    json.add("read-time", ApiRouter.timestamp(notification.readTime()));
    json.addProperty("read", notification.readTime() != null);
    return json;
  }

  private static ApiException unknownNotification() {
    return new ApiException(404, "unknown-notification", "No such notification");
  }
}
