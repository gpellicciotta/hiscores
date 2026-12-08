package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pellicciotta.hiscores.server.ChangelogParser.Release;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangelogParserTest {
  private static final String SAMPLE = """
      # Versioned Changes

      A summary.

      > Areas used are `BackEnd` and `Docs`.

      ---

      ## v0.3.0-pre
      - BackEnd: Added the `Thing`.
      - Plain text without a category.

      ## v0.2.0 [2026-11-20]
      - Docs: Froze the docs.

      ## v0.1.1 [released: 2026-11-10] [broken]
      - Security: Shipped a flaw.

      ## v0.1.0 [released: 2026-11-01] [gcp: rev-7]
      - BackEnd: Shipped the first release,
        which spans two lines.
      - CLI: Added `start`: it runs the server.
      """;

  @Test
  void keepsTheReleasesInFileOrderWithoutThePrefixV() {
    List<Release> releases = ChangelogParser.parse(SAMPLE);

    assertEquals(List.of("0.3.0-pre", "0.2.0", "0.1.1", "0.1.0"), releases.stream().map(Release::version).toList());
  }

  @Test
  void derivesTheStatusAndDateFromTheHeadingTags() {
    List<Release> releases = ChangelogParser.parse(SAMPLE);

    assertEquals("in-development", releases.get(0).status());
    assertEquals(null, releases.get(0).date());
    assertEquals("frozen", releases.get(1).status());
    assertEquals("2026-11-20", releases.get(1).date());
    assertEquals("broken", releases.get(2).status());
    assertEquals("2026-11-10", releases.get(2).date());
    assertEquals("released", releases.get(3).status());
    assertEquals("2026-11-01", releases.get(3).date());
  }

  @Test
  void splitsEachBulletAtItsFirstColonAndSpaceIntoCategoryAndText() {
    List<Release> releases = ChangelogParser.parse(SAMPLE);

    assertEquals("BackEnd", releases.get(0).entries().get(0).category());
    assertEquals("Added the `Thing`.", releases.get(0).entries().get(0).text());
    assertEquals("Other", releases.get(0).entries().get(1).category());
    assertEquals("Plain text without a category.", releases.get(0).entries().get(1).text());
    assertEquals("CLI", releases.get(3).entries().get(1).category());
    assertEquals("Added `start`: it runs the server.", releases.get(3).entries().get(1).text());
  }

  @Test
  void joinsIndentedContinuationLinesWithASpace() {
    List<Release> releases = ChangelogParser.parse(SAMPLE);

    assertEquals("Shipped the first release, which spans two lines.", releases.get(3).entries().get(0).text());
  }

  @Test
  void ignoresTextBeforeTheFirstReleaseHeading() {
    assertEquals(4, ChangelogParser.parse(SAMPLE).size());
    assertTrue(ChangelogParser.parse("# Versioned Changes\n\nNothing yet.\n").isEmpty());
  }

  @Test
  void readsNothingFromAMissingFile(@TempDir Path directory) throws IOException {
    assertEquals(Optional.empty(), ChangelogParser.read(directory.resolve("CHANGELOG.md")));
    assertEquals(Optional.empty(), ChangelogParser.read(null));

    Path file = Files.writeString(directory.resolve("CHANGELOG.md"), SAMPLE);
    assertEquals(4, ChangelogParser.read(file).orElseThrow().size());
  }

  @Test
  void rendersTheWireShapeWithNullDatesAndEntries() {
    JsonObject json = ChangelogParser.toJson(ChangelogParser.parse(SAMPLE));

    JsonArray releases = json.getAsJsonArray("releases");
    JsonObject first = releases.get(0).getAsJsonObject();
    assertEquals("0.3.0-pre", first.get("version").getAsString());
    assertEquals("in-development", first.get("status").getAsString());
    assertTrue(first.get("date").isJsonNull());
    assertEquals("BackEnd", first.getAsJsonArray("entries").get(0).getAsJsonObject().get("category").getAsString());
    assertEquals("2026-11-20", releases.get(1).getAsJsonObject().get("date").getAsString());
  }
}
