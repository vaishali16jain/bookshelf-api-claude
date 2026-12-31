package com.example.bookshelf.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Locale;

@Entity
@Table(
    uniqueConstraints =
        @UniqueConstraint(
            name = Book.UNIQUE_CONSTRAINT_NAME,
            columnNames = {"normalized_title", "normalized_author"}))
public class Book {
  public static final String UNIQUE_CONSTRAINT_NAME = "uk_book_normalized_title_author";

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private String id;

  private String title;
  private String author;

  @Column(name = "normalized_title", nullable = true)
  private String normalizedTitle;

  @Column(name = "normalized_author", nullable = true)
  private String normalizedAuthor;

  protected Book() {}

  public Book(String title, String author) {
    this.title = title;
    this.author = author;
  }

  public String getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getAuthor() {
    return author;
  }

  public void setAuthor(String author) {
    this.author = author;
  }

  public boolean needsNormalization() {
    return normalizedTitle == null || normalizedAuthor == null;
  }

  public void backfillNormalized() {
    normalize();
  }

  @PrePersist
  @PreUpdate
  private void normalize() {
    normalizedTitle = normalize(title);
    normalizedAuthor = normalize(author);
  }

  // Single normalization shared by the DB constraint columns and the service pre-check.
  public static String normalize(String value) {
    return value == null ? null : value.toLowerCase(Locale.ROOT);
  }
}
