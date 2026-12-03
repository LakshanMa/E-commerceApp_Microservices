package com.lakshan.order_service.order.client;

import java.util.Optional;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.lakshan.order_service.order.dto.CustomerResponse;

@FeignClient (name = "customer-service", url = "${application.config.customer-url}")
public interface CustomerClient {

    @GetMapping ("/{customer-id}")
    Optional <CustomerResponse> findCustomerById(@PathVariable ("customer-id") String customerId);

}
