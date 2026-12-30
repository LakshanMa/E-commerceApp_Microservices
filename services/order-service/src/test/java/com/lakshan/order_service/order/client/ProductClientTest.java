package com.lakshan.order_service.order.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.order.dto.PurchaseRequest;

class ProductClientTest {

    @Test
    void passesOnTheReasonWhenPurchaseIsRejected() {
        var restTemplate = new RestTemplate();
        var productClient = new ProductClient(restTemplate);
        ReflectionTestUtils.setField(productClient, "productUrl", "/products");
        MockRestServiceServer.bindTo(restTemplate).build()
            .expect(requestTo("/products/purchase"))
            .andRespond(withBadRequest().body("not enough quantity"));

        var exception = assertThrows(BusinessException.class,
            () -> productClient.purchaseProducts(List.of(new PurchaseRequest(1, 100))));

        assertEquals("Cannot create order:: not enough quantity", exception.getMsg());
    }
}
