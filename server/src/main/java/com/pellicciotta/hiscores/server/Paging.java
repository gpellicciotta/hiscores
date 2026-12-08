package com.pellicciotta.hiscores.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Pages a collection with the {@code page}, {@code page-bookmark}, and {@code page-size} parameters.
 *
 * <p>Without {@code page}, a route answers a JSON array of every element. With {@code page} ({@code first},
 * {@code next}, {@code prev}, or {@code last}), it answers a {@code Page} envelope. A bookmark is the opaque
 * identifier of the first or last element of a page, so a page stays stable while other rows come and go. The
 * collection is ordered by identifier, ascending or descending.</p>
 */
public final class Paging {
  /** The page size when the request names none. */
  public static final int DEFAULT_PAGE_SIZE = 50;
  /** The largest page size a request may ask for. */
  public static final int MAX_PAGE_SIZE = 200;

  private static final String BOOKMARK_PREFIX = "id:";

  /** Which page to read. */
  public enum Mode {
    /** The first page. */
    FIRST,
    /** The page after the bookmark. */
    NEXT,
    /** The page before the bookmark. */
    PREV,
    /** The last page. */
    LAST
  }

  /**
   * What a request asks for.
   *
   * @param mode the page to read, or {@code null} for every element without an envelope
   * @param size the page size
   * @param cursor the identifier the bookmark stands for; only used by {@link Mode#NEXT} and {@link Mode#PREV}
   * @param descending whether the collection is shown with the highest identifier first
   */
  public record Query(Mode mode, int size, long cursor, boolean descending) {
    /**
     * Returns the key range, the order, and the row limit that read this page from a table ordered by identifier.
     * The rows come back in the order of the fetch, which is the reverse of the display order for {@code prev} and
     * {@code last}; {@link Paging#render} puts them right. The limit is one more than the page size, so a surplus row
     * tells that more rows follow in the direction of the fetch.
     *
     * @return the fetch
     */
    public Fetch fetch() {
      if (mode == null) {
        return new Fetch(null, null, descending, Integer.MAX_VALUE);
      }
      int limit = size + 1;
      return switch (mode) {
        case FIRST -> new Fetch(null, null, descending, limit);
        case LAST -> new Fetch(null, null, !descending, limit);
        case NEXT -> descending ? new Fetch(null, cursor, true, limit) : new Fetch(cursor, null, false, limit);
        case PREV -> descending ? new Fetch(cursor, null, false, limit) : new Fetch(null, cursor, true, limit);
      };
    }
  }

  /**
   * A read of identifier-ordered rows: the identifiers strictly between the bounds, in one direction, up to a limit.
   *
   * @param after only rows with a higher identifier, or {@code null} for no lower bound
   * @param before only rows with a lower identifier, or {@code null} for no upper bound
   * @param descending whether to read the highest identifier first
   * @param limit the most rows to read
   */
  public record Fetch(Long after, Long before, boolean descending, int limit) {
    /**
     * Returns the {@code WHERE} clause that applies the bounds, or an empty string when there are none. Bind its
     * values with {@link #bind}.
     *
     * @param idColumn the quoted identifier column, such as {@code `id`}
     * @param otherCondition a condition that always applies, or {@code null}
     * @return the clause with a leading space
     */
    public String where(String idColumn, String otherCondition) {
      List<String> conditions = new ArrayList<>();
      if (otherCondition != null) {
        conditions.add(otherCondition);
      }
      if (after != null) {
        conditions.add(idColumn + " > ?");
      }
      if (before != null) {
        conditions.add(idColumn + " < ?");
      }
      return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    /**
     * Returns the {@code ORDER BY} and {@code LIMIT} clauses.
     *
     * @param idColumn the quoted identifier column
     * @return the clauses with a leading space
     */
    public String orderAndLimit(String idColumn) {
      return " ORDER BY " + idColumn + (descending ? " DESC" : " ASC") + " LIMIT " + limit;
    }

    /**
     * Binds the values of {@link #where} to a statement.
     *
     * @param statement the statement
     * @param firstIndex the index of the first placeholder of the bounds
     * @throws SQLException when the database refuses a value
     */
    public void bind(PreparedStatement statement, int firstIndex) throws SQLException {
      int index = firstIndex;
      if (after != null) {
        statement.setLong(index++, after);
      }
      if (before != null) {
        statement.setLong(index, before);
      }
    }
  }

  private Paging() {
  }

  /**
   * Reads the paging parameters of a request.
   *
   * @param request the request
   * @param descending whether the collection is shown with the highest identifier first
   * @return what the request asks for
   * @throws ApiException {@code 400 invalid-parameter} for a page size outside 1 to 200, an unknown {@code page}, or a
   *     missing or malformed bookmark where one is needed
   */
  public static Query parse(ApiRequest request, boolean descending) {
    int size = request.intQueryParameter("page-size", DEFAULT_PAGE_SIZE, 1, MAX_PAGE_SIZE);
    String page = request.queryParameter("page");
    if (page == null) {
      return new Query(null, size, 0, descending);
    }
    Mode mode = switch (page) {
      case "first" -> Mode.FIRST;
      case "next" -> Mode.NEXT;
      case "prev" -> Mode.PREV;
      case "last" -> Mode.LAST;
      default -> throw new ApiException(400, "invalid-parameter",
          "'page' must be first, next, prev, or last");
    };
    long cursor = 0;
    if (mode == Mode.NEXT || mode == Mode.PREV) {
      cursor = decodeBookmark(request.queryParameter("page-bookmark"));
    }
    return new Query(mode, size, cursor, descending);
  }

  /**
   * Builds the response of a collection route.
   *
   * @param query what the request asked for
   * @param fetched the rows the {@link Query#fetch() fetch} read, in the order of the fetch
   * @param key reads the identifier of a row
   * @param json writes a row
   * @param <T> the row type
   * @return a JSON array without {@code page}, otherwise a {@code Page} envelope
   */
  public static <T> JsonElement render(Query query, List<T> fetched, ToLongFunction<T> key,
      Function<T, JsonElement> json) {
    List<T> rows = new ArrayList<>(fetched);
    if (query.mode() == null) {
      JsonArray all = new JsonArray();
      rows.forEach(row -> all.add(json.apply(row)));
      return all;
    }
    boolean more = rows.size() > query.size();
    if (more) {
      rows = new ArrayList<>(rows.subList(0, query.size()));
    }
    if (query.mode() == Mode.PREV || query.mode() == Mode.LAST) {
      Collections.reverse(rows);
    }
    boolean earlier = switch (query.mode()) {
      case FIRST -> false;
      case NEXT -> true;
      case PREV, LAST -> more;
    };
    boolean later = switch (query.mode()) {
      case FIRST, NEXT -> more;
      case PREV -> true;
      case LAST -> false;
    };
    JsonArray elements = new JsonArray();
    rows.forEach(row -> elements.add(json.apply(row)));
    JsonObject page = new JsonObject();
    page.add("elements", elements);
    page.addProperty("page-size", query.size());
    page.add("start-bookmark", rows.isEmpty() || !earlier ? JsonNull.INSTANCE
        : new JsonPrimitive(encodeBookmark(key.applyAsLong(rows.get(0)))));
    page.add("end-bookmark", rows.isEmpty() || !later ? JsonNull.INSTANCE
        : new JsonPrimitive(encodeBookmark(key.applyAsLong(rows.get(rows.size() - 1)))));
    return page;
  }

  private static String encodeBookmark(long id) {
    return Base64.getUrlEncoder().withoutPadding()
        .encodeToString((BOOKMARK_PREFIX + id).getBytes(StandardCharsets.UTF_8));
  }

  private static long decodeBookmark(String bookmark) {
    if (bookmark == null || bookmark.isEmpty()) {
      throw new ApiException(400, "invalid-parameter", "'page-bookmark' is required with 'next' and 'prev'");
    }
    try {
      String text = new String(Base64.getUrlDecoder().decode(bookmark), StandardCharsets.UTF_8);
      if (text.startsWith(BOOKMARK_PREFIX)) {
        long id = Long.parseLong(text.substring(BOOKMARK_PREFIX.length()));
        if (id > 0) {
          return id;
        }
      }
    }
    catch (IllegalArgumentException ignored) {
      // Falls through to the error below.
    }
    throw new ApiException(400, "invalid-parameter", "'page-bookmark' is not a bookmark of this server");
  }
}
