package com.javanibble.module_06.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapUtils;

import com.javanibble.module_06.support.TestDirectory;
import com.javanibble.segments.Customer;
import com.javanibble.segments.OdmTemplates;
import com.javanibble.segments.PhoneNumber;

/**
 * Module 6.4 lab – custom field types through the mapper's {@code ConversionService}.
 * <ul>
 *   <li>Every attribute value travels as a {@code String} (or {@code byte[]}); converters turn it into the field type.</li>
 *   <li>Common types ({@code Locale}, numbers, {@code Name}) are converted out of the box, and so is any type with a
 *       one-string constructor or a static {@code valueOf}, {@code of} or {@code from} method.</li>
 *   <li>A custom type needs a converter in each direction, registered on the {@code DefaultObjectDirectoryMapper}.</li>
 *   <li>Spring Boot's own mapper does not pick up converter beans: declare your own {@code ObjectDirectoryMapper}
 *       bean, built like {@link OdmTemplates#objectDirectoryMapper()}.</li>
 * </ul>
 * {@code OdmFailuresDemoTest} shows the error you get when the converter is missing.
 */
class ConvertersTest {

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

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    @Test
    void readsAPhoneNumber() {
        Customer lucas = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=lucas,c=DE,ou=customers"), Customer.class);

        assertThat(lucas.getPhone().countryCode()).isEqualTo("49");
        assertThat(lucas.getPhone().number()).isEqualTo("30 555 0202");
    }

    @Test
    void writesAPhoneNumber() {
        Customer sophie = ldapTemplate.findByDn(LdapUtils.newLdapName("uid=sophie,c=NL,ou=customers"), Customer.class);
        sophie.setPhone(PhoneNumber.parse("+31 6 1234 5678"));

        ldapTemplate.update(sophie);

        String stored = directory.ldapClient().search().name("uid=sophie,c=NL,ou=customers").single()
            .getStringAttribute("telephoneNumber");
        assertThat(stored).isEqualTo("+31 6 1234 5678");  // written as the plain string
    }
}
