package com.fixforward.bookingjob.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** Supplies the synchronous HTTP client builder used for verified provider identity lookup. */
@Configuration(proxyBeanMethods = false)
public class ProviderIdentityClientConfiguration {
    @Bean
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
