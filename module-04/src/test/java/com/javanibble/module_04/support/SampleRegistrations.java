package com.javanibble.module_04.support;

import com.javanibble.accounts.Registration;

/**
 * Ready-made sign-up forms for tests: {@link #noah()} is a valid new Dutch customer; the other factories vary one
 * field.
 */
public final class SampleRegistrations {

    private SampleRegistrations() {
    }

    /** Noah Visser, {@code noah@example.nl}, NL, password {@code Noah-2026!}. */
    public static Registration noah() {
        return new Registration("noah", "Noah", "Visser", "noah@example.nl", "NL", "Noah-2026!");
    }

    /** The same form with another username. */
    public static Registration noahAs(String username) {
        return new Registration(username, "Noah", "Visser", "noah@example.nl", "NL", "Noah-2026!");
    }

    /** A form whose username is already taken in NL. */
    public static Registration secondEmma() {
        return new Registration("emma", "Emma", "Smit", "emma.smit@example.nl", "NL", "Emma-Smit-1");
    }
}
