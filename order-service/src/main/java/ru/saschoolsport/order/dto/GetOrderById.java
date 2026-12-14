package ru.saschoolsport.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import ru.saschoolsport.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class GetOrderById {

    private GetOrderById() {
    }

    @Schema(name = "GetOrderByIdResponse")
    @Builder
    public record Response(
            String orderId,
            UUID userId,
            String customerName,
            String customerPhone,
            UUID pickupPointId,
            OrderStatus orderStatus,
            LocalDate plannedRentStartDate,
            Integer plannedRentalDurationHours,
            Instant actualIssuedAt,
            Instant actualEndAt,
            BigDecimal addedPrice,
            UUID issuedByEmployeeId,
            BigDecimal fixedTotalPrice,
            BigDecimal discountAmount,
            Integer usedPoints,
            BigDecimal amountToPay,
            Integer accruedPoints,
            Instant createdAt,
            Instant updatedAt,
            List<OrderItemDto> items) {

        @Builder
        public record OrderItemDto(
                UUID catalogModelItemId,
                Integer plannedQuantity,
                Integer issuedQuantity,
                Integer returnedQuantity,
                CatalogItemDto itemInclude) {
        }
    }
}
