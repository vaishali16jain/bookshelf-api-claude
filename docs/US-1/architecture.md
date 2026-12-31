# Architecture — US-1

## US-1 — Add and view books

- Framework: Spring Boot with `spring-boot-starter-web`
- Persistence: Spring Data JPA with an embedded file-based H2 database
- Storage location: `./data/bookshelf`
- Endpoints: `GET /books`, `POST /books`
- Components:
  - `BookController` — handles HTTP request/response for both endpoints.
  - `BookRepository` (`JpaRepository<Book, String>`) — persistence, declared
    inline in the controller file.
  - `Book` — JPA entity (`id`, `title`, `author`).

