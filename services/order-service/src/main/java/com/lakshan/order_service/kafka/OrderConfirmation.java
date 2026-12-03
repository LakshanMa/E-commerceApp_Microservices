package com.lakshan.order_service.kafka;

import java.math.BigDecimal;
import java.util.List;

import com.lakshan.order_service.order.dto.CustomerResponse;
import com.lakshan.order_service.order.dto.PaymentMethod;
import com.lakshan.order_service.order.dto.PurchaseResponse;

/**
 * OrderConfirmation
 */
public record OrderConfirmation(
    String orderReference,
    BigDecimal totalAmount,
    PaymentMethod paymentMethod,
    CustomerResponse customer,
    List<PurchaseResponse> products
) {

}
