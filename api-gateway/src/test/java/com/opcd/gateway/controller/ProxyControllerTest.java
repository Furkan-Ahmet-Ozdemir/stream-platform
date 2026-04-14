package com.opcd.gateway.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "services.user-service-url=http://localhost:19081"
})
@AutoConfigureMockMvc
class ProxyControllerTest {

    private static final String TEST_SECRET = "test-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-testing";

    @Autowired
    private MockMvc mockMvc;

    private ServerSocket mockServer;
    private ExecutorService executor;

    @BeforeEach
    void setUp() throws IOException {
        mockServer = new ServerSocket(19081);
        executor = Executors.newSingleThreadExecutor();
    }

    @AfterEach
    void tearDown() throws IOException {
        if (mockServer != null && !mockServer.isClosed()) {
            mockServer.close();
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private String generateTestJwt(String email, String role, Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .claim("userId", userId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 900000))
                .signWith(key)
                .compact();
    }

    private void stubResponse(int statusCode, String body) {
        executor.submit(() -> {
            try (Socket client = mockServer.accept()) {
                byte[] request = new byte[4096];
                client.getInputStream().read(request);

                String response = "HTTP/1.1 " + statusCode + " OK\r\n" +
                        "Content-Type: application/json\r\n" +
                        "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n" +
                        "\r\n" +
                        body;

                OutputStream out = client.getOutputStream();
                out.write(response.getBytes(StandardCharsets.UTF_8));
                out.flush();
            } catch (IOException ignored) {
            }
        });
    }

    @Test
    void proxyPostRegister_forwardsAndReturnsResponse() throws Exception {
        String responseBody = "{\"token\":\"jwt-token\",\"username\":\"testuser\"}";
        stubResponse(200, responseBody);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"testuser\",\"password\":\"pass123\",\"email\":\"test@test.com\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json(responseBody));
    }

    @Test
    void proxyPostLogin_forwardsAndReturnsResponse() throws Exception {
        String responseBody = "{\"token\":\"jwt-token\"}";
        stubResponse(200, responseBody);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"testuser\",\"password\":\"pass123\"}"))
                .andExpect(status().isOk())
                .andExpect(content().json(responseBody));
    }

    @Test
    void proxyGetUsersMe_forwardsAuthorizationHeader() throws Exception {
        String responseBody = "{\"id\":1,\"username\":\"testuser\"}";
        stubResponse(200, responseBody);
        String jwt = generateTestJwt("testuser@mail.com", "USER", 1L);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(content().json(responseBody));
    }

    @Test
    void proxyGetUsers_returnsListFromUserService() throws Exception {
        String responseBody = "[{\"id\":1,\"username\":\"admin\"}]";
        stubResponse(200, responseBody);
        String jwt = generateTestJwt("admin@mail.com", "ADMIN", 1L);

        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(content().json(responseBody));
    }

    @Test
    void proxyDeleteUser_forwardsDeleteRequest() throws Exception {
        stubResponse(204, "");
        String jwt = generateTestJwt("admin@mail.com", "ADMIN", 1L);

        mockMvc.perform(delete("/api/users/1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isNoContent());
    }

    @Test
    void proxy_returnsUnauthorizedWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void proxy_returnsBadGatewayWhenServiceDown() throws Exception {
        mockServer.close();
        String jwt = generateTestJwt("testuser@mail.com", "USER", 1L);

        mockMvc.perform(get("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isBadGateway());
    }
}
