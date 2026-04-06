package com.opcd.user.service;

import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.service.AuditService;
import com.opcd.user.dto.*;
import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import com.opcd.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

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
        if (userRepository.existsByEmailAndActiveTrue(request.email())) {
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

        var token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getEmail(), user.getRole().name());
    }

    public AuthResponse login(LoginRequest request) {
        var user = userRepository.findByEmailAndActiveTrue(request.email())
                .orElseThrow(() -> new IllegalArgumentException("Invalid credentials"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid credentials");
        }

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.LOGIN, user.getEmail(), "User logged in");

        var token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getEmail(), user.getRole().name());
    }

    public UserResponse getProfile(String email) {
        var user = userRepository.findByEmailAndActiveTrue(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return UserResponse.from(user);
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAllByActiveTrue().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public void deactivateUser(Long id, String performedBy) {
        var user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        user.setActive(false);
        userRepository.save(user);

        auditService.log(ENTITY_TYPE, id.toString(), Action.DELETE, performedBy, "User deactivated");
    }
}
