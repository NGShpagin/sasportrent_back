package ru.saschoolsport.cart.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GetModelsInfoInternalResponse {
    private List<ModelDto> models;
    private List<UUID> modelsNotFound;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModelDto {
        private UUID id;
        private String itemName;
        private BigDecimal pricePerHour;
        private UUID categoryId;
        private String photoLink;
    }
}
