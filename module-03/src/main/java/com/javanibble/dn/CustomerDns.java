package com.javanibble.dn;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import javax.naming.Name;
import javax.naming.ldap.LdapName;

import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * Builds and reads Example Bank customer DNs without string handling (Module 3.4).
 * <p>
 * A customer lives at {@code uid=<username>,c=<country>,ou=customers}, relative to the base
 * {@code dc=example,dc=bank}. {@link LdapNameBuilder} escapes RDN values ({@code ,} {@code +} {@code "} {@code \}
 * {@code <} {@code >} {@code ;} {@code =}), so a username can never add or change an RDN. Reading goes through
 * {@link LdapUtils}, which compares attribute types case-insensitively. The old {@code DistinguishedName} class did all
 * of this before JNDI's {@link LdapName} existed; it is deprecated, and new code uses {@code LdapName}.
 */
public final class CustomerDns {

    public static final LdapName BASE = LdapUtils.newLdapName("dc=example,dc=bank");
    public static final LdapName CUSTOMERS = LdapUtils.newLdapName("ou=customers");
    private static final Set<String> COUNTRIES = Set.of("NL", "DE");

    private CustomerDns() {
    }

    /** {@code uid=emma,c=NL,ou=customers}, relative to the base. */
    public static Name customer(String username, String country) {
        Objects.requireNonNull(username, "username");
        String code = Objects.requireNonNull(country, "country").toUpperCase(Locale.ROOT);
        if (!COUNTRIES.contains(code)) {
            throw new IllegalArgumentException("Example Bank has no customers in " + country);
        }
        return LdapNameBuilder.newInstance(CUSTOMERS)
            .add("c", code)
            .add("uid", username)
            .build();
    }

    /** The same DN with {@code dc=example,dc=bank} on the end. */
    public static Name absolute(Name relative) {
        return LdapUtils.prepend(relative, BASE);
    }

    /** Strips {@code dc=example,dc=bank} from an absolute DN, such as a group's {@code member} value. */
    public static Name relative(Name absolute) {
        return LdapUtils.removeFirst(absolute, BASE);
    }

    public static String usernameOf(Name customerDn) {
        return LdapUtils.getStringValue(customerDn, "uid");
    }

    public static String countryOf(Name customerDn) {
        return LdapUtils.getStringValue(customerDn, "c");
    }
}
