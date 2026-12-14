package ru.saschoolsport.promocode.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import ru.saschoolsport.contracts.promocode.UsePromocode;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class CheckPromocode {

    private CheckPromocode() {
    }

    @Builder
    public record Request(
            @NotBlank(message = "code is required")
            String code,
            @NotEmpty(message = "lines are required")
            @Valid
            List<Line> lines) {

        public UsePromocode.Request toUseRequest(UUID userId) {
            List<UsePromocode.Request.Line> mapped = lines.stream()
                    .map(line -> new UsePromocode.Request.Line(
                            line.lineId(),
                            line.modelId(),
                            line.categoryId(),
                            line.quantity(),
                            line.lineAmount()))
                    .toList();
            return new UsePromocode.Request(code, userId, mapped);
        }

        @Builder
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

    @Builder
    public record Response(
            UUID promocodeId,
            Integer percent,
            BigDecimal discountAmount,
            List<Line> lines) {

        public static Response from(UsePromocode.Response source) {
            List<Line> lines = source.lines().stream()
                    .map(line -> new Line(line.lineId(), line.discountAmount()))
                    .toList();
            return new Response(source.promocodeId(), source.percent(), source.discountAmount(), lines);
        }

        @Schema(name = "CheckPromocodeResponseLine")
        @Builder
        public record Line(
                UUID lineId,
                BigDecimal discountAmount) {
        }
    }
}
