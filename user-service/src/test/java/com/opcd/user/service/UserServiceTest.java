package com.opcd.user.service;

import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.service.AuditService;
import com.opcd.user.dto.LoginRequest;
import com.opcd.user.dto.RegisterRequest;
import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import com.opcd.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuditService auditService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder, jwtService, auditService);
    }

    // --- Register Tests ---

    @Test
    void register_shouldCreateUserAndReturnToken() {
        var request = new RegisterRequest("test@mail.com", "password123", "Test User");

        when(userRepository.existsByEmailAndActiveTrue("test@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            var user = invocation.getArgument(0, User.class);
            // Simulate JPA setting ID
            var field = User.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(user, 1L);
            return user;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");

        var response = userService.register(request);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.email()).isEqualTo("test@mail.com");
        assertThat(response.role()).isEqualTo("USER");

        var userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("test@mail.com");
        assertThat(userCaptor.getValue().getPassword()).isEqualTo("encodedPassword");
        assertThat(userCaptor.getValue().getName()).isEqualTo("Test User");
        assertThat(userCaptor.getValue().getRole()).isEqualTo(Role.USER);

        verify(auditService).log(eq("User"), eq("1"), eq(Action.REGISTER), eq("test@mail.com"), anyString());
    }

    @Test
    void register_shouldThrowWhenEmailAlreadyExists() {
        var request = new RegisterRequest("existing@mail.com", "password", "User");
        when(userRepository.existsByEmailAndActiveTrue("existing@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email already registered");

        verify(userRepository, never()).save(any());
    }

    // --- Login Tests ---

    @Test
    void login_shouldReturnTokenForValidCredentials() {
        var request = new LoginRequest("test@mail.com", "password123");
        var user = createTestUser(1L, "test@mail.com", "encodedPw", "Test", Role.USER);

        when(userRepository.findByEmailAndActiveTrue("test@mail.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "encodedPw")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        var response = userService.login(request);

        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.email()).isEqualTo("test@mail.com");
        verify(auditService).log(eq("User"), eq("1"), eq(Action.LOGIN), eq("test@mail.com"), anyString());
    }

    @Test
    void login_shouldThrowWhenUserNotFound() {
        var request = new LoginRequest("unknown@mail.com", "password");
        when(userRepository.findByEmailAndActiveTrue("unknown@mail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.login(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid credentials");
    }

    @Test
    void login_shouldThrowWhenPasswordInvalid() {
        var request = new LoginRequest("test@mail.com", "wrongPassword");
        var user = createTestUser(1L, "test@mail.com", "encodedPw", "Test", Role.USER);

        when(userRepository.findByEmailAndActiveTrue("test@mail.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongPassword", "encodedPw")).thenReturn(false);

        assertThatThrownBy(() -> userService.login(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid credentials");
    }

    // --- GetProfile Tests ---

    @Test
    void getProfile_shouldReturnUserResponse() {
        var user = createTestUser(1L, "test@mail.com", "pw", "Test User", Role.USER);
        when(userRepository.findByEmailAndActiveTrue("test@mail.com")).thenReturn(Optional.of(user));

        var response = userService.getProfile("test@mail.com");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("test@mail.com");
        assertThat(response.name()).isEqualTo("Test User");
        assertThat(response.role()).isEqualTo("USER");
    }

    @Test
    void getProfile_shouldThrowWhenUserNotFound() {
        when(userRepository.findByEmailAndActiveTrue("unknown@mail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getProfile("unknown@mail.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found");
    }

    // --- GetAllUsers Tests ---

    @Test
    void getAllUsers_shouldReturnAllActiveUsers() {
        var users = List.of(
                createTestUser(1L, "user1@mail.com", "pw", "User 1", Role.USER),
                createTestUser(2L, "admin@mail.com", "pw", "Admin", Role.ADMIN)
        );
        when(userRepository.findAllByActiveTrue()).thenReturn(users);

        var result = userService.getAllUsers();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).email()).isEqualTo("user1@mail.com");
        assertThat(result.get(1).email()).isEqualTo("admin@mail.com");
    }

    @Test
    void getAllUsers_shouldReturnEmptyListWhenNoUsers() {
        when(userRepository.findAllByActiveTrue()).thenReturn(List.of());

        var result = userService.getAllUsers();

        assertThat(result).isEmpty();
    }

    // --- DeactivateUser Tests ---

    @Test
    void deactivateUser_shouldSetActiveToFalse() {
        var user = createTestUser(1L, "test@mail.com", "pw", "Test", Role.USER);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        userService.deactivateUser(1L, "admin@mail.com");

        assertThat(user.isActive()).isFalse();
        verify(userRepository).save(user);
        verify(auditService).log(eq("User"), eq("1"), eq(Action.DELETE), eq("admin@mail.com"), anyString());
    }

    @Test
    void deactivateUser_shouldThrowWhenUserNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deactivateUser(99L, "admin@mail.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found");
    }

    // --- Helper ---

    private User createTestUser(Long id, String email, String password, String name, Role role) {
        var user = new User(email, password, name, role);
        try {
            var idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(user, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return user;
    }
}
