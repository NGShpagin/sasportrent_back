package ru.saschoolsport.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import org.springframework.data.domain.Page;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderStatus;
import ru.saschoolsport.web.Pagination;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class GetOrders {

    private GetOrders() {
    }

    public record Request(int page, int size, String sortBy, String sortDir, String search) {
        public Request(int page, int size, String sortBy, String sortDir) {
            this(page, size, sortBy, sortDir, null);
        }
    }

    @Schema(name = "GetOrdersResponse")
    @Builder
    public record Response(
            List<OrderDto> data,
            Pagination pagination) {

        public static Response from(
                Page<Order> page,
                Map<UUID, List<GetOrderById.Response.OrderItemDto>> itemsByOrderId) {
            return Response.builder()
                    .data(page.getContent().stream()
                            .map(order -> OrderDto.fromEntity(order, itemsByOrderId.getOrDefault(order.getId(), List.of())))
                            .toList())
                    .pagination(Pagination.from(page))
                    .build();
        }

        @Builder
        public record OrderDto(
                UUID id,
                String orderNumber,
                OrderStatus orderStatus,
                LocalDate plannedRentStartDate,
                Integer plannedRentalDurationHours,
                BigDecimal fixedTotalPrice,
                BigDecimal discountAmount,
                Integer usedPoints,
                BigDecimal amountToPay,
                BigDecimal addedPrice,
                Integer accruedPoints,
                Instant createdAt,
                Instant updatedAt,
                List<GetOrderById.Response.OrderItemDto> items) {

            private static OrderDto fromEntity(Order order, List<GetOrderById.Response.OrderItemDto> items) {
                return OrderDto.builder()
                        .id(order.getId())
                        .orderNumber(order.getOrderNumber())
                        .orderStatus(order.getOrderStatus())
                        .plannedRentStartDate(order.getPlannedRentStartDate())
                        .plannedRentalDurationHours(order.getPlannedRentalDurationHours())
                        .fixedTotalPrice(order.getFixedTotalPrice())
                        .discountAmount(order.getDiscountAmount() == null ? BigDecimal.ZERO : order.getDiscountAmount())
                        .usedPoints(order.getUsedPoints() == null ? 0 : order.getUsedPoints())
                        .amountToPay(order.getAmountToPay() == null ? BigDecimal.ZERO : order.getAmountToPay())
                        .addedPrice(order.getAddedPrice())
                        .accruedPoints(order.getAccruedPoints() == null ? 0 : order.getAccruedPoints())
                        .createdAt(order.getCreatedAt())
                        .updatedAt(order.getUpdatedAt())
                        .items(items)
                        .build();
            }
        }
    }
}
