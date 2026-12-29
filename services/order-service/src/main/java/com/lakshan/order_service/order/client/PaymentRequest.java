package com.lakshan.order_service.order.client;

import java.math.BigDecimal;

import com.lakshan.order_service.order.dto.CustomerResponse;
import com.lakshan.order_service.order.dto.PaymentMethod;

/**
 * PaymentRequest
 */
public record PaymentRequest(
    BigDecimal amount,
    PaymentMethod paymentMethod,
    Integer orderId,
    String orderReference,
    PaymentCustomer customer
) {

    public record PaymentCustomer(
        String id,
        String firstName,
        String lastName,
        String email
    ) {
    }

}
