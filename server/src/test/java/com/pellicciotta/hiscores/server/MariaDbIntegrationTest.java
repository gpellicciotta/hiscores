package com.pellicciotta.hiscores.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs against the MariaDB that {@code devops.py db start} provides; skipped unless HISCORES_TEST_DB_JDBC_URL is set.
 */
@Tag("slow")
class MariaDbIntegrationTest {
  @Test
  void probeReportsUpAgainstTheLocalContainer() {
    String url = System.getenv("HISCORES_TEST_DB_JDBC_URL");
    assumeTrue(url != null && !url.isBlank(), "HISCORES_TEST_DB_JDBC_URL is not set");
    String user = System.getenv().getOrDefault("HISCORES_TEST_DB_USER", "hiscores");
    String password = System.getenv("HISCORES_TEST_DB_PASSWORD");

    DatabaseProbe probe = new JdbcDatabaseProbe(url, user, password);

    assertEquals(DatabaseStatus.UP, probe.check());
  }
}
