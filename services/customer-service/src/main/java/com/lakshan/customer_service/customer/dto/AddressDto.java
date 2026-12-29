package com.lakshan.customer_service.customer.dto;

public record AddressDto(
    String street,
    String houseNumber,
    String zipCode
) {
}