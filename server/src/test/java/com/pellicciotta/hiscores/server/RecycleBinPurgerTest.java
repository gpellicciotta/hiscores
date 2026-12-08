package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RecycleBinPurgerTest {
  private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");
  private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

  @Test
  void runOncePurgesAsOfTheClockTimeAndReturnsTheResult() {
    List<Instant> seen = new CopyOnWriteArrayList<>();
    RecycleBinPurger purger = new RecycleBinPurger(now -> {
      seen.add(now);
      return new HiscoreRepository.PurgeResult(2, 5);
    }, CLOCK, Duration.ofHours(1));
    assertEquals(new HiscoreRepository.PurgeResult(2, 5), purger.runOnce());
    assertEquals(List.of(NOW), seen);
  }

  @Test
  void startRunsTheJobRepeatedlyUntilClosed() throws InterruptedException {
    CountDownLatch runs = new CountDownLatch(3);
    AtomicInteger count = new AtomicInteger();
    RecycleBinPurger purger = new RecycleBinPurger(now -> {
      count.incrementAndGet();
      runs.countDown();
      return new HiscoreRepository.PurgeResult(0, 0);
    }, CLOCK, Duration.ofMillis(10));
    purger.start();
    assertTrue(runs.await(20, TimeUnit.SECONDS));
    purger.close();
    int stopped = count.get();
    Thread.sleep(100);
    assertEquals(stopped, count.get());
  }

  @Test
  void aFailedRunDoesNotStopLaterRuns() throws InterruptedException {
    CountDownLatch runs = new CountDownLatch(3);
    RecycleBinPurger purger = new RecycleBinPurger(now -> {
      runs.countDown();
      throw new HiscoreRepository.RepositoryException(new java.sql.SQLException("down"));
    }, CLOCK, Duration.ofMillis(10));
    purger.start();
    assertTrue(runs.await(20, TimeUnit.SECONDS));
    purger.close();
  }

  @Test
  void runOncePropagatesFailures() {
    RecycleBinPurger purger = new RecycleBinPurger(now -> {
      throw new IllegalStateException("boom");
    }, CLOCK, Duration.ofHours(1));
    assertThrows(IllegalStateException.class, purger::runOnce);
  }

  @Test
  void startTwiceIsRejected() {
    RecycleBinPurger purger = new RecycleBinPurger(now -> new HiscoreRepository.PurgeResult(0, 0), CLOCK,
        Duration.ofHours(1));
    purger.start();
    try {
      assertThrows(IllegalStateException.class, purger::start);
    }
    finally {
      purger.close();
    }
  }

  @Test
  void nonPositiveIntervalIsRejected() {
    assertThrows(IllegalArgumentException.class,
        () -> new RecycleBinPurger(now -> new HiscoreRepository.PurgeResult(0, 0), CLOCK, Duration.ZERO));
    assertFalse(RecycleBinPurger.DEFAULT_INTERVAL.isNegative());
  }
}
