package com.opcd.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opcd.user.config.JwtProperties;
import com.opcd.user.config.SecurityConfig;
import com.opcd.user.dto.AuthResponse;
import com.opcd.user.dto.LoginRequest;
import com.opcd.user.dto.RegisterRequest;
import com.opcd.user.service.JwtService;
import com.opcd.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtService.class, JwtProperties.class})
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private UserService userService;
    @MockitoBean private JwtService jwtService;

    @Test
    void register_shouldReturn200WithAuthResponse() throws Exception {
        var request = new RegisterRequest("test@mail.com", "password123", "Test User");
        var response = new AuthResponse("jwt-token", "test@mail.com", "USER");

        when(userService.register(any(RegisterRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.email").value("test@mail.com"))
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void register_shouldReturn500WhenEmailExists() throws Exception {
        var request = new RegisterRequest("existing@mail.com", "password", "User");

        when(userService.register(any(RegisterRequest.class)))
                .thenThrow(new IllegalArgumentException("Email already registered"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is5xxServerError());
    }

    @Test
    void login_shouldReturn200WithAuthResponse() throws Exception {
        var request = new LoginRequest("test@mail.com", "password123");
        var response = new AuthResponse("jwt-token", "test@mail.com", "USER");

        when(userService.login(any(LoginRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.email").value("test@mail.com"));
    }

    @Test
    void login_shouldReturn500WhenCredentialsInvalid() throws Exception {
        var request = new LoginRequest("test@mail.com", "wrongPassword");

        when(userService.login(any(LoginRequest.class)))
                .thenThrow(new IllegalArgumentException("Invalid credentials"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().is5xxServerError());
    }
}
