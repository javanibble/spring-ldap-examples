package com.javanibble.customers;

import java.util.Objects;

/**
 * The few customer fields a list screen needs, all read from the entry's own attributes (Module 2.1).
 *
 * @param username the {@code uid}
 * @param fullName the {@code cn}
 * @param email    the first {@code mail} value, or {@code null} when the entry has none
 */
public record CustomerSummary(String username, String fullName, String email) {

    public CustomerSummary {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(fullName, "fullName");
    }
}
