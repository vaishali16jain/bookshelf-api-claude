package com.example.bookshelf.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(BookNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(BookNotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
  }

  @ExceptionHandler(InvalidBookException.class)
  public ResponseEntity<ErrorResponse> handleInvalid(InvalidBookException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(ex.getMessage()));
  }

  @ExceptionHandler(DuplicateBookException.class)
  public ResponseEntity<ErrorResponse> handleDuplicate(DuplicateBookException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(ex.getMessage()));
  }

  // A duplicate (title, author) that slips past the application-level pre-check due to a
  // concurrent race is rejected by the DB-level unique constraint instead; map it to the same
  // contract as the pre-check path so callers cannot distinguish the two.
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
      DataIntegrityViolationException ex) {
    // Any integrity violation is reported as a duplicate, so log the real cause to keep a
    // non-duplicate violation (e.g. a future constraint) diagnosable.
    log.warn("Data integrity violation mapped to duplicate response: {}", ex.getMessage());
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse(new DuplicateBookException().getMessage()));
  }

  // Catches malformed/unreadable JSON so the error contract stays consistent for any bad payload.
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("please check the request payload"));
  }
}
