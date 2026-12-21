package com.javanibble.customers;

import static org.springframework.ldap.query.LdapQueryBuilder.query;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import javax.naming.Name;
import javax.naming.ldap.LdapName;

import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.query.ContainerCriteria;
import org.springframework.ldap.support.LdapUtils;

/**
 * Finds Example Bank customers with {@link LdapClient} – the Module 2 lab service (Module 2.5).
 * <p>
 * Each method shows a different way to finish a search: {@code map(..).optional()} for "zero or one",
 * {@code map(..).list()} for "any number", {@code map(..).single()} on a {@code name(dn)} lookup for "exactly this
 * entry", and {@code map(..).stream()} for results the caller processes one by one. Every DN is relative to the context source's
 * base, which is why the absolute {@code member} values of a group are made relative before they are looked up.
 */
public final class CustomerDirectory {

    static final String CUSTOMERS = "ou=customers";
    static final String PREMIUM_GROUP = "cn=premium,ou=groups";

    private static final CustomerContextMapper MAPPER = new CustomerContextMapper();

    private final LdapClient ldapClient;
    private final LdapName base;

    /**
     * @param ldapClient the client to search with
     * @param base       the context source's base DN, used to turn absolute {@code member} DNs into relative ones
     */
    public CustomerDirectory(LdapClient ldapClient, String base) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.base = LdapUtils.newLdapName(Objects.requireNonNull(base, "base"));
    }

    public Optional<Customer> findByUsername(String username) {
        return ldapClient.search()
            .query(customers().and("uid").is(username))
            .map(MAPPER)
            .optional();  // empty for no match; throws IncorrectResultSizeDataAccessException for two or more
    }

    public Optional<Customer> findByEmail(String email) {
        return ldapClient.search()
            .query(customers().and("mail").is(email))
            .map(MAPPER)
            .optional();
    }

    /** Customers with a surname that starts with the given text, such as "Sch" for Schmidt and Schneider. */
    public List<Customer> findBySurnamePrefix(String prefix) {
        return ldapClient.search()
            .query(customers().and("sn").like(prefix + "*"))  // like() escapes all but "*": a "*" in prefix matches all
            .map(MAPPER)
            .list();
    }

    /** Exactly the entry with this DN; throws {@code NameNotFoundException} when there is none. */
    public Customer lookup(Name dn) {
        return ldapClient.search().name(dn).map(MAPPER).single();
    }

    public List<Customer> listPremiumCustomers() {
        DirContextOperations group = ldapClient.search().name(PREMIUM_GROUP).single();
        return Arrays.stream(group.getStringAttributes("member"))  // absolute DNs: uid=emma,...,dc=example,dc=bank
            .map(LdapUtils::newLdapName)
            .map((member) -> LdapUtils.removeFirst(member, base))   // now relative: uid=emma,c=NL,ou=customers
            .map(this::lookup)
            .toList();
    }

    /** Every customer, as a stream the caller must close: it holds the search's connection open. */
    public Stream<Customer> streamAll() {
        return ldapClient.search().query(customers()).map(MAPPER).stream();
    }

    private static ContainerCriteria customers() {
        return query().base(CUSTOMERS).where("objectClass").is("inetOrgPerson");
    }
}
