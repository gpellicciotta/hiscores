# Validation Proof

## Failing tests before the rename (TDD)
```
./gradlew :server:test --tests '*SchemaScriptTest' --tests '*ScoreRankingTest' --tests '*HiscoreRepositoryIntegrationTest'
error: cannot find symbol  symbol: method setScoreCount(long,int)  location: variable repository of type HiscoreRepository  (6 errors)
BUILD FAILED in 8s
```

## python scripts/devops.py check (exit 0)
```
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\Scripts\lint-markdown.EXE check --offline
All 11 markdown files passed linting.
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\python.exe -m ruff check scripts
All checks passed!
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\python.exe -m ruff format --check scripts
8 files already formatted
Command: C:\Dev-Projects\hiscores\.plan\work\T0011-rename-hiscore-count-to-score-count-and-add\gradlew.bat --console=plain spotlessCheck checkstyleMain checkstyleTest
BUILD SUCCESSFUL in 8s
Command: "C:\Program Files\nodejs\npm.CMD" run lint
Command: "C:\Program Files\nodejs\npm.CMD" run check:design
Command: "C:\Program Files\nodejs\npm.CMD" run test
Command: C:\Users\giova\AppData\Local\Programs\Python\Python315\python.exe -m pytest scripts/tests
Command: "C:\Program Files\nodejs\npm.CMD" run test:slow
Command: C:\Dev-Projects\hiscores\.plan\work\T0011-rename-hiscore-count-to-score-count-and-add\gradlew.bat --console=plain build
HiscoreRepositoryIntegrationTest > softDeletedScoresDoNotCountAgainstTheCutoff() SKIPPED
HiscoreRepositoryIntegrationTest > ranksByScoreDescendingThenOldestAchievement() SKIPPED
HiscoreRepositoryIntegrationTest > identicalScoreAndAchievementRanksAfterTheOlderRecord() SKIPPED
HiscoreRepositoryIntegrationTest > loweringTheCutoffPrunesExcessScores() SKIPPED
HiscoreRepositoryIntegrationTest > schemaInstallIsIdempotentAndRecordsTheVersion() SKIPPED
HiscoreRepositoryIntegrationTest > invalidCutoffAndUnknownGameAreRejected() SKIPPED
HiscoreRepositoryIntegrationTest > tieWithTheLastScoreAtAnEarlierTimeDisplacesIt() SKIPPED
HiscoreRepositoryIntegrationTest > scoreBeyondTheCutoffIsNotStored() SKIPPED
HiscoreRepositoryIntegrationTest > anonymousScoreHasNoPlayerId() SKIPPED
HiscoreRepositoryIntegrationTest > concurrentSubmissionsNeverExceedTheCutoff() SKIPPED
HiscoreRepositoryIntegrationTest > betterScoreStoresAndPrunesTheLowestBeyondTheCutoff() SKIPPED
HiscoreRepositoryIntegrationTest > firstScoreRanksFirstAndIsStored() SKIPPED
HiscoreRepositoryIntegrationTest > scoresOfOtherGamesAreUntouched() SKIPPED
HiscoreRepositoryIntegrationTest > tieWithTheLastScoreAtALaterTimeIsNotStored() SKIPPED
HiscoreRepositoryIntegrationTest > newGamesStartAtRevisionOne() SKIPPED
HiscoreRepositoryIntegrationTest > raisingTheCutoffKeepsAllScoresAndAdmitsMore() SKIPPED
MariaDbIntegrationTest > probeReportsUpAgainstTheLocalContainer() SKIPPED
BUILD SUCCESSFUL in 30s
```

## Notes
- ./gradlew :server:test: BUILD SUCCESSFUL, 38 unit tests passed, including SchemaScriptTest.gamesHaveARevisionColumnDefaultingToOne.
- HiscoreRepositoryIntegrationTest (incl. newGamesStartAtRevisionOne) is SKIPPED: no Docker or MariaDB is available here and HISCORES_TEST_DB_JDBC_URL is unset. The revision default is verified only by the schema script test.
- README.md links PLAN.md, which is git-ignored and absent from the worktree; lint passed only after a temporary copy, removed afterwards.
