package com.lakshan.order_service.order.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.lakshan.order_service.order.dto.OrderLineResponse;
import com.lakshan.order_service.order.service.OrderLineService;

class OrderLineControllerTest {

    @Test
    void listsLinesOfAnOrder() throws Exception {
        var orderLineService = mock(OrderLineService.class);
        when(orderLineService.findByOrderId(7)).thenReturn(List.of(new OrderLineResponse(1, 2)));

        MockMvcBuilders.standaloneSetup(new OrderLineController(orderLineService)).build()
            .perform(get("/api/v1/order-lines/order/7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(1))
            .andExpect(jsonPath("$[0].quantity").value(2.0));
    }
}
