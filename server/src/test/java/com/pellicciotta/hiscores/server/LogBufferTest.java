package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pellicciotta.hiscores.server.LogBuffer.Entry;
import com.pellicciotta.hiscores.server.LogBuffer.Severity;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.junit.jupiter.api.Test;

class LogBufferTest {
  private static final Paging.Fetch NEWEST_FIRST = new Paging.Fetch(null, null, true, Integer.MAX_VALUE);

  private static List<String> messages(List<Entry> entries) {
    return entries.stream().map(Entry::message).toList();
  }

  @Test
  void dropsTheOldestEntriesBeyondItsCapacity() {
    LogBuffer buffer = new LogBuffer(3);
    for (int index = 1; index <= 5; index++) {
      buffer.add(Severity.INFO, "hiscores.test", "message " + index);
    }

    assertEquals(List.of("message 5", "message 4", "message 3"), messages(buffer.page(NEWEST_FIRST, null, null)));
  }

  @Test
  void numbersEntriesInArrivalOrderAndKeepsTheNumbersAfterDropping() {
    LogBuffer buffer = new LogBuffer(2);
    buffer.add(Severity.INFO, "a", "one");
    buffer.add(Severity.INFO, "a", "two");
    buffer.add(Severity.INFO, "a", "three");

    List<Entry> entries = buffer.page(NEWEST_FIRST, null, null);

    assertEquals(3, entries.get(0).id());
    assertEquals(2, entries.get(1).id());
    assertTrue(entries.get(0).creationTime() != null);
  }

  @Test
  void keepsEntriesAtTheLevelOrWorse() {
    LogBuffer buffer = new LogBuffer(10);
    buffer.add(Severity.DEBUG, "a", "d");
    buffer.add(Severity.INFO, "a", "i");
    buffer.add(Severity.WARNING, "a", "w");
    buffer.add(Severity.ERROR, "a", "e");

    assertEquals(List.of("e", "w", "i", "d"), messages(buffer.page(NEWEST_FIRST, Severity.DEBUG, null)));
    assertEquals(List.of("e", "w", "i"), messages(buffer.page(NEWEST_FIRST, Severity.INFO, null)));
    assertEquals(List.of("e", "w"), messages(buffer.page(NEWEST_FIRST, Severity.WARNING, null)));
    assertEquals(List.of("e"), messages(buffer.page(NEWEST_FIRST, Severity.ERROR, null)));
  }

  @Test
  void matchesTextInTheLoggerOrTheMessageIgnoringCase() {
    LogBuffer buffer = new LogBuffer(10);
    buffer.add(Severity.INFO, "hiscores.scores", "Score of game 2 ignored");
    buffer.add(Severity.INFO, "hiscores.users", "User signed in");
    buffer.add(Severity.INFO, "other", "Nothing");

    assertEquals(List.of("Score of game 2 ignored"), messages(buffer.page(NEWEST_FIRST, null, "GAME 2")));
    assertEquals(List.of("User signed in", "Score of game 2 ignored"),
        messages(buffer.page(NEWEST_FIRST, null, "HISCORES.")));
    assertEquals(List.of(), messages(buffer.page(NEWEST_FIRST, null, "absent")));
  }

  @Test
  void readsAPageInEitherDirectionWithBounds() {
    LogBuffer buffer = new LogBuffer(10);
    for (int index = 1; index <= 6; index++) {
      buffer.add(Severity.INFO, "a", "m" + index);
    }

    assertEquals(List.of("m6", "m5", "m4"), messages(buffer.page(new Paging.Fetch(null, null, true, 3), null, null)));
    assertEquals(List.of("m3", "m2", "m1"), messages(buffer.page(new Paging.Fetch(null, 4L, true, 3), null, null)));
    assertEquals(List.of("m1", "m2"), messages(buffer.page(new Paging.Fetch(null, null, false, 2), null, null)));
    assertEquals(List.of("m5", "m6"), messages(buffer.page(new Paging.Fetch(4L, null, false, 5), null, null)));
  }

  @Test
  void neverStoresARegisteredSecretOrABearerToken() {
    LogBuffer buffer = new LogBuffer(10);
    buffer.addSecret("shut-down-s3cret");
    buffer.add(Severity.WARNING, "a", "token shut-down-s3cret leaked");
    buffer.add(Severity.WARNING, "shut-down-s3cret", "header Authorization: Bearer abc123.def failed");

    List<Entry> entries = buffer.page(NEWEST_FIRST, null, null);

    assertFalse(entries.get(0).message().contains("abc123"));
    assertTrue(entries.get(0).message().contains("Bearer ***"));
    assertFalse(entries.get(0).logger().contains("shut-down-s3cret"));
    assertEquals("token *** leaked", entries.get(1).message());
    assertEquals(List.of(), messages(buffer.page(NEWEST_FIRST, null, "s3cret")));
  }

  @Test
  void capturesJavaLoggingRecordsWithTheirSeverityLoggerAndFormattedMessage() {
    LogBuffer buffer = new LogBuffer(10);
    LogRecord warning = new LogRecord(Level.WARNING, "Score of game {0} ignored");
    warning.setParameters(new Object[] {2});
    warning.setLoggerName("hiscores.scores");
    buffer.publish(warning);
    LogRecord fine = new LogRecord(Level.FINE, "detail");
    buffer.publish(fine);
    LogRecord severe = new LogRecord(Level.SEVERE, "boom");
    severe.setThrown(new IllegalStateException("bad state"));
    buffer.publish(severe);

    List<Entry> entries = buffer.page(NEWEST_FIRST, null, null);

    assertEquals(Severity.ERROR, entries.get(0).severity());
    assertEquals("boom: IllegalStateException: bad state", entries.get(0).message());
    assertEquals(Severity.DEBUG, entries.get(1).severity());
    assertEquals("", entries.get(1).logger());
    assertEquals(Severity.WARNING, entries.get(2).severity());
    assertEquals("hiscores.scores", entries.get(2).logger());
    assertEquals("Score of game 2 ignored", entries.get(2).message());
  }

  @Test
  void parsesSeverityNamesAndRejectsOthers() {
    assertEquals(Severity.WARNING, Severity.fromWire("warning"));
    assertEquals("error", Severity.ERROR.wire());
    assertThrows(IllegalArgumentException.class, () -> Severity.fromWire("loud"));
    assertThrows(IllegalArgumentException.class, () -> new LogBuffer(0));
  }
}
