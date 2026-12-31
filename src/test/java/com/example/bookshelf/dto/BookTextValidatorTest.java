package com.example.bookshelf.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookTextValidatorTest {

  private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

  private List<String> messagesFor(String title) {
    return validator.validate(new BookCreateRequest(title, "A")).stream()
        .map(v -> v.getMessage())
        .toList();
  }

  @Test
  void blankValuesAreRejected() {
    for (String value : new String[] {null, "", "   ", "\u0001"}) {
      assertThat(messagesFor(value)).containsExactly("must not be blank");
    }
  }

  @Test
  void lengthIsMeasuredOnTrimmedValue() {
    assertThat(messagesFor("a".repeat(255))).isEmpty();
    assertThat(messagesFor("  " + "a".repeat(255) + "  ")).isEmpty();
    assertThat(messagesFor("a".repeat(256))).containsExactly("must be at most 255 characters");
  }

  @Test
  void violationIsReportedOnTheFieldName() {
    var violations = validator.validate(new BookCreateRequest("", ""));
    assertThat(violations)
        .extracting(v -> v.getPropertyPath().toString())
        .containsExactlyInAnyOrder("title", "author");
  }
}
