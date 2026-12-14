package ru.saschoolsport.contracts.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public final class RestorePoints {

    private RestorePoints() {
    }

    @Schema(name = "RestorePointsRequest")
    public record Request(
            @NotNull(message = "points is required")
            @Positive(message = "points must be positive")
            Integer points,
            @NotNull(message = "orderId is required")
            UUID orderId) {
    }
}
