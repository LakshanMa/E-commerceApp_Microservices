package com.lakshan.order_service.order.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record OrderRequest(
    String reference,
    @NotNull (message = "Payment method should be precised")
    PaymentMethod paymentMethod,

    @NotNull (message = "Customer should be present")
    @NotEmpty (message = "Customer should be present")
    @NotBlank (message = "Customer should be present")
    String customerId,

    @NotEmpty (message = "You should purchase at least one product")
    List<@Valid PurchaseRequest> products

) {

}
