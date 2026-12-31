# Requirements

## US-101 — Add and view books

As a reader, I want to add a book and view my bookshelf via API, so that I can keep track of what I own.

### Acceptance criteria

- `POST /books` creates a book with `title` and `author`
- `GET /books` returns all books
- Responses use JSON

### Non-functional requirements

- Books must be persisted locally and remain available after an application restart.
- The prototype may use an embedded file-based database; no external database server is required.
- Single-user access is sufficient; authentication is not required at this stage.

## US-102 — Filter, update, and delete books

_JIRA reference: [SCRUM-2](https://epam-testing.atlassian.net/browse/SCRUM-2)_

As a reader, I want to filter my bookshelf, update a book's author, and
remove a book, so that I can keep my bookshelf accurate and find books
easily.

### Acceptance criteria

**Filter books**

- `GET /books` with no query params returns all books, unchanged from US-101.
- `GET /books?title={value}` returns only books whose `title` contains
  `{value}` (case-insensitive, partial match).
- `GET /books?author={value}` returns only books whose `author` contains
  `{value}` (case-insensitive, partial match).
- `GET /books?title={t}&author={a}` combines both filters (AND condition).
- If no books match the filter, respond `200 OK` with an empty JSON array `[]`.

**Update a book**

- `PUT /books/{id}` updates the `author` field of the book identified by
  `{id}` and returns `200 OK` with the updated book.
- `title` is not editable via this endpoint; only `author` may change.
- If `{id}` does not exist, respond `404 Not Found` with message
  `"no book present"`.
- If the request payload is missing/invalid (e.g. `author` blank or exceeds
  255 characters), respond `400 Bad Request` with message
  `"please check the request payload"`.

**Delete a book**

- `DELETE /books/{id}` deletes the book identified by `{id}` and returns
  `204 No Content`.
- If `{id}` does not exist, respond `404 Not Found` with message
  `"no book present"`.

**Create validation (extends US-101 `POST /books`)**

- `title` and `author` are required; max length 255 characters each.
- If `title` or `author` is missing, blank, or exceeds 255 characters,
  respond `400 Bad Request` with message `"please check the request payload"`.
- A duplicate is a book with the same `title` and `author`
  (case-insensitive match on both). Creating a duplicate responds
  `400 Bad Request` with message `"record already exist"`.

### Non-functional requirements

- Same as US-101: books are persisted locally (embedded file-based
  database), single-user access, no authentication required.

## US-106 — Enforce unique book constraint at DB level to prevent duplicates under concurrency

_JIRA reference: [SCRUM-6](https://epam-testing.atlassian.net/browse/SCRUM-6)_

As a maintainer, I want the database to enforce uniqueness for the
(`title`, `author`) combination so that duplicate books cannot be created
even under concurrent requests, and data integrity is guaranteed.

### Preconditions

- Books are stored via Spring Data JPA; H2 is the database in the current
  setup.
- US-102 already added an application-level pre-check
  (`existsByTitleIgnoreCaseAndAuthorIgnoreCase`) before save, which responds
  `400 Bad Request` with message `"record already exist"`. This pre-check is
  not safe under concurrency: two requests can both pass the check before
  either save completes, resulting in two duplicate rows.

### Functional requirements

- The database schema must enforce uniqueness of the (`title`, `author`)
  combination using a normalized, case-insensitive comparison (e.g. both
  values compared in a consistent case), independent of and in addition to
  the existing application-level pre-check. The exact mechanism (unique
  index/constraint definition) is an implementation/architecture decision;
  Jira explicitly leaves this to "implementation."
- The existing application-level pre-check from US-102 is retained as a
  fast-path rejection for the common case; it is not sufficient on its own
  and must not be removed.
- When a save is rejected by the DB-level constraint (i.e. a duplicate slips
  past the pre-check due to a race), the resulting persistence exception
  (`DataIntegrityViolationException` or equivalent) must be caught by
  `GlobalExceptionHandler` and mapped to the same response contract as the
  existing pre-check rejection: `400 Bad Request` with message
  `"record already exist"`. The API contract for duplicates is unchanged
  from US-102; callers cannot distinguish a pre-check rejection from a
  DB-constraint rejection.
- Creating a book with a `title`/`author` combination that is unique
  (after normalization) continues to succeed and persist, with no change to
  the `POST /books` success response from US-101/US-102.

### Acceptance criteria

- `POST /books` with a unique `title`/`author` combination succeeds and
  persists the book (`201 Created`, or current success status), unchanged
  from US-101/US-102.
- `POST /books` with a `title`/`author` combination that duplicates an
  existing book, including case-only differences (e.g. `"Dune"`/`"Dune"`
  vs. `"dune"`/`"DUNE"`), responds `400 Bad Request` with message
  `"record already exist"`, whether the duplicate is caught by the
  pre-check or by the DB constraint.
- Under two concurrent `POST /books` requests for the same (`title`,
  `author`) combination, exactly one request succeeds and persists a book;
  the other fails and results in a `400 Bad Request` response with message
  `"record already exist"` (not a `500` or unhandled error).
- After a concurrent duplicate-creation attempt, `GET /books` shows exactly
  one book for that `title`/`author` combination (no duplicate rows).
- Automated tests cover: (a) duplicate rejection via the existing pre-check,
  (b) a DB-level constraint violation being mapped to `400` with
  `"record already exist"` (e.g. by exercising the constraint directly or
  via concurrent requests), and (c) no regression for creating distinct
  books.
- All existing tests continue to pass; no 500-level response is observed for
  any duplicate-creation path.

### Non-functional requirements

- Data integrity for the (`title`, `author`) uniqueness rule is guaranteed
  by the database itself, not solely by application logic, so it holds
  under concurrent access.
- No change to persistence technology (H2) or to the single-user,
  no-authentication posture established in US-101/US-102.

### Out of scope

- Changing the duplicate error message or HTTP status from the US-102
  contract (`400` / `"record already exist"`).
- Any database engine change or migration-tooling introduction beyond what
  is needed to add the constraint (left to the architecture/implementation
  steps).
- Allowing duplicates to be distinguished by casing (e.g. treating
  `"Dune"` and `"dune"` as different books) — case-insensitive matching is
  required, consistent with US-102.

## US-106.1 (amendment) — Whitespace, legacy rows, PUT duplicates, constraint name

_Decided by the human on 2026-12-31 (review items A-03, A-04, A-08, D-05)._

### Functional requirements

- **Whitespace trimming.** `POST /books` and `PUT /books/{id}` trim leading and trailing
  whitespace from `title` and `author` before validating, storing, and checking for duplicates.
  `"Dune"` and `"Dune "` are the same book. A value that is blank after trimming is rejected as
  before (`400`, `"please check the request payload"`); the 255-character limit applies to the
  trimmed value.
- **Legacy rows.** At application startup, every existing book whose normalized columns are
  `NULL` (written before US-106) is backfilled, so the DB unique constraint covers all rows. If
  two legacy rows collide once normalized, the second is left unnormalized and a warning is
  logged; startup must not fail.
- **PUT duplicates.** `PUT /books/{id}` gets no application-level duplicate pre-check. Behaviour
  is unchanged: if the new (title, author) collides with another normalized row, the DB
  constraint rejects it (`400`, `"record already exist"`). Collisions with an unnormalized row are
  not detected; this is accepted.
- **Constraint name.** The unique constraint is named `uk_book_normalized_title_author`. The
  exception handler maps a `DataIntegrityViolationException` to `400 "record already exist"` only
  when it is this constraint (or, for older databases, the `NORMALIZED_TITLE` /
  `NORMALIZED_AUTHOR` columns). Any other integrity violation returns `400` with
  `"please check the request payload"` and is logged.

### Acceptance criteria

- `POST` with `" Dune "` / `" Frank Herbert "` stores `"Dune"` / `"Frank Herbert"`, and a later
  `POST` of `"Dune"` / `"Frank Herbert"` is rejected as a duplicate.
- `PUT` with a padded author stores the trimmed author.
- A legacy row with `NULL` normalized columns is normalized after startup; a `POST` duplicating it
  is then rejected.
- A non-duplicate integrity violation returns `400 "please check the request payload"`.
- Automated tests cover each of the above.

### Out of scope

- Changing the `PUT` contract beyond the above, a request DTO, or Unicode case-folding changes.
- Migrating existing databases to the new constraint name: a database created before this
  amendment keeps its auto-named constraint.
