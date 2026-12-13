package ru.saschoolsport.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetOrdersResponse {

    private List<OrderDto> data;
    private Pagination pagination;

    public static GetOrdersResponse from(
            Page<Order> page,
            Map<UUID, List<GetOrderByIdResponse.OrderItemDto>> itemsByOrderId) {
        return GetOrdersResponse.builder()
                .data(page.getContent().stream()
                        .map(order -> OrderDto.fromEntity(order, itemsByOrderId.getOrDefault(order.getId(), List.of())))
                        .toList())
                .pagination(Pagination.from(page))
                .build();
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderDto {
        private UUID id;
        private String orderNumber;
        private OrderStatus orderStatus;
        private LocalDate plannedRentStartDate;
        private Integer plannedRentalDurationHours;
        private BigDecimal fixedTotalPrice;
        private BigDecimal discountAmount;
        private Integer usedPoints;
        private BigDecimal amountToPay;
        private Integer accruedPoints;
        private Instant createdAt;
        private Instant updatedAt;
        private List<GetOrderByIdResponse.OrderItemDto> items;

        private static OrderDto fromEntity(Order order, List<GetOrderByIdResponse.OrderItemDto> items) {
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
                    .accruedPoints(order.getAccruedPoints() == null ? 0 : order.getAccruedPoints())
                    .createdAt(order.getCreatedAt())
                    .updatedAt(order.getUpdatedAt())
                    .items(items)
                    .build();
        }
    }
}
