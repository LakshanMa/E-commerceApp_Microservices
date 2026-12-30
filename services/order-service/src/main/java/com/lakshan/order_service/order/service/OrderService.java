package com.lakshan.order_service.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.exception.PaymentFailedException;
import com.lakshan.order_service.kafka.OrderConfirmation;
import com.lakshan.order_service.kafka.OrderProducer;
import com.lakshan.order_service.order.client.CustomerClient;
import com.lakshan.order_service.order.client.PaymentClient;
import com.lakshan.order_service.order.client.PaymentRequest;
import com.lakshan.order_service.order.client.ProductClient;
import com.lakshan.order_service.order.dto.CustomerResponse;
import com.lakshan.order_service.order.dto.OrderLineRequest;
import com.lakshan.order_service.order.dto.OrderRequest;
import com.lakshan.order_service.order.dto.OrderResponse;
import com.lakshan.order_service.order.dto.PurchaseRequest;
import com.lakshan.order_service.order.dto.PurchaseResponse;
import com.lakshan.order_service.order.mapper.OrderMapper;
import com.lakshan.order_service.order.model.Order;
import com.lakshan.order_service.order.model.OrderStatus;
import com.lakshan.order_service.order.repository.OrderRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service 
@RequiredArgsConstructor 
@Slf4j 
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerClient customerClient;
    private final ProductClient productClient;
    private final OrderMapper mapper;
    private final OrderLineService orderLineService;
    private final OrderProducer orderProducer;
    private final PaymentClient paymentClient;

    /**
     * Runs the order saga. Each step commits in its own service, so if a step fails after
     * the stock was deducted, the earlier steps are undone by {@link #compensate}.
     * Deliberately not @Transactional: the order status must be saved even when a step fails.
     */
    public Integer createOrder(OrderRequest orderRequest) {

        // Check the customer --> OpenFeign
        var customer = this.customerClient.findCustomerById(orderRequest.customerId())
            .orElseThrow(() -> new BusinessException("Cannot create order:: No Customer found with id: " + orderRequest.customerId()));
        
        //Purhcase the products --> Product microservice
        var purchasedProduct = this.productClient.purchaseProducts(orderRequest.products());

        Order order = null;
        try {
            //Persist the order
            order = this.orderRepository.save(mapper.toOrder(orderRequest, calculateTotal(purchasedProduct)));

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
            requestPayment(orderRequest, order, customer);
        } catch (RuntimeException e) {
            compensate(order, orderRequest.products(), e);
            throw e;
        }

        //The payment is done, so failures from here on must not cancel the order
        order.setStatus(OrderStatus.CONFIRMED);
        this.orderRepository.save(order);

        publishConfirmation(orderRequest, order, customer, purchasedProduct);
        return order.getId();

    }

    // Uses the prices returned by the product service, never an amount sent by the client
    private BigDecimal calculateTotal(List<PurchaseResponse> purchasedProducts) {
        return purchasedProducts
            .stream()
            .map(product -> product.price().multiply(BigDecimal.valueOf(product.quantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    }

    private void requestPayment(OrderRequest orderRequest, Order order, CustomerResponse customer) {
        var paymentRequest = new PaymentRequest(
            order.getTotalAmount(),
            orderRequest.paymentMethod(),
            order.getId(),
            order.getReference(),
            new PaymentRequest.PaymentCustomer(
                customer.id(),
                customer.firstName(),
                customer.lastName(),
                customer.email()
            )
        );
        try {
            paymentClient.requestOrderPayment(paymentRequest);
        } catch (RuntimeException e) {
            throw new PaymentFailedException("Payment failed for order " + order.getId() + ". The order was not completed.", e);
        }
    }

    private void compensate(Order order, List<PurchaseRequest> products, RuntimeException cause) {
        var orderId = order == null ? null : order.getId();
        log.warn("Order {} failed, releasing the reserved stock", orderId, cause);

        var status = OrderStatus.CANCELLED;
        try {
            productClient.releaseProducts(products);
        } catch (RuntimeException e) {
            status = OrderStatus.COMPENSATION_FAILED;
            log.error("Could not release stock for order {}. Manual correction needed: {}", orderId, products, e);
        }

        if (order == null) {
            return;
        }
        try {
            order.setStatus(status);
            orderRepository.save(order);
        } catch (RuntimeException e) {
            log.error("Could not mark order {} as {}", orderId, status, e);
        }
    }

    private void publishConfirmation(OrderRequest orderRequest, Order order, CustomerResponse customer, List<PurchaseResponse> purchasedProduct) {
        try {
            //Send the order confirmation --> notification microservice (kafka)
            orderProducer.sendOrderConfirmation(
                new OrderConfirmation(
                    orderRequest.reference(),
                    order.getTotalAmount(),
                    orderRequest.paymentMethod(),
                    customer,
                    purchasedProduct
                )
            );
        } catch (RuntimeException e) {
            log.error("Order {} is confirmed but its confirmation could not be published", orderRequest.reference(), e);
        }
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
