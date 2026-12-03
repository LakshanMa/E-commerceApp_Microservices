package com.lakshan.order_service.order.dto;


public record OrderLineRequest(
    Integer id,
    Integer orderId,
    Integer productId,
    double quantity
) {

}
