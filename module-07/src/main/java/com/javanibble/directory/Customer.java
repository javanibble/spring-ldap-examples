package com.javanibble.directory;

import javax.naming.Name;
import javax.naming.ldap.Rdn;

import org.springframework.data.domain.Persistable;
import org.springframework.ldap.odm.annotations.Attribute;
import org.springframework.ldap.odm.annotations.Entry;
import org.springframework.ldap.odm.annotations.Id;
import org.springframework.ldap.odm.annotations.Transient;
import org.springframework.ldap.support.LdapNameBuilder;
import org.springframework.ldap.support.LdapUtils;

/**
 * An Example Bank customer as a Spring Data LDAP entity (Module 7.1).
 * <p>
 * The same ODM annotations as Module 6. Spring Data adds one thing: the {@code @Entry} base becomes the base of
 * every derived query, so {@code findByUsername} searches {@code ou=customers} only. The inherited {@code findAll()}
 * does not use it (Module 7.1). {@code email} maps the first {@code mail} value; queries still match any of them.
 * The country is read from the DN in a getter, so no {@code @DnAttribute} index can break on an entry with a shorter
 * DN, such as a closed account in {@code ou=closed}.
 * <p>
 * {@code save} creates an entry only when the ID is {@code null}, unless the entity implements {@link Persistable}.
 * A new customer's DN is known up front, so {@link #newCustomer} sets the DN and marks the entity new.
 */
@Entry(objectClasses = {"inetOrgPerson", "organizationalPerson", "person", "top"}, base = "ou=customers")
public class Customer implements Persistable<Name> {

    @Id
    private Name dn;

    @Attribute(name = "uid")
    private String username;

    @Attribute(name = "cn")
    private String fullName;

    @Attribute(name = "sn")
    private String surname;

    @Attribute(name = "mail")
    private String email;

    @Attribute(name = "preferredLanguage")
    private String language;

    @Transient
    private boolean isNew;

    public Customer() {
    }

    /** A customer that {@code save} will create at {@code uid=<username>,c=<country>,ou=customers}. */
    public static Customer newCustomer(String username, String country, String givenName, String surname, String email) {
        var customer = new Customer();
        customer.dn = LdapNameBuilder.newInstance("ou=customers").add("c", country).add("uid", username).build();
        customer.username = username;
        customer.fullName = givenName + " " + surname;
        customer.surname = surname;
        customer.email = email;
        customer.isNew = true;
        return customer;
    }

    @Override
    public Name getId() {
        return dn;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public Name getDn() {
        return dn;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getSurname() {
        return surname;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getLanguage() {
        return language;
    }

    /** The {@code c=} value from the DN, or {@code null} for an entry outside a country branch. */
    public String getCountry() {
        for (Rdn rdn : LdapUtils.newLdapName(dn).getRdns()) {
            if (rdn.getType().equalsIgnoreCase("c")) {
                return rdn.getValue().toString();
            }
        }
        return null;
    }
}
