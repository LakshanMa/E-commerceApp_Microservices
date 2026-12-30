package com.lakshan.order_service.order.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * Read from the customer service, then published in the order confirmation event.
 * The aliases accept the customer service's field names.
 */
public record CustomerResponse(
    String id,
    @JsonAlias ("firstname")
    String firstName,
    @JsonAlias ("lastname")
    String lastName,
    String email
) {

}
