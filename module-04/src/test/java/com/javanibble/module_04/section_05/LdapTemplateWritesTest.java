package com.javanibble.module_04.section_05;

import static org.assertj.core.api.Assertions.assertThat;

import javax.naming.directory.BasicAttribute;
import javax.naming.directory.BasicAttributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.ModificationItem;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.LdapTemplate;

import com.javanibble.accounts.CustomerAccounts;
import com.javanibble.module_04.support.TestDirectory;

/**
 * Module 4.5 – the same writes with {@link LdapTemplate}, the API most existing code uses.
 * <ul>
 *   <li>{@code bind(dn, null, attributes)} is {@code ldapClient.bind(dn).attributes(attributes).execute()}.</li>
 *   <li>{@code modifyAttributes(dn, items)} is {@code ldapClient.modify(dn).attributes(items).execute()}.</li>
 *   <li>{@code rename(oldDn, newDn)} is {@code ldapClient.modify(oldDn).name(newDn).execute()}.</li>
 *   <li>{@code unbind(dn, true)} is {@code ldapClient.unbind(dn).recursive(true).execute()}.</li>
 * </ul>
 * The operations underneath are identical; only the method names differ.
 */
class LdapTemplateWritesTest {

    private static TestDirectory directory;
    private static LdapTemplate ldapTemplate;

    @BeforeAll
    static void startDirectory() {
        directory = TestDirectory.start();
        ldapTemplate = new LdapTemplate(directory.contextSource());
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
    void bindAddsAnEntry() {
        var attributes = new BasicAttributes(true);
        attributes.put("objectClass", "inetOrgPerson");
        attributes.put("uid", "noah");
        attributes.put("cn", "Noah Visser");
        attributes.put("sn", "Visser");

        ldapTemplate.bind(CustomerAccounts.customerDn("noah", "NL"), null, attributes);  // null: no Java object

        assertThat(directory.count("c=NL,ou=customers,dc=example,dc=bank", "(uid=noah)")).isEqualTo(1);
    }

    @Test
    void modifyAttributesChangesAnAttribute() {
        var lucas = CustomerAccounts.customerDn("lucas", "DE");

        ldapTemplate.modifyAttributes(lucas, new ModificationItem[] {
            new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("mail", "lucas.schmidt@example.de"))
        });

        assertThat(directory.count("c=DE,ou=customers,dc=example,dc=bank", "(mail=lucas.schmidt@example.de)")).isEqualTo(1);
    }

    @Test
    void renameMovesAnEntry() {
        ldapTemplate.rename(CustomerAccounts.customerDn("mia", "DE"), CustomerAccounts.closedDn("mia"));

        assertThat(directory.count("ou=closed,dc=example,dc=bank", "(uid=mia)")).isEqualTo(1);
    }

    @Test
    void unbindDeletesRecursively() {
        ldapTemplate.unbind("c=NL,ou=customers", true);

        assertThat(directory.count("ou=customers,dc=example,dc=bank", "(objectClass=inetOrgPerson)")).isEqualTo(3);
    }
}
