package com.example.bookshelf.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.bookshelf.repository.BookRepository;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * Smoke test of the US-106 uniqueness guarantee under concurrent requests: two simultaneous
 * duplicate POSTs must result in exactly one 201 Created and one 400 Bad Request, never two 201s
 * and never a 500.
 *
 * <p>The barrier releases both threads before the request starts, so it does not guarantee that
 * both pass the application-level pre-check before either saves; one request may be rejected by the
 * pre-check instead. The DB-constraint rejection path is proven deterministically by {@link
 * BookConstraintRejectionTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookConcurrencyTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private BookRepository bookRepository;

  @Autowired private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    bookRepository.deleteAll();
  }

  @Test
  void concurrentCreatesForSameBookYieldExactlyOneSuccess() throws Exception {
    String payload =
        objectMapper.writeValueAsString(Map.of("title", "Dune", "author", "Frank Herbert"));
    CyclicBarrier barrier = new CyclicBarrier(2);
    ExecutorService executor = Executors.newFixedThreadPool(2);

    Callable<Integer> task =
        () -> {
          barrier.await();
          MockHttpServletResponse response =
              mockMvc
                  .perform(post("/books").contentType(MediaType.APPLICATION_JSON).content(payload))
                  .andReturn()
                  .getResponse();
          return response.getStatus();
        };

    try {
      Future<Integer> first = executor.submit(task);
      Future<Integer> second = executor.submit(task);

      int firstStatus = first.get(10, TimeUnit.SECONDS);
      int secondStatus = second.get(10, TimeUnit.SECONDS);

      List<Integer> statuses = List.of(firstStatus, secondStatus);
      assertThat(statuses).containsExactlyInAnyOrder(201, 400);
    } finally {
      executor.shutdown();
    }

    mockMvc
        .perform(get("/books"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].title").value("Dune"))
        .andExpect(jsonPath("$[0].author").value("Frank Herbert"));
  }
}
