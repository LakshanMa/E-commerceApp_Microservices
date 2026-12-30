package com.lakshan.order_service.order.mapper;

import org.springframework.stereotype.Service;

import com.lakshan.order_service.order.dto.OrderRequest;
import com.lakshan.order_service.order.dto.OrderResponse;
import com.lakshan.order_service.order.dto.PaymentMethod;
import com.lakshan.order_service.order.model.Order;
import com.lakshan.order_service.order.model.OrderStatus;

@Service
public class OrderMapper {

    public Order toOrder(OrderRequest request) {
        
        return Order.builder()
            .customerId(request.customerId())
            .reference(request.reference())
            .totalAmount(request.amount())
            .paymentMethod(request.paymentMethod())
            .status(OrderStatus.PENDING)
            .build();
    }

    public OrderResponse fromOrder(Order order) {
        return new OrderResponse(
            order.getId(),
            order.getReference(),
            order.getTotalAmount(),
            order.getPaymentMethod(),
            order.getCustomerId(),
            order.getStatus()
        );
    }
}
