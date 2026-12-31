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

  @Autowired private jakarta.persistence.EntityManager entityManager;

  @Test
  void backfillNormalizesLegacyRowsAndSkipsCollisions() {
    Book legacy = bookRepository.saveAndFlush(new Book("Dune", "Frank Herbert"));
    Book collides = bookRepository.saveAndFlush(new Book("Other", "Someone"));
    entityManager
        .createNativeQuery(
            "update book set normalized_title = null, normalized_author = null where id in (?1, ?2)")
        .setParameter(1, legacy.getId())
        .setParameter(2, collides.getId())
        .executeUpdate();
    entityManager
        .createNativeQuery("update book set title = 'DUNE', author = 'frank herbert' where id = ?1")
        .setParameter(1, collides.getId())
        .executeUpdate();
    entityManager.clear();

    new com.example.bookshelf.service.LegacyBookBackfill(bookRepository).run(null);
    entityManager.clear();

    long unnormalized = bookRepository.findAll().stream().filter(Book::needsNormalization).count();
    assertThat(unnormalized).isEqualTo(1);
    assertThatThrownBy(() -> bookRepository.saveAndFlush(new Book("dune", "FRANK HERBERT")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
