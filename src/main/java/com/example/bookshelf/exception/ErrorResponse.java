package com.example.bookshelf.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

public record ErrorResponse(
    String message, @JsonInclude(JsonInclude.Include.NON_NULL) List<FieldError> errors) {

  public ErrorResponse(String message) {
    this(message, null);
  }

  public record FieldError(String field, String message) {}
}
