package ru.saschoolsport.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;

public final class UpdateUserCartItemQuantity {

    private UpdateUserCartItemQuantity() {
    }

    @Schema(name = "UpdateUserCartItemQuantityRequest")
    @Builder
    public record Request(
            @NotNull(message = "totalQuantity is required")
            @Positive(message = "totalQuantity must be positive")
            Integer totalQuantity) {
    }
}
