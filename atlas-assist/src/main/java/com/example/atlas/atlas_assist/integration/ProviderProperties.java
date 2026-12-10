package com.example.atlas.atlas_assist.integration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "atlas.provider")
public record ProviderProperties(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {}
