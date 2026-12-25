package com.tomato.tomato_live.auth;

public record LoginResponse(
        Long userId,
        String name,
        String email,
        String role,
        String token,
        String message
) {}