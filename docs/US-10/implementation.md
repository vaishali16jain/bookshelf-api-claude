# Implementation

## US-10 (SCRUM-10): Request/response DTOs and Bean Validation for Book APIs

Implemented tasks T-1 to T-14 of `docs/US-10/impl-plan.md` (Option A for Q-1: PUT validates `title` and `author` and updates only the author). Nothing is committed or staged.

### Changes

| Task      | Change                                                                                                                                                                                                                                                                                                                                    | Files                                                                         |
| --------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| T-1       | Added `spring-boot-starter-validation` (version managed by the Boot parent).                                                                                                                                                                                                                                                              | `pom.xml`                                                                     |
| T-2       | `@BookText` (`MAX_LENGTH = 255`) and `BookTextValidator`: uses `trim()`; null/empty gives "must not be blank", over 255 gives "must be at most 255 characters"; default violation disabled (D-3, D-4).                                                                                                                                    | `dto/BookText.java`, `dto/BookTextValidator.java`                             |
| T-3       | `BookService` uses `BookText.MAX_LENGTH`; `clean()` and `InvalidBookException` unchanged.                                                                                                                                                                                                                                                 | `service/BookService.java`                                                    |
| T-4       | `BookCreateRequest` and `BookUpdateRequest` records (`title`, `author`, each `@BookText`). Unknown properties are ignored by Spring Boot's Jackson default.                                                                                                                                                                               | `dto/`                                                                        |
| T-5       | `BookResponse(id, title, author)` with `from(Book)` (D-10).                                                                                                                                                                                                                                                                               | `dto/BookResponse.java`                                                       |
| T-6       | `ErrorResponse` gains `errors` (`FieldError(field, message)`), omitted when null; one-arg constructor kept (D-9).                                                                                                                                                                                                                         | `exception/ErrorResponse.java`                                                |
| T-7       | `MethodArgumentNotValidException` handler: 400, message "please check the request payload", `errors[]` sorted by field then message (D-6).                                                                                                                                                                                                | `exception/GlobalExceptionHandler.java`                                       |
| T-8, T-9  | POST binds `@Valid BookCreateRequest` and returns 201 `BookResponse`; GET maps to `BookResponse`; PUT binds `@Valid BookUpdateRequest`, calls `updateAuthor`, returns `BookResponse`. Validation runs before the id lookup (D-7). DELETE unchanged.                                                                                       | `controller/BookController.java`                                              |
| T-10      | New unit tests: `BookTextValidatorTest`, `BookResponseTest`; `GlobalExceptionHandlerTest` additions (ordering, no `errors` on existing bodies).                                                                                                                                                                                           | `src/test/.../dto/`, `exception/GlobalExceptionHandlerTest.java`              |
| T-11/T-12 | `BookControllerTest`: AC-2 to AC-7, AC-9 to AC-12, D-2 (number title coerced), D-7, D-9 and PUT cases including "title not changed".                                                                                                                                                                                                      | `controller/BookControllerTest.java`                                          |
| T-13      | Regression run. Existing PUT tests that sent only `author` were updated to send `title` too (now required), without weakening assertions. The same fix was needed in two REST-assured PUT calls in `BookApiFunctionalTest`. `BookServiceTest`, `BookConstraintRejectionTest`, `BookConcurrencyTest`, `BookRepositoryTest` pass unchanged. | `controller/BookControllerTest.java`, `automation/BookApiFunctionalTest.java` |
| T-14      | AC-8 amended in `docs/US-10/requirements.md` (response holds the stored title and the updated author). `impl-plan.md` approval note updated. `architecture.md` and `design-review.md` needed no change (they already describe Option A).                                                                                                  | `docs/US-10/`                                                                 |

### Behaviour change to note

PUT /books/{id} now requires a valid `title` as well as `author` (a body with only `author` returns 400 with `errors[0].field = "title"`). This follows FR-3 ("same rules as create") and Option A. The UI only uses POST, so it is unaffected (D-5).

### Validation evidence

- `mvn test`: JUnit 5 phase 76 tests, 0 failures; TestNG phase (`BookApiFunctionalTest`, including the Chrome UI test) 7 tests, 0 failures; BUILD SUCCESS.
- `mvn com.diffplug.spotless:spotless-maven-plugin:check`: BUILD SUCCESS.
- The first full run (before the functional test update) failed 2 functional tests because their PUT bodies had no title; fixed as described in T-13.

### Not done

- No dependency audit was run in this step (belongs to Step 6).
- UI does not show `errors[]` (D-5, out of scope).
