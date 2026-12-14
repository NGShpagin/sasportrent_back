package ru.saschoolsport.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.web.Pagination;

import java.util.List;
import java.util.UUID;

public final class GetCategories {

    private GetCategories() {
    }

    public record Request(int page, int size, String sortBy, String sortDir) {
    }

    @Schema(name = "GetCategoriesResponse")
    @Builder
    public record Response(
            List<CategoryDto> data,
            Pagination pagination) {

        public static Response from(Page<Category> page) {
            return Response.builder()
                    .data(page.getContent().stream().map(CategoryDto::fromEntity).toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record CategoryDto(
                UUID id,
                String name) {

            private static CategoryDto fromEntity(Category category) {
                return CategoryDto.builder()
                        .id(category.getId())
                        .name(category.getName())
                        .build();
            }
        }
    }
}
