package com.opcd.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services")
public record ServiceProperties(
        String userServiceUrl,
        String catalogServiceUrl,
        String movieServiceHost,
        int movieServicePort
) {

    public ServiceProperties {
        if (userServiceUrl == null) userServiceUrl = "http://localhost:8081";
        if (catalogServiceUrl == null) catalogServiceUrl = "http://localhost:8082";
        if (movieServiceHost == null) movieServiceHost = "localhost";
        if (movieServicePort <= 0) movieServicePort = 50051;
    }
}
