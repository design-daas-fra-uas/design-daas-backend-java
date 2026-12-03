package de.frauas.design.backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * SHA-256 of an opaque refresh token. Only the hash is stored, so a copy of the database
 * does not give anyone a usable token. The tokens are 256 random bits, so a plain fast hash is
 * enough (unlike passwords, they cannot be guessed from a dictionary).
 */
public final class TokenHasher {

    private TokenHasher() {
    }

    /** Returns the lower-case hex SHA-256 (64 characters) of the given token. */
    public static String sha256(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // every Java runtime has SHA-256
            throw new IllegalStateException(e);
        }
    }
}
