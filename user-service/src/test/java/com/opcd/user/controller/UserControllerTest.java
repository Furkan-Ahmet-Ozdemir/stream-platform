package com.opcd.user.controller;

import com.opcd.user.config.JwtProperties;
import com.opcd.user.config.SecurityConfig;
import com.opcd.user.dto.UserResponse;
import com.opcd.user.service.JwtService;
import com.opcd.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtService.class, JwtProperties.class})
class UserControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private UserService userService;
    @MockitoBean private JwtService jwtService;

    @Test
    void getProfile_shouldReturn401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "test@mail.com", roles = "USER")
    void getProfile_shouldReturnUserProfile() throws Exception {
        var userResponse = new UserResponse(1L, "test@mail.com", "Test User", "USER");
        when(userService.getProfile("test@mail.com")).thenReturn(userResponse);

        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@mail.com"))
                .andExpect(jsonPath("$.name").value("Test User"));
    }

    @Test
    @WithMockUser(username = "admin@mail.com", roles = "ADMIN")
    void getAllUsers_shouldReturnUsersForAdmin() throws Exception {
        var users = List.of(
                new UserResponse(1L, "user1@mail.com", "User 1", "USER"),
                new UserResponse(2L, "user2@mail.com", "User 2", "USER")
        );
        when(userService.getAllUsers()).thenReturn(users);

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].email").value("user1@mail.com"));
    }

    @Test
    @WithMockUser(username = "user@mail.com", roles = "USER")
    void getAllUsers_shouldReturn403ForNonAdmin() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@mail.com", roles = "ADMIN")
    void deactivateUser_shouldReturn204ForAdmin() throws Exception {
        doNothing().when(userService).deactivateUser(eq(1L), eq("admin@mail.com"));

        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isNoContent());

        verify(userService).deactivateUser(1L, "admin@mail.com");
    }

    @Test
    @WithMockUser(username = "user@mail.com", roles = "USER")
    void deactivateUser_shouldReturn403ForNonAdmin() throws Exception {
        mockMvc.perform(delete("/api/users/1"))
                .andExpect(status().isForbidden());

        verify(userService, never()).deactivateUser(anyLong(), anyString());
    }
}
