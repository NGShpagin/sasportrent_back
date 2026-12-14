package ru.saschoolsport.order.service;

import ru.saschoolsport.order.dto.CatalogItemDto;
import ru.saschoolsport.order.dto.CreateOrder;
import ru.saschoolsport.order.dto.GetOrderById;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class OrderMapper {

    private OrderMapper() {
    }

    static CreateOrder.Response toResponse(Order order) {
        return new CreateOrder.Response(
                order.getId(),
                order.getOrderNumber(),
                order.getOrderStatus(),
                order.getFixedTotalPrice(),
                order.getDiscountAmount(),
                order.getUsedPoints(),
                order.getAmountToPay(),
                order.getPromocodeId());
    }

    static GetOrderById.Response.OrderItemDto toItemDto(OrderItem item, String imageLink) {
        CatalogItemDto include = OrderItemSnapshot.toCatalogItem(item.getItemInclude());
        if (include.imageLink() == null) {
            include = new CatalogItemDto(include.itemName(), include.pricePerHour(), imageLink);
        }
        return GetOrderById.Response.OrderItemDto.builder()
                .catalogModelItemId(item.getCatalogModelId())
                .plannedQuantity(item.getPlannedQuantity())
                .issuedQuantity(item.getIssuedQuantity() == null ? 0 : item.getIssuedQuantity())
                .returnedQuantity(item.getReturnedQuantity() == null ? 0 : item.getReturnedQuantity())
                .itemInclude(include)
                .build();
    }

    static GetOrderById.Response toDetail(Order order, List<OrderItem> orderItems, Map<UUID, String> imageLinks) {
        List<GetOrderById.Response.OrderItemDto> items = orderItems.stream()
                .map(item -> toItemDto(item, imageLinks.get(item.getCatalogModelId())))
                .toList();

        return GetOrderById.Response.builder()
                .orderId(order.getOrderNumber())
                .userId(order.getUserId())
                .customerName(order.getCustomerName())
                .customerPhone(order.getCustomerPhone())
                .pickupPointId(order.getPickupPointId())
                .orderStatus(order.getOrderStatus())
                .plannedRentStartDate(order.getPlannedRentStartDate())
                .plannedRentalDurationHours(order.getPlannedRentalDurationHours())
                .actualIssuedAt(order.getActualIssuedAt())
                .actualEndAt(order.getActualEndAt())
                .addedPrice(order.getAddedPrice())
                .issuedByEmployeeId(order.getIssuedByEmployeeId())
                .fixedTotalPrice(order.getFixedTotalPrice())
                .discountAmount(safeBigDecimal(order.getDiscountAmount()))
                .usedPoints(order.getUsedPoints() == null ? 0 : order.getUsedPoints())
                .amountToPay(safeBigDecimal(order.getAmountToPay()))
                .accruedPoints(order.getAccruedPoints() == null ? 0 : order.getAccruedPoints())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .items(items)
                .build();
    }

    private static BigDecimal safeBigDecimal(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
