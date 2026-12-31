# Changelog

All notable changes to this project are documented in this file.

## [Unreleased] — US-10: Request/response DTOs and Bean Validation for Book APIs

### Added

- `BookCreateRequest`, `BookUpdateRequest` and `BookResponse` DTOs; `POST`/`PUT /books` bodies are validated with Bean Validation (`spring-boot-starter-validation`): `title` and `author` are required, trimmed and at most 255 characters.
- Validation failures return `400` with `{"message": ..., "errors": [{"field", "message"}]}`, sorted by field then message. `errors` is omitted for other errors (duplicate, not found, malformed JSON).
- Tests: `BookResponseTest`, `BookTextValidatorTest`, and extended `BookControllerTest` and `GlobalExceptionHandlerTest`.
- SDLC artifacts in `docs/US-10/`.

### Changed

- All book endpoints now return `BookResponse` (`id`, `title`, `author` only) instead of the `Book` entity; unknown request properties are ignored.
- **Breaking:** `PUT /books/{id}` now requires `title` (400 if missing or blank). Clients that send only `author` will get 400. The title is validated but not changed (Option A; AC-8 amended). Duplicate (400), not-found (404) and DB-constraint behaviour is unchanged.

### Known limitations

- Jackson coerces JSON numbers and booleans to `String` for `title`/`author`.

### Verification

- `mvn -B test` (Windows, JDK 17.0.2, Spring Boot 4.0.8): BUILD SUCCESS, 76 JUnit 5 + 7 TestNG = 83 distinct tests, 0 failures, 0 errors, 0 skipped (Surefire XML total of 90 counts the 7 functional tests twice). `spotless:check` passes. Details in `docs/US-10/verify.md` and `docs/US-10/review.md`.

## [Unreleased] — US-106: Enforce unique book constraint at DB level

### Added

- Database-level unique constraint on the normalized (`title`, `author`)
  pair via new nullable shadow columns (`normalizedTitle`/`normalizedAuthor`)
  on `Book`, populated by a single `normalize()` method on `@PrePersist`/
  `@PreUpdate`, with `@UniqueConstraint(columnNames = {"normalized_title",
"normalized_author"})` on `@Table`. Closes the US-102 check-then-act race
  where two concurrent duplicate `POST /books` requests could both pass the
  application-level pre-check and create two rows.
- `GlobalExceptionHandler` now maps `DataIntegrityViolationException` (a
  duplicate that slips past the pre-check under a race) to the same
  `400 Bad Request` / `{"message": "record already exist"}` contract as the
  existing pre-check rejection; the API never returns `500` for a
  duplicate, whether caught by the pre-check or the DB constraint.
- Test-scope dependency `spring-boot-starter-data-jpa-test` (BOM-managed,
  no explicit version), required for Spring Boot 4.0.8's modularized
  `@DataJpaTest` support used by the new repository test.
- New tests: `BookRepositoryTest` (distinct-book save, real H2
  unique-index-violation duplicate save), `BookConcurrencyTest`
  (`CyclicBarrier`-synchronised concurrent duplicate `POST`s, asserting
  exactly one `201`/one `400` and exactly one surviving row; the barrier
  does not guarantee both requests pass the pre-check, see
  `BookConstraintRejectionTest`), and
  `GlobalExceptionHandlerTest` (`DataIntegrityViolationException` → `400`
  mapping); extended `BookServiceTest` with a mocked race-propagation test.

### Changed

- None to `BookController` or `BookService` — this story is a
  persistence-layer and exception-handling change only; the existing
  `POST /books` success and pre-check-duplicate contracts are unchanged.

### 2026-12-31 review remediation

Driven by `docs/claude-code-config-review.md`.

- **Dependencies:** `tomcat.version` 11.0.26 → 11.0.29 (GHSA-hjgg-fgrg-v37h) and
  `httpclient5.version` 5.6.3 → 5.6.4 (GHSA-72q8-9rgw-5g6j); `osv_audit.py` now
  reports 0 vulnerable coordinates. Removed the unused `dotenv-java` dependency.
- **Tests:** added `BookConstraintRejectionTest`, which stubs the pre-check to miss
  and proves over real HTTP + H2 that the DB constraint alone yields
  `400 "record already exist"` with exactly one row. `BookApiFunctionalTest` UI test
  now disables CSS animations: in a hidden Chrome window (`document.hidden = true`)
  animations never run, the card stayed at `opacity: 0`, and `getText()` returned `""`
  (it failed 3 of 3 local runs before this change).
- **Logging:** `GlobalExceptionHandler` logs the underlying
  `DataIntegrityViolationException` at WARN when mapping it to the duplicate response.
- **Verification:** `mvn test` run twice on Windows / JDK 17: 46 JUnit 5 + 7 TestNG
  = 53 tests, 0 failures, 0 errors, 0 skipped, `BUILD SUCCESS` both times;
  `spotless:check` passes.

### Verification (original US-106 run, 2026-12-28)

- `mvn test` (full suite): 45 JUnit 5 tests + 7 TestNG (Selenium functional)
  tests = 52 total, 0 failures, 0 errors, 0 skipped. (On a Windows machine with a
  background Chrome window the UI test failed; see the remediation above.)
- `BookConcurrencyTest` was run 12 times total across implementation, code
  review, and verification; every run produced exactly one `201` and one
  `400`, a genuine H2 unique-index violation in the Hibernate log, and
  exactly one surviving row on follow-up `GET /books` — no flakiness
  observed.
- No regression found in the pre-existing `BookControllerTest` (24 tests)
  or `BookApiFunctionalTest` (7 tests) suites.
- Two pre-existing OSV advisory matches (`tomcat-embed-core`, `httpclient5`)
  were recorded here at the time; both were fixed on 2026-12-31 (see the
  remediation above). See `docs/review.md` and `docs/verify.md` for the
  original detail.

### 2026-12-30 rerun

- The full SDLC workflow (Steps 1-7) was independently rerun for this same
  story on this same branch per an explicit human request. No production
  code, test code, or `pom.xml` changed as a result. `mvn test` (full
  suite) was re-executed fresh and reproduced the same **52 tests (45 JUnit
  5 + 7 TestNG), 0 failures, 0 errors, 0 skipped**.
  `BookConcurrencyTest` was confirmed non-flaky across 13 total observed
  runs (12 prior plus this rerun's own executions). The same pre-existing
  `tomcat-embed-core`/`httpclient5` OSV finding was independently
  reconfirmed and remains a non-blocking, separate maintenance item. See
  `docs/verify.md` § "2026-12-30 - SCRUM-6 / US-106 (rerun)" and
  `docs/review.md` § "2026-12-30 - SCRUM-6 / US-106 (rerun)" for full
  detail.

## [Unreleased] — US-102: Filter, update, and delete books

### Added

- `GET /books?title=&author=` — filter the bookshelf by title and/or author (case-insensitive, partial match, combinable).
- `PUT /books/{id}` — update a book's `author` (`title` is immutable via this endpoint).
- `DELETE /books/{id}` — remove a book.
- Server-side validation for `POST`/`PUT`: required fields, 255-char max, case-insensitive duplicate detection on `title` + `author`.
- Centralized error handling (`GlobalExceptionHandler`) returning consistent `{"message": "..."}` bodies for `404`/`400` responses, including malformed JSON payloads.
- Unit tests (`BookServiceTest`), integration tests (`BookControllerTest`), and a functional/UI automation suite (`BookApiFunctionalTest`, REST Assured + Selenium + TestNG).

### Changed

- `BookController` now delegates all business logic to the new `BookService`; `BookRepository` moved to its own file and extended with filter/duplicate query methods.
- Updated the dependency baseline to Spring Boot 4.0.8 while retaining Java 17; aligned Jackson, JUnit Platform, and Surefire versions, and updated test compatibility for Boot 4/Jackson 3 and RestAssured 6 with Groovy 5.

### Verification

- Current Step 7 runs passed: 16 service tests, 24 controller tests, 7 functional tests, and the full 40 JUnit + 7 TestNG suite; all reported 0 failures, 0 errors, and 0 skipped.
- Packaged API smoke passed (GET 200, POST 201, GET created record, DELETE 204, cleanup GET 200); compiler release is 17.
- Fresh OSV audit queried all 176 resolved project dependency coordinates (75 production, 101 test) and returned 0 matching coordinates, 0 advisory records, and 0 unique advisory IDs. Maven build plugins, alternate profiles, and platform-specific graphs were outside audit scope.
