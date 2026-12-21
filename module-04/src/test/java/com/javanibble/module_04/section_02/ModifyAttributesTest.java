package com.javanibble.module_04.section_02;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.naming.Name;
import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AttributeInUseException;
import org.springframework.ldap.NoSuchAttributeException;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.accounts.SshaPasswordHasher;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.2 lab – changing attributes with {@code ldapClient.modify(dn).attributes(items).execute()}.
 * <ul>
 *   <li>{@code REPLACE_ATTRIBUTE} sets the attribute to exactly the given values, adding it if it was missing.</li>
 *   <li>{@code ADD_ATTRIBUTE} adds values to a multi-valued attribute; adding a value that is there already fails.</li>
 *   <li>{@code REMOVE_ATTRIBUTE} with a value removes that value; without values it removes the whole attribute.</li>
 *   <li>All items in one modify are atomic: if one fails, none are applied.</li>
 * </ul>
 * Prefer REPLACE for single-valued attributes and ADD/REMOVE for multi-valued ones; Module 5 computes the items for you.
 */
class ModifyAttributesTest {

    private static final Name LUCAS = CustomerAccounts.customerDn("lucas", "DE");
    private static final Name LIAM = CustomerAccounts.customerDn("liam", "NL");

    private static TestDirectory directory;
    private static LdapClient ldapClient;
    private static CustomerAccounts accounts;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapClient = directory.ldapClient();
        accounts = new CustomerAccounts(ldapClient, new SshaPasswordHasher());
    }

    @AfterAll
    static void stopDirectory() {
        directory.close();
    }

    @BeforeEach
    void resetDirectory() {
        directory.reset();
    }

    private static String[] mail(Name dn) {
        return ldapClient.search().name(dn).single().getStringAttributes("mail");
    }

    @Test
    void replaceChangesLucasEmail() {
        accounts.changeEmail(LUCAS, "lucas.schmidt@example.de");

        assertThat(mail(LUCAS)).containsExactly("lucas.schmidt@example.de");
    }

    @Test
    void replaceOnAMultiValuedAttributeDropsTheOtherValues() {
        accounts.changeEmail(LIAM, "liam@example.com");

        assertThat(mail(LIAM)).containsExactly("liam@example.com");  // both old addresses are gone
    }

    @Test
    void addKeepsTheExistingValues() {
        accounts.addEmail(LUCAS, "lucas@work.example");

        assertThat(mail(LUCAS)).containsExactlyInAnyOrder("lucas@example.de", "lucas@work.example");
    }

    @Test
    void addingAValueTwiceFails() {
        assertThatThrownBy(() -> accounts.addEmail(LUCAS, "lucas@example.de"))
            .isInstanceOf(AttributeInUseException.class);  // 20: attributeOrValueExists
    }

    @Test
    void removeWithAValueRemovesOnlyThatValue() {
        accounts.removeEmail(LIAM, "liam.bakker@work.example");

        assertThat(mail(LIAM)).containsExactly("liam@example.nl");
    }

    @Test
    void removeWithoutAValueRemovesTheAttribute() {
        accounts.removePhone(LUCAS);

        assertThat(ldapClient.search().name(LUCAS).single().attributeExists("telephoneNumber")).isFalse();
    }

    @Test
    void removingSomethingThatIsNotThereFails() {
        assertThatThrownBy(() -> accounts.removeEmail(LUCAS, "nobody@example.de"))
            .isInstanceOf(NoSuchAttributeException.class);  // 16: noSuchAttribute
    }

    @Test
    void severalItemsAreAppliedTogetherOrNotAtAll() {
        var newPhone = new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("telephoneNumber", "+49 30 555 9999"));
        var badRemove = new ModificationItem(DirContext.REMOVE_ATTRIBUTE, new BasicAttribute("mail", "nobody@example.de"));

        assertThatThrownBy(() -> ldapClient.modify(LUCAS).attributes(newPhone, badRemove).execute())
            .isInstanceOf(NoSuchAttributeException.class);

        assertThat(ldapClient.search().name(LUCAS).single().getStringAttribute("telephoneNumber"))
            .isEqualTo("+49 30 555 0202");  // the REPLACE was rolled back with the failed REMOVE
    }
}
