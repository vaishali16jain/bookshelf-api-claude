package com.example.bookshelf.repository;

import com.example.bookshelf.model.Book;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, String> {

  List<Book> findByNormalizedTitleIsNullOrNormalizedAuthorIsNull();

  boolean existsByNormalizedTitleAndNormalizedAuthor(
      String normalizedTitle, String normalizedAuthor);

  List<Book> findByTitleContainingIgnoreCaseAndAuthorContainingIgnoreCase(
      String title, String author);

  List<Book> findByTitleContainingIgnoreCase(String title);

  List<Book> findByAuthorContainingIgnoreCase(String author);
}
