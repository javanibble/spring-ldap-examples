package com.javanibble.accounts;

import java.util.Objects;

import javax.naming.Name;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.springframework.ldap.core.LdapClient;
import org.springframework.ldap.support.LdapNameBuilder;

/**
 * The Example Bank customer lifecycle – register, change, rename, close and delete – written with {@link LdapClient}
 * (Module 4).
 * <p>
 * Each method uses one LDAP write operation: {@code bind} adds an entry (4.1), {@code modify(dn).attributes(..)}
 * changes attributes with {@link ModificationItem}s (4.2), {@code modify(dn).name(newDn)} renames or moves it (4.3),
 * and {@code unbind} deletes it (4.4). Every DN is built with {@link LdapNameBuilder}, never by concatenation.
 */
public final class CustomerAccounts {

    private static final Name CUSTOMERS = LdapNameBuilder.newInstance("ou=customers").build();
    private static final Name CLOSED = LdapNameBuilder.newInstance("ou=closed").build();

    private final LdapClient ldapClient;
    private final SshaPasswordHasher hasher;

    public CustomerAccounts(LdapClient ldapClient, SshaPasswordHasher hasher) {
        this.ldapClient = Objects.requireNonNull(ldapClient, "ldapClient");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
    }

    public static Name customerDn(String username, String country) {
        return LdapNameBuilder.newInstance(CUSTOMERS).add("c", country).add("uid", username).build();
    }

    public static Name closedDn(String username) {
        return LdapNameBuilder.newInstance(CLOSED).add("uid", username).build();
    }

    /** Adds the customer's entry; throws {@code NameAlreadyBoundException} when the username is taken in that country. */
    public Name register(Registration registration) {
        Name dn = customerDn(registration.username(), registration.country());

        Attributes attributes = new BasicAttributes(true);  // true: attribute names are case-insensitive
        Attribute objectClass = new BasicAttribute("objectClass");
        objectClass.add("top");
        objectClass.add("person");
        objectClass.add("organizationalPerson");
        objectClass.add("inetOrgPerson");
        attributes.put(objectClass);
        attributes.put("uid", registration.username());  // must match the RDN value
        attributes.put("cn", registration.fullName());
        attributes.put("givenName", registration.givenName());
        attributes.put("sn", registration.surname());
        attributes.put("mail", registration.email());
        attributes.put("userPassword", hasher.hash(registration.password()));  // never the clear text

        ldapClient.bind(dn).attributes(attributes).execute();
        return dn;
    }

    /** Replaces every {@code mail} value with this one. */
    public void changeEmail(Name dn, String email) {
        ldapClient.modify(dn)
            .attributes(new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("mail", email)))
            .execute();
    }

    /** Adds one more {@code mail} value, keeping the others. */
    public void addEmail(Name dn, String email) {
        ldapClient.modify(dn)
            .attributes(new ModificationItem(DirContext.ADD_ATTRIBUTE, new BasicAttribute("mail", email)))
            .execute();
    }

    /** Removes one {@code mail} value, keeping the others. */
    public void removeEmail(Name dn, String email) {
        ldapClient.modify(dn)
            .attributes(new ModificationItem(DirContext.REMOVE_ATTRIBUTE, new BasicAttribute("mail", email)))
            .execute();
    }

    /** Removes the attribute with all its values: a {@link BasicAttribute} without values means "all of them". */
    public void removePhone(Name dn) {
        ldapClient.modify(dn)
            .attributes(new ModificationItem(DirContext.REMOVE_ATTRIBUTE, new BasicAttribute("telephoneNumber")))
            .execute();
    }

    /** Changes the username: a modify DN that replaces the {@code uid} RDN, and with it the {@code uid} value. */
    public Name changeUsername(String username, String country, String newUsername) {
        Name newDn = customerDn(newUsername, country);
        ldapClient.modify(customerDn(username, country)).name(newDn).execute();
        return newDn;
    }

    /** Moves the entry to {@code ou=closed}: a modify DN with a new parent. */
    public Name close(String username, String country) {
        Name closed = closedDn(username);
        ldapClient.modify(customerDn(username, country)).name(closed).execute();
        return closed;
    }

    /** Deletes a leaf entry. */
    public void delete(Name dn) {
        ldapClient.unbind(dn).execute();
    }

    /** Deletes an entry and everything below it. */
    public void deleteBranch(Name dn) {
        ldapClient.unbind(dn).recursive(true).execute();
    }
}
