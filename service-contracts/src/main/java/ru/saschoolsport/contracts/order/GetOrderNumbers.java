package ru.saschoolsport.contracts.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class GetOrderNumbers {

    private GetOrderNumbers() {
    }

    @Schema(name = "GetOrderNumbersInternalRequest")
    public record Request(
            @NotNull UUID userId,
            @NotEmpty @Size(max = 100) Set<@NotNull UUID> orderIds) {
    }

    @Schema(name = "GetOrderNumbersInternalResponse")
    public record Response(Map<UUID, String> numbers) {
    }
}
