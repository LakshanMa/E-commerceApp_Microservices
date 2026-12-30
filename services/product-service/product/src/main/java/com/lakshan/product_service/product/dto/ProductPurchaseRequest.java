package com.lakshan.product_service.product.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ProductPurchaseRequest(

    @NotNull (message = "Product Id cannot be null")
    Integer productId,
    @NotNull (message = "Quantity cannot be null")
    @Positive (message = "Quantity should be positive")
    Integer quantity
) {

}
