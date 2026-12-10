package com.example.atlas.atlas_assist.security;

import com.example.atlas.atlas_assist.common.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class TokenAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(TokenAuthFilter.class);
    private static final String BEARER = "Bearer ";
    private static final List<String> OPEN_PREFIXES = List.of("/actuator/health", "/swagger-ui", "/v3/api-docs");

    private final SecurityProperties properties;
    private final ObjectMapper objectMapper;

    public TokenAuthFilter(SecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return OPEN_PREFIXES.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        Optional<String> tenantId = resolveTenant(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (tenantId.isEmpty()) {
            log.warn("Rejected request without a valid bearer token: {} {}",
                    request.getMethod(), request.getRequestURI());
            writeUnauthorized(request, response);
            return;
        }
        TenantContext.set(tenantId.get());
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private Optional<String> resolveTenant(String header) {
        if (header == null || !header.startsWith(BEARER)) {
            return Optional.empty();
        }
        byte[] presented = header.substring(BEARER.length()).trim().getBytes(StandardCharsets.UTF_8);
        for (SecurityProperties.TenantToken candidate : properties.tenants()) {
            byte[] expected = candidate.token().getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(presented, expected)) {
                return Optional.of(candidate.id());
            }
        }
        return Optional.empty();
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(
                Instant.now(), 401, "Unauthorized",
                "Missing or invalid bearer token", request.getRequestURI()));
    }
}
