package com.javanibble.customers;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.naming.Name;

import org.springframework.ldap.core.LdapTemplate;

/**
 * The same lookups as {@link CustomerDirectory}, written with the classic {@link LdapTemplate} (Module 2.5).
 * <p>
 * Most existing Spring LDAP code, and most tutorials, use this API. The mappers are the same; only the call shape
 * differs: {@code search(query, mapper)} returns a list, {@code searchForObject} expects exactly one result, and
 * {@code lookup(dn, mapper)} reads one entry by DN.
 */
public final class TemplateCustomerDirectory {

    private static final CustomerContextMapper MAPPER = new CustomerContextMapper();

    private final LdapTemplate ldapTemplate;

    public TemplateCustomerDirectory(LdapTemplate ldapTemplate) {
        this.ldapTemplate = Objects.requireNonNull(ldapTemplate, "ldapTemplate");
    }

    public Optional<Customer> findByUsername(String username) {
        List<Customer> matches = ldapTemplate.search(
            query().base("ou=customers").where("objectClass").is("inetOrgPerson").and("uid").is(username),
            MAPPER);
        return matches.stream().findFirst();  // no optional(): you pick the first result yourself
    }

    /** Exactly one match, or an exception: {@code EmptyResultDataAccessException} for none. */
    public Customer getByEmail(String email) {
        return ldapTemplate.searchForObject(
            query().base("ou=customers").where("mail").is(email),
            MAPPER);
    }

    public Customer lookup(Name dn) {
        return ldapTemplate.lookup(dn, MAPPER);
    }

    public List<CustomerSummary> summaries() {
        return ldapTemplate.search(
            query().base("ou=customers").where("objectClass").is("inetOrgPerson"),
            new CustomerAttributesMapper());
    }
}
