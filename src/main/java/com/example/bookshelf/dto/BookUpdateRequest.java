package com.example.bookshelf.dto;

public record BookUpdateRequest(@BookText String title, @BookText String author) {}
