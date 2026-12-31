package com.example.bookshelf.service;

import com.example.bookshelf.model.Book;
import com.example.bookshelf.repository.BookRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Fills the normalized columns of books written before US-106, so the DB unique constraint covers
 * every row. A row that collides with another once normalized is left as is and logged.
 */
@Component
public class LegacyBookBackfill implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(LegacyBookBackfill.class);

  private final BookRepository bookRepository;

  public LegacyBookBackfill(BookRepository bookRepository) {
    this.bookRepository = bookRepository;
  }

  @Override
  public void run(ApplicationArguments args) {
    for (Book book : bookRepository.findByNormalizedTitleIsNullOrNormalizedAuthorIsNull()) {
      book.backfillNormalized();
      try {
        bookRepository.saveAndFlush(book);
      } catch (DataIntegrityViolationException ex) {
        log.warn("Legacy book {} duplicates another book and was not backfilled", book.getId());
      }
    }
  }
}
