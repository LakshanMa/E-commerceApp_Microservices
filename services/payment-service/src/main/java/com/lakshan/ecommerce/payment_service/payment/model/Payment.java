package com.lakshan.ecommerce.payment_service.payment.model;

import java.math.BigDecimal;

import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter 
@AllArgsConstructor 
@NoArgsConstructor 
@Builder 
@Entity 
@EntityListeners (AuditingEntityListener.class)
@Table (name = "payment")
public class Payment {

    @Id 
    @GeneratedValue 
    private Integer id;
    private BigDecimal amount;
    @Enumerated (EnumType.STRING)
    private PaymentMethod paymentMethod;
    private Integer orderId;
}
