package com.pellicciotta.hiscores.server;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Background job that deletes recycle bin items for good once they are {@link HiscoreRepository#RETENTION} old.
 *
 * <p>A failed run is logged and the next run tries again.</p>
 */
public final class RecycleBinPurger implements AutoCloseable {
  /** How often the job runs unless configured otherwise. */
  public static final Duration DEFAULT_INTERVAL = Duration.ofHours(1);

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

  private final Purge purge;
  private final Clock clock;
  private final Duration interval;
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
    if (interval.isZero() || interval.isNegative()) {
      throw new IllegalArgumentException("interval must be positive: " + interval);
    }
    this.purge = purge;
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
   * Runs the job once, now.
   *
   * @return how many items were deleted
   */
  public HiscoreRepository.PurgeResult runOnce() {
    return purge.purgeExpired(clock.instant());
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
  }
}
