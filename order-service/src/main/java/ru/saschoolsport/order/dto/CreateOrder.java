package ru.saschoolsport.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.saschoolsport.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.util.UUID;

public final class CreateOrder {

    private CreateOrder() {
    }

    @Schema(name = "CreateOrderRequest")
    public record Request(
            @NotNull(message = "customer is required")
            @Valid
            Customer customer,
            String promocode,
            Boolean useBonus) {

        public record Customer(
                @NotBlank(message = "customer name is required")
                @Size(max = 100, message = "customer name must be at most 100 characters")
                String name,
                @NotBlank(message = "customer phone is required")
                @Size(max = 20, message = "customer phone must be at most 20 characters")
                String phone) {
        }
    }

    @Schema(name = "CreateOrderResponse")
    public record Response(
            UUID orderId,
            String orderNumber,
            OrderStatus orderStatus,
            BigDecimal fixedTotalPrice,
            BigDecimal discountAmount,
            Integer usedPoints,
            BigDecimal amountToPay,
            UUID promocodeId) {
    }
}
