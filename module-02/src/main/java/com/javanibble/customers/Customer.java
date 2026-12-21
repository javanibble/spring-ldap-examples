package com.javanibble.customers;

import java.util.List;
import java.util.Objects;

/**
 * An Example Bank customer as the online banking app sees it – Module 2 production code.
 * <p>
 * {@code country} is not an attribute of the entry: it is the {@code c=} RDN of the entry's parent
 * ({@code uid=emma,c=NL,ou=customers}). Only a mapper that sees the DN can fill it in, which is the difference
 * between an {@code AttributesMapper} and a {@code ContextMapper} (Module 2.1). {@code emails} is a list because
 * {@code mail} is multi-valued.
 *
 * @param username the {@code uid}
 * @param fullName the {@code cn}
 * @param emails   every {@code mail} value, primary first
 * @param country  the ISO country code from the DN
 */
public record Customer(String username, String fullName, List<String> emails, String country) {

    public Customer {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(fullName, "fullName");
        emails = List.copyOf(emails);
        Objects.requireNonNull(country, "country");
    }

    public String primaryEmail() {
        return emails.isEmpty() ? null : emails.getFirst();
    }
}
