package com.example.eventmaster.dto.response.authentication;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Payload of /auth/login and /auth/refresh. */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {
    /** JWT to send as {@code Authorization: Bearer <accessToken>}. */
    private String accessToken;
    /** Opaque token for /auth/refresh and /auth/logout. Works once; each refresh returns a new one. */
    private String refreshToken;
    private String tokenType;
    /** Seconds until the access token expires. */
    private long expiresIn;
    /** Seconds until the refresh token expires. */
    private long refreshExpiresIn;
}
