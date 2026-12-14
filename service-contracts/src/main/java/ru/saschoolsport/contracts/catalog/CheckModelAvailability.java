package ru.saschoolsport.contracts.catalog;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.util.List;
import java.util.UUID;

public final class CheckModelAvailability {

    private CheckModelAvailability() {
    }

    @Builder
    public record Request(
            @NotEmpty(message = "modelIds is required")
            List<@NotNull(message = "modelId is required") UUID> modelIds,
            @NotNull(message = "pickupPointId is required")
            UUID pickupPointId) {
    }

    @Builder
    public record Response(
            List<AvailableModel> available,
            List<UnavailableModel> unavailable) {
    }

    @Builder
    public record AvailableModel(
            UUID modelId) {
    }

    @Builder
    public record UnavailableModel(
            UUID modelId,
            String message) {
    }
}
