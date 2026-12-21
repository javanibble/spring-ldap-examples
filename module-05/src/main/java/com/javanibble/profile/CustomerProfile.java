package com.javanibble.profile;

import java.util.List;
import java.util.Objects;

/**
 * The profile page of online banking: what a customer can see and change about themselves (Module 5).
 * <p>
 * {@code phone} and {@code language} are optional, so they may be {@code null}; {@code emails} is never {@code null},
 * only empty, which keeps the mapper honest about missing multi-valued attributes.
 *
 * @param username the {@code uid}
 * @param fullName the {@code cn}
 * @param emails   every {@code mail} value
 * @param phone    the {@code telephoneNumber}, or {@code null}
 * @param language the {@code preferredLanguage}, or {@code null}
 */
public record CustomerProfile(String username, String fullName, List<String> emails, String phone, String language) {

    public CustomerProfile {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(fullName, "fullName");
        emails = List.copyOf(emails);
    }
}
