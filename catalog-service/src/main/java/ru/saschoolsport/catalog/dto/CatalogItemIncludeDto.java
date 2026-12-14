package ru.saschoolsport.catalog.dto;

import java.math.BigDecimal;

public record CatalogItemIncludeDto(
        String itemName,
        BigDecimal pricePerHour) {
}
