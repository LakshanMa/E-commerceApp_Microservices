package com.lakshan.order_service.order.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PurchaseRequest(

    @NotNull (message = "Product is mandatory")
    Integer productId,
    @NotNull (message = "Quantity is mandatory")
    @Positive (message = "Quantity should be positive")
    Integer quantity
) {

}
