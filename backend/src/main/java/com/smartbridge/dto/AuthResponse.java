package com.smartbridge.dto;

public record AuthResponse(
    String message,
    Long userId,
    String name,
    String email,
    String role,
    String token
) {}
