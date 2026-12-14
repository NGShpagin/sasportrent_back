package ru.saschoolsport.catalog.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelResponse {
    private UUID id;
    private String name;
    private String brand;
    private CategoryDto category;
    private BigDecimal pricePerHour;
    private Boolean isAvailable;
    private String imageLink;

    public static ModelResponse fromEntity(Model model, String imageLink) {
        return ModelResponse.builder()
                .id(model.getId())
                .name(model.getName())
                .brand(model.getBrand())
                .category(CategoryDto.fromEntity(model.getCategory()))
                .pricePerHour(model.getPricePerHour())
                .isAvailable(model.getIsAvailable())
                .imageLink(imageLink)
                .build();
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoryDto {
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
