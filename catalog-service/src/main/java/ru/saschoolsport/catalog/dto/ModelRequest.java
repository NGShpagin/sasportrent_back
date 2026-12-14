package ru.saschoolsport.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ModelRequest {

    @NotBlank(message = "name is required")
    @Size(max = 255, message = "name must be at most 255 characters")
    private String name;

    @NotBlank(message = "brand is required")
    @Size(max = 255, message = "brand must be at most 255 characters")
    private String brand;

    @NotNull(message = "categoryId is required")
    private UUID categoryId;

    @NotNull(message = "pricePerHour is required")
    @DecimalMin(value = "0.00", message = "pricePerHour must be non-negative")
    @Digits(integer = 10, fraction = 2, message = "pricePerHour must have at most 2 decimal places")
    private BigDecimal pricePerHour;

    @NotNull(message = "isAvailable is required")
    private Boolean isAvailable;

    @Size(max = 255, message = "imageLink must be at most 255 characters")
    private String imageLink;
}
