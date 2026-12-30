package com.lakshan.order_service.kafka;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonSerializer;

import com.lakshan.order_service.order.dto.CustomerResponse;
import com.lakshan.order_service.order.dto.PaymentMethod;
import com.lakshan.order_service.order.dto.PurchaseResponse;

import tools.jackson.databind.json.JsonMapper;

/**
 * Checks the field names between services: what the customer and product services return
 * must reach the notification service under the names it expects.
 */
class OrderConfirmationJsonTest {

    @Test
    void keepsCustomerNameAndProductId() {
        var mapper = JsonMapper.builder().build();
        var customer = mapper.readValue("""
            {"id": "c1", "firstname": "Alex", "lastname": "Morgan", "email": "alex@example.com"}
            """, CustomerResponse.class);
        var product = mapper.readValue("""
            {"id": 51, "name": "Keyboard", "description": "Compact", "price": 79.99, "quantity": 2}
            """, PurchaseResponse.class);

        String json;
        try (var serializer = new JsonSerializer<OrderConfirmation>()) {
            var event = new OrderConfirmation("ORDER-1", BigDecimal.TEN, PaymentMethod.PAYPAL, customer, List.of(product));
            json = new String(serializer.serialize("order-topic", event), StandardCharsets.UTF_8);
        }

        assertTrue(json.contains("\"firstName\":\"Alex\""), json);
        assertTrue(json.contains("\"lastName\":\"Morgan\""), json);
        assertTrue(json.contains("\"productId\":51"), json);
        assertFalse(json.contains("null"), json);
    }
}
