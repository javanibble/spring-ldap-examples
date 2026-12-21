package com.javanibble.segments;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.naming.Name;

import org.springframework.ldap.odm.annotations.Attribute;
import org.springframework.ldap.odm.annotations.DnAttribute;
import org.springframework.ldap.odm.annotations.Entry;
import org.springframework.ldap.odm.annotations.Id;
import org.springframework.ldap.odm.annotations.Transient;

/**
 * An Example Bank customer as an ODM entity: annotations say how each field maps to the entry (Module 6.1).
 * <p>
 * {@code @Entry} names the object classes, which become part of every search filter, and the base the entity lives
 * under. {@code LdapTemplate} uses that base only to calculate DNs; its searches start from the query's base.
 * {@code @Id} holds the DN. The two {@code @DnAttribute} fields are read from the DN and, with their {@code index},
 * let ODM <em>calculate</em> the DN of a new customer: index 0 is {@code ou=customers}, 1 is {@code c=..}, 2 is
 * {@code uid=..}. {@code country} is also {@code @Transient}, because {@code c} is part of the DN, not an attribute
 * an {@code inetOrgPerson} may hold. ODM needs a public no-argument constructor, so entities are classes, not records.
 */
@Entry(objectClasses = {"inetOrgPerson", "organizationalPerson", "person", "top"}, base = "ou=customers")
public class Customer {

    @Id
    private Name dn;

    @Attribute(name = "uid")
    @DnAttribute(value = "uid", index = 2)
    private String username;

    @DnAttribute(value = "c", index = 1)
    @Transient
    private String country;

    @Attribute(name = "cn")
    private String fullName;

    @Attribute(name = "givenName")
    private String givenName;

    @Attribute(name = "sn")
    private String surname;

    @Attribute(name = "mail")
    private List<String> emails = new ArrayList<>();

    @Attribute(name = "telephoneNumber")
    private PhoneNumber phone;

    @Attribute(name = "preferredLanguage")
    private Locale language;

    @Transient
    private boolean selected;  // UI state: never read from or written to the directory

    public Customer() {
    }

    public static Customer newCustomer(String username, String country, String givenName, String surname) {
        var customer = new Customer();
        customer.username = username;
        customer.country = country;
        customer.givenName = givenName;
        customer.surname = surname;
        customer.fullName = givenName + " " + surname;
        return customer;
    }

    public Name getDn() {
        return dn;
    }

    public String getUsername() {
        return username;
    }

    public String getCountry() {
        return country;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getGivenName() {
        return givenName;
    }

    public String getSurname() {
        return surname;
    }

    public List<String> getEmails() {
        return emails;
    }

    public void setEmails(List<String> emails) {
        this.emails = new ArrayList<>(emails);
    }

    public PhoneNumber getPhone() {
        return phone;
    }

    public void setPhone(PhoneNumber phone) {
        this.phone = phone;
    }

    public Locale getLanguage() {
        return language;
    }

    public void setLanguage(Locale language) {
        this.language = language;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public String toString() {
        return "Customer[" + dn + "]";
    }
}
