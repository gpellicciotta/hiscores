package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads {@code CHANGELOG.md} into releases for {@code GET /api/changelog}.
 *
 * <p>A release starts at a {@code ## v{{version}}} heading, optionally followed by tags in square brackets:
 * {@code [released: {{date}}]}, {@code [{{date}}]}, and {@code [broken]}. Other tags, such as a deployment revision,
 * are ignored. Each {@code - } bullet is an entry; indented lines that follow it continue it. Text outside releases is
 * ignored.</p>
 */
public final class ChangelogParser {
  private static final Pattern HEADING = Pattern.compile("^##\\s+v(\\S+)(.*)$");
  private static final Pattern TAG = Pattern.compile("\\[([^\\]]*)]");
  private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
  private static final String OTHER = "Other";

  /**
   * One bullet of a release.
   *
   * @param category the text before the first {@code : }, or {@code Other}
   * @param text the rest, with its inline Markdown
   */
  public record Entry(String category, String text) {
  }

  /**
   * One release.
   *
   * @param version the version without the {@code v} prefix
   * @param status {@code released}, {@code frozen}, {@code broken}, or {@code in-development}
   * @param date the {@code YYYY-MM-DD} release or freeze date, or {@code null}
   * @param entries the bullets in file order
   */
  public record Release(String version, String status, String date, List<Entry> entries) {
  }

  private ChangelogParser() {
  }

  /**
   * Parses a changelog.
   *
   * @param markdown the file text
   * @return the releases in file order, which is most recent first
   */
  public static List<Release> parse(String markdown) {
    List<Release> releases = new ArrayList<>();
    String version = null;
    String tags = "";
    List<StringBuilder> bullets = new ArrayList<>();
    for (String line : markdown.split("\\R", -1)) {
      Matcher heading = HEADING.matcher(line);
      if (heading.matches()) {
        addRelease(releases, version, tags, bullets);
        version = heading.group(1);
        tags = heading.group(2);
        bullets = new ArrayList<>();
      }
      else if (line.startsWith("#")) {
        addRelease(releases, version, tags, bullets);
        version = null;
        bullets = new ArrayList<>();
      }
      else if (version != null && line.startsWith("- ")) {
        bullets.add(new StringBuilder(line.substring(2).strip()));
      }
      else if (version != null && !bullets.isEmpty() && !line.isBlank() && Character.isWhitespace(line.charAt(0))) {
        bullets.get(bullets.size() - 1).append(' ').append(line.strip());
      }
    }
    addRelease(releases, version, tags, bullets);
    return releases;
  }

  /**
   * Reads and parses a changelog file.
   *
   * @param file the {@code CHANGELOG.md}, or {@code null}
   * @return the releases, or empty when there is no such file
   * @throws UncheckedIOException when the file exists but cannot be read
   */
  public static Optional<List<Release>> read(Path file) {
    if (file == null || !Files.isRegularFile(file)) {
      return Optional.empty();
    }
    try {
      return Optional.of(parse(Files.readString(file, StandardCharsets.UTF_8)));
    }
    catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Renders the {@code Changelog} object of the REST API.
   *
   * @param releases the releases
   * @return {@code {"releases": [...]}}
   */
  public static JsonObject toJson(List<Release> releases) {
    JsonArray array = new JsonArray();
    for (Release release : releases) {
      JsonObject json = new JsonObject();
      json.addProperty("version", release.version());
      json.addProperty("status", release.status());
      json.add("date", release.date() == null ? JsonNull.INSTANCE : new com.google.gson.JsonPrimitive(release.date()));
      JsonArray entries = new JsonArray();
      for (Entry entry : release.entries()) {
        JsonObject item = new JsonObject();
        item.addProperty("category", entry.category());
        item.addProperty("text", entry.text());
        entries.add(item);
      }
      json.add("entries", entries);
      array.add(json);
    }
    JsonObject body = new JsonObject();
    body.add("releases", array);
    return body;
  }

  private static void addRelease(List<Release> releases, String version, String tags, List<StringBuilder> bullets) {
    if (version == null) {
      return;
    }
    boolean broken = false;
    String releasedDate = null;
    String frozenDate = null;
    Matcher tag = TAG.matcher(tags);
    while (tag.find()) {
      String text = tag.group(1).strip();
      if (text.equals("broken")) {
        broken = true;
      }
      else if (text.startsWith("released:") && DATE.matcher(text.substring("released:".length()).strip()).matches()) {
        releasedDate = text.substring("released:".length()).strip();
      }
      else if (DATE.matcher(text).matches()) {
        frozenDate = text;
      }
    }
    String status = broken ? "broken" : releasedDate != null ? "released" : frozenDate != null ? "frozen"
        : "in-development";
    String date = releasedDate != null ? releasedDate : frozenDate;
    List<Entry> entries = new ArrayList<>();
    for (StringBuilder bullet : bullets) {
      String text = bullet.toString();
      int split = text.indexOf(": ");
      entries.add(split > 0 ? new Entry(text.substring(0, split), text.substring(split + 2).strip())
          : new Entry(OTHER, text));
    }
    releases.add(new Release(version, status, date, List.copyOf(entries)));
  }
}
