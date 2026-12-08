## Walkthrough & Validation

### Failing tests before implementation
Command: `python scripts/devops.py test RecycleBinRoutesTest`
Exit code: 1

```
  ...\RecycleBinRoutesTest.java:28: error: package RecycleBinRoutes does not exist
    static final class FakeBinStore implements RecycleBinRoutes.Store {
                                                               ^
  ...\HiscoreRepositoryIntegrationTest.java:644: error: cannot find symbol
      HiscoreRepository.PurgeResult result = repository.emptyRecycleBin(userId, Instant.now().minusSeconds(86_400));
    symbol:   method emptyRecycleBin(long,Instant)
    location: variable repository of type HiscoreRepository
  22 errors
BUILD FAILED in 4s
**[ERROR]** Finished devops test in 5.1s with status: failed
```

### New unit tests pass
Command: `python scripts/devops.py test RecycleBinRoutesTest`
Exit code: 0

```
RecycleBinRoutesTest > listsTheDeletedGamesAndScoresTheCallerOwnsNewestFirst() PASSED
RecycleBinRoutesTest > deletesAScoreListsTheBinRestoresItAndEmptiesTheBin() PASSED
RecycleBinRoutesTest > emptyingDeletesEveryEntryOfTheCallerAndNothingOfOthers() PASSED
[... 25 more PASSED lines omitted ...]
BUILD SUCCESSFUL in 4s
```

### Repository integration tests against a temporary local MariaDB 13.0 (port 3399, no Docker available)
Command: `python scripts/devops.py test --slow HiscoreRepositoryIntegrationTest` with `HISCORES_TEST_DB_JDBC_URL` set
Exit code: 0

```
HiscoreRepositoryIntegrationTest > listsTheRecycledGamesAndScoresOfOneOwner() PASSED
HiscoreRepositoryIntegrationTest > findsAScoreByIdWithoutItsGame() PASSED
HiscoreRepositoryIntegrationTest > purgingAGameReportsHowManyScoresWentWithIt() PASSED
HiscoreRepositoryIntegrationTest > emptyingTheBinDeletesTheEntriesOfOneOwnerDeletedBeforeTheCutoff() PASSED
[... 33 more PASSED lines omitted ...]
BUILD SUCCESSFUL in 4s
```

### Full check
Command: `python scripts/devops.py check` (a temporary empty PLAN.md stood in for the primary checkout link that README.md references; removed afterwards)
Exit code: 0

```
All 11 markdown files passed linting.
All checks passed!
 Test Files  5 passed (5)
      Tests  69 passed (69)
 Test Files  3 passed (3)
      Tests  14 passed (14)
============================= 27 passed in 2.26s ==============================
  44 passed (21.7s)
  18 passed (8.1s)
BUILD SUCCESSFUL in 6s
```
