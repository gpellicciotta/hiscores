package com.pellicciotta.hiscores.server;

import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Background job that deletes recycle bin items and accounts for good once they are
 * {@link HiscoreRepository#RETENTION} old, and reminds the owner of an account before that happens.
 *
 * <p>An account marked for deletion gets an {@code account-deletion-reminder} notification half-way through the
 * retention period and another one day before it ends, once each. The job remembers the reminders it sent, and asks
 * the notification store after a restart, so a user who discarded a reminder does not get it again. A failed run is
 * logged and the next run tries again.</p>
 */
public final class RecycleBinPurger implements AutoCloseable {
  /** How often the job runs unless configured otherwise. */
  public static final Duration DEFAULT_INTERVAL = Duration.ofHours(1);

  /** The SPA address that a reminder opens. */
  static final String ACCOUNT_URL = "/#/account/pending-deletion";

  private static final System.Logger LOG = System.getLogger(RecycleBinPurger.class.getName());

  /** Deletes the items that expired as of a time; implemented by {@link HiscoreRepository#purgeExpired}. */
  @FunctionalInterface
  public interface Purge {
    /**
     * Purges expired items.
     *
     * @param now the time to measure the retention against
     * @return how many items were deleted
     */
    HiscoreRepository.PurgeResult purgeExpired(Instant now);
  }

  /** The reminders of an account marked for deletion, oldest first. */
  public enum Reminder {
    /** Sent half-way through the retention period. */
    HALF_WAY(HiscoreRepository.RETENTION.dividedBy(2), 15),
    /** Sent one day before the retention period ends. */
    LAST_DAY(HiscoreRepository.RETENTION.minus(Duration.ofDays(1)), 1);

    private final Duration afterMarking;
    private final int daysLeft;

    Reminder(Duration afterMarking, int daysLeft) {
      this.afterMarking = afterMarking;
      this.daysLeft = daysLeft;
    }

    /** Returns how long after the deletion mark the reminder becomes due. */
    public Duration afterMarking() {
      return afterMarking;
    }

    /** Returns the heading of the notification. */
    public String title() {
      return "Account deletion in " + daysLeft + (daysLeft == 1 ? " day" : " days");
    }

    /** Returns the body text of the notification. */
    public String message() {
      return "Your account is deleted in " + daysLeft + (daysLeft == 1 ? " day" : " days")
          + ". Restore it in Account.";
    }
  }

  /** The accounts that the job deletes; implemented over {@link UserRepository}. */
  public interface Accounts {
    /**
     * Lists the accounts marked for deletion.
     *
     * @return the accounts whose deletion time is set
     */
    List<User> markedForDeletion();

    /**
     * Deletes an account for good unless it was restored meanwhile.
     *
     * @param userId the account
     * @param cutoff the account is deleted only when its deletion time is not after this time
     * @return whether the account was deleted
     */
    boolean deleteExpired(long userId, Instant cutoff);
  }

  /** The reminders that the job sends; implemented over {@link NotificationRepository}. */
  public interface Reminders {
    /**
     * Tells whether a user has the reminder since an account was marked.
     *
     * @param userId the recipient
     * @param reminder the reminder
     * @param since the deletion time of the account
     * @return whether a notification of the reminder created at or after {@code since} exists
     */
    boolean wasSent(long userId, Reminder reminder, Instant since);

    /**
     * Notifies a user.
     *
     * @param userId the recipient
     * @param reminder the reminder
     * @param since the deletion time of the account
     */
    void send(long userId, Reminder reminder, Instant since);
  }

  /**
   * What one run did for accounts.
   *
   * @param deleted how many accounts were deleted for good
   * @param reminders how many reminders were sent
   */
  public record AccountResult(int deleted, int reminders) {
  }

  private record SentReminder(long userId, Instant since, Reminder reminder) {
  }

  private final Purge purge;
  private final Accounts accounts;
  private final Reminders reminders;
  private final Clock clock;
  private final Duration interval;
  private final Set<SentReminder> sent = ConcurrentHashMap.newKeySet();
  private ScheduledExecutorService executor;

  /**
   * Creates a job that is not running yet.
   *
   * @param purge deletes the expired items
   * @param clock supplies the current time
   * @param interval the time between runs; must be positive
   * @throws IllegalArgumentException when the interval is not positive
   */
  public RecycleBinPurger(Purge purge, Clock clock, Duration interval) {
    this(purge, null, null, clock, interval);
  }

  /**
   * Creates a job that also deletes expired accounts and sends their reminders; it is not running yet.
   *
   * @param purge deletes the expired items
   * @param accounts the accounts to delete, or {@code null} to leave accounts alone
   * @param reminders sends the reminders, or {@code null} to send none
   * @param clock supplies the current time
   * @param interval the time between runs; must be positive
   * @throws IllegalArgumentException when the interval is not positive
   */
  public RecycleBinPurger(Purge purge, Accounts accounts, Reminders reminders, Clock clock, Duration interval) {
    if (interval.isZero() || interval.isNegative()) {
      throw new IllegalArgumentException("interval must be positive: " + interval);
    }
    this.purge = purge;
    this.accounts = accounts;
    this.reminders = reminders;
    this.clock = clock;
    this.interval = interval;
  }

  /**
   * Creates a job that purges a repository's expired items every {@link #DEFAULT_INTERVAL}.
   *
   * @param repository the repository to purge
   * @return the job, not yet started
   */
  public static RecycleBinPurger forRepository(HiscoreRepository repository) {
    return new RecycleBinPurger(repository::purgeExpired, Clock.systemUTC(), DEFAULT_INTERVAL);
  }

  /**
   * Creates a job that purges expired items and accounts and sends the deletion reminders every
   * {@link #DEFAULT_INTERVAL}.
   *
   * @param repository the repository of games and scores
   * @param users the repository of accounts
   * @param notifications the repository that stores the reminders
   * @return the job, not yet started
   */
  public static RecycleBinPurger forRepositories(HiscoreRepository repository, UserRepository users,
      NotificationRepository notifications) {
    Accounts accounts = new Accounts() {
      @Override
      public List<User> markedForDeletion() {
        return users.listMarkedForDeletion();
      }

      @Override
      public boolean deleteExpired(long userId, Instant cutoff) {
        return users.deleteExpired(userId, cutoff);
      }
    };
    Reminders reminders = new Reminders() {
      @Override
      public boolean wasSent(long userId, Reminder reminder, Instant since) {
        return notifications.existsSince(userId, NotificationRepository.Source.ACCOUNT_DELETION_REMINDER,
            reminder.title(), since);
      }

      @Override
      public void send(long userId, Reminder reminder, Instant since) {
        notifications.add(userId, NotificationRepository.Type.WARNING,
            NotificationRepository.Source.ACCOUNT_DELETION_REMINDER, reminder.title(), reminder.message(),
            ACCOUNT_URL);
      }
    };
    return new RecycleBinPurger(repository::purgeExpired, accounts, reminders, Clock.systemUTC(), DEFAULT_INTERVAL);
  }

  /**
   * Runs the job once, now.
   *
   * @return how many items were deleted
   */
  public HiscoreRepository.PurgeResult runOnce() {
    return purge.purgeExpired(clock.instant());
  }

  /**
   * Deletes the accounts marked for deletion {@link HiscoreRepository#RETENTION} ago or earlier, and sends the
   * reminders that are due to the others. An account whose last reminder is due skips the earlier one it missed. A
   * failure for one account is logged and does not stop the others.
   *
   * @return how many accounts were deleted and how many reminders were sent; zeros when the job has no accounts
   */
  public AccountResult runAccounts() {
    if (accounts == null) {
      return new AccountResult(0, 0);
    }
    Instant now = clock.instant();
    Instant cutoff = now.minus(HiscoreRepository.RETENTION).truncatedTo(ChronoUnit.SECONDS);
    List<User> marked = accounts.markedForDeletion();
    int deleted = 0;
    int sentNow = 0;
    for (User user : marked) {
      Instant since = user.deletionTime();
      try {
        if (!since.isAfter(cutoff)) {
          if (accounts.deleteExpired(user.id(), cutoff)) {
            deleted++;
          }
        }
        else if (remind(user.id(), since, now)) {
          sentNow++;
        }
      }
      catch (RuntimeException e) {
        LOG.log(System.Logger.Level.ERROR, "Processing the account {0} marked for deletion failed; retrying at the "
            + "next run.", user.id(), e);
      }
    }
    Set<String> current = new HashSet<>();
    marked.forEach(user -> current.add(user.id() + "@" + user.deletionTime()));
    sent.removeIf(reminder -> !current.contains(reminder.userId() + "@" + reminder.since()));
    return new AccountResult(deleted, sentNow);
  }

  private boolean remind(long userId, Instant since, Instant now) {
    if (reminders == null) {
      return false;
    }
    Duration elapsed = Duration.between(since, now);
    Reminder due = null;
    for (Reminder reminder : Reminder.values()) {
      if (elapsed.compareTo(reminder.afterMarking()) >= 0) {
        due = reminder;
      }
    }
    if (due == null) {
      return false;
    }
    SentReminder key = new SentReminder(userId, since, due);
    if (sent.contains(key)) {
      return false;
    }
    if (reminders.wasSent(userId, due, since)) {
      sent.add(key);
      return false;
    }
    reminders.send(userId, due, since);
    sent.add(key);
    return true;
  }

  /**
   * Starts running the job: once right away, then every interval.
   *
   * @throws IllegalStateException when the job already started
   */
  public synchronized void start() {
    if (executor != null) {
      throw new IllegalStateException("the recycle bin purger already started");
    }
    executor = Executors.newSingleThreadScheduledExecutor(task -> {
      Thread thread = new Thread(task, "recycle-bin-purger");
      thread.setDaemon(true);
      return thread;
    });
    executor.scheduleWithFixedDelay(this::runLogged, 0, interval.toMillis(), TimeUnit.MILLISECONDS);
  }

  /** Stops the job and waits briefly for a run in progress. Does nothing when the job is not running. */
  @Override
  public synchronized void close() {
    if (executor == null) {
      return;
    }
    executor.shutdown();
    try {
      if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
        executor.shutdownNow();
      }
    }
    catch (InterruptedException e) {
      executor.shutdownNow();
      Thread.currentThread().interrupt();
    }
    executor = null;
  }

  private void runLogged() {
    try {
      HiscoreRepository.PurgeResult result = runOnce();
      if (result.games() > 0 || result.scores() > 0) {
        LOG.log(System.Logger.Level.INFO, "Purged {0} games and {1} scores from the recycle bin.", result.games(),
            result.scores());
      }
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.ERROR, "Purging the recycle bin failed; retrying at the next run.", e);
    }
    try {
      AccountResult result = runAccounts();
      if (result.deleted() > 0 || result.reminders() > 0) {
        LOG.log(System.Logger.Level.INFO, "Deleted {0} accounts for good and sent {1} deletion reminders.",
            result.deleted(), result.reminders());
      }
    }
    catch (RuntimeException e) {
      LOG.log(System.Logger.Level.ERROR, "Purging the accounts failed; retrying at the next run.", e);
    }
  }
}
