package ru.saschoolsport.catalog.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetModelsResponse {

    private List<ModelDto> data;
    private Pagination pagination;

    public static GetModelsResponse from(Page<Model> page) {
        return from(page, null, Map.of());
    }

    public static GetModelsResponse from(Page<Model> page, Map<UUID, Boolean> availabilityAtPoint) {
        return from(page, availabilityAtPoint, Map.of());
    }

    public static GetModelsResponse from(
            Page<Model> page,
            Map<UUID, Boolean> availabilityAtPoint,
            Map<UUID, String> imageLinks) {
        Map<UUID, String> links = imageLinks == null ? Map.of() : imageLinks;
        return GetModelsResponse.builder()
                .data(page.getContent().stream()
                        .map(model -> ModelDto.fromEntity(model, availabilityAtPoint, links))
                        .toList())
                .pagination(Pagination.from(page))
                .build();
    }

    @Getter
    @Builder
    private static class ModelDto {
        private UUID id;
        private String name;
        private String brand;
        private CategoryDto category;
        private BigDecimal pricePerHour;
        private Boolean isAvailable;
        private String imageLink;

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

    @Getter
    @Builder
    private static class CategoryDto {
        private UUID id;
        private String name;

        private static CategoryDto fromEntity(Category category) {
            return CategoryDto.builder()
                    .id(category.getId())
                    .name(category.getName())
                    .build();
        }
    }
}
