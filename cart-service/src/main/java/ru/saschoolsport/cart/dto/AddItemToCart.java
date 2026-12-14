package ru.saschoolsport.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public final class AddItemToCart {

    private AddItemToCart() {
    }

    @Schema(name = "AddItemToCartRequest")
    public record Request(
            @NotNull(message = "modelId is required")
            UUID modelId) {
    }
}
