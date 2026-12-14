package ru.saschoolsport.promocode.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class CreatePromocode {

    private CreatePromocode() {
    }

    @Schema(name = "CreatePromocodeRequest")
    @Builder
    public record Request(
            @NotBlank(message = "code is required")
            @Size(max = 24, message = "code must be at most 24 characters")
            String code,
            @NotNull(message = "startDate is required")
            LocalDate startDate,
            @NotNull(message = "endDate is required")
            LocalDate endDate,
            UUID userId,
            @NotNull(message = "percent is required")
            @Min(value = 0, message = "percent must be between 0 and 100")
            @Max(value = 100, message = "percent must be between 0 and 100")
            Integer percent,
            @NotNull(message = "isActive is required")
            Boolean isActive,
            @Min(value = 1, message = "maxTotalUsers must be positive")
            Integer maxTotalUsers,
            @NotNull(message = "conditions is required")
            @Valid
            Conditions conditions) {

        @Builder
        public record Conditions(
                @Min(value = 1, message = "itemCount must be positive")
                Integer itemCount,
                @DecimalMin(value = "0.01", message = "minSum must be positive")
                BigDecimal minSum,
                UUID categoryIds) {
        }
    }

    @Schema(name = "CreatePromocodeResponse")
    @Builder
    public record Response(
            UUID promocodeId) {
    }
}
