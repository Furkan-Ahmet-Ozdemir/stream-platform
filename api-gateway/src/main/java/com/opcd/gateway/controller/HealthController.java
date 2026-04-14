package com.opcd.gateway.controller;

import com.opcd.gateway.config.ServiceProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final RestClient userServiceClient;
    private final ServiceProperties properties;

    public HealthController(ServiceProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.userServiceClient = restClientBuilder
                .baseUrl(properties.userServiceUrl())
                .build();
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("gateway", "UP");
        status.put("userService", checkUserService());
        status.put("movieService", checkMovieService());
        return ResponseEntity.ok(status);
    }

    private Map<String, Object> checkUserService() {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            userServiceClient.get()
                    .uri("/actuator/health")
                    .retrieve()
                    .toBodilessEntity();
            result.put("status", "UP");
            result.put("url", properties.userServiceUrl());
        } catch (Exception e) {
            result.put("status", "DOWN");
            result.put("url", properties.userServiceUrl());
            result.put("error", e.getMessage());
        }
        return result;
    }

    private Map<String, Object> checkMovieService() {
        Map<String, Object> result = new LinkedHashMap<>();
        try (Socket socket = new Socket()) {
            socket.connect(
                    new InetSocketAddress(properties.movieServiceHost(), properties.movieServicePort()),
                    2000
            );
            result.put("status", "UP");
        } catch (Exception e) {
            result.put("status", "DOWN");
            result.put("error", e.getMessage());
        }
        result.put("host", properties.movieServiceHost());
        result.put("port", properties.movieServicePort());
        return result;
    }
}
