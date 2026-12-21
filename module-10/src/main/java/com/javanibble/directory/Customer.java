package com.javanibble.directory;

import java.util.Objects;

/**
 * An Example Bank customer as the tests of Module 10 see it.
 *
 * @param username the {@code uid}
 * @param fullName the {@code cn}
 * @param country  {@code NL} or {@code DE}, from the {@code c=} branch the entry sits in
 */
public record Customer(String username, String fullName, String country) {

    public Customer {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(fullName, "fullName");
        Objects.requireNonNull(country, "country");
    }
}
