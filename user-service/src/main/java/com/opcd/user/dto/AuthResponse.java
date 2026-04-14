package com.opcd.user.dto;

public record AuthResponse(String token, String refreshToken, String email, String role) {}
