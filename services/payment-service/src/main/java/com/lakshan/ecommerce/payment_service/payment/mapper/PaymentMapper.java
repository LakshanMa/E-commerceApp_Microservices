package com.lakshan.ecommerce.payment_service.payment.mapper;

import com.lakshan.ecommerce.payment_service.payment.dto.PaymentRequest;
import com.lakshan.ecommerce.payment_service.payment.model.Payment;

import org.springframework.stereotype.Service;

@Service 
public class PaymentMapper {

    public Payment toPayment(PaymentRequest paymentRequest) {
        return Payment.builder()
                .id(paymentRequest.id())
                .orderId(paymentRequest.orderId())
                .paymentMethod(paymentRequest.paymentMethod())
                .amount(paymentRequest.amount())
                .build();
    }

}
