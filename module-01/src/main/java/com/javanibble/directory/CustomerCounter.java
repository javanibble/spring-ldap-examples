package com.javanibble.directory;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.List;
import java.util.Objects;

import javax.naming.directory.Attributes;

import org.springframework.ldap.core.LdapClient;

/**
 * Lists and counts Example Bank customers with Spring LDAP's {@link LdapClient} – the "after" picture of Module 1.1.
 * <p>
 * The same search as {@link JndiCustomerSearch} in one statement: no environment, no contexts to close, no
 * enumeration to walk and no checked exceptions. Search bases are relative ({@code ou=customers}), because the
 * context source already carries the base {@code dc=example,dc=bank}.
 */
public final class CustomerCounter {

    public static final String CUSTOMERS = "ou=customers";

    private final LdapClient ldapClient;

    public CustomerCounter(LdapClient ldapClient) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
    }

    /** The {@code cn} of every customer, in directory order. */
    public List<String> customerNames() {
        return ldapClient.search()
            .query(query().base(CUSTOMERS).attributes("cn").where("objectClass").is("inetOrgPerson"))
            .map((Attributes attributes) -> (String) attributes.get("cn").get()).list();
    }

    public int countCustomers() {
        return customerNames().size();
    }
}
