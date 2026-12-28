package com.example.bookshelf.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.bookshelf.model.Book;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BookRepositoryTest {

  @Autowired private BookRepository bookRepository;

  @Test
  void savingCaseInsensitiveDuplicateViolatesUniqueConstraint() {
    bookRepository.saveAndFlush(new Book("Dune", "Frank Herbert"));

    Book duplicate = new Book("dune", "FRANK HERBERT");

    assertThatThrownBy(() -> bookRepository.saveAndFlush(duplicate))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void savingDistinctBooksSucceeds() {
    Book first = bookRepository.saveAndFlush(new Book("Dune", "Frank Herbert"));
    Book second = bookRepository.saveAndFlush(new Book("1984", "George Orwell"));

    assertThat(first.getId()).isNotNull();
    assertThat(second.getId()).isNotNull();
    assertThat(bookRepository.findAll()).hasSize(2);
  }
}
