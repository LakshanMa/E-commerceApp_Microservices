package com.lakshan.notification_service.kafka.payment;

import java.math.BigDecimal;

/**
 * PaymentConfirmation
 */
public record PaymentConfirmation(

    String orderReference,
    BigDecimal amount,
    PaymentMethod paymentMethod,
    String customerFirstName,
    String customerLastName,
    String customerEmail
) {

}
