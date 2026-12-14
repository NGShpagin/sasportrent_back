package ru.saschoolsport.contracts.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public final class SpendPoints {

    private SpendPoints() {
    }

    @Schema(name = "SpendPointsRequest")
    public record Request(
            @NotNull(message = "maxPoints is required")
            @Min(value = 0, message = "maxPoints must be non-negative")
            Integer maxPoints,
            @NotNull(message = "orderId is required")
            UUID orderId) {
    }

    @Schema(name = "SpendPointsResponse")
    public record Response(
            Integer usedPoints,
            Integer balanceAfter) {
    }
}
