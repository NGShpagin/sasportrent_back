package ru.saschoolsport.contracts.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.UUID;

public final class GetPickupPoint {

    private GetPickupPoint() {
    }

    @Schema(name = "GetPickupPointResponse")
    @Builder
    public record Response(
            UUID id,
            String name) {
    }
}
