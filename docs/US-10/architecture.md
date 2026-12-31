# Architecture

## US-10 - Request/response DTOs and Bean Validation for Book APIs

### Recommendation

Smallest change that meets FR-1 to FR-8, with no new layer and no new component beyond a `dto` package:

- Add `spring-boot-starter-validation` (FR-1).
- Add three DTOs in a new `com.example.bookshelf.dto` package: `BookCreateRequest`, `BookUpdateRequest` (both `title`, `author`) and `BookResponse` (`id`, `title`, `author`) (FR-2, FR-3, FR-4). The controller binds request DTOs with `@Valid @RequestBody` and maps `Book` to `BookResponse` through a static factory `BookResponse.from(Book)`. `BookService` keeps its current signatures (`String` arguments in, `Book` out), so the JPA entity never reaches the web boundary and the service does not depend on web DTOs.
- Validate `title` and `author` with one small custom constraint (see "Validation and trimming" below) so that the "not blank" and "max 255" checks both run on the trimmed value (FR-5).
- Extend `GlobalExceptionHandler` with a `MethodArgumentNotValidException` handler that returns 400 with `message` plus `errors[]` (FR-6). Extend `ErrorResponse` with an optional `errors` list that is omitted from the JSON when null, so every existing error body is unchanged (AC-11, AC-12).
- Trimming stays in `BookService.clean()` (FR-7). It stays as a defensive second check and still throws `InvalidBookException` if it is ever reached with bad input (AC-12).
- `BookRepository`, `Book`, `LegacyBookBackfill` and the DB schema are unchanged. DELETE is unchanged.

#### Validation and trimming

The 255 limit applies to the trimmed value, and over-long values must still produce an `errors[]` entry. Standard `@Size(max = 255)` cannot do this because it measures the raw string. A 255-character title surrounded by spaces would be wrongly rejected (AC-7). Trimming in the DTO setter is ruled out because FR-7 keeps trimming in the service.

Options considered:

1. `@NotBlank` + `@Size(max = 255)` on the raw value. Rejected: fails AC-7 for padded values.
2. `@NotBlank` + a custom `@MaxTrimmedLength(255)`. Works, but `@NotBlank` uses `Character.isWhitespace` while the service uses `String.trim()` (strips chars <= U+0020). The two disagree on some characters, for example U+0001 passes `@NotBlank` but the service trims it to empty, so the request would get the plain `InvalidBookException` body with no `errors[]`.
3. **Chosen:** one custom class-level-free field constraint, `@BookText` (annotation plus `ConstraintValidator<BookText, String>` in the `dto` package), applied to `title` and `author`. The validator computes `value == null ? null : value.trim()` using the same `trim()` semantics as `BookService.clean()`, then reports one of two violations through `ConstraintValidatorContext` (default violation disabled, custom messages built):
   - null or empty after trim: `"must not be blank"`
   - longer than 255 after trim: `"must be at most 255 characters"`

   One constraint gives exactly one error per field, matching "one entry per violated field/rule" because the two rules are mutually exclusive on the same value. The 255 constant is shared, for example `BookText.MAX_LENGTH`, and `BookService.MAX_LENGTH` should reference it so the limit has one definition. Null is treated as blank (invalid), so missing and `null` produce "must not be blank" (AC-4, AC-5).

Rejected alternative: validating the trimmed value inside the service and throwing a new exception carrying field errors. It would move web validation into the service and give two validation mechanisms, so it was not chosen.

### Component diagram

```mermaid
flowchart LR
    UI["Browser UI / API client"] -->|"JSON"| C["BookController (CHANGED: DTOs, @Valid, maps to BookResponse)"]
    C -->|"title, author Strings"| S["BookService (UNCHANGED signatures; clean() kept)"]
    S --> R["BookRepository (UNCHANGED)"]
    R --> DB[("Database (UNCHANGED schema)")]
    C -.uses.-> D["dto: BookCreateRequest, BookUpdateRequest, BookResponse, @BookText + validator (NEW)"]
    C -.on invalid body.-> E["GlobalExceptionHandler (CHANGED: MethodArgumentNotValidException)"]
    S -.throws.-> E
    E --> ER["ErrorResponse (CHANGED: optional errors list)"]
```

### Key components and responsibilities

| Component                                          | Responsibility                                                                                                            | Status                                                              |
| -------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------- |
| `pom.xml`                                          | Declare `spring-boot-starter-validation` (version managed by the Spring Boot parent)                                      | Changed                                                             |
| `dto.BookCreateRequest`                            | Request body for POST: `title`, `author`, both `@BookText`. Unknown properties ignored (Jackson default in Spring Boot)   | New                                                                 |
| `dto.BookUpdateRequest`                            | Request body for PUT: same fields and rules                                                                               | New                                                                 |
| `dto.BookResponse`                                 | Response shape `id`, `title`, `author`; `static from(Book)`                                                               | New                                                                 |
| `dto.BookText` + `BookTextValidator`               | Trim-aware not-blank and max-255 validation with per-rule messages                                                        | New                                                                 |
| `BookController`                                   | Bind and validate DTOs, call service, map result to `BookResponse`; GET maps the list                                     | Changed                                                             |
| `BookService`                                      | Trim, duplicate check, persist; still throws `InvalidBookException` defensively                                           | Unchanged behaviour (may only reference shared max-length constant) |
| `GlobalExceptionHandler`                           | New handler for `MethodArgumentNotValidException` building `errors[]`; other handlers untouched                           | Changed                                                             |
| `ErrorResponse`                                    | `message` plus optional `errors` list of `FieldError(field, message)`; `@JsonInclude(NON_NULL)`; keep one-arg constructor | Changed                                                             |
| `Book`, `BookRepository`, `LegacyBookBackfill`, DB | Persistence model                                                                                                         | Unchanged                                                           |

Component doing more than one job: `GlobalExceptionHandler` already maps both domain and framework exceptions. Adding one more handler is consistent with its role. The `errors[]` building should be a small private method so it can be tested.

### Technology choices

- Spring Boot web, Spring Data JPA and Jackson are already in `pom.xml`. The only addition is `spring-boot-starter-validation` (Jakarta Bean Validation with Hibernate Validator), required by FR-1. No other dependency, no mapping library (a hand-written `from` factory is enough for three fields).
- Storage: no change, no new persistence.

### Data flow

POST /books (PUT is the same, with the id lookup in the service):

```mermaid
sequenceDiagram
    participant Client
    participant Controller as BookController
    participant Validator as @BookText validator
    participant Service as BookService
    participant Repo as BookRepository
    participant Handler as GlobalExceptionHandler

    Client->>Controller: POST /books {title, author}
    Controller->>Controller: Jackson binds BookCreateRequest (unknown props ignored)
    alt malformed JSON or wrong type
        Controller-->>Handler: HttpMessageNotReadableException
        Handler-->>Client: 400 {message}
    end
    Controller->>Validator: @Valid (trim, blank and length checks)
    alt violations
        Validator-->>Handler: MethodArgumentNotValidException
        Handler-->>Client: 400 {message, errors[{field, message}]}
    end
    Controller->>Service: create(title, author)
    Service->>Service: clean() trims
    Service->>Repo: existsByNormalized...
    alt duplicate
        Service-->>Handler: DuplicateBookException
        Handler-->>Client: 400 {message: "record already exist"}
    end
    Service->>Repo: save(new Book)
    Service-->>Controller: Book
    Controller->>Controller: BookResponse.from(book)
    Controller-->>Client: 201 BookResponse
```

For PUT: after validation the controller calls `updateAuthor(id, author)` (Option A: title is validated but not changed; resolved in `impl-plan.md` Q-1 and `implementation.md`). A missing id yields `BookNotFoundException` and 404 "no book present". Validation runs before the id lookup, so an invalid body for a non-existent id returns 400 (as today, where `clean()` ran before `findById`).

Error handler mapping: each `FieldError` becomes `{field: <property name>, message: <violation message>}`. Sort by field then message so the order of `errors[]` is deterministic. Field names equal the JSON property names because the DTO field names are the JSON names.

### Routes and models

| Method | Path                                                | Request             | Success              | Errors                                                                                     |
| ------ | --------------------------------------------------- | ------------------- | -------------------- | ------------------------------------------------------------------------------------------ |
| GET    | `/books` (optional `title`, `author` query filters) | none                | 200 `BookResponse[]` | none new                                                                                   |
| POST   | `/books`                                            | `BookCreateRequest` | 201 `BookResponse`   | 400 validation `{message, errors[]}`; 400 malformed `{message}`; 400 duplicate `{message}` |
| PUT    | `/books/{id}`                                       | `BookUpdateRequest` | 200 `BookResponse`   | 400 as POST; 404 `{message: "no book present"}`                                            |
| DELETE | `/books/{id}`                                       | none                | 204                  | 404 (unchanged)                                                                            |

Models:

- `BookCreateRequest` / `BookUpdateRequest`: `title: String`, `author: String`, each `@BookText` (not blank after trim, at most 255 after trim; null is invalid).
- `BookResponse`: `id: String` (UUID), `title: String`, `author: String`. Nothing else, so the normalized columns never leak (AC-2, AC-9).
- `ErrorResponse`: `message: String`, `errors: List<FieldError>` (omitted when null); `FieldError(field, message)`.
- `Book` entity: unchanged.

### Testability and risks

Testable in isolation:

- `BookTextValidator` with a plain `Validator` or direct call (null, empty, whitespace, 255 and 256 chars, padded 255, control chars such as U+0001).
- `BookResponse.from(Book)` (only three properties; `Book` needs an id, so use reflection or a saved entity).
- The `errors[]` builder in the handler, with a stubbed `BindingResult`.
- `BookService` is unchanged, so its existing unit tests still apply.
- Controller integration tests (`BookControllerTest`) cover AC-2 to AC-12 end to end, including the response containing no other properties.

Risks and open points for design review:

1. **PUT semantics (needs a human decision).** FR-3 and AC-8 give PUT a DTO with `title` and `author` and say it returns "the updated trimmed values". The current service `updateAuthor` updates only the author and ignores the title. Requirements do not say whether PUT should now change the title. If it does, the service needs a new `update(id, title, author)`, a duplicate check that excludes the book itself (otherwise saving the same values returns "record already exist"), and a new unique-constraint path. The architecture here assumes the preserving reading (title validated but not changed, `updateAuthor` kept). This is within AC-12's "existing behaviour is preserved", but it is not confirmed. Raise it at design review.
2. **Trim semantics mismatch.** If the implementation uses `@NotBlank` instead of the custom constraint, characters that `trim()` strips but `isWhitespace` does not will bypass `errors[]` and return the plain body. The custom constraint with `trim()` removes this. Tests should include a U+0001 case.
3. **Errors[] and the defensive service check.** `BookService.clean()` is unreachable through the controller for invalid input but stays for direct callers (`InvalidBookException` plain body, A-6). Do not remove it.
4. **Jackson unknown properties and wrong types.** Spring Boot disables `FAIL_ON_UNKNOWN_PROPERTIES` by default, which gives AC-10. Wrong types such as `{"title":{}}` raise `HttpMessageNotReadableException`, which the existing handler already maps (AC-11). Tests must pin both behaviours, and also a number or boolean for `title`, which Jackson coerces to a string by default and so would be accepted unless coercion is configured. AC-11 names only object, array and bad syntax, so this coercion case is not covered by the requirements. Flag it rather than change it.
5. **Existing tests and UI.** `BookControllerTest`, `BookApiFunctionalTest` and the static UI read `id`, `title`, `author` from responses. Those fields are kept, so the changes should be compatible. The UI should be checked if it reads any error body field.
6. **Docs sync.** The root-level docs have moved to per-story folders, so there is no shared `docs/architecture.md` to update for this story.
