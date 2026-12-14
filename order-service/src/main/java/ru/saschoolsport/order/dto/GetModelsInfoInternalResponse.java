package ru.saschoolsport.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetModelsInfoInternalResponse {
    private List<ModelDto> models;
    private List<UUID> modelsNotFound;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelDto {
        private UUID id;
        private String itemName;
        private BigDecimal pricePerHour;
        private UUID categoryId;
        private String imageLink;
    }
}
