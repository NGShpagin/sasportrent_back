package ru.saschoolsport.contracts.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.UUID;

public final class CreateCart {

    private CreateCart() {
    }

    @Schema(name = "InternalCreateUserCartRequest")
    @Builder
    public record Request(
            @NotNull
            UUID userId) {
    }
}
