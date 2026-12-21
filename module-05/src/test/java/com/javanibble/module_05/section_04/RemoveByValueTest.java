package com.javanibble.module_05.section_04;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.ldap.core.LdapClient;

import com.javanibble.module_05.support.Modifications;
import com.javanibble.module_05.support.TestDirectory;

/**
 * Module 5.4 lab – {@code DirContextAdapter#setMayRemoveByValue}, new in Spring LDAP 4.2.
 * <ul>
 *   <li>By default a changed multi-valued attribute is sent as REMOVE-by-value plus ADD.</li>
 *   <li>Attributes without an equality matching rule ({@code facsimileTelephoneNumber}, {@code telexNumber}) cannot
 *       be removed by value (RFC 2251 4.6), so for them the default is a REPLACE of the whole attribute.</li>
 *   <li>{@code setMayRemoveByValue((original, updated) -> ..)} decides per attribute; returning {@code false} turns
 *       every multi-valued change into a REPLACE.</li>
 * </ul>
 * Use it when your server rejects value removals for an attribute it cannot compare (some schemas, binary attributes).
 */
class RemoveByValueTest {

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
    void giveLiamTwoFaxNumbers() {
        directory.reset();
        ldapClient.modify("uid=liam,c=NL,ou=customers")
            .attributes(new ModificationItem(DirContext.ADD_ATTRIBUTE, faxNumbers("+31 20 555 0401", "+31 20 555 0402")))
            .execute();
    }

    private static BasicAttribute faxNumbers(String... numbers) {
        var fax = new BasicAttribute("facsimileTelephoneNumber");
        for (String number : numbers) {
            fax.add(number);
        }
        return fax;
    }

    private static DirContextAdapter liam() {
        return (DirContextAdapter) ldapClient.search().name("uid=liam,c=NL,ou=customers").single();
    }

    @Test
    void mailIsRemovedByValueByDefault() {
        var liam = liam();

        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REMOVE mail [liam.bakker@work.example]", "ADD mail [liam@home.example]");
    }

    @Test
    void faxHasNoEqualityRuleSoItIsReplaced() {
        var liam = liam();

        liam.setAttributeValues("facsimileTelephoneNumber", new String[] {"+31 20 555 0401", "+31 20 555 0403"});

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REPLACE facsimileTelephoneNumber [+31 20 555 0401, +31 20 555 0403]");
    }

    @Test
    void aPredicateCanForceReplaceForAnyAttribute() {
        var liam = liam();
        liam.setMayRemoveByValue((original, updated) -> !updated.getID().equalsIgnoreCase("mail"));

        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        assertThat(Modifications.describe(liam.getModificationItems()))
            .containsExactly("REPLACE mail [liam@example.nl, liam@home.example]");
    }

    @Test
    void theReplaceIsAcceptedByTheServer() {
        var liam = liam();
        liam.setMayRemoveByValue((original, updated) -> false);
        liam.setAttributeValues("mail", new String[] {"liam@example.nl", "liam@home.example"});

        ldapClient.modify(liam.getDn()).attributes(liam.getModificationItems()).execute();

        assertThat(liam().getStringAttributes("mail")).containsExactly("liam@example.nl", "liam@home.example");
    }
}
