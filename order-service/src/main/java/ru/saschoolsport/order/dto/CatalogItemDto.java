package ru.saschoolsport.order.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CatalogItemDto {

    private String itemName;

    private BigDecimal pricePerHour;

    private String imageLink;
}

