package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.NotificationRepository.Notification;
import com.pellicciotta.support.http.Response;
import java.util.List;

/**
 * The notification routes of the REST API under {@code /api/notifications}: list, mark as read, discard, and discard
 * all.
 *
 * <p>A caller sees and changes only their own notifications; an unknown identifier and the identifier of another
 * user's notification both answer {@code 404 unknown-notification}, so the routes do not reveal which exist.</p>
 */
public final class NotificationRoutes {
  private static final List<String> REGISTERED = List.of(UserRepository.REALM_OWNER, UserRepository.REALM_ADMIN);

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
   * Registers the four routes.
   *
   * @param router the router that serves them
   */
  public void register(ApiRouter router) {
    router.register("GET", "/api/notifications", "List the notifications of the caller", REGISTERED, this::list);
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
