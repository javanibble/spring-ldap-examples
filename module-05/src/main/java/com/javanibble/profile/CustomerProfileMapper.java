package com.javanibble.profile;

import java.util.List;

import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.support.AbstractContextMapper;

/**
 * Maps an entry to a {@link CustomerProfile} (Module 5.1).
 * <p>
 * {@link AbstractContextMapper} does the cast from {@code Object} to {@link DirContextOperations}, so the mapping
 * method reads like the entry itself: typed getters that return {@code null} for a missing attribute instead of
 * throwing.
 */
public final class CustomerProfileMapper extends AbstractContextMapper<CustomerProfile> {

    @Override
    protected CustomerProfile doMapFromContext(DirContextOperations entry) {
        String[] emails = entry.getStringAttributes("mail");
        return new CustomerProfile(
            entry.getStringAttribute("uid"),
            entry.getStringAttribute("cn"),
            emails == null ? List.of() : List.of(emails),
            entry.getStringAttribute("telephoneNumber"),
            entry.getStringAttribute("preferredLanguage"));
    }
}
