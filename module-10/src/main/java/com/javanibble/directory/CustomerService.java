package com.javanibble.directory;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.naming.Name;
import javax.naming.directory.Attributes;

import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.core.AttributesMapper;
import org.springframework.ldap.core.ContextMapper;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * The customer operations of Modules 2 to 9 in one small service: the code under test in Module 10.
 * <p>
 * It reads, writes, moves and authenticates, so the tests can show that each way of starting a test directory
 * (Module 10.1 to 10.5) supports all of it, and that writes must be undone between tests (Module 10.3). It uses
 * {@link LdapTemplate} because that is the bean Spring Boot's {@code @DataLdapTest} slice provides (Module 10.4).
 */
public final class CustomerService {

    private final LdapTemplate ldapTemplate;

    public CustomerService(LdapTemplate ldapTemplate) {
        this.ldapTemplate = Objects.requireNonNull(ldapTemplate, "ldapTemplate");
    }

    static Name customerDn(String country, String username) {
        return LdapNameBuilder.newInstance("ou=customers").add("c", country).add("uid", username).build();
    }

    public Optional<Customer> findByUsername(String username) {
        ContextMapper<Customer> toCustomer = (Object context) -> {
            var entry = (DirContextOperations) context;
            return new Customer(entry.getStringAttribute("uid"), entry.getStringAttribute("cn"),
                LdapUtils.getStringValue(entry.getDn(), "c"));  // the country is part of the DN, not an attribute
        };
        return ldapTemplate.search(
            query().base("ou=customers").where("objectClass").is("inetOrgPerson").and("uid").is(username), toCustomer)
            .stream().findFirst();
    }

    public List<String> usernamesIn(String country) {
        AttributesMapper<String> uid = (Attributes attributes) -> (String) attributes.get("uid").get();
        return ldapTemplate.search(query().base("c=" + country + ",ou=customers").where("objectClass")
            .is("inetOrgPerson"), uid);
    }

    public void register(String country, String username, String givenName, String surname, String password) {
        var entry = new DirContextAdapter(customerDn(country, username));
        entry.setAttributeValues("objectClass", new String[] { "top", "person", "organizationalPerson", "inetOrgPerson" });
        entry.setAttributeValue("uid", username);
        entry.setAttributeValue("givenName", givenName);
        entry.setAttributeValue("sn", surname);
        entry.setAttributeValue("cn", givenName + " " + surname);
        entry.setAttributeValue("userPassword", password);
        ldapTemplate.bind(entry);
    }

    /** Moves the customer to {@code ou=closed}. */
    public void close(String country, String username) {
        ldapTemplate.rename(customerDn(country, username),
            LdapNameBuilder.newInstance("ou=closed").add("uid", username).build());
    }

    public boolean checkPassword(String username, String password) {
        if (password == null || password.isBlank()) {
            return false;
        }
        try {
            ldapTemplate.authenticate(query().base("ou=customers").where("uid").is(username), password);
            return true;
        } catch (AuthenticationException | IncorrectResultSizeDataAccessException e) {
            return false;
        }
    }
}
