package com.javanibble.module_14.section_01;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Checks a password against an OpenLDAP-style {@code {SSHA256}} value: base-64 of the SHA-256 digest of password
 * plus salt, followed by the salt. {@code encode} picks a new random salt every time, which is why an encoded value
 * never equals the stored one and only {@code matches} can check a password.
 */
final class Ssha256PasswordEncoder implements PasswordEncoder {

    private static final String PREFIX = "{SSHA256}";
    private static final int DIGEST_LENGTH = 32;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String encode(CharSequence rawPassword) {
        byte[] salt = new byte[8];
        random.nextBytes(salt);
        byte[] digest = digest(rawPassword, salt);
        byte[] value = Arrays.copyOf(digest, digest.length + salt.length);
        System.arraycopy(salt, 0, value, digest.length, salt.length);
        return PREFIX + Base64.getEncoder().encodeToString(value);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (encodedPassword == null || !encodedPassword.startsWith(PREFIX)) {
            return false;
        }
        byte[] decoded = Base64.getDecoder().decode(encodedPassword.substring(PREFIX.length()));
        byte[] digest = Arrays.copyOfRange(decoded, 0, DIGEST_LENGTH);
        byte[] salt = Arrays.copyOfRange(decoded, DIGEST_LENGTH, decoded.length);
        return MessageDigest.isEqual(digest, digest(rawPassword, salt));  // constant time: no timing hints
    }

    private static byte[] digest(CharSequence rawPassword, byte[] salt) {
        try {
            var sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            sha256.update(salt);
            return sha256.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
