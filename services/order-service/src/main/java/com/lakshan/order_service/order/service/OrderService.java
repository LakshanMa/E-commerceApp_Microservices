package com.lakshan.order_service.order.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.kafka.OrderConfirmation;
import com.lakshan.order_service.kafka.OrderProducer;
import com.lakshan.order_service.order.client.CustomerClient;
import com.lakshan.order_service.order.client.PaymentClient;
import com.lakshan.order_service.order.client.PaymentRequest;
import com.lakshan.order_service.order.client.ProductClient;
import com.lakshan.order_service.order.dto.OrderLineRequest;
import com.lakshan.order_service.order.dto.OrderRequest;
import com.lakshan.order_service.order.dto.OrderResponse;
import com.lakshan.order_service.order.dto.PurchaseRequest;
import com.lakshan.order_service.order.mapper.OrderMapper;
import com.lakshan.order_service.order.repository.OrderRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerClient customerClient;
    private final ProductClient productClient;
    private final OrderMapper mapper;
    private final OrderLineService orderLineService;
    private final OrderProducer orderProducer;
    private final PaymentClient paymentClient;

    public Integer createOrder(OrderRequest orderRequest) {

        // Check the customer --> OpenFeign
        var customer = this.customerClient.findCustomerById(orderRequest.customerId())
            .orElseThrow(() -> new BusinessException("Cannot create order:: No Customer found with id: " + orderRequest.customerId()));
        
        //Purhcase the products --> Product microservice
        var purchasedProduct = this.productClient.purchaseProducts(orderRequest.products());

        //Persist the order
        var order  = this.orderRepository.save(mapper.toOrder(orderRequest));

        //Persist Order lines
        for (PurchaseRequest purchaseRequest: orderRequest.products()) {
            orderLineService.saveOrderLine(
                new OrderLineRequest(
                    null,
                    order.getId(),
                    purchaseRequest.productId(),
                    purchaseRequest.quantity()
                )
            );
        }
        //Start payment process

        var paymentRequest = new PaymentRequest(
            orderRequest.amount(),
            orderRequest.paymentMethod(),
            order.getId(),
            order.getReference(),
            new PaymentRequest.PaymentCustomer(
                customer.id(),
                customer.firstname(),
                customer.lastname(),
                customer.email()
            )
        );
        paymentClient.requestOrderPayment(paymentRequest);

        //Send the order confirmation --> notification microservice (kafka)
        orderProducer.sendOrderConfirmation(
            new OrderConfirmation(
                orderRequest.reference(),
                orderRequest.amount(),
                orderRequest.paymentMethod(),
                customer,
                purchasedProduct
            )
        );
        return order.getId();

    }

    public List<OrderResponse> findAll() {
        return orderRepository.findAll()
                .stream()
                .map(mapper::fromOrder)
                .collect(Collectors.toList());
    }

    public OrderResponse findById(Integer orderId) {
       return orderRepository.findById(orderId)
            .map(mapper::fromOrder)
            .orElseThrow(() -> new EntityNotFoundException(String.format("No order found with the provided ID: %d", orderId)));
    }
}
