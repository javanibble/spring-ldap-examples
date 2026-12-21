package com.javanibble.accounts;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * What a new customer fills in on the sign-up form (Module 4.1).
 * <p>
 * Usernames are restricted to lower-case letters, digits, dots and dashes, so they are safe in a DN and a filter
 * even before any escaping. The password is clear text here and is hashed by {@link CustomerAccounts} before it is
 * written.
 *
 * @param username  the future {@code uid}
 * @param givenName the {@code givenName}
 * @param surname   the {@code sn}
 * @param email     the {@code mail}
 * @param country   {@code NL} or {@code DE}, the branch the entry is created in
 * @param password  the clear-text password
 */
public record Registration(String username, String givenName, String surname, String email, String country,
                           String password) {

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9.-]{1,31}");

    public Registration {
        Objects.requireNonNull(username, "username");
        if (!USERNAME.matcher(username).matches()) {
            throw new IllegalArgumentException("Invalid username: " + username);
        }
        Objects.requireNonNull(givenName, "givenName");
        Objects.requireNonNull(surname, "surname");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(country, "country");
        Objects.requireNonNull(password, "password");
        if (password.length() < 8) {
            throw new IllegalArgumentException("A password needs at least 8 characters");
        }
    }

    public String fullName() {
        return givenName + " " + surname;
    }

    @Override
    public String toString() {
        return "Registration[username=" + username + ", country=" + country + ", password=***]";
    }
}
