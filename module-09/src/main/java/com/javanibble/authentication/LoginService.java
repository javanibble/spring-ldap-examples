package com.javanibble.authentication;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Online banking login with a lockout after {@value #MAX_ATTEMPTS} failed attempts in a row (Module 9.3).
 * <p>
 * The failure counter lives in memory to keep the lab small. In production the directory keeps it: OpenLDAP's
 * {@code ppolicy} overlay counts failures in {@code pwdFailureTime} and locks the account with
 * {@code pwdAccountLockedTime}, so every application server sees the same count.
 */
public final class LoginService {

    public static final int MAX_ATTEMPTS = 5;

    private final CustomerAuthenticator authenticator;
    private final Map<String, Integer> failures = new ConcurrentHashMap<>();

    public LoginService(CustomerAuthenticator authenticator) {
        this.authenticator = Objects.requireNonNull(authenticator, "authenticator");
    }

    public LoginResult login(String username, String password) {
        Objects.requireNonNull(username, "username");
        if (isLockedOut(username)) {
            return new LoginResult.LockedOut();  // no bind at all: the password is not even checked
        }
        var customer = authenticator.signIn(username, password);
        if (customer.isPresent()) {
            failures.remove(username);  // a success resets the count
            return new LoginResult.Success(customer.get());
        }
        int failed = failures.merge(username, 1, Integer::sum);  // unknown usernames count too: no enumeration
        return failed >= MAX_ATTEMPTS ? new LoginResult.LockedOut() : new LoginResult.Failed(MAX_ATTEMPTS - failed);
    }

    public boolean isLockedOut(String username) {
        return failures.getOrDefault(username, 0) >= MAX_ATTEMPTS;
    }

    /** What the help desk does after checking who is calling. */
    public void unlock(String username) {
        failures.remove(username);
    }
}
