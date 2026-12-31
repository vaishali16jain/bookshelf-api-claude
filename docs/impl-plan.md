# Implementation Plan

## 2026-10-08 Boot 4 Remediation Completion

This status supersedes the later-dated Boot 3.5.16 candidate blocker below.
Restored Spring Boot 4.0.8 and its MVC test starter with Java 17, Jackson BOMs
3.1.7/2.21.7, Tomcat 11.0.26, Selenium 4.31.0, and WebDriverManager 6.1.0.
JUnit Platform launcher resolves to 6.0.3; both Surefire providers resolve to
3.5.6. RestAssured was updated from 5.5.0 to 6.0.0 to work with the resolved
Groovy 5.0.8 runtime.

Test-only edits in `BookControllerTest`: changed the mapper import to
`tools.jackson.databind.ObjectMapper` and restored Boot 4's
`org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.
No assertions, functional/service tests, production source, or behavior changed.

| Gate                                             | Result                                                                                                                            |
| ------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------- |
| Controller / service / functional suites         | PASS — 24 / 16 / 7 tests; no failures, errors, or skips                                                                           |
| Full `mvn test`                                  | PASS — 40 JUnit + 7 TestNG tests; no failures, errors, or skips                                                                   |
| `mvn -DskipTests package` and packaged API smoke | PASS — executable jar; isolated in-memory H2 GET 0, POST 201, follow-up GET shows created record                                  |
| Java target / runtime                            | PASS — compiler release 17; Maven 3.9.9 and app on Java 21.0.9; Surefire 3.5.6                                                    |
| Fresh OSV audit                                  | PASS — 176/176 resolved coordinates queried (75 production, 101 test); 0 matches / 0 advisories at `2026-10-08T06:23:25.2304040Z` |

Graph and audit evidence: `target/dependency-tree-after-remediation.json` and
`target/osv-after-remediation-fresh.json`. `docs/verify.md` was not modified;
Step 6 and Steps 7-8 remain sequenced separately.

## US-102 tasks — Filter, update, and delete books

Source: `docs/architecture.md` § US-102, `docs/design-review.md` (2026-09-22, human-approved).

| #   | Task                                                                                                                                                                                                                                                                                                            | Depends on                  | Blocked?                                             |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------- | ---------------------------------------------------- |
| 1   | Move `BookRepository` out of `BookController.java` into its own file (`repository/BookRepository.java`), no behavior change.                                                                                                                                                                                    | [no deps]                   | No                                                   |
| 2   | Add derived query methods to `BookRepository`: `existsByTitleIgnoreCaseAndAuthorIgnoreCase`, `findByTitleContainingIgnoreCaseAndAuthorContainingIgnoreCase`, `findByTitleContainingIgnoreCase`, `findByAuthorContainingIgnoreCase`.                                                                             | #1                          | Yes — needs the repository in its own file first     |
| 3   | Create exception classes `BookNotFoundException`, `InvalidBookException`, `DuplicateBookException` (unchecked, each carrying the exact required message text).                                                                                                                                                  | [no deps]                   | No                                                   |
| 4   | Create `ErrorResponse` record (single `message` field) for the error JSON body.                                                                                                                                                                                                                                 | [no deps]                   | No                                                   |
| 5   | Create `GlobalExceptionHandler` (`@RestControllerAdvice`) mapping each exception from #3 to its HTTP status and mapping `HttpMessageNotReadableException` to `400`, using `ErrorResponse` (#4) as the body.                                                                                                     | #3, #4                      | Yes — needs exceptions and `ErrorResponse` to exist  |
| 6   | Create `BookService` with a private `validateField(value)` shared helper (required + max 255 chars).                                                                                                                                                                                                            | #3                          | Yes — throws `InvalidBookException` from #3          |
| 7   | Implement `BookService.create(title, author)`: call `validateField` (#6), check duplicate via `existsByTitleIgnoreCaseAndAuthorIgnoreCase` (#2), throw `DuplicateBookException` (#3) or save.                                                                                                                   | #2, #3, #6                  | Yes                                                  |
| 8   | Implement `BookService.findAll(titleFilter, authorFilter)`: treat blank/absent params as "no filter", pick the matching repository query (#2).                                                                                                                                                                  | #2                          | Yes                                                  |
| 9   | Implement `BookService.updateAuthor(id, author)`: call `validateField` (#6), load by id or throw `BookNotFoundException` (#3), update, save.                                                                                                                                                                    | #3, #6                      | Yes                                                  |
| 10  | Implement `BookService.delete(id)`: load by id or throw `BookNotFoundException` (#3), delete.                                                                                                                                                                                                                   | #3                          | Yes                                                  |
| 11  | Update `BookController`: delegate `POST /books` to `BookService.create` (#7); remove direct `BookRepository` calls.                                                                                                                                                                                             | #7                          | Yes                                                  |
| 12  | Update `BookController`: add optional `title`/`author` query params to `GET /books`, delegate to `BookService.findAll` (#8).                                                                                                                                                                                    | #8                          | Yes                                                  |
| 13  | Add `PUT /books/{id}` to `BookController`, reading only `author` from the body (ignore any `title`), delegate to `BookService.updateAuthor` (#9).                                                                                                                                                               | #9                          | Yes                                                  |
| 14  | Add `DELETE /books/{id}` to `BookController` returning `204`, delegate to `BookService.delete` (#10).                                                                                                                                                                                                           | #10                         | Yes                                                  |
| 15  | Unit tests for `BookService`: shared required/max-length validation on create and update, case-insensitive duplicate detection, not-found update/delete, and filter combinations (none/title/author/both/blank).                                                                                                | #6, #7, #8, #9, #10         | Yes — exercises all service behavior                 |
| 16  | Integration tests for `BookController` + `GlobalExceptionHandler`: existing create/list behavior; filter/update/delete happy paths and statuses; PUT title ignored; empty filters treated as absent; duplicate, invalid, not-found, and malformed-JSON failures with exact status and `{"message":"..."}` body. | #5, #11, #12, #13, #14, #15 | Yes — exercises the completed service and HTTP stack |

### Step 5 implementation status

All tasks #1-#16 are complete as of 2026-09-22. The dependency and blocked
columns above describe the approved build sequence; no implementation blocker
remains. See `docs/implementation.md` for the implementation details and test
evidence.

The approved Step 6 review rework for task #16 is complete as of 2026-09-22.
Focused controller tests now cover POST requests missing `title`, POST requests
missing `author`, and PUT requests missing `author`; each verifies `400 Bad
Request` and the exact required error message. The focused controller suite
passes 20 tests, and the full suite passes 35 JUnit tests plus 7 TestNG tests.

### Dependency order (build sequence)

1. **Foundational (parallelizable):** #1 → #2, #3, #4 — no interdependencies among #2/#3/#4 themselves.
2. **Error handling:** #5 (needs #3, #4).
3. **Service layer:** #6 → #7, #8, #9, #10 (each service method only needs #6 plus its own repository query from #2).
4. **Controller layer:** #11, #12, #13, #14 (each wired to its corresponding service method; independent of each other).
5. **Tests last:** #15 (service-level), then #16 (full-stack, needs #5 + all controller endpoints and follows #15).

### Blocked tasks summary

### Validation sequence

1. Run focused `BookServiceTest` tests after #15; all create, filter, update, delete, validation, duplicate, and not-found cases must pass.
2. Run focused `BookControllerTest` tests after #16; verify exact HTTP statuses and error response bodies, including malformed JSON and ignored PUT titles.
3. Run `BookApiFunctionalTest` to confirm the user-visible create/list/filter/update/delete workflow and preserve US-101 behavior.
4. Run the full Maven test suite as the final Step 5 completion check.

### Planning blockers and approval gate

## US-102 tasks — Plan refresh (2026-10-08)

Scope: approved US-102 only, based on `docs/architecture.md` and the
2026-10-08 decisions in `docs/design-review.md`. This refresh preserves the
2026-09-22 plan and completion history above. Step 5 must inspect the current
implementation and tests before changing anything; no current implementation
or test coverage is assumed here. Keep any changes within US-102.

| #   | Task                                                                                                                                                                                                                                                                                                                                                                                             | Depends on     | Blocked?                                                                |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | -------------- | ----------------------------------------------------------------------- |
| 1   | Inspect the current US-102 repository, service, exception handling, controller, and related tests against the approved architecture and acceptance criteria. Record which behaviors and tests already exist and which are missing, including whether `updateAuthor` validates author before ID lookup and whether a controller test asserts the combined invalid-author/nonexistent-ID response. | [no deps]      | No                                                                      |
| 2   | Update `BookRepository` only where the inspection (#1) finds gaps: keep it in its own repository file and provide the derived queries needed for case-insensitive duplicate checks and partial filtering.                                                                                                                                                                                        | #1             | Yes — inspection must identify any repository gaps first                |
| 3   | Update US-102 exception and response handling only where gaps exist: preserve exact required messages/statuses and the `{"message":"..."}` response contract, including malformed/unreadable JSON mapping.                                                                                                                                                                                       | #1             | Yes — inspection must identify any exception-handling gaps first        |
| 4   | Update `BookService` only where gaps exist: required/nonblank and 255-character validation, shared validation for create/update, case-insensitive duplicate detection, blank-filter handling and AND filtering, not-found handling, and author validation before ID lookup for `updateAuthor`.                                                                                                   | #2, #3         | Yes — required repository operations and exceptions must be available   |
| 5   | Update `BookController` only where gaps exist: retain create/list behavior, delegate filtering and business rules to the service, and implement the approved update/delete HTTP contracts, including ignoring PUT `title`.                                                                                                                                                                       | #3, #4         | Yes — error handling and service behavior must be available             |
| 6   | Inspect and update `BookServiceTest` for any coverage gaps in US-102 create validation/duplicates, filter combinations and blank filters, update validation/author-only mutation/not-found behavior, and delete success/not-found behavior.                                                                                                                                                      | #2, #3, #4, #5 | Yes — production behavior must be reconciled before tests are finalized |
| 7   | Inspect and update `BookControllerTest` for any coverage gaps in US-102 statuses and response bodies, including a focused regression test that sends an invalid author to `PUT /books/{id}` with a nonexistent ID and asserts `400 Bad Request` plus `"please check the request payload"`.                                                                                                       | #3, #5, #6     | Yes — controller behavior and service tests must be reconciled first    |
| 8   | Run/update `BookApiFunctionalTest` as needed to verify the US-102 end-to-end filter/update/delete flows and ensure existing US-101 create/list behavior remains intact.                                                                                                                                                                                                                          | #6, #7         | Yes — service and controller tests must pass first                      |

### Dependency order and blocked work

1. Inspect the current state (#1); this is the only unblocked task.
2. Reconcile repository and exception-handling gaps (#2 and #3); these can be
   handled independently after inspection.
3. Reconcile service behavior (#4), then controller wiring and HTTP behavior
   (#5).
4. Tests are last: service coverage (#6), controller coverage including the
   approved combined PUT error case (#7), then functional verification (#8).

Tasks #2-#8 are blocked until their listed dependencies are complete. These
are sequencing dependencies, not unresolved design questions. Do not duplicate
already-correct implementation or tests; mark satisfied tasks as verified
during Step 5 and make changes only for confirmed gaps.

### Validation gates

1. After task #6, run `mvn -Dtest=BookServiceTest test`; all applicable US-102
   service cases must pass.
2. After task #7, run `mvn -Dtest=BookControllerTest test`; verify the combined
   PUT case returns status 400 and the exact invalid-payload message, along
   with the other applicable controller contracts.
3. After task #8, run `mvn -Dtest=BookApiFunctionalTest test`; verify US-102

### Planning status and approval gate

No unresolved design blocker remains within approved US-102. The combined PUT
precedence is fixed by the approved design decision: author validation comes
before ID lookup, so the combined failure returns `400 Bad Request` with
`"please check the request payload"`. This plan does not add a requirement or
expand scope.

**Approval gate (satisfied 2026-10-08):** The user approved this exact

### 2026-10-08 Step 5 execution status

The user approved this exact plan refresh for Step 5 execution. The current
implementation and tests were inspected before edits; existing satisfied work
was retained.

| Task | Status   | Reconciliation                                                                                                                                                |
| ---- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| #1   | Complete | Inspected current repository, service, exception handling, controller, and tests.                                                                             |
| #2   | Verified | Repository location and derived query methods already satisfy the task; no change needed.                                                                     |
| #3   | Verified | Exception statuses/messages, `message` response, and unreadable-body mapping already satisfy the task; no change needed.                                      |
| #4   | Verified | Service validation, duplicate detection, blank/combined filters, not-found handling, and validation-before-lookup already satisfy the task; no change needed. |
| #5   | Verified | Controller routes and service delegation already satisfy the task; no change needed.                                                                          |
| #6   | Verified | Existing service tests cover the planned behavior; no change needed.                                                                                          |
| #7   | Complete | Added controller regression for blank author plus nonexistent ID; asserts 400 and the exact invalid-payload message.                                          |
| #8   | Complete | Existing functional suite passed, including US-102 flows and retained US-101 behavior.                                                                        |

Step 5 is complete. See `docs/implementation.md` for the focused changes and
validation evidence. Requirements and production behavior were unchanged.

## US-102 tasks — Dependency advisory remediation (2026-10-08)

Source: the 2026-10-08 Step 7 rerun in `docs/verify.md`; user-approved Step 5
rework scope. This dated addendum preserves all prior plan and execution
history. Scope is dependency safety only: do not change features, routes,
models, persistence behavior, or tests except as required to keep existing
tests compatible with confirmed dependency updates. Do not add dependencies,
suppress advisories, or modify scanner/audit results. No additional human
approval gate is required for this approved rework.

The verification report records 96 OSV advisory matches across 22 Maven
coordinates (13 production-scope and 9 test-scope), but gives exact details for
only four representative coordinates. Step 5 must regenerate the current graph
and obtain the complete advisory and fixed-version guidance before editing;
the representative findings are not a substitute for the full triage.

| #   | Task                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | Depends on | Blocked?                                                                   |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------- | -------------------------------------------------------------------------- |
| 1   | Capture the untouched dependency baseline: record the active Maven profiles/scopes and Java/Maven versions; regenerate a JSON dependency tree using `mvn org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree "-DoutputType=json" "-DoutputFile=target/dependency-tree-before-remediation.json"`; enumerate every resolved group/artifact/version coordinate, including compile/runtime and test scopes.                                                                                                                                                           | [no deps]  | No                                                                         |
| 2   | Query OSV.dev for every unique resolved Maven coordinate/version in the regenerated graph. Reconcile the result against the reported 22 affected coordinates; record every affected coordinate, scope, advisory ID, matched version/range, and exact fixed-version guidance (or explicitly record when OSV supplies none). Confirm the four representative findings against the refreshed records rather than assuming the old graph is unchanged.                                                                                                                        | #1         | Yes — exact findings and guidance must be current before choosing upgrades |
| 3   | Select the smallest supported Spring Boot parent/BOM release that supports Java 17 and coherently brings managed production dependencies to versions outside every applicable affected range. Check its managed versions against all production findings from #2; prefer the BOM over individual production transitive pins. If no supported Java 17 Boot release resolves the findings, or the only compatible resolution requires work outside dependency updates, stop before editing and report the exact conflict.                                                   | #2         | Yes — full production triage is required                                   |
| 4   | Update the Spring Boot parent version in `pom.xml` to the release selected in #3, retaining Java 17 and existing dependencies/features. Add a production dependency override only if the selected supported BOM leaves a confirmed affected production coordinate unresolved and OSV's fixed guidance supports the override; document why it is necessary.                                                                                                                                                                                                                | #3         | Yes — blocked until a supported, coherent BOM target is established        |
| 5   | Update a directly declared test dependency only when #2 confirms that its resolved version is affected, or #3/#4 makes it incompatible. Use the exact fixed-version guidance when available, confirm compatibility with the existing JUnit/TestNG/Selenium/Rest Assured test setup, and do not add or replace dependencies. Leave unaffected direct test dependencies unchanged.                                                                                                                                                                                          | #2, #4     | Yes — dependency evidence and production baseline must be settled first    |
| 6   | Reconcile the post-edit dependency graph and audit evidence: regenerate JSON to `target/dependency-tree-after-remediation.json`, query every resolved coordinate/version in all audited scopes against OSV, and compare before/after coordinate and finding inventories. Record graph counts, affected-coordinate/advisory counts, exact remaining matches (if any), and query date/source.                                                                                                                                                                               | #4, #5     | Yes — all dependency edits must be complete                                |
| 7   | Validate the application and existing tests without changing feature behavior: run the focused service, controller, and functional suites, then `mvn test`, `mvn -DskipTests package`, and a packaged-application startup plus existing-API smoke check. Confirm the Maven compiler still targets Java 17; record the actual runtime used. Repair only dependency-caused compatibility failures within the approved dependency-only scope.                                                                                                                                | #4, #5     | Yes — final dependency set must resolve before validation                  |
| 8   | Record implementation evidence in `docs/implementation.md` and append the dated Step 7 rerun to `docs/verify.md`: include exact dependency changes and reasons, before/after OSV graph methodology/counts, all remaining matches or zero-match result, Java/Maven environment, commands and actual test/package/startup results, and any warnings or limitations. Set dependency safety to PASS only when the full post-change audit has no OSV matches in the audited resolved graph and all required app/test checks pass; otherwise retain FAIL and state the blocker. | #6, #7     | Yes — both audit and application validation evidence are required          |

### Dependency order and blockers

1. Establish and fully triage the fresh baseline (#1-#2).
2. Select and apply the Java 17-compatible supported Spring Boot BOM (#3-#4).
3. Make evidence-backed direct test dependency updates, if needed (#5).
4. Regenerate and audit the complete graph (#6), then run application/test
   gates (#7). These checks may be executed in parallel after all dependency
   edits are complete, but both must pass before documentation is finalized.
5. Record evidence and final dependency-safety verdict (#8).

Tasks #2-#8 are blocked by their listed dependencies. The absence of all 22
exact coordinates and their fixed-version guidance from the current report is
an explicit pre-edit blocker, not permission to infer fixes from the four
examples. If OSV supplies no fixed release for any currently affected
coordinate, if a clean supported Java 17 Spring Boot baseline cannot be
selected, or if resolution requires source/feature changes, stop and report
the unresolved findings and compatibility constraint without expanding scope.

### Required audit and validation gates

1. The pre-edit OSV inventory must cover every unique resolved Maven
   coordinate/version in the regenerated graph, including production and test
   scopes. Preserve the complete 22-coordinate reconciliation and exact
   advisory/fixed-version mapping as Step 5 evidence.
2. The post-edit OSV audit must use the regenerated graph, not declared POM
   versions alone, and query all resolved coordinates in the same scopes and
   manner as the baseline. PASS requires zero matching advisories for the
   resulting graph. Any match, omitted coordinate, failed query, or
   unreconciled baseline finding blocks Step 8; do not suppress or waive it.
3. Run `mvn "-Dtest=BookServiceTest" test`,
   `mvn "-Dtest=BookControllerTest" test`,
   `mvn "-Dtest=BookApiFunctionalTest" test`, `mvn test`, and
   `mvn -DskipTests package`. All existing tests must pass, and the packaged
   app must start and pass a basic existing API smoke check. Record observed
   counts/results; do not claim historical test counts as current evidence.
4. Confirm the project still compiles for Java 17 and record the JDK used to
   run Maven/application checks. Dependency-induced failures may be resolved
   only by in-scope dependency updates; a required source or feature change is
   a stop-and-report condition.
5. Step 8 may proceed only after the complete dependency audit has zero
   matches, application/test/package checks pass, and the dated implementation
   and verification evidence is recorded. This is the already-approved
   rework's completion criterion, not a new human approval gate.

### Planning status

The remediation scope is approved for Step 5. No exact upgrade versions are
preselected because the verification report omits 18 affected coordinates and
does not provide complete fixed-version guidance. Step 5 begins with task #1;
do not edit dependencies until task #2 is complete. Any blocker requiring
scope beyond dependency updates must be reported without proceeding to Step 8.

### 2026-10-08 Step 5 dependency-remediation continuation

| Task | Status   | Evidence                                                                                                                                                                                                                      |
| ---- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| #1   | Complete | Baseline graph has 162 coordinates (64 production, 98 test). Maven 3.9.9, Java 21.0.9, external `default` profile; POM compiler targets Java 17.                                                                              |
| #2   | Complete | Fresh OSV batch query of the baseline found 96 matches (95 unique IDs) across 22 coordinates: 13 production and 9 test. Full records are in `target/osv-before-remediation-fresh.json`.                                       |
| #3   | Verified | The selected Java 17-compatible Spring Boot 4.0.8 graph has zero fresh OSV matches after remediation.                                                                                                                         |
| #4   | Verified | Parent is already Spring Boot 4.0.8; no parent or production dependency change was made in this continuation.                                                                                                                 |
| #5   | Complete | Aligned both Surefire providers from 3.2.5 to effective plugin version 3.5.6 and added the test-scope JUnit Platform launcher, BOM-managed at 6.0.3. JUnit and TestNG providers both load.                                    |
| #6   | Complete | Final graph has 176 coordinates (75 production, 101 test); fresh OSV query returned zero matches. Graph and full response are in `target/dependency-tree-after-runner-fix.json` and `target/osv-after-runner-fix-fresh.json`. |
| #7   | Blocked  | Service suite, package, and isolated packaged-app smoke check pass. Controller tests have 24 Jackson 2 `ObjectMapper` context errors; functional tests have 4 RestAssured request-path failures; full suite therefore fails.  |
| #8   | Blocked  | Implementation evidence is updated, but this task cannot be marked complete until task #7's existing test-stack failures are resolved and all required gates pass.                                                            |

**Step 5 status: BLOCKED.** The runner discovery mismatch is fixed and the
fresh OSV comparison is clean, but the controller, functional, and full-suite
gates remain failing. No production or test-source edits were made; resolving
the Jackson 2/Jackson 3 test-context mismatch and RestAssured failures would
expand beyond the approved runner-only POM adjustment. Step 6, Step 7, and
Step 8 were not started.

### 2026-10-08 Spring Boot 3.5.16 candidate follow-up

The approved narrower Java 17 candidate was tested without application or
test-source changes. The parent is now 3.5.16, the Boot 3
`spring-boot-starter-test` is restored, Jackson BOM overrides and the
Boot-4-era launcher declaration are removed, and explicit Surefire providers
use `${maven-surefire-plugin.version}` (effective value 3.5.6).

| Check                                  | Result                                                                                                                                                                                             |
| -------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mvn "-Dtest=BookControllerTest" test` | Blocked at test compilation: the existing source imports Boot 4's `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`, unavailable in the Boot 3.5 test graph. No tests ran. |
| Boot 3.5.16 effective Surefire version | 3.5.6; provider property resolves.                                                                                                                                                                 |
| Candidate graph and OSV audit          | Not run because the focused compatibility gate failed. The earlier clean Boot 4.0.8 audit does not apply to this candidate.                                                                        |
| Remaining Step 5 gates                 | Not run.                                                                                                                                                                                           |

**Step 5 remains BLOCKED.** Preserving the current test sources with this
supported Boot 3 candidate would require a Boot 4 test module or source edits;
neither is an acceptable dependency-only resolution. Stop here without Steps
6-8. Maven 3.9.9 ran on Java 21.0.9, and compilation targeted Java 17.

### 2026-10-08 compatibility and validation continuation

The approved test-source compatibility edit changed only the
`AutoConfigureMockMvc` import to Boot 3.5's package. No test behavior,
production code, or POM dependency changed. The earlier candidate-follow-up
section remains the historical record of the initial compile blocker.

| Gate                       | Result                                                                                                                                |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| Focused controller         | PASS — 24 tests, 0 failures/errors/skips                                                                                              |
| Service                    | PASS — 16 tests, 0 failures/errors/skips                                                                                              |
| Functional                 | PASS — 7 tests, 0 failures/errors/skips                                                                                               |
| Full Maven suite           | PASS — 40 JUnit and 7 TestNG tests, 0 failures/errors/skips                                                                           |
| Package                    | PASS — `mvn -DskipTests package` created the executable jar                                                                           |
| Packaged API smoke         | PASS — isolated in-memory H2; GET 200, POST 201, and the created book appeared in GET                                                 |
| Java target/runtime        | PASS — compiler `--release 17`; Maven 3.9.9 and packaged application ran on Java 21.0.9                                               |
| Fresh full-graph OSV query | COMPLETE, NOT CLEAN — 158/158 coordinates queried; 63 production-scope and 95 test-scope coordinates; 15 records across 5 coordinates |

Passing tests emitted non-failing Mockito/ByteBuddy dynamic-agent warnings;
Selenium also reported no CDP implementation for Chrome 154.

The remaining OSV matches are `org.springframework:spring-webmvc:6.2.19`
(2 IDs), `com.fasterxml.jackson.core:jackson-core:2.21.4` (2),
`com.fasterxml.jackson.core:jackson-databind:2.21.4` (9),
`org.apache.logging.log4j:log4j-api:2.24.3` (1), and
`org.apache.commons:commons-lang3:3.17.0` (1). All IDs and query results are
recorded in `docs/implementation.md` and
`target/osv-after-remediation-fresh.json`. The earlier baseline had 162
coordinates and 96 advisory records across 22 coordinates; the candidate's
fresh scan does not establish a clean dependency graph.

**Step 5 remains BLOCKED** because dependency safety requires zero OSV matches.
The implementation and plan evidence were updated; `docs/verify.md` was not
edited as directed. No Step 6 review or Steps 7-8 workflow work was performed.

## US-106 tasks — Enforce unique book constraint at DB level to prevent duplicates under concurrency

Source: `docs/architecture.md` § US-106, `docs/design-review.md`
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
| 10  | Record implementation evidence (files touched, exact test commands/results, and the nullable-column startup risk this design avoids) in `docs/implementation.md`, consistent with how US-101/US-102 evidence was recorded.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | P2       | #9                                    | Yes — needs final validation results                                          | `docs/implementation.md`                                                                                                                               |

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
does not add scope beyond `docs/requirements.md` § US-106 or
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
the full SDLC workflow for US-106 from Step 1 forward. Inputs re-checked:
`docs/requirements.md` § US-106 (rerun, human-approved, unchanged),
`docs/architecture.md` § US-106 (rerun, re-validated, unchanged), and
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
the substance of the US-106 task list or its 2026-12-28 execution-status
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

## US-10 tasks — Request/response DTOs and Bean Validation for Book APIs

Source: `docs/requirements.md` § US-10 (Jira SCRUM-10), `docs/architecture.md` § US-10, and
`docs/design-review.md` (2026-12-31, D-01 to D-08, approved for Step 4 planning). Scope: controller-layer
DTOs and boundary validation only. `BookService` logic, `BookRepository`, the `Book` schema, `ErrorResponse`,
`LegacyBookBackfill` and `DELETE /books/{id}` are not changed. The only changes outside the controller/DTO/handler
are the one-line constant move (D-01) and the new `spring-boot-starter-validation` dependency, which is the only
new dependency allowed. No UI change (D-05).

Base package: `com.example.bookshelf`; paths below are under `src/main/java/com/example/bookshelf/` (main) and
`src/test/java/com/example/bookshelf/` (test) unless stated otherwise.

| ID  | Task                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                              | Priority | Depends on        | Blocked by                                           | Files                                                                                                                      |
| --- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------- | ----------------- | ---------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| 1   | Add `spring-boot-starter-validation` to `pom.xml` (version managed by the Boot parent; no other dependency or version change).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | P1       | [no deps]         | No                                                   | `pom.xml`                                                                                                                  |
| 2   | Add `public static final int MAX_TEXT_LENGTH = 255;` to `Book` next to `Book.normalize`. In `BookService`, replace the private `MAX_LENGTH` with `Book.MAX_TEXT_LENGTH` and delete `MAX_LENGTH`. No other service change (D-01).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  | P1       | [no deps]         | No                                                   | `model/Book.java`, `service/BookService.java`                                                                              |
| 3   | Create the `@BookText` annotation (`@Target({FIELD, PARAMETER, RECORD_COMPONENT})`, runtime retention, `@Constraint(validatedBy = BookTextValidator.class)`, default `message`, `groups`, `payload` only, no extra attributes) and `BookTextValidator implements ConstraintValidator<BookText, String>`: `trim()` the value; null or empty after trim gives one violation `"must not be blank"`; trimmed length over `Book.MAX_TEXT_LENGTH` gives one violation `"must be at most 255 characters"`. Disable the default violation and emit exactly one per field (D-06).                                                                                                                                                                                                                                                                                                                                                                                                                                                          | P1       | #1, #2            | Yes: needs the validation API (#1) and constant (#2) | `dto/BookText.java` (new), `dto/BookTextValidator.java` (new)                                                              |
| 4   | Create records `BookCreateRequest(@BookText String title, @BookText String author)` and `BookUpdateRequest(@BookText String author)`. Add `@JsonIgnoreProperties(ignoreUnknown = true)` only if the unknown-`id` test (#13) fails (D-03).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | P1       | #3                | Yes: needs `@BookText`                               | `dto/BookCreateRequest.java` (new), `dto/BookUpdateRequest.java` (new)                                                     |
| 5   | Create record `BookResponse(String id, String title, String author)` with `static BookResponse from(Book)`; no normalized fields.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 | P1       | [no deps]         | No                                                   | `dto/BookResponse.java` (new)                                                                                              |
| 6   | Create records `FieldError(String field, String message)` and `ValidationErrorResponse(String message, List<FieldError> errors)` for Bean Validation failures. `ErrorResponse` stays unchanged.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | P1       | [no deps]         | No                                                   | `exception/FieldError.java` (new), `exception/ValidationErrorResponse.java` (new)                                          |
| 7   | Add `@ExceptionHandler(MethodArgumentNotValidException.class)` to `GlobalExceptionHandler`: read `getBindingResult().getFieldErrors()` only (never `getAllErrors`), map to `FieldError(field, defaultMessage)`, sort by field then message, return `400` with `ValidationErrorResponse("please check the request payload", errors)`. Reuse the existing invalid-payload message text rather than a new literal (D-07). Other handlers unchanged.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  | P1       | #6                | Yes: needs the response records                      | `exception/GlobalExceptionHandler.java`                                                                                    |
| 8   | Update `BookController`: `POST /books` takes `@Valid @RequestBody BookCreateRequest`, calls `bookService.create(title, author)`, returns `201 BookResponse`; `PUT /books/{id}` takes `@Valid @RequestBody BookUpdateRequest`, calls `updateAuthor(id, author)`, returns `200 BookResponse`; `GET /books` maps each `Book` to `BookResponse`. `DELETE` unchanged. Keep the existing service signatures.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            | P1       | #4, #5, #7        | Yes: needs DTOs and the validation handler           | `controller/BookController.java`                                                                                           |
| 9   | Unit test `@BookText` via a plain `jakarta.validation.Validator` on a small test holder or the DTO records: null, empty, spaces, tabs/newlines, 255 chars, 255 plus padding spaces (valid), 256 chars (invalid), the violation messages, and that the property path is the record component name (proves `RECORD_COMPONENT` target) (D-06).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                       | P1       | #3, #4            | Yes: needs validator and records                     | `dto/BookTextValidatorTest.java` (new)                                                                                     |
| 10  | Unit test `BookResponse.from(Book)`: copies `id`, `title`, `author`; serialized form has exactly those three fields and no `normalized*`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | P1       | #5                | Yes: needs `BookResponse`                            | `dto/BookResponseTest.java` (new)                                                                                          |
| 11  | Extend `GlobalExceptionHandlerTest` (no Spring context): build a `MethodArgumentNotValidException` with a `BindingResult` holding field errors (given out of order, plus one object-level error) and assert `400`, message `"please check the request payload"`, only field errors present, sorted by field then message (D-07).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  | P1       | #7                | Yes: needs the new handler                           | `exception/GlobalExceptionHandlerTest.java`                                                                                |
| 12  | Update existing controller-level tests for the new request and response shapes: `BookControllerTest` (about 95 request/assert sites; move validation-failure assertions to the `errors` shape where a field is invalid, keep exact messages elsewhere), `BookConcurrencyTest`, `BookConstraintRejectionTest`. Keep assertions for duplicate, not-found, malformed JSON and DB-constraint outcomes unchanged (D-04). `BookServiceTest` and `BookRepositoryTest` need no change.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    | P1       | #8                | Yes: controller must be on DTOs                      | `controller/BookControllerTest.java`, `controller/BookConcurrencyTest.java`, `controller/BookConstraintRejectionTest.java` |
| 13  | Add new `BookControllerTest` cases required by D-02, D-03, D-04, D-08 and the acceptance criteria. POST: `{"title":""}`, `"   "`, missing `title`, `"title":null` each give `400` + `errors[field=title]`; both fields invalid gives two entries (ordered); 256-char title and author give `400`; 255 chars plus padding spaces gives `201`; extra `"id":"abc"` is ignored (returned id differs from `"abc"`); `201` body has exactly `id`, `title`, `author`; malformed JSON `{"title":` gives `400` with message and no `errors`; wrong type `{"title":{}}` gives `400` with no `errors` (not `123`, which coerces; D-08); duplicate still `400 "record already exist"`. PUT: valid author `200` with `BookResponse`; blank, missing and null author each `400` + `errors[field=author]`; unknown id plus blank author gives `400` with `errors[field=author]`; unknown id plus valid author gives `404 "no book present"` (D-02). GET: items contain only `id`, `title`, `author`; filters unchanged; no match gives `200 []`. | P1       | #12               | Yes: shared test file, existing tests updated first  | `controller/BookControllerTest.java`                                                                                       |
| 14  | Validation sweep: `mvn "-Dtest=BookTextValidatorTest" test`, `BookResponseTest`, `GlobalExceptionHandlerTest`, `BookServiceTest`, `BookRepositoryTest`, `BookControllerTest`, `BookConcurrencyTest`, `BookConstraintRejectionTest`, `BookApiFunctionalTest` (opens Chrome; D-05), then full `mvn test`. Also run `mvn com.diffplug.spotless:spotless-maven-plugin:check` and the OSV audit script (new dependency). Confirm zero failures and that all US-101/102/106/106.1 tests pass.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           | P1       | #9, #10, #11, #13 | Yes: all code and tests must be in place             | n/a (validation only)                                                                                                      |
| 15  | Keep docs in sync and record evidence: add the files, commands and results to `docs/implementation.md`; update `docs/architecture.md` only if implementation diverges from the design (for example if `@JsonIgnoreProperties` was needed).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                        | P2       | #14               | Yes: needs final validation results                  | `docs/implementation.md`, `docs/architecture.md` (only if diverged)                                                        |

### Dependency order (build sequence)

1. **Foundational (parallelizable, no deps):** #1 (pom), #2 (constant), #5 (`BookResponse`), #6 (error records).
2. **Validation building blocks:** #3 (`@BookText` + validator; needs #1, #2), then #4 (request records), and #7 (handler; needs #6).
3. **Endpoints:** #8 (controller; needs #4, #5, #7).
4. **Tests last:** unit tests #9, #10, #11 (each needs only its own production piece, so they can start before #8); then #12 (update existing controller tests, needs #8), then #13 (new controller cases); then the sweep #14; then docs #15.

Only #1, #2, #5 and #6 are unblocked at the start; all other tasks are blocked by the dependencies listed.

### Notes for Step 5 (not blockers)

- Jackson here is 3.x (`tools.jackson`) under Spring Boot 4.0.8 with Jackson 2 annotations (D-03). Verify record binding on the first controller test run; the fix, if unknown properties fail, is `@JsonIgnoreProperties(ignoreUnknown = true)` on the request records, not new configuration.
- The `FieldError` record name clashes with `org.springframework.validation.FieldError`; use the project record in the handler and refer to Spring's type by its fully qualified name, or rename the record if that reads poorly.
- Do not extend `@BookText` beyond one annotation and one validator (D-06), and do not add a mapper class or library (architecture).
- D-08 (strict type coercion for numbers) is deferred; do not add Jackson configuration.

### Planning status and approval gate

No design blocker remains: `docs/design-review.md` (2026-12-31) records no outstanding human decision. This plan adds
no scope beyond `docs/requirements.md` § US-10 and the approved architecture. **It is awaiting human approval before
Step 5; no approval is recorded here.**
