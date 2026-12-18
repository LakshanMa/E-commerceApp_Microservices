package com.lakshan.ecommerce.payment_service.notification;

import java.math.BigDecimal;

import com.lakshan.ecommerce.payment_service.payment.model.PaymentMethod;

/**
 * PaymentNotificationRequest
 */
public record PaymentNotificationRequest(

    String orderReference,
    BigDecimal amount,
    PaymentMethod paymentMethod,
    String customerFirstName,
    String customerLastName,
    String customerEmail
) {

}
