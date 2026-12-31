package com.example.bookshelf.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.bookshelf.repository.BookRepository;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class BookControllerTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private BookRepository bookRepository;

  @Autowired private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    bookRepository.deleteAll();
  }

  @Test
  void createBookReturns201() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Dune", "author", "Frank Herbert"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Dune"))
        .andExpect(jsonPath("$.author").value("Frank Herbert"));
  }

  @Test
  void createDuplicateBookReturns400() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));

    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "dune", "author", "frank herbert"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("record already exist"));
  }

  @Test
  void createInvalidBookReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "", "author", "Frank Herbert"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createBookWithBlankAuthorReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("title", "Dune", "author", " "))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createBookWithMissingTitleReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("author", "Frank Herbert"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createBookWithMissingAuthorReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("title", "Dune"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createBookWithOversizedTitleReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "a".repeat(256), "author", "Frank Herbert"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createBookWithOversizedAuthorReturns400() throws Exception {
    mockMvc
        .perform(
            post("/books")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Dune", "author", "a".repeat(256)))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void createWithMalformedJsonReturns400() throws Exception {
    mockMvc
        .perform(post("/books").contentType("application/json").content("{ not valid json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void getAllBooksWithNoFilterReturnsEverything() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "1984", "author", "George Orwell"))));

    mockMvc
        .perform(get("/books"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
  }

  @Test
  void filterBooksByTitleOnly() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "1984", "author", "George Orwell"))));

    mockMvc
        .perform(get("/books").param("title", "dun"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("Dune"));
  }

  @Test
  void filterBooksByTitleAndAuthorUsesAndCondition() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune Messiah", "author", "Brian Herbert"))));

    mockMvc
        .perform(get("/books").param("title", "dune").param("author", "frank"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("Dune"))
        .andExpect(jsonPath("$[0].author").value("Frank Herbert"));
  }

  @Test
  void emptyFiltersAreTreatedAsAbsent() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "1984", "author", "George Orwell"))));

    mockMvc
        .perform(get("/books").param("title", "").param("author", " "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
  }

  @Test
  void filterBooksByAuthorOnly() throws Exception {
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "Dune", "author", "Frank Herbert"))));
    mockMvc.perform(
        post("/books")
            .contentType("application/json")
            .content(
                objectMapper.writeValueAsString(
                    Map.of("title", "1984", "author", "George Orwell"))));

    mockMvc
        .perform(get("/books").param("author", "orwell"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].author").value("George Orwell"));
  }

  @Test
  void filterBooksWithNoMatchReturnsEmptyArray() throws Exception {
    mockMvc
        .perform(get("/books").param("title", "nonexistent"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  void updateBookAuthorReturns200() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc
        .perform(
            put("/books/{id}", id)
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Dune", "author", "New Author"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.author").value("New Author"))
        .andExpect(jsonPath("$.title").value("Dune"));
  }

  @Test
  void updateBookDoesNotChangeTitle() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc
        .perform(
            put("/books/{id}", id)
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Renamed", "author", "New Author"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Dune"))
        .andExpect(jsonPath("$.author").value("New Author"));
  }

  @Test
  void updateBookWithBlankAuthorReturns400() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc
        .perform(
            put("/books/{id}", id)
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("title", "Dune", "author", ""))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void updateNonexistentBookWithBlankAuthorReturns400() throws Exception {
    mockMvc
        .perform(
            put("/books/{id}", "missing-id")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("title", "Dune", "author", " "))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void updateBookWithOversizedAuthorReturns400() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc
        .perform(
            put("/books/{id}", id)
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Dune", "author", "a".repeat(256)))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void updateBookWithMissingAuthorReturns400() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc
        .perform(
            put("/books/{id}", id)
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("title", "Dune"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("please check the request payload"));
  }

  @Test
  void updateMissingBookReturns404() throws Exception {
    mockMvc
        .perform(
            put("/books/{id}", "missing-id")
                .contentType("application/json")
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "Dune", "author", "New Author"))))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("no book present"));
  }

  @Test
  void deleteBookReturns204() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/books")
                    .contentType("application/json")
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("title", "Dune", "author", "Frank Herbert"))))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).get("id").asText();

    mockMvc.perform(delete("/books/{id}", id)).andExpect(status().isNoContent());
  }

  @Test
  void deleteMissingBookReturns404() throws Exception {
    mockMvc
        .perform(delete("/books/{id}", "missing-id"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("no book present"));
  }

  // ---- US-10: DTOs and Bean Validation ----

  private ResultActions postJson(String json) throws Exception {
    return mockMvc.perform(post("/books").contentType("application/json").content(json));
  }

  private ResultActions putJson(String id, String json) throws Exception {
    return mockMvc.perform(put("/books/{id}", id).contentType("application/json").content(json));
  }

  private String createBookId() throws Exception {
    String body =
        postJson("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).get("id").asText();
  }

  private static String fieldError(String field, String message) {
    return "{\"field\":\"" + field + "\",\"message\":\"" + message + "\"}";
  }

  @Test
  void createReturnsOnlyIdTitleAuthor() throws Exception {
    String body =
        postJson("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNotEmpty())
            .andExpect(jsonPath("$.title").value("Dune"))
            .andExpect(jsonPath("$.author").value("Frank Herbert"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    org.assertj.core.api.Assertions.assertThat(objectMapper.readTree(body).propertyNames())
        .containsExactlyInAnyOrder("id", "title", "author");
  }

  @Test
  void createTrimsTitleAndAuthor() throws Exception {
    postJson("{\"title\":\"  Dune  \",\"author\":\" Frank Herbert \"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("Dune"))
        .andExpect(jsonPath("$.author").value("Frank Herbert"));
  }

  @Test
  void createWithBlankTitleVariantsReturnsFieldError() throws Exception {
    for (String json :
        new String[] {
          "{\"author\":\"A\"}",
          "{\"title\":null,\"author\":\"A\"}",
          "{\"title\":\"\",\"author\":\"A\"}",
          "{\"title\":\"   \",\"author\":\"A\"}"
        }) {
      postJson(json)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("please check the request payload"))
          .andExpect(jsonPath("$.errors.length()").value(1))
          .andExpect(jsonPath("$.errors[0].field").value("title"))
          .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
    }
  }

  @Test
  void createWithBlankAuthorVariantsReturnsFieldError() throws Exception {
    for (String json :
        new String[] {
          "{\"title\":\"T\"}",
          "{\"title\":\"T\",\"author\":null}",
          "{\"title\":\"T\",\"author\":\"\"}",
          "{\"title\":\"T\",\"author\":\"   \"}"
        }) {
      postJson(json)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errors.length()").value(1))
          .andExpect(jsonPath("$.errors[0].field").value("author"))
          .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
    }
  }

  @Test
  void createWithBothBlankReturnsTwoOrderedErrors() throws Exception {
    postJson("{\"title\":\"\",\"author\":\" \"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(2))
        .andExpect(jsonPath("$.errors[0].field").value("author"))
        .andExpect(jsonPath("$.errors[1].field").value("title"));
  }

  @Test
  void createLengthBoundariesAreMeasuredOnTrimmedValue() throws Exception {
    postJson("{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"A\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("title"))
        .andExpect(jsonPath("$.errors[0].message").value("must be at most 255 characters"));
    postJson("{\"title\":\"T\",\"author\":\"" + "a".repeat(256) + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("author"));
    postJson("{\"title\":\"" + "a".repeat(255) + "\",\"author\":\"A\"}")
        .andExpect(status().isCreated());
    postJson("{\"title\":\"T\",\"author\":\"" + "b".repeat(255) + "\"}")
        .andExpect(status().isCreated());
    postJson("{\"title\":\"  " + "c".repeat(255) + "  \",\"author\":\" A2 \"}")
        .andExpect(status().isCreated());
  }

  @Test
  void createWithControlCharacterOnlyTitleReturnsFieldError() throws Exception {
    postJson("{\"title\":\"\\u0001\",\"author\":\"A\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("title"))
        .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
  }

  @Test
  void createIgnoresClientSuppliedId() throws Exception {
    postJson("{\"id\":\"99\",\"title\":\"Dune\",\"author\":\"A\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(Matchers.not("99")));
  }

  @Test
  void createWithWrongTypedOrMalformedBodyReturnsPlain400() throws Exception {
    for (String json :
        new String[] {
          "{\"title\":{},\"author\":\"A\"}",
          "{\"title\":[\"x\"],\"author\":\"A\"}",
          "{ not json",
          ""
        }) {
      postJson(json)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value("please check the request payload"))
          .andExpect(jsonPath("$.errors").doesNotExist());
    }
  }

  @Test
  void createWithNumberTitleIsCoercedToString() throws Exception {
    postJson("{\"title\":123,\"author\":\"A\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.title").value("123"));
  }

  @Test
  void duplicateAndNotFoundBodiesHaveNoErrorsKey() throws Exception {
    createBookId();
    postJson("{\"title\":\"dune\",\"author\":\"frank herbert\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("record already exist"))
        .andExpect(jsonPath("$.errors").doesNotExist());
    mockMvc
        .perform(delete("/books/{id}", "missing-id"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errors").doesNotExist());
  }

  @Test
  void getAllReturnsOnlyIdTitleAuthor() throws Exception {
    createBookId();
    String body =
        mockMvc
            .perform(get("/books"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    org.assertj.core.api.Assertions.assertThat(objectMapper.readTree(body).get(0).propertyNames())
        .containsExactlyInAnyOrder("id", "title", "author");
  }

  @Test
  void putValidReturnsTrimmedAuthorAndStoredTitle() throws Exception {
    String id = createBookId();
    String body =
        putJson(id, "{\"title\":\"  Other  \",\"author\":\"  New Author \"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.title").value("Dune"))
            .andExpect(jsonPath("$.author").value("New Author"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    org.assertj.core.api.Assertions.assertThat(objectMapper.readTree(body).propertyNames())
        .containsExactlyInAnyOrder("id", "title", "author");
  }

  @Test
  void putInvalidBodiesReturnFieldErrors() throws Exception {
    String id = createBookId();
    putJson(id, "{\"author\":\"A\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("title"))
        .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
    putJson(id, "{\"title\":\"T\",\"author\":\"" + "a".repeat(256) + "\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("author"))
        .andExpect(jsonPath("$.errors[0].message").value("must be at most 255 characters"));
    putJson(id, "{\"title\":\" \",\"author\":\"\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.length()").value(2));
    putJson(id, "{ bad")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors").doesNotExist());
  }

  @Test
  void putInvalidBodyWithUnknownIdReturns400BeforeLookup() throws Exception {
    putJson("missing-id", "{\"title\":\"\",\"author\":\"A\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("title"));
  }

  @Test
  void putValidBodyWithUnknownIdReturns404() throws Exception {
    putJson("missing-id", "{\"title\":\"T\",\"author\":\"A\"}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("no book present"))
        .andExpect(jsonPath("$.errors").doesNotExist());
  }
}
