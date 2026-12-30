package com.lakshan.order_service.order.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.exception.PaymentFailedException;
import com.lakshan.order_service.kafka.OrderConfirmation;
import com.lakshan.order_service.kafka.OrderProducer;
import com.lakshan.order_service.order.client.CustomerClient;
import com.lakshan.order_service.order.client.PaymentClient;
import com.lakshan.order_service.order.client.PaymentRequest;
import com.lakshan.order_service.order.client.ProductClient;
import com.lakshan.order_service.order.dto.CustomerResponse;
import com.lakshan.order_service.order.dto.OrderRequest;
import com.lakshan.order_service.order.dto.PaymentMethod;
import com.lakshan.order_service.order.dto.PurchaseRequest;
import com.lakshan.order_service.order.dto.PurchaseResponse;
import com.lakshan.order_service.order.mapper.OrderMapper;
import com.lakshan.order_service.order.model.Order;
import com.lakshan.order_service.order.model.OrderStatus;
import com.lakshan.order_service.order.repository.OrderRepository;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private CustomerClient customerClient;
    @Mock private ProductClient productClient;
    @Mock private OrderLineService orderLineService;
    @Mock private OrderProducer orderProducer;
    @Mock private PaymentClient paymentClient;

    private final List<PurchaseRequest> products = List.of(new PurchaseRequest(1, 2), new PurchaseRequest(51, 1));
    private final OrderRequest request =
        new OrderRequest("ORDER-1", PaymentMethod.CREDIT_CARD, "customer-1", products);
    // Status at the time of each save, because the same Order instance is saved more than once
    private final List<OrderStatus> savedStatuses = new ArrayList<>();
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, customerClient, productClient, new OrderMapper(),
            orderLineService, orderProducer, paymentClient);
        when(customerClient.findCustomerById("customer-1"))
            .thenReturn(Optional.of(new CustomerResponse("customer-1", "Alex", "Morgan", "alex@example.com")));
        lenient().when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(7);
            savedStatuses.add(order.getStatus());
            return order;
        });
    }

    @Test
    void confirmsOrderWhenEveryStepSucceeds() {
        assertEquals(7, orderService.createOrder(request));

        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED), savedStatuses);
        verify(orderProducer).sendOrderConfirmation(any());
        verify(productClient, never()).releaseProducts(any());
    }

    @Test
    void calculatesTotalFromProductPrices() {
        when(productClient.purchaseProducts(products)).thenReturn(List.of(
            new PurchaseResponse(1, "Keyboard", "Compact", new BigDecimal("99.99"), 2),
            new PurchaseResponse(51, "Mouse", "Wireless", new BigDecimal("19.50"), 1)));

        orderService.createOrder(request);

        var total = new BigDecimal("219.48");
        var payment = ArgumentCaptor.forClass(PaymentRequest.class);
        var confirmation = ArgumentCaptor.forClass(OrderConfirmation.class);
        verify(paymentClient).requestOrderPayment(payment.capture());
        verify(orderProducer).sendOrderConfirmation(confirmation.capture());
        assertEquals(total, payment.getValue().amount());
        assertEquals(total, confirmation.getValue().totalAmount());
    }

    @Test
    void releasesStockAndCancelsOrderWhenPaymentFails() {
        when(paymentClient.requestOrderPayment(any())).thenThrow(new IllegalStateException("payment down"));

        assertThrows(PaymentFailedException.class, () -> orderService.createOrder(request));

        verify(productClient).releaseProducts(products);
        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.CANCELLED), savedStatuses);
        verify(orderProducer, never()).sendOrderConfirmation(any());
    }

    @Test
    void releasesStockWhenOrderCannotBeSaved() {
        var failure = new IllegalStateException("database down");
        when(orderRepository.save(any(Order.class))).thenThrow(failure);

        assertSame(failure, assertThrows(IllegalStateException.class, () -> orderService.createOrder(request)));

        verify(productClient).releaseProducts(products);
        verify(paymentClient, never()).requestOrderPayment(any());
    }

    @Test
    void releasesStockAndCancelsOrderWhenOrderLineCannotBeSaved() {
        when(orderLineService.saveOrderLine(any())).thenThrow(new IllegalStateException("database down"));

        assertThrows(IllegalStateException.class, () -> orderService.createOrder(request));

        verify(productClient).releaseProducts(products);
        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.CANCELLED), savedStatuses);
        verify(paymentClient, never()).requestOrderPayment(any());
    }

    @Test
    void flagsOrderWhenStockCannotBeReleased() {
        when(paymentClient.requestOrderPayment(any())).thenThrow(new IllegalStateException("payment down"));
        doThrow(new IllegalStateException("product down")).when(productClient).releaseProducts(any());

        assertThrows(PaymentFailedException.class, () -> orderService.createOrder(request));

        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.COMPENSATION_FAILED), savedStatuses);
    }

    @Test
    void rejectsUnknownCustomerBeforeTouchingStock() {
        when(customerClient.findCustomerById("customer-1")).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> orderService.createOrder(request));

        verify(productClient, never()).purchaseProducts(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void doesNotCompensateWhenPurchaseFails() {
        when(productClient.purchaseProducts(any())).thenThrow(new IllegalStateException("out of stock"));

        assertThrows(IllegalStateException.class, () -> orderService.createOrder(request));

        verify(productClient, never()).releaseProducts(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void keepsConfirmedOrderWhenConfirmationCannotBePublished() {
        doThrow(new IllegalStateException("kafka down")).when(orderProducer).sendOrderConfirmation(any());

        assertEquals(7, orderService.createOrder(request));

        assertEquals(List.of(OrderStatus.PENDING, OrderStatus.CONFIRMED), savedStatuses);
        verify(productClient, never()).releaseProducts(any());
    }
}
