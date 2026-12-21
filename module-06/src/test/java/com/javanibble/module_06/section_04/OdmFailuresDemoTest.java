package com.javanibble.module_06.section_04;

import javax.naming.Name;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.odm.annotations.Attribute;
import org.springframework.ldap.odm.annotations.Entry;
import org.springframework.ldap.odm.annotations.Id;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_06.support.TestDirectory;
import com.javanibble.segments.Customer;
import com.javanibble.segments.OdmTemplates;

/**
 * Module 6.4 – every test here FAILS on purpose. Read each failure message.
 * <pre>mvn test -pl module-06 -Dtest=OdmFailuresDemoTest -DexcludedGroups=none</pre>
 * ODM checks the entity class when it first sees it, and the entry's object classes when it reads one. The messages
 * name the class and the rule it broke.
 */
@Tag("expected-failure-tests")
class OdmFailuresDemoTest {

    private static TestDirectory directory;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    /** No {@code @Id} field. */
    @Entry(objectClasses = "inetOrgPerson")
    public static class NoId {

        @Attribute(name = "cn")
        private String name;
    }

    /** A field type with no converter. */
    @Entry(objectClasses = "inetOrgPerson", base = "ou=customers")
    public static class UnconvertiblePhone {

        @Id
        private Name dn;

        @Attribute(name = "telephoneNumber")
        private java.net.URI phone;
    }

    @Test
    void anEntityWithoutAnId() {
        // org.springframework.ldap.odm.core.impl.MetaDataException: All Entry classes must define a field with the
        // interface org.springframework.ldap.odm.annotations.Id annotation, error in class ...NoId
        OdmTemplates.ldapTemplate(directory.contextSource()).findAll(NoId.class);
    }

    @Test
    void readingAGroupAsACustomer() {
        // org.springframework.ldap.odm.core.OdmException: Entry cn=premium,ou=groups does not have the required
        // objectclasses – the entry is a groupOfNames, not an inetOrgPerson
        LdapTemplate ldapTemplate = OdmTemplates.ldapTemplate(directory.contextSource());
        ldapTemplate.findByDn(LdapUtils.newLdapName("cn=premium,ou=groups"), Customer.class);
    }

    @Test
    void aFieldWithoutAConverter() {
        // org.springframework.core.convert.ConversionFailedException: Failed to convert from type [java.lang.String]
        // to type [java.net.URI] for value [+31 20 555 0101] – Spring found URI's String constructor, which rejects it
        LdapTemplate ldapTemplate = OdmTemplates.ldapTemplate(directory.contextSource());
        ldapTemplate.findByDn(LdapUtils.newLdapName("uid=emma,c=NL,ou=customers"), UnconvertiblePhone.class);
    }

    @Test
    void findAllSearchesTheWholeTree() {
        // java.lang.IndexOutOfBoundsException: Index 2 out of bounds for length 2 – findAll(Class) ignores the @Entry
        // base, finds Olivia at uid=olivia,ou=closed, and her two-RDN DN has no index 2 for @DnAttribute("uid")
        OdmTemplates.ldapTemplate(directory.contextSource()).findAll(Customer.class);
    }

    @Test
    void aTemplateWithoutOurConverters() {
        // org.springframework.ldap.odm.core.impl.InvalidEntryException: Missing converter from class java.lang.String
        // to class com.javanibble.segments.PhoneNumber, this is needed for field phone on Entry class ...Customer
        LdapTemplate plain = new LdapTemplate(directory.contextSource());  // the default mapper: no PhoneNumber
        plain.findByDn(LdapUtils.newLdapName("uid=emma,c=NL,ou=customers"), Customer.class);
    }
}
