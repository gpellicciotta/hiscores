### Declared Files
- server/src/main/resources/schema.sql
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaInstaller.java
- server/src/main/java/com/pellicciotta/hiscores/server/StatusRoutes.java
- server/src/main/java/com/pellicciotta/hiscores/server/Cli.java
- server/src/test/java/com/pellicciotta/hiscores/server/CliTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/SchemaScriptTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/MariaDbIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/HiscoreRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/GameRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/NotificationRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/TokenRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserRepositoryIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/UserAdminIntegrationTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/ServerEndToEndTest.java
- server/src/main/resources/sql/mysql/setup-db.sql
- server/src/main/resources/sql/mysql/upgrade-db.sql
- server/src/main/resources/sql/mysql/drop-db.sql
- server/src/main/java/com/pellicciotta/hiscores/server/Versions.java
- server/src/main/java/com/pellicciotta/hiscores/server/SchemaManager.java
- server/src/test/java/com/pellicciotta/hiscores/server/VersionsSqlTagCoverageTest.java
- server/src/test/java/com/pellicciotta/hiscores/server/MysqlUpgradeIntegrationTest.java
- docs/specs/data-model-spec.md
- docs/specs/rest-api-spec.md
- docs/devops.md
- CHANGELOG.md

### Tests
- Unit: `VersionsSqlTagCoverageTest` checks that every `Versions` entry has a tagged block in `upgrade-db.sql`; `SchemaScriptTest` checks table names, kebab-case, and `utf8mb4_bin` in `setup-db.sql`; `CliTest` covers `upgrade-repository`.
- Integration: `MysqlUpgradeIntegrationTest` upgrades an empty database and a `setup-db.sql` database to the latest version, then drops it; the repository tests set up through `SchemaManager`.

Completion check: `python scripts/devops.py check`
