package com.example.bookshelf.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** A book title or author: not blank after {@code trim()} and at most {@link #MAX_LENGTH} chars. */
@Documented
@Constraint(validatedBy = BookTextValidator.class)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface BookText {

  int MAX_LENGTH = 255;

  String message() default "invalid book text";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
