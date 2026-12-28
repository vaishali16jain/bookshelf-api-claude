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
    uniqueConstraints = @UniqueConstraint(columnNames = {"normalized_title", "normalized_author"}))
public class Book {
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

  @PrePersist
  @PreUpdate
  private void normalize() {
    normalizedTitle = title == null ? null : title.toLowerCase(Locale.ROOT);
    normalizedAuthor = author == null ? null : author.toLowerCase(Locale.ROOT);
  }
}
