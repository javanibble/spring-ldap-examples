package com.javanibble.customerdirectory;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * A registration request. The constructor checks the rules, so an invalid request never reaches the directory.
 */
public record RegisterCustomer(String username, String country, String givenName, String surname, String email,
        String password) {

    private static final Pattern USERNAME = Pattern.compile("[a-z][a-z0-9-]{2,30}");
    private static final Set<String> COUNTRIES = Set.of("NL", "DE");

    public RegisterCustomer {
        if (username == null || !USERNAME.matcher(username).matches()) {
            throw new IllegalArgumentException("username must be 3-31 lower-case letters, digits or hyphens");
        }
        if (!COUNTRIES.contains(country)) {
            throw new IllegalArgumentException("country must be one of " + COUNTRIES);
        }
        if (givenName == null || givenName.isBlank() || surname == null || surname.isBlank()) {
            throw new IllegalArgumentException("givenName and surname are required");
        }
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("email must be an e-mail address");
        }
        if (password == null || password.length() < 10) {
            throw new IllegalArgumentException("password needs at least 10 characters");
        }
    }

    @Override
    public String toString() {
        return "RegisterCustomer[username=" + username + ", country=" + country + ", password=***]";
    }
}
