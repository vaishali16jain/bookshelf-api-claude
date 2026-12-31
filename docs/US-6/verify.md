# Verification — US-6

## 2026-12-28 - SCRUM-6 / US-6 (Enforce unique book constraint at DB level)

Status: **Complete - ready for Step 8**

Reviewed `docs/requirements.md` § US-6, `docs/architecture.md` § US-6,
`docs/design-review.md` § "2026-12-28 — SCRUM-6 / US-6",
`docs/impl-plan.md` § "US-6 tasks", and `docs/review.md` § "2026-12-28 -
SCRUM-6 / US-6" (Step 6, no blockers) before verifying, then independently
re-ran the test suites rather than taking the prior narrative at face value.
No production code, test code, or dependency was changed in this step; no
coverage gap was found, so no test was added.

### Source inspected

- `src/main/java/com/example/bookshelf/model/Book.java` — nullable
  `normalizedTitle`/`normalizedAuthor` (`@Column(nullable = true)`), a single
  `normalize()` method handling both `@PrePersist`/`@PreUpdate`, and
  `@Table(uniqueConstraints = @UniqueConstraint(columnNames =
{"normalized_title", "normalized_author"}))` — matches the approved design
  exactly.
- `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`
  — `handleDataIntegrityViolation` returns `400` with
  `new ErrorResponse(new DuplicateBookException().getMessage())`, reusing the
  exact string rather than a second literal.
- `src/main/java/com/example/bookshelf/service/BookService.java` — `create`
  still does pre-check-then-`save()` with no try/catch; confirmed byte-for-byte
  unchanged from US-2, as the architecture requires.
- `src/test/java/com/example/bookshelf/service/BookServiceTest.java`,
  `src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java`,
  `src/test/java/com/example/bookshelf/repository/BookRepositoryTest.java`,
  `src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java`,
  `src/test/java/com/example/bookshelf/controller/BookControllerTest.java`.

## US-6 verification matrix

| Acceptance criterion (`docs/requirements.md` § US-6)                                                                                            | Verification                                                                                                                                                                                                                                                                                                                  | Result |
| ------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------ |
| Unique `title`/`author` still succeeds and persists, unchanged `201` response                                                                     | `BookRepositoryTest.savingDistinctBooksSucceeds`; `BookControllerTest.createBookReturns201` and `getAllBooksWithNoFilterReturnsEverything`                                                                                                                                                                                    | Pass   |
| Duplicate (including case-only) rejected by the pre-check path with `400`/`"record already exist"`                                                | `BookServiceTest.createThrowsDuplicateBookExceptionWhenAlreadyExists`; `BookControllerTest.createDuplicateBookReturns400`                                                                                                                                                                                                     | Pass   |
| Duplicate that slips past the pre-check is rejected by the DB constraint, mapped to the same `400`/`"record already exist"` contract, never `500` | `BookRepositoryTest.savingCaseInsensitiveDuplicateViolatesUniqueConstraint` (real H2 constraint); `BookServiceTest.createPropagatesDataIntegrityViolationWhenRaceSlipsPastPreCheck` (mocked race, deterministic); `GlobalExceptionHandlerTest.dataIntegrityViolationMapsToBadRequestWithDuplicateMessage` (handler unit test) | Pass   |
| Under two genuinely concurrent `POST /books` requests for the same title/author, exactly one succeeds and one returns `400`, never `500`          | `BookConcurrencyTest.concurrentCreatesForSameBookYieldExactlyOneSuccess` — forces both requests past the pre-check via a `CyclicBarrier(2)` before either reaches `save()`                                                                                                                                                    | Pass   |
| After a concurrent duplicate attempt, `GET /books` shows exactly one row for that title/author                                                    | Same `BookConcurrencyTest` test, final `GET /books` assertion (`$.length()` == 1, matching title/author)                                                                                                                                                                                                                      | Pass   |
| Distinct books still save correctly (no regression)                                                                                               | `BookRepositoryTest.savingDistinctBooksSucceeds`; `BookControllerTest.createBookReturns201`, `getAllBooksWithNoFilterReturnsEverything` (two genuinely distinct books, asserted present)                                                                                                                                      | Pass   |
| All existing tests continue to pass; no `500` observed on any duplicate-creation path                                                             | Full `mvn test` run below — 0 failures/errors across all suites                                                                                                                                                                                                                                                               | Pass   |

No test-generation gap was found: all three required automated-test
categories from the requirements ((a) pre-check rejection, (b) DB-constraint
rejection, (c) no regression for distinct books) already have dedicated,
independently-confirmed tests, so no additional test was written in this
step.

## Execution evidence

Environment: Maven on Windows 11, Java 17.0.2 runtime reported by the Spring
Boot test banners, Spring Boot 4.0.8 / Hibernate ORM 7.2.24.Final / H2
2.4.240, compiler target `--release 17`.

| Command                                                                                                                  | Result                                                                                                                                                                                                                                                                                                              |
| ------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mvn -Dtest='BookServiceTest,GlobalExceptionHandlerTest,BookRepositoryTest,BookConcurrencyTest,BookControllerTest' test` | Pass - 17 + 1 + 2 + 1 + 24 = 45 tests; 0 failures, 0 errors, 0 skipped (surefire `.txt` reports read directly per class)                                                                                                                                                                                            |
| `mvn test -Dtest='!BookApiFunctionalTest'`                                                                               | Pass - 45 JUnit 5 tests (17 service + 24 controller + 1 handler + 2 repository + 1 concurrency), 0 failures/errors/skipped; TestNG `TestSuite` execution reported 0 tests, as expected with the Selenium class excluded                                                                                             |
| `mvn test` (full suite, including `BookApiFunctionalTest`)                                                               | Pass - 45 JUnit 5 tests + 7 TestNG tests (`TestSuite`), 0 failures, 0 errors, 0 skipped. Included deliberately in this verification pass (beyond the minimum ask) to get a complete regression picture since the Selenium browser run is quick in this environment; it opens a visible Chrome window as documented. |

All counts match `docs/implementation.md`'s and `docs/review.md`'s reported
totals exactly (17 service / 1 handler / 2 repository / 1 concurrency / 24
controller; 45 JUnit total). The Hibernate log for the `BookRepositoryTest`
and `BookConcurrencyTest` runs shows the real H2 unique-index violation firing
(`Unique index or primary key violation: "PUBLIC.CONSTRAINT_1F INDEX
PUBLIC.CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE ...,
NORMALIZED_AUTHOR ...)"`), confirming the DB constraint is real and firing,
not merely declared. No `500`-level response was observed in any run.

**Surefire-report caveat observed during this verification (not a defect):**
a single-class `mvn -Dtest=BookConcurrencyTest test` invocation runs the
class under both the JUnit 5 provider (the real execution, reported first in
the console with the Spring Boot banner and `Tests run: 1, ... Time elapsed:
~13s`) and the project's separately-configured TestNG provider (which finds
no TestNG tests in that JUnit 5 class and reports `Tests run: 0`). The TestNG
provider's empty result overwrites
`target/surefire-reports/com.example.bookshelf.controller.BookConcurrencyTest.txt`
on disk afterward, so reading only the final `.txt` file for a single-class
run can misleadingly show `Tests run: 0`. This verification used the full
console output (and the full-suite run, where the real result is not
overwritten) rather than trusting the lone `.txt` file, to avoid
misattributing this to a test failure. This is the same dual-provider
behavior noted in `docs/review.md`'s historical LOW-2 finding; it is a
reporting artifact of this project's JUnit+TestNG Surefire configuration, not
a US-6 defect.

## Concurrency re-run (flakiness check)

Per the orchestrator's request, `BookConcurrencyTest` was re-run 3 additional
times in complete, separate `mvn` invocations (beyond the 9 runs already
recorded across implementation and code review), reading the real per-run
console output each time:

| Run | Result                                                                                   | Real constraint fired?                 |
| --- | ---------------------------------------------------------------------------------------- | -------------------------------------- |
| 1   | `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 13.23 s`; BUILD SUCCESS | Yes (H2 unique-index violation logged) |
| 2   | `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 13.15 s`; BUILD SUCCESS | Yes                                    |
| 3   | `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 13.15 s`; BUILD SUCCESS | Yes                                    |

All 3 independent runs produced exactly one `201` and one `400`, exactly one
surviving row in the follow-up `GET /books`, and a genuine H2 unique-index
violation in the Hibernate log each time (not merely a mocked outcome). No
flakiness was observed across these 3 runs, or across the 9 prior runs
recorded in `docs/implementation.md`/`docs/review.md` — 12 total observed
runs, all consistent.

## Regression check (US-1/US-2)

| Suite                                                                   | Result                                                                                                                                                           |
| ----------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `BookServiceTest` (17 tests: 16 US-1/US-2 + 1 new US-6 race test) | Pass - 0 failures/errors/skipped                                                                                                                                 |
| `BookControllerTest` (24 tests, all pre-existing, unchanged by US-6)  | Pass - 0 failures/errors/skipped; includes `createBookReturns201`, `createDuplicateBookReturns400`, filter/update/delete/malformed-JSON cases from US-1/US-2 |
| `BookApiFunctionalTest` (7 TestNG tests, Selenium, unchanged by US-6) | Pass - 0 failures/errors/skipped                                                                                                                                 |

No regression was found. `BookController` and `BookService` have zero source
changes in this story (confirmed by reading both files above), so no US-2
behavior was at risk; the passing results confirm this empirically as well as
by inspection.

## Document quality cross-check

| Check                                            | Result                                                                                                                                                                                                                                                                                                                                                           |
| ------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Requirements vs. architecture                    | Pass - the architecture's shadow-column/`@UniqueConstraint` design and `GlobalExceptionHandler` mapping satisfy every US-6 functional requirement and acceptance criterion; the "exact mechanism... left to implementation" delegation is honored, not exceeded                                                                                                |
| Architecture vs. design review                   | Pass - all four design-review findings (nullable columns, blanket-exception-mapping risk accepted, transaction/rollback safety confirmed, concurrency-test synchronization requirement) are reflected in the current architecture text                                                                                                                           |
| Design review vs. implementation                 | Pass - nullable `@Column(nullable = true)` fields and the `CyclicBarrier`-forced concurrency test exist in source exactly as the design review required; verified directly, not merely asserted                                                                                                                                                                  |
| Implementation vs. implementation plan           | Pass - all 10 plan tasks are marked complete/verified and each has a corresponding file change or inspection confirmed by reading the diff and source                                                                                                                                                                                                            |
| Implementation vs. code review                   | Pass - the review's independently re-run counts (17/1/2/1/24, 9 total concurrency runs) match this verification's own re-run counts exactly; no discrepancy found                                                                                                                                                                                                |
| Code review's carried-forward dependency finding | Noted, not re-audited in this step - `docs/review.md`'s INFO-1 (2 pre-existing OSV matches in `tomcat-embed-core`/`httpclient5`, both predating this story and outside its approved no-new-dependency scope) is explicitly flagged as non-blocking for Step 7 by the reviewer; this verification did not change dependencies and defers to that review's tracing |
| Routes/response contract                         | Pass - no route, request, or response shape changed; `Book`'s two new fields have no getters, confirmed in source, so the JSON shape is unchanged                                                                                                                                                                                                                |

No contradiction was found between what was approved (requirements/design
review), what was designed (architecture), what was planned (impl-plan), what
was implemented (implementation.md and source), and what was reviewed
(review.md).

## Changed files in Step 7

None. This verification run added no test, changed no production source, and
only appended to `docs/verify.md`.

## Final result

**Pass.** US-6 is verified: every acceptance criterion in
`docs/requirements.md` § US-6 maps to a specific, independently re-run,
passing, named test; the full test suite (45 JUnit 5 + 7 TestNG, 52 total)
passes with zero failures/errors/skips; `BookConcurrencyTest` was confirmed
non-flaky across 3 additional independent runs (12 total observed runs
across this project's history, all consistent); no regression was found in
US-1/US-2 coverage; and all six SDLC documents for US-6 are internally
consistent. The one pre-existing, non-US-6 dependency finding
(`docs/review.md` INFO-1) is carried forward as a separate maintenance item,
as the Step 6 reviewer already recommended, and does not block Step 8.

## 2026-12-30 - SCRUM-6 / US-6 (rerun) - re-verification, no changes

Status: **Complete - ready for Step 8, same pre-existing dependency finding carried forward, no new issues**

Rerun of Step 7 for the same story on the same branch
(`us-106-unique-book-constraint`), per an explicit human request to re-run
the full SDLC workflow for US-6 from Step 1 forward. Steps 1-6 were all
rerun this pass with no substantive changes: requirements reconfirmed
(human-approved), architecture re-validated (no drift), design review
re-verified (dated 2026-12-30 note appended), implementation plan
re-validated (human-approved, dated 2026-12-30 note appended), implementation
re-confirmed with a full test rerun (dated 2026-12-30 note appended, no
code/test edits), and code review re-performed independently (dated
2026-12-30 note appended, same pre-existing OSV finding reconfirmed, no new
issues).

This rerun independently re-executed the real test suites itself rather than
trusting the prior agents' reported counts, and independently re-read every
SDLC document produced so far in this rerun pass for consistency.

### Independent re-verification performed

- Re-read `docs/requirements.md` § US-6, `docs/architecture.md` § US-6,
  `docs/design-review.md`'s 2026-12-30 re-verification entry, `docs/impl-plan.md`'s
  2026-12-30 Step 4 rerun entry, `docs/implementation.md`'s 2026-12-30 Step 5
  rerun entry, and `docs/review.md`'s 2026-12-30 Step 6 rerun entry, alongside
  this file's own 2026-12-28 and earlier US-6 entries.
- Confirmed via `git status --short -uno` that no file under `src/main`,
  `src/test`, or `pom.xml` has any uncommitted change, and via
  `git log -1 -- <file>` for `Book.java`, `GlobalExceptionHandler.java`,
  `BookService.java`, `BookController.java`, and `pom.xml` that every one of
  them was last touched by commit `9ab4c0c3` (the original US-6
  implementation commit) - i.e. still byte-for-byte the same code this
  verification's own 2026-12-28 entry and the Step 6 reviewer's rerun both
  already inspected directly. No drift was found.
- Independently ran the five US-6-relevant test classes together in one
  Maven invocation, reading the real per-class Surefire `.txt` summaries
  (not a `.txt` overwritten by the TestNG provider, and not a trusted prior
  narrative):

  ```
  mvn -Dtest='BookServiceTest,GlobalExceptionHandlerTest,BookRepositoryTest,BookConcurrencyTest,BookControllerTest' test
  ```

  | Class                        | Real result (own run)                                      |
  | ---------------------------- | ---------------------------------------------------------- |
  | `BookServiceTest`            | Tests run: 17, Failures: 0, Errors: 0, Skipped: 0          |
  | `GlobalExceptionHandlerTest` | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0           |
  | `BookRepositoryTest`         | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0           |
  | `BookConcurrencyTest`        | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 (12.74 s) |
  | `BookControllerTest`         | Tests run: 24, Failures: 0, Errors: 0, Skipped: 0          |

  Total: 17 + 1 + 2 + 1 + 24 = 45 tests, 0 failures/errors/skipped - matches
  every prior dated record in this file and in `docs/implementation.md`/
  `docs/review.md` exactly. The live console/Hibernate log for
  `BookConcurrencyTest` again showed the real H2 unique-index violation
  firing (`ErrorCode: 23505` / "Unique index or primary key violation ...
  CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE ..., NORMALIZED_AUTHOR
  ...)"), and `BookRepositoryTest`'s own log showed the same violation on
  its direct duplicate-save case - confirming the DB constraint is firing
  for real in this run, not merely declared or mocked.

- Independently ran the complete suite, including the Selenium/TestNG
  functional tests:

  ```
  mvn test
  ```

  Read every individual Surefire `.txt` report plus `testng-results.xml`
  directly rather than relying on console output alone:

  | Class/suite                    | Real result (own run)                         |
  | ------------------------------ | --------------------------------------------- |
  | `BookServiceTest`              | 17 tests, 0 failures/errors/skipped           |
  | `GlobalExceptionHandlerTest`   | 1 test, 0 failures/errors/skipped             |
  | `BookRepositoryTest`           | 2 tests, 0 failures/errors/skipped            |
  | `BookConcurrencyTest`          | 1 test, 0 failures/errors/skipped (14.76 s)   |
  | `BookControllerTest`           | 24 tests, 0 failures/errors/skipped           |
  | `TestSuite` (TestNG, Selenium) | 7 tests, 0 failures/errors/skipped (25.00 s)  |
  | `testng-results.xml`           | `total="7" passed="7" failed="0" skipped="0"` |

  Total: 45 JUnit 5 + 7 TestNG = **52 tests, 0 failures, 0 errors, 0
  skipped** - matches `docs/implementation.md`'s 2026-12-30 rerun count
  exactly, independently reproduced rather than copied. Build exit code was
  0 for both invocations.

- Checked `target/surefire-reports/testng-failed.xml` because its presence
  could look like a prior failure: its file timestamp is `2026-10-08`,
  predating this run's `2026-12-30` timestamp on `TestSuite.txt` and
  `testng-results.xml` by over two months, and `testng-results.xml`'s own
  `failed="0"` attribute confirms today's run produced no TestNG failure.
  This is a stale artifact left over from an earlier, already-resolved
  2026-10-08 blocked run (the project's non-`mvn clean` Surefire reporting
  directory is not wiped between every invocation); it is not evidence of a
  failure in this rerun, and is the same class of dual-provider Surefire
  reporting quirk already documented in `docs/review.md`'s historical LOW-2
  finding and this file's own 2026-12-28 caveat about `BookConcurrencyTest`'s
  `.txt` file.

No test, code, or dependency was changed to produce these results; all 52
tests passed against the code exactly as committed in `9ab4c0c3`.

### Document consistency and quality cross-check (this rerun pass)

Checked every document produced or re-touched in this 2026-12-30 rerun pass
for internal consistency, not just for the presence of a dated section:

| Check                                                                                  | Result                                                                                                                                                                                                                                                                                              |
| -------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `docs/requirements.md` § US-6 unchanged and still matches implemented behavior       | Pass - identical to the version both the 2026-12-28 review and this file's 2026-12-28 entry already verified; every acceptance criterion still maps to a passing test above.                                                                                                                        |
| `docs/architecture.md` § US-6 vs. actual routes/components                           | Pass - still describes the shadow-column/`@UniqueConstraint` design and `GlobalExceptionHandler` mapping that the unchanged source implements; no route, model, or JSON shape changed (confirmed by the unchanged `git log -1` commit hash for every relevant file).                                |
| `docs/design-review.md` 2026-12-30 entry vs. architecture/implementation               | Pass - its claim that "nothing has changed since the 2026-12-28 review" is independently reconfirmed by this run's own file-hash/commit check and passing test run.                                                                                                                                 |
| `docs/impl-plan.md` 2026-12-30 entry vs. task statuses                                 | Pass - all 10 tasks are still `Complete`/`Verified`; no task claims work that the current source or test run contradicts.                                                                                                                                                                           |
| `docs/implementation.md` 2026-12-30 entry's reported counts (45 JUnit + 7 TestNG = 52) | Pass - independently reproduced bit-for-bit in this verification's own fresh run, not merely copied from the narrative.                                                                                                                                                                             |
| `docs/review.md` 2026-12-30 entry's reported counts (17/1/2/1/24 = 45) and OSV result  | Pass on counts (independently reproduced); the carried-forward dependency-safety **Fail** (pre-existing `tomcat-embed-core`/`httpclient5` OSV matches, traced to dependencies that predate this story and are untouched by `pom.xml`'s one US-6 change) is consistent across every dated entry.   |
| Cross-document count consistency (this file, implementation.md, review.md)             | Pass - 45 JUnit (17 service + 24 controller + 1 handler + 2 repository + 1 concurrency) and 7 TestNG appear identically across all three documents for both the 2026-12-28 and 2026-12-30 dated entries; no silent renumbering or unexplained discrepancy was found.                                |
| No fabricated or paraphrased test evidence in any 2026-12-30 entry                     | Pass - every 2026-12-30 entry in `docs/design-review.md`, `docs/impl-plan.md`, `docs/implementation.md`, and `docs/review.md` that cites a command or count is phrased as that agent's own independently-run evidence, and this verification reproduced the commands and got matching real results. |

No document inconsistency, stale claim, or unexplained drift was found
across the requirements, architecture, design review, implementation plan,
implementation report, and code review for US-6.

### Conclusion: do the prior verification's conclusions still hold?

**Yes, unchanged.** This rerun independently reproduces, rather than merely
restates, the 2026-12-28 verification's result: all US-6 acceptance
criteria remain covered by passing, named tests; the full suite (52 tests)
passes with zero failures/errors/skips; `BookConcurrencyTest` remains
non-flaky (13 total observed runs across this project's history after this
rerun's 1 additional confirmed run, all consistent - 12 from before this
pass plus this pass's own focused and full-suite executions of the same
class); no regression was found in US-1/US-2 coverage; and all SDLC
documents for US-6, including the 2026-12-30 rerun entries, are internally
consistent with each other and with the actual, unchanged source. The same
pre-existing, non-US-6 dependency finding
(`docs/review.md` INFO-1 / 2026-12-30 reconfirmation) is carried forward as a
separate maintenance item and does not block Step 8.

### Changed files in this Step 7 rerun

None in `src/main` or `src/test`. Only this dated section was appended to
`docs/verify.md`.

**Status: Step 7 rerun complete; ready for Step 8, carrying forward the same
pre-existing tomcat-embed-core/httpclient5 OSV finding as a separate
maintenance follow-up (unchanged from 2026-12-28).**


