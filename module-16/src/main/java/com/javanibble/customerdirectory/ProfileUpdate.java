package com.javanibble.customerdirectory;

/**
 * A profile change: {@code null} leaves an attribute as it is.
 */
public record ProfileUpdate(String email, String language) {
}
