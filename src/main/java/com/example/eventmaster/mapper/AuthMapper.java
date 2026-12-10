package com.example.eventmaster.mapper;

import com.example.eventmaster.dto.response.authentication.AuthResponse;
import com.example.eventmaster.security.RefreshTokenStore.IssuedRefreshToken;

/** Issued tokens to the login/refresh response. */
public final class AuthMapper {
    public static final String TOKEN_TYPE = "Bearer";

    private AuthMapper() {
    }

    public static AuthResponse toAuthResponse(String accessToken, long accessTtlSeconds,
                                              IssuedRefreshToken refreshToken, long refreshTtlSeconds) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.token())
                .tokenType(TOKEN_TYPE)
                .expiresIn(accessTtlSeconds)
                .refreshExpiresIn(refreshTtlSeconds)
                .build();
    }
}
