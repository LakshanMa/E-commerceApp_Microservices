package com.lakshan.order_service.order.dto;

import java.math.BigDecimal;

import com.lakshan.order_service.order.model.OrderStatus;

/**
 * OrderResponse
 */
public record OrderResponse(
    Integer id,
    String reference,
    BigDecimal amount,
    PaymentMethod paymentMethod,
    String customerId,
    OrderStatus status
) {

}
