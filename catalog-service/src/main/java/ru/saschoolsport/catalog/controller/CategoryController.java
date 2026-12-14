package ru.saschoolsport.catalog.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.saschoolsport.catalog.dto.GetCategories;
import ru.saschoolsport.catalog.service.CategoryService;

import java.util.UUID;

@RestController
@RequestMapping("/")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping("/v1/categories")
    public ResponseEntity<GetCategories.Response> getCategories(
            @RequestHeader(value = "X-User-Id") UUID userId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir) {
        var request = new GetCategories.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(GetCategories.Response.from(categoryService.getCategories(request)));
    }

    @GetMapping("/v1/internal/categories")
    public ResponseEntity<GetCategories.Response> getCategoriesInternal(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "sort_by", defaultValue = "name") String sortBy,
            @RequestParam(value = "sort_dir", defaultValue = "asc") String sortDir) {
        var request = new GetCategories.Request(page, size, sortBy, sortDir);
        return ResponseEntity.ok(GetCategories.Response.from(categoryService.getCategories(request)));
    }
}
