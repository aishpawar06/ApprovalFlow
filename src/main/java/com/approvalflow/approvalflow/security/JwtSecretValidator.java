package com.approvalflow.approvalflow.security;

import java.util.Base64;

public final class JwtSecretValidator {

    private static final int HS256_MINIMUM_KEY_BYTES = 32;

    private JwtSecretValidator() {
    }

    public static byte[] decode(String encodedSecret) {
        if (encodedSecret == null || encodedSecret.isBlank()) {
            throw invalidBase64Exception();
        }

        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(encodedSecret);
        } catch (IllegalArgumentException exception) {
            throw invalidBase64Exception();
        }

        if (keyBytes.length < HS256_MINIMUM_KEY_BYTES) {
            throw new IllegalArgumentException(
                    "Invalid JWT secret configuration: the Base64-decoded app.jwt.secret "
                            + "must contain at least 32 bytes (256 bits) for HS256");
        }

        return keyBytes;
    }

    private static IllegalArgumentException invalidBase64Exception() {
        return new IllegalArgumentException(
                "Invalid JWT secret configuration: app.jwt.secret must contain a valid Base64-encoded key");
    }
}
