package com.javanibble.customers;

import java.util.List;

import javax.naming.ldap.LdapName;

import org.springframework.ldap.core.ContextMapper;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.support.LdapUtils;

/**
 * Maps a search result to a full {@link Customer} (Module 2.1).
 * <p>
 * A {@link ContextMapper} receives a {@link DirContextOperations} (a {@code DirContextAdapter}): typed getters such as
 * {@code getStringAttribute} and {@code getStringAttributes}, plus the entry's DN, so the country can be read from
 * the {@code c=} RDN. This is the mapper to reach for by default; Module 5 covers the adapter in depth.
 */
public final class CustomerContextMapper implements ContextMapper<Customer> {

    @Override
    public Customer mapFromContext(Object context) {
        var entry = (DirContextOperations) context;
        LdapName dn = LdapUtils.newLdapName(entry.getDn());  // relative to the base: uid=emma,c=NL,ou=customers
        String[] emails = entry.getStringAttributes("mail");  // every value, or null when there are none
        return new Customer(
            entry.getStringAttribute("uid"),
            entry.getStringAttribute("cn"),
            emails == null ? List.of() : List.of(emails),
            LdapUtils.getStringValue(dn, "c"));  // the value of the c= RDN in the DN
    }
}
