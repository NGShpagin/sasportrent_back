package ru.saschoolsport.contracts.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class GetCart {

    private GetCart() {
    }

    @Schema(name = "InternalGetUserCartResponse")
    @Builder
    public record Response(
            UUID cartId,
            LocalDate rentStartDate,
            Integer rentDurationHours,
            UUID pickupPointId,
            List<Item> items) {

        @Builder
        public record Item(
                UUID modelId,
                Integer quantity) {
        }
    }
}
