package com.example.bookshelf.dto;

public record BookCreateRequest(@BookText String title, @BookText String author) {}
