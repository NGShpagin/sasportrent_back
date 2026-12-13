package ru.saschoolsport.promocode.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class CheckPromocode {

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Request {
        @NotBlank(message = "code is required")
        private String code;

        @NotEmpty(message = "lines are required")
        @Valid
        private List<Line> lines;

        public UsePromocodeRequest toUseRequest(UUID userId) {
            List<UsePromocodeRequest.Line> mapped = lines.stream()
                    .map(line -> new UsePromocodeRequest.Line(
                            line.getLineId(),
                            line.getModelId(),
                            line.getCategoryId(),
                            line.getQuantity(),
                            line.getLineAmount()))
                    .toList();
            return new UsePromocodeRequest(code, userId, mapped);
        }

        @Getter
        @Setter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        public static class Line {
            @NotNull(message = "lineId is required")
            private UUID lineId;

            @NotNull(message = "modelId is required")
            private UUID modelId;

            @NotNull(message = "categoryId is required")
            private UUID categoryId;

            @NotNull(message = "quantity is required")
            @Min(value = 1, message = "quantity must be positive")
            private Integer quantity;

            @NotNull(message = "lineAmount is required")
            @DecimalMin(value = "0.00", message = "lineAmount must be non-negative")
            private BigDecimal lineAmount;
        }
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Response {
        private UUID promocodeId;
        private Integer percent;
        private BigDecimal discountAmount;
        private List<Line> lines;

        public static Response from(UsePromocodeResponse source) {
            List<Line> lines = source.getLines().stream()
                    .map(line -> new Line(line.getLineId(), line.getDiscountAmount()))
                    .toList();
            return new Response(source.getPromocodeId(), source.getPercent(), source.getDiscountAmount(), lines);
        }

        @Getter
        @Setter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        public static class Line {
            private UUID lineId;
            private BigDecimal discountAmount;
        }
    }
}
