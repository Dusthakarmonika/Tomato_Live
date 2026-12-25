package com.tomato.tomato_live.auth;


public record RegistrationResponse(
    Long userId, 
    String name, 
    String email, 
    String role, 
    String message) {
}
