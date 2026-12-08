package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pellicciotta.hiscores.server.UserRepository.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

  /** The accounts and reminders a test observes, with a settable clock. */
  private static final class AccountFixture {
    private static final Instant MARKED = Instant.parse("2026-11-01T08:00:00Z");

    final List<User> marked = new ArrayList<>();
    final List<String> deleted = new ArrayList<>();
    final List<String> reminders = new ArrayList<>();
    /** What the notifications table remembers; a user can discard a reminder, which empties it. */
    final Set<String> stored = new HashSet<>();
    final Set<Long> failing = new HashSet<>();
    final List<Instant> cutoffs = new ArrayList<>();
    boolean undoneMeanwhile;
    Instant time = MARKED;

    RecycleBinPurger purger() {
      Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
          return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
          return this;
        }

        @Override
        public Instant instant() {
          return time;
        }
      };
      RecycleBinPurger.Accounts accounts = new RecycleBinPurger.Accounts() {
        @Override
        public List<User> markedForDeletion() {
          return List.copyOf(marked);
        }

        @Override
        public boolean deleteExpired(long userId, Instant cutoff) {
          cutoffs.add(cutoff);
          if (failing.contains(userId)) {
            throw new IllegalStateException("boom");
          }
          if (undoneMeanwhile) {
            return false;
          }
          deleted.add("user-" + userId);
          return true;
        }
      };
      RecycleBinPurger.Reminders notifications = new RecycleBinPurger.Reminders() {
        @Override
        public boolean wasSent(long userId, RecycleBinPurger.Reminder reminder, Instant since) {
          return stored.contains(key(userId, reminder, since));
        }

        @Override
        public void send(long userId, RecycleBinPurger.Reminder reminder, Instant since) {
          if (failing.contains(-userId)) {
            throw new IllegalStateException("notification store down");
          }
          reminders.add("user-" + userId + ":" + reminder);
          stored.add(key(userId, reminder, since));
        }
      };
      return new RecycleBinPurger(now -> new HiscoreRepository.PurgeResult(0, 0), accounts, notifications, clock,
          Duration.ofHours(1));
    }

    private static String key(long userId, RecycleBinPurger.Reminder reminder, Instant since) {
      return userId + "/" + reminder + "/" + since;
    }

    User mark(long id, Instant deletionTime) {
      User user = new User(id, null, "User " + id, "user" + id + "@example.com", List.of("owner"), "UTC", MARKED,
          MARKED, deletionTime);
      marked.add(user);
      return user;
    }

    void at(Duration afterMarking) {
      time = MARKED.plus(afterMarking);
    }
  }

  @Test
  void anAccountNeitherRemindsNorPurgesBeforeHalfWay() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.at(Duration.ofDays(15).minusSeconds(1));

    assertEquals(new RecycleBinPurger.AccountResult(0, 0), fixture.purger().runAccounts());
    assertEquals(List.of(), fixture.reminders);
    assertEquals(List.of(), fixture.deleted);
  }

  @Test
  void anAccountGetsTheHalfWayReminderOnDayFifteen() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.at(Duration.ofDays(15));

    assertEquals(new RecycleBinPurger.AccountResult(0, 1), fixture.purger().runAccounts());
    assertEquals(List.of("user-1:HALF_WAY"), fixture.reminders);
    assertEquals(List.of(), fixture.deleted);
  }

  @Test
  void anAccountGetsTheLastDayReminderOneDayBeforeThePurge() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    RecycleBinPurger purger = fixture.purger();
    fixture.at(Duration.ofDays(15));
    purger.runAccounts();
    fixture.at(Duration.ofDays(29).minusSeconds(1));
    assertEquals(new RecycleBinPurger.AccountResult(0, 0), purger.runAccounts());
    fixture.at(Duration.ofDays(29));

    assertEquals(new RecycleBinPurger.AccountResult(0, 1), purger.runAccounts());
    assertEquals(List.of("user-1:HALF_WAY", "user-1:LAST_DAY"), fixture.reminders);
    assertEquals(List.of(), fixture.deleted);
  }

  @Test
  void anAccountIsPurged30DaysAfterItsDeletionTimeAndGetsNoReminder() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    RecycleBinPurger purger = fixture.purger();
    fixture.at(Duration.ofDays(30).minusSeconds(1));
    assertEquals(new RecycleBinPurger.AccountResult(0, 1), purger.runAccounts());
    fixture.at(Duration.ofDays(30));

    assertEquals(new RecycleBinPurger.AccountResult(1, 0), purger.runAccounts());
    assertEquals(List.of("user-1"), fixture.deleted);
    assertEquals(List.of("user-1:LAST_DAY"), fixture.reminders);
    assertEquals(AccountFixture.MARKED, fixture.cutoffs.get(0));
  }

  @Test
  void aReminderIsNeverSentTwiceEvenAfterTheUserDiscardedIt() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    RecycleBinPurger purger = fixture.purger();
    fixture.at(Duration.ofDays(16));
    purger.runAccounts();
    fixture.stored.clear();
    fixture.at(Duration.ofDays(16).plusHours(1));
    purger.runAccounts();
    purger.runAccounts();

    assertEquals(List.of("user-1:HALF_WAY"), fixture.reminders);
  }

  @Test
  void aRestartedJobFindsTheSentReminderInTheStore() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.at(Duration.ofDays(16));
    fixture.purger().runAccounts();

    assertEquals(new RecycleBinPurger.AccountResult(0, 0), fixture.purger().runAccounts());
    assertEquals(List.of("user-1:HALF_WAY"), fixture.reminders);
  }

  @Test
  void anAccountFirstSeenOnTheLastDayGetsOnlyTheLastDayReminder() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.at(Duration.ofDays(29).plusHours(5));

    fixture.purger().runAccounts();

    assertEquals(List.of("user-1:LAST_DAY"), fixture.reminders);
  }

  @Test
  void anAccountMarkedAgainAfterAnUndoGetsItsRemindersAgain() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    RecycleBinPurger purger = fixture.purger();
    fixture.at(Duration.ofDays(16));
    purger.runAccounts();
    fixture.marked.clear();
    Instant again = fixture.time.plus(Duration.ofDays(1));
    fixture.mark(1, again);
    fixture.time = again.plus(Duration.ofDays(15));

    purger.runAccounts();

    assertEquals(List.of("user-1:HALF_WAY", "user-1:HALF_WAY"), fixture.reminders);
  }

  @Test
  void anAccountThatWasUndoneBeforeTheDeleteIsNotCounted() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.undoneMeanwhile = true;
    fixture.at(Duration.ofDays(31));

    assertEquals(new RecycleBinPurger.AccountResult(0, 0), fixture.purger().runAccounts());
  }

  @Test
  void aFailureForOneAccountDoesNotStopTheOthers() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(1, AccountFixture.MARKED);
    fixture.mark(2, AccountFixture.MARKED);
    fixture.mark(3, AccountFixture.MARKED.plus(Duration.ofDays(20)));
    fixture.failing.add(1L);
    fixture.failing.add(-3L);
    fixture.at(Duration.ofDays(35));

    assertEquals(new RecycleBinPurger.AccountResult(1, 0), fixture.purger().runAccounts());
    assertEquals(List.of("user-2"), fixture.deleted);
  }

  @Test
  void aReminderThatFailedToSendIsTriedAgainAtTheNextRun() {
    AccountFixture fixture = new AccountFixture();
    fixture.mark(3, AccountFixture.MARKED);
    fixture.failing.add(-3L);
    RecycleBinPurger purger = fixture.purger();
    fixture.at(Duration.ofDays(16));
    purger.runAccounts();
    fixture.failing.clear();

    assertEquals(new RecycleBinPurger.AccountResult(0, 1), purger.runAccounts());
    assertEquals(List.of("user-3:HALF_WAY"), fixture.reminders);
  }

  @Test
  void aJobWithoutAccountsReportsNothing() {
    RecycleBinPurger purger =
        new RecycleBinPurger(now -> new HiscoreRepository.PurgeResult(0, 0), CLOCK, Duration.ofHours(1));

    assertEquals(new RecycleBinPurger.AccountResult(0, 0), purger.runAccounts());
  }

  @Test
  void theReminderTextsNameTheDaysLeft() {
    assertEquals("Account deletion in 15 days", RecycleBinPurger.Reminder.HALF_WAY.title());
    assertEquals("Account deletion in 1 day", RecycleBinPurger.Reminder.LAST_DAY.title());
    assertTrue(RecycleBinPurger.Reminder.HALF_WAY.message().contains("15 days"));
    assertTrue(RecycleBinPurger.Reminder.LAST_DAY.message().contains("1 day"));
  }
}
