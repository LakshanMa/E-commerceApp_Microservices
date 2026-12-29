package com.lakshan.ecommerce.payment_service.payment.dto;

import com.lakshan.ecommerce.payment_service.payment.model.PaymentMethod;

import java.math.BigDecimal;

/**
 * PaymentRequest
 */
public record PaymentRequest(
    Integer id,
    BigDecimal amount,
    PaymentMethod paymentMethod,
    Integer orderId,
    String orderReference,
    Customer customer
) {

}
