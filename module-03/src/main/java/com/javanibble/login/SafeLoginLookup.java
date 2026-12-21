package com.javanibble.login;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;

import javax.naming.directory.Attributes;

import org.springframework.ldap.core.LdapClient;

/**
 * Finds the customer behind a login name with values that can never change the filter's structure (Module 3.3).
 * <p>
 * Two safe styles, side by side: the query builder's {@code where("uid").is(value)}, and a filter template with
 * {@code {0}} placeholders. Both escape {@code * ( ) \} and NUL in the value, so {@code *)(uid=*} is searched for
 * literally and matches nobody. Attribute <em>names</em> are validated too: since Spring LDAP 4.2 a name that is not a
 * valid RFC 4512 attribute description is rejected with {@code IllegalArgumentException}.
 */
public final class SafeLoginLookup {

    private final LdapClient ldapClient;

    public SafeLoginLookup(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    /** The usernames that match the login name, built with the query builder. */
    public List<String> matchingUsernames(String loginName) {
        return ldapClient.search()
            .query(query().base("ou=customers").where("objectClass").is("inetOrgPerson").and("uid").is(loginName))
            .map((Attributes attributes) -> (String) attributes.get("uid").get())
            .list();
    }

    /** The same search written as a filter template: the placeholders are filled in escaped. */
    public List<String> matchingUsernamesWithTemplate(String loginName) {
        return ldapClient.search()
            .query(query().base("ou=customers").filter("(&(objectClass=inetOrgPerson)(uid={0}))", loginName))
            .map((Attributes attributes) -> (String) attributes.get("uid").get())
            .list();
    }

    /** Customers whose attribute has the given value; the attribute name comes from the caller, so it is validated. */
    public List<String> usernamesWhere(String attribute, String value) {
        return ldapClient.search()
            .query(query().base("ou=customers").where(attribute).is(value))
            .map((Attributes attributes) -> (String) attributes.get("uid").get())
            .list();
    }
}
