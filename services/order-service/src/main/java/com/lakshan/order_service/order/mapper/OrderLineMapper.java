package com.lakshan.order_service.order.mapper;

import org.springframework.stereotype.Service;

import com.lakshan.order_service.order.dto.OrderLineRequest;
import com.lakshan.order_service.order.dto.OrderLineResponse;
import com.lakshan.order_service.order.model.Order;
import com.lakshan.order_service.order.model.OrderLine;

@Service 
public class OrderLineMapper {

    public OrderLine toOrderLine(OrderLineRequest orderLineRequest) {
        return OrderLine.builder()
                .id(orderLineRequest.id())
                .quantity(orderLineRequest.quantity())
                .order(
                    Order.builder()
                        .id(orderLineRequest.orderId())
                        .build()
                )
                .productId(orderLineRequest.productId())
                .build();
    }

    public OrderLineResponse toOrderLineResponse (OrderLine orderLine) {
        return new OrderLineResponse(orderLine.getId(), orderLine.getQuantity());
    }
}
