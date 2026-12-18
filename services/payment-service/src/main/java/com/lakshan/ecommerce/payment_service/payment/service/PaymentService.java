package com.lakshan.ecommerce.payment_service.payment.service;

import org.springframework.stereotype.Service;

import com.lakshan.ecommerce.payment_service.notification.NotificationProducer;
import com.lakshan.ecommerce.payment_service.notification.PaymentNotificationRequest;
import com.lakshan.ecommerce.payment_service.payment.dto.PaymentRequest;
import com.lakshan.ecommerce.payment_service.payment.mapper.PaymentMapper;
import com.lakshan.ecommerce.payment_service.payment.repository.PaymentRepository;

import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final NotificationProducer notificationProducer;

    public Integer createPayment(PaymentRequest paymentRequest) {
       var payment = paymentRepository.save(paymentMapper.toPayment(paymentRequest));

       notificationProducer.sendNotification(
            new PaymentNotificationRequest(
                paymentRequest.orderReference(),
                paymentRequest.amount(),
                paymentRequest.paymentMethod(),
                paymentRequest.customer().firstName(),
                paymentRequest.customer().lastName(),
                paymentRequest.customer().email()
            )
       );
       return payment.getId();
    }

}
