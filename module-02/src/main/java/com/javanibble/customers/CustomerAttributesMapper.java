package com.javanibble.customers;

import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;

import org.springframework.ldap.core.AttributesMapper;

/**
 * Maps a search result's attributes to a {@link CustomerSummary} (Module 2.1).
 * <p>
 * An {@link AttributesMapper} gets the raw JNDI {@link Attributes} and nothing else: no DN, so no country.
 * Reading a value is two steps ({@code get("cn")} then {@code get()}), a missing attribute is {@code null} rather
 * than an exception, and the method may throw the checked {@link NamingException}, which Spring LDAP translates.
 */
public final class CustomerAttributesMapper implements AttributesMapper<CustomerSummary> {

    @Override
    public CustomerSummary mapFromAttributes(Attributes attributes) throws NamingException {
        Attribute mail = attributes.get("mail");  // null when the entry has no mail, or it was not requested
        return new CustomerSummary(
            (String) attributes.get("uid").get(),
            (String) attributes.get("cn").get(),
            mail == null ? null : (String) mail.get());  // get() returns the FIRST value only
    }
}
