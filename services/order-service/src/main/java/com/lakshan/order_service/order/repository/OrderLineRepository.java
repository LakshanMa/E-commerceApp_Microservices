package com.lakshan.order_service.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lakshan.order_service.order.model.OrderLine;

/**
 * OrderLineRepository
 */
public interface OrderLineRepository extends JpaRepository<OrderLine, Integer> {

    List<OrderLine> findAllByOrderId(Integer orderId);

}
