package com.lakshan.notification_service.kafka.order;

/**
 * Customer
 */
public record Customer(
    String id,
    String firstName,
    String lastName,
    String email
) {

}
