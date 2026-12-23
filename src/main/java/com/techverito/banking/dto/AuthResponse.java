package com.techverito.banking.dto;

public record AuthResponse(
        String token,
        String tokenType,
        String username
) {
    public static AuthResponse bearer(String token, String username) {
        return new AuthResponse(token, "Bearer", username);
    }
}
