# Architecture

## US-101 — Add and view books

- Framework: Spring Boot with `spring-boot-starter-web`
- Persistence: Spring Data JPA with an embedded file-based H2 database
- Storage location: `./data/bookshelf`
- Endpoints: `GET /books`, `POST /books`
- Components:
  - `BookController` — handles HTTP request/response for both endpoints.
  - `BookRepository` (`JpaRepository<Book, String>`) — persistence, declared
    inline in the controller file.
  - `Book` — JPA entity (`id`, `title`, `author`).

## US-102 — Filter, update, and delete books

Requirements source: `docs/requirements.md` § US-102.

### Why the existing structure needs to change

`BookController` currently talks to `BookRepository` directly and has no
validation or error-handling layer. US-102 adds business rules (required
fields, 255-char max, duplicate detection, not-found handling) that don't
belong in the HTTP layer — they need to be testable in isolation and reused
across `POST`, `PUT`, and `DELETE`. This calls for a service layer and a
centralized exception handler; it does not warrant a new microservice, a
new datastore, or a messaging layer.

### US-102 design details

- **`BookController`** (existing, extended)

  - Adds `PUT /books/{id}`, `DELETE /books/{id}`.
  - Adds optional `title`/`author` query params on the existing `GET /books`.
  - Delegates all validation and persistence decisions to `BookService`;
    contains no business logic itself.
  - `PUT /books/{id}` accepts a `Book` body but only reads its `author`
    field — any `title` present in the body is ignored, since title is not
    editable via this endpoint (design review #1).

- **`BookService`** (new)
  - `create(title, author)` — validates required fields and max length
    (255) via `validateField`, checks for a case-insensitive duplicate on
    `title` + `author`, then saves.
  - `findAll(titleFilter, authorFilter)` — builds the filtered query.
    A blank/empty `titleFilter` or `authorFilter` is treated the same as
    an absent one (no filter applied for that field), so `?title=` never
    matches on an empty string (design review #4).
  - `updateAuthor(id, author)` — validates the new `author` via
    `validateField` before resolving the existing book or throwing not-found,
    then updates and saves. Ignores any `title` on the incoming body. If both
    author validation and ID lookup fail, validation takes precedence and the
    response is `400 Bad Request` with `"please check the request payload"`
    (approved design decision; see `docs/design-review.md`).
  - `delete(id)` — loads the existing book or throws not-found, then
    deletes.
  - `validateField(value)` (private helper) — the single shared
    check for "required, max 255 chars", used by both `create` and
    `updateAuthor` so the two paths can't drift (design review #5).
  - This is the single place validation/duplicate/not-found rules live, so
    each rule can be unit-tested without HTTP.

- **`BookRepository`** (existing interface, extended; moved to its own
  file out of `BookController.java`)
  - Adds derived query methods:
    `existsByTitleIgnoreCaseAndAuthorIgnoreCase`,
    `findByTitleContainingIgnoreCaseAndAuthorContainingIgnoreCase`,
    `findByTitleContainingIgnoreCase`,
    `findByAuthorContainingIgnoreCase`.

- **`BookNotFoundException`, `InvalidBookException`, `DuplicateBookException`**
  (new, unchecked exceptions) — raised by `BookService`, carry the exact
  message text required by `docs/requirements.md`
  (`"no book present"`, `"please check the request payload"`,
  `"record already exist"`).

- **`GlobalExceptionHandler`** (new, `@RestControllerAdvice`)
  - Maps `BookNotFoundException` → `404`, `InvalidBookException` → `400`,
    `DuplicateBookException` → `400`.
  - Maps Spring's `HttpMessageNotReadableException` → `400` with
    `"please check the request payload"`, preserving the same contract for
    malformed or unreadable JSON that cannot reach `BookService` validation.
  - Returns a small JSON body, e.g. `{"message": "no book present"}`, via a
    new `ErrorResponse` record — keeps error shape consistent across all
    endpoints instead of each controller method building its own response.
  - `message` is the one documented response key for errors (design
    review #6); there is no separate `error` field.

### US-102 operational flow

- **Create**: validate the required fields and lengths, check for a
  case-insensitive title-and-author duplicate, then save. The exception
  handler maps invalid and duplicate outcomes to their specified `400`
  responses.
- **Filter**: pass optional title and author parameters to the service, which
  selects a repository query; return matching books as a JSON array, including
  `[]` when none match.
- **Update**: validate the requested author before resolving the book by ID,
  update only the author, then save. Invalid-payload and not-found outcomes use
  their specified responses. If both conditions apply, author validation
  takes precedence and returns `400 Bad Request` with
  `"please check the request payload"` (approved design decision).
- **Delete**: resolve the book by ID, delete it, and return `204`; a missing
  book uses the specified not-found response.

No changes to the storage technology, endpoint base path, or deployment
model are needed for US-102.

### Design review

See `docs/design-review.md` (2026-09-22) for the full list of risks
considered. `Book` continues to be used directly as the request/response
body (no separate DTO) and the check-then-save duplicate check is not
atomic — both accepted as reasonable for this single-user prototype.

Requirements source: `docs/requirements.md` § US-102.

### US-102 Step 2 traceability notes

- **`BookController`** — retain the existing `GET /books` and `POST /books`
  routes; accept optional title and author filters on GET and add
  `PUT /books/{id}` and `DELETE /books/{id}`. Keep HTTP binding and response
  handling here, delegating business rules to `BookService`.
- **`BookService`** — own case-insensitive partial filtering, create-field
  validation, duplicate detection, author update, and not-found decisions.
  Validate `title` and `author` as required, nonblank values of at most 255
  characters on create; validate the update's author with the same limits.
  Use one shared field-validation rule where practical.
- **`BookRepository`** — preserve the existing persistence boundary and add
  or use query operations for case-insensitive contains matching, combined
  with AND when both filters are supplied, and case-insensitive duplicate
  lookup on title and author. Keep the existing embedded database and
  single-user deployment model.
- **Exception handling** — translate not-found and invalid/duplicate outcomes
  into the specified HTTP statuses and message text. The requirements do
  not prescribe an error JSON object shape; the 2026-09-22 review retains
  `{"message": "..."}` as a design decision.

### Acceptance-criteria flow

- **Filter**: `GET /books` binds optional query parameters, delegates to the
  service, and returns the matching books as JSON. No parameters returns all
  books; supplied title/author filters use case-insensitive partial matching,
  and both filters are combined with AND. No matches returns `200` and `[]`.
- **Update**: `PUT /books/{id}` passes the identifier and requested author to
  the service. The service validates the author and resolves the book, updates
  only its author, and returns the updated book with `200`; absent identifiers
  map to `404` with `"no book present"`. If both the ID and author are
  invalid, author validation takes precedence and returns `400 Bad Request`
  with `"please check the request payload"` (approved design decision).
- **Delete**: `DELETE /books/{id}` asks the service to find and delete the
  book; success returns `204`, and an absent identifier maps to `404` with
  `"no book present"`.
- **Create validation extension**: existing `POST /books` validation rejects
  missing, blank, or over-255-character title/author values with `400` and
  `"please check the request payload"`; a case-insensitive title-and-author
  duplicate returns `400` and `"record already exist"`.

### Step 3 review status

The 2026-09-22 review already recorded decisions for the items below. They
remain design choices, not additional requirements, and are retained for this
proposal: ignore any `title` in a PUT body; treat blank filters as absent; use
`{"message": "..."}` for error responses; and map malformed/unreadable JSON
to the invalid-payload response. See `docs/design-review.md` for the dated
decision history.

The combined PUT error case is resolved by an approved design decision: when
the ID is nonexistent and the author is invalid, author validation occurs
before ID lookup, so the response is `400 Bad Request` with
`"please check the request payload"`. This precedence is a design decision,
not an addition to `docs/requirements.md`; see `docs/design-review.md`.

### Testability and risks

Keep matching, validation, duplicate checks, and update/delete decisions in
`BookService` so they can be tested independently of HTTP. Controller-level
tests should verify route statuses, JSON results, required error messages,
and retained design decisions, including that the combined PUT error case
returns `400 Bad Request` with `"please check the request payload"`.
Repository tests or focused service tests should cover case-insensitive
partial matching and AND combination. No persistence or deployment change is
required.

## US-106 — Enforce unique book constraint at DB level to prevent duplicates under concurrency

Requirements source: `docs/requirements.md` § US-106 (Jira: SCRUM-6).

### Recommendation

Add a DB-level, case-insensitive uniqueness guarantee for (`title`, `author`)
as a composite `@UniqueConstraint` on the `book` table, backed by two
normalized shadow columns (`normalized_title`, `normalized_author`) that
`Book` maintains via JPA lifecycle callbacks. Extend `GlobalExceptionHandler`
with one new handler for `DataIntegrityViolationException` that returns the
exact same `400` / `"record already exist"` contract as the existing
`DuplicateBookException` handler. `BookController` and `BookService` keep
their current shape and the existing pre-check is untouched — this satisfies
the US-106 functional requirements with no new component, no new dependency,
and no change to any existing route or response for the success path.

**Why a normalized shadow column instead of DB-side collation:** the schema
is created by Hibernate (`spring.jpa.hibernate.ddl-auto=update`); there is no
Flyway/Liquibase migration tool in this project, and introducing one is out
of scope ("no database engine change or migration-tooling introduction
beyond what is needed to add the constraint"). A case-insensitive unique
index via H2-specific collation (e.g. a `CREATE INDEX ... (LOWER(title),
LOWER(author))` function-based index, or setting the database/column
collation to `CI`) would have to be hand-written as native DDL, is H2-specific
syntax, isn't expressible through a plain `@Table(uniqueConstraints = ...)`
annotation, and silently stops working if the project ever moves off H2.
A plain `@UniqueConstraint` on `title`/`author` directly is not usable either,
because that constraint would be case-sensitive by default — it would let
`"Dune"`/`"Dune"` and `"dune"`/`"DUNE"` coexist, which the acceptance
criteria explicitly forbid.

Two normalized columns, populated by the entity itself, are:

- Portable — ordinary ANSI SQL unique constraint, no vendor-specific
  collation or function-based index.
- Declarative — expressed with the same `@Table`/`@UniqueConstraint`
  mechanism Hibernate already uses to generate schema from `Book`, so
  `ddl-auto=update` creates it with no extra migration step.
- Trivial to test directly against the real constraint (see Testability).

Trade-off accepted: two additional (unexposed) persisted columns per row,
and the normalization logic must stay in exactly one place (the entity's
lifecycle callbacks) so the stored normalized values and the constraint can
never drift apart.

### Component diagram

```mermaid
flowchart TD
    Client[HTTP client] --> Controller[BookController<br/>unchanged]
    Controller --> Service[BookService<br/>unchanged]
    Service -->|existsByTitleIgnoreCase...<br/>pre-check, unchanged| Repo[BookRepository<br/>unchanged interface]
    Service -->|save Book<br/>unchanged call| Repo
    Repo --> DB[(H2 database<br/>book table<br/>CHANGED: adds normalized_title,<br/>normalized_author + unique constraint)]
    Book[Book entity<br/>CHANGED: normalized_title,<br/>normalized_author +<br/>@PrePersist/@PreUpdate] -.maps to.-> DB
    DB -->|DataIntegrityViolationException<br/>on constraint breach| Service
    Service -->|propagates unchanged| Controller
    Controller -->|propagates unchanged| Handler[GlobalExceptionHandler<br/>CHANGED: new handler for<br/>DataIntegrityViolationException]
    Handler --> Client
```

### Key components and responsibilities

| Component                  | Responsibility                                                                                                                                                                         | Status                                                    |
| -------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------- |
| `BookController`           | HTTP binding for `POST /books`; delegates to `BookService`                                                                                                                             | Unchanged                                                 |
| `BookService`              | Calls the existing pre-check, then `save()`; does not catch persistence exceptions itself                                                                                              | Unchanged                                                 |
| `BookRepository`           | `existsByTitleIgnoreCaseAndAuthorIgnoreCase` (fast-path pre-check); `save()` (now subject to the new DB constraint)                                                                    | Unchanged interface; underlying table schema changes      |
| `Book` (entity)            | Adds `normalizedTitle`/`normalizedAuthor` fields, populated by a `@PrePersist`/`@PreUpdate` callback; declares the composite unique constraint                                         | Changed                                                   |
| `GlobalExceptionHandler`   | Adds one `@ExceptionHandler(DataIntegrityViolationException.class)` mapping to `400` / `"record already exist"`, reusing `ErrorResponse` and the `DuplicateBookException` message text | Changed                                                   |
| `DuplicateBookException`   | Still thrown by `BookService` for the pre-check path; its message string is reused (not duplicated) by the new handler                                                                 | Unchanged                                                 |
| H2 database (`book` table) | Enforces the composite unique constraint on `(normalized_title, normalized_author)`                                                                                                    | Changed (new columns + constraint, via `ddl-auto=update`) |

### Technology choices

- No new dependency. `org.springframework.dao.DataIntegrityViolationException`
  is already on the classpath transitively via `spring-boot-starter-data-jpa`
  (Spring's generic, vendor-independent wrapper that Hibernate's
  `ConstraintViolationException` is translated into by Spring's
  `PersistenceExceptionTranslator`).
- Schema change is expressed purely through JPA annotations
  (`@Table(uniqueConstraints = ...)`, `@Column`, `@PrePersist`/`@PreUpdate`)
  and picked up by the existing `spring.jpa.hibernate.ddl-auto=update`
  setting — no Flyway/Liquibase, no manual SQL script, consistent with
  "no migration-tooling introduction" being out of scope.
- H2 remains the only database; no engine or driver change.

### Data flow

```mermaid
sequenceDiagram
    participant C as Client
    participant Ctrl as BookController
    participant Svc as BookService
    participant Repo as BookRepository
    participant DB as H2 (book table)
    participant Hdl as GlobalExceptionHandler

    C->>Ctrl: POST /books {title, author}
    Ctrl->>Svc: create(title, author)
    Svc->>Svc: validateField(title), validateField(author)
    Svc->>Repo: existsByTitleIgnoreCaseAndAuthorIgnoreCase(title, author)
    alt pre-check finds existing duplicate (unchanged US-102 path)
        Repo-->>Svc: true
        Svc->>Hdl: throw DuplicateBookException("record already exist")
        Hdl-->>C: 400 {"message": "record already exist"}
    else pre-check passes (no duplicate seen yet)
        Repo-->>Svc: false
        Svc->>Repo: save(new Book(title, author))
        Repo->>DB: normalize title/author (@PrePersist), INSERT
        alt insert satisfies unique constraint (normal case, or race lost)
            DB-->>Repo: row persisted
            Repo-->>Svc: saved Book
            Svc-->>Ctrl: saved Book
            Ctrl-->>C: 201 Created, book JSON
        else insert violates (normalized_title, normalized_author) unique constraint (race won by another request)
            DB-->>Repo: constraint violation
            Repo-->>Svc: throws DataIntegrityViolationException (unhandled by Svc)
            Svc-->>Ctrl: propagates DataIntegrityViolationException
            Ctrl-->>Hdl: propagates DataIntegrityViolationException
            Hdl-->>C: 400 {"message": "record already exist"}
        end
    end
```

Numbered summary:

1. `BookController.create` delegates to `BookService.create`, unchanged.
2. `BookService.create` still validates fields and runs the existing
   `existsByTitleIgnoreCaseAndAuthorIgnoreCase` pre-check first (fast path,
   unchanged) — a plain duplicate is still rejected here with no DB round
   trip to the insert statement.
3. If the pre-check passes, `BookService.create` calls `bookRepository.save`
   exactly as it does today; `BookService` adds no new try/catch.
4. Before the row is written, `Book`'s `@PrePersist`/`@PreUpdate` callback
   derives `normalizedTitle`/`normalizedAuthor` (lower-cased) from the
   current `title`/`author`.
5. The database evaluates the composite unique constraint on
   `(normalized_title, normalized_author)` at insert time. A genuine
   duplicate that only the pre-check's point-in-time check could miss (the
   concurrent-request race) is rejected here instead.
6. On violation, Hibernate's constraint exception is translated by Spring
   into `DataIntegrityViolationException`, which propagates unhandled
   through `BookService` and `BookController` (no new logic in either) to
   `GlobalExceptionHandler`.
7. The new handler returns the identical `400` / `{"message": "record
already exist"}` response the pre-check path already returns — callers
   cannot tell which path rejected them, per the requirement.

### Routes and models

No route, request, or response shape changes. `POST /books` keeps its
existing contract from US-101/US-102:

| Method | Path     | Request                                 | Success                            | Failure (unchanged from US-102, now reachable via two paths)                                                                                                                     |
| ------ | -------- | --------------------------------------- | ---------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST` | `/books` | `{ "title": string, "author": string }` | `201 Created`, created `Book` JSON | `400 Bad Request`, `{"message": "record already exist"}` (pre-check _or_ DB constraint); `400 Bad Request`, `{"message": "please check the request payload"}` for invalid fields |

`Book` entity (persistence model; **not** exposed to clients — the two new
fields have no getters, so the JSON response shape is unchanged):

- `id: String` (UUID, unchanged)
- `title: String` (unchanged, required, max 255)
- `author: String` (unchanged, required, max 255)
- `normalizedTitle: String` (new, private; `title` lower-cased via
  `Locale.ROOT`, set by `@PrePersist`/`@PreUpdate`; **nullable at the DB
  level** — see Step 3 design review, 2026-12-28, finding #1)
- `normalizedAuthor: String` (new, private; `author` lower-cased via
  `Locale.ROOT`, set by `@PrePersist`/`@PreUpdate`; **nullable at the DB
  level**, same reason)
- Table-level constraint: `UNIQUE (normalized_title, normalized_author)`.
  H2 (like standard ANSI SQL) treats `NULL` as distinct from any other value
  in a unique constraint, so rows with a `NULL` normalized column never
  conflict with each other or with normalized rows — this is what makes the
  nullable column safe (see below).

Normalization is case-folding only (matches the US-102/US-106
case-insensitive requirement exactly); it does not trim whitespace or
otherwise change matching semantics, since no requirement calls for that.

### Testability and risks

- **Why the normalized columns must be nullable (Step 3 design review,
  2026-12-28, finding #1):** the dev/prod datasource is the persistent,
  file-based `./data/bookshelf` H2 database
  (`spring.jpa.hibernate.ddl-auto=update`), not a fresh database per run —
  it already contains rows from exercising US-101/US-102 today. If
  `normalized_title`/`normalized_author`
  were declared `nullable = false`, Hibernate's schema update would emit
  `ALTER TABLE BOOK ADD COLUMN ... NOT NULL` against a non-empty table with
  no default value for the new columns, which fails at startup on any
  database file that already has at least one row (H2, like most SQL
  engines, rejects adding a `NOT NULL` column to existing rows without a
  default). Declaring the columns nullable avoids this: existing rows get
  `NULL` in the two new columns until they are next inserted or updated
  (whichever happens first triggers `@PrePersist`/`@PreUpdate` and populates
  them). Because H2 treats `NULL` as distinct in a unique constraint,
  pre-existing rows with `NULL` normalized columns do not conflict with each
  other or with newly normalized rows, so the constraint still behaves
  correctly for all newly written data — only already-existing legacy rows
  are temporarily outside DB-level enforcement until they're next written,
  which is acceptable because the pre-check already covers the sequential
  case for them, and no path in this codebase creates duplicates any other
  way. (Note: by the same reasoning, test suites are unaffected — they use
  `ddl-auto=create-drop` against a fresh in-memory database, so this failure
  mode cannot reproduce in `mvn test`, only against the real
  `./data/bookshelf` file, which already exists in this workspace today.)
- **Unit-testable in isolation:** `GlobalExceptionHandler`'s new handler is
  a pure function of a `DataIntegrityViolationException` and can be unit
  tested directly (construct the exception, call the handler method, assert
  `400` + `"record already exist"`) without a database.
- **Service-level race simulation without real concurrency:** because
  `BookService.create` does not catch the new exception itself, a
  `BookServiceTest` can mock `BookRepository` to return `false` from the
  pre-check (`existsByTitleIgnoreCaseAndAuthorIgnoreCase`) while `save`
  throws `DataIntegrityViolationException`, deterministically exercising
  the "race slipped past the pre-check" branch without timing-dependent
  threads. This is the key testability property the design must preserve:
  the pre-check and the save are two independent, separately mockable
  repository calls, not one combined operation.
- **Real-constraint integration test:** a `@DataJpaTest` (or the full
  `BookControllerTest` context) can call `bookRepository.save(...)` twice
  directly, with two `Book`s that normalize to the same (title, author),
  bypassing `BookService`'s pre-check entirely, and assert the second
  `save` throws `DataIntegrityViolationException`. This proves the DB
  constraint — not just the mocked unit test — actually exists and fires,
  and is the only reliable way to trigger the true DB-level path (the
  pre-check always catches an in-process sequential duplicate, so the
  constraint can only be observed by going around `BookService` or via real
  concurrency).
- **Concurrency acceptance test:** the US-106 acceptance criteria require a
  genuine two-concurrent-request test (e.g. two threads calling the service
  or the HTTP endpoint simultaneously for the same title/author). This
  remains the only test that validates the end-to-end guarantee (exactly
  one success, one `400`, no duplicate row in `GET /books`); it is
  inherently timing-sensitive, so it should assert on outcomes (exactly one
  `201`, exactly one `400`) rather than call order. **Made more specific by
  Step 3 design review, 2026-12-28, finding #4:** "two threads calling
  simultaneously" is not by itself enough to reliably hit the race window —
  if the two requests happen to be scheduled such that one fully completes
  (including its `save()`) before the other starts, the pre-check alone
  rejects the second one and the DB-constraint path is never actually
  exercised, so the test would pass without ever proving the thing it's
  meant to prove. The test must force both threads past the pre-check
  before either reaches `save()`, e.g. with a `CountDownLatch`/
  `CyclicBarrier` that both threads await immediately after the pre-check
  (or, for an HTTP-level test, two requests submitted via an
  `ExecutorService` with both `Future`s started before either is joined),
  so the save-time race is deterministically forced rather than merely
  hoped for. The default Spring Boot HikariCP pool (10 connections) is
  already large enough for two concurrent connections, so no datasource
  configuration change is needed for the test to issue two real, concurrent
  DB writes.
- **Risk — blanket exception mapping:** the new handler catches _any_
  `DataIntegrityViolationException` application-wide and reports it as
  `"record already exist"`. Today the only unique constraint in the schema
  is the one this story adds, so this is safe. If a future story adds
  another DB-level constraint, this handler would mis-report that
  violation too; flagging this for the design review and for whoever adds
  the next constraint, rather than over-building a constraint-name
  dispatch mechanism now that nothing currently needs.
- **Risk — normalization drift:** the normalized columns are only correct
  if every write path goes through `Book`'s lifecycle callbacks. No code in
  this story writes `title`/`author` via a native query or bulk update, so
  this holds today; a future bulk-update feature would need to recompute
  the normalized columns explicitly, since `@PrePersist`/`@PreUpdate` do
  not fire for bulk/native JPQL updates.
- **Transaction/rollback safety confirmed (Step 3 design review,
  2026-12-28, finding #3):** `BookService` is not (and does not need to be)
  `@Transactional`. `bookRepository.save(...)` is itself a self-contained
  transactional call (Spring Data JPA's `SimpleJpaRepository` methods are
  `@Transactional` by default), so the insert, the constraint check, and any
  rollback all happen inside that single `save()` call. `Book.id` uses
  `@GeneratedValue(strategy = GenerationType.UUID)` (an in-memory generator,
  not a DB identity column), so Hibernate is not forced to flush early to
  obtain the id — but regardless of whether the actual `INSERT` happens
  immediately or at that transaction's commit, both occur inside the same
  `save()` call, so a constraint violation is always thrown synchronously
  out of `save()` and translated to `DataIntegrityViolationException` before
  control returns to `BookService`/`BookController`. There is no wider
  transaction for the violation to taint and no code runs after `save()` on
  the failing path, so there is no `UnexpectedRollbackException` or partial-
  commit risk, and the `GlobalExceptionHandler` addition reliably turns this
  into a `400` instead of a `500`. No design change required.
- No change to deployment model, storage technology, or any existing
  endpoint's success path; `BookController` and `BookService` source stays
  untouched in this story except for the DB write already going through
  `BookRepository.save`.

## US-106.1 amendment (2026-12-31)

- `BookService` trims `title`/`author` (create and PUT) before validation, storage, and the
  duplicate pre-check.
- The unique constraint is named `uk_book_normalized_title_author` (`Book.UNIQUE_CONSTRAINT_NAME`).
  `GlobalExceptionHandler` returns `400 "record already exist"` only for that constraint (or its
  columns, for older databases); other integrity violations return `400 "please check the request
payload"`. Databases created earlier keep their auto-named constraint.
- `LegacyBookBackfill` (an `ApplicationRunner`) fills the normalized columns of pre-US-106 rows at
  startup and logs, without failing, any row that collides once normalized.
- `PUT /books/{id}` still has no duplicate pre-check; a collision with a normalized row is rejected
  by the DB constraint.

## US-10 — Request/response DTOs and Bean Validation for Book APIs

### 1. Recommendation

Introduce DTOs and boundary validation in the controller layer only; leave the service, repository
and `Book` entity unchanged.

- Add `spring-boot-starter-validation` (the only new dependency, per the NFR).
- `BookCreateRequest(title, author)`, `BookUpdateRequest(author)` and `BookResponse(id, title, author)`
  as Java records in a new `com.example.bookshelf.dto` package. `BookResponse.from(Book)` is the single
  entity-to-DTO mapping; no mapper library or mapper class (smallest change).
- Controller takes `@Valid @RequestBody` DTOs, calls the existing `BookService` signatures
  (`create(String, String)`, `updateAuthor(String, String)`), and maps the returned `Book` to
  `BookResponse` (POST, PUT, GET). `DELETE` unchanged.
- `GlobalExceptionHandler` gains a `MethodArgumentNotValidException` handler returning
  `400 {"message":"please check the request payload","errors":[{"field","message"}]}`.
- **Assumption 7 decision (trimmed 255 limit).** `@Size(max = 255)` measures the untrimmed value, so
  it is not used. Instead one small custom constraint, `@BookText` (annotation plus
  `ConstraintValidator<BookText, String>`), is placed on each DTO field. The validator applies
  `String.trim()` (the same call the service uses) and reports one violation: `null`/empty after trim
  gives `"must not be blank"`; length over 255 gives `"must be at most 255 characters"`. Because it is
  a field-level constraint, over-long values yield an `errors` entry with the correct `field`. The
  limit comes from one shared constant, `Book.MAX_TEXT_LENGTH` (`public static final int = 255` on the
  entity, next to `Book.normalize`), which both the validator and `BookService` use; `BookService`'s
  private `MAX_LENGTH` is removed. The entity is the owner because both `dto` and `service` already
  depend on `model`, so no `dto` -> `service` dependency is introduced (US-10 design review finding D-01).
  The `@BookText` annotation declares `@Target({FIELD, PARAMETER, RECORD_COMPONENT})` so that it applies
  to record components and Hibernate Validator reports the component name as `field`. Rejected alternatives:
  `@NotBlank @Size` (wrong semantics for padded values: 255 chars plus spaces would be rejected, and
  contradicts US-106.1), `@AssertTrue` helper methods (wrong `field` names), regex (its `\s` differs
  from `trim()`).
- Service-layer `clean()` stays as defence in depth and as the trimming point (Requirements: trimming
  stays in the service). `InvalidBookException` remains a plain `{"message"}` 400 (assumption 8).
- No new layer, no persistence change, no schema change.

### 2. Component diagram

```mermaid
flowchart LR
  UI[Static UI / API client] -->|JSON| C[BookController<br/>CHANGED: DTOs + @Valid]
  C -.uses.-> D[dto: BookCreateRequest, BookUpdateRequest,<br/>BookResponse, @BookText validator<br/>NEW]
  C --> S[BookService<br/>UNCHANGED]
  S --> R[BookRepository<br/>UNCHANGED]
  R --> DB[(H2 / Book table<br/>UNCHANGED)]
  C -. MethodArgumentNotValidException .-> E[GlobalExceptionHandler<br/>CHANGED: field errors]
  S -. domain exceptions .-> E
  E --> VR[ValidationErrorResponse + FieldError<br/>NEW]
  E --> ER[ErrorResponse<br/>UNCHANGED]
```

### 3. Key components and responsibilities

| Component                                                                              | Responsibility                                                                    | Status    |
| -------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- | --------- |
| `BookCreateRequest`, `BookUpdateRequest`                                               | Inbound contract; `@BookText` on each field; unknown props (incl. `id`) ignored   | New       |
| `BookResponse`                                                                         | Outbound contract `id`, `title`, `author`; `from(Book)` mapping                   | New       |
| `@BookText` + validator                                                                | Non-null, not blank after `trim()`, max 255 on trimmed value; one violation/field | New       |
| `ValidationErrorResponse(message, errors)`, `FieldError(field, message)`               | Body for Bean Validation failures                                                 | New       |
| `BookController`                                                                       | Binds/validates DTOs, delegates, maps `Book` to `BookResponse`                    | Changed   |
| `GlobalExceptionHandler`                                                               | Adds `MethodArgumentNotValidException` to 400 mapping; rest unchanged             | Changed   |
| `pom.xml`                                                                              | Adds `spring-boot-starter-validation`                                             | Changed   |
| `BookService` (logic), `BookRepository`, `Book`, `ErrorResponse`, `LegacyBookBackfill` | As before (service only shares the max-length constant)                           | Unchanged |

`ErrorResponse` is deliberately not extended with a nullable `errors` field: a separate record keeps
the existing `{"message"}` body byte-identical for all other errors without relying on Jackson
null-inclusion settings.

### 4. Technology choices

- Spring Boot / Spring MVC / Jackson as in `pom.xml`; Jakarta Bean Validation via
  `spring-boot-starter-validation` (Hibernate Validator). Only addition, required by the story.
- Java records for DTOs (Java 17, already in use for `ErrorResponse`).
- Storage unchanged (H2 via JPA).

### 5. Data flow

```mermaid
sequenceDiagram
  participant Client
  participant Controller as BookController
  participant Validator as Bean Validation
  participant Service as BookService
  participant Handler as GlobalExceptionHandler
  Client->>Controller: POST /books {title, author}
  Controller->>Validator: @Valid BookCreateRequest
  alt invalid field(s)
    Validator-->>Handler: MethodArgumentNotValidException
    Handler-->>Client: 400 {message, errors[{field,message}]}
  else valid
    Controller->>Service: create(title, author)
    Service-->>Controller: Book (trimmed, saved)
    Controller-->>Client: 201 BookResponse(id,title,author)
  end
```

- `PUT /books/{id}`: same flow with `BookUpdateRequest`; validation runs before the id lookup, so an
  invalid author with an unknown id returns `400` (not `404`); a valid author with an unknown id
  returns `404 "no book present"`. Returns `200 BookResponse`.
- `GET /books`: `bookService.findAll(title, author)` then map each `Book` to `BookResponse`; `200`,
  `[]` when empty.
- Malformed JSON / wrong types: `HttpMessageNotReadableException` before validation, existing handler,
  `400 {"message":"please check the request payload"}` (no `errors`).
- Duplicate, not-found, DB integrity: unchanged handlers.

### 6. Routes and models

| Method | Path          | Request                           | Success              | Errors                                                                    |
| ------ | ------------- | --------------------------------- | -------------------- | ------------------------------------------------------------------------- |
| POST   | `/books`      | `BookCreateRequest{title,author}` | `201 BookResponse`   | `400` validation (with `errors`), malformed JSON, duplicate               |
| PUT    | `/books/{id}` | `BookUpdateRequest{author}`       | `200 BookResponse`   | `400` validation (with `errors`), malformed JSON; `404 "no book present"` |
| GET    | `/books`      | query `title?`, `author?`         | `200 BookResponse[]` | none new                                                                  |
| DELETE | `/books/{id}` | none                              | `204` (unchanged)    | `404` unchanged                                                           |

Models:

- `BookCreateRequest`: `title`, `author`: String, each `@BookText` (non-null, non-blank after trim, trimmed length <= 255).
- `BookUpdateRequest`: `author`: String, `@BookText`.
- `BookResponse`: `id` (String UUID), `title`, `author`. Never `normalizedTitle` / `normalizedAuthor`.
- `ValidationErrorResponse`: `message` (always `"please check the request payload"`), `errors`: list of
  `FieldError{field, message}`, one entry per failing field (the validator emits one violation per field).
  Entries should be ordered deterministically (for example sorted by field name) so tests are stable.
- `Book` entity and DB schema: unchanged.

### 7. Testability and risks

Unit-testable in isolation:

- `@BookText` validator with a plain `jakarta.validation.Validator` (null, empty, spaces, 255, 255 plus
  padding spaces, 256, tabs/newlines).
- `BookResponse.from(Book)` (no normalized fields exposed).
- Handler mapping of `MethodArgumentNotValidException` to `ValidationErrorResponse` (field name and
  message extraction, ordering).
- Controller behaviour through the existing `BookControllerTest` (MockMvc/integration) with updated
  assertions; the Selenium UI test only needs rerunning (UI reads `id`, `title`, `author`).

Risks for design review:

1. Double validation (DTO validator and `BookService.clean()`) is intentional but duplicates the
   rule; mitigated by the shared max-length constant. Review should confirm this is preferred over
   removing the service check.
2. Order of validation vs. lookup on `PUT` (400 before 404) is a behaviour consequence of `@Valid`;
   requirements imply it but do not state it explicitly. Confirm.
3. Jackson record deserialization of a missing field gives `null`, which `@BookText` treats as blank;
   the `pom.xml` pins `jackson-bom`, so the implementation step should verify records bind correctly
   with that version.
4. Existing tests that post `Book`-shaped payloads or assert the old response shape will need
   updating; the `id` ignored-on-input criterion relies on Jackson ignoring unknown properties (Spring
   Boot default), which should be covered by a test.
5. `GET /books` previously serialized the entity; confirm no UI code depends on any other field.
6. New custom constraint is a small abstraction justified solely by assumption 7; it must not grow
   beyond `BookText`.

Resolved in the US-10 design review (2026-12-31, `docs/design-review.md`, items D-01 to D-08): the
constant owner is `Book.MAX_TEXT_LENGTH`; the `MethodArgumentNotValidException` handler must read
`getBindingResult().getFieldErrors()` only and sort by field; the extra-`id`, missing-field and
wrong-type cases need explicit tests; the 400-before-404 order on `PUT` is confirmed and already the
current behaviour (`BookService.updateAuthor` cleans the author before `findById`).
