# Walkthrough & Validation

## Command
`./gradlew.bat :server:slowTest --tests '*TokenRepositoryIntegrationTest' --console=plain`

## Output
```text
TokenRepositoryIntegrationTest > countActiveSessionsCountsOnlySessionsThatHaveNotExpired() SKIPPED
TokenRepositoryIntegrationTest > createSessionStoresAUniqueSecretForTheUser() SKIPPED
(all 19 tests of the class: SKIPPED)
BUILD SUCCESSFUL in 3s
```

## Limitation
This machine has no MariaDB (no `docker`, no `mariadb`, nothing listening on 3306) and
`HISCORES_TEST_DB_JDBC_URL` is unset, so the fixed test did not run against a database.
It compiles (`compileTestJava` passed). The test now reads `countActiveSessions()` before
creating its sessions and asserts `before + 2`, which holds on a database that already holds sessions.
