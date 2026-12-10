package com.example.atlas.atlas_assist.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "atlas.security")
public record SecurityProperties(List<TenantToken> tenants) {

    public SecurityProperties {
        if (tenants == null || tenants.isEmpty()){
            throw new IllegalStateException("Configure at least one tenant token");
        }
    }
     public record TenantToken(String id, String token){}
}
