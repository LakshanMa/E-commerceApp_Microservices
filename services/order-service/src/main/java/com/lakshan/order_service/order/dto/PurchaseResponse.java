package com.lakshan.order_service.order.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * Read from the product service, then published in the order confirmation event.
 * The product service calls the product ID "id".
 */
public record PurchaseResponse(
    @JsonAlias ("id")
    Integer productId,
    String name,
    String description,
    BigDecimal price,
    double quantity
) {

}
