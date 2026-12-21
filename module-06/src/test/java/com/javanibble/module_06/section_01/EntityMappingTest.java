package com.javanibble.module_06.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.odm.core.ObjectDirectoryMapper;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_06.support.TestDirectory;
import com.javanibble.segments.Customer;
import com.javanibble.segments.OdmTemplates;
import com.javanibble.segments.PhoneNumber;

/**
 * Module 6.1 lab – mapping an entry to an annotated class with Object-Directory Mapping.
 * <ul>
 *   <li>{@code ldapTemplate.findByDn(dn, Customer.class)} reads the entry and fills the annotated fields.</li>
 *   <li>{@code @Attribute} fields come from attributes; a {@code List} field takes every value.</li>
 *   <li>{@code @DnAttribute} fields come from the DN, so {@code country} is filled although no attribute holds it.</li>
 *   <li>{@code @Transient} fields are left alone in both directions.</li>
 *   <li>The {@link ObjectDirectoryMapper} turns {@code @Entry} into a filter on the object classes.</li>
 * </ul>
 * ODM is mapping by annotation: the mapper code of Module 2 and 5 is generated from the class.
 */
class EntityMappingTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = OdmTemplates.ldapTemplate(directory.contextSource());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void mapsAttributesToFields() {
        Customer emma = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=emma,c=NL,ou=customers"), Customer.class);

        assertThat(emma.getUsername()).isEqualTo("emma");
        assertThat(emma.getFullName()).isEqualTo("Emma de Vries");
        assertThat(emma.getEmails()).containsExactly("emma@example.nl");
        assertThat(emma.getLanguage()).isEqualTo(Locale.of("nl"));               // String -> Locale, built in
        assertThat(emma.getPhone()).isEqualTo(new PhoneNumber("31", "20 555 0101"));  // String -> PhoneNumber, ours
    }

    @Test
    void mapsDnAttributesFromTheName() {
        Customer lucas = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers"), Customer.class);

        assertThat(lucas.getDn()).hasToString("uid=lucas,c=DE,ou=customers");  // the @Id, relative to the base
        assertThat(lucas.getCountry()).isEqualTo("DE");                          // from c=DE in the DN
    }

    @Test
    void aMultiValuedAttributeFillsTheList() {
        Customer liam = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=liam,c=NL,ou=customers"), Customer.class);

        assertThat(liam.getEmails()).containsExactly("liam@example.nl", "liam.bakker@work.example");
        assertThat(liam.getPhone()).isNull();  // a missing attribute leaves the field null
    }

    @Test
    void transientFieldsAreNotMapped() {
        Customer mia = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=mia,c=DE,ou=customers"), Customer.class);

        assertThat(mia.isSelected()).isFalse();
    }

    @Test
    void theEntryAnnotationBecomesAFilter() {
        ObjectDirectoryMapper mapper = ldapTemplate.getObjectDirectoryMapper();

        assertThat(mapper.filterFor(Customer.class, null).encode()).isEqualTo(
            "(&(objectclass=inetOrgPerson)(objectclass=organizationalPerson)(objectclass=person)(objectclass=top))");
        assertThat(mapper.attributeFor(Customer.class, "fullName")).isEqualTo("cn");
    }
}
