# Implementation — US-6

## 2026-12-28 — SCRUM-6 / US-6 (Enforce unique book constraint at DB level)

Status: **Complete**

Source: `docs/impl-plan.md` § "US-6 tasks" (human-approved), implementing
`docs/architecture.md` § US-6 and the 2026-12-28 design review decisions in
`docs/design-review.md`.

### Approved scope delivered

- **Task #1** — `Book` (`src/main/java/com/example/bookshelf/model/Book.java`)
  gained two private, nullable shadow fields, `normalizedTitle` and
  `normalizedAuthor` (`@Column(nullable = true)`), populated by a single
  `@PrePersist`/`@PreUpdate` callback that lower-cases `title`/`author` via
  `Locale.ROOT`. A class-level
  `@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"normalized_title", "normalized_author"}))`
  declares the composite DB constraint. No getters were added for the new
  fields, so the JSON response shape for `POST`/`GET /books` is unchanged.
  The columns are nullable per the approved design-review fix: the real
  datasource (`./data/bookshelf`, `ddl-auto=update`) already has rows from
  earlier stories, and a `NOT NULL` column added via `ALTER TABLE` to a
  non-empty table with no default would fail at the next application
  startup. H2 treats `NULL` as distinct in a unique constraint, so this is
  safe and does not weaken the constraint for any row created or updated
  going forward.
- **Task #2** — `GlobalExceptionHandler`
  (`src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`)
  gained one new `@ExceptionHandler(DataIntegrityViolationException.class)`
  method, `handleDataIntegrityViolation`, returning `400 Bad Request` with
  `new ErrorResponse(new DuplicateBookException().getMessage())` — reusing
  the exact `"record already exist"` string already owned by
  `DuplicateBookException` instead of a second literal, so the pre-check and
  DB-constraint paths cannot drift apart.
- **Task #3** (verification only) — Inspected `BookController` and
  `BookService`: the existing pre-check-then-`save()` flow in
  `BookService.create` already matches the approved design exactly (no
  `@Transactional`, no try/catch around `save()`). Neither file was changed.
- **Task #4** — Added
  `createPropagatesDataIntegrityViolationWhenRaceSlipsPastPreCheck` to
  `BookServiceTest`: mocks the pre-check to return `false` and `save()` to
  throw `DataIntegrityViolationException`, then asserts `bookService.create`
  lets the exception propagate unchanged — proving `BookService` does not
  swallow the DB-level failure.
- **Task #5** — New `GlobalExceptionHandlerTest`
  (`src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java`),
  a plain JUnit test with no Spring context: constructs
  `new GlobalExceptionHandler()` directly, calls
  `handleDataIntegrityViolation` with a `DataIntegrityViolationException`,
  and asserts the response is `400` with body message
  `"record already exist"`.
- **Task #6** — New `BookRepositoryTest`
  (`src/test/java/com/example/bookshelf/repository/BookRepositoryTest.java`),
  `@DataJpaTest` with
  `@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)`
  so it exercises the real configured test datasource/schema rather than an
  auto-replaced one:
  - `savingCaseInsensitiveDuplicateViolatesUniqueConstraint` — saves
    `("Dune", "Frank Herbert")`, then `("dune", "FRANK HERBERT")`, and
    asserts the second `saveAndFlush` throws
    `DataIntegrityViolationException`. The Hibernate log for this run shows
    the real H2 unique-index violation firing
    (`CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE ..., NORMALIZED_AUTHOR ...)`),
    confirming this proves the DB constraint itself, not a mock.
  - `savingDistinctBooksSucceeds` — saves two genuinely distinct books and
    asserts both persist with generated ids (regression half of acceptance
    item (d), at the repository layer).
- **Task #7** — New `BookConcurrencyTest`
  (`src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java`),
  `@SpringBootTest` + `@AutoConfigureMockMvc` matching `BookControllerTest`'s
  style: two `ExecutorService` workers each await a shared `CyclicBarrier(2)`
  immediately before calling `mockMvc.perform(post("/books")...)` with the
  identical `title`/`author`, and both `Future`s are submitted before either
  is joined, forcing both requests to pass the pre-check before either
  reaches `save()`. The test asserts the two collected statuses are exactly
  `{201, 400}` (order-independent), then performs `GET /books` and asserts
  exactly one row with that title/author. Run three times during this
  implementation (including once as part of the full suite) with the same
  outcome each time: one `201`, one `400`, one surviving row, and the
  Hibernate log shows the losing thread's `insert` hitting the real unique
  index — no `500` was observed in any run.
- **Task #8** (verification only) — Inspected existing coverage for
  distinct-book creation through the full HTTP stack with the new columns
  present. `BookControllerTest.createBookReturns201` and
  `getAllBooksWithNoFilterReturnsEverything` (the latter creates two
  genuinely distinct books, `Dune`/`Frank Herbert` and `1984`/`George
Orwell`, and asserts both appear) already satisfy this; both passed
  unchanged after the schema change, so no new controller test was added.
- **Dependency note (not in the original task list, required to compile
  task #6):** Spring Boot 4.0.8 modularizes test-slice autoconfiguration;
  `spring-boot-starter-test` does not transitively pull the `@DataJpaTest`
  support used by `spring-boot-starter-webmvc-test` for `@AutoConfigureMockMvc`.
  Added `org.springframework.boot:spring-boot-starter-data-jpa-test`
  (test scope, version managed by the existing `spring-boot-starter-parent`
  BOM, no explicit version pinned) to `pom.xml`, mirroring how
  `spring-boot-starter-webmvc-test` was already present for `BookControllerTest`.
  This pulled `@DataJpaTest` from
  `org.springframework.boot.data.jpa.test.autoconfigure` and
  `@AutoConfigureTestDatabase` from
  `org.springframework.boot.jdbc.test.autoconfigure` (both renamed packages
  under Boot 4's modularization; the impl plan's suggested
  `org.springframework.boot.test.autoconfigure.orm.jpa` package from Boot 2/3
  no longer exists in this project's Boot 4.0.8 graph). No production
  dependency, route, or model was added; this is a test-scope-only addition
  needed to run the human-approved `BookRepositoryTest` task.

### Alignment with approved decisions

- No change to `BookController` or `BookService` source, as the architecture
  and design review required.
- No new dependency beyond the test-scope `spring-boot-starter-data-jpa-test`
  needed to compile the approved `@DataJpaTest`; no Flyway/Liquibase, no
  database engine change, no new production dependency.
- Normalized columns are nullable, matching the 2026-12-28 design-review
  fix (finding #1), avoiding the `NOT NULL ALTER TABLE` startup failure
  against the pre-existing `./data/bookshelf` file.
- The DB-constraint rejection reuses `DuplicateBookException`'s message
  string rather than a second literal, matching the plan's explicit
  instruction to avoid drift.
- The concurrency test forces the race with a `CyclicBarrier` placed before
  the HTTP call, matching the design review's finding #4 (a test without
  forced synchronization would not reliably exercise the DB-constraint
  path).
- `POST /books`'s request/response contract, HTTP statuses, and
  `{"message": "record already exist"}` / `{"message": "please check the
request payload"}` text are unchanged.

### Validation evidence

Environment: Maven on Windows 11; compilation targets Java 17
(`maven.compiler.release=17`); Spring Boot 4.0.8 / Hibernate ORM
7.2.24.Final / H2 2.4.240.

| Command                                      | Result                                                                                                                                                                                                                                                                                                                         |
| -------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `mvn compile`                                | PASS — no errors after the `Book`/`GlobalExceptionHandler` changes                                                                                                                                                                                                                                                             |
| `mvn -Dtest=BookServiceTest test`            | PASS — 17 tests, 0 failures, 0 errors, 0 skipped (16 prior + 1 new race-propagation test)                                                                                                                                                                                                                                      |
| `mvn -Dtest=BookRepositoryTest test`         | PASS — 2 tests, 0 failures, 0 errors, 0 skipped (new); Hibernate log confirms the real unique-index violation on the duplicate case                                                                                                                                                                                            |
| `mvn -Dtest=GlobalExceptionHandlerTest test` | PASS — 1 test, 0 failures, 0 errors, 0 skipped (new)                                                                                                                                                                                                                                                                           |
| `mvn -Dtest=BookConcurrencyTest test`        | PASS — 1 test, 0 failures, 0 errors, 0 skipped (new); re-run twice more with the same outcome, one `201` + one `400`, no `500`, exactly one row in the follow-up `GET /books`                                                                                                                                                  |
| `mvn -Dtest=BookControllerTest test`         | PASS — 24 tests, 0 failures, 0 errors, 0 skipped (no regression; includes existing distinct-book creation coverage, task #8)                                                                                                                                                                                                   |
| `mvn test -Dtest='!BookApiFunctionalTest'`   | PASS — 45 JUnit 5 tests (17 service + 24 controller + 1 handler + 2 repository + 1 concurrency), 0 failures/errors/skipped; TestNG `TestSuite` ran 0 tests (Selenium functional suite intentionally excluded per this story's scope, since it opens a visible Chrome browser and is not part of the approved US-6 task list) |

`BookApiFunctionalTest` (Selenium/TestNG) was deliberately not run, per the
explicit scope for this implementation pass; it is unaffected by this
story's production changes (no route, request, or response shape changed)
and remains covered by its own suite outside this run. No `500`-level
response was observed for any duplicate-creation path (pre-check or
DB-constraint) in any test run.

### Files touched

- `src/main/java/com/example/bookshelf/model/Book.java` (changed)
- `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java` (changed)
- `src/test/java/com/example/bookshelf/service/BookServiceTest.java` (changed — one new test)
- `src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java` (new)
- `src/test/java/com/example/bookshelf/repository/BookRepositoryTest.java` (new)
- `src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java` (new)
- `pom.xml` (changed — added test-scope `spring-boot-starter-data-jpa-test`)

## 2026-12-30 — SCRUM-6 / US-6 Step 5 rerun — re-validation, no changes

Status: **Complete — re-confirmed, no code changes**

Rerun of Step 5 for the same story on the same branch
(`us-106-unique-book-constraint`), per an explicit human request to re-run
the full SDLC workflow for US-6 from Step 1 forward, with human approval of
the 2026-12-30 rerun of `docs/impl-plan.md`. The planner-agent's rerun found
all ten US-6 tasks already `Complete`/`Verified` with no stale, missing, or
inapplicable items, so this rerun performed no new implementation and changed
no production or test source. It re-inspected the current code directly and
re-ran the full validation sweep.

### Code re-inspected against the approved plan/architecture

Read the current source on this branch (not just the prior status table) and
confirmed it still matches `docs/impl-plan.md` tasks #1-#8 and
`docs/architecture.md` § US-6 exactly:

- `src/main/java/com/example/bookshelf/model/Book.java` — still has
  `normalizedTitle`/`normalizedAuthor` (`@Column(nullable = true)`), the
  `@PrePersist`/`@PreUpdate` `normalize()` callback (`Locale.ROOT`
  lower-casing), the composite `@UniqueConstraint` on
  `normalized_title`/`normalized_author`, and no getters for the new fields.
- `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`
  — still has `handleDataIntegrityViolation`, mapping
  `DataIntegrityViolationException` to `400` and reusing
  `new DuplicateBookException().getMessage()` rather than a second string
  literal.
- `BookController` and `BookService` remain unchanged, consistent with task
  #3's verification.
- All required test classes are present: `src/test/java/com/example/bookshelf/service/BookServiceTest.java`,
  `src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java`,
  `src/test/java/com/example/bookshelf/repository/BookRepositoryTest.java`,
  `src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java`,
  `src/test/java/com/example/bookshelf/controller/BookControllerTest.java`.

No discrepancy, regression, or drift was found versus the approved plan,
design review, or architecture. No code or test edit was made in this rerun.

### Re-run validation evidence (task #9's sweep)

Environment: Maven on Windows 11; Java 17.0.2 runtime for tests; Spring Boot
4.0.8 / Hibernate ORM 7.2.24.Final / H2 2.4.240 (unchanged from the
2026-12-28 run).

| Command                                           | Result                                                                                                                                                                        |
| ------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mvn -Dtest=BookServiceTest test`                 | PASS — 17 tests, 0 failures, 0 errors, 0 skipped                                                                                                                              |
| `mvn -Dtest=BookRepositoryTest test`              | PASS — 2 tests, 0 failures, 0 errors, 0 skipped; Hibernate log again shows the real H2 unique-index violation on the duplicate case                                           |
| `mvn -Dtest=GlobalExceptionHandlerTest test`      | PASS — 1 test, 0 failures, 0 errors, 0 skipped                                                                                                                                |
| `mvn -Dtest=BookConcurrencyTest test` (run twice) | PASS both times — 1 test, 0 failures, 0 errors, 0 skipped each run; real unique-index violation logged each time, no `500` observed                                           |
| `mvn -Dtest=BookControllerTest test`              | PASS — 24 tests, 0 failures, 0 errors, 0 skipped                                                                                                                              |
| `mvn -Dtest=BookApiFunctionalTest test`           | PASS — 7 tests, 0 failures, 0 errors, 0 skipped (visible-Chrome Selenium run completed successfully in this environment; non-failing CDP-version warning for Chrome 159 only) |
| `mvn test` (full suite)                           | PASS — 45 JUnit 5 tests (17 service + 24 controller + 1 handler + 2 repository + 1 concurrency) + 7 TestNG tests (functional) = 52 total, 0 failures, 0 errors, 0 skipped     |

No `500`-level response was observed for any duplicate-creation path in any
run, and the concurrency test's follow-up `GET /books` continued to show
exactly one surviving row for the raced title/author in both reruns.

### Conclusion

The US-6 implementation remains correct and fully validated against the
approved plan, design review, and architecture. This rerun's job was
re-confirmation, not new work: no files under `src/main` or `src/test` were
modified. This addendum is the only change made to `docs/implementation.md`
in this rerun.

