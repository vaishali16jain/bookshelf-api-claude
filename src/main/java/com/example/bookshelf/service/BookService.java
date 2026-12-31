package com.example.bookshelf.service;

import com.example.bookshelf.dto.BookText;
import com.example.bookshelf.exception.BookNotFoundException;
import com.example.bookshelf.exception.DuplicateBookException;
import com.example.bookshelf.exception.InvalidBookException;
import com.example.bookshelf.model.Book;
import com.example.bookshelf.repository.BookRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class BookService {

  private final BookRepository bookRepository;

  public BookService(BookRepository bookRepository) {
    this.bookRepository = bookRepository;
  }

  public Book create(String rawTitle, String rawAuthor) {
    String title = clean(rawTitle);
    String author = clean(rawAuthor);
    if (bookRepository.existsByNormalizedTitleAndNormalizedAuthor(
        Book.normalize(title), Book.normalize(author))) {
      throw new DuplicateBookException();
    }
    return bookRepository.save(new Book(title, author));
  }

  public List<Book> findAll(String titleFilter, String authorFilter) {
    boolean hasTitle = titleFilter != null && !titleFilter.isBlank();
    boolean hasAuthor = authorFilter != null && !authorFilter.isBlank();
    if (hasTitle && hasAuthor) {
      return bookRepository.findByTitleContainingIgnoreCaseAndAuthorContainingIgnoreCase(
          titleFilter, authorFilter);
    }
    if (hasTitle) {
      return bookRepository.findByTitleContainingIgnoreCase(titleFilter);
    }
    if (hasAuthor) {
      return bookRepository.findByAuthorContainingIgnoreCase(authorFilter);
    }
    return bookRepository.findAll();
  }

  public Book updateAuthor(String id, String rawAuthor) {
    String author = clean(rawAuthor);
    Book book = bookRepository.findById(id).orElseThrow(BookNotFoundException::new);
    book.setAuthor(author);
    return bookRepository.save(book);
  }

  public void delete(String id) {
    Book book = bookRepository.findById(id).orElseThrow(BookNotFoundException::new);
    bookRepository.delete(book);
  }

  // Trims surrounding whitespace, then validates, so "Dune" and "Dune " are the same book.
  private String clean(String value) {
    String trimmed = value == null ? null : value.trim();
    if (trimmed == null || trimmed.isEmpty() || trimmed.length() > BookText.MAX_LENGTH) {
      throw new InvalidBookException();
    }
    return trimmed;
  }
}
