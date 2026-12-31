# US-10: Request/response DTOs and Bean Validation for Book APIs

Jira: SCRUM-10. Base: `main`. Head: `chore-claude-gates`.

## Summary

The Book API now uses dedicated request and response DTOs instead of binding and returning the `Book` entity. Incoming `POST`/`PUT` bodies are checked with Bean Validation (required, trimmed, at most 255 characters) and failures return `400` with a deterministic `errors[]` list. Responses expose only `id`, `title` and `author`. The change closes the over-posting and entity-exposure gap while keeping duplicate (400), not-found (404) and DB-constraint behaviour unchanged.

## Changes Made

Production code

- `pom.xml`: add `spring-boot-starter-validation` (AC-1).
- `src/main/java/com/example/bookshelf/dto/BookCreateRequest.java` (new): validated POST body.
- `src/main/java/com/example/bookshelf/dto/BookUpdateRequest.java` (new): validated PUT body.
- `src/main/java/com/example/bookshelf/dto/BookResponse.java` (new): response shape with `id`, `title`, `author` and `BookResponse.from(book)`.
- `src/main/java/com/example/bookshelf/dto/BookText.java` (new): single `MAX_LENGTH` (255) constant.
- `src/main/java/com/example/bookshelf/dto/BookTextValidator.java` (new): trim-then-check validator for title/author.
- `src/main/java/com/example/bookshelf/controller/BookController.java`: use `@Valid` DTOs on POST/PUT and return `BookResponse`; GET maps to `BookResponse`; PUT keeps `updateAuthor` (Option A).
- `src/main/java/com/example/bookshelf/exception/ErrorResponse.java`: optional `errors` list, omitted when null (`@JsonInclude(NON_NULL)`).
- `src/main/java/com/example/bookshelf/exception/GlobalExceptionHandler.java`: map validation failures to 400 with `errors[]` sorted by field then message; malformed JSON keeps the plain 400.
- `src/main/java/com/example/bookshelf/service/BookService.java`: reuse the shared `BookText.MAX_LENGTH` in the service-level safety net.

Tests

- `src/test/java/com/example/bookshelf/controller/BookControllerTest.java`: new/extended integration tests for AC-2 to AC-12.
- `src/test/java/com/example/bookshelf/exception/GlobalExceptionHandlerTest.java`: validation-error mapping tests.
- `src/test/java/com/example/bookshelf/dto/BookResponseTest.java` (new) and `BookTextValidatorTest.java` (new): DTO and validator unit tests.
- `src/test/java/com/example/bookshelf/automation/BookApiFunctionalTest.java`: adjusted for the new request/response contract.

Docs

- `docs/US-10/` (new): requirements, architecture, design-review, impl-plan, implementation, review, verify, pr.
- `CHANGELOG.md`: US-10 entry.

## Test Evidence

Full detail: `docs/US-10/verify.md` (verification) and `docs/US-10/review.md` (code review). Local run on Windows 11, JDK 17.0.2, Spring Boot 4.0.8, visible Chrome 159 (not CI).

| Check            | Command                                                             | Result                                                                                                                                                                                                                     |
| ---------------- | ------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Full suite       | `mvn -B test`                                                       | BUILD SUCCESS. Surefire XML totals 90 tests, 0 failures, 0 errors, 0 skipped. TestNG `TestSuite` (`BookApiFunctionalTest`): "Tests run: 7, Failures: 0, Errors: 0".                                                        |
| Distinct count   | surefire reports                                                    | 76 JUnit 5 + 7 TestNG = 83. The XML total of 90 counts the 7 functional tests twice (class report and `TestSuite.xml`).                                                                                                    |
| Per class        | surefire reports                                                    | BookControllerTest 40, BookServiceTest 21, GlobalExceptionHandlerTest 5, BookTextValidatorTest 3, BookRepositoryTest 3, BookResponseTest 2, BookConcurrencyTest 1, BookConstraintRejectionTest 1, BookApiFunctionalTest 7. |
| Format           | `mvn -B com.diffplug.spotless:spotless-maven-plugin:check`          | BUILD SUCCESS                                                                                                                                                                                                              |
| Hook tests       | `node --test ".claude/hooks/*.test.js" ".claude/scripts/*.test.js"` | tests 82, pass 82, fail 0                                                                                                                                                                                                  |
| Dependency audit | not re-run in Step 7                                                | Step 6 recorded 0 vulnerable coordinates; `pom.xml` change since then: none.                                                                                                                                               |

Verification matrix: AC-1 to AC-13 all pass (see `docs/US-10/verify.md`).

## Known Limitations

- **Breaking change for PUT:** `PUT /books/{id}` now requires `title` (400 if missing or blank). Clients that send only `author` will start receiving 400.
- **Title is validated but not changed (Option A, AC-8 amended):** PUT validates `title` and `author` but updates only the author; the response holds the stored title and the updated author. Option B (PUT updates the title) was not implemented.
- **Type coercion:** Jackson coerces JSON numbers and booleans to `String` for `title`/`author` (for example `"title": 123` becomes `"123"`). Only malformed JSON and non-scalar types give the plain 400.
- `BookCreateRequest` and `BookUpdateRequest` are identical by design (review Finding 3); not merged to keep the two contracts independent.
- Out of scope (requirements.md): pagination, authentication, API versioning, OpenAPI documentation, schema changes, DELETE endpoint changes.
- The functional test opens a visible Chrome window; it was verified locally, not in CI.
- Scope note: the working tree also holds unrelated `.claude/` tooling changes and deleted top-level `docs/*.md`; the commit scope is for the human to decide.

## Reviewer Checklist

- [ ] Correctness: each endpoint behaves per `docs/US-10/requirements.md` (AC-1 to AC-13); POST 201 and PUT 200 shapes are `id`/`title`/`author` only.
- [ ] Correctness: the PUT Option A decision and amended AC-8 are acceptable, and the breaking change is accepted.
- [ ] Security: responses never expose the entity beyond `id`/`title`/`author`; `errors[]` contains no rejected values; no secrets in output.
- [ ] Security: input is validated at the boundary (`@Valid`, trim, 255 cap); unknown properties are ignored.
- [ ] Error handling: 400 with sorted `errors[]` for field failures; plain 400 for malformed JSON; duplicate 400, not found 404 unchanged.
- [ ] Test coverage: happy path plus missing, blank, overlong and not-found cases exist; the `mvn test` evidence above is reproducible.
- [ ] Code clarity: names are self-explanatory; comments explain why only.
- [ ] DRY: `BookText.MAX_LENGTH` is the single limit; the `BookService.clean()` repetition is intentional.
- [ ] Dependency safety: only `spring-boot-starter-validation` (BOM-managed) was added; the OSV audit shows 0 vulnerable coordinates.
- [ ] Scope: the commit contains only US-10 files (or the unrelated `.claude/` changes are intentionally included).
- [ ] I have read `docs/US-10/verify.md` and `docs/US-10/review.md`.

🤖 Generated with [Claude Code](https://claude.com/claude-code)
