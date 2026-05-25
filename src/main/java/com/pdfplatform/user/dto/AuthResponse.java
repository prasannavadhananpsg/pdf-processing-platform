package com.pdfplatform.user.dto;

import java.util.UUID;

public record AuthResponse(
        String token,
        String type,
        UUID userId,
        String email
) {
    public static AuthResponse of(String token, UUID userId, String email) {
        return new AuthResponse(token, "Bearer", userId, email);
    }
}
