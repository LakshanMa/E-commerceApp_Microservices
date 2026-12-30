package com.lakshan.order_service.order.client;

import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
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
       try {
            return restTemplate.exchange(
                productUrl + "/purchase",
                POST,
                requestEntity,
                responseType
            ).getBody();
        } catch (HttpClientErrorException.BadRequest e) {
            // The product service rejected the purchase, for example because of insufficient stock
            throw new BusinessException("Cannot create order:: " + e.getResponseBodyAsString());
        }
    }

    /**
     * Compensates {@link #purchaseProducts(List)} by returning the quantities to stock.
     */
    public void releaseProducts(List<PurchaseRequest> requestBody) {
        restTemplate.postForEntity(productUrl + "/release", requestBody, Void.class);
    }
}
