package com.lakshan.order_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import feign.RequestTemplate;

class BearerTokenRelayTest {

    private final BearerTokenRelay relay = new BearerTokenRelay();
    private final RestTemplate restTemplate = new RestTemplateConfig().restTemplate(relay);
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsBearerToken() {
        incomingRequest("Bearer abc");
        server.expect(requestTo("/products")).andExpect(header("Authorization", "Bearer abc")).andRespond(withSuccess());
        var feignRequest = new RequestTemplate();

        restTemplate.getForEntity("/products", Void.class);
        relay.apply(feignRequest);

        server.verify();
        assertEquals(List.of("Bearer abc"), List.copyOf(feignRequest.headers().get("Authorization")));
    }

    @Test
    void doesNotForwardOtherCredentials() {
        incomingRequest("Basic abc");
        assertNothingForwarded();
    }

    @Test
    void sendsNoTokenWithoutIncomingRequest() {
        assertNothingForwarded();
    }

    private void assertNothingForwarded() {
        server.expect(requestTo("/products")).andExpect(headerDoesNotExist("Authorization")).andRespond(withSuccess());
        var feignRequest = new RequestTemplate();

        restTemplate.getForEntity("/products", Void.class);
        relay.apply(feignRequest);

        server.verify();
        assertFalse(feignRequest.headers().containsKey("Authorization"));
    }

    private void incomingRequest(String authorization) {
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", authorization);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
