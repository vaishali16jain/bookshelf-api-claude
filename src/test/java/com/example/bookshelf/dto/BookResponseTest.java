package com.example.bookshelf.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.bookshelf.model.Book;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class BookResponseTest {

  @Test
  void hasExactlyIdTitleAuthor() {
    assertThat(
            Arrays.stream(BookResponse.class.getRecordComponents()).map(RecordComponent::getName))
        .containsExactly("id", "title", "author");
  }

  @Test
  void fromCopiesBookFields() {
    BookResponse response = BookResponse.from(new Book("Dune", "Frank Herbert"));
    assertThat(response.title()).isEqualTo("Dune");
    assertThat(response.author()).isEqualTo("Frank Herbert");
    assertThat(response.id()).isNull();
  }
}
