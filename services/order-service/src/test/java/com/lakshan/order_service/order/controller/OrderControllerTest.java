package com.lakshan.order_service.order.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.lakshan.order_service.handler.GlobalExceptionHandler;
import com.lakshan.order_service.order.service.OrderService;

class OrderControllerTest {

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "null"})
    void rejectsInvalidQuantity(String quantity) throws Exception {
        var orderService = mock(OrderService.class);

        MockMvcBuilders.standaloneSetup(new OrderController(orderService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build()
            .perform(post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"paymentMethod": "PAYPAL", "customerId": "c1", "products": [{"productId": 1, "quantity": %s}]}
                """.formatted(quantity)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['products[0].quantity']").exists());

        verifyNoInteractions(orderService);
    }
}
