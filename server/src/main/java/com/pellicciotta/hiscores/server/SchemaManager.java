package com.pellicciotta.hiscores.server;

import com.pellicciotta.support.app.Version;
import com.pellicciotta.support.sql.SqlExecutor;
import com.pellicciotta.support.utils.Range;
import java.sql.Connection;
import java.util.List;

/**
 * Sets up, upgrades, and drops the MariaDB schema from the bundled scripts under {@code sql/mysql/}.
 *
 * <p>Each script holds statements that a {@code -- <X.Y>} comment tags with a version. {@link SqlExecutor} runs only the
 * statements whose tag falls in the version range of the operation.</p>
 */
public final class SchemaManager {
  /** The script that creates the whole schema at {@link Versions#getCodebaseVersion()}. */
  static final String SETUP_SCRIPT = "/sql/mysql/setup-db.sql";
  /** The script with one tagged block per version, to upgrade an existing schema. */
  static final String UPGRADE_SCRIPT = "/sql/mysql/upgrade-db.sql";
  /** The script that removes every table. */
  static final String DROP_SCRIPT = "/sql/mysql/drop-db.sql";

  private static final String NO_ACTIVE_VERSION = "The repository records no active version, so an upgrade cannot tell which "
      + "migrations to run; recreate the database or mark one version in the versions table as active";

  private final SqlExecutor sql;

  /**
   * Creates a manager.
   *
   * @param connection the connection to use; the caller closes it
   */
  public SchemaManager(Connection connection) {
    this.sql = new SqlExecutor(connection);
  }

  /** Thrown when the schema cannot be set up, upgraded, or dropped. */
  public static final class SchemaException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    SchemaException(String message) {
      super(message);
    }

    SchemaException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  /**
   * Creates the schema at the codebase version. Tables that exist stay as they are, so running it again changes nothing.
   *
   * @throws SchemaException when a statement fails
   */
  public void setup() {
    run(SETUP_SCRIPT, Range.of(null, Versions.getCodebaseVersion()), "set up");
  }

  /**
   * Removes every table of the schema, with their data.
   *
   * @throws SchemaException when a statement fails
   */
  public void drop() {
    run(DROP_SCRIPT, Range.of(null, Versions.getCodebaseVersion()), "drop");
  }

  /**
   * Returns the version that the {@code versions} table marks as active.
   *
   * @return the version, or {@code null} when the table is missing or marks no version, or more than one, as active
   * @throws SchemaException when the database cannot be queried
   */
  public Version activeVersion() {
    try {
      if (!tableExists("versions")) {
        return null;
      }
      List<String> active = sql.fetchAll(row -> row.getString(1), "SELECT `version` FROM `versions` WHERE `deletion-time` IS NULL");
      return active.size() == 1 ? new Version(active.get(0)) : null;
    }
    catch (RuntimeException e) {
      throw new SchemaException("Cannot determine the active version: " + e.getMessage(), e);
    }
  }

  /**
   * Upgrades the schema to the codebase version and keeps its data. An empty database runs every block from the first version.
   *
   * @return the active version afterwards
   * @throws SchemaException when the database is not empty and records no active version, when it is newer than the codebase,
   *     or when a statement fails
   */
  public Version upgrade() {
    return upgradeTo(Versions.getCodebaseVersion());
  }

  /**
   * Upgrades the schema to a specific version and keeps its data. An empty database runs every block up to
   * {@code target}.
   *
   * @param target the target schema version
   * @return the active version afterwards
   * @throws SchemaException when the database is not empty and records no active version, when it is newer than
   *     {@code target}, or when a statement fails
   */
  Version upgradeTo(Version target) {
    Version active = activeVersion();
    if (active == null) {
      if (tableCount() > 0) { // Running every block over an existing schema would damage its data
        throw new SchemaException(NO_ACTIVE_VERSION);
      }
      run(UPGRADE_SCRIPT, Range.of(null, target), "upgrade");
    }
    else if (active.compareTo(target) > 0) {
      throw new SchemaException("The repository is at version " + active + ", newer than the supported version " + target
          + "; run a newer server, or recreate a database made before the baseline " + Versions.V0_1);
    }
    else if (active.compareTo(target) < 0) {
      Version first = new Version(active.getMajorVersion(), active.getMinorVersion(), active.getPatchVersion() + 1, null, null);
      run(UPGRADE_SCRIPT, Range.of(first, target), "upgrade");
    }
    Version result = activeVersion();
    if (result == null || result.compareTo(target) != 0) {
      throw new SchemaException("The upgrade to version " + target + " left the repository at version " + result);
    }
    return result;
  }

  private void run(String script, Range<Version> range, String operation) {
    try {
      sql.executeFromResourceFile(script, range, true);
    }
    catch (RuntimeException e) {
      throw new SchemaException("Cannot " + operation + " the repository with " + script + ": " + e.getMessage(), e);
    }
  }

  private boolean tableExists(String name) {
    Long count = sql.fetchSingle(row -> row.getLong(1),
        "SELECT COUNT(*) FROM information_schema.tables WHERE table_type = 'BASE TABLE' AND table_schema = DATABASE() AND table_name = '"
            + name + "'");
    return count != null && count > 0;
  }

  private long tableCount() {
    try {
      Long count = sql.fetchSingle(row -> row.getLong(1),
          "SELECT COUNT(*) FROM information_schema.tables WHERE table_type = 'BASE TABLE' AND table_schema = DATABASE()");
      return count == null ? 0 : count;
    }
    catch (RuntimeException e) {
      throw new SchemaException("Cannot list the tables: " + e.getMessage(), e);
    }
  }
}
