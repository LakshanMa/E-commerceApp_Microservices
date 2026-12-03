package com.lakshan.order_service.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lakshan.order_service.order.model.Order;


public interface OrderRepository extends JpaRepository<Order, Integer> {

}
