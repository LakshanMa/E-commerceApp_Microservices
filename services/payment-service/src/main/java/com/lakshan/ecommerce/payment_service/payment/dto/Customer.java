package com.lakshan.ecommerce.payment_service.payment.dto;

import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

@Validated 
public record Customer(
    String id,
    @NotNull (message = "First name cannot be null")
    String firstName,
    @NotNull (message = "Last name cannot be null")
    String lastName,
    @Email (message = "Email should be valid")
    String email
) {

}
