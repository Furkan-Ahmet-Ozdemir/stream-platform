package com.opcd.user.service;

import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.service.AuditService;
import com.opcd.user.dto.*;
import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import com.opcd.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final String ENTITY_TYPE = "User";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        log.debug("Registering user with email: {}", request.email());

        if (userRepository.existsByEmailAndActiveTrue(request.email())) {
            log.warn("Registration failed - email already exists: {}", request.email());
            throw new IllegalArgumentException("Email already registered");
        }

        var user = new User(
                request.email(),
                passwordEncoder.encode(request.password()),
                request.name(),
                Role.USER
        );
        userRepository.save(user);

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.REGISTER, user.getEmail(), "User registered");
        log.info("User registered successfully: {}", user.getEmail());

        var token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getEmail(), user.getRole().name());
    }

    public AuthResponse login(LoginRequest request) {
        log.debug("Login attempt for email: {}", request.email());

        var user = userRepository.findByEmailAndActiveTrue(request.email())
                .orElseThrow(() -> {
                    log.warn("Login failed - user not found: {}", request.email());
                    return new IllegalArgumentException("Invalid credentials");
                });

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            log.warn("Login failed - invalid password for: {}", request.email());
            throw new IllegalArgumentException("Invalid credentials");
        }

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.LOGIN, user.getEmail(), "User logged in");
        log.info("User logged in: {}", user.getEmail());

        var token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getEmail(), user.getRole().name());
    }

    public UserResponse getProfile(String email) {
        log.debug("Fetching profile for: {}", email);
        var user = userRepository.findByEmailAndActiveTrue(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return UserResponse.from(user);
    }

    public List<UserResponse> getAllUsers() {
        log.debug("Fetching all active users");
        return userRepository.findAllByActiveTrue().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public void deactivateUser(Long id, String performedBy) {
        log.debug("Deactivating user id: {} by: {}", id, performedBy);
        var user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        user.setActive(false);
        userRepository.save(user);

        auditService.log(ENTITY_TYPE, id.toString(), Action.DELETE, performedBy, "User deactivated");
        log.info("User deactivated: id={} by={}", id, performedBy);
    }
}
