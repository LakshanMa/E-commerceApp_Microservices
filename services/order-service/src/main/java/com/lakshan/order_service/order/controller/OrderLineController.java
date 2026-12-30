package com.lakshan.order_service.order.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lakshan.order_service.order.dto.OrderLineResponse;
import com.lakshan.order_service.order.service.OrderLineService;

import lombok.RequiredArgsConstructor;

@RestController 
@RequestMapping ("/api/v1/order-lines")
@RequiredArgsConstructor 
public class OrderLineController {

    private final OrderLineService orderLineService;

    @GetMapping ("/order/{order-id}")
    public ResponseEntity<List<OrderLineResponse>> findByOrderId(
        @PathVariable ("order-id") Integer orderId

    ){
        return ResponseEntity.ok(orderLineService.findByOrderId(orderId));
    }

}
