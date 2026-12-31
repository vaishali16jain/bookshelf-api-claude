package com.example.bookshelf.exception;

import com.example.bookshelf.model.Book;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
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
  // contract as the pre-check path so callers cannot distinguish the two. Any other integrity
  // violation is not a duplicate, so it gets the generic bad-payload message.
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
      DataIntegrityViolationException ex) {
    log.warn("Data integrity violation: {}", ex.getMessage());
    String message =
        isBookUniqueViolation(ex)
            ? new DuplicateBookException().getMessage()
            : new InvalidBookException().getMessage();
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(message));
  }

  // Matches the named constraint, or its columns for databases created before it was named.
  private boolean isBookUniqueViolation(DataIntegrityViolationException ex) {
    String cause = String.valueOf(ex.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
    return cause.contains(Book.UNIQUE_CONSTRAINT_NAME)
        || (cause.contains("normalized_title") && cause.contains("normalized_author"));
  }

  // Catches malformed/unreadable JSON so the error contract stays consistent for any bad payload.
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("please check the request payload"));
  }

  // Bean Validation failures on request DTOs: keep the generic message, add per-field detail.
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(new ErrorResponse("please check the request payload", fieldErrors(ex)));
  }

  // Spring does not guarantee the order of field errors, so sort for a stable response.
  List<ErrorResponse.FieldError> fieldErrors(MethodArgumentNotValidException ex) {
    return ex.getBindingResult().getFieldErrors().stream()
        .map(e -> new ErrorResponse.FieldError(e.getField(), e.getDefaultMessage()))
        .sorted(
            Comparator.comparing(ErrorResponse.FieldError::field)
                .thenComparing(ErrorResponse.FieldError::message))
        .toList();
  }
}
