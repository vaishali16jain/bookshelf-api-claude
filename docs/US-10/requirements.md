# Requirements

## US-10 - Introduce request/response DTOs and Bean Validation for Book APIs

### Source

Jira issue SCRUM-10 (child of epic SCRUM-3), "[#P0-02] Introduce request/response DTOs and Bean Validation for Book APIs", read via mcp-atlassian. Priority High, status To Do.

### User story

As an API consumer and maintainer, I want explicit request/response DTOs with Bean Validation on the boundary so that invalid book data is rejected early and the API contract is decoupled from the persistence model.

### Decisions (confirmed by the human)

- Scope: POST /books and PUT /books/{id} accept request DTOs and return BookResponse; GET /books returns BookResponse items; DELETE is unchanged.
- Validation error payload keeps `message` ("please check the request payload") and adds an `errors` array of `{"field", "message"}` objects.
- `title` and `author`: not blank after trimming, maximum 255 characters measured on the trimmed value. Null or missing is treated as blank (400). Trimming stays in the service.

### Functional requirements

- FR-1: Add `spring-boot-starter-validation` to the build; the Maven build and existing tests still pass.
- FR-2: POST /books accepts a `BookCreateRequest` DTO (fields `title`, `author`), not the JPA entity, and returns a `BookResponse` DTO (fields `id`, `title`, `author`) with HTTP 201.
- FR-3: PUT /books/{id} accepts a request DTO (same `title`, `author` rules as create) and returns a `BookResponse`.
- FR-4: GET /books returns a list of `BookResponse` items. The JPA entity is no longer exposed by any Book endpoint response or request body (DELETE has no body).
- FR-5: `title` and `author` are validated on the request DTOs: not blank after trimming (null, missing, empty and whitespace-only all rejected) and at most 255 characters measured on the trimmed value.
- FR-6: An invalid POST or PUT request returns HTTP 400 with a JSON body produced by `GlobalExceptionHandler`:
  `{"message": "please check the request payload", "errors": [{"field": "title", "message": "must not be blank"}]}`. `errors` has one entry per violated field/rule, and the field name matches the JSON property.
- FR-7: Trimming of `title` and `author` stays in the service layer; stored and returned values are the trimmed values.
- FR-8: Automated tests cover valid and invalid requests for POST and PUT (see acceptance criteria).

### Non-functional requirements

- None beyond preserving existing behaviour. No new NFRs for performance, security or persistence.

### Acceptance criteria

- AC-1: `mvn test` passes with `spring-boot-starter-validation` declared in `pom.xml`.
- AC-2: POST /books with `{"title":"Dune","author":"Frank Herbert"}` returns 201 and a body containing `id` (non-null), `title` "Dune", `author` "Frank Herbert", and no other properties.
- AC-3: POST /books with `{"title":"  Dune  ","author":" Frank Herbert "}` returns 201 with `title` "Dune" and `author` "Frank Herbert".
- AC-4: POST /books with `{"author":"A"}` (title missing), `{"title":null,"author":"A"}`, `{"title":"","author":"A"}` and `{"title":"   ","author":"A"}` each return 400, `message` "please check the request payload", and `errors` containing `{"field":"title","message":"must not be blank"}`.
- AC-5: The same four cases for `author` (with a valid title) return 400 with an `errors` entry for field `author`.
- AC-6: POST /books with both title and author blank returns 400 with two `errors` entries, one for `title` and one for `author`.
- AC-7: POST /books with a title of 256 non-space characters returns 400 with an `errors` entry for `title`; a title of exactly 255 characters returns 201. Same for `author`. A title of 255 characters surrounded by spaces returns 201 (length measured on the trimmed value).
- AC-8: PUT /books/{id} with a valid body (`title` and `author` both validated) for an existing book returns 200 and a `BookResponse` containing the stored title (unchanged) and the updated trimmed author; with an invalid body it returns 400 with the same payload shape as AC-4 to AC-7. (Amended at the Step 4 gate, Q-1 Option A: PUT updates only the author; the human approved Option A with "approved".)
- AC-9: GET /books returns 200 with a JSON array whose items contain only `id`, `title`, `author`.
- AC-10: A request body with an extra property (e.g. `"id": 99`) is accepted and the property is ignored; the created book gets a generated id.
- AC-11: Malformed JSON or a wrong-typed value (e.g. `{"title":{}}`, an object or array value for `title`, or invalid JSON syntax) returns 400 with `{"message":"please check the request payload"}` and no `errors` array.
- AC-12: Existing behaviour is preserved: creating a duplicate book returns 400 "record already exist"; a missing id on PUT or DELETE returns 404 "no book present"; the DB unique constraint still applies; DELETE behaves as before; service-level `InvalidBookException` still returns the plain `{"message": ...}` body.
- AC-13: Automated tests exist for the valid and invalid scenarios in AC-2 to AC-11 (controller integration tests; unit tests for the service if the DTO mapping is placed there).

### Assumptions (human to confirm or correct)

- A-1: `BookResponse` contains `id`, `title`, `author` only (no normalized fields).
- A-2: Malformed JSON or wrong types keep the existing plain 400 "please check the request payload" body, with no `errors` array.
- A-3: Unknown JSON properties (e.g. client-supplied `id`) are ignored, not rejected.
- A-4: POST success stays 201; PUT success stays 200.
- A-5: Duplicate (400 "record already exist"), not-found (404 "no book present") and DB unique-constraint behaviour are preserved unchanged.
- A-6: Service-level `InvalidBookException` keeps the plain `{"message": ...}` body (no `errors` array).
- A-7: The 255 limit follows US-106.1.
- A-8: No extra non-functional requirements.

### Out of scope

- Pagination, authentication, API versioning, OpenAPI documentation.
- Schema changes.
- DELETE endpoint changes.
