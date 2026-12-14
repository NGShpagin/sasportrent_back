package ru.saschoolsport.web;

import org.springframework.data.domain.Page;

public record Pagination(int page, int size, long totalElements, int totalPages) {

    public static Pagination from(Page<?> page) {
        return new Pagination(page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
