package com.lakshan.product_service.product.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lakshan.product_service.product.model.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Integer> {

   // Locked so that concurrent purchases and releases cannot overwrite each other's stock changes
   @Lock (LockModeType.PESSIMISTIC_WRITE)
   List<Product> findAllByIdInOrderById(List<Integer> productIds);

   @Modifying 
   @Query ("update Product p set p.availableQuantity = p.availableQuantity + :quantity where p.id = :id")
   int increaseStock(@Param ("id") Integer id, @Param ("quantity") double quantity);

}
