package com.javanibble.accounts;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Hashes passwords into the {@code {SSHA256}} form that OpenLDAP and most directories store in {@code userPassword}
 * (Module 4.1).
 * <p>
 * The stored value is {@code {SSHA256}} followed by Base64 of {@code SHA-256(password + salt) + salt}, with a fresh
 * random 8-byte salt each time, so hashing the same password twice gives two different values. The application hashes
 * before it writes, so the clear-text password never reaches the directory, its logs or its replicas.
 */
public final class SshaPasswordHasher {

    public static final String PREFIX = "{SSHA256}";
    private static final int SALT_LENGTH = 8;
    private static final int DIGEST_LENGTH = 32;

    private final SecureRandom random = new SecureRandom();

    public String hash(String password) {
        Objects.requireNonNull(password, "password");
        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);
        return PREFIX + Base64.getEncoder().encodeToString(concat(digest(password, salt), salt));
    }

    /** Whether the clear-text password produces the stored hash, using the salt stored inside it. */
    public boolean matches(String password, String storedHash) {
        Objects.requireNonNull(password, "password");
        if (storedHash == null || !storedHash.startsWith(PREFIX)) {
            return false;
        }
        byte[] decoded = Base64.getDecoder().decode(storedHash.substring(PREFIX.length()));
        if (decoded.length != DIGEST_LENGTH + SALT_LENGTH) {
            return false;
        }
        byte[] salt = Arrays.copyOfRange(decoded, DIGEST_LENGTH, decoded.length);
        byte[] expected = Arrays.copyOfRange(decoded, 0, DIGEST_LENGTH);
        return MessageDigest.isEqual(expected, digest(password, salt));  // constant-time comparison
    }

    private static byte[] digest(String password, byte[] salt) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update(password.getBytes(StandardCharsets.UTF_8));
            sha256.update(salt);
            return sha256.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every JDK has SHA-256", e);
        }
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] both = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, both, first.length, second.length);
        return both;
    }
}
