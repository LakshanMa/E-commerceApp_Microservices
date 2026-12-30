package com.lakshan.order_service.order.client;

import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.lakshan.order_service.exception.BusinessException;
import com.lakshan.order_service.order.dto.PurchaseRequest;
import com.lakshan.order_service.order.dto.PurchaseResponse;

import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class ProductClient {

    @Value ("${application.config.product-url}")
    private String productUrl;
    private final RestTemplate restTemplate;

    public List<PurchaseResponse> purchaseProducts(List<PurchaseRequest> requestBody) {
       HttpHeaders headers = new HttpHeaders();
       headers.set(CONTENT_TYPE, APPLICATION_JSON_VALUE);
       
       HttpEntity<List<PurchaseRequest>> requestEntity = new HttpEntity<>(requestBody, headers);
       ParameterizedTypeReference<List<PurchaseResponse>> responseType = new ParameterizedTypeReference<>() {};
       ResponseEntity<List<PurchaseResponse>> responseEntity = restTemplate.exchange(
        productUrl + "/purchase",
        POST,
        requestEntity,
        responseType
       );
        
       if (responseEntity.getStatusCode().isError()) {
            throw new BusinessException("Cannot purchase products:: " + responseEntity.getStatusCode());
        }
        
       return responseEntity.getBody();
        
    }

    /**
     * Compensates {@link #purchaseProducts(List)} by returning the quantities to stock.
     */
    public void releaseProducts(List<PurchaseRequest> requestBody) {
        restTemplate.postForEntity(productUrl + "/release", requestBody, Void.class);
    }
}
