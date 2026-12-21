package com.javanibble.login;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;

import javax.naming.directory.Attributes;

import org.springframework.ldap.core.LdapClient;

/**
 * DO NOT COPY – finds the customer behind a login name by gluing the input into a filter string (Module 3.3).
 * <p>
 * The input becomes part of the filter's syntax, so a "username" of {@code *)(uid=*} turns
 * {@code (&(objectClass=inetOrgPerson)(uid=INPUT))} into a filter that matches every customer. This is LDAP
 * injection, the directory's equivalent of SQL injection. {@link SafeLoginLookup} is the fix.
 */
public final class UnsafeLoginLookup {

    private final LdapClient ldapClient;

    public UnsafeLoginLookup(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    /** The usernames that match the login name; a well-behaved login name matches zero or one. */
    public List<String> matchingUsernames(String loginName) {
        String filter = "(&(objectClass=inetOrgPerson)(uid=" + loginName + "))";  // the bug
        return ldapClient.search()
            .query(query().base("ou=customers").filter(filter))  // filter(String) is used AS IS: no escaping
            .map((Attributes attributes) -> (String) attributes.get("uid").get())
            .list();
    }
}
