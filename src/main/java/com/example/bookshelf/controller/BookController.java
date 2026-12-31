package com.example.bookshelf.controller;

import com.example.bookshelf.dto.BookCreateRequest;
import com.example.bookshelf.dto.BookResponse;
import com.example.bookshelf.dto.BookUpdateRequest;
import com.example.bookshelf.service.BookService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

  private final BookService bookService;

  public BookController(BookService bookService) {
    this.bookService = bookService;
  }

  @GetMapping
  public List<BookResponse> getAllBooks(
      @RequestParam(required = false) String title, @RequestParam(required = false) String author) {
    return bookService.findAll(title, author).stream().map(BookResponse::from).toList();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public BookResponse addBook(@Valid @RequestBody BookCreateRequest request) {
    return BookResponse.from(bookService.create(request.title(), request.author()));
  }

  @PutMapping("/{id}")
  public BookResponse updateBook(
      @PathVariable String id, @Valid @RequestBody BookUpdateRequest request) {
    // Title is validated but not changed: PUT updates only the author (Q-1 Option A).
    return BookResponse.from(bookService.updateAuthor(id, request.author()));
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteBook(@PathVariable String id) {
    bookService.delete(id);
  }
}
