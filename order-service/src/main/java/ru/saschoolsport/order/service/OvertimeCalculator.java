package ru.saschoolsport.order.service;

import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

final class OvertimeCalculator {

    private OvertimeCalculator() {
    }

    static BigDecimal overtimeCharge(Order order, List<OrderItem> items, Instant actualEnd) {
        if (order.getPlannedRentalDurationHours() == null || order.getPlannedRentalDurationHours() <= 0) {
            throw new IllegalArgumentException("Rental duration is not set");
        }
        long extraHours = billedHours(order.getActualIssuedAt(), actualEnd) - order.getPlannedRentalDurationHours();
        if (extraHours <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal hours = BigDecimal.valueOf(extraHours);
        BigDecimal added = BigDecimal.ZERO;
        for (OrderItem item : items) {
            BigDecimal price = OrderItemSnapshot.decimalValue(item.getItemInclude() == null ? Map.of() : item.getItemInclude());
            if (price == null) {
                throw new IllegalArgumentException("Model price is not set");
            }
            int quantity = item.getIssuedQuantity() != null ? item.getIssuedQuantity() : item.getPlannedQuantity();
            added = added.add(price.multiply(BigDecimal.valueOf(quantity)).multiply(hours));
        }
        return added.setScale(2, RoundingMode.HALF_UP);
    }

    private static long billedHours(Instant start, Instant end) {
        long seconds = Duration.between(start, end).getSeconds();
        if (seconds <= 0) {
            return 0;
        }
        return (seconds + 3599) / 3600;
    }
}
