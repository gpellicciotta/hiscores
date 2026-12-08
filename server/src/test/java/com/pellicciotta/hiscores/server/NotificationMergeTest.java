package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NotificationMergeTest {
  @Test
  void aSingleScoreMessageCountsAsOne() {
    assertEquals(1, NotificationRepository.scoreCount("Nora scored 4,310 and took rank 1."));
  }

  @Test
  void aMergedMessageCountsItsScores() {
    assertEquals(12, NotificationRepository.scoreCount("12 new scores on Snake."));
  }

  @Test
  void mergedTextNamesTheGameAndTheCount() {
    assertEquals("3 new scores on Snake.", NotificationRepository.mergedMessage(3, "Snake"));
    assertEquals("New scores on Snake", NotificationRepository.mergedTitle("Snake"));
  }

  @Test
  void singleScoreTextFormatsTheScoreWithGrouping() {
    assertEquals("Nora scored 4,310 and took rank 1.", NotificationRepository.scoreMessage("Nora", 4310, 1));
    assertEquals("New score on Snake", NotificationRepository.scoreTitle("Snake"));
  }
}
