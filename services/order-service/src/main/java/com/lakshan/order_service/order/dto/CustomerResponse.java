package com.lakshan.order_service.order.dto;


public record CustomerResponse(
    String id,
    String firstname,
    String lastname,
    String email
) {

}
