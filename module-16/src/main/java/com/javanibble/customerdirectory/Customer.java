package com.javanibble.customerdirectory;

import java.util.List;

/**
 * A customer as the API returns it: profile attributes from the entry, the country from its DN, and the segments
 * (groups) it is a member of.
 */
public record Customer(String username, String country, String fullName, String email, String language,
        List<String> segments) {

    public Customer {
        segments = List.copyOf(segments);
    }
}
