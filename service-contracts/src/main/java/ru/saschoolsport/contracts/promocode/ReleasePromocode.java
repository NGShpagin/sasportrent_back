package ru.saschoolsport.contracts.promocode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public final class ReleasePromocode {

    private ReleasePromocode() {
    }

    @Schema(name = "ReleasePromocodeRequest")
    public record Request(
            @NotNull(message = "promocodeId is required")
            UUID promocodeId,
            @NotNull(message = "userId is required")
            UUID userId) {
    }
}
