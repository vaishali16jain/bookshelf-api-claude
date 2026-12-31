# Code Review

## 2026-09-22 - SCRUM-2 / US-102 Re-review

Status: **Complete - ready for Step 7**

Reviewed the approved Step 5 rework against `docs/requirements.md`, the
architecture, design review, implementation plan, implementation report, and
the current working-tree diff. The rework changes tests and documentation only;
no production code or dependencies were changed.

### Findings

No blocking findings remain.

The prior medium-severity test-coverage finding is **resolved**.
`BookControllerTest` now exercises syntactically valid POST JSON missing
`title`, POST JSON missing `author`, and PUT JSON missing `author`. Each test
asserts `400 Bad Request` and the exact
`"please check the request payload"` message, so the omitted-field HTTP
contract is directly protected rather than inferred from blank-field tests.

One non-blocking clarity note remains: the three added test methods use deeper
indentation than neighboring methods. This does not affect behavior or make the
review fail, but normalizing the formatting in a future cleanup would improve
consistency.

### Checklist

| Review area       | Verdict  | Evidence                                                                                                                                                                                                                                                                                                                                                                         |
| ----------------- | -------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Correctness       | **Pass** | The implementation matches US-102: filtering is partial and case-insensitive, combined filters use AND, no matches return `[]`, PUT changes only author, DELETE returns 204, and create validation and duplicate handling use the required statuses and messages. No production behavior changed during rework.                                                                  |
| Security          | **Pass** | No secrets are exposed. Input is validated before writes, and Spring Data derived queries parameterize filter and duplicate values. Entity-as-request-model exposure remains the explicitly accepted design-review item #2.                                                                                                                                                      |
| Error Handling    | **Pass** | Domain exceptions map to the required 400/404 responses, unreadable JSON maps to the approved 400 body, empty repositories return `[]`, and missing update/delete IDs are handled. The new tests confirm omitted fields reach the same approved invalid-payload response.                                                                                                        |
| Test Coverage     | **Pass** | Happy paths, all filter combinations, empty/no-match behavior, duplicate creation, blank/oversized/malformed payloads, not-found paths, ignored PUT title, and all three required omitted-field cases are covered. Focused review execution passed 20 controller tests with 0 failures, errors, or skips. Step 5 also records a full-suite pass of 35 JUnit plus 7 TestNG tests. |
| Code Clarity      | **Pass** | Production methods remain small, linear, and named by behavior. The new test names clearly state each missing-field contract; their inconsistent indentation is non-blocking.                                                                                                                                                                                                    |
| DRY Principle     | **Pass** | Required/max-length validation remains centralized in `BookService.validateField`; the rework introduces no duplicated production logic.                                                                                                                                                                                                                                         |
| Dependency Safety | **Pass** | The rework introduces no dependency changes. No specific vulnerable dependency was established by this review; automated vulnerability scanning and a supported Spring Boot patch upgrade remain prudent non-blocking maintenance.                                                                                                                                               |

### Step 7 Input

Step 6 is complete and may proceed to Step 7 after the workflow's normal human
approval. Verification should retain the three omitted-field controller cases
and confirm the reported full-suite result. The accepted DTO-coupling and
single-user duplicate-check limitations remain out of scope as documented in
`docs/design-review.md`.

### Outcome

The prior finding is closed, every checklist area passes, and no blocking
finding remains. This review did not perform Step 7 or modify production code.

## 2026-10-08 - SCRUM-2 / US-102 plan refresh

### Finding

**LOW-1 - Run attribution in implementation evidence is ambiguous.** The
2026-09-22 section of `docs/implementation.md` says "this run" added update
max-length, combined AND, empty-filter, and omitted-field coverage. The
2026-10-08 `docs/impl-plan.md` says those service tests already existed and
only the combined invalid-author/nonexistent-ID controller test was new in
that refresh. These can describe separate runs, but the wording is unclear.
Counts also differ by date: earlier 15 service / 20 controller, 35 JUnit + 7
TestNG; 2026-10-08 16 service / 24 controller, 40 JUnit + 7 TestNG. The
working diff reformats production Java files; "No production code was changed"
should say "No production behavior was changed."

**Risk/recommendation:** Verification may misattribute coverage or reuse
historical totals. Label claims by date and describe Java edits as
formatting-only. No behavioral gap was established.

### Evidence

Reviewed requirements, architecture, design review, plan, implementation
report, actual diff, relevant production/tests, and POM. `pom.xml` is unchanged.
The regression clears storage, sends blank author to
`PUT /books/missing-id`, and asserts 400 plus the required message; valid
author/missing-ID expects 404. `updateAuthor` validates author before lookup,
so the test truly covers approved precedence. I ran it: 1 passed, 0
failures/errors/skips. Broad 2026-10-08 totals are report evidence, not rerun
here; the focused run replaced the controller Surefire report with one-test
results.

### Checklist

| Area              | Verdict                      | Evidence                                                                                                               |
| ----------------- | ---------------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| Correctness       | **PASS**                     | US-102 service rules and response contracts match; precedence test passed.                                             |
| Security          | **PASS**                     | Inputs validated; no secrets exposed. Entity/API coupling and check-then-save duplicate detection are accepted risks.  |
| Error handling    | **PASS**                     | Required 400/404 messages, unreadable-body, empty-result, and missing-ID behavior are handled.                         |
| Test coverage     | **PASS**                     | Create, filter, update/delete, malformed input, and combined PUT cases exist; only the precedence test was rerun here. |
| Clarity           | **PASS**                     | Business rules are in service; production diff is formatting/import-only with no behavior change found.                |
| DRY               | **PASS**                     | Create/update share `validateField`.                                                                                   |
| Dependency safety | **NEEDS HUMAN CONFIRMATION** | No dependency changed; no vulnerability/advisory scan ran.                                                             |

### Step 7 inputs

- Run the planned service, controller, functional, and full Maven suites; save
  output to confirm reported totals.
- Retain combined PUT 400/message and valid-author/missing-ID 404 assertions.
- Scan resolved Maven dependencies and report advisories; clarify LOW-1 claims.
  Step 7 was not invoked.

### Outcome

No production correctness/security defect found. LOW-1 remains; dependency
status needs confirmation. All checklist areas have explicit verdicts.

## 2026-10-08 - Approved dependency remediation re-review

### Finding

**LOW-2 - The retained controller Surefire report does not substantiate the
reported 24-test pass.** The current
`target/surefire-reports/com.example.bookshelf.controller.BookControllerTest.txt`
and matching XML report both record 0 tests, while the approved remediation
notes and user-provided post-hook result report 24 passing tests. The source
contains 24 controller test methods (23 at HEAD plus the combined
invalid-author/missing-ID regression), and the expected US-102 assertions are
present, but the durable execution artifact conflicts with the stated run.

**Classification/risk:** LOW; verification evidence only. This does not
identify a code or assertion defect. Reconcile the report with the actual
post-hook command output, and ensure a focused controller run records all 24
tests in the later verification evidence. This review did not rerun tests or
invoke Step 7.

### Review scope and evidence

Reviewed the approved US-102 requirements, architecture, design review,
implementation plan and notes, current POM diff, full current test sources and
diff, generated resolved dependency graph, effective dependency versions,
and complete saved OSV batch response. No requirements, routes, models,
production sources, or US-102 behavior changed by the remediation; dependency
versions and test compatibility changed as described below.

The POM moves the parent from Spring Boot 3.3.0 to 4.0.8 and retains Java 17.
It imports Jackson 3.1.7 and Jackson 2.21.7 BOMs, adds Boot 4's
`spring-boot-starter-webmvc-test` and the BOM-managed JUnit Platform launcher,
and aligns both explicit Surefire providers with the parent plugin version
3.5.6. The resolved graph confirms Jackson 3 core/databind 3.1.7, Jackson 2
core/databind 2.21.7 (annotations 2.21), and JUnit Platform components and
launcher 6.0.3. Surefire and TestNG discovery are reported passing in the
implementation evidence; no provider/JUnit version mismatch was found.

RestAssured changed from 5.5.0 to 6.0.0 alongside its resolved Groovy 5.0.8
runtime. This is test-scoped and addresses the documented Groovy 5 request-path
failure; the implementation records the functional and full suites passing.
The test-source compatibility edits switch the controller test to Jackson 3's
`tools.jackson.databind.ObjectMapper` and Boot 4's MVC test annotation. The
service suite remains 16 methods and the functional suite 7; the controller
suite adds only the approved precedence regression, for 24 methods total.
Current test sources still assert US-102's required validation/error
contracts, partial and combined filters, empty results, author-only update,
ignored PUT title, missing-ID behavior, delete status, and malformed JSON.
No removed acceptance assertion was found.

### OSV audit verification

Independently parsed `target/osv-after-remediation-fresh.json` and reconciled
its result coordinates against every unique node in
`target/dependency-tree-after-remediation.json`. The graph has 176 unique
coordinates (75 production and 101 test); the OSV response has 176 unique
entries, with zero graph coordinates missing, zero extra entries, zero
non-empty vulnerability results, and embedded totals of 0 matching
coordinates / 0 advisory records / 0 unique advisory IDs. The artifact names
OSV.dev `querybatch` as its source and records query time
`2026-10-08T06:23:25.2304040Z`. Therefore dependency safety passes for this
resolved project graph and audited scopes. Maven build-plugin dependencies,
alternate profiles, and platform-specific graphs are outside that artifact's
stated scope.

### Checklist

| Area              | Verdict                | Evidence                                                                                                                                                                                                                                                                                                 |
| ----------------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Correctness       | **PASS**               | Boot 4 changes preserve Java 17 and approved routes/contracts; current service, controller, and functional sources retain US-102 behavior and assertions. No production behavior change was reported or found.                                                                                           |
| Security          | **PASS**               | No secrets or authentication behavior were introduced; validation remains covered and no security/API behavior regression was identified. Authentication remains intentionally out of scope for the approved single-user prototype.                                                                      |
| Error handling    | **PASS**               | Required 400/404/204 statuses and messages, malformed JSON handling, empty results, and invalid-author-before-ID precedence remain asserted in current tests.                                                                                                                                            |
| Test coverage     | **NEEDS CONFIRMATION** | All 16 service, 24 controller, and 7 functional test methods/contracts are present, and implementation notes report 40 JUnit + 7 TestNG passing. However, the retained latest controller Surefire `.txt` and XML both report 0 tests; reconcile execution evidence before relying on the 24-test result. |
| Code clarity      | **PASS**               | Compatibility imports match Boot 4/Jackson 3 APIs. The broad Java diff is formatter/import churn plus one focused controller regression; no behavior-changing test edit was identified.                                                                                                                  |
| DRY principle     | **PASS**               | No production logic was duplicated or changed in this dependency-only remediation.                                                                                                                                                                                                                       |
| Dependency safety | **PASS**               | The complete saved post-remediation OSV response independently reconciles to all 176 unique resolved project coordinates and has zero matches. This verdict is limited to the graph/scopes audited.                                                                                                      |

### Outcome

No production correctness, API, security, or dependency finding blocks the
remediation. Dependency safety is independently verified as **PASS**. The
review remains **NEEDS CONFIRMATION** only for the contradictory retained
controller execution report; Step 7 was not invoked.

## 2026-12-28 - SCRUM-6 / US-106 (Enforce unique book constraint at DB level)

Status: **Complete - ready for Step 7, with one non-blocking dependency finding to carry forward**

Reviewed the Step 5 implementation (commit `9ab4c0c3`) against
`docs/requirements.md` § US-106, `docs/architecture.md` § US-106,
`docs/design-review.md` § "2026-12-28 — SCRUM-6 / US-106", and
`docs/impl-plan.md` § "US-106 tasks" / "Step 5 execution status". Verified
the implementer's own claims in `docs/implementation.md` § "2026-12-28 —
SCRUM-6 / US-106" against the actual source and by independently re-running
the tests, rather than taking the narrative at face value. Diffed the
story's actual commit (`git show 9ab4c0c`) rather than `main...HEAD`, since
`main` is several unrelated commits behind this feature branch (predates the
whole Agentic SDLC scaffold and the US-101/US-102 work), which would
otherwise make an unrelated 61-file diff look like this story's change.

### Scope of this story's actual diff (`git show 9ab4c0c`)

`docs/impl-plan.md`, `docs/implementation.md`, `pom.xml` (+5 lines),
`GlobalExceptionHandler.java` (+11), `Book.java` (+21),
`BookConcurrencyTest.java` (new, 86 lines), `GlobalExceptionHandlerTest.java`
(new, 25 lines), `BookRepositoryTest.java` (new, 38 lines),
`BookServiceTest.java` (+12 lines). `BookController.java` and
`BookService.java` are untouched by this commit, confirmed by `git show
9ab4c0c --stat`, satisfying the "no scope creep" requirement explicitly.

### Independent verification performed

- Ran `mvn -Dtest='BookServiceTest,GlobalExceptionHandlerTest,BookRepositoryTest,BookConcurrencyTest,BookControllerTest' test`: all passed (17/1/2/1/24 tests respectively, 0 failures/errors/skipped), matching `docs/implementation.md`'s reported counts exactly.
- Re-ran `BookConcurrencyTest` six additional times in isolation; the Hibernate log showed the real H2 unique-index violation (`CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE, NORMALIZED_AUTHOR)`) firing on every single run, and every run produced exactly one `201` and one `400` with no `500`. No flakiness observed across 6 runs (implementation.md claimed 3 runs; I added 6 more for a total of 9 observed runs, all consistent).
- Confirmed via `mvn -Dtest=BookRepositoryTest test` Hibernate DDL log that the generated schema is `create table book (... normalized_author varchar(255), normalized_title varchar(255), ... unique (normalized_title, normalized_author))` — no `not null` on either shadow column (only `id` has `not null`, as the primary key) — exactly matching the approved nullable design-review fix.
- Ran `python .claude/skills/code-review-skill/scripts/osv_audit.py` (output below) and traced both flagged coordinates in `mvn dependency:tree` to confirm neither originates from this story's new dependency.
- Confirmed via `mvn dependency:tree` that `spring-boot-starter-data-jpa-test` pulls only thin, same-version (`4.0.8`), test-scoped Spring Boot test-autoconfiguration modules (`spring-boot-starter-jdbc-test`, `spring-boot-jdbc-test`, `spring-boot-data-jpa-test`, `spring-boot-jpa-test`) — no new vulnerable transitive dependency, no version pinned beyond the existing parent BOM.

### Findings

No blocking (high/critical) findings. One pre-existing, non-blocking dependency finding is carried forward (not introduced by this story).

**INFO-1 — `osv_audit.py` currently reports 2 vulnerable coordinates, neither attributable to US-106's dependency change.**

```
Audited 181 resolved coordinates ({'compile': 62, 'test': 106, 'runtime': 13}) against OSV.
Result: 2 vulnerable coordinate(s):
  org.apache.httpcomponents.client5:httpclient5:5.6.3 (test) -> GHSA-72q8-9rgw-5g6j
  org.apache.tomcat.embed:tomcat-embed-core:11.0.26 (compile) -> GHSA-hjgg-fgrg-v37h
```

Traced both in `mvn dependency:tree`:
`org.apache.tomcat.embed:tomcat-embed-core:11.0.26` comes transitively from
`spring-boot-starter-tomcat` → `spring-boot-starter-tomcat-runtime` (the web
starter pulled in since US-101/US-102, version fixed by the
`<tomcat.version>` property set during the earlier Spring Boot 4.0.8
migration, not touched by this commit).
`org.apache.httpcomponents.client5:httpclient5:5.6.3` comes transitively
from `com.github.docker-java:docker-java-transport-httpclient5` (a
Testcontainers/Selenium-era test dependency, also pre-existing, also not
touched by this commit). This story's only `pom.xml` change
(`git show 9ab4c0c -- pom.xml`) is a single test-scope addition of
`org.springframework.boot:spring-boot-starter-data-jpa-test` with no
explicit version (inherits `4.0.8` from the existing parent BOM); its own
transitive dependencies are all same-version Spring Boot test-autoconfiguration
jars with no OSV match.

**Classification: LOW, not a US-106 regression.** The 2026-10-08
remediation in `docs/implementation.md` recorded 0 OSV matches for the same
Spring Boot 4.0.8 graph; these two advisories have evidently been published
or newly indexed by OSV.dev since that date, against dependency _versions_
that were already pinned before this story and that this story did not
change. Per the skill's literal rule ("Exit code 1 ... is a fail"), the
**Dependency Safety** audit itself must be recorded as **fail** for the
resolved graph as it stands today — but the finding is pre-existing
dependency drift unrelated to US-106's own change, which is itself clean.
Recommend a short, separate maintenance task to bump `tomcat.version` and
the `httpclient5`/`docker-java-transport-httpclient5` chain past the
patched versions; this should not block US-106 from proceeding to Step 7,
since the vulnerable coordinates were already present on `main`/the prior
story before this commit and are outside this story's approved scope
(architecture explicitly ruled out new dependencies).

### Area-by-area findings addressing the orchestrator's specific questions

1. **`GlobalExceptionHandler` drift check** — `handleDataIntegrityViolation` returns `ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(new DuplicateBookException().getMessage()))`, which is `400` with body `{"message": "record already exist"}` — byte-for-byte identical status and message to `handleDuplicate`'s `DuplicateBookException` path, because it reuses `DuplicateBookException`'s own message string rather than a second literal. No copy-paste drift found; confirmed by `GlobalExceptionHandlerTest` and by the live `BookConcurrencyTest`/`BookRepositoryTest` runs above.
2. **`pom.xml` dependency safety** — `spring-boot-starter-data-jpa-test` is test-scope, unversioned (BOM-managed, matches the existing `4.0.8` parent), and its own dependency subtree is clean per `mvn dependency:tree` and the OSV audit. See INFO-1 above for the two unrelated pre-existing vulnerable coordinates.
3. **`Book.java` normalization and nullability** — `@PrePersist`/`@PreUpdate` is a single `normalize()` method handling both annotations, so every insert and every update path normalizes consistently (one normalization implementation, not two). Both shadow columns are declared `@Column(nullable = true)` and the generated DDL (verified via live Hibernate log) has no `NOT NULL` on either column — correctly implemented, not accidentally left `NOT NULL`. The `@UniqueConstraint(columnNames = {"normalized_title", "normalized_author"})` is present on `@Table` exactly as designed, and the live H2 log at test time ("Unique index or primary key violation ... CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE ..., NORMALIZED_AUTHOR ...)") proves the constraint is real, not merely declared.
4. **`BookConcurrencyTest` synchronization soundness** — The `CyclicBarrier(2)` is awaited at the start of each worker's `Callable`, immediately before `mockMvc.perform(...)`, with both `Future`s submitted before either is joined. This is the exact "HTTP-level" synchronization variant that `docs/architecture.md` (Testability and risks, concurrency acceptance test) and `docs/impl-plan.md` (task #7, "Blockers and open questions") explicitly accept as sufficient — it does not instrument `BookService` with a latch, which would have required an out-of-scope production change. It is inherently timing-sensitive (as both docs acknowledge), but empirically reliable: across 9 total observed runs (3 by the implementer, 6 independently by this review), the DB-level constraint fired every time with no `500` and no double-`201`. The assertion is precise: `assertThat(statuses).containsExactlyInAnyOrder(201, 400)` (exactly one of each, not "at least one success"), followed by a `GET /books` assertion of exactly one row. This satisfies acceptance criteria "exactly one request succeeds ... the other fails" and "no duplicate rows after a concurrent attempt."
5. **Duplication/gaps** — No duplicated _production_ logic was introduced (normalization lives in exactly one method; the duplicate message lives in exactly one class). Minor, non-blocking test-setup duplication exists between `BookConcurrencyTest` and `BookControllerTest` (`@SpringBootTest` + `@AutoConfigureMockMvc` + autowired `MockMvc`/`ObjectMapper` boilerplate), which is idiomatic Spring test setup rather than business-logic duplication; a shared test base class would be a reasonable future cleanup but is not required. All three required acceptance-criteria test categories are present and distinct: (a) pre-check rejection — `BookServiceTest.createThrowsDuplicateBookExceptionWhenAlreadyExists` (pre-existing from US-102, still passing); (b) DB-constraint violation mapped to 400 — covered twice, deterministically at the repository layer (`BookRepositoryTest.savingCaseInsensitiveDuplicateViolatesUniqueConstraint`) and at the service-mock layer (`BookServiceTest.createPropagatesDataIntegrityViolationWhenRaceSlipsPastPreCheck`), plus end-to-end under real concurrency (`BookConcurrencyTest`); (c) no regression for distinct books — `BookRepositoryTest.savingDistinctBooksSucceeds` (new) plus the pre-existing `BookControllerTest.createBookReturns201`/`getAllBooksWithNoFilterReturnsEverything`, both confirmed still passing with the new schema.
6. **No scope creep** — Confirmed `BookController.java` and `BookService.java` have zero lines changed in `git show 9ab4c0c`. No new route was added. The existing pre-check 400/"record already exist" contract (`BookServiceTest.createThrowsDuplicateBookExceptionWhenAlreadyExists`) is unchanged and still passes.

### Checklist

| Review area       | Result                                                | Evidence                                                                                                                                                                                                                                                                                                                                                                                                                 | Follow-up                                                                                                                                                                                                                                                                   |
| ----------------- | ----------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Correctness       | **Pass**                                              | All US-106 functional requirements traced to specific code and independently re-run tests: pre-check retained and unchanged; DB-level `@UniqueConstraint` on normalized shadow columns enforces case-insensitive uniqueness; `DataIntegrityViolationException` mapped to `400`/`"record already exist"`; unique creates still succeed and persist unchanged.                                                             | None.                                                                                                                                                                                                                                                                       |
| Security          | **Pass**                                              | No secrets introduced or printed. `handleDataIntegrityViolation` does not leak `ex.getMessage()` (the raw SQL/constraint text) to the client — it substitutes the fixed, safe `"record already exist"` message. No new user input surface was added; existing field validation in `BookService` is untouched.                                                                                                            | None.                                                                                                                                                                                                                                                                       |
| Error Handling    | **Pass**                                              | DB-constraint violations resolve to `400`, never `500`, confirmed empirically across 9 concurrency-test runs and the direct `BookRepositoryTest` constraint trigger. No `@Transactional`/rollback hazard (confirmed in design review item #3 and unchanged in this diff). Malformed-JSON and not-found handling from US-102 are untouched and still pass.                                                                | None.                                                                                                                                                                                                                                                                       |
| Test Coverage     | **Pass**                                              | Happy path (distinct books), pre-check duplicate rejection, DB-constraint duplicate rejection (direct and via mock), and genuine-concurrency duplicate rejection are all covered by distinct tests, satisfying all of acceptance criteria (a)-(c) explicitly. No "missing field"/"not found" edge case regressed (all 24 `BookControllerTest`s still pass).                                                              | None required; optional: add an explicit assertion in `BookConcurrencyTest` of the JSON error body for the losing request (currently only the HTTP status is asserted for the loser, not its body shape) — nice-to-have, not a gap against the written acceptance criteria. |
| Code Clarity      | **Pass**                                              | `normalize()`, `handleDataIntegrityViolation`, and all new test method names are self-explanatory and need no inline comments to follow; the explanatory comment on the new handler documents _why_, not _what_, consistent with project style.                                                                                                                                                                          | None.                                                                                                                                                                                                                                                                       |
| DRY Principle     | **Pass**                                              | Normalization logic exists in exactly one method for both insert and update paths; the duplicate-message string is owned by `DuplicateBookException` and reused, not re-literaled. Minor test-setup boilerplate overlap between `BookConcurrencyTest` and `BookControllerTest` is idiomatic Spring test scaffolding, not duplicated business logic.                                                                      | Optional future cleanup: extract a shared `@SpringBootTest`/`@AutoConfigureMockMvc` test base for `BookControllerTest`/`BookConcurrencyTest` if a third such test is ever added.                                                                                            |
| Dependency Safety | **Fail** (pre-existing, not introduced by this story) | `python .claude/skills/code-review-skill/scripts/osv_audit.py` → exit code 1, 2 vulnerable coordinates (see INFO-1 and full output above). Both traced via `mvn dependency:tree` to dependencies that predate this commit (`spring-boot-starter-tomcat`, `docker-java-transport-httpclient5`); this story's own added dependency (`spring-boot-starter-data-jpa-test`) and its transitive subtree have zero OSV matches. | Open a separate maintenance task to bump `tomcat.version` and the Selenium/Testcontainers `httpclient5` chain to patched versions; do not block US-106 Step 7 on it since neither coordinate was touched by this story.                                                     |

### Outcome

No correctness, security, error-handling, or test-coverage defect was found
in the US-106 implementation; all six of the orchestrator's specific
checks (handler drift, pom.xml safety, nullability/constraint wiring,
concurrency-test soundness, duplication/gaps, scope creep) passed
independent verification against the running code, not just the narrative
in `docs/implementation.md`. The one dependency-safety fail is a real,
literal result of the audit script but is pre-existing drift unrelated to
this story's change — it should be tracked and fixed separately, not
treated as a US-106 implementation defect, and should not block Step 7.

**Status: Step 6 complete; ready for Step 7, carrying forward the
pre-existing tomcat-embed-core/httpclient5 OSV finding as a separate
maintenance follow-up.**

## 2026-12-30 - SCRUM-6 / US-106 (rerun) - re-verification, no changes

Status: **Complete - ready for Step 7, same pre-existing dependency finding carried forward, no new issues**

Rerun of Step 6 for the same story on the same branch
(`us-106-unique-book-constraint`), per an explicit human request to re-run
the full SDLC workflow for US-106 from Step 1 forward. Steps 1-5 were all
rerun this pass with no changes: requirements reconfirmed (human-approved),
architecture re-validated, design review re-verified (dated note appended),
implementation plan re-validated (human-approved, dated note appended), and
implementation re-validated with a full test rerun (dated note appended, no
code/test edits made).

This review independently re-inspected the code rather than trusting the
prior review's record or the implementer's rerun narrative, then compared
results.

### Independent re-verification performed

- Re-read `docs/requirements.md` section US-106, `docs/architecture.md`
  section US-106, `docs/design-review.md`'s 2026-12-30 re-verification
  entry, `docs/impl-plan.md`'s 2026-12-30 re-validation entry, and
  `docs/implementation.md`'s 2026-12-30 re-confirmation entry.
- Re-read the actual source directly: `Book.java`,
  `GlobalExceptionHandler.java`, `BookService.java` - byte-for-byte identical
  to what the 2026-12-28 review recorded (same `@PrePersist`/`@PreUpdate`
  `normalize()`, same nullable shadow columns, same composite
  `@UniqueConstraint`, same `handleDataIntegrityViolation` reusing
  `DuplicateBookException`'s message, same unchanged `BookService`/
  `BookController`).
- Confirmed via `git log -1 -- BookService.java BookController.java` that
  both files were last touched by commit `6a35673` (pre-dates US-106
  entirely), i.e. still zero lines changed by this story across every rerun.
- Re-read `BookConcurrencyTest.java` and `BookRepositoryTest.java` in full:
  same `CyclicBarrier(2)`-synchronized two-thread HTTP-level race test with
  the exact `containsExactlyInAnyOrder(201, 400)` assertion plus a
  single-row `GET /books` follow-up; same direct-constraint and
  distinct-books repository tests. No drift from the 2026-12-28 record.
- Re-read `GlobalExceptionHandlerTest.java` and the two relevant
  `BookServiceTest` methods
  (`createThrowsDuplicateBookExceptionWhenAlreadyExists`,
  `createPropagatesDataIntegrityViolationWhenRaceSlipsPastPreCheck`) - both
  present and unchanged, covering the handler unit test and the mocked-race
  propagation case respectively.
- Independently ran
  `mvn -Dtest='BookServiceTest,GlobalExceptionHandlerTest,BookRepositoryTest,BookConcurrencyTest,BookControllerTest' test`:
  17 + 1 + 2 + 1 + 24 = 45 tests, 0 failures/errors/skipped - matches both
  the 2026-12-28 review's own run and the implementer's 2026-12-30 rerun
  counts exactly. The concurrency test's live Hibernate log again showed the
  real H2 unique-index violation (`CONSTRAINT_INDEX_1 ON
PUBLIC.BOOK(NORMALIZED_TITLE, NORMALIZED_AUTHOR)`) firing, with one `201`
  and one `400` and no `500`.
- Confirmed `pom.xml` has not changed since the `9ab4c0c` commit this review
  already audited (`git diff 9ab4c0c..HEAD -- pom.xml` is empty) - no new
  dependency was introduced by this rerun.
- Independently re-ran
  `python .claude/skills/code-review-skill/scripts/osv_audit.py`: exit code
  1, identical result to the 2026-12-28 run -
  `org.apache.httpcomponents.client5:httpclient5:5.6.3` (test) and
  `org.apache.tomcat.embed:tomcat-embed-core:11.0.26` (compile), both still
  traceable to the same pre-existing, pre-US-106 transitive dependencies
  (`spring-boot-starter-tomcat`, `docker-java-transport-httpclient5`) and
  still unrelated to this story's only dependency change
  (`spring-boot-starter-data-jpa-test`, test-scope, unversioned,
  BOM-managed).

### Findings

No new issues or risks found. The 2026-12-28 review's findings and verdicts
all remain accurate; nothing has drifted across five rerun SDLC steps.
The 2026-12-28 checklist table above is retained unchanged as the
still-accurate record; this section is additive confirmation, not a
correction, so no cosmetic edit was made to it.

### Checklist (rerun)

| Review area       | Result                                                | Evidence                                                                                                                                                                                                      | Follow-up                                                                                                                                                                     |
| ----------------- | ----------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Correctness       | **Pass**                                              | Independently re-read source confirms all US-106 functional requirements remain implemented exactly as in the 2026-12-28 review; 45-test rerun passes with 0 failures.                                        | None.                                                                                                                                                                         |
| Security          | **Pass**                                              | `handleDataIntegrityViolation` still substitutes the fixed safe message rather than leaking `ex.getMessage()`; no new input surface; no secrets found in code or docs reviewed.                               | None.                                                                                                                                                                         |
| Error Handling    | **Pass**                                              | DB-constraint violations still resolve to `400`, never `500`, confirmed by the live Hibernate log in this rerun's own test execution.                                                                         | None.                                                                                                                                                                         |
| Test Coverage     | **Pass**                                              | All previously-identified test methods for pre-check, DB-constraint (direct and mocked), and genuine-concurrency duplicate rejection, plus distinct-book success, are present and passing unchanged.          | None required; the optional concurrency-loser-body assertion noted on 2026-12-28 remains a nice-to-have, not a gap.                                                           |
| Code Clarity      | **Pass**                                              | `normalize()`, `handleDataIntegrityViolation`, and test names remain self-explanatory; no new code was added to assess.                                                                                       | None.                                                                                                                                                                         |
| DRY Principle     | **Pass**                                              | Normalization and the duplicate-message string remain each owned by exactly one place; no new duplication introduced since no production code changed.                                                        | Same optional future cleanup from 2026-12-28 (shared test base class) remains open, non-blocking.                                                                             |
| Dependency Safety | **Fail** (pre-existing, not introduced by this story) | `osv_audit.py` rerun returned exit code 1, same 2 vulnerable coordinates as 2026-12-28, confirmed via `mvn dependency:tree` to still be unrelated to this story's unchanged `pom.xml` since commit `9ab4c0c`. | Same recommendation as 2026-12-28: separate maintenance task to bump `tomcat.version` and the `httpclient5`/`docker-java-transport-httpclient5` chain; does not block Step 7. |

### Outcome

No correctness, security, error-handling, test-coverage, clarity, or DRY
defect was found in this rerun. The dependency-safety fail is the same
pre-existing, pre-US-106 drift identified on 2026-12-28, independently
reconfirmed today with an identical audit result - it is not a regression
and not attributable to any change made in this rerun (there were none to
production code, tests, or `pom.xml`).

**Status: Step 6 rerun complete; ready for Step 7, carrying forward the same
pre-existing tomcat-embed-core/httpclient5 OSV finding as a separate
maintenance follow-up (unchanged from 2026-12-28).**


## 2026-12-31 correction (post-merge review)

Earlier entries in this file are dated records and are left as written. Corrections:

- Test counts of "52" were CI-only; see `docs/pr.md` "2026-12-31 correction". Current local run:
  60 tests, 0 failures, with environment Windows 11, JDK 17, Maven 3.9.9, visible Chrome.
- The claim that `BookConcurrencyTest` "forces both requests past the pre-check" is wrong: the
  `CyclicBarrier` is awaited before `mockMvc.perform`. Design-review finding #4 is satisfied by
  `BookConstraintRejectionTest` (pre-check stubbed to miss, real H2 constraint, asserts
  `400 "record already exist"` and one row).
- Dependency Safety is now **Pass** (OSV audit exit 0 after the Tomcat and httpclient5 bumps).
- Going forward, every design-review decision marked Fixed/Accepted must cite the exact code line
  that satisfies it, and every test count must name its environment.
