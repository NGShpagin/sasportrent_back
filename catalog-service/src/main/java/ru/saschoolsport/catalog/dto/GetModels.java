package ru.saschoolsport.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;
import ru.saschoolsport.web.Pagination;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class GetModels {

    private GetModels() {
    }

    public record Request(
            int page,
            int size,
            String sortBy,
            String sortDir,
            List<UUID> categoryIds,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Boolean available,
            UUID pickupPointId) {
    }

    @Schema(name = "GetModelsResponse")
    @Builder
    public record Response(
            List<ModelDto> data,
            Pagination pagination) {

        public static Response from(Page<Model> page) {
            return from(page, null, Map.of());
        }

        public static Response from(Page<Model> page, Map<UUID, Boolean> availabilityAtPoint) {
            return from(page, availabilityAtPoint, Map.of());
        }

        public static Response from(
                Page<Model> page,
                Map<UUID, Boolean> availabilityAtPoint,
                Map<UUID, String> imageLinks) {
            Map<UUID, String> links = imageLinks == null ? Map.of() : imageLinks;
            return Response.builder()
                    .data(page.getContent().stream()
                            .map(model -> ModelDto.fromEntity(model, availabilityAtPoint, links))
                            .toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        private record ModelDto(
                UUID id,
                String name,
                String brand,
                CategoryDto category,
                BigDecimal pricePerHour,
                Boolean isAvailable,
                String imageLink) {

            private static ModelDto fromEntity(
                    Model model,
                    Map<UUID, Boolean> availabilityAtPoint,
                    Map<UUID, String> imageLinks) {
                Boolean isAvailable = availabilityAtPoint == null
                        ? model.getIsAvailable()
                        : Boolean.TRUE.equals(availabilityAtPoint.get(model.getId()));
                return ModelDto.builder()
                        .id(model.getId())
                        .name(model.getName())
                        .brand(model.getBrand())
                        .category(CategoryDto.fromEntity(model.getCategory()))
                        .pricePerHour(model.getPricePerHour())
                        .isAvailable(isAvailable)
                        .imageLink(imageLinks.get(model.getId()))
                        .build();
            }
        }

        @Builder
        private record CategoryDto(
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
