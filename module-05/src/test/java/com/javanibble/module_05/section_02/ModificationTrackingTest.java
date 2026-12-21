package com.javanibble.module_05.section_02;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_05.support.Modifications;
import com.javanibble.module_05.support.TestDirectory;

/**
 * Module 5.2 lab – automatic modification tracking: set the values you want, and let the adapter work out the
 * {@code ModificationItem}s.
 * <ul>
 *   <li>Setting a value equal to the current one is no modification at all.</li>
 *   <li>A changed single-valued attribute becomes a REPLACE; a new attribute an ADD; {@code null} a REMOVE.</li>
 *   <li>A changed multi-valued attribute becomes REMOVE of the dropped values plus ADD of the new ones.</li>
 *   <li>{@code addAttributeValue} and {@code removeAttributeValue} change one value of a multi-valued attribute.</li>
 *   <li>Nothing is sent until you pass {@code getModificationItems()} to {@code ldapClient.modify(dn)}.</li>
 * </ul>
 * Read, set, write: the modify contains exactly the differences, which keeps concurrent edits of other attributes safe.
 */
class ModificationTrackingTest {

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

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    private static DirContextOperations read(String dn) {
        return ldapClient.search().name(dn).single();
    }

    @Test
    void anUnchangedValueIsNoModification() {
        DirContextOperations emma = read("uid=emma,c=NL,ou=customers");

        emma.setAttributeValue("cn", "Emma de Vries");  // the value it already has

        assertThat(emma.getModificationItems()).isEmpty();
    }

    @Test
    void aChangedSingleValueIsAReplace() {
        DirContextOperations emma = read("uid=emma,c=NL,ou=customers");

        emma.setAttributeValue("telephoneNumber", "+31 20 555 0199");

        assertThat(Modifications.describe(emma.getModificationItems()))
            .containsExactly("REPLACE telephoneNumber [+31 20 555 0199]");
        assertThat(emma.getNamesOfModifiedAttributes()).containsExactly("telephoneNumber");
    }

    @Test
    void aNewAttributeIsAnAddAndNullIsARemove() {
        DirContextOperations sophie = read("uid=sophie,c=NL,ou=customers");

        sophie.setAttributeValue("telephoneNumber", "+31 20 555 0303");  // Sophie had no phone
        sophie.setAttributeValue("preferredLanguage", null);

        assertThat(Modifications.describe(sophie.getModificationItems()))
            .containsExactlyInAnyOrder("ADD telephoneNumber [+31 20 555 0303]", "REMOVE preferredLanguage []");
    }

    @Test
    void aChangedMultiValuedAttributeIsRemoveAndAddByValue() {
        DirContextOperations liam = read("uid=liam,c=NL,ou=customers");

        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REMOVE mail [liam.bakker@work.example]", "ADD mail [liam@home.example]");
    }

    @Test
    void addAndRemoveSingleValues() {
        DirContextOperations liam = read("uid=liam,c=NL,ou=customers");

        liam.addAttributeValue("mail", "liam@home.example");
        liam.removeAttributeValue("mail", "liam@example.nl");

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REMOVE mail [liam@example.nl]", "ADD mail [liam@home.example]");
    }

    @Test
    void nothingIsWrittenUntilYouModify() {
        DirContextOperations lucas = read("uid=lucas,c=DE,ou=customers");
        lucas.setAttributeValue("preferredLanguage", "en");

        assertThat(read("uid=lucas,c=DE,ou=customers").getStringAttribute("preferredLanguage")).isEqualTo("de");

        ldapClient.modify(lucas.getDn()).attributes(lucas.getModificationItems()).execute();

        assertThat(read("uid=lucas,c=DE,ou=customers").getStringAttribute("preferredLanguage")).isEqualTo("en");
    }
}
