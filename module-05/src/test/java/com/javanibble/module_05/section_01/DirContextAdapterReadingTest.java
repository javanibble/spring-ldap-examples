package com.javanibble.module_05.section_01;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_05.support.TestDirectory;

/**
 * Module 5.1 lab – reading an entry through {@link DirContextOperations}, the interface of {@link DirContextAdapter}.
 * <ul>
 *   <li>{@code getStringAttribute} returns the first value, or {@code null} when the attribute is missing.</li>
 *   <li>{@code getStringAttributes} returns every value, or {@code null} – not an empty array – when missing.</li>
 *   <li>{@code getAttributeSortedStringSet} returns the values sorted, which suits comparisons.</li>
 *   <li>{@code getObjectAttribute} returns the raw value: binary attributes such as {@code userPassword} are
 *       {@code byte[]}.</li>
 *   <li>Entries read from the directory are in update mode, ready to track changes (Module 5.2).</li>
 * </ul>
 * Compared with {@code Attributes}, there are no checked exceptions and no two-step {@code get("x").get()}.
 */
class DirContextAdapterReadingTest {

    private static TestDirectory directory;
    private static LdapClient ldapClient;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapClient = directory.ldapClient();
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @Test
    void readsSingleAndMultiValuedAttributes() {
        DirContextOperations liam = ldapClient.search().name("uid=liam,c=NL,ou=customers").single();

        assertThat(liam.getStringAttribute("cn")).isEqualTo("Liam Bakker");
        assertThat(liam.getStringAttributes("mail")).containsExactly("liam@example.nl", "liam.bakker@work.example");
        assertThat(liam.getAttributeSortedStringSet("mail")).containsExactly("liam.bakker@work.example", "liam@example.nl");
    }

    @Test
    void missingAttributesAreNull() {
        DirContextOperations liam = ldapClient.search().name("uid=liam,c=NL,ou=customers").single();

        assertThat(liam.attributeExists("telephoneNumber")).isFalse();
        assertThat(liam.getStringAttribute("telephoneNumber")).isNull();
        assertThat(liam.getStringAttributes("telephoneNumber")).isNull();  // null, not an empty array
    }

    @Test
    void binaryValuesAreByteArrays() {
        DirContextOperations emma = ldapClient.search().name("uid=emma,c=NL,ou=customers").single();

        assertThat(emma.getObjectAttribute("userPassword")).isInstanceOf(byte[].class);
        assertThat(new String((byte[]) emma.getObjectAttribute("userPassword"))).startsWith("{SSHA256}");
    }

    @Test
    void knowsItsNameAndIsInUpdateMode() {
        DirContextOperations emma = ldapClient.search().name("uid=emma,c=NL,ou=customers").single();

        assertThat(emma.getDn()).hasToString("uid=emma,c=NL,ou=customers");
        assertThat(emma.getNameInNamespace()).isEqualTo("uid=emma,c=NL,ou=customers,dc=example,dc=bank");
        assertThat(emma.isUpdateMode()).isTrue();
        assertThat(emma).isInstanceOf(DirContextAdapter.class);
    }
}
