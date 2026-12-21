package com.javanibble.authentication;

import java.util.Objects;

/**
 * The customer behind a successful login: what online banking shows after sign-in.
 *
 * @param username the {@code uid}
 * @param fullName the {@code cn}
 * @param language the {@code preferredLanguage}, or {@code null} when not set
 */
public record SignedInCustomer(String username, String fullName, String language) {

    public SignedInCustomer {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(fullName, "fullName");
    }
}
