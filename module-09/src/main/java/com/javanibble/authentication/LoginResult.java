package com.javanibble.authentication;

/**
 * The outcome of {@link LoginService#login}: a sealed type, so callers must handle every case (Module 9.3).
 */
public sealed interface LoginResult {

    /** The password was right. */
    record Success(SignedInCustomer customer) implements LoginResult {
    }

    /** Wrong username or password; deliberately the same answer for both. */
    record Failed(int attemptsLeft) implements LoginResult {
    }

    /** Too many failures: no password is checked until the account is unlocked. */
    record LockedOut() implements LoginResult {
    }
}
