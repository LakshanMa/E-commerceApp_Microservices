package com.lakshan.order_service.order.client;

import java.util.Optional;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.lakshan.order_service.order.dto.CustomerResponse;

// dismiss404: an unknown customer comes back as an empty Optional instead of an exception
@FeignClient (name = "customer-service", url = "${application.config.customer-url}", dismiss404 = true)
public interface CustomerClient {

    @GetMapping ("/{customer-id}")
    Optional <CustomerResponse> findCustomerById(@PathVariable ("customer-id") String customerId);

}
