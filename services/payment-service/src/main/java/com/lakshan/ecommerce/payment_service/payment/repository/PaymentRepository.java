package com.lakshan.ecommerce.payment_service.payment.repository;

import com.lakshan.ecommerce.payment_service.payment.model.Payment;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * PaymentRepository
 */
public interface PaymentRepository extends JpaRepository<Payment, Integer> {

}
