package com.lakshan.product_service.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;


public record ProductRequest(
    @NotNull (message = "Product Name is required")
    String name,
    @NotNull (message = "Product Description is required")
    String description,
    @Positive (message = "Available quantity should be positive")
    double availableQuantity,
    @NotNull (message = "Price is required")
    @Positive (message = "Price should be positive")
    BigDecimal price,
    @NotNull (message = "Category Id is required")
    Integer categoryId
) {

}
