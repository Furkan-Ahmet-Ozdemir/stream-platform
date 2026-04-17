package com.opcd.user.service;

import com.opcd.common.entity.AuditHistory.Action;
import com.opcd.common.service.AuditService;
import com.opcd.user.dto.*;
import com.opcd.user.entity.RefreshToken;
import com.opcd.user.entity.Role;
import com.opcd.user.entity.User;
import com.opcd.user.repository.RefreshTokenRepository;
import com.opcd.user.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.opcd.user.event.EventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final String ENTITY_TYPE = "User";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_DURATION_MINUTES = 15;
    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$");

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final EventPublisher eventPublisher;
    private final Counter userRegistrationsCounter;
    private final Counter userLoginsCounter;
    private final Counter failedLoginsCounter;

    public UserService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, AuditService auditService,
                       EventPublisher eventPublisher, Counter userRegistrationsCounter,
                       Counter userLoginsCounter, Counter failedLoginsCounter) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.userRegistrationsCounter = userRegistrationsCounter;
        this.userLoginsCounter = userLoginsCounter;
        this.failedLoginsCounter = failedLoginsCounter;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        log.debug("Registering user with email: {}", request.email());

        if (userRepository.existsByEmailAndActiveTrue(request.email())) {
            log.warn("Registration failed - email already exists: {}", request.email());
            throw new IllegalArgumentException("Email already registered");
        }

        validatePasswordStrength(request.password());

        var user = new User(
                request.email(),
                passwordEncoder.encode(request.password()),
                request.name(),
                Role.USER
        );
        userRepository.save(user);

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.REGISTER, user.getEmail(), "User registered");
        log.info("User registered successfully: {}", user.getEmail());

        eventPublisher.publishUserRegistered(user.getId(), user.getEmail());
        userRegistrationsCounter.increment();

        return createAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        log.debug("Login attempt for email: {}", request.email());

        var user = userRepository.findByEmailAndActiveTrue(request.email())
                .orElseThrow(() -> {
                    log.warn("Login failed - user not found: {}", request.email());
                    return new IllegalArgumentException("Invalid credentials");
                });

        if (user.isLocked()) {
            log.warn("Login failed - account locked: {}", request.email());
            throw new IllegalArgumentException("Account is locked. Try again after " + user.getLockedUntil());
        }

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            handleFailedLogin(user);
            failedLoginsCounter.increment();
            throw new IllegalArgumentException("Invalid credentials");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.LOGIN, user.getEmail(), "User logged in");
        log.info("User logged in: {}", user.getEmail());

        eventPublisher.publishUserLogin(user.getId(), user.getEmail());
        userLoginsCounter.increment();

        return createAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        var refreshToken = refreshTokenRepository.findByTokenAndRevokedFalse(request.refreshToken())
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

        if (refreshToken.isExpired()) {
            refreshToken.setRevoked(true);
            refreshTokenRepository.save(refreshToken);
            throw new IllegalArgumentException("Refresh token expired");
        }

        var user = userRepository.findById(refreshToken.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!user.isActive()) {
            throw new IllegalArgumentException("User account is deactivated");
        }

        refreshToken.setRevoked(true);
        refreshTokenRepository.save(refreshToken);

        return createAuthResponse(user);
    }

    @Transactional
    public void logout(String refreshTokenStr) {
        refreshTokenRepository.findByTokenAndRevokedFalse(refreshTokenStr)
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                });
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

        refreshTokenRepository.revokeAllByUserId(id);

        auditService.log(ENTITY_TYPE, id.toString(), Action.DELETE, performedBy, "User deactivated");
        log.info("User deactivated: id={} by={}", id, performedBy);
    }

    @Transactional
    public void changePassword(String email, String oldPassword, String newPassword) {
        var user = userRepository.findByEmailAndActiveTrue(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        validatePasswordStrength(newPassword);

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        refreshTokenRepository.revokeAllByUserId(user.getId());

        auditService.log(ENTITY_TYPE, user.getId().toString(), Action.UPDATE, email, "Password changed");
        log.info("Password changed for user: {}", email);
    }

    private AuthResponse createAuthResponse(User user) {
        var accessToken = jwtService.generateToken(user);
        var refreshTokenStr = jwtService.generateRefreshToken();

        var refreshToken = new RefreshToken(
                refreshTokenStr,
                user.getId(),
                LocalDateTime.now().plusNanos(jwtService.getRefreshTokenExpirationMs() * 1_000_000)
        );
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(accessToken, refreshTokenStr, user.getEmail(), user.getRole().name());
    }

    private void handleFailedLogin(User user) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_DURATION_MINUTES));
            log.warn("Account locked due to {} failed attempts: {}", attempts, user.getEmail());
        }

        userRepository.save(user);
        log.warn("Failed login attempt {} for: {}", attempts, user.getEmail());
    }

    private void validatePasswordStrength(String password) {
        if (!PASSWORD_PATTERN.matcher(password).matches()) {
            throw new IllegalArgumentException(
                    "Password must be at least 8 characters with uppercase, lowercase, and digit");
        }
    }
}
