package ru.saschoolsport.order.dto;

import java.math.BigDecimal;

public record CatalogItemDto(
        String itemName,
        BigDecimal pricePerHour,
        String imageLink) {
}
