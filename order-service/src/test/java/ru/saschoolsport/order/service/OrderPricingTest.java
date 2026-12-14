package ru.saschoolsport.order.service;

import org.junit.jupiter.api.Test;
import ru.saschoolsport.order.entity.Order;
import ru.saschoolsport.order.entity.OrderItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderPricingTest {

    @Test
    void roundsTheLineOnceAndSpendsOnlyWholeRubles() {
        BigDecimal total = OrderPriceCalculator.lineAmount(new BigDecimal("10.125"), 3, BigDecimal.ONE);
        BigDecimal discount = OrderPriceCalculator.discountAmount(new BigDecimal("1.005"), total);
        int points = OrderPriceCalculator.wholeRubles(total.subtract(discount));

        assertThat(total).isEqualByComparingTo("30.38");
        assertThat(discount).isEqualByComparingTo("1.01");
        assertThat(points).isEqualTo(29);
        assertThat(OrderPriceCalculator.amountToPay(total, discount, points)).isEqualByComparingTo("0.37");
    }

    @Test
    void rejectsDiscountsAndPointsExceedingTheTotal() {
        assertThatThrownBy(() -> OrderPriceCalculator.discountAmount(BigDecimal.TEN, BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OrderPriceCalculator.amountToPay(BigDecimal.TEN, BigDecimal.ONE, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chargesOnlyIssuedItemsAfterThePlannedEndUsingTheStoredPrice() {
        Order order = new Order();
        order.setActualIssuedAt(Instant.EPOCH);
        order.setPlannedRentalDurationHours(1);
        OrderItem item = new OrderItem();
        item.setItemInclude(Map.of("price_per_hour", "12.50"));
        item.setPlannedQuantity(3);
        item.setIssuedQuantity(2);
        Instant end = Instant.EPOCH.plusSeconds(3600);

        assertThat(OvertimeCalculator.overtimeCharge(order, List.of(item), end)).isZero();
        assertThat(OvertimeCalculator.overtimeCharge(order, List.of(item), end.plusSeconds(1)))
                .isEqualByComparingTo("25.00");
    }
}
