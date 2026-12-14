package ru.saschoolsport.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import ru.saschoolsport.catalog.entity.Category;
import ru.saschoolsport.catalog.entity.Model;

import java.math.BigDecimal;
import java.util.UUID;

public final class CatalogModel {

    private CatalogModel() {
    }

    @Schema(name = "ModelRequest")
    public record Request(
            @NotBlank(message = "name is required")
            @Size(max = 255, message = "name must be at most 255 characters")
            String name,
            @NotBlank(message = "brand is required")
            @Size(max = 255, message = "brand must be at most 255 characters")
            String brand,
            @NotNull(message = "categoryId is required")
            UUID categoryId,
            @NotNull(message = "pricePerHour is required")
            @DecimalMin(value = "0.00", message = "pricePerHour must be non-negative")
            @Digits(integer = 10, fraction = 2, message = "pricePerHour must have at most 2 decimal places")
            BigDecimal pricePerHour,
            @NotNull(message = "isAvailable is required")
            Boolean isAvailable,
            @Size(max = 255, message = "imageLink must be at most 255 characters")
            String imageLink) {
    }

    @Schema(name = "ModelResponse")
    @Builder
    public record Response(
            UUID id,
            String name,
            String brand,
            CategoryDto category,
            BigDecimal pricePerHour,
            Boolean isAvailable,
            String imageLink) {

        public static Response fromEntity(Model model, String imageLink) {
            return Response.builder()
                    .id(model.getId())
                    .name(model.getName())
                    .brand(model.getBrand())
                    .category(CategoryDto.fromEntity(model.getCategory()))
                    .pricePerHour(model.getPricePerHour())
                    .isAvailable(model.getIsAvailable())
                    .imageLink(imageLink)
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
