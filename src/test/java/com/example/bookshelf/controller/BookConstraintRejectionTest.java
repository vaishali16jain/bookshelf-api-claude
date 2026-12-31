package com.example.bookshelf.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.bookshelf.model.Book;
import com.example.bookshelf.repository.BookRepository;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * Deterministically drives a duplicate through the real HTTP stack and real H2 database so that
 * only the DB-level unique constraint can reject it: the application-level pre-check is stubbed to
 * miss, which is exactly the state a lost race leaves behind. No threads or timing involved.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookConstraintRejectionTest {

  @Autowired private MockMvc mockMvc;

  @MockitoSpyBean private BookRepository bookRepository;

  @Autowired private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    bookRepository.deleteAll();
  }

  @Test
  void duplicateThatSlipsPastPreCheckIsRejectedByDbConstraintWith400() throws Exception {
    bookRepository.saveAndFlush(new Book("Dune", "Frank Herbert"));
    doReturn(false)
        .when(bookRepository)
        .existsByTitleIgnoreCaseAndAuthorIgnoreCase(anyString(), anyString());

    mockMvc
        .perform(
            post("/books")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "DUNE", "author", "frank herbert"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("record already exist"));

    mockMvc
        .perform(get("/books"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("Dune"));
  }
}
