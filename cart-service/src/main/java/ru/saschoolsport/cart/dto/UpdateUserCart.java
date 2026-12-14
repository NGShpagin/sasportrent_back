package ru.saschoolsport.cart.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import ru.saschoolsport.cart.entity.Cart;
import ru.saschoolsport.cart.entity.CartItem;
import ru.saschoolsport.contracts.catalog.GetModelsInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class UpdateUserCart {

    private UpdateUserCart() {
    }

    @Schema(name = "UpdateUserCartRequest")
    @Builder
    public record Request(
            LocalDate rentStartDate,
            @Positive(message = "rentDurationHours must be positive")
            Integer rentDurationHours,
            UUID pickupPointId) {
    }

    @Schema(name = "UpdateUserCartResponse")
    @Builder
    public record Response(
            UUID cartId,
            LocalDate rentStartDate,
            Integer rentDurationHours,
            UUID pickupPointId,
            List<CartItemDto> cartItemList) {

        public static Response fromEntity(Cart cart, List<CartItemDto> cartItemList) {
            return Response.builder()
                    .cartId(cart.getId())
                    .rentStartDate(cart.getRentalStart())
                    .rentDurationHours(cart.getRentDurationHours())
                    .pickupPointId(cart.getPickupPointId())
                    .cartItemList(cartItemList)
                    .build();
        }

        @Builder
        public record CartItemDto(
                UUID id,
                UUID modelId,
                String name,
                Integer quantity,
                Float price,
                UUID categoryId,
                String imageLink) {

            public static CartItemDto fromEntity(
                    CartItem item,
                    GetModelsInfo.Response.ModelDto model) {
                Float price = model == null || model.pricePerHour() == null
                        ? null
                        : model.pricePerHour().floatValue();
                return CartItemDto.builder()
                        .id(item.getId())
                        .modelId(item.getEquipmentId())
                        .name(model == null ? null : model.itemName())
                        .quantity(item.getQuantity())
                        .price(price)
                        .categoryId(model == null ? null : model.categoryId())
                        .imageLink(model == null ? null : model.imageLink())
                        .build();
            }
        }
    }
}
