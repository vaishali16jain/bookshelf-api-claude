package com.example.bookshelf.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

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
}
