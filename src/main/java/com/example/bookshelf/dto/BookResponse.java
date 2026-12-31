package com.example.bookshelf.dto;

import com.example.bookshelf.model.Book;

public record BookResponse(String id, String title, String author) {

  public static BookResponse from(Book book) {
    return new BookResponse(book.getId(), book.getTitle(), book.getAuthor());
  }
}
