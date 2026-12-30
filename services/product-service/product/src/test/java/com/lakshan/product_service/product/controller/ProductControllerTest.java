package com.lakshan.product_service.product.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.lakshan.product_service.handler.GlobalExceptionHandler;
import com.lakshan.product_service.product.service.ProductService;

class ProductControllerTest {

    @ParameterizedTest
    @CsvSource({"purchase,0", "purchase,-1", "release,0", "release,-1"})
    void rejectsNonPositiveQuantity(String operation, int quantity) throws Exception {
        var productService = mock(ProductService.class);

        MockMvcBuilders.standaloneSetup(new ProductController(productService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build()
            .perform(post("/api/v1/products/" + operation).contentType(MediaType.APPLICATION_JSON).content("""
                [{"productId": 1, "quantity": 1}, {"productId": 51, "quantity": %d}]
                """.formatted(quantity)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['[1].quantity']").value("Quantity should be positive"));

        verifyNoInteractions(productService);
    }
}
