# Architecture — US-6

## US-6 — Enforce unique book constraint at DB level to prevent duplicates under concurrency

Requirements source: `docs/requirements.md` § US-6 (Jira: SCRUM-6).

### Recommendation

Add a DB-level, case-insensitive uniqueness guarantee for (`title`, `author`)
as a composite `@UniqueConstraint` on the `book` table, backed by two
normalized shadow columns (`normalized_title`, `normalized_author`) that
`Book` maintains via JPA lifecycle callbacks. Extend `GlobalExceptionHandler`
with one new handler for `DataIntegrityViolationException` that returns the
exact same `400` / `"record already exist"` contract as the existing
`DuplicateBookException` handler. `BookController` and `BookService` keep
their current shape and the existing pre-check is untouched — this satisfies
the US-6 functional requirements with no new component, no new dependency,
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
    alt pre-check finds existing duplicate (unchanged US-2 path)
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
existing contract from US-1/US-2:

| Method | Path     | Request                                 | Success                            | Failure (unchanged from US-2, now reachable via two paths)                                                                                                                     |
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

Normalization is case-folding only (matches the US-2/US-6
case-insensitive requirement exactly); it does not trim whitespace or
otherwise change matching semantics, since no requirement calls for that.

### Testability and risks

- **Why the normalized columns must be nullable (Step 3 design review,
  2026-12-28, finding #1):** the dev/prod datasource is the persistent,
  file-based `./data/bookshelf` H2 database
  (`spring.jpa.hibernate.ddl-auto=update`), not a fresh database per run —
  it already contains rows from exercising US-1/US-2 today. If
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
- **Concurrency acceptance test:** the US-6 acceptance criteria require a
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

## US-6.1 amendment (2026-12-31)

- `BookService` trims `title`/`author` (create and PUT) before validation, storage, and the
  duplicate pre-check.
- The unique constraint is named `uk_book_normalized_title_author` (`Book.UNIQUE_CONSTRAINT_NAME`).
  `GlobalExceptionHandler` returns `400 "record already exist"` only for that constraint (or its
  columns, for older databases); other integrity violations return `400 "please check the request
payload"`. Databases created earlier keep their auto-named constraint.
- `LegacyBookBackfill` (an `ApplicationRunner`) fills the normalized columns of pre-US-6 rows at
  startup and logs, without failing, any row that collides once normalized.
- `PUT /books/{id}` still has no duplicate pre-check; a collision with a normalized row is rejected
  by the DB constraint.

