package ru.saschoolsport.contracts.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class GetModelsInfo {

    private GetModelsInfo() {
    }

    @Schema(name = "GetModelsInfoInternalRequest")
    @Builder
    public record Request(
            List<UUID> modelIds) {
    }

    @Schema(name = "GetModelsInfoInternalResponse")
    @Builder
    public record Response(
            List<ModelDto> models,
            List<UUID> modelsNotFound) {

        @Schema(name = "GetModelsInfoModelDto")
        @Builder
        public record ModelDto(
                UUID id,
                String itemName,
                BigDecimal pricePerHour,
                UUID categoryId,
                String imageLink) {
        }
    }
}
