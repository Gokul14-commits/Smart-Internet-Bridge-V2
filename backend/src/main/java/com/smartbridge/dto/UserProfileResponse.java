package com.smartbridge.dto;

public record UserProfileResponse(
    Long id,
    String name,
    String email,
    String role
) {}
