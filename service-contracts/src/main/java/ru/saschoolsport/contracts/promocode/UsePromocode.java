package ru.saschoolsport.contracts.promocode;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class UsePromocode {

    private UsePromocode() {
    }

    @Schema(name = "UsePromocodeRequest")
    public record Request(
            @NotBlank(message = "code is required")
            String code,
            @NotNull(message = "userId is required")
            UUID userId,
            @NotEmpty(message = "lines are required")
            @Valid
            List<Line> lines) {

        public record Line(
                @NotNull(message = "lineId is required")
                UUID lineId,
                @NotNull(message = "modelId is required")
                UUID modelId,
                @NotNull(message = "categoryId is required")
                UUID categoryId,
                @NotNull(message = "quantity is required")
                @Min(value = 1, message = "quantity must be positive")
                Integer quantity,
                @NotNull(message = "lineAmount is required")
                @DecimalMin(value = "0.00", message = "lineAmount must be non-negative")
                BigDecimal lineAmount) {
        }
    }

    @Schema(name = "UsePromocodeResponse")
    public record Response(
            UUID promocodeId,
            Integer percent,
            BigDecimal discountAmount,
            List<Line> lines) {

        @Schema(name = "UsePromocodeResponseLine")
        public record Line(
                UUID lineId,
                BigDecimal discountAmount) {
        }
    }
}
