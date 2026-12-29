package com.lakshan.notification_service.kafka.order;

import java.math.BigDecimal;
import java.util.List;

import com.lakshan.notification_service.kafka.payment.PaymentMethod;

/**
 * OrderConfirmation
 */
public record OrderConfirmation(
    String orderReference,
    BigDecimal totalAmount,
    PaymentMethod paymentMethod,
    Customer customer,
    List<Product> products
) {

}
