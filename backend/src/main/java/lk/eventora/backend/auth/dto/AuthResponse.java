package lk.eventora.backend.auth.dto;

import lk.eventora.backend.users.dto.UserResponse;

public record AuthResponse(String accessToken, String refreshToken, UserResponse user) {
}
