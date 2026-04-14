package com.opcd.gateway.controller;

import com.opcd.gateway.config.ServiceProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Enumeration;

@RestController
public class ProxyController {

    private final RestClient userServiceClient;
    private final RestClient catalogServiceClient;

    public ProxyController(ServiceProperties properties, RestClient.Builder restClientBuilder) {
        this.userServiceClient = restClientBuilder.clone()
                .baseUrl(properties.userServiceUrl())
                .build();
        this.catalogServiceClient = restClientBuilder.clone()
                .baseUrl(properties.catalogServiceUrl())
                .build();
    }

    @RequestMapping(value = "/api/auth/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyAuth(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(userServiceClient, request, body);
    }

    @RequestMapping(value = "/api/users/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyUsers(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(userServiceClient, request, body);
    }

    @RequestMapping(value = "/api/users", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyUsersRoot(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(userServiceClient, request, body);
    }

    @RequestMapping(value = "/api/movies/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyMovies(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(catalogServiceClient, request, body);
    }

    @RequestMapping(value = "/api/movies", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyMoviesRoot(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(catalogServiceClient, request, body);
    }

    @RequestMapping(value = "/api/categories/**", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyCategories(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(catalogServiceClient, request, body);
    }

    @RequestMapping(value = "/api/categories", method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
    public ResponseEntity<byte[]> proxyCategoriesRoot(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        return forward(catalogServiceClient, request, body);
    }

    private ResponseEntity<byte[]> forward(RestClient client, HttpServletRequest request, byte[] body) {
        String path = request.getRequestURI();
        String query = request.getQueryString();
        String targetUri = query != null ? path + "?" + query : path;

        HttpHeaders headers = extractHeaders(request);
        HttpMethod method = HttpMethod.valueOf(request.getMethod());

        try {
            RestClient.RequestBodySpec spec = client.method(method)
                    .uri(targetUri)
                    .headers(h -> h.addAll(headers));

            if (body != null && body.length > 0) {
                spec.body(body);
            }

            return spec.exchange((req, res) -> {
                byte[] responseBody = res.getBody().readAllBytes();
                HttpHeaders responseHeaders = new HttpHeaders();
                responseHeaders.addAll(res.getHeaders());
                responseHeaders.remove(HttpHeaders.TRANSFER_ENCODING);
                return ResponseEntity
                        .status(res.getStatusCode())
                        .headers(responseHeaders)
                        .body(responseBody);
            });
        } catch (RestClientResponseException e) {
            return ResponseEntity
                    .status(e.getStatusCode())
                    .body(e.getResponseBodyAsByteArray());
        } catch (Exception e) {
            return ResponseEntity
                    .status(502)
                    .body(("{\"error\":\"Bad Gateway\",\"message\":\"" + e.getMessage() + "\"}").getBytes());
        }
    }

    private HttpHeaders extractHeaders(HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            String lowerName = name.toLowerCase();
            if (lowerName.equals("host") || lowerName.equals("connection") || lowerName.equals("content-length")) {
                continue;
            }
            Enumeration<String> values = request.getHeaders(name);
            while (values.hasMoreElements()) {
                headers.add(name, values.nextElement());
            }
        }
        return headers;
    }
}
