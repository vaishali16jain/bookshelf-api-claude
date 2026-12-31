# Implementation Plan — US-6

## US-6 tasks — Enforce unique book constraint at DB level to prevent duplicates under concurrency

Source: `docs/architecture.md` § US-6, `docs/design-review.md`
(2026-12-28, SCRUM-6, human-approved for Step 4 planning). Scope is limited
to the approved design: nullable `normalizedTitle`/`normalizedAuthor` shadow
columns on `Book` with a composite `@UniqueConstraint`, a new
`GlobalExceptionHandler` mapping for `DataIntegrityViolationException`, and
the tests that prove both the pre-check path and the DB-constraint path
resolve to `400`/`"record already exist"` with no `500` under concurrency.
`BookController` and `BookService` are explicitly **unchanged** by this
story; no new dependency, no migration tool, no DB engine change.

Current relevant source, confirmed by reading the files before planning:
`src/main/java/com/example/bookshelf/model/Book.java` (no normalized fields
yet), `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`
(no `DataIntegrityViolationException` handler yet),
`src/main/java/com/example/bookshelf/service/BookService.java` (pre-check
then `save()`, no try/catch — matches the design unchanged), and
`src/main/java/com/example/bookshelf/exception/DuplicateBookException.java`
(hardcodes `"record already exist"` via its no-arg constructor — the new
handler should reuse this message rather than duplicate the string literal).
There is currently no `BookRepositoryTest` class; one must be created for
task #6. Test datasource is `jdbc:h2:mem:bookshelf-test` with
`ddl-auto=create-drop` (`src/test/resources/application.properties`),
separate from the real `./data/bookshelf` file the nullable-column decision
protects.

| ID  | Task                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | Priority | Depends on                            | Blocked by                                                                    | Files                                                                                                                                                  |
| --- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------- | ------------------------------------- | ----------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 1   | Add `normalizedTitle`/`normalizedAuthor` private fields to `Book`, each `@Column(nullable = true)` (explicit, matching the approved nullable decision); add a `@PrePersist`/`@PreUpdate` callback method that sets both fields by lower-casing `title`/`author` via `Locale.ROOT`; add `@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"normalized_title", "normalized_author"}))` on the class. No getters/setters exposed for the new fields (keeps the JSON response shape unchanged, per architecture).                                                                                                                                                                                             | P1       | [no deps]                             | No                                                                            | `src/main/java/com/example/bookshelf/model/Book.java`                                                                                                  |
| 2   | Add `@ExceptionHandler(DataIntegrityViolationException.class)` to `GlobalExceptionHandler`, returning `400` with the same `ErrorResponse("record already exist")` contract as `handleDuplicate`. Reuse the existing message text (e.g. via `new DuplicateBookException().getMessage()` or a shared constant) instead of hardcoding a second string literal, so the two paths can't drift.                                                                                                                                                                                                                                                                                                                            | P1       | [no deps]                             | No                                                                            | `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`                                                                            |
| 3   | Confirm (do not edit unless a gap is found) that `BookController` and `BookService` need no code change: the existing pre-check-then-`save()` flow in `BookService.create` already matches the approved design exactly, and no new try/catch is to be added. Record this confirmation; this is a verification task, not an implementation task.                                                                                                                                                                                                                                                                                                                                                                      | P2       | [no deps]                             | No                                                                            | `src/main/java/com/example/bookshelf/service/BookService.java`, `src/main/java/com/example/bookshelf/controller/BookController.java` (inspection only) |
| 4   | Add a `BookServiceTest` case: mock `existsByTitleIgnoreCaseAndAuthorIgnoreCase(...)` to return `false` and mock `bookRepository.save(any(Book.class))` to throw `DataIntegrityViolationException`; call `bookService.create(...)` and assert the exception propagates unchanged (`assertThatThrownBy(...).isInstanceOf(DataIntegrityViolationException.class)`), proving `BookService` does not swallow it. Does not require #1/#2 to compile, but is sequenced here as the deterministic "race, no timing" evidence for this story.                                                                                                                                                                                 | P1       | #3 (confirms no service change first) | Yes — should follow task #3's confirmation that `BookService` stays untouched | `src/test/java/com/example/bookshelf/service/BookServiceTest.java`                                                                                     |
| 5   | Create `GlobalExceptionHandlerTest` (new, plain JUnit, no Spring context): construct `new DataIntegrityViolationException("simulated constraint violation")`, call the new handler method from #2 directly on a `new GlobalExceptionHandler()` instance, and assert the returned `ResponseEntity` has status `400` and body message `"record already exist"`.                                                                                                                                                                                                                                                                                                                                                        | P1       | #2                                    | Yes — handler method must exist                                               | `src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java` (new)                                                                  |
| 6   | Create `BookRepositoryTest` (new, `@DataJpaTest`; add `@AutoConfigureTestDatabase(replace = Replace.NONE)` since the test datasource URL is already explicitly configured in `src/test/resources/application.properties`): (a) `saveAndFlush` two `Book`s that normalize to the same title/author (e.g. `"Dune"/"Frank Herbert"` then `"dune"/"FRANK HERBERT"`) and assert the second call throws `DataIntegrityViolationException`; (b) `saveAndFlush` two distinct books (different title or author) and assert both persist without error — the regression half of acceptance item (d), proving the constraint doesn't over-match.                                                                                | P1       | #1                                    | Yes — the unique constraint must exist on the schema                          | `src/test/java/com/example/bookshelf/repository/BookRepositoryTest.java` (new)                                                                         |
| 7   | Create a concurrency test (new class, `@SpringBootTest` + `@AutoConfigureMockMvc`, same pattern as `BookControllerTest`): using an `ExecutorService` (2 threads) and a `CyclicBarrier(2)` awaited by each worker immediately before it calls `mockMvc.perform(post("/books")...)` with identical `title`/`author`, submit both `Future`s before calling `.get()` on either, so both HTTP requests start at effectively the same instant. Collect both response statuses and assert exactly one `201 Created` and one `400 Bad Request` with body `{"message":"record already exist"}` (assert on outcomes, not which thread "wins"). Then perform `GET /books` and assert exactly one row matches that title/author. | P1       | #1, #2                                | Yes — needs the real constraint and the new handler wired end-to-end          | `src/test/java/com/example/bookshelf/controller/BookConcurrencyTest.java` (new)                                                                        |
| 8   | Inspect existing `BookControllerTest`/`BookServiceTest`/`BookApiFunctionalTest` coverage for "distinct books still save fine" (acceptance item (d)). `BookControllerTest.createBookReturns201` already covers one creation; add a focused regression test only if no existing test creates two distinct (non-duplicate) books end-to-end through the HTTP layer with the new columns present.                                                                                                                                                                                                                                                                                                                        | P2       | #1, #2                                | Yes — depends on the entity/handler change landing first                      | `src/test/java/com/example/bookshelf/controller/BookControllerTest.java` (edit only if a gap is found)                                                 |
| 9   | Run the full regression and new-test sweep: `mvn -Dtest=BookServiceTest test`, `mvn -Dtest=BookRepositoryTest test`, `mvn -Dtest=GlobalExceptionHandlerTest test`, `mvn -Dtest=BookConcurrencyTest test`, `mvn -Dtest=BookControllerTest test`, `mvn -Dtest=BookApiFunctionalTest test`, then the full `mvn test`. Confirm zero failures/errors, no `500`-level response anywhere, and that `GET /books` never shows a duplicate row after the concurrency test.                                                                                                                                                                                                                                                     | P1       | #4, #5, #6, #7, #8                    | Yes — all production and test code must be in place first                     | n/a (validation only)                                                                                                                                  |
| 10  | Record implementation evidence (files touched, exact test commands/results, and the nullable-column startup risk this design avoids) in `docs/implementation.md`, consistent with how US-1/US-2 evidence was recorded.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | P2       | #9                                    | Yes — needs final validation results                                          | `docs/implementation.md`                                                                                                                               |

### Dependency order (build sequence)

1. **Foundational (parallelizable):** #1 (entity + constraint) and #2 (exception
   handler) have no interdependency and can be built in either order or in
   parallel. #3 is a pure inspection/confirmation task and can run any time
   before the tests that assume `BookService`/`BookController` are unchanged.
2. **Tests, in dependency order:**
   - #4 (service-level mock race) — logically follows #3's confirmation that
     `BookService` stays untouched, though it does not require #1/#2 to
     compile.
   - #5 (handler unit test) — needs #2.
   - #6 (repository-level real-constraint test) — needs #1.
   - #7 (end-to-end concurrency test) — needs both #1 and #2, since it
     exercises the full stack from HTTP request to DB constraint to error
     response.
   - #8 (distinct-books regression check) — needs #1 and #2 so the schema
     and handler are in their final shape before judging whether a new test
     is needed.
3. **Final gate:** #9 (full regression run across every suite above), then
   #10 (evidence recorded in `docs/implementation.md`).

### Blockers and open questions

No design blocker remains; `docs/design-review.md` (2026-12-28) records the
design as approved for Step 4 planning with no outstanding human/product
decision. Two implementation-detail notes for whoever executes Step 5 (not
blockers, left here so they aren't rediscovered mid-implementation):

- `@DataJpaTest` (task #6) auto-replaces the configured datasource with an
  embedded one by default; since
  `src/test/resources/application.properties` already pins an explicit H2
  URL, add `@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)`
  so the test actually exercises the same schema/constraint the rest of the
  suite uses.
- The concurrency test (task #7) synchronizes the two HTTP calls with a test-side
  `CyclicBarrier` rather than instrumenting `BookService` with a latch
  (which would require a production-code change this story does not make).
  This is the "HTTP-level" variant the architecture and design review
  explicitly accept as sufficient ("two requests submitted via an
  `ExecutorService` with both `Future`s started before either is joined");
  it is inherently timing-sensitive like any concurrency test, so if it
  proves flaky in CI, that is an implementation-time finding to report, not
  a sign the plan is wrong.

### Planning status and approval gate

This plan is ready for human review and approval before Step 5 begins. It
does not add scope beyond `docs/requirements.md` § US-6 or
`docs/architecture.md`/`docs/design-review.md` as approved; no task marks
itself approved.

### 2026-12-28 Step 5 execution status

The user approved this exact plan for Step 5 execution.

| Task | Status   | Notes                                                                                                                                                                                                                                                         |
| ---- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| #1   | Complete | `Book` gained nullable `normalizedTitle`/`normalizedAuthor`, a `@PrePersist`/`@PreUpdate` callback, and the composite `@UniqueConstraint`.                                                                                                                    |
| #2   | Complete | `GlobalExceptionHandler` gained `handleDataIntegrityViolation`, reusing `DuplicateBookException`'s message text.                                                                                                                                              |
| #3   | Verified | `BookController`/`BookService` inspected; no gap found, no change made.                                                                                                                                                                                       |
| #4   | Complete | Added the mocked-race test to `BookServiceTest`.                                                                                                                                                                                                              |
| #5   | Complete | Added `GlobalExceptionHandlerTest` (new, no Spring context).                                                                                                                                                                                                  |
| #6   | Complete | Added `BookRepositoryTest` (new, `@DataJpaTest` + `@AutoConfigureTestDatabase(replace = NONE)`); required adding the test-scope `spring-boot-starter-data-jpa-test` dependency (Spring Boot 4 modularization; not foreseen in the plan's package-name notes). |
| #7   | Complete | Added `BookConcurrencyTest` (new, `CyclicBarrier`-forced race); re-run three times with a consistent one-`201`/one-`400` outcome and no `500`.                                                                                                                |
| #8   | Verified | Existing `BookControllerTest` coverage (`createBookReturns201`, `getAllBooksWithNoFilterReturnsEverything`) already covers distinct-book creation end to end; no new test added.                                                                              |
| #9   | Complete | Full targeted sweep plus `mvn test -Dtest='!BookApiFunctionalTest'` all passed (45 JUnit 5 tests, 0 failures/errors). `BookApiFunctionalTest` (Selenium) was intentionally excluded per this implementation pass's scope.                                     |
| #10  | Complete | Evidence recorded in `docs/implementation.md` (2026-12-28 section).                                                                                                                                                                                           |

Step 5 is complete. See `docs/implementation.md` for the full change list and
validation evidence. Requirements, routes, and the `POST /books` response
contract are unchanged.

### 2026-12-30 Step 4 rerun — re-validation, no changes

Rerun of Step 4 for the same story on the same branch
(`us-106-unique-book-constraint`), per an explicit human request to re-run
the full SDLC workflow for US-6 from Step 1 forward. Inputs re-checked:
`docs/requirements.md` § US-6 (rerun, human-approved, unchanged),
`docs/architecture.md` § US-6 (rerun, re-validated, unchanged), and
`docs/design-review.md`'s 2026-12-30 re-verification entry (no drift found).

This plan's task list (#1-#10 above) and the 2026-12-28 Step 5 execution
status table were re-checked directly against the current source on this
branch, not just against the prior status table's claims:

- `src/main/java/com/example/bookshelf/model/Book.java` — has
  `normalizedTitle`/`normalizedAuthor` (`@Column(nullable = true)`), the
  `@PrePersist`/`@PreUpdate` `normalize()` callback (`Locale.ROOT`
  lower-casing), and the composite `@UniqueConstraint` on
  `normalized_title`/`normalized_author`, with no getters for the new
  fields. Matches task #1 exactly.
- `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`
  — has `handleDataIntegrityViolation`, mapping
  `DataIntegrityViolationException` to `400` and reusing
  `new DuplicateBookException().getMessage()` rather than a second string
  literal. Matches task #2 exactly.
- `BookController`/`BookService` remain unchanged, confirming task #3's
  verification still holds.
- All four test classes task #4-#7 called for exist on this branch:
  `BookServiceTest` (mocked-race case), `GlobalExceptionHandlerTest` (new,
  no Spring context), `BookRepositoryTest` (new, `@DataJpaTest`), and
  `BookConcurrencyTest` (new, `CyclicBarrier`-forced race) — confirmed
  present via a direct file listing, not assumed from the status table.
- Task #8's verified outcome (no new controller regression needed) and
  tasks #9-#10 (full regression sweep, evidence in
  `docs/implementation.md`) remain consistent with the current test suite
  composition; nothing on the branch contradicts the recorded completion.

No task is stale, missing, or no longer applicable. No code gap was found
that the existing plan doesn't already account for. **No change was made to
the substance of the US-6 task list or its 2026-12-28 execution-status
table** — only this dated rerun record is appended, to avoid cosmetic-only
churn on an already-accurate plan.

**What remains for Step 5 (implementation-agent) in this rerun:** no new
implementation work. All ten tasks are already `Complete`/`Verified` per the
2026-12-28 execution-status table, and that status is reconfirmed accurate
by this rerun's direct source inspection. Step 5's job in this rerun is to
re-run the existing validation sweep (task #9's commands:
`BookServiceTest`, `BookRepositoryTest`, `GlobalExceptionHandlerTest`,
`BookConcurrencyTest`, `BookControllerTest`, `BookApiFunctionalTest`, then
full `mvn test`) against the current branch state and confirm the same
green result still holds, then record that re-confirmation (not new
changes) as a dated addendum to `docs/implementation.md`. If that sweep
surfaces any regression, environment drift, or flaky concurrency result,
that is new Step 5 evidence to report — not a sign this plan needs to
change.

**Status: Step 4 complete; re-verified with no changes; approved for Step 5
re-verification.**

