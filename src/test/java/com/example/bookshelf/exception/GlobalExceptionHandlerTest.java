package com.example.bookshelf.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void namedConstraintViolationMapsToDuplicateMessage() {
    DataIntegrityViolationException ex =
        new DataIntegrityViolationException(
            "could not execute statement",
            new RuntimeException("Unique index violation: UK_BOOK_NORMALIZED_TITLE_AUTHOR"));

    ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolation(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().message()).isEqualTo("record already exist");
  }

  @Test
  void legacyAutoNamedConstraintIsMatchedByColumns() {
    DataIntegrityViolationException ex =
        new DataIntegrityViolationException(
            "could not execute statement",
            new RuntimeException(
                "Unique index violation: CONSTRAINT_INDEX_1 ON PUBLIC.BOOK(NORMALIZED_TITLE,"
                    + " NORMALIZED_AUTHOR)"));

    assertThat(handler.handleDataIntegrityViolation(ex).getBody().message())
        .isEqualTo("record already exist");
  }

  @Test
  void otherIntegrityViolationMapsToGenericBadPayload() {
    DataIntegrityViolationException ex =
        new DataIntegrityViolationException(
            "could not execute statement", new RuntimeException("NULL not allowed for column"));

    ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolation(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().message()).isEqualTo("please check the request payload");
  }

  @Test
  void validationErrorsAreSortedByFieldThenMessage() {
    BindingResult binding = mock(BindingResult.class);
    when(binding.getFieldErrors())
        .thenReturn(
            List.of(
                new FieldError("book", "title", "must not be blank"),
                new FieldError("book", "author", "must not be blank"),
                new FieldError("book", "title", "a message")));
    MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
    when(ex.getBindingResult()).thenReturn(binding);

    ResponseEntity<ErrorResponse> response = handler.handleValidation(ex);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody().message()).isEqualTo("please check the request payload");
    assertThat(response.getBody().errors())
        .containsExactly(
            new ErrorResponse.FieldError("author", "must not be blank"),
            new ErrorResponse.FieldError("title", "a message"),
            new ErrorResponse.FieldError("title", "must not be blank"));
  }

  @Test
  void existingErrorBodiesHaveNoErrorsList() {
    assertThat(new ErrorResponse("x").errors()).isNull();
  }
}
