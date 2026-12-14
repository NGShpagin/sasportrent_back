package ru.saschoolsport.contracts.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public final class AccruePoints {

    private AccruePoints() {
    }

    @Schema(name = "AccruePointsRequest")
    public record Request(
            @NotNull(message = "amount is required")
            @DecimalMin(value = "0.00", message = "amount must be non-negative")
            BigDecimal amount,
            @NotNull(message = "orderId is required")
            UUID orderId) {
    }

    @Schema(name = "AccruePointsResponse")
    public record Response(
            Integer accruedPoints) {
    }
}
