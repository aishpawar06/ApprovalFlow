package com.approvalflow.approvalflow.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtSecretValidatorTest {

    @Test
    void decode_acceptsValid32ByteSecret() {
        String secret = Base64.getEncoder().encodeToString(
                "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8));

        byte[] keyBytes = JwtSecretValidator.decode(secret);

        assertEquals(32, keyBytes.length);
    }

    @Test
    void decode_rejectsSecretShorterThan32Bytes() {
        String secret = Base64.getEncoder().encodeToString(
                "too-short-secret".getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> JwtSecretValidator.decode(secret));

        assertEquals(
                "Invalid JWT secret configuration: the Base64-decoded app.jwt.secret "
                        + "must contain at least 32 bytes (256 bits) for HS256",
                exception.getMessage());
    }

    @Test
    void decode_rejectsInvalidBase64() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> JwtSecretValidator.decode("not-valid-base64%%%"));

        assertEquals(
                "Invalid JWT secret configuration: app.jwt.secret must contain a valid Base64-encoded key",
                exception.getMessage());
    }
}
