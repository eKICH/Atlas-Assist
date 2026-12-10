package com.example.atlas.atlas_assist.integration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class ProviderClientConfig {

    @Bean
    RestClient providerRestClient(RestClient.Builder builder, ProviderProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeoutMs());
        factory.setReadTimeout(properties.readTimeoutMs());
        return builder.baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }
}
