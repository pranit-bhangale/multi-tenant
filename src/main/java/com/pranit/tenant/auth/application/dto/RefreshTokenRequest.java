package com.pranit.tenant.auth.application.dto;

import lombok.Builder;

/**
 * Optional request body for clients passing a refresh token outside HttpOnly cookies.
 */
@Builder
public record RefreshTokenRequest(
        String refreshToken
) {
}
