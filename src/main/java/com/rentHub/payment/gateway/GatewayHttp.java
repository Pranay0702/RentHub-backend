package com.rentHub.payment.gateway;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** HTTP client for payment providers. Gives up quickly, so a slow provider does not keep the student waiting. */
final class GatewayHttp {

    private GatewayHttp() {}

    static RestClient create() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory).build();
    }
}
