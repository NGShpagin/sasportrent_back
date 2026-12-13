package ru.saschoolsport.catalog.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.saschoolsport.catalog.entity.Model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetModelsInfoInternalResponse {
    private List<ModelDto> models;
    private List<UUID> modelsNotFound;

    public static GetModelsInfoInternalResponse from(
            List<Model> models,
            List<UUID> modelsNotFound,
            Map<UUID, String> photoLinks) {
        Map<UUID, String> links = photoLinks == null ? Map.of() : photoLinks;
        return GetModelsInfoInternalResponse.builder()
                .models(models.stream().map(model -> ModelDto.fromEntity(model, links)).toList())
                .modelsNotFound(modelsNotFound)
                .build();
    }

    @Getter
    @Builder
    private static class ModelDto {
        private UUID id;
        private String itemName;
        private BigDecimal pricePerHour;
        private UUID categoryId;
        private String photoLink;

        private static ModelDto fromEntity(Model model, Map<UUID, String> photoLinks) {
            return ModelDto.builder()
                    .id(model.getId())
                    .itemName(model.getName())
                    .pricePerHour(model.getPricePerHour())
                    .categoryId(model.getCategory().getId())
                    .photoLink(photoLinks.get(model.getId()))
                    .build();
        }
    }
}
