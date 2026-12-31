package com.example.bookshelf.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class BookTextValidator implements ConstraintValidator<BookText, String> {

  static final String BLANK_MESSAGE = "must not be blank";
  static final String TOO_LONG_MESSAGE = "must be at most " + BookText.MAX_LENGTH + " characters";

  // Uses trim(), the same as BookService.clean(), so both layers agree on what is blank.
  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    String trimmed = value == null ? "" : value.trim();
    if (trimmed.isEmpty()) {
      return reject(context, BLANK_MESSAGE);
    }
    if (trimmed.length() > BookText.MAX_LENGTH) {
      return reject(context, TOO_LONG_MESSAGE);
    }
    return true;
  }

  private boolean reject(ConstraintValidatorContext context, String message) {
    context.disableDefaultConstraintViolation();
    context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
    return false;
  }
}
