package com.approvalflow.approvalflow.dto;

/**
 * Response DTO containing the issued access token and its lifetime.
 */
public class AuthResponse {

    private final String accessToken;
    private final String tokenType;
    private final long expiresInMillis;

    public AuthResponse(String accessToken, long expiresInMillis) {
        this.accessToken = accessToken;
        this.tokenType = "Bearer";
        this.expiresInMillis = expiresInMillis;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public long getExpiresInMillis() {
        return expiresInMillis;
    }
}
