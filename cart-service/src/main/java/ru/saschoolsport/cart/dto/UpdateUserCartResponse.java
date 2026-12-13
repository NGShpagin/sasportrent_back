package ru.saschoolsport.cart.dto;

import lombok.*;
import ru.saschoolsport.cart.entity.Cart;
import ru.saschoolsport.cart.entity.CartItem;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserCartResponse {
    private UUID cartId;
    private LocalDate rentStartDate;
    private Integer rentDurationHours;
    private UUID pickupPointId;
    private List<CartItemDto> cartItemList;


    public static UpdateUserCartResponse fromEntity(Cart cart, List<CartItemDto> cartItemList) {
        return UpdateUserCartResponse.builder()
                .cartId(cart.getId())
                .rentStartDate(cart.getRentalStart())
                .rentDurationHours(cart.getRentDurationHours())
                .pickupPointId(cart.getPickupPointId())
                .cartItemList(cartItemList)
                .build();
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CartItemDto {
        private UUID id;
        private UUID modelId;
        private String name;
        private Integer quantity;
        private Float price;
        private UUID categoryId;
        private String photoLink;

        public static CartItemDto fromEntity(
                CartItem item,
                GetModelsInfoInternalResponse.ModelDto model) {
            Float price = model == null || model.getPricePerHour() == null
                    ? null
                    : model.getPricePerHour().floatValue();
            return CartItemDto.builder()
                    .id(item.getId())
                    .modelId(item.getEquipmentId())
                    .name(model == null ? null : model.getItemName())
                    .quantity(item.getQuantity())
                    .price(price)
                    .categoryId(model == null ? null : model.getCategoryId())
                    .photoLink(model == null ? null : model.getPhotoLink())
                    .build();
        }
    }
}

